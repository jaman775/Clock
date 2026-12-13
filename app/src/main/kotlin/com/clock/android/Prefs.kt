package com.clock.android

import android.content.Context
import android.content.res.Configuration

/** App settings (SharedPreferences). The ringing service reads volume / sound from here too. */
object Prefs {
    private fun p(c: Context) = c.applicationContext.getSharedPreferences("clock_settings", Context.MODE_PRIVATE)

    fun theme(c: Context): String = p(c).getString("theme", "dark") ?: "dark" // dark | light | system
    fun setTheme(c: Context, v: String) = p(c).edit().putString("theme", v).apply()

    fun use24h(c: Context) = p(c).getBoolean("use24h", false)
    fun setUse24h(c: Context, v: Boolean) = p(c).edit().putBoolean("use24h", v).apply()

    fun snoozeMinutes(c: Context) = p(c).getInt("snooze", 10)
    fun setSnoozeMinutes(c: Context, v: Int) = p(c).edit().putInt("snooze", v).apply()

    fun alarmVolume(c: Context) = p(c).getInt("volume", 100)
    fun setAlarmVolume(c: Context, v: Int) = p(c).edit().putInt("volume", v).apply()

    fun gradualSeconds(c: Context) = p(c).getInt("gradual", 30)
    fun setGradualSeconds(c: Context, v: Int) = p(c).edit().putInt("gradual", v).apply()

    fun vibrateDefault(c: Context) = p(c).getBoolean("vibrate", true)
    fun setVibrateDefault(c: Context, v: Boolean) = p(c).edit().putBoolean("vibrate", v).apply()

    fun defaultSound(c: Context): String? = p(c).getString("default_sound", null)
    fun setDefaultSound(c: Context, v: String?) {
        if (v == null) p(c).edit().remove("default_sound").apply() else p(c).edit().putString("default_sound", v).apply()
    }

    /** ISO weekday the week starts on: 1 Monday, 6 Saturday, 7 Sunday. */
    fun weekStart(c: Context) = p(c).getInt("week_start", 1)
    fun setWeekStart(c: Context, v: Int) = p(c).edit().putInt("week_start", v).apply()

    fun themeRes(c: Context): Int = when (theme(c)) {
        "light" -> R.style.Theme_Clock_Light
        "system" -> {
            val night = c.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK
            if (night == Configuration.UI_MODE_NIGHT_YES) R.style.Theme_Clock_Dark else R.style.Theme_Clock_Light
        }
        else -> R.style.Theme_Clock_Dark
    }
}
