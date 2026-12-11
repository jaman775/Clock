package com.clock.android.ui

import android.Manifest
import android.app.NotificationManager
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.text.format.DateFormat
import android.view.LayoutInflater
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.isVisible
import androidx.core.view.updatePadding
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.LinearLayoutManager
import com.clock.android.R
import com.clock.android.data.AlarmEntity
import com.clock.android.data.ScheduleType
import com.clock.android.databinding.ActivityMainBinding
import com.clock.android.databinding.DialogAlarmOptionsBinding
import com.google.android.material.chip.Chip
import com.google.android.material.chip.ChipDrawable
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.timepicker.MaterialTimePicker
import com.google.android.material.timepicker.TimeFormat
import kotlinx.coroutines.launch
import java.time.DayOfWeek
import java.time.format.TextStyle
import java.util.Locale

/**
 * Minimal alarm list used to exercise the engine. The full Google-Clock-style UI
 * (bottom navigation, full alarm editor with dismissal-method picker) comes in the next step.
 */
class MainActivity : AppCompatActivity() {
    private lateinit var b: ActivityMainBinding
    private val vm: AlarmListViewModel by viewModels()
    private val notificationPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        b = ActivityMainBinding.inflate(layoutInflater)
        setContentView(b.root)
        ViewCompat.setOnApplyWindowInsetsListener(b.root) { v, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.updatePadding(bars.left, bars.top, bars.right, bars.bottom)
            insets
        }

        val adapter = AlarmAdapter(
            onToggle = { a, on -> vm.setEnabled(a, on) },
            onClick = ::showEditor,
            onLongClick = ::confirmDelete,
        )
        b.list.layoutManager = LinearLayoutManager(this)
        b.list.adapter = adapter
        b.fab.setOnClickListener { showEditor(null) }

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                vm.alarms.collect { list ->
                    adapter.submitList(list)
                    b.empty.isVisible = list.isEmpty()
                    b.nextAlarm.text = nextAlarmText(list)
                }
            }
        }

        askForPermissions()
        vm.resync() // cheap safety net: re-arms anything AlarmManager may have lost
    }

    private fun askForPermissions() {
        notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        val nm = getSystemService(NotificationManager::class.java)
        if (!nm.canUseFullScreenIntent()) {
            MaterialAlertDialogBuilder(this)
                .setTitle(R.string.fsi_title)
                .setMessage(R.string.fsi_message)
                .setPositiveButton(R.string.open_settings) { _, _ ->
                    startActivity(
                        Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT, Uri.parse("package:$packageName")),
                    )
                }
                .setNegativeButton(R.string.not_now, null)
                .show()
        }
    }

    private fun nextAlarmText(list: List<AlarmEntity>): String {
        val now = System.currentTimeMillis()
        val next = list.filter { it.enabled }.mapNotNull { it.nextTriggerAt }.filter { it > now }.minOrNull()
            ?: return getString(R.string.next_alarm_none)
        val mins = (next - now) / 60_000
        val parts = buildList {
            if (mins / 1440 > 0) add("${mins / 1440} d")
            if (mins % 1440 / 60 > 0) add("${mins % 1440 / 60} h")
            if (mins % 60 > 0 || isEmpty()) add("${mins % 60} min")
        }
        return getString(R.string.next_alarm_in, parts.joinToString(" "))
    }

    private fun showEditor(existing: AlarmEntity?) {
        val picker = MaterialTimePicker.Builder()
            .setTimeFormat(if (DateFormat.is24HourFormat(this)) TimeFormat.CLOCK_24H else TimeFormat.CLOCK_12H)
            .setHour(existing?.hour ?: 7)
            .setMinute(existing?.minute ?: 0)
            .setTitleText(R.string.set_time)
            .build()
        picker.addOnPositiveButtonClickListener {
            val complex = existing?.scheduleType == ScheduleType.SPECIFIC_DATES ||
                existing?.scheduleType == ScheduleType.DATE_RANGE
            if (complex) vm.save(existing!!.copy(hour = picker.hour, minute = picker.minute, enabled = true))
            else showOptions(existing, picker.hour, picker.minute)
        }
        picker.show(supportFragmentManager, "time")
    }

    private fun showOptions(existing: AlarmEntity?, hour: Int, minute: Int) {
        val d = DialogAlarmOptionsBinding.inflate(LayoutInflater.from(this))
        d.labelInput.setText(existing?.label.orEmpty())
        val chips = DayOfWeek.entries.map { day ->
            Chip(this).apply {
                setChipDrawable(ChipDrawable.createFromAttributes(context, null, 0, com.google.android.material.R.style.Widget_Material3_Chip_Filter))
                text = day.getDisplayName(TextStyle.SHORT, Locale.getDefault())
                isCheckable = true
                isChecked = existing != null && ((existing.daysMask shr (day.value - 1)) and 1) == 1
                d.dayChips.addView(this)
            }
        }
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.title_alarm)
            .setView(d.root)
            .setPositiveButton(R.string.save) { _, _ ->
                val mask = chips.withIndex().sumOf { (i, c) -> if (c.isChecked) 1 shl i else 0 }
                val base = existing ?: AlarmEntity(hour = hour, minute = minute)
                vm.save(
                    base.copy(
                        hour = hour, minute = minute, enabled = true,
                        label = d.labelInput.text?.toString().orEmpty().trim(),
                        daysMask = mask,
                        scheduleType = if (mask == 0) ScheduleType.ONCE else ScheduleType.WEEKLY,
                    ),
                )
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    private fun confirmDelete(a: AlarmEntity) {
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.delete_alarm_title)
            .setPositiveButton(R.string.delete) { _, _ -> vm.delete(a) }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }
}
