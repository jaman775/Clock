package com.clock.android

import android.app.TimePickerDialog
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.Switch

/** Sleep schedule. It plans sleep; it does not measure it (no sensor or health data is used). */
class BedtimeScreen(a: MainActivity) : Screen(a) {
    override val title = "Bedtime"
    private lateinit var box: LinearLayout

    override fun build(): View {
        box = ctx.vbox(0) { setPadding(0, ctx.dp(8), 0, ctx.dp(24)) }
        return ctx.scroll(box)
    }

    override fun onShow() = render()

    private fun change(s: BedtimeSettings) { BedtimeStore.save(ctx, s); render() }

    private fun ensureNotifications() { if (!Perms.status(ctx).notifications) activity.requestNotifications() }

    private fun pick(bed: Boolean, b: BedtimeSettings) {
        val h = if (bed) b.bedHour else b.wakeHour
        val m = if (bed) b.bedMinute else b.wakeMinute
        TimePickerDialog(ctx, { _, hh, mm ->
            change(if (bed) b.copy(bedHour = hh, bedMinute = mm) else b.copy(wakeHour = hh, wakeMinute = mm))
        }, h, m, Prefs.use24h(ctx)).show()
    }

    private fun timeBox(icon: Int, name: String, value: String, onClick: () -> Unit): View = ctx.vbox(ctx.dp(16)) {
        background = ctx.rounded(ctx.cSurfaceHigh, 16)
        isClickable = true
        setOnClickListener { onClick() }
        add(ctx.label(name, 14f, ctx.cSubtext))
        add(ctx.label(value, 24f))
    }

    private fun render() {
        box.removeAllViews()
        val b = BedtimeStore.load(ctx)
        val use24h = Prefs.use24h(ctx)
        val sleep = Fmt.describeDuration(b.sleepMinutes * 60_000L)

        box.add(ctx.card {
            add(ctx.label("Sleep schedule", 18f, bold = true))
            add(ctx.hbox {
                add(timeBox(0, "Bedtime", Fmt.clock(b.bedHour, b.bedMinute, use24h)) { pick(true, b) }, lp(0, WRAP, 1f, 0, ctx.dp(12), ctx.dp(6), 0))
                add(timeBox(0, "Wake up", Fmt.clock(b.wakeHour, b.wakeMinute, use24h)) { pick(false, b) }, lp(0, WRAP, 1f, ctx.dp(6), ctx.dp(12), 0, 0))
            })
            add(ctx.label("Planned sleep: $sleep", 16f), lp(MATCH, WRAP, 0f, 0, ctx.dp(12), 0, 0))
            add(ctx.label("This is your planned schedule. Clock does not measure your sleep.", 12f, ctx.cSubtext))
        }, cardParams(ctx))

        val order = List(7) { (Prefs.weekStart(ctx) - 1 + it) % 7 + 1 }
        box.add(ctx.card {
            add(ctx.label("Days you wake up on schedule", 16f, bold = true))
            add(ctx.hbox {
                for (d in order) add(ctx.chip(Fmt.weekdayShort[d - 1], d in b.wakeDays) {
                    change(b.copy(wakeDays = if (d in b.wakeDays) b.wakeDays - d else b.wakeDays + d))
                }, lp(WRAP, WRAP, 0f, 0, ctx.dp(8), ctx.dp(4), 0))
            })
            // weekly overview
            for (d in order.filter { it in b.wakeDays }) {
                add(ctx.label(
                    "${Fmt.weekdayLong[d - 1]}: ${Fmt.clock(b.bedHour, b.bedMinute, use24h)} → ${Fmt.clock(b.wakeHour, b.wakeMinute, use24h)}",
                    14f, ctx.cSubtext
                ), lp(MATCH, WRAP, 0f, 0, ctx.dp(4), 0, 0))
            }
            if (b.wakeDays.isEmpty()) add(ctx.label("No days selected.", 14f, ctx.cSubtext))
        }, cardParams(ctx))

        val reminder = computeReminderSchedule(b.bedHour, b.bedMinute, b.wakeHour, b.wakeMinute, b.reminderLeadMinutes, b.wakeDays)
        box.add(ctx.card {
            add(ctx.row("Wake-up alarm", "Creates an alarm at your wake-up time", Switch(ctx).apply {
                isChecked = b.wakeAlarmEnabled
                setOnCheckedChangeListener { _, v -> ensureNotifications(); change(b.copy(wakeAlarmEnabled = v)) }
            }))
            add(ctx.row("Gentle wake-up sound", "Volume rises slowly", Switch(ctx).apply {
                isChecked = b.gentleWake; isEnabled = b.wakeAlarmEnabled
                setOnCheckedChangeListener { _, v -> change(b.copy(gentleWake = v)) }
            }))
            add(ctx.row(
                "Bedtime reminder",
                if (b.reminderEnabled) "At ${Fmt.clock(reminder.hour, reminder.minute, use24h)} (${b.reminderLeadMinutes} min before bedtime)"
                else "A notification before bedtime",
                Switch(ctx).apply {
                    isChecked = b.reminderEnabled
                    setOnCheckedChangeListener { _, v -> ensureNotifications(); change(b.copy(reminderEnabled = v)) }
                }
            ))
            if (b.reminderEnabled) {
                val options = listOf(15, 30, 45, 60, 90)
                add(ctx.row("Remind me", "${b.reminderLeadMinutes} min before", null) {
                    ctx.choose("Remind me", options.map { "$it min before" }, options.indexOf(b.reminderLeadMinutes)) {
                        change(b.copy(reminderLeadMinutes = options[it]))
                    }
                })
            }
        }, cardParams(ctx))
    }
}
