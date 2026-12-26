package com.clock.android

import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat

class TimerReceiver : BroadcastReceiver() {
    companion object {
        fun notificationId(timerId: Int) = 7000 + (timerId % 1000)
    }

    override fun onReceive(context: Context, intent: Intent) {
        val id = intent.getIntExtra(TimerScheduler.EXTRA_ID, -1)
        val nm = context.getSystemService(NotificationManager::class.java)
        if (intent.action == TimerScheduler.ACTION_DISMISS) {
            nm.cancel(notificationId(id))
            return
        }
        Notifications.ensureChannels(context)
        AlarmStore.setTimer(context, id, null)
        nm.cancel(TimerScheduler.runningNotificationId(id)) // the countdown is over
        val label = intent.getStringExtra(TimerScheduler.EXTRA_LABEL).orEmpty()
        val open = PendingIntent.getActivity(
            context, 3, Intent(context, MainActivity::class.java).putExtra("tab", 1),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val dismiss = PendingIntent.getBroadcast(
            context, 7000 + id,
            Intent(context, TimerReceiver::class.java).setAction(TimerScheduler.ACTION_DISMISS)
                .putExtra(TimerScheduler.EXTRA_ID, id),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val n = NotificationCompat.Builder(context, Notifications.CHANNEL_TIMER)
            .setSmallIcon(R.drawable.ic_stat_alarm)
            .setColor(context.getColor(R.color.notification_accent))
            .setContentTitle(Notifications.str(context, R.string.timer_done))
            // The timer's name when it has one, otherwise a short sentence.
            .setContentText(label.ifEmpty { Notifications.str(context, R.string.timer_done_text) })
            .setStyle(NotificationCompat.BigTextStyle().bigText(label.ifEmpty { Notifications.str(context, R.string.timer_done_text) }))
            .setWhen(System.currentTimeMillis())
            .setShowWhen(true)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setAutoCancel(true)
            .setTimeoutAfter(10 * 60_000L) // do not leave a stale "finished" notification forever
            .setContentIntent(open)
            .addAction(0, Notifications.str(context, R.string.action_dismiss), dismiss)
            .build()
        nm.notify(notificationId(id), n)
    }
}
