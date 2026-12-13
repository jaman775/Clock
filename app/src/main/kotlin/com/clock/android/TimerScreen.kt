package com.clock.android

import android.app.AlertDialog
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.ProgressBar

class TimerScreen(a: MainActivity) : Screen(a) {
    override val title = "Timer"
    private lateinit var list: LinearLayout
    private var lastSignature = ""

    private val presets = listOf(1, 5, 10, 15, 30, 60) // minutes

    override fun build(): View {
        list = ctx.vbox { setPadding(0, 0, 0, ctx.dp(96)) }
        return FrameLayout(ctx).apply {
            addView(ctx.scroll(list))
            addView(fab(ctx, "+  Custom") { customDialog() }, fabParams(ctx))
        }
    }

    override fun onShow() {
        TimerStore.tick(ctx)
        rebuild()
        startTicker(250) { if (TimerStore.tick(ctx)) rebuild() else updateLive() }
    }

    override fun onHide() = stopTicker()

    private fun startTimer(ms: Long) {
        val s = Perms.status(ctx)
        if (!s.notifications) activity.requestNotifications()
        if (!s.exactAlarm) {
            AlertDialog.Builder(ctx).setTitle("Exact alarms are off")
                .setMessage("Timers may finish a little late. Allow exact alarms for Clock to fix this.")
                .setPositiveButton("Open settings") { _, _ -> Perms.openSettings(ctx, "exactAlarm") }
                .setNegativeButton("Not now", null).show()
        }
        TimerStore.add(ctx, ms)
        rebuild()
    }

    private fun customDialog() {
        fun field(hint: String, initial: String) = EditText(ctx).apply {
            this.hint = hint; setText(initial); inputType = InputType.TYPE_CLASS_NUMBER; gravity = Gravity.CENTER
            setTextColor(ctx.cText); setHintTextColor(ctx.cSubtext)
        }
        val h = field("h", "0"); val m = field("min", "5"); val s = field("sec", "0")
        val row = ctx.hbox(ctx.dp(16)) {
            for (f in listOf(h, m, s)) add(f, lp(0, WRAP, 1f))
        }
        AlertDialog.Builder(ctx).setTitle("Custom timer").setView(row)
            .setPositiveButton("Start") { _, _ ->
                val total = ((h.text.toString().toLongOrNull() ?: 0) * 3600 + (m.text.toString().toLongOrNull() ?: 0) * 60 +
                    (s.text.toString().toLongOrNull() ?: 0)) * 1000
                if (total > 0) startTimer(total) else ctx.toast("Enter a duration above zero.")
            }.setNegativeButton("Cancel", null).show()
    }

    private val live = ArrayList<Triple<Int, android.widget.TextView, ProgressBar>>()

    private fun rebuild() {
        list.removeAllViews()
        live.clear()
        list.add(HorizontalScrollView(ctx).apply {
            isHorizontalScrollBarEnabled = false
            addView(ctx.hbox(ctx.dp(12)) {
                for (min in presets) {
                    val label = if (min >= 60) "${min / 60} h" else "$min min"
                    add(ctx.chip(label, false) { startTimer(min * 60_000L) }, lp(WRAP, WRAP, 0f, ctx.dp(4), 0, ctx.dp(4), 0))
                }
            })
        })
        val timers = TimerStore.load(ctx)
        if (timers.isEmpty()) {
            list.add(ctx.label("Pick a preset or tap \"Custom\" to start a timer.", 15f, ctx.cSubtext).apply {
                gravity = Gravity.CENTER; setPadding(ctx.dp(32), ctx.dp(32), ctx.dp(32), ctx.dp(32))
            })
        }
        val now = System.currentTimeMillis()
        for (t in timers) list.add(card(t, now), cardParams(ctx))
        lastSignature = signature(timers)
    }

    private fun signature(ts: List<TimerItem>) = ts.joinToString("|") { "${it.id}:${it.status}" }

    private fun card(t: TimerItem, now: Long): View {
        val finished = t.status == TimerItem.FINISHED
        val big = ctx.label(if (finished) "Time is up" else Fmt.timer(TimerOps.remaining(t, now)), 40f, if (finished) C_ERROR else ctx.cText, light = true)
        val bar = ProgressBar(ctx, null, android.R.attr.progressBarStyleHorizontal).apply {
            max = 1000; progress = if (finished) 1000 else (TimerOps.progress(t, now) * 1000).toInt()
        }
        if (!finished) live.add(Triple(t.id, big, bar))
        return ctx.card {
            add(ctx.hbox {
                add(big, lp(0, WRAP, 1f))
                add(ctx.label("of ${Fmt.timer(t.durationMs)}", 13f, ctx.cSubtext), lp(WRAP, WRAP))
                add(ctx.iconButton(R.drawable.ic_close, "Delete timer") { TimerStore.remove(ctx, t.id); rebuild() }, lp(WRAP, WRAP))
            })
            add(bar, lp(MATCH, WRAP, 0f, 0, ctx.dp(8), 0, ctx.dp(8)))
            add(ctx.hbox {
                gravity = Gravity.END or Gravity.CENTER_VERTICAL
                add(ctx.button("Reset", false) { TimerStore.reset(ctx, t.id); rebuild() }.apply { isEnabled = t.status != TimerItem.IDLE }, lp(WRAP, WRAP, 0f, 0, 0, ctx.dp(8), 0))
                if (t.status == TimerItem.RUNNING) {
                    add(ctx.button("Pause") { TimerStore.pause(ctx, t.id); rebuild() }, lp(WRAP, WRAP))
                } else {
                    val name = when (t.status) { TimerItem.PAUSED -> "Resume"; TimerItem.FINISHED -> "Restart"; else -> "Start" }
                    add(ctx.button(name) { TimerStore.start(ctx, t.id); rebuild() }, lp(WRAP, WRAP))
                }
            })
        }
    }

    private fun updateLive() {
        val now = System.currentTimeMillis()
        val items = TimerStore.load(ctx).associateBy { it.id }
        for ((id, text, bar) in live) {
            val t = items[id] ?: continue
            text.text = Fmt.timer(TimerOps.remaining(t, now))
            bar.progress = (TimerOps.progress(t, now) * 1000).toInt()
        }
    }
}
