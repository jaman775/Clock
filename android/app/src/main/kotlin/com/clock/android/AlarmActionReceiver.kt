package com.clock.android

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** Handles the Stop / Snooze buttons of the ringing notification (normal alarms only). */
class AlarmActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val id = intent.getIntExtra(AlarmScheduler.EXTRA_ALARM_ID, -1)
        val alarm = AlarmStore.get(context, id) ?: return
        // Challenge alarms never expose these actions; ignore a stray/forged intent.
        if (alarm.isChallenge) return
        when (intent.action) {
            AlarmService.ACTION_STOP -> AlarmService.stopRinging(context, id)
            AlarmService.ACTION_SNOOZE -> AlarmService.snooze(context, id)
        }
    }
}
