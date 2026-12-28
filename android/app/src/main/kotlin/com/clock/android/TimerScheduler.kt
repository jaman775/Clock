package com.clock.android

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat

/** Exact timer completion alarms. Persisted natively so they survive a reboot. */
object ExactAlarms {
    fun set(ctx: Context, atMs: Long, pi: PendingIntent) {
        val am = ctx.getSystemService(AlarmManager::class.java)
        if (am.canScheduleExactAlarms()) {
            am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, atMs, pi)
        } else {
            // Without the permission the system may delay delivery by a few minutes.
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, atMs, pi)
        }
    }
}

object TimerScheduler {
    const val ACTION_FIRED = "com.clock.android.TIMER_FIRED"
    const val ACTION_DISMISS = "com.clock.android.TIMER_DISMISS"
    const val EXTRA_ID = "timer_id"
    const val EXTRA_LABEL = "timer_label"
    private const val REQUEST_BASE = 1_500_000_000

    private fun pi(ctx: Context, id: Int, label: String): PendingIntent = PendingIntent.getBroadcast(
        ctx, REQUEST_BASE + id,
        Intent(ctx, TimerReceiver::class.java).setAction(ACTION_FIRED)
            .putExtra(EXTRA_ID, id).putExtra(EXTRA_LABEL, label),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )

    fun schedule(ctx: Context, id: Int, endAtMs: Long, label: String) {
        AlarmStore.setTimer(ctx, id, endAtMs, label)
        ExactAlarms.set(ctx, endAtMs, pi(ctx, id, label))
        showRunning(ctx, id, endAtMs, label)
    }

    fun cancel(ctx: Context, id: Int) {
        AlarmStore.setTimer(ctx, id, null)
        ctx.getSystemService(AlarmManager::class.java).cancel(pi(ctx, id, ""))
        val nm = ctx.getSystemService(android.app.NotificationManager::class.java)
        nm.cancel(TimerReceiver.notificationId(id))
        nm.cancel(runningNotificationId(id))
    }

    fun runningNotificationId(timerId: Int) = 9000 + (timerId % 1000)

    /**
     * Silent, ongoing notification that counts down to [endAtMs] (the system draws the
     * countdown, so the app does not need to run). Removed when the timer is paused, reset,
     * deleted or finished.
     */
    fun showRunning(ctx: Context, id: Int, endAtMs: Long, label: String) {
        if (endAtMs <= System.currentTimeMillis()) return
        Notifications.ensureChannels(ctx)
        val open = PendingIntent.getActivity(
            ctx, 3, Intent(ctx, MainActivity::class.java).putExtra("tab", 1),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val n = NotificationCompat.Builder(ctx, Notifications.CHANNEL_TIMER_RUNNING)
            .setSmallIcon(R.drawable.ic_stat_alarm)
            .setColor(ctx.getColor(R.color.notification_accent))
            .setContentTitle(label.ifEmpty { Notifications.str(ctx, R.string.timer_title) })
            .setContentText(Notifications.str(ctx, R.string.timer_running))
            .setWhen(endAtMs)
            .setShowWhen(true)
            .setUsesChronometer(true)
            .setChronometerCountDown(true)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setContentIntent(open)
            .build()
        ctx.getSystemService(android.app.NotificationManager::class.java).notify(runningNotificationId(id), n)
    }

    /** Re-posts running notifications, e.g. after the app language changed. */
    fun refreshRunningNotifications(ctx: Context) {
        AlarmStore.timers(ctx).forEach { (id, t) -> showRunning(ctx, id, t.first, t.second) }
    }

    fun rescheduleAll(ctx: Context) {
        val now = System.currentTimeMillis()
        AlarmStore.timers(ctx).forEach { (id, t) ->
            val (endAt, label) = t
            // A timer that finished while the device was off is announced immediately.
            ExactAlarms.set(ctx, if (endAt > now) endAt else now + 1_000, pi(ctx, id, label))
            showRunning(ctx, id, endAt, label) // notifications do not survive a reboot
        }
    }
}
