package com.clock.android

import android.graphics.Bitmap
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import java.text.DateFormat
import java.util.Date

/** Manage the single universal QR credential. */
class QrScreen(a: MainActivity) : Screen(a) {
    override val title = "QR code"
    private lateinit var box: LinearLayout

    override fun build(): View {
        box = ctx.vbox(ctx.dp(16))
        return ctx.scroll(box)
    }

    override fun onShow() = render()

    private fun confirmReplace(then: () -> Unit) {
        if (!QrCredential.has(ctx)) { then(); return }
        ctx.confirm(
            "Replace QR code?",
            "The current QR code will stop working immediately for every alarm that uses QR dismissal. " +
                "Make sure you can reach the new code when the alarm rings.",
            "Replace", then
        )
    }

    private fun generate() = confirmReplace {
        try {
            QrCredential.generate(ctx)
            ctx.toast("New QR code created. Save or print it now.")
        } catch (e: Exception) { ctx.toast("Could not store the QR code securely on this device.") }
        render()
    }

    private fun scanExisting() {
        activity.requestCamera { granted ->
            if (!granted) { ctx.toast("Camera permission is needed to scan a QR code."); return@requestCamera }
            activity.push(QrScanScreen(activity, "Scan QR code", "Point the camera at the QR code you want to use as your alarm key.") { code ->
                confirmReplace {
                    try { QrCredential.register(ctx, code); ctx.toast("QR code registered.") }
                    catch (e: IllegalArgumentException) { ctx.toast(e.message ?: "This QR code cannot be used.") }
                    catch (e: Exception) { ctx.toast("Could not store the QR code securely on this device.") }
                    render()
                }
            })
        }
    }

    private fun testScanner() {
        activity.requestCamera { granted ->
            if (!granted) { ctx.toast("Camera permission is needed to scan a QR code."); return@requestCamera }
            activity.push(QrScanScreen(activity, "Test scanner", "Scan any QR code to check the camera and the flashlight.") { code ->
                ctx.toast(if (QrCredential.verify(ctx, code)) "Scanner works: this is your registered QR code." else "Scanner works, but this is a different QR code.")
            })
        }
    }

    private fun render() {
        box.removeAllViews()
        box.add(ctx.label(
            "One QR code works for every alarm set to QR dismissal. Print it and keep it somewhere you have to get up to reach, such as the bathroom.",
            14f, ctx.cSubtext
        ))
        val value = QrCredential.value(ctx)
        if (value != null) {
            val bmp: Bitmap = ImageActions.renderQr(value)
            box.add(ImageView(ctx).apply {
                setImageBitmap(bmp)
                setBackgroundColor(android.graphics.Color.WHITE)
                contentDescription = "Your registered QR code"
                scaleType = ImageView.ScaleType.FIT_CENTER
            }, LinearLayout.LayoutParams(ctx.dp(240), ctx.dp(240)).apply { gravity = Gravity.CENTER_HORIZONTAL; topMargin = ctx.dp(16) })
            val at = QrCredential.registeredAt(ctx)
            if (at != null) {
                box.add(ctx.label(
                    "${if (QrCredential.isGenerated(ctx)) "Created" else "Registered"} ${DateFormat.getDateInstance().format(Date(at))}",
                    12f, ctx.cSubtext
                ).apply { gravity = Gravity.CENTER }, lp(MATCH, WRAP, 0f, 0, ctx.dp(4), 0, ctx.dp(12)))
            }
            box.add(ctx.hbox {
                gravity = Gravity.CENTER
                add(ctx.button("Save", false) {
                    ctx.toast(if (ImageActions.save(ctx, bmp) != null) "Saved to Pictures/Clock." else "Could not save the image.")
                }, lp(WRAP, WRAP, 0f, ctx.dp(4), 0, ctx.dp(4), 0))
                add(ctx.button("Share", false) {
                    if (!ImageActions.share(ctx, bmp)) ctx.toast("Could not share the image.")
                }, lp(WRAP, WRAP, 0f, ctx.dp(4), 0, ctx.dp(4), 0))
                add(ctx.button("Print", false) {
                    try { ImageActions.print(ctx, bmp) } catch (e: Exception) { ctx.toast("Could not start printing.") }
                }, lp(WRAP, WRAP, 0f, ctx.dp(4), 0, ctx.dp(4), 0))
            })
            box.add(ctx.button("Test scanner (camera + flashlight)", false) { testScanner() }, lp(MATCH, WRAP, 0f, 0, ctx.dp(16), 0, 0))
            box.add(ctx.label("Replace", 14f, ctx.cSubtext, bold = true), lp(MATCH, WRAP, 0f, 0, ctx.dp(24), 0, ctx.dp(8)))
        } else {
            box.add(ctx.card { add(ctx.label("No QR code is registered yet.", 16f)) }, lp(MATCH, WRAP, 0f, 0, ctx.dp(16), 0, ctx.dp(16)))
        }
        box.add(ctx.button(if (value != null) "Create a new QR code" else "Create a QR code") { generate() })
        box.add(ctx.button("Scan an existing QR code", false) { scanExisting() }, lp(MATCH, WRAP, 0f, 0, ctx.dp(8), 0, 0))
        box.add(ctx.label(
            "Lost access to your code, or is the camera broken? A challenge alarm offers an emergency stop after it has rung for 5 minutes: " +
                "press and hold the button for 10 seconds.",
            12f, ctx.cSubtext
        ), lp(MATCH, WRAP, 0f, 0, ctx.dp(24), 0, 0))
    }
}

/** Full-screen scanner; delivers the first decoded code and closes itself. */
class QrScanScreen(
    a: MainActivity,
    override val title: String,
    private val hint: String,
    private val onCode: (String) -> Unit,
) : Screen(a) {
    private lateinit var container: FrameLayout
    private var scanner: QrScannerView? = null
    private var delivered = false

    override fun build(): View {
        container = FrameLayout(ctx).apply { setPadding(ctx.dp(16), ctx.dp(8), ctx.dp(16), ctx.dp(16)) }
        return container
    }

    override fun onShow() {
        container.removeAllViews()
        val col = ctx.vbox()
        col.add(ctx.label(hint, 14f, ctx.cSubtext), lp(MATCH, WRAP, 0f, 0, 0, 0, ctx.dp(12)))
        val s = QrScannerView(ctx, activity, onCode = { code ->
            if (!delivered) { delivered = true; activity.pop(); onCode(code) }
        })
        scanner = s
        col.add(s, lp(MATCH, 0, 1f))
        container.addView(col, FrameLayout.LayoutParams(MATCH, MATCH))
        s.start()
    }

    override fun onHide() {
        scanner?.stop()
        scanner = null
        container.removeAllViews()
    }
}
