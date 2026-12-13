package com.clock.android

import android.view.View
import android.widget.LinearLayout

/** Shows what Android currently allows and links to the right system screen. */
class PermissionsScreen(a: MainActivity) : Screen(a) {
    override val title = "Permissions"
    private lateinit var box: LinearLayout

    override fun build(): View {
        box = ctx.vbox { setPadding(0, ctx.dp(8), 0, ctx.dp(24)) }
        return ctx.scroll(box)
    }

    override fun onShow() = render()

    private fun item(name: String, why: String, granted: Boolean, kind: String): View {
        val c = ctx
        return c.row(
            "${if (granted) "✓ " else "✗ "}$name", why,
            if (granted) null else c.button("Allow", false) {
                if (kind == "notifications") activity.requestNotifications()
                Perms.openSettings(c, kind)
            }
        ) { Perms.openSettings(c, kind) }
    }

    private fun render() {
        box.removeAllViews()
        val s = Perms.status(ctx)
        box.add(item("Notifications", "Alarm, timer and bedtime notifications.", s.notifications, "notifications"))
        box.add(item("Full-screen alarms", "Shows the alarm screen over the lock screen. Can be revoked on Android 14+.", s.fullScreen, "fullScreen"))
        box.add(item("Exact alarms", "Lets timers finish on time. Alarms use the system alarm-clock API and do not need this.", s.exactAlarm, "exactAlarm"))
        box.add(item("Unrestricted battery use", "Stops phone makers from putting Clock to sleep. Recommended on Oppo, Realme, Xiaomi, Samsung and similar phones.", s.battery, "battery"))
        box.add(ctx.label(
            "Camera access is requested only when you scan a QR code. Some phone makers also have an \"auto-start\" or " +
                "\"app launch\" page in system settings; if alarms are late or missing after a reboot, allow Clock there too.",
            13f, ctx.cSubtext
        ).apply { setPadding(ctx.dp(16), ctx.dp(16), ctx.dp(16), 0) })
    }
}
