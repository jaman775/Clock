package com.clock.android

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.TextView
import androidx.activity.OnBackPressedCallback
import androidx.core.content.ContextCompat
import java.util.Calendar

/**
 * Ringing screen shown over the lock screen. Sound and vibration belong to [AlarmService], not to
 * this screen, so closing it (or a crash here) never silences an alarm and a wrong challenge answer
 * cannot stop it. Challenge alarms show no Stop / Snooze / swipe control.
 */
class AlarmActivity : BaseActivity() {
    companion object {
        private const val EMERGENCY_AFTER_MS = 5 * 60_000L
        private const val EMERGENCY_HOLD_S = 10
    }

    private var alarmId = -1
    private var receiverRegistered = false
    private var stopping = false
    private val handler = Handler(Looper.getMainLooper())
    private var scanner: QrScannerView? = null
    private lateinit var clockView: TextView
    private lateinit var emergencyBox: LinearLayout
    private var emergencyShown = false
    private lateinit var alarm: AlarmData
    private var wrongQrMessage: TextView? = null
    private var ignoreQrUntil = 0L

    private val ended = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) { finishAndRemoveTask() }
    }

    override fun themeRes(): Int = R.style.Theme_Clock_Dark // the ringing screen is always dark

    override fun onCreate(savedInstanceState: Bundle?) {
        alarmId = intent.getIntExtra(AlarmScheduler.EXTRA_ALARM_ID, -1)
        setShowWhenLocked(true)
        setTurnScreenOn(true)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        super.onCreate(savedInstanceState)

        val a = AlarmStore.get(this, alarmId)
        if (a == null || !AlarmService.isRinging(alarmId)) { finishAndRemoveTask(); return } // stale notification tap
        alarm = a

        ContextCompat.registerReceiver(this, ended, IntentFilter(AlarmService.ACTION_RING_ENDED), ContextCompat.RECEIVER_NOT_EXPORTED)
        receiverRegistered = true
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() { /* the back gesture never dismisses a ringing alarm */ }
        })
        buildUi()
        tick()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        val id = intent.getIntExtra(AlarmScheduler.EXTRA_ALARM_ID, -1)
        if (id != -1 && id != alarmId) { setIntent(intent); recreate() }
    }

    private fun stop() {
        if (stopping) return
        stopping = true
        AlarmService.stopRinging(this, alarmId)
        handler.postDelayed({ finishAndRemoveTask() }, 1500) // in case the service was already gone
    }

    private fun snooze() {
        if (stopping) return
        stopping = true
        AlarmService.snooze(this, alarmId)
        handler.postDelayed({ finishAndRemoveTask() }, 1500)
    }

    private fun buildUi() {
        val use24h = Prefs.use24h(this)
        clockView = label("", 72f, light = true).apply { gravity = Gravity.CENTER }
        emergencyBox = vbox()
        val body = vbox(dp(24)) {
            add(clockView, lp(MATCH, WRAP, 0f, 0, dp(32), 0, dp(8)))
            if (alarm.label.isNotEmpty()) add(label(alarm.label, 22f).apply { gravity = Gravity.CENTER })
            add(space(32))
            when (alarm.mode) {
                "text" -> add(TextChallengeView(this@AlarmActivity, SentenceBank.pick()) { stop() })
                "qr" -> add(qrContent())
                else -> {
                    add(SwipeToDismissView(this@AlarmActivity) { stop() })
                    add(hbox {
                        add(button("Snooze ${alarm.snoozeMinutes} min", false) { snooze() }, lp(0, WRAP, 1f, 0, dp(16), dp(6), 0))
                        add(button("STOP") { stop() }, lp(0, WRAP, 1f, dp(6), dp(16), 0, 0))
                    })
                }
            }
            add(space(24))
            add(emergencyBox)
        }
        val root = vbox {
            fitsSystemWindows = true
            setBackgroundColor(cBg)
            add(scroll(body))
        }
        setContentView(root)
        clockView.text = Fmt.clock(Calendar.getInstance().get(Calendar.HOUR_OF_DAY), Calendar.getInstance().get(Calendar.MINUTE), use24h)
    }

    private fun qrContent(): LinearLayout = vbox {
        if (!QrCredential.has(this@AlarmActivity)) {
            // Only reachable if the credential was lost (e.g. restored data): a challenge is impossible,
            // so offer a plain stop instead of trapping the user.
            add(label("No QR code is registered on this device, so this alarm cannot ask for one.", 15f).apply { gravity = Gravity.CENTER })
            add(button("Stop alarm") { stop() }, lp(MATCH, WRAP, 0f, 0, dp(12), 0, 0))
            return@vbox
        }
        add(label("Scan your registered QR code to stop the alarm", 14f, cSubtext, bold = true).apply { gravity = Gravity.CENTER })
        val holder = vbox()
        add(holder, lp(MATCH, dp(340), 0f, 0, dp(12), 0, 0))
        val msg = label("", 14f, C_ERROR).apply { gravity = Gravity.CENTER }
        wrongQrMessage = msg
        add(msg, lp(MATCH, WRAP, 0f, 0, dp(8), 0, 0))
        requestCamera { granted ->
            if (!granted) {
                holder.addView(label("Camera permission is denied, so the QR code cannot be scanned.", 15f, C_ERROR).apply { gravity = Gravity.CENTER })
                holder.addView(button("Allow camera", false) { Perms.openSettings(this@AlarmActivity, "app") }, lp(MATCH, WRAP, 0f, dp(12), 0, 0))
                return@requestCamera
            }
            val s = QrScannerView(this@AlarmActivity, this@AlarmActivity, onCode = { code -> onQr(code) }, onError = {})
            scanner = s
            holder.addView(s, lp(MATCH, MATCH))
            s.start()
        }
    }

    private fun onQr(code: String) {
        if (stopping || System.currentTimeMillis() < ignoreQrUntil) return
        if (QrCredential.verify(this, code)) {
            stop()
        } else {
            ignoreQrUntil = System.currentTimeMillis() + 2000 // throttle repeated wrong scans
            wrongQrMessage?.text = "That is not your registered QR code. The alarm keeps ringing."
        }
    }

    /** Clock + emergency-stop availability; challenge alarms only. */
    private fun tick() {
        val now = Calendar.getInstance()
        clockView.text = Fmt.clock(now.get(Calendar.HOUR_OF_DAY), now.get(Calendar.MINUTE), Prefs.use24h(this))
        if (alarm.isChallenge) {
            val ringing = System.currentTimeMillis() - AlarmService.startedAtMs
            if (ringing >= EMERGENCY_AFTER_MS) {
                if (!emergencyShown) {
                    emergencyShown = true
                    emergencyBox.removeAllViews()
                    emergencyBox.addView(HoldButton(this, EMERGENCY_HOLD_S) { stop() })
                }
            } else {
                emergencyBox.removeAllViews()
                val left = EMERGENCY_AFTER_MS - ringing
                emergencyBox.addView(label("Emergency stop available in ${Fmt.timer(left)}", 12f, cSubtext).apply { gravity = Gravity.CENTER })
            }
        }
        handler.postDelayed({ tick() }, 1000)
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        scanner?.stop()
        if (receiverRegistered) unregisterReceiver(ended)
        super.onDestroy()
    }
}
