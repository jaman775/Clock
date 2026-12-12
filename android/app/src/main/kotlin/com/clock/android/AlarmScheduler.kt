package com.clock.android

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.util.Log
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime

/**
 * Alarm scheduling with AlarmManager.setAlarmClock().
 *
 * setAlarmClock is the platform's "this is a user-visible alarm" API: it is exact,
 * fires in Doze, and is exempt from the SCHEDULE_EXACT_ALARM permission. The system
 * also exposes it as the "next alarm" (status bar / lock screen / other launchers).
 */
object AlarmScheduler {
    private const val TAG = "AlarmScheduler"
    const val ACTION_ALARM = "com.clock.android.ALARM_FIRED"
    const val EXTRA_ALARM_ID = "alarm_id"
    const val EXTRA_IS_SNOOZE = "is_snooze"

    // Request codes: main = id, snooze = SNOOZE_OFFSET + id. Alarm ids stay far below 1e9.
    private const val SNOOZE_OFFSET = 1_000_000_000

    private fun alarmManager(ctx: Context) = ctx.getSystemService(AlarmManager::class.java)

    private fun pendingIntent(ctx: Context, id: Int, snooze: Boolean): PendingIntent {
        val intent = Intent(ctx, AlarmReceiver::class.java)
            .setAction(ACTION_ALARM)
            .putExtra(EXTRA_ALARM_ID, id)
            .putExtra(EXTRA_IS_SNOOZE, snooze)
        return PendingIntent.getBroadcast(
            ctx, if (snooze) SNOOZE_OFFSET + id else id, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun showIntent(ctx: Context): PendingIntent = PendingIntent.getActivity(
        ctx, 0, Intent(ctx, MainActivity::class.java),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )

    fun schedule(ctx: Context, alarm: AlarmData, now: ZonedDateTime = ZonedDateTime.now()) {
        val am = alarmManager(ctx)
        am.cancel(pendingIntent(ctx, alarm.id, false))
        if (!alarm.enabled) return
        val trigger = NextTrigger.compute(alarm.hour, alarm.minute, alarm.days, now) ?: return
        val atMs = trigger.toInstant().toEpochMilli()
        am.setAlarmClock(AlarmManager.AlarmClockInfo(atMs, showIntent(ctx)), pendingIntent(ctx, alarm.id, false))
        Log.i(TAG, "Alarm ${alarm.id} scheduled for $trigger")
    }

    fun scheduleSnooze(ctx: Context, alarm: AlarmData, atMs: Long) {
        AlarmStore.setSnoozeUntil(ctx, alarm.id, atMs)
        alarmManager(ctx).setAlarmClock(
            AlarmManager.AlarmClockInfo(atMs, showIntent(ctx)), pendingIntent(ctx, alarm.id, true)
        )
        Log.i(TAG, "Alarm ${alarm.id} snoozed until $atMs")
    }

    fun cancel(ctx: Context, id: Int) {
        val am = alarmManager(ctx)
        am.cancel(pendingIntent(ctx, id, false))
        am.cancel(pendingIntent(ctx, id, true))
        AlarmStore.setSnoozeUntil(ctx, id, null)
    }

    /** Re-arms every alarm (and pending snooze) from the native store. */
    fun rescheduleAll(ctx: Context) {
        val now = ZonedDateTime.now()
        val alarms = AlarmStore.loadAll(ctx)
        alarms.forEach { schedule(ctx, it, now) }
        val nowMs = System.currentTimeMillis()
        AlarmStore.snoozes(ctx).forEach { (id, atMs) ->
            val alarm = alarms.firstOrNull { it.id == id }
            if (alarm == null) {
                AlarmStore.setSnoozeUntil(ctx, id, null)
            } else {
                // A snooze that expired while the device was off rings right away.
                scheduleSnooze(ctx, alarm, if (atMs > nowMs) atMs else nowMs + 2_000)
            }
        }
        ClockWidgets.updateAll(ctx)
    }

    /** Epoch millis of the next time any alarm will ring, or null. */
    fun nextAlarmMillis(ctx: Context): Long? {
        val now = ZonedDateTime.now(ZoneId.systemDefault())
        val nowMs = System.currentTimeMillis()
        val candidates = mutableListOf<Long>()
        AlarmStore.loadAll(ctx).filter { it.enabled }.forEach { a ->
            NextTrigger.compute(a.hour, a.minute, a.days, now)?.let { candidates.add(it.toInstant().toEpochMilli()) }
        }
        AlarmStore.snoozes(ctx).values.filter { it > nowMs }.forEach { candidates.add(it) }
        return candidates.minOrNull()
    }

    @Suppress("unused")
    fun formatTrigger(ms: Long): String = Instant.ofEpochMilli(ms).toString()
}
