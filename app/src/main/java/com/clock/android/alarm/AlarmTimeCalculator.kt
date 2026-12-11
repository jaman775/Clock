package com.clock.android.alarm

import com.clock.android.data.AlarmEntity
import com.clock.android.data.ScheduleType
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZonedDateTime

/**
 * Pure, side-effect-free schedule math (unit-tested on the JVM).
 *
 * Alarms are wall-clock based: "07:00" means 07:00 in whatever time zone the device is
 * currently in. DST gaps shift the alarm forward by the gap length (02:30 -> 03:30);
 * DST overlaps use the earlier of the two instants.
 */
object AlarmTimeCalculator {
    private const val ALL_DAYS = 0x7F
    private const val SCAN_DAYS = 800L

    /** First occurrence strictly after [now], or null if the alarm will never ring again. */
    fun nextTrigger(alarm: AlarmEntity, now: ZonedDateTime): ZonedDateTime? {
        val time = LocalTime.of(alarm.hour, alarm.minute)
        val start = now.toLocalDate()
        val dates = parseDates(alarm.specificDates)
        for (offset in 0..SCAN_DAYS) {
            val date = start.plusDays(offset)
            if (!matches(alarm, date, dates)) continue
            val candidate = ZonedDateTime.of(date, time, now.zone)
            if (candidate.isAfter(now)) return candidate
        }
        return null
    }

    private fun matches(a: AlarmEntity, date: LocalDate, dates: Set<Long>): Boolean = when (a.scheduleType) {
        ScheduleType.ONCE -> true
        ScheduleType.WEEKLY -> weekdayMatches(a.daysMask, date)
        ScheduleType.SPECIFIC_DATES -> date.toEpochDay() in dates
        ScheduleType.DATE_RANGE -> {
            val s = a.rangeStartEpochDay
            val e = a.rangeEndEpochDay
            s != null && e != null && date.toEpochDay() in s..e && weekdayMatches(a.daysMask, date)
        }
    }

    private fun weekdayMatches(mask: Int, date: LocalDate): Boolean {
        val effective = if ((mask and ALL_DAYS) == 0) ALL_DAYS else mask
        return ((effective shr (date.dayOfWeek.value - 1)) and 1) == 1
    }

    fun parseDates(csv: String): Set<Long> =
        csv.split(',').mapNotNull { it.trim().toLongOrNull() }.toSet()

    fun formatDates(days: Collection<Long>): String = days.sorted().joinToString(",")
}
