package com.clock.android

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test
import java.time.ZoneId
import java.time.ZonedDateTime

class NextTriggerTest {
    private val utc = ZoneId.of("UTC")
    private fun at(y: Int, m: Int, d: Int, h: Int, min: Int, s: Int = 0) =
        ZonedDateTime.of(y, m, d, h, min, s, 0, utc)

    @Test fun oneTimeLaterToday() {
        val t = NextTrigger.compute(7, 30, emptySet(), at(2026, 12, 12, 6, 0))
        assertEquals(at(2026, 12, 12, 7, 30), t)
    }

    @Test fun oneTimeAlreadyPassedGoesToTomorrow() {
        val t = NextTrigger.compute(7, 30, emptySet(), at(2026, 12, 12, 8, 0))
        assertEquals(at(2026, 12, 13, 7, 30), t)
    }

    @Test fun exactSameInstantIsNotReused() {
        val t = NextTrigger.compute(7, 30, emptySet(), at(2026, 12, 12, 7, 30))
        assertEquals(at(2026, 12, 13, 7, 30), t)
    }

    @Test fun weekdaysSkipWeekend() {
        // 2026-12-11 is a Friday; next weekday alarm is Monday the 14th.
        val t = NextTrigger.compute(7, 0, setOf(1, 2, 3, 4, 5), at(2026, 12, 11, 18, 0))
        assertEquals(at(2026, 12, 14, 7, 0), t)
    }

    @Test fun sameWeekdayNextWeek() {
        // Monday 2026-12-14 after 09:00 with a Monday-only alarm -> next Monday.
        val t = NextTrigger.compute(9, 0, setOf(1), at(2026, 12, 14, 10, 0))
        assertNotNull(t)
        assertEquals(at(2026, 12, 21, 9, 0), t)
    }
}
