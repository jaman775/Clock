package com.clock.android

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TimerStopwatchBedtimeTest {
    // ---------- timers ----------
    private val base = TimerItem(1, 5 * 60_000L)

    @Test fun startSetsEndTimeAndRemainingCountsDown() {
        val t = TimerOps.start(base, 1_000)
        assertEquals(TimerItem.RUNNING, t.status)
        assertEquals(1_000 + 300_000L, t.endAtMs)
        assertEquals(180_000L, TimerOps.remaining(t, 121_000))
    }

    @Test fun pauseKeepsRemainingAndResumeReschedules() {
        val running = TimerOps.start(base, 0)
        val paused = TimerOps.pause(running, 60_000)
        assertEquals(TimerItem.PAUSED, paused.status)
        assertEquals(240_000L, TimerOps.remaining(paused, 10_000_000))
        val resumed = TimerOps.start(paused, 100_000)
        assertEquals(340_000L, resumed.endAtMs)
    }

    @Test fun tickFinishesExpiredTimers() {
        val running = TimerOps.start(TimerItem(1, 30_000), 0)
        assertEquals(TimerItem.RUNNING, TimerOps.tick(running, 29_999).status)
        val done = TimerOps.tick(running, 31_000)
        assertEquals(TimerItem.FINISHED, done.status)
        assertEquals(0L, TimerOps.remaining(done, 99_999))
    }

    @Test fun resetAndRestart() {
        val reset = TimerOps.reset(TimerOps.pause(TimerOps.start(base, 0), 1_000))
        assertEquals(TimerItem.IDLE, reset.status)
        assertEquals(base.durationMs, reset.remainingMs)
        val finished = TimerOps.tick(TimerOps.start(base, 0), 400_000)
        assertEquals(base.durationMs, TimerOps.remaining(TimerOps.start(finished, 500_000).copy(endAtMs = null, status = TimerItem.PAUSED), 0))
    }

    @Test fun timerJsonRoundTrip() {
        val t = TimerOps.start(base.copy(label = "tea"), 5)
        assertEquals(t, TimerItem.fromJson(org.json.JSONObject(t.toJson().toString())))
    }

    // ---------- stopwatch ----------
    @Test fun stopwatchAccumulatesAndIgnoresPausedTime() {
        var s = StopwatchState().start(1_000)
        s = s.pause(2_500)
        assertEquals(1_500L, s.elapsed(99_000))
        s = s.start(10_000)
        assertEquals(2_000L, s.elapsed(10_500))
    }

    @Test fun lapsAndExtremes() {
        var s = StopwatchState().start(0)
        s = s.lap(1_000).lap(3_500).lap(4_000).lap(6_000)
        val laps = buildLaps(s.laps)
        assertEquals(listOf(1_000L, 2_500L, 500L, 2_000L), laps.map { it.splitMs })
        val (fast, slow) = lapExtremes(laps)
        assertEquals(3, fast)
        assertEquals(2, slow)
        assertEquals(null to null, lapExtremes(buildLaps(listOf(1_000L))))
        assertEquals(null to null, lapExtremes(buildLaps(listOf(1_000L, 2_000L))))
    }

    @Test fun lapIgnoredWhilePausedResetClears() {
        assertTrue(StopwatchState().lap(5).laps.isEmpty())
        val s = StopwatchState().start(0).lap(10).reset()
        assertFalse(s.running)
        assertEquals(0L, s.elapsed(100))
    }

    @Test fun stopwatchJsonRoundTripKeepsRunning() {
        val s = StopwatchState().start(1_000).lap(1_500)
        val back = StopwatchState.fromJson(org.json.JSONObject(s.toJson().toString()))
        assertEquals(s, back)
        assertEquals(3_000L, back.elapsed(4_000))
    }

    // ---------- bedtime ----------
    @Test fun plannedSleepAcrossMidnight() {
        assertEquals(480, plannedSleepMinutes(23, 0, 7, 0))
        assertEquals(420, plannedSleepMinutes(1, 0, 8, 0))
    }

    @Test fun reminderIsTheEveningBefore() {
        val r = computeReminderSchedule(23, 0, 7, 0, 30, setOf(1, 2, 3, 4, 5))
        assertEquals(22, r.hour); assertEquals(30, r.minute)
        assertEquals(setOf(7, 1, 2, 3, 4), r.days)
    }

    @Test fun leadTimeCrossingMidnightShiftsAnotherDay() {
        val r = computeReminderSchedule(0, 10, 8, 0, 30, setOf(1))
        assertEquals(23, r.hour); assertEquals(40, r.minute)
        assertEquals(setOf(7), r.days)
    }

    @Test fun bedtimeSettingsJsonRoundTrip() {
        val s = BedtimeSettings(reminderEnabled = true, wakeAlarmEnabled = true, wakeDays = setOf(2, 4))
        assertEquals(s, BedtimeSettings.fromJson(org.json.JSONObject(s.toJson().toString())))
    }

    // ---------- QR credential ----------
    @Test fun qrMatchingUsesExactContent() {
        assertTrue(QrCredential.matches("CLOCK-QR1:abc", "CLOCK-QR1:abc"))
        assertFalse(QrCredential.matches("CLOCK-QR1:abc", "CLOCK-QR1:abd"))
        assertFalse(QrCredential.matches("CLOCK-QR1:abc", ""))
        assertFalse(QrCredential.matches(null, "anything"))
    }

}
