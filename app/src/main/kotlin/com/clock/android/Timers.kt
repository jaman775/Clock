package com.clock.android

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

data class TimerItem(
    val id: Int,
    val durationMs: Long,
    val label: String = "",
    val status: String = IDLE, // idle | running | paused | finished
    val remainingMs: Long = durationMs,
    val endAtMs: Long? = null,
) {
    companion object {
        const val IDLE = "idle"
        const val RUNNING = "running"
        const val PAUSED = "paused"
        const val FINISHED = "finished"

        fun fromJson(o: JSONObject) = TimerItem(
            id = o.getInt("id"),
            durationMs = o.getLong("durationMs"),
            label = o.optString("label", ""),
            status = o.optString("status", IDLE),
            remainingMs = o.optLong("remainingMs", o.getLong("durationMs")),
            endAtMs = if (o.isNull("endAtMs")) null else o.optLong("endAtMs"),
        )
    }

    fun toJson(): JSONObject = JSONObject().put("id", id).put("durationMs", durationMs).put("label", label)
        .put("status", status).put("remainingMs", remainingMs).put("endAtMs", endAtMs ?: JSONObject.NULL)
}

/** Pure timer state transitions (unit-tested). */
object TimerOps {
    fun remaining(t: TimerItem, now: Long): Long =
        if (t.status == TimerItem.RUNNING && t.endAtMs != null) maxOf(0L, t.endAtMs - now) else t.remainingMs

    fun progress(t: TimerItem, now: Long): Float =
        if (t.durationMs == 0L) 0f else 1f - remaining(t, now).toFloat() / t.durationMs

    fun start(t: TimerItem, now: Long): TimerItem {
        if (t.status == TimerItem.RUNNING) return t
        var left = if (t.status == TimerItem.FINISHED) t.durationMs else t.remainingMs
        if (left <= 0) left = t.durationMs
        return t.copy(status = TimerItem.RUNNING, remainingMs = left, endAtMs = now + left)
    }

    fun pause(t: TimerItem, now: Long): TimerItem =
        if (t.status != TimerItem.RUNNING) t
        else t.copy(status = TimerItem.PAUSED, remainingMs = remaining(t, now), endAtMs = null)

    fun reset(t: TimerItem): TimerItem = t.copy(status = TimerItem.IDLE, remainingMs = t.durationMs, endAtMs = null)

    fun tick(t: TimerItem, now: Long): TimerItem =
        if (t.status == TimerItem.RUNNING && t.endAtMs != null && now >= t.endAtMs)
            t.copy(status = TimerItem.FINISHED, remainingMs = 0, endAtMs = null)
        else t
}

/** Persisted timers. Completion is delivered by an exact alarm (TimerScheduler) even if the app is closed. */
object TimerStore {
    private const val KEY = "timers_v2"
    private fun prefs(c: Context) = c.applicationContext.getSharedPreferences("clock_timers", Context.MODE_PRIVATE)

    @Synchronized
    fun load(c: Context): List<TimerItem> = try {
        val arr = JSONArray(prefs(c).getString(KEY, "[]"))
        (0 until arr.length()).map { TimerItem.fromJson(arr.getJSONObject(it)) }
    } catch (e: Exception) { emptyList() }

    @Synchronized
    private fun save(c: Context, list: List<TimerItem>) {
        val arr = JSONArray(); list.forEach { arr.put(it.toJson()) }
        prefs(c).edit().putString(KEY, arr.toString()).apply()
    }

    private fun update(c: Context, id: Int, f: (TimerItem) -> TimerItem): TimerItem? {
        val list = load(c).toMutableList()
        val i = list.indexOfFirst { it.id == id }
        if (i < 0) return null
        list[i] = f(list[i])
        save(c, list)
        return list[i]
    }

    fun add(c: Context, durationMs: Long, autoStart: Boolean = true): TimerItem {
        val list = load(c)
        val item = TimerItem(id = (list.maxOfOrNull { it.id } ?: 0) + 1, durationMs = durationMs)
        save(c, list + item)
        return if (autoStart) start(c, item.id) ?: item else item
    }

    fun start(c: Context, id: Int): TimerItem? {
        val t = update(c, id) { TimerOps.start(it, System.currentTimeMillis()) } ?: return null
        t.endAtMs?.let { TimerScheduler.schedule(c, id, it, t.label) }
        return t
    }

    fun pause(c: Context, id: Int) {
        update(c, id) { TimerOps.pause(it, System.currentTimeMillis()) }
        TimerScheduler.cancel(c, id)
    }

    fun reset(c: Context, id: Int) {
        update(c, id) { TimerOps.reset(it) }
        TimerScheduler.cancel(c, id)
    }

    fun remove(c: Context, id: Int) {
        save(c, load(c).filter { it.id != id })
        TimerScheduler.cancel(c, id)
    }

    /** Marks expired running timers as finished. Returns true when something changed. */
    fun tick(c: Context): Boolean {
        val now = System.currentTimeMillis()
        val list = load(c)
        val next = list.map { TimerOps.tick(it, now) }
        if (next == list) return false
        save(c, next)
        return true
    }
}
