package com.clock.android.ui

import android.os.Bundle
import android.view.WindowManager
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.isVisible
import androidx.core.view.updatePadding
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.clock.android.BuildConfig
import com.clock.android.R
import com.clock.android.alarm.AlarmService
import com.clock.android.clockApp
import com.clock.android.data.AlarmEntity
import com.clock.android.data.DismissMode
import com.clock.android.databinding.ActivityRingingBinding
import com.google.android.material.slider.Slider
import kotlinx.coroutines.launch

/**
 * Full-screen alarm UI. Shown over the lock screen via the notification's full-screen intent.
 *
 * Challenge alarms (TEXT_TYPING / QR_CODE) show NO stop button, NO slider and NO snooze.
 * Back is swallowed for every alarm. Hardware keys are deliberately not handled: Power turns the
 * screen off and Volume changes the alarm stream, neither dismisses anything (the service owns the
 * sound). The challenge UI itself is added in the next development step.
 */
class RingingActivity : AppCompatActivity() {
    private lateinit var b: ActivityRingingBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setShowWhenLocked(true)
        setTurnScreenOn(true)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        b = ActivityRingingBinding.inflate(layoutInflater)
        setContentView(b.root)
        ViewCompat.setOnApplyWindowInsetsListener(b.root) { v, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.updatePadding(bars.left, bars.top, bars.right, bars.bottom)
            insets
        }

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() { /* swallowed on purpose */ }
        })

        b.snoozeButton.setOnClickListener { AlarmService.snooze(this) }
        b.stopButton.setOnClickListener { AlarmService.dismiss(this, verified = true) } // service re-checks the mode
        b.dismissSlider.addOnChangeListener { _, value, fromUser ->
            if (fromUser && value >= 100f) AlarmService.dismiss(this, verified = true)
        }
        b.dismissSlider.addOnSliderTouchListener(object : Slider.OnSliderTouchListener {
            override fun onStartTrackingTouch(slider: Slider) {}
            override fun onStopTrackingTouch(slider: Slider) { if (slider.value < 100f) slider.value = 0f }
        })
        b.debugForceDismiss.setOnClickListener { AlarmService.dismiss(this, verified = true) }

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                AlarmService.ringingId.collect { id ->
                    if (id == null) finishAndRemoveTask() else render(id)
                }
            }
        }
    }

    private suspend fun render(id: Long) {
        val a: AlarmEntity = clockApp.repository.get(id) ?: return
        b.label.text = a.label.ifBlank { getString(R.string.alarm_default_label) }
        val sound = getString(if (a.soundUri == null) R.string.status_sound_default else R.string.status_sound_custom)
        val vib = getString(if (a.vibrate) R.string.status_vibration_on else R.string.status_vibration_off)
        b.status.text = "$sound · $vib"
        b.mode.setText(
            when (a.dismissMode) {
                DismissMode.NORMAL -> R.string.mode_normal
                DismissMode.TEXT_TYPING -> R.string.mode_text
                DismissMode.QR_CODE -> R.string.mode_qr
            },
        )
        val normal = a.dismissMode == DismissMode.NORMAL
        b.normalPanel.isVisible = normal
        b.challengePanel.isVisible = !normal
        b.snoozeButton.isVisible = normal && (a.maxSnoozes < 0 || a.snoozeCount < a.maxSnoozes)
        // Debug builds only: lets developers escape while the challenge UI does not exist yet.
        b.debugForceDismiss.isVisible = BuildConfig.DEBUG && !normal
    }
}
