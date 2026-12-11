package com.clock.android.alarm

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import com.clock.android.data.AlarmEntity
import com.clock.android.ui.MainActivity

/**
 * Thin wrapper over AlarmManager. Contains no schedule math (see [AlarmTimeCalculator]).
 *
 * The ring itself uses setAlarmClock(): exempt from Doze, shown by the system as the
 * "next alarm", and it does not need the exact-alarm permission.
 * Each alarm owns up to three PendingIntents, distinguished by data URI:
 *   clock://regular/<id>, clock://snooze/<id>, clock://pre/<id>
 */
class AlarmScheduler(private val context: Context) {
    private val am = context.getSystemService(AlarmManager::class.java)

    fun scheduleRegular(alarm: AlarmEntity, at: Long) {
        am.setAlarmClock(AlarmManager.AlarmClockInfo(at, showPendingIntent()), pi(KIND_REGULAR, alarm.id, at, false, create = true)!!)
        if (alarm.preAlarmMinutes > 0) schedulePre(alarm, at) else cancel(KIND_PRE, alarm.id)
    }

    fun scheduleSnooze(alarm: AlarmEntity, at: Long) {
        am.setAlarmClock(AlarmManager.AlarmClockInfo(at, showPendingIntent()), pi(KIND_SNOOZE, alarm.id, at, true, create = true)!!)
    }

    fun cancelRegular(id: Long) { cancel(KIND_REGULAR, id); cancel(KIND_PRE, id) }
    fun cancelSnooze(id: Long) = cancel(KIND_SNOOZE, id)
    fun cancelAll(id: Long) { cancelRegular(id); cancelSnooze(id) }

    private fun schedulePre(alarm: AlarmEntity, at: Long) {
        val preAt = at - alarm.preAlarmMinutes * 60_000L
        if (preAt <= System.currentTimeMillis()) { cancel(KIND_PRE, alarm.id); return }
        val p = pi(KIND_PRE, alarm.id, at, false, create = true)!!
        if (am.canScheduleExactAlarms()) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, preAt, p)
        else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, preAt, p) // inexact fallback is fine for a heads-up
    }

    private fun cancel(kind: String, id: Long) {
        pi(kind, id, 0, false, create = false)?.let { am.cancel(it); it.cancel() }
    }

    private fun pi(kind: String, id: Long, triggerAt: Long, snooze: Boolean, create: Boolean): PendingIntent? {
        val intent = Intent(context, AlarmReceiver::class.java).apply {
            action = if (kind == KIND_PRE) AlarmReceiver.ACTION_PRE else AlarmReceiver.ACTION_FIRE
            data = Uri.parse("clock://$kind/$id")
            putExtra(AlarmReceiver.EXTRA_ALARM_ID, id)
            putExtra(AlarmReceiver.EXTRA_TRIGGER_AT, triggerAt)
            putExtra(AlarmReceiver.EXTRA_IS_SNOOZE, snooze)
        }
        val flags = PendingIntent.FLAG_IMMUTABLE or
            if (create) PendingIntent.FLAG_UPDATE_CURRENT else PendingIntent.FLAG_NO_CREATE
        return PendingIntent.getBroadcast(context, 0, intent, flags)
    }

    private fun showPendingIntent() = PendingIntent.getActivity(
        context, 0, Intent(context, MainActivity::class.java),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    private companion object {
        const val KIND_REGULAR = "regular"
        const val KIND_SNOOZE = "snooze"
        const val KIND_PRE = "pre"
    }
}
