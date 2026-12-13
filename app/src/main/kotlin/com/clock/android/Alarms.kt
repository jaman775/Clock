package com.clock.android

import android.content.Context
import java.time.ZonedDateTime

/** Alarm repository on top of the native store. Every write re-arms AlarmManager. */
object Alarms {
    /** Reserved id of the wake-up alarm owned by the Bedtime feature. */
    const val BEDTIME_ID = 900000000

    fun all(ctx: Context): List<AlarmData> = AlarmStore.loadAll(ctx)

    /** User-visible alarms (the Bedtime wake-up alarm is managed on its own screen), by time of day. */
    fun visible(ctx: Context): List<AlarmData> =
        all(ctx).filter { !it.isBedtime }.sortedBy { it.hour * 60 + it.minute }

    fun byId(ctx: Context, id: Int): AlarmData? = all(ctx).firstOrNull { it.id == id }

    fun nextId(ctx: Context): Int = (all(ctx).filter { !it.isBedtime }.maxOfOrNull { it.id } ?: 0) + 1

    fun save(ctx: Context, list: List<AlarmData>) {
        val oldIds = AlarmStore.loadAll(ctx).map { it.id }
        AlarmStore.saveAll(ctx, list)
        val newIds = list.map { it.id }.toSet()
        oldIds.filter { it !in newIds }.forEach { AlarmScheduler.cancel(ctx, it) }
        AlarmScheduler.rescheduleAll(ctx)
    }

    fun upsert(ctx: Context, alarm: AlarmData) {
        val list = all(ctx).toMutableList()
        val i = list.indexOfFirst { it.id == alarm.id }
        if (i >= 0) list[i] = alarm else list.add(alarm)
        save(ctx, list)
    }

    fun remove(ctx: Context, id: Int) = save(ctx, all(ctx).filter { it.id != id })

    fun setEnabled(ctx: Context, id: Int, enabled: Boolean) {
        byId(ctx, id)?.let { upsert(ctx, it.copy(enabled = enabled)) }
    }

    /** Earliest enabled alarm (bedtime wake-up included) with its next ring time. */
    fun next(ctx: Context): Pair<AlarmData, ZonedDateTime>? {
        val now = ZonedDateTime.now()
        return all(ctx).filter { it.enabled }
            .mapNotNull { a -> NextTrigger.compute(a.hour, a.minute, a.days, now)?.let { a to it } }
            .minByOrNull { it.second.toInstant() }
    }
}
