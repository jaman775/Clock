package com.clock.android.alarm

import com.clock.android.data.AlarmEntity
import com.clock.android.data.ScheduleType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.ZonedDateTime
import org.junit.Test

class AlarmTimeCalculatorTest {
    private val utc = ZoneId.of("UTC")
    private val ny = ZoneId.of("America/New_York")

    // 2026-12-12 is a Saturday.
    private fun at(y: Int, m: Int, d: Int, h: Int, min: Int, zone: ZoneId = utc) =
        ZonedDateTime.of(LocalDateTime.of(y, m, d, h, min), zone)

    private fun alarm(
        hour: Int = 7, minute: Int = 0,
        type: ScheduleType = ScheduleType.ONCE,
        mask: Int = 0,
        dates: List<LocalDate> = emptyList(),
        range: Pair<LocalDate, LocalDate>? = null,
    ) = AlarmEntity(
        hour = hour, minute = minute, scheduleType = type, daysMask = mask,
        specificDates = AlarmTimeCalculator.formatDates(dates.map { it.toEpochDay() }),
        rangeStartEpochDay = range?.first?.toEpochDay(), rangeEndEpochDay = range?.second?.toEpochDay(),
    )

    @Test fun once_timeStillAheadToday_ringsToday() {
        val next = AlarmTimeCalculator.nextTrigger(alarm(), at(2026, 12, 12, 6, 0))
        assertEquals(at(2026, 12, 12, 7, 0), next)
    }

    @Test fun once_timePassed_ringsTomorrow() {
        val next = AlarmTimeCalculator.nextTrigger(alarm(), at(2026, 12, 12, 7, 0))
        assertEquals(at(2026, 12, 13, 7, 0), next) // strictly after "now"
    }

    @Test fun weekly_picksNextSelectedWeekday() {
        val monday = 1 shl 0
        val next = AlarmTimeCalculator.nextTrigger(alarm(type = ScheduleType.WEEKLY, mask = monday), at(2026, 12, 12, 10, 0))
        assertEquals(at(2026, 12, 14, 7, 0), next)
    }

    @Test fun weekly_emptyMaskMeansEveryDay() {
        val next = AlarmTimeCalculator.nextTrigger(alarm(type = ScheduleType.WEEKLY, mask = 0), at(2026, 12, 12, 10, 0))
        assertEquals(at(2026, 12, 13, 7, 0), next)
    }

    @Test fun specificDates_picksNextFutureDate() {
        val a = alarm(type = ScheduleType.SPECIFIC_DATES, dates = listOf(LocalDate.of(2026, 12, 20), LocalDate.of(2026, 12, 25)))
        assertEquals(at(2026, 12, 25, 7, 0), AlarmTimeCalculator.nextTrigger(a, at(2026, 12, 21, 0, 0)))
    }

    @Test fun specificDates_allInPast_returnsNull() {
        val a = alarm(type = ScheduleType.SPECIFIC_DATES, dates = listOf(LocalDate.of(2026, 12, 1)))
        assertNull(AlarmTimeCalculator.nextTrigger(a, at(2026, 12, 12, 0, 0)))
    }

    @Test fun dateRange_startsAtRangeStart() {
        val a = alarm(type = ScheduleType.DATE_RANGE, range = LocalDate.of(2026, 12, 14) to LocalDate.of(2026, 12, 16))
        assertEquals(at(2026, 12, 14, 7, 0), AlarmTimeCalculator.nextTrigger(a, at(2026, 12, 12, 0, 0)))
    }

    @Test fun dateRange_endsAfterLastDay() {
        val a = alarm(type = ScheduleType.DATE_RANGE, range = LocalDate.of(2026, 12, 14) to LocalDate.of(2026, 12, 16))
        assertNull(AlarmTimeCalculator.nextTrigger(a, at(2026, 12, 16, 8, 0)))
    }

    @Test fun dateRange_respectsWeekdayMask() {
        // Range Mon 14th - Sun 20th, only Fridays (bit 4) -> Fri 18th.
        val a = alarm(type = ScheduleType.DATE_RANGE, mask = 1 shl 4, range = LocalDate.of(2026, 12, 14) to LocalDate.of(2026, 12, 20))
        assertEquals(at(2026, 12, 18, 7, 0), AlarmTimeCalculator.nextTrigger(a, at(2026, 12, 12, 0, 0)))
    }

    @Test fun dst_springForwardGap_shiftsForward() {
        // 02:30 does not exist on 2027-03-14 in New York; java.time moves it to 03:30 EDT.
        val a = alarm(hour = 2, minute = 30, type = ScheduleType.WEEKLY, mask = 1 shl 6) // Sunday
        val next = AlarmTimeCalculator.nextTrigger(a, at(2027, 3, 13, 12, 0, ny))!!
        assertEquals(3, next.hour)
        assertEquals(30, next.minute)
        assertEquals(ZoneOffset.ofHours(-4), next.offset)
    }

    @Test fun dst_fallBackOverlap_usesEarlierInstant() {
        val a = alarm(hour = 1, minute = 30)
        val next = AlarmTimeCalculator.nextTrigger(a, at(2026, 10, 31, 12, 0, ny))!!
        assertEquals(ZoneOffset.ofHours(-4), next.offset) // first 01:30 (EDT), not the repeated one
    }

    @Test fun timeZoneChange_keepsWallClockTime() {
        val inUtc = AlarmTimeCalculator.nextTrigger(alarm(), at(2026, 12, 12, 0, 0, utc))!!
        val inNy = AlarmTimeCalculator.nextTrigger(alarm(), at(2026, 12, 12, 0, 0, ny))!!
        assertEquals(7, inNy.hour)
        assertNotEquals(inUtc.toInstant(), inNy.toInstant())
    }
}
