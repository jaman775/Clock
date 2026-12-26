package com.clock.android

import android.content.Intent
import android.os.Bundle
import io.flutter.embedding.android.FlutterActivity
import io.flutter.embedding.engine.FlutterEngine

class MainActivity : FlutterActivity() {
    /** Tab requested by a widget / notification (0 alarm, 1 timer, 2 stopwatch). */
    var launchTab: Int = 0
        private set
    private var channel: ClockChannel? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        launchTab = intent.getIntExtra("tab", 0)
        super.onCreate(savedInstanceState)
    }

    override fun configureFlutterEngine(flutterEngine: FlutterEngine) {
        super.configureFlutterEngine(flutterEngine)
        channel = ClockChannel(applicationContext, this, flutterEngine.dartExecutor.binaryMessenger)
    }

    /** Opening the app while an alarm rings always leads to the Stop screen. */
    override fun onResume() {
        super.onResume()
        val id = AlarmService.ringingAlarmId
        if (id != -1) {
            startActivity(
                Intent(this, AlarmActivity::class.java)
                    .putExtra(AlarmScheduler.EXTRA_ALARM_ID, id)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        launchTab = intent.getIntExtra("tab", 0)
    }

    @Deprecated("Needed for the ringtone picker result")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        channel?.onActivityResult(requestCode, resultCode, data)
    }
}
