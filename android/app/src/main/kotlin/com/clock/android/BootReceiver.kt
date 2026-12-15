package com.clock.android

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log

/**
 * Re-arms alarms, snoozes, timers and the bedtime reminder after a reboot, app update,
 * manual clock change, time-zone change, or when the exact-alarm permission changes.
 * Alarms are stored as wall-clock times, so they are recomputed for the new zone.
 *
 * Note: BOOT_COMPLETED is delivered after the first unlock; alarms do not ring
 * between a reboot and the first unlock (we do not use direct-boot storage).
 */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        Log.i("BootReceiver", "Re-arming after ${intent.action}")
        AlarmScheduler.rescheduleAll(context)
        TimerScheduler.rescheduleAll(context)
        ReminderScheduler.reschedule(context)
        ClockWidgets.updateAll(context)
    }
}
