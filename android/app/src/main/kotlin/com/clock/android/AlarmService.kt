package com.clock.android

import android.app.Notification
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.net.Uri
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.os.VibrationEffect
import android.os.VibratorManager
import android.util.Log
import androidx.core.app.NotificationCompat
import java.util.Calendar

/**
 * Foreground service that plays the alarm sound and vibration and owns the
 * full-screen notification. Only one alarm rings at a time; a newer one replaces it.
 *
 * Android limitations (documented in the README): the user can force-stop the app,
 * power the phone off, or (Android 14+) revoke the full-screen-intent permission.
 */
class AlarmService : Service() {
    companion object {
        private const val TAG = "AlarmService"
        const val ACTION_START = "com.clock.android.action.START_RINGING"
        const val ACTION_STOP = "com.clock.android.action.STOP_RINGING"
        const val ACTION_SNOOZE = "com.clock.android.action.SNOOZE"
        const val ACTION_RING_ENDED = "com.clock.android.action.RING_ENDED"
        private const val NOTIFICATION_ID = 4242
        private const val NORMAL_TIMEOUT_MS = 10 * 60 * 1000L
        // Safety net so a challenge alarm can never ring forever if the UI breaks.
        private const val CHALLENGE_TIMEOUT_MS = 30 * 60 * 1000L

        private const val RETRY_MS = 30_000L

        @Volatile var ringingAlarmId: Int = -1
        @Volatile var startedAtMs: Long = 0

        fun isRinging(id: Int) = ringingAlarmId == id && id != -1

        fun startIntent(ctx: Context, id: Int) = Intent(ctx, AlarmService::class.java)
            .setAction(ACTION_START).putExtra(AlarmScheduler.EXTRA_ALARM_ID, id)

        fun stopRinging(ctx: Context, id: Int) {
            ctx.startService(Intent(ctx, AlarmService::class.java)
                .setAction(ACTION_STOP).putExtra(AlarmScheduler.EXTRA_ALARM_ID, id))
        }

        fun snooze(ctx: Context, id: Int) {
            ctx.startService(Intent(ctx, AlarmService::class.java)
                .setAction(ACTION_SNOOZE).putExtra(AlarmScheduler.EXTRA_ALARM_ID, id))
        }
    }

    private var current: AlarmData? = null
    private val handler = Handler(Looper.getMainLooper())
    private var player: MediaPlayer? = null
    private var wakeLock: PowerManager.WakeLock? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val id = intent?.getIntExtra(AlarmScheduler.EXTRA_ALARM_ID, -1) ?: -1
        when (intent?.action) {
            ACTION_START -> startRinging(id)
            ACTION_STOP -> if (id == ringingAlarmId || id == -1) stopRinging() else maybeStopSelf()
            ACTION_SNOOZE -> snoozeRinging(id)
        }
        return START_NOT_STICKY
    }

    private fun startRinging(id: Int) {
        Notifications.ensureChannels(this)
        val alarm = AlarmStore.get(this, id)
        val active = current
        if (active != null && active.isChallenge && active.id != id) {
            // A challenge must be solved first. The newcomer retries until it is.
            startForeground(NOTIFICATION_ID, buildNotification(active), ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK)
            if (alarm != null) AlarmScheduler.snooze(this, alarm, System.currentTimeMillis() + RETRY_MS)
            return
        }
        if (alarm == null) {
            // startForeground must still be called after startForegroundService().
            startForeground(NOTIFICATION_ID, minimalNotification(), ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK)
            stopRinging()
            return
        }
        releasePlayback() // a newer alarm replaces one that is still ringing
        ringingAlarmId = id
        current = alarm
        startedAtMs = System.currentTimeMillis()

        startForeground(NOTIFICATION_ID, buildNotification(alarm), ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK)

        wakeLock = getSystemService(PowerManager::class.java)
            .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "clock:alarm")
            .apply { acquire(CHALLENGE_TIMEOUT_MS + 60_000) }

        // Allowed only while the app is on screen; otherwise the full-screen notification does it.
        try {
            startActivity(
                Intent(this, AlarmActivity::class.java)
                    .putExtra(AlarmScheduler.EXTRA_ALARM_ID, id)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        } catch (e: Exception) {
            Log.w(TAG, "Cannot open the ringing screen", e)
        }

        startSound(alarm)
        if (alarm.vibrate) startVibration()

        handler.postDelayed({ stopRinging() }, if (alarm.isChallenge) CHALLENGE_TIMEOUT_MS else NORMAL_TIMEOUT_MS)
        Log.i(TAG, "Ringing alarm $id (mode=${alarm.mode})")
    }

    private fun snoozeRinging(id: Int) {
        val alarm = AlarmStore.get(this, id)
        if (alarm != null && !alarm.isChallenge && id == ringingAlarmId) {
            AlarmScheduler.snooze(this, alarm, System.currentTimeMillis() + alarm.snoozeMinutes * 60_000L)
        }
        stopRinging()
    }

    private fun buildNotification(alarm: AlarmData): Notification {
        val timeText = "%02d:%02d".format(Calendar.getInstance().get(Calendar.HOUR_OF_DAY), Calendar.getInstance().get(Calendar.MINUTE))
        val open = PendingIntent.getActivity(
            this, alarm.id,
            Intent(this, AlarmActivity::class.java)
                .putExtra(AlarmScheduler.EXTRA_ALARM_ID, alarm.id)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val builder = NotificationCompat.Builder(this, Notifications.CHANNEL_ALARM)
            .setSmallIcon(R.drawable.ic_stat_alarm)
            .setContentTitle(alarm.label.ifEmpty { Notifications.str(this, R.string.alarm_default_title) })
            .setContentText(if (alarm.isChallenge) Notifications.str(this, R.string.alarm_challenge_hint) else timeText)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setOngoing(true)
            .setAutoCancel(false)
            .setOnlyAlertOnce(true)
            .setContentIntent(open)
            .setFullScreenIntent(open, true)

        if (!alarm.isChallenge) {
            fun action(act: String, req: Int) = PendingIntent.getBroadcast(
                this, alarm.id * 10 + req,
                Intent(this, AlarmActionReceiver::class.java).setAction(act)
                    .putExtra(AlarmScheduler.EXTRA_ALARM_ID, alarm.id),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            builder.addAction(0, Notifications.str(this, R.string.action_snooze), action(ACTION_SNOOZE, 1))
            builder.addAction(0, Notifications.str(this, R.string.action_stop), action(ACTION_STOP, 2))
        }
        // Challenge alarms deliberately get NO stop/snooze action.
        return builder.build()
    }

    private fun minimalNotification(): Notification =
        NotificationCompat.Builder(this, Notifications.CHANNEL_ALARM)
            .setSmallIcon(R.drawable.ic_stat_alarm)
            .setContentTitle(Notifications.str(this, R.string.alarm_default_title)).build()

    private fun startSound(alarm: AlarmData) {
        val candidates = listOfNotNull(
            alarm.sound, AlarmStore.defaultSound(this)
        ).map { Uri.parse(it) } + RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)

        val target = AlarmStore.alarmVolumePercent(this) / 100f
        for (uri in candidates) {
            val mp = createPlayer(uri) ?: continue
            player = mp
            val rampMs = if (alarm.gradual) AlarmStore.gradualSeconds(this) * 1000L else 0L
            mp.setVolume(if (rampMs == 0L) target else 0.05f * target, if (rampMs == 0L) target else 0.05f * target)
            mp.start()
            if (rampMs > 0) rampVolume(mp, target, rampMs, System.currentTimeMillis())
            return
        }
        Log.e(TAG, "No playable alarm sound; vibration only")
    }

    private fun createPlayer(uri: Uri): MediaPlayer? = try {
        MediaPlayer().apply {
            setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ALARM)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build()
            )
            setDataSource(this@AlarmService, uri)
            isLooping = true
            prepare()
        }
    } catch (e: Exception) {
        Log.w(TAG, "Cannot play $uri", e)
        null
    }

    private fun rampVolume(mp: MediaPlayer, target: Float, rampMs: Long, startMs: Long) {
        handler.postDelayed({
            if (player !== mp) return@postDelayed
            val fraction = ((System.currentTimeMillis() - startMs).toFloat() / rampMs).coerceIn(0f, 1f)
            val v = (0.05f + 0.95f * fraction) * target
            try { mp.setVolume(v, v) } catch (e: IllegalStateException) { return@postDelayed }
            if (fraction < 1f) rampVolume(mp, target, rampMs, startMs)
        }, 500)
    }

    @Suppress("DEPRECATION")
    private fun startVibration() {
        val vibrator = getSystemService(VibratorManager::class.java).defaultVibrator
        vibrator.vibrate(
            VibrationEffect.createWaveform(longArrayOf(0, 800, 700), 0),
            AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).build()
        )
    }

    private fun releasePlayback() {
        handler.removeCallbacksAndMessages(null)
        player?.let { try { it.stop() } catch (_: IllegalStateException) {}; it.release() }
        player = null
        getSystemService(VibratorManager::class.java).defaultVibrator.cancel()
        wakeLock?.let { if (it.isHeld) it.release() }
        wakeLock = null
    }

    private fun stopRinging() {
        releasePlayback()
        ringingAlarmId = -1
        current = null
        stopForeground(STOP_FOREGROUND_REMOVE)
        sendBroadcast(Intent(ACTION_RING_ENDED).setPackage(packageName))
        stopSelf()
    }

    private fun maybeStopSelf() { if (ringingAlarmId == -1) stopSelf() }

    override fun onDestroy() {
        releasePlayback()
        super.onDestroy()
    }
}
