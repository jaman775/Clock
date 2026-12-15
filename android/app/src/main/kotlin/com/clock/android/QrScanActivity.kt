package com.clock.android

import android.content.Intent
import android.os.Bundle
import android.view.Gravity
import android.view.ViewGroup
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts

/**
 * Full-screen QR scanner (CameraX + ZXing, fully offline, flashlight button). Returns the first
 * decoded code as RESULT_OK + extra "code", or RESULT_CANCELED when closed. Used by the Flutter
 * UI for registering / testing the QR credential and for the QR alarm challenge.
 */
class QrScanActivity : ComponentActivity() {
    private var scanner: QrScannerView? = null
    private var done = false
    private lateinit var holder: android.widget.LinearLayout

    private val permission = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) startScanner() else showMessage("Camera permission is denied. Allow camera access for Clock in system settings.")
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        setShowWhenLocked(true)
        setTurnScreenOn(true)
        super.onCreate(savedInstanceState)
        holder = vbox(dp(16)) {
            fitsSystemWindows = true
            setBackgroundColor(cBg)
        }
        holder.add(label("Scan your QR code", 22f, bold = true).apply { gravity = Gravity.CENTER })
        holder.add(label("Hold the code inside the frame. Use the flashlight if it is dark.", 14f, cSubtext).apply { gravity = Gravity.CENTER },
            lp(MATCH, WRAP, 0f, 0, dp(4), 0, dp(12)))
        setContentView(holder, ViewGroup.LayoutParams(MATCH, MATCH))
        if (Perms.hasCamera(this)) startScanner() else permission.launch(android.Manifest.permission.CAMERA)
    }

    private fun showMessage(text: String) {
        holder.add(label(text, 15f, C_ERROR).apply { gravity = Gravity.CENTER }, lp(MATCH, WRAP, 1f))
        addCancel()
    }

    private fun addCancel() {
        holder.add(button("Cancel", false) { finish() }, lp(MATCH, WRAP, 0f, 0, dp(12), 0, 0))
    }

    private fun startScanner() {
        val s = QrScannerView(this, this, onCode = { code ->
            if (!done) {
                done = true
                setResult(RESULT_OK, Intent().putExtra("code", code))
                finish()
            }
        }, onError = {})
        scanner = s
        holder.add(s, lp(MATCH, 0, 1f))
        addCancel()
        s.start()
    }

    override fun onDestroy() {
        scanner?.stop()
        super.onDestroy()
    }
}
