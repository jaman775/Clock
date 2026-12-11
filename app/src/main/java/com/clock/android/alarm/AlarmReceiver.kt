package com.clock.android.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.clock.android.clockApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/** Not exported: only our own PendingIntents (created in [AlarmScheduler]) can reach it. */
class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val id = intent.getLongExtra(EXTRA_ALARM_ID, -1L)
        if (id < 0) return
        val triggerAt = intent.getLongExtra(EXTRA_TRIGGER_AT, 0L)
        when (intent.action) {
            ACTION_FIRE -> AlarmService.start(context, id, intent.getBooleanExtra(EXTRA_IS_SNOOZE, false), triggerAt)
            ACTION_PRE -> {
                val pending = goAsync()
                CoroutineScope(Dispatchers.IO).launch {
                    try {
                        val alarm = context.clockApp.repository.get(id)
                        if (alarm != null && alarm.enabled) NotificationHelper.upcoming(context, alarm, triggerAt)
                    } finally { pending.finish() }
                }
            }
        }
    }

    companion object {
        const val ACTION_FIRE = "com.clock.android.action.FIRE"
        const val ACTION_PRE = "com.clock.android.action.PRE_ALARM"
        const val EXTRA_ALARM_ID = "alarm_id"
        const val EXTRA_TRIGGER_AT = "trigger_at"
        const val EXTRA_IS_SNOOZE = "is_snooze"
    }
}
