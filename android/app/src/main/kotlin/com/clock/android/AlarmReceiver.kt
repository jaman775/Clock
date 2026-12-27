package com.clock.android

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.core.content.ContextCompat
import java.time.ZonedDateTime

/** Receives the AlarmManager broadcast and starts the foreground ringing service. */
class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val id = intent.getIntExtra(AlarmScheduler.EXTRA_ALARM_ID, -1)
        val isSnooze = intent.getBooleanExtra(AlarmScheduler.EXTRA_IS_SNOOZE, false)
        val alarm = AlarmStore.get(context, id)
        if (alarm == null) {
            Log.w("AlarmReceiver", "Alarm $id no longer exists")
            return
        }
        if (isSnooze) AlarmStore.setSnoozeUntil(context, id, null)
        if (alarm.days.isEmpty()) {
            // One-time alarm: it has fired, so it switches itself off.
            AlarmStore.setArmedAt(context, id, null)
            AlarmStore.update(context, alarm.copy(enabled = false))
        } else if (!isSnooze) {
            // Repeating alarm: arm the next occurrence straight away.
            AlarmScheduler.schedule(context, alarm, ZonedDateTime.now())
        }
        // Starting a foreground service from an alarm-clock broadcast is permitted.
        ContextCompat.startForegroundService(context, AlarmService.startIntent(context, id))
        ClockWidgets.updateAll(context)
    }
}
