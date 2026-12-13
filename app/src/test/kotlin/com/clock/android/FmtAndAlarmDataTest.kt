package com.clock.android

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Test

class FmtAndAlarmDataTest {
    @Test fun twelveAndTwentyFourHour() {
        assertEquals("12:05 AM", Fmt.clock(0, 5, false))
        assertEquals("1:05 PM", Fmt.clock(13, 5, false))
        assertEquals("13:05", Fmt.clock(13, 5, true))
        assertEquals("13:05:09", Fmt.clock(13, 5, true, 9))
    }

    @Test fun repeatDaySummary() {
        assertEquals("Once", Fmt.daysSummary(emptySet()))
        assertEquals("Every day", Fmt.daysSummary((1..7).toSet()))
        assertEquals("Weekdays", Fmt.daysSummary(setOf(1, 2, 3, 4, 5)))
        assertEquals("Weekends", Fmt.daysSummary(setOf(6, 7)))
        assertEquals("Mon, Wed", Fmt.daysSummary(setOf(3, 1)))
    }

    @Test fun durationsAndTimers() {
        assertEquals("less than a minute", Fmt.describeDuration(0))
        assertEquals("1 min", Fmt.describeDuration(10_000))
        assertEquals("45 min", Fmt.describeDuration(45 * 60_000L))
        assertEquals("3 h 20 min", Fmt.describeDuration((3 * 60 + 20) * 60_000L))
        assertEquals("01:00", Fmt.timer(59_500))
        assertEquals("1:00:00", Fmt.timer(3_600_000))
        assertEquals("01:23.45", Fmt.stopwatch(83_450))
    }

    @Test fun alarmJsonRoundTrip() {
        val a = AlarmData(4, 5, 9, "x", setOf(2, 4), false, "text", "content://a/b", false, false, 20, false)
        assertEquals(a, AlarmData.fromJson(JSONObject(a.toJson().toString())))
    }

    @Test fun alarmJsonDefaultsForMissingFields() {
        val a = AlarmData.fromJson(JSONObject("{\"id\":1,\"hour\":7,\"minute\":0}"))
        assertEquals("normal", a.mode)
        assertEquals(true, a.enabled)
        assertEquals(emptySet<Int>(), a.days)
        assertEquals(10, a.snoozeMinutes)
    }
}
