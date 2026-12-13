package com.clock.android

import org.json.JSONArray
import org.json.JSONObject

/** Alarm model, stored as JSON. [mode] is "normal", "text" or "qr". */
data class AlarmData(
    val id: Int,
    val hour: Int,
    val minute: Int,
    val label: String,
    val days: Set<Int>,
    val enabled: Boolean,
    val mode: String, // "normal" | "text" | "qr"
    val sound: String?,
    val vibrate: Boolean,
    val gradual: Boolean,
    val snoozeMinutes: Int,
    val isBedtime: Boolean,
) {
    val isChallenge: Boolean get() = mode == "text" || mode == "qr"

    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id); put("hour", hour); put("minute", minute); put("label", label)
        put("days", JSONArray(days.sorted())); put("enabled", enabled); put("mode", mode)
        put("sound", sound ?: JSONObject.NULL); put("vibrate", vibrate)
        put("gradualVolume", gradual); put("snoozeMinutes", snoozeMinutes)
        put("isBedtime", isBedtime)
    }

    companion object {
        fun fromJson(o: JSONObject): AlarmData = AlarmData(
            id = o.getInt("id"),
            hour = o.getInt("hour"),
            minute = o.getInt("minute"),
            label = o.optString("label", ""),
            days = o.optJSONArray("days")?.let { a -> (0 until a.length()).map { a.getInt(it) }.toSet() }
                ?: emptySet(),
            enabled = o.optBoolean("enabled", true),
            mode = o.optString("mode", "normal"),
            sound = if (o.isNull("sound")) null else o.optString("sound", "").ifEmpty { null },
            vibrate = o.optBoolean("vibrate", true),
            gradual = o.optBoolean("gradualVolume", true),
            snoozeMinutes = o.optInt("snoozeMinutes", 10),
            isBedtime = o.optBoolean("isBedtime", false),
        )
    }
}
