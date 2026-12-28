package com.clock.android

import android.app.AlarmManager
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import java.time.ZonedDateTime

/** Bedtime reminder: one notification at a configured time on selected weekdays. */
object ReminderScheduler {
    private const val ACTION = "com.clock.android.BEDTIME_REMINDER"
    private const val REQUEST_CODE = 1_700_000_000

    private fun pi(ctx: Context) = PendingIntent.getBroadcast(
        ctx, REQUEST_CODE, Intent(ctx, ReminderReceiver::class.java).setAction(ACTION),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )

    fun configure(ctx: Context, json: String) {
        AlarmStore.saveReminder(ctx, json)
        reschedule(ctx)
    }

    fun reschedule(ctx: Context) {
        ctx.getSystemService(AlarmManager::class.java).cancel(pi(ctx))
        val cfg = AlarmStore.reminder(ctx) ?: return
        if (!cfg.optBoolean("enabled", false)) return
        val daysArr = cfg.optJSONArray("days") ?: return
        val days = (0 until daysArr.length()).map { daysArr.getInt(it) }.toSet()
        if (days.isEmpty()) return
        val next = NextTrigger.compute(cfg.getInt("hour"), cfg.getInt("minute"), days, ZonedDateTime.now()) ?: return
        ExactAlarms.set(ctx, next.toInstant().toEpochMilli(), pi(ctx))
    }

    fun show(ctx: Context) {
        Notifications.ensureChannels(ctx)
        val open = PendingIntent.getActivity(
            ctx, 4, Intent(ctx, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val n = NotificationCompat.Builder(ctx, Notifications.CHANNEL_BEDTIME)
            .setSmallIcon(R.drawable.ic_stat_alarm)
            .setColor(ctx.getColor(R.color.notification_accent))
            // Text comes from resources (not from the saved JSON) so it follows the app language.
            .setContentTitle(Notifications.str(ctx, R.string.bedtime_title))
            .setContentText(Notifications.str(ctx, R.string.bedtime_body))
            .setStyle(NotificationCompat.BigTextStyle().bigText(Notifications.str(ctx, R.string.bedtime_body)))
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setAutoCancel(true)
            .setContentIntent(open)
            .build()
        ctx.getSystemService(NotificationManager::class.java).notify(8001, n)
    }
}

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        ReminderScheduler.show(context)
        ReminderScheduler.reschedule(context) // arm the next occurrence
    }
}
