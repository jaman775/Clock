package com.clock.android

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent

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
    }

    fun cancel(ctx: Context, id: Int) {
        AlarmStore.setTimer(ctx, id, null)
        ctx.getSystemService(AlarmManager::class.java).cancel(pi(ctx, id, ""))
        ctx.getSystemService(android.app.NotificationManager::class.java).cancel(TimerReceiver.notificationId(id))
    }

    fun rescheduleAll(ctx: Context) {
        val now = System.currentTimeMillis()
        AlarmStore.timers(ctx).forEach { (id, t) ->
            val (endAt, label) = t
            // A timer that finished while the device was off is announced immediately.
            ExactAlarms.set(ctx, if (endAt > now) endAt else now + 1_000, pi(ctx, id, label))
        }
    }
}
