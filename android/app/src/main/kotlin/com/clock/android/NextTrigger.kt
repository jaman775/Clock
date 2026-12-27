package com.clock.android

import java.time.ZonedDateTime

/**
 * Pure next-occurrence calculation, mirrored by `computeNextTrigger` in Dart
 * (lib/features/alarm/domain/alarm_schedule.dart). Days are ISO weekdays
 * (Monday = 1 ... Sunday = 7). An empty set means "one-time alarm".
 */
object NextTrigger {
    fun compute(hour: Int, minute: Int, days: Set<Int>, from: ZonedDateTime): ZonedDateTime? {
        for (offset in 0..7) {
            val candidate = from.toLocalDate().plusDays(offset.toLong())
                .atTime(hour, minute).atZone(from.zone)
            if (!candidate.isAfter(from)) continue
            if (days.isEmpty() || days.contains(candidate.dayOfWeek.value)) return candidate
        }
        return null
    }
}
