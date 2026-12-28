package com.clock.android

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Bundle
import android.view.WindowManager
import androidx.core.content.ContextCompat
import io.flutter.embedding.android.FlutterActivity
import io.flutter.embedding.engine.FlutterEngine

/**
 * Hosts the Flutter ringing screen over the lock screen. The sound/vibration are NOT
 * owned by this activity (AlarmService owns them), so a crash here never silences an
 * alarm, and closing this screen never stops it.
 */
class AlarmActivity : FlutterActivity() {
    var alarmId: Int = -1
        private set
    private var receiverRegistered = false
    private var channel: ClockChannel? = null

    private val ended = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) { finishAndRemoveTask() }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        alarmId = intent.getIntExtra(AlarmScheduler.EXTRA_ALARM_ID, -1)
        setShowWhenLocked(true)
        setTurnScreenOn(true)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        super.onCreate(savedInstanceState)
        if (!AlarmService.isRinging(alarmId)) {
            finishAndRemoveTask() // already stopped / stale notification tap
            return
        }
        ContextCompat.registerReceiver(
            this, ended, IntentFilter(AlarmService.ACTION_RING_ENDED), ContextCompat.RECEIVER_NOT_EXPORTED
        )
        receiverRegistered = true
    }

    override fun configureFlutterEngine(flutterEngine: FlutterEngine) {
        super.configureFlutterEngine(flutterEngine)
        channel = ClockChannel(applicationContext, this, flutterEngine.dartExecutor.binaryMessenger)
    }

    @Deprecated("Needed for the QR scanner result")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        channel?.onActivityResult(requestCode, resultCode, data)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        val newId = intent.getIntExtra(AlarmScheduler.EXTRA_ALARM_ID, -1)
        if (newId != -1 && newId != alarmId) {
            setIntent(intent)
            recreate()
        }
    }

    override fun onDestroy() {
        if (receiverRegistered) unregisterReceiver(ended)
        super.onDestroy()
    }
}
