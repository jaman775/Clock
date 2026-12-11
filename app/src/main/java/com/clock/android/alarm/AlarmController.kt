package com.clock.android.alarm

import android.content.Context
import com.clock.android.clockApp
import com.clock.android.data.AlarmEntity
import com.clock.android.data.DismissMode
import com.clock.android.data.HistoryOutcome
import com.clock.android.data.ScheduleType
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime

/** All alarm state transitions live here so UI, receivers and the service stay thin. */
class AlarmController(private val context: Context) {
    enum class Reason { BOOT, CLOCK_CHANGED, APP_START }

    private val repo = context.clockApp.repository
    private val scheduler = AlarmScheduler(context)

    suspend fun get(id: Long) = repo.get(id)

    // ---- UI-driven changes -------------------------------------------------

    suspend fun save(alarm: AlarmEntity) {
        val saved = if (alarm.id == 0L) {
            alarm.copy(id = repo.insert(alarm))
        } else {
            repo.update(alarm.copy(snoozeCount = 0, snoozedUntil = null))
            alarm
        }
        scheduler.cancelSnooze(saved.id)
        scheduleFromWallClock(saved, ZonedDateTime.now())
    }

    suspend fun setEnabled(id: Long, enabled: Boolean) {
        val fresh = repo.get(id) ?: return
        if (!enabled) scheduler.cancelSnooze(id)
        scheduleFromWallClock(fresh.copy(enabled = enabled), ZonedDateTime.now())
    }

    suspend fun delete(alarm: AlarmEntity) {
        scheduler.cancelAll(alarm.id)
        repo.delete(alarm)
    }

    // ---- System-driven recovery -------------------------------------------

    /**
     * AlarmManager forgets everything on reboot, and wall-clock alarms must be recomputed on
     * time / time-zone changes.
     *  - BOOT: re-arm the stored trigger time; overdue alarms are recorded as MISSED (Android 15
     *    forbids starting a media-playback foreground service from BOOT_COMPLETED, so we cannot ring late).
     *  - CLOCK_CHANGED / APP_START: recompute from the current wall clock.
     */
    suspend fun rescheduleAll(reason: Reason) {
        val nowMs = System.currentTimeMillis()
        val now = ZonedDateTime.now()
        for (a in repo.getAll()) {
            val snoozedUntil = a.snoozedUntil
            if (snoozedUntil != null) {
                if (snoozedUntil > nowMs) scheduler.scheduleSnooze(a, snoozedUntil)
                else {
                    repo.setSnooze(a.id, 0, null)
                    if (reason == Reason.BOOT) missed(a)
                }
            }
            if (!a.enabled) continue
            val stored = a.nextTriggerAt
            if (reason == Reason.BOOT && stored != null) {
                if (stored > nowMs) { scheduler.scheduleRegular(a, stored); continue }
                missed(a)
            }
            scheduleFromWallClock(a, now)
        }
    }

    // ---- Ringing lifecycle (called by AlarmService) -----------------------

    /** Bookkeeping at the moment an alarm fires; arms the next occurrence immediately. */
    suspend fun onFired(id: Long, isSnooze: Boolean, triggerAt: Long) {
        val a = repo.get(id) ?: return
        if (isSnooze) { repo.setSnooze(id, a.snoozeCount, null); return }
        scheduler.cancelSnooze(id)
        repo.setSnooze(id, 0, null)
        if (a.scheduleType == ScheduleType.ONCE) { repo.setSchedule(id, false, null); return }
        val baseMs = maxOf(System.currentTimeMillis(), triggerAt) + 1_000
        val base = Instant.ofEpochMilli(baseMs).atZone(ZoneId.systemDefault())
        val next = AlarmTimeCalculator.nextTrigger(a, base)
        if (next == null) {
            repo.setSchedule(id, false, null)
        } else {
            val at = next.toInstant().toEpochMilli()
            scheduler.scheduleRegular(a, at)
            repo.setSchedule(id, true, at)
        }
    }

    fun canSnooze(a: AlarmEntity) =
        a.dismissMode == DismissMode.NORMAL && (a.maxSnoozes < 0 || a.snoozeCount < a.maxSnoozes)

    suspend fun snooze(a: AlarmEntity) {
        val fresh = repo.get(a.id) ?: return
        val at = System.currentTimeMillis() + fresh.snoozeMinutes * 60_000L
        repo.setSnooze(fresh.id, fresh.snoozeCount + 1, at)
        scheduler.scheduleSnooze(fresh, at)
        repo.addHistory(fresh, HistoryOutcome.SNOOZED)
    }

    suspend fun onFinished(a: AlarmEntity, outcome: HistoryOutcome) {
        repo.addHistory(a, outcome)
        repo.setSnooze(a.id, 0, null)
        repo.clearChallenge(a.id)
        if (outcome == HistoryOutcome.MISSED) NotificationHelper.missed(context, a)
        val fresh = repo.get(a.id) ?: return
        if (outcome == HistoryOutcome.DISMISSED && fresh.autoDeleteAfterDismiss && !fresh.enabled) repo.delete(fresh)
    }

    // ---- helpers ------------------------------------------------------------

    private suspend fun missed(a: AlarmEntity) {
        repo.addHistory(a, HistoryOutcome.MISSED)
        NotificationHelper.missed(context, a)
    }

    private suspend fun scheduleFromWallClock(a: AlarmEntity, now: ZonedDateTime) {
        scheduler.cancelRegular(a.id)
        val next = if (a.enabled) AlarmTimeCalculator.nextTrigger(a, now) else null
        if (next == null) { repo.setSchedule(a.id, false, null); return }
        val at = next.toInstant().toEpochMilli()
        scheduler.scheduleRegular(a, at)
        repo.setSchedule(a.id, true, at)
    }
}
