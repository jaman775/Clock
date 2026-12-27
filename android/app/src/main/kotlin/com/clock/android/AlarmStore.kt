package com.clock.android

import android.content.Context
import android.util.Log
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDateTime

/**
 * Native persistence. This store is the single source of truth for alarms so that
 * receivers can re-arm them after a reboot without starting Flutter. Dart reads and
 * writes it through the method channel (`loadAlarms` / `saveAlarms`).
 */
object AlarmStore {
    private const val TAG = "AlarmStore"
    private const val PREFS = "clock_native_store"
    private const val KEY_ALARMS = "alarms_v1"
    private const val KEY_SNOOZES = "snoozes_v1"
    private const val KEY_TIMERS = "timers_v1"
    private const val KEY_SETTINGS = "settings_v1"
    private const val KEY_REMINDER = "bedtime_reminder_v1"

    private fun prefs(ctx: Context) =
        ctx.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    // ----- alarms -----
    fun loadAllRaw(ctx: Context): String = prefs(ctx).getString(KEY_ALARMS, "[]") ?: "[]"

    @Synchronized
    fun loadAll(ctx: Context): List<AlarmData> = try {
        val arr = JSONArray(loadAllRaw(ctx))
        (0 until arr.length()).map { AlarmData.fromJson(arr.getJSONObject(it)) }
    } catch (e: Exception) {
        Log.e(TAG, "Failed to parse stored alarms", e)
        emptyList()
    }

    fun get(ctx: Context, id: Int): AlarmData? = loadAll(ctx).firstOrNull { it.id == id }

    /** Validates then stores the JSON array coming from Dart. */
    @Synchronized
    fun saveAllRaw(ctx: Context, json: String) {
        val arr = JSONArray(json)
        for (i in 0 until arr.length()) AlarmData.fromJson(arr.getJSONObject(i)) // validate
        prefs(ctx).edit().putString(KEY_ALARMS, json).apply()
    }

    @Synchronized
    fun update(ctx: Context, alarm: AlarmData) {
        val arr = JSONArray()
        loadAll(ctx).forEach { arr.put((if (it.id == alarm.id) alarm else it).toJson()) }
        prefs(ctx).edit().putString(KEY_ALARMS, arr.toString()).apply()
    }

    // ----- armed one-time alarms (local wall-clock time), used to detect missed ones -----
    fun armedAt(ctx: Context, id: Int): LocalDateTime? =
        prefs(ctx).getString("armed_$id", null)?.let { LocalDateTime.parse(it) }

    fun setArmedAt(ctx: Context, id: Int, at: LocalDateTime?) {
        val e = prefs(ctx).edit()
        if (at == null) e.remove("armed_$id") else e.putString("armed_$id", at.toString())
        e.apply()
    }

    // ----- snoozes (alarm id -> epoch ms) -----
    @Synchronized
    fun snoozes(ctx: Context): Map<Int, Long> = try {
        val o = JSONObject(prefs(ctx).getString(KEY_SNOOZES, "{}") ?: "{}")
        o.keys().asSequence().associate { it.toInt() to o.getLong(it) }
    } catch (e: Exception) { emptyMap() }

    @Synchronized
    fun setSnoozeUntil(ctx: Context, id: Int, atMs: Long?) {
        val o = JSONObject(prefs(ctx).getString(KEY_SNOOZES, "{}") ?: "{}")
        if (atMs == null) o.remove(id.toString()) else o.put(id.toString(), atMs)
        prefs(ctx).edit().putString(KEY_SNOOZES, o.toString()).apply()
    }

    // ----- timers (id -> {endAt,label}) -----
    @Synchronized
    fun timers(ctx: Context): Map<Int, Pair<Long, String>> = try {
        val o = JSONObject(prefs(ctx).getString(KEY_TIMERS, "{}") ?: "{}")
        o.keys().asSequence().associate {
            val t = o.getJSONObject(it)
            it.toInt() to (t.getLong("endAt") to t.optString("label", ""))
        }
    } catch (e: Exception) { emptyMap() }

    @Synchronized
    fun setTimer(ctx: Context, id: Int, endAt: Long?, label: String = "") {
        val o = JSONObject(prefs(ctx).getString(KEY_TIMERS, "{}") ?: "{}")
        if (endAt == null) o.remove(id.toString())
        else o.put(id.toString(), JSONObject().put("endAt", endAt).put("label", label))
        prefs(ctx).edit().putString(KEY_TIMERS, o.toString()).apply()
    }

    // ----- settings pushed from Dart -----
    fun saveSettings(ctx: Context, json: String) {
        JSONObject(json) // validate
        prefs(ctx).edit().putString(KEY_SETTINGS, json).apply()
    }

    private fun settings(ctx: Context) =
        try { JSONObject(prefs(ctx).getString(KEY_SETTINGS, "{}") ?: "{}") } catch (e: Exception) { JSONObject() }

    /** UI language chosen in the app: "system", "en" or "bn". */
    fun language(ctx: Context): String = settings(ctx).optString("language", "system")

    fun alarmVolumePercent(ctx: Context): Int = settings(ctx).optInt("alarmVolume", 100).coerceIn(0, 100)
    fun gradualSeconds(ctx: Context): Int = settings(ctx).optInt("gradualSeconds", 30).coerceIn(5, 300)
    fun defaultSound(ctx: Context): String? =
        settings(ctx).optString("defaultSound", "").ifEmpty { null }

    // ----- bedtime reminder -----
    fun saveReminder(ctx: Context, json: String) {
        JSONObject(json)
        prefs(ctx).edit().putString(KEY_REMINDER, json).apply()
    }

    fun reminder(ctx: Context): JSONObject? =
        prefs(ctx).getString(KEY_REMINDER, null)?.let { try { JSONObject(it) } catch (e: Exception) { null } }
}
