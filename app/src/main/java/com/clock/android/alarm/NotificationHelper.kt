package com.clock.android.alarm

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import com.clock.android.R
import com.clock.android.data.AlarmEntity
import com.clock.android.data.DismissMode
import com.clock.android.ui.MainActivity
import com.clock.android.ui.RingingActivity
import com.clock.android.util.ClockFormat

object NotificationHelper {
    const val CH_RINGING = "alarm_ringing"
    const val CH_UPCOMING = "alarm_upcoming"
    const val CH_MISSED = "alarm_missed"
    const val ID_RINGING = 1001

    fun upcomingId(alarmId: Long) = 10_000 + (alarmId % 10_000).toInt()
    private fun missedId(alarmId: Long) = 20_000 + (alarmId % 10_000).toInt()

    fun createChannels(context: Context) {
        val nm = context.getSystemService(NotificationManager::class.java)
        val ringing = NotificationChannel(CH_RINGING, context.getString(R.string.channel_ringing), NotificationManager.IMPORTANCE_HIGH).apply {
            setSound(null, null)        // the service plays the sound on the alarm stream
            enableVibration(false)      // the service vibrates
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        }
        val upcoming = NotificationChannel(CH_UPCOMING, context.getString(R.string.channel_upcoming), NotificationManager.IMPORTANCE_LOW)
        val missed = NotificationChannel(CH_MISSED, context.getString(R.string.channel_missed), NotificationManager.IMPORTANCE_DEFAULT)
        nm.createNotificationChannels(listOf(ringing, upcoming, missed))
    }

    private val flags = PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT

    /**
     * Ringing notification. Snooze/Stop actions exist ONLY for NORMAL alarms. For challenge alarms
     * (and the placeholder shown before the alarm is loaded) there are no actions at all, so a
     * notification can never bypass a challenge.
     */
    fun ringing(context: Context, alarm: AlarmEntity?): Notification {
        val open = PendingIntent.getActivity(
            context, 0,
            Intent(context, RingingActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            flags,
        )
        val b = NotificationCompat.Builder(context, CH_RINGING)
            .setSmallIcon(R.drawable.ic_alarm)
            .setContentTitle(alarm?.label?.ifBlank { null } ?: context.getString(R.string.alarm_default_label))
            .setContentText(alarm?.let { ClockFormat.time(context, it.hour, it.minute) } ?: "")
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setOngoing(true)
            .setAutoCancel(false)
            .setOnlyAlertOnce(true)
            .setContentIntent(open)
            .setFullScreenIntent(open, true)
        if (alarm?.dismissMode == DismissMode.NORMAL) {
            b.addAction(0, context.getString(R.string.snooze), serviceAction(context, AlarmService.ACTION_SNOOZE))
            b.addAction(0, context.getString(R.string.stop), serviceAction(context, AlarmService.ACTION_DISMISS))
        }
        return b.build()
    }

    private fun serviceAction(context: Context, action: String): PendingIntent {
        val intent = Intent(context, AlarmService::class.java).setAction(action)
        if (action == AlarmService.ACTION_DISMISS) intent.putExtra(AlarmService.EXTRA_VERIFIED, true)
        return PendingIntent.getService(context, action.hashCode(), intent, flags)
    }

    fun upcoming(context: Context, alarm: AlarmEntity, triggerAt: Long) {
        val open = PendingIntent.getActivity(context, 0, Intent(context, MainActivity::class.java), flags)
        val hm = java.time.Instant.ofEpochMilli(triggerAt).atZone(java.time.ZoneId.systemDefault())
        val n = NotificationCompat.Builder(context, CH_UPCOMING)
            .setSmallIcon(R.drawable.ic_alarm)
            .setContentTitle(alarm.label.ifBlank { context.getString(R.string.alarm_default_label) })
            .setContentText(context.getString(R.string.upcoming_alarm, ClockFormat.time(context, hm.hour, hm.minute)))
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setAutoCancel(true)
            .setContentIntent(open)
            .setTimeoutAfter(maxOf(60_000L, triggerAt - System.currentTimeMillis()))
            .build()
        context.getSystemService(NotificationManager::class.java).notify(upcomingId(alarm.id), n)
    }

    fun cancelUpcoming(context: Context, alarmId: Long) {
        context.getSystemService(NotificationManager::class.java).cancel(upcomingId(alarmId))
    }

    fun missed(context: Context, alarm: AlarmEntity) {
        val open = PendingIntent.getActivity(context, 0, Intent(context, MainActivity::class.java), flags)
        val n = NotificationCompat.Builder(context, CH_MISSED)
            .setSmallIcon(R.drawable.ic_alarm)
            .setContentTitle(context.getString(R.string.missed_alarm))
            .setContentText("${alarm.label.ifBlank { context.getString(R.string.alarm_default_label) }} · ${ClockFormat.time(context, alarm.hour, alarm.minute)}")
            .setAutoCancel(true)
            .setContentIntent(open)
            .build()
        context.getSystemService(NotificationManager::class.java).notify(missedId(alarm.id), n)
    }
}
