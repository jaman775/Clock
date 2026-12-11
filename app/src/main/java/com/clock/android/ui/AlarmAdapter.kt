package com.clock.android.ui

import android.content.Context
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.clock.android.R
import com.clock.android.alarm.AlarmTimeCalculator
import com.clock.android.data.AlarmEntity
import com.clock.android.data.ScheduleType
import com.clock.android.databinding.ItemAlarmBinding
import com.clock.android.util.ClockFormat
import java.time.DayOfWeek
import java.time.format.TextStyle
import java.util.Locale

class AlarmAdapter(
    private val onToggle: (AlarmEntity, Boolean) -> Unit,
    private val onClick: (AlarmEntity) -> Unit,
    private val onLongClick: (AlarmEntity) -> Unit,
) : ListAdapter<AlarmEntity, AlarmAdapter.VH>(Diff) {

    class VH(val b: ItemAlarmBinding) : RecyclerView.ViewHolder(b.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
        VH(ItemAlarmBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun onBindViewHolder(holder: VH, position: Int) {
        val a = getItem(position)
        val ctx = holder.itemView.context
        holder.b.time.text = ClockFormat.time(ctx, a.hour, a.minute)
        holder.b.summary.text = describe(ctx, a)
        holder.b.toggle.setOnCheckedChangeListener(null)
        holder.b.toggle.isChecked = a.enabled
        holder.b.toggle.setOnCheckedChangeListener { _, on -> onToggle(a, on) }
        holder.b.root.setOnClickListener { onClick(a) }
        holder.b.root.setOnLongClickListener { onLongClick(a); true }
    }

    companion object {
        private val Diff = object : DiffUtil.ItemCallback<AlarmEntity>() {
            override fun areItemsTheSame(o: AlarmEntity, n: AlarmEntity) = o.id == n.id
            override fun areContentsTheSame(o: AlarmEntity, n: AlarmEntity) = o == n
        }

        fun describe(ctx: Context, a: AlarmEntity): String {
            val schedule = when (a.scheduleType) {
                ScheduleType.ONCE -> ctx.getString(R.string.repeat_once)
                ScheduleType.WEEKLY -> weekdays(ctx, a.daysMask)
                ScheduleType.SPECIFIC_DATES -> ctx.getString(R.string.repeat_dates, AlarmTimeCalculator.parseDates(a.specificDates).size)
                ScheduleType.DATE_RANGE -> ctx.getString(R.string.repeat_range)
            }
            return if (a.label.isBlank()) schedule else "${a.label} · $schedule"
        }

        private fun weekdays(ctx: Context, mask: Int): String {
            if ((mask and 0x7F) == 0 || (mask and 0x7F) == 0x7F) return ctx.getString(R.string.repeat_daily)
            return DayOfWeek.entries.filter { ((mask shr (it.value - 1)) and 1) == 1 }
                .joinToString(", ") { it.getDisplayName(TextStyle.SHORT, Locale.getDefault()) }
        }
    }
}
