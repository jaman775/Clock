package com.clock.android

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

data class ReminderSchedule(val hour: Int, val minute: Int, val days: Set<Int>)

/**
 * When the bedtime reminder fires. [wakeDays] are the weekdays you wake up on (ISO, Mon = 1).
 * If bedtime is later in the day than wake-up (23:00 -> 07:00) the night starts the previous
 * calendar day; a lead time that crosses midnight shifts the reminder one more day back.
 */
fun computeReminderSchedule(
    bedHour: Int, bedMinute: Int, wakeHour: Int, wakeMinute: Int, leadMinutes: Int, wakeDays: Set<Int>,
): ReminderSchedule {
    val bed = bedHour * 60 + bedMinute
    val wake = wakeHour * 60 + wakeMinute
    val reminderAbs = bed - leadMinutes
    val shift = (if (bed >= wake) 1 else 0) + (if (reminderAbs < 0) 1 else 0)
    val minuteOfDay = Math.floorMod(reminderAbs, 1440)
    val days = wakeDays.map { Math.floorMod(it - 1 - shift, 7) + 1 }.toSet()
    return ReminderSchedule(minuteOfDay / 60, minuteOfDay % 60, days)
}

/** Planned (not measured) time in bed between bedtime and wake-up, in minutes. */
fun plannedSleepMinutes(bedHour: Int, bedMinute: Int, wakeHour: Int, wakeMinute: Int): Int {
    var diff = (wakeHour * 60 + wakeMinute) - (bedHour * 60 + bedMinute)
    if (diff <= 0) diff += 1440
    return diff
}

data class BedtimeSettings(
    val bedHour: Int = 23,
    val bedMinute: Int = 0,
    val wakeHour: Int = 7,
    val wakeMinute: Int = 0,
    val wakeDays: Set<Int> = setOf(1, 2, 3, 4, 5, 6, 7),
    val reminderEnabled: Boolean = false,
    val reminderLeadMinutes: Int = 30,
    val wakeAlarmEnabled: Boolean = false,
    val gentleWake: Boolean = true,
) {
    val sleepMinutes: Int get() = plannedSleepMinutes(bedHour, bedMinute, wakeHour, wakeMinute)

    fun toJson(): JSONObject = JSONObject().put("bedHour", bedHour).put("bedMinute", bedMinute)
        .put("wakeHour", wakeHour).put("wakeMinute", wakeMinute).put("wakeDays", JSONArray(wakeDays.sorted()))
        .put("reminderEnabled", reminderEnabled).put("reminderLeadMinutes", reminderLeadMinutes)
        .put("wakeAlarmEnabled", wakeAlarmEnabled).put("gentleWake", gentleWake)

    companion object {
        fun fromJson(o: JSONObject): BedtimeSettings {
            val d = BedtimeSettings()
            return BedtimeSettings(
                o.optInt("bedHour", d.bedHour), o.optInt("bedMinute", d.bedMinute),
                o.optInt("wakeHour", d.wakeHour), o.optInt("wakeMinute", d.wakeMinute),
                o.optJSONArray("wakeDays")?.let { a -> (0 until a.length()).map { a.getInt(it) }.toSet() } ?: d.wakeDays,
                o.optBoolean("reminderEnabled", d.reminderEnabled), o.optInt("reminderLeadMinutes", d.reminderLeadMinutes),
                o.optBoolean("wakeAlarmEnabled", d.wakeAlarmEnabled), o.optBoolean("gentleWake", d.gentleWake),
            )
        }
    }
}

/** Stores the sleep schedule and keeps the wake-up alarm and the reminder notification in sync. */
object BedtimeStore {
    private fun prefs(c: Context) = c.applicationContext.getSharedPreferences("clock_bedtime", Context.MODE_PRIVATE)

    fun load(c: Context): BedtimeSettings {
        val raw = prefs(c).getString("settings", null) ?: return BedtimeSettings()
        return try { BedtimeSettings.fromJson(JSONObject(raw)) } catch (e: Exception) { BedtimeSettings() }
    }

    fun save(c: Context, s: BedtimeSettings) {
        prefs(c).edit().putString("settings", s.toJson().toString()).apply()
        apply(c, s)
    }

    private fun apply(c: Context, s: BedtimeSettings) {
        val existing = Alarms.byId(c, Alarms.BEDTIME_ID)
        if (s.wakeAlarmEnabled) {
            Alarms.upsert(c, AlarmData(
                id = Alarms.BEDTIME_ID, hour = s.wakeHour, minute = s.wakeMinute, label = "Wake up",
                days = s.wakeDays, enabled = true, mode = existing?.mode ?: "normal", sound = existing?.sound,
                vibrate = existing?.vibrate ?: true, gradual = s.gentleWake,
                snoozeMinutes = existing?.snoozeMinutes ?: 10, isBedtime = true,
            ))
        } else if (existing != null) {
            Alarms.remove(c, Alarms.BEDTIME_ID)
        }
        val r = computeReminderSchedule(s.bedHour, s.bedMinute, s.wakeHour, s.wakeMinute, s.reminderLeadMinutes, s.wakeDays)
        ReminderScheduler.configure(
            c,
            JSONObject().put("enabled", s.reminderEnabled && r.days.isNotEmpty())
                .put("hour", r.hour).put("minute", r.minute).put("days", JSONArray(r.days.sorted()))
                .put("title", "Bedtime soon").put("body", "Time to start winding down for the night.").toString()
        )
    }
}
