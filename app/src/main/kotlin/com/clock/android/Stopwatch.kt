package com.clock.android

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

data class Lap(val number: Int, val totalMs: Long, val splitMs: Long)

/** Converts cumulative lap totals to laps with per-lap splits. */
fun buildLaps(totals: List<Long>): List<Lap> {
    var previous = 0L
    return totals.mapIndexed { i, t -> Lap(i + 1, t, t - previous).also { previous = t } }
}

/** Lap numbers of the fastest and slowest split; null with fewer than 2 laps or when all equal. */
fun lapExtremes(laps: List<Lap>): Pair<Int?, Int?> {
    if (laps.size < 2) return null to null
    val fast = laps.minBy { it.splitMs }
    val slow = laps.maxBy { it.splitMs }
    if (fast.splitMs == slow.splitMs) return null to null
    return fast.number to slow.number
}

/**
 * Wall-clock based stopwatch state: keeps counting while the screen is off, the app is in the
 * background, or the process was killed. (Changing the system time while running skews it.)
 */
data class StopwatchState(
    val accMs: Long = 0,
    val startedAtMs: Long? = null,
    val laps: List<Long> = emptyList(),
) {
    val running: Boolean get() = startedAtMs != null
    val hasStarted: Boolean get() = running || accMs > 0

    fun elapsed(now: Long): Long = accMs + if (startedAtMs != null) now - startedAtMs else 0L
    fun start(now: Long) = if (running) this else copy(startedAtMs = now)
    fun pause(now: Long) = if (!running) this else copy(accMs = elapsed(now), startedAtMs = null)
    fun lap(now: Long) = if (!running) this else copy(laps = laps + elapsed(now))
    fun clearLaps() = copy(laps = emptyList())
    fun reset() = StopwatchState()

    fun toJson(): JSONObject = JSONObject().put("acc", accMs).put("started", startedAtMs ?: JSONObject.NULL)
        .put("laps", JSONArray(laps))

    companion object {
        fun fromJson(o: JSONObject) = StopwatchState(
            accMs = o.getLong("acc"),
            startedAtMs = if (o.isNull("started")) null else o.getLong("started"),
            laps = o.optJSONArray("laps")?.let { a -> (0 until a.length()).map { a.getLong(it) } } ?: emptyList(),
        )
    }
}

object StopwatchStore {
    private fun prefs(c: Context) = c.applicationContext.getSharedPreferences("clock_stopwatch", Context.MODE_PRIVATE)

    fun load(c: Context): StopwatchState {
        val raw = prefs(c).getString("state", null) ?: return StopwatchState()
        return try { StopwatchState.fromJson(JSONObject(raw)) } catch (e: Exception) { StopwatchState() }
    }

    fun save(c: Context, s: StopwatchState) = prefs(c).edit().putString("state", s.toJson().toString()).apply()
}
