package com.clock.android

/** Pure formatting helpers (unit-tested, no Android dependencies). */
object Fmt {
    val weekdayShort = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")
    val weekdayLong = listOf("Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday", "Sunday")

    fun two(v: Int) = v.toString().padStart(2, '0')

    fun clock(hour: Int, minute: Int, use24h: Boolean, second: Int? = null): String {
        val s = if (second != null) ":${two(second)}" else ""
        if (use24h) return "${two(hour)}:${two(minute)}$s"
        val h = if (hour % 12 == 0) 12 else hour % 12
        return "$h:${two(minute)}$s ${if (hour < 12) "AM" else "PM"}"
    }

    /** "Once", "Every day", "Weekdays", "Weekends" or "Mon, Wed". Days are ISO weekdays. */
    fun daysSummary(days: Set<Int>): String {
        if (days.isEmpty()) return "Once"
        if (days.size == 7) return "Every day"
        val sorted = days.sorted()
        if (sorted == listOf(1, 2, 3, 4, 5)) return "Weekdays"
        if (sorted == listOf(6, 7)) return "Weekends"
        return sorted.joinToString(", ") { weekdayShort[it - 1] }
    }

    /** "3 h 20 min", "45 min", "less than a minute". */
    fun describeDuration(ms: Long): String {
        val totalMin = ((ms / 1000) + 59) / 60
        if (totalMin <= 0) return "less than a minute"
        val h = totalMin / 60
        val m = totalMin % 60
        return when {
            h == 0L -> "$m min"
            m == 0L -> "$h h"
            else -> "$h h $m min"
        }
    }

    /** Countdown display; rounds up so 0:00 only shows when finished. */
    fun timer(ms: Long): String {
        val secs = (ms + 999) / 1000
        val h = secs / 3600
        val m = (secs % 3600) / 60
        val s = secs % 60
        return if (h > 0) "$h:${two(m.toInt())}:${two(s.toInt())}" else "${two(m.toInt())}:${two(s.toInt())}"
    }

    /** mm:ss.cc or h:mm:ss.cc */
    fun stopwatch(ms: Long): String {
        val h = ms / 3_600_000
        val m = (ms % 3_600_000) / 60_000
        val s = (ms % 60_000) / 1000
        val cs = (ms % 1000) / 10
        val base = "${two(m.toInt())}:${two(s.toInt())}.${two(cs.toInt())}"
        return if (h > 0) "$h:$base" else base
    }
}
