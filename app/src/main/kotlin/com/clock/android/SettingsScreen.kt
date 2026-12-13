package com.clock.android

import android.app.AlertDialog
import android.view.View
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.Switch
import java.text.DateFormat
import java.util.Date

class SettingsScreen(a: MainActivity) : Screen(a) {
    override val title = "Settings"
    private lateinit var box: LinearLayout

    override fun build(): View {
        box = ctx.vbox { setPadding(0, 0, 0, ctx.dp(24)) }
        return ctx.scroll(box)
    }

    override fun onShow() = render()

    private fun header(text: String) = ctx.label(text, 14f, ctx.cAccent, bold = true).apply {
        setPadding(ctx.dp(16), ctx.dp(20), ctx.dp(16), ctx.dp(4))
    }

    private fun render() {
        box.removeAllViews()
        val c = ctx
        box.add(header("Appearance"))
        val themes = listOf("dark" to "Dark", "light" to "Light", "system" to "System")
        box.add(c.row("Theme", themes.first { it.first == Prefs.theme(c) }.second, null) {
            c.choose("Theme", themes.map { it.second }, themes.indexOfFirst { it.first == Prefs.theme(c) }) {
                Prefs.setTheme(c, themes[it].first); activity.recreate()
            }
        })
        box.add(c.row("24-hour clock", null, Switch(c).apply {
            isChecked = Prefs.use24h(c)
            setOnCheckedChangeListener { _, v -> Prefs.setUse24h(c, v); ClockWidgets.updateAll(c) }
        }))
        val weeks = listOf(1 to "Monday", 6 to "Saturday", 7 to "Sunday")
        box.add(c.row("Week starts on", weeks.first { it.first == Prefs.weekStart(c) }.second, null) {
            c.choose("Week starts on", weeks.map { it.second }, weeks.indexOfFirst { it.first == Prefs.weekStart(c) }) {
                Prefs.setWeekStart(c, weeks[it].first); render()
            }
        })
        // Language architecture: strings live in res/values; add res/values-xx to translate.
        box.add(c.row("Language", "English", null))

        box.add(header("Alarms"))
        val snoozes = listOf(1, 3, 5, 10, 15, 20, 30)
        box.add(c.row("Default snooze length", "${Prefs.snoozeMinutes(c)} min", null) {
            c.choose("Default snooze length", snoozes.map { "$it min" }, snoozes.indexOf(Prefs.snoozeMinutes(c))) {
                Prefs.setSnoozeMinutes(c, snoozes[it]); render()
            }
        })
        box.add(c.row("Alarm volume", "${Prefs.alarmVolume(c)}%", null))
        box.add(SeekBar(c).apply {
            max = 90
            progress = Prefs.alarmVolume(c).coerceIn(10, 100) - 10
            setPadding(c.dp(24), 0, c.dp(24), c.dp(8))
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(s: SeekBar?, p: Int, fromUser: Boolean) {}
                override fun onStartTrackingTouch(s: SeekBar?) {}
                override fun onStopTrackingTouch(s: SeekBar?) { Prefs.setAlarmVolume(c, (s?.progress ?: 90) + 10); render() }
            })
        })
        val ramps = listOf(15, 30, 60, 120)
        box.add(c.row("Gradual volume rise", "${Prefs.gradualSeconds(c)} s", null) {
            c.choose("Gradual volume rise", ramps.map { "$it s" }, ramps.indexOf(Prefs.gradualSeconds(c))) {
                Prefs.setGradualSeconds(c, ramps[it]); render()
            }
        })
        box.add(c.row("Vibrate by default", null, Switch(c).apply {
            isChecked = Prefs.vibrateDefault(c)
            setOnCheckedChangeListener { _, v -> Prefs.setVibrateDefault(c, v) }
        }))
        box.add(c.row("Default alarm sound", activity.soundTitle(Prefs.defaultSound(c)) ?: "System default alarm", null) {
            activity.pickRingtone(Prefs.defaultSound(c)) { uri -> if (uri != null) { Prefs.setDefaultSound(c, uri); render() } }
        })
        if (Prefs.defaultSound(c) != null) box.add(c.row("Use system default sound", null, null) { Prefs.setDefaultSound(c, null); render() })

        box.add(header("Security"))
        val at = QrCredential.registeredAt(c)
        box.add(c.row("QR code", if (QrCredential.has(c) && at != null) "Registered ${DateFormat.getDateInstance().format(Date(at))}" else "Not set up", null) {
            activity.push(QrScreen(activity))
        })
        box.add(c.row("Permissions", "Notifications, full-screen, exact alarms, battery", null) { activity.push(PermissionsScreen(activity)) })

        box.add(header("About"))
        val version = try { c.packageManager.getPackageInfo(c.packageName, 0).versionName } catch (e: Exception) { "" }
        box.add(c.row("Clock", "Version $version", null))
        box.add(c.row("Open-source licenses", "Free software under the GNU GPL v3.0 or later", null) {
            AlertDialog.Builder(c).setTitle("Licenses").setMessage(
                "Clock is free software: you can redistribute it and/or modify it under the terms of the GNU General " +
                    "Public License as published by the Free Software Foundation, either version 3 of the License, or " +
                    "(at your option) any later version. It comes with ABSOLUTELY NO WARRANTY.\n\n" +
                    "Third-party components: ZXing core (Apache License 2.0), AndroidX and CameraX (Apache License 2.0), " +
                    "Kotlin standard library (Apache License 2.0)."
            ).setPositiveButton("OK", null).show()
        })
    }
}
