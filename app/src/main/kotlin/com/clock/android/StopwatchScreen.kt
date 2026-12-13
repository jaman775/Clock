package com.clock.android

import android.graphics.Color
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView

class StopwatchScreen(a: MainActivity) : Screen(a) {
    override val title = "Stopwatch"
    private lateinit var timeView: TextView
    private lateinit var lapsBox: LinearLayout
    private lateinit var buttons: LinearLayout
    private var state = StopwatchState()

    override fun build(): View {
        timeView = ctx.label("00:00.00", 64f, light = true).apply { gravity = Gravity.CENTER }
        buttons = ctx.hbox { gravity = Gravity.CENTER }
        lapsBox = ctx.vbox()
        return ctx.scroll(ctx.vbox(ctx.dp(16)) {
            add(timeView, lp(MATCH, WRAP, 0f, 0, ctx.dp(32), 0, ctx.dp(24)))
            add(buttons)
            add(lapsBox, lp(MATCH, WRAP, 0f, 0, ctx.dp(16), 0, 0))
        })
    }

    override fun onShow() {
        state = StopwatchStore.load(ctx)
        render()
        startTicker(33) { timeView.text = Fmt.stopwatch(state.elapsed(System.currentTimeMillis())) }
    }

    override fun onHide() = stopTicker()

    private fun update(next: StopwatchState) {
        state = next
        StopwatchStore.save(ctx, next)
        render()
    }

    private fun render() {
        val now = System.currentTimeMillis()
        timeView.text = Fmt.stopwatch(state.elapsed(now))
        buttons.removeAllViews()
        val left = if (state.running) ctx.button("Lap", false) { update(state.lap(System.currentTimeMillis())) }
        else ctx.button("Reset", false) { update(state.reset()) }.apply { isEnabled = state.hasStarted }
        val right = if (state.running) ctx.button("Pause") { update(state.pause(System.currentTimeMillis())) }
        else ctx.button(if (state.hasStarted) "Resume" else "Start") { update(state.start(System.currentTimeMillis())) }
        buttons.add(left, lp(WRAP, WRAP, 0f, 0, 0, ctx.dp(16), 0))
        buttons.add(right, lp(WRAP, WRAP))

        lapsBox.removeAllViews()
        val laps = buildLaps(state.laps)
        if (laps.isEmpty()) return
        lapsBox.add(ctx.hbox {
            add(ctx.label("Laps", 18f, bold = true), lp(0, WRAP, 1f))
            add(ctx.button("Clear laps", false) { update(state.clearLaps()) }, lp(WRAP, WRAP))
        })
        val (fastest, slowest) = lapExtremes(laps)
        for (lap in laps.reversed()) {
            val color = when (lap.number) { fastest -> C_OK; slowest -> C_ERROR; else -> ctx.cText }
            val tag = when (lap.number) { fastest -> "  Fastest"; slowest -> "  Slowest"; else -> "" }
            lapsBox.add(ctx.hbox(ctx.dp(8)) {
                add(ctx.label("#${lap.number}", 16f, ctx.cSubtext, bold = true), lp(ctx.dp(48), WRAP))
                add(ctx.label(Fmt.stopwatch(lap.splitMs) + tag, 17f, color), lp(0, WRAP, 1f))
                add(ctx.label(Fmt.stopwatch(lap.totalMs), 15f, ctx.cSubtext), lp(WRAP, WRAP))
            })
        }
    }
}
