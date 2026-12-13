package com.clock.android

import android.app.AlertDialog
import android.app.TimePickerDialog
import android.view.Gravity
import android.view.View
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.Switch
import java.util.Calendar

class AlarmEditScreen(a: MainActivity, private val existing: AlarmData?) : Screen(a) {
    override val title: String get() = if (existing == null) "New alarm" else "Edit alarm"

    private var hour: Int
    private var minute: Int
    private var label: String = existing?.label ?: ""
    private val days = (existing?.days ?: emptySet()).toMutableSet()
    private var mode: String = existing?.mode ?: "normal"
    private var sound: String? = existing?.sound
    private var vibrate: Boolean = existing?.vibrate ?: Prefs.vibrateDefault(a)
    private var gradual: Boolean = existing?.gradual ?: true
    private var snooze: Int = existing?.snoozeMinutes ?: Prefs.snoozeMinutes(a)
    private var pendingQr = false
    private lateinit var form: LinearLayout

    init {
        val now = Calendar.getInstance()
        hour = existing?.hour ?: now.get(Calendar.HOUR_OF_DAY)
        minute = existing?.minute ?: now.get(Calendar.MINUTE)
    }

    override fun build(): View {
        form = ctx.vbox(ctx.dp(16))
        render()
        return ctx.scroll(form)
    }

    override fun onShow() {
        // Returned from the QR setup page after choosing QR mode with no credential.
        if (pendingQr) {
            pendingQr = false
            if (QrCredential.has(ctx)) { mode = "qr"; render() }
        }
    }

    private fun render() {
        form.removeAllViews()
        val use24h = Prefs.use24h(ctx)
        form.add(ctx.label(Fmt.clock(hour, minute, use24h), 64f, light = true).apply {
            gravity = Gravity.CENTER
            contentDescription = "Alarm time ${Fmt.clock(hour, minute, use24h)}. Tap to change."
            setPadding(0, ctx.dp(8), 0, ctx.dp(8))
            setOnClickListener { pickTime(use24h) }
        })
        // weekday chips, starting at the configured first day of the week
        val start = Prefs.weekStart(ctx)
        val order = List(7) { (start - 1 + it) % 7 + 1 }
        form.add(ctx.hbox {
            gravity = Gravity.CENTER
            for (d in order) add(ctx.chip(Fmt.weekdayShort[d - 1], d in days) {
                if (!days.remove(d)) days.add(d)
                render()
            }, lp(WRAP, WRAP, 0f, ctx.dp(3), 0, ctx.dp(3), 0))
        })
        form.add(ctx.label(Fmt.daysSummary(days), 14f, ctx.cSubtext).apply { gravity = Gravity.CENTER }, lp(MATCH, WRAP, 0f, 0, ctx.dp(6), 0, ctx.dp(12)))

        val labelEdit: EditText = ctx.input("Label", label).apply {
            setSingleLine()
            addTextChangedListener(object : android.text.TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
                override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
                override fun afterTextChanged(s: android.text.Editable?) { label = s?.toString() ?: "" }
            })
        }
        form.add(labelEdit)

        form.add(ctx.label("Dismiss with", 14f, ctx.cSubtext, bold = true), lp(MATCH, WRAP, 0f, 0, ctx.dp(20), 0, ctx.dp(8)))
        form.add(ctx.hbox {
            for ((value, name) in listOf("normal" to "Normal", "text" to "Typing", "qr" to "QR code")) {
                add(ctx.chip(name, mode == value) { setMode(value) }, lp(0, WRAP, 1f, ctx.dp(3), 0, ctx.dp(3), 0))
            }
        })
        if (mode != "normal") {
            form.add(ctx.label(
                if (mode == "text") "You must type a random sentence (capitals and punctuation do not matter). There is no Stop or Snooze button."
                else "You must scan your registered QR code. There is no Stop or Snooze button.",
                12f, ctx.cSubtext
            ), lp(MATCH, WRAP, 0f, 0, ctx.dp(8), 0, 0))
        }
        form.add(ctx.space(12))

        form.add(ctx.row("Sound", activity.soundTitle(sound) ?: "Default", null) {
            activity.pickRingtone(sound) { uri -> if (uri != null) { sound = uri; render() } }
        })
        form.add(ctx.row("Vibrate", null, Switch(ctx).apply {
            isChecked = vibrate; setOnCheckedChangeListener { _, v -> vibrate = v }
        }))
        form.add(ctx.row("Gradually increase volume", null, Switch(ctx).apply {
            isChecked = gradual; setOnCheckedChangeListener { _, v -> gradual = v }
        }))
        if (mode == "normal") {
            val options = listOf(1, 3, 5, 10, 15, 20, 30)
            form.add(ctx.row("Snooze length", "$snooze min", null) {
                ctx.choose("Snooze length", options.map { "$it min" }, options.indexOf(snooze)) { snooze = options[it]; render() }
            })
        }
        form.add(ctx.button("Save") { save() }, lp(MATCH, WRAP, 0f, 0, ctx.dp(16), 0, 0))
        if (existing != null) {
            form.add(ctx.button("Delete alarm", false) {
                ctx.confirm("Delete alarm?", "This alarm will be removed.", "Delete") { Alarms.remove(ctx, existing.id); activity.pop() }
            }, lp(MATCH, WRAP, 0f, 0, ctx.dp(8), 0, 0))
        }
    }

    private fun pickTime(use24h: Boolean) {
        TimePickerDialog(ctx, { _, h, m -> hour = h; minute = m; render() }, hour, minute, use24h).show()
    }

    private fun setMode(value: String) {
        if (value == "qr" && !QrCredential.has(ctx)) {
            AlertDialog.Builder(ctx).setTitle("Set up your QR code first")
                .setMessage("QR dismissal needs one QR code that works for every alarm. Create or scan it now.")
                .setPositiveButton("Set up") { _, _ -> pendingQr = true; activity.push(QrScreen(activity)) }
                .setNegativeButton("Cancel", null).show()
            return
        }
        mode = value
        render()
    }

    /** Asks for the notification permission and points at the full-screen setting if it was revoked (Android 14+). */
    private fun ensurePermissions(then: () -> Unit) {
        val s = Perms.status(ctx)
        if (!s.notifications) activity.requestNotifications()
        if (!s.fullScreen) {
            AlertDialog.Builder(ctx).setTitle("Show alarms over the lock screen")
                .setMessage("Full-screen alarm display is turned off for Clock. The alarm still rings, but you have to open the notification to see the screen.")
                .setPositiveButton("Open settings") { _, _ -> Perms.openSettings(ctx, "fullScreen"); then() }
                .setNegativeButton("Not now") { _, _ -> then() }.show()
        } else then()
    }

    private fun save() {
        ensurePermissions {
            Alarms.upsert(ctx, AlarmData(
                id = existing?.id ?: Alarms.nextId(ctx), hour = hour, minute = minute, label = label.trim(),
                days = days.toSet(), enabled = true, mode = mode, sound = sound, vibrate = vibrate,
                gradual = gradual, snoozeMinutes = snooze, isBedtime = false,
            ))
            activity.pop()
        }
    }
}
