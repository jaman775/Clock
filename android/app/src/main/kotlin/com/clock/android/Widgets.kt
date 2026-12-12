package com.clock.android

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.text.format.DateUtils
import android.widget.RemoteViews

object ClockWidgets {
    fun nextAlarmText(ctx: Context): String {
        val ms = AlarmScheduler.nextAlarmMillis(ctx) ?: return ctx.getString(R.string.widget_no_alarm)
        return DateUtils.formatDateTime(
            ctx, ms,
            DateUtils.FORMAT_SHOW_TIME or DateUtils.FORMAT_SHOW_WEEKDAY or DateUtils.FORMAT_ABBREV_WEEKDAY
        )
    }

    fun updateAll(ctx: Context) {
        val mgr = AppWidgetManager.getInstance(ctx)
        val clockIds = mgr.getAppWidgetIds(ComponentName(ctx, ClockWidgetProvider::class.java))
        if (clockIds.isNotEmpty()) ClockWidgetProvider.render(ctx, mgr, clockIds)
    }

    fun openApp(ctx: Context, tab: Int, req: Int): PendingIntent = PendingIntent.getActivity(
        ctx, req, Intent(ctx, MainActivity::class.java).putExtra("tab", tab)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )
}

/** Clock + date + next alarm. The clock face is a TextClock, so it ticks without wake-ups. */
class ClockWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) = render(context, manager, ids)

    companion object {
        fun render(ctx: Context, manager: AppWidgetManager, ids: IntArray) {
            val views = RemoteViews(ctx.packageName, R.layout.widget_clock)
            views.setTextViewText(R.id.widget_next_alarm, ClockWidgets.nextAlarmText(ctx))
            views.setOnClickPendingIntent(R.id.widget_clock_root, ClockWidgets.openApp(ctx, 0, 11))
            manager.updateAppWidget(ids, views)
        }
    }
}

/** Shortcut that opens the Timer tab (tab 1). */
class TimerWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        val views = RemoteViews(context.packageName, R.layout.widget_timer)
        views.setOnClickPendingIntent(R.id.widget_timer_root, ClockWidgets.openApp(context, 1, 12))
        manager.updateAppWidget(ids, views)
    }
}

/** Analogue clock (transparent). The hands are drawn by the system AnalogClock view. */
class AnalogWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        val views = RemoteViews(context.packageName, R.layout.widget_analog)
        views.setOnClickPendingIntent(R.id.widget_analog_root, ClockWidgets.openApp(context, 0, 13))
        manager.updateAppWidget(ids, views)
    }
}
