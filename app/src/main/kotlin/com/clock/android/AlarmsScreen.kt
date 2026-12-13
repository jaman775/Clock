package com.clock.android

import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.Switch
import android.view.Gravity
import java.time.Duration
import java.time.ZonedDateTime

class AlarmsScreen(a: MainActivity) : Screen(a) {
    override val title = "Alarm"
    private lateinit var list: LinearLayout

    override fun build(): View {
        list = ctx.vbox { setPadding(0, 0, 0, ctx.dp(96)) }
        return FrameLayout(ctx).apply {
            addView(ctx.scroll(list))
            addView(fab(ctx, "+  Add alarm") { activity.push(AlarmEditScreen(activity, null)) }, fabParams(ctx))
        }
    }

    override fun onShow() = refresh()

    private fun refresh() {
        list.removeAllViews()
        val use24h = Prefs.use24h(ctx)
        val next = Alarms.next(ctx)
        val header = if (next == null) "No upcoming alarms" else {
            val ms = Duration.between(ZonedDateTime.now(), next.second).toMillis()
            val t = next.second
            "Next alarm in ${Fmt.describeDuration(ms)} (${Fmt.weekdayShort[t.dayOfWeek.value - 1]} ${Fmt.clock(t.hour, t.minute, use24h)})"
        }
        list.add(ctx.label(header, 18f).apply { setPadding(ctx.dp(24), ctx.dp(8), ctx.dp(24), ctx.dp(12)) })
        val alarms = Alarms.visible(ctx)
        if (alarms.isEmpty()) {
            list.add(ctx.label("Tap \"Add alarm\" to create your first alarm.", 15f, ctx.cSubtext).apply {
                gravity = Gravity.CENTER; setPadding(ctx.dp(32), ctx.dp(32), ctx.dp(32), ctx.dp(32))
            })
        }
        for (a in alarms) list.add(tile(a, use24h), cardParams(ctx))
    }

    private fun tile(a: AlarmData, use24h: Boolean): View {
        val modeIcon = when (a.mode) { "text" -> "Typing" ; "qr" -> "QR code"; else -> "Normal" }
        val subtitle = listOfNotNull(a.label.ifEmpty { null }, Fmt.daysSummary(a.days), modeIcon).joinToString(" · ")
        val switch = Switch(ctx).apply {
            isChecked = a.enabled
            contentDescription = "Alarm ${Fmt.clock(a.hour, a.minute, use24h)} enabled"
            setOnCheckedChangeListener { _, on -> Alarms.setEnabled(ctx, a.id, on); refreshHeaderOnly() }
        }
        val dim = if (a.enabled) 1f else 0.5f
        return ctx.card {
            add(ctx.hbox {
                add(ctx.vbox {
                    alpha = dim
                    add(ctx.label(Fmt.clock(a.hour, a.minute, use24h), 34f, light = true))
                    add(ctx.label(subtitle, 14f, ctx.cSubtext))
                }, lp(0, WRAP, 1f))
                add(switch, lp(WRAP, WRAP))
            })
            isClickable = true
            setOnClickListener { activity.push(AlarmEditScreen(activity, a)) }
        }
    }

    private fun refreshHeaderOnly() = refresh()
}
