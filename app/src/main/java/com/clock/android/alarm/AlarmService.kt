package com.clock.android.alarm

import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.net.Uri
import android.os.IBinder
import android.os.PowerManager
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.clock.android.data.AlarmEntity
import com.clock.android.data.DismissMode
import com.clock.android.data.HistoryOutcome
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

/**
 * Plays the alarm. Foreground service of type mediaPlayback, started only from an exact-alarm
 * broadcast, and stopped as soon as nothing is ringing (no permanent background service).
 *
 * Dismissal policy is enforced HERE, not only in the UI:
 *  - snooze is ignored unless the alarm is NORMAL (and has snoozes left);
 *  - dismiss is ignored for challenge alarms unless EXTRA_VERIFIED is set. The service is not
 *    exported, notifications for challenge alarms carry no actions, and the verified flag will only
 *    be sent by the challenge-verification code added in the next step.
 */
class AlarmService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private lateinit var controller: AlarmController
    private lateinit var nm: NotificationManager

    private val pending = ArrayDeque<Long>()
    private var current: AlarmEntity? = null
    private var player: MediaPlayer? = null
    private var vibrator: Vibrator? = null
    private var focus: AudioFocusRequest? = null
    private var riseJob: Job? = null
    private var timeoutJob: Job? = null

    override fun onCreate() {
        super.onCreate()
        controller = AlarmController(applicationContext)
        nm = getSystemService(NotificationManager::class.java)
        vibrator = getSystemService(VibratorManager::class.java).defaultVibrator
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> handleStart(intent)
            ACTION_DISMISS -> scope.launch { dismissCurrent(intent.getBooleanExtra(EXTRA_VERIFIED, false)) }
            ACTION_SNOOZE -> scope.launch { snoozeCurrent() }
            else -> if (_ringingId.value == null) stopSelf()
        }
        return START_REDELIVER_INTENT
    }

    private fun handleStart(intent: Intent) {
        // Must call startForeground quickly after startForegroundService().
        ServiceCompat.startForeground(
            this, NotificationHelper.ID_RINGING, NotificationHelper.ringing(this, current),
            ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK,
        )
        val id = intent.getLongExtra(EXTRA_ALARM_ID, -1L)
        if (id < 0) { if (_ringingId.value == null) stopSelf(); return }
        val isSnooze = intent.getBooleanExtra(EXTRA_IS_SNOOZE, false)
        val triggerAt = intent.getLongExtra(EXTRA_TRIGGER_AT, 0L)

        // Set synchronously so two near-simultaneous alarms cannot both claim the slot.
        val first = _ringingId.value == null
        if (first) _ringingId.value = id
        else if (id != _ringingId.value && id !in pending) pending.addLast(id)

        scope.launch {
            controller.onFired(id, isSnooze, triggerAt) // keeps the repeat chain alive even if we queue
            NotificationHelper.cancelUpcoming(this@AlarmService, id)
            if (first) ring(id)
        }
    }

    private suspend fun ring(id: Long) {
        val alarm = controller.get(id)
        if (alarm == null) { advance(); return }
        current = alarm
        nm.notify(NotificationHelper.ID_RINGING, NotificationHelper.ringing(this, alarm))
        startAudio(alarm)
        startVibration(alarm)
        // Only NORMAL alarms time out. Challenge alarms keep ringing until verified.
        if (alarm.dismissMode == DismissMode.NORMAL) {
            // Finish in a separate job: stopFeedback() cancels timeoutJob, which must not cancel the DB work.
            timeoutJob = scope.launch { delay(NORMAL_TIMEOUT_MS); scope.launch { finishCurrent(HistoryOutcome.MISSED) } }
        }
    }

    private suspend fun dismissCurrent(verified: Boolean) {
        val a = current ?: return
        if (a.dismissMode != DismissMode.NORMAL && !verified) return
        finishCurrent(HistoryOutcome.DISMISSED)
    }

    private suspend fun snoozeCurrent() {
        val a = current ?: return
        if (!controller.canSnooze(a)) return
        stopFeedback()
        controller.snooze(a)
        current = null
        advance()
    }

    private suspend fun finishCurrent(outcome: HistoryOutcome) {
        val a = current ?: return
        stopFeedback()
        current = null
        controller.onFinished(a, outcome)
        advance()
    }

    private fun advance() {
        val next = pending.removeFirstOrNull()
        if (next != null) {
            _ringingId.value = next
            scope.launch { ring(next) }
        } else {
            _ringingId.value = null
            ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
            stopSelf()
        }
    }

    // ---- sound & vibration ----------------------------------------------------

    private fun startAudio(a: AlarmEntity) {
        val attrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ALARM)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
        val am = getSystemService(AudioManager::class.java)
        focus = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_EXCLUSIVE)
            .setAudioAttributes(attrs).build().also { am.requestAudioFocus(it) }

        val candidates = listOfNotNull(
            a.soundUri?.let { Uri.parse(it) },
            RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM),
            RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION),
            RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE),
        )
        for (uri in candidates) {
            val mp = MediaPlayer()
            try {
                mp.setAudioAttributes(attrs)
                mp.setWakeMode(this, PowerManager.PARTIAL_WAKE_LOCK)
                mp.setDataSource(this, uri)
                mp.isLooping = true
                mp.prepare()
                player = mp
                break
            } catch (e: Exception) {
                mp.release() // bad/removed custom sound: fall through to the next candidate
            }
        }
        val p = player ?: return
        if (a.risingVolume && a.risingSeconds > 0) {
            p.setVolume(MIN_VOLUME, MIN_VOLUME)
            p.start()
            riseJob = scope.launch {
                val steps = a.risingSeconds * 1000L / STEP_MS
                for (i in 1..steps) {
                    delay(STEP_MS)
                    val v = (MIN_VOLUME + (1f - MIN_VOLUME) * i / steps).coerceAtMost(1f)
                    player?.setVolume(v, v)
                }
            }
        } else {
            p.setVolume(1f, 1f)
            p.start()
        }
    }

    @Suppress("DEPRECATION")
    private fun startVibration(a: AlarmEntity) {
        if (!a.vibrate) return
        val attrs = AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).build()
        vibrator?.vibrate(VibrationEffect.createWaveform(longArrayOf(0, 800, 600), 0), attrs)
    }

    private fun stopFeedback() {
        riseJob?.cancel(); riseJob = null
        timeoutJob?.cancel(); timeoutJob = null
        player?.let { runCatching { it.stop() }; it.release() }
        player = null
        vibrator?.cancel()
        focus?.let { getSystemService(AudioManager::class.java).abandonAudioFocusRequest(it) }
        focus = null
    }

    override fun onDestroy() {
        stopFeedback()
        scope.cancel()
        _ringingId.value = null
        super.onDestroy()
    }

    companion object {
        const val ACTION_START = "com.clock.android.action.START_ALARM"
        const val ACTION_DISMISS = "com.clock.android.action.DISMISS_ALARM"
        const val ACTION_SNOOZE = "com.clock.android.action.SNOOZE_ALARM"
        const val EXTRA_ALARM_ID = AlarmReceiver.EXTRA_ALARM_ID
        const val EXTRA_TRIGGER_AT = AlarmReceiver.EXTRA_TRIGGER_AT
        const val EXTRA_IS_SNOOZE = AlarmReceiver.EXTRA_IS_SNOOZE
        const val EXTRA_VERIFIED = "verified"

        private const val NORMAL_TIMEOUT_MS = 10 * 60_000L
        private const val STEP_MS = 250L
        private const val MIN_VOLUME = 0.05f

        private val _ringingId = MutableStateFlow<Long?>(null)
        /** Id of the alarm currently ringing, or null. The ringing screen closes itself on null. */
        val ringingId: StateFlow<Long?> = _ringingId

        fun start(context: Context, id: Long, isSnooze: Boolean, triggerAt: Long) {
            ContextCompat.startForegroundService(
                context,
                Intent(context, AlarmService::class.java).setAction(ACTION_START)
                    .putExtra(EXTRA_ALARM_ID, id)
                    .putExtra(EXTRA_IS_SNOOZE, isSnooze)
                    .putExtra(EXTRA_TRIGGER_AT, triggerAt),
            )
        }

        fun dismiss(context: Context, verified: Boolean) {
            context.startService(Intent(context, AlarmService::class.java).setAction(ACTION_DISMISS).putExtra(EXTRA_VERIFIED, verified))
        }

        fun snooze(context: Context) {
            context.startService(Intent(context, AlarmService::class.java).setAction(ACTION_SNOOZE))
        }
    }
}
