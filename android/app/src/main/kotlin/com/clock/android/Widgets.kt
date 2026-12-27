package com.clock.android

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.Typeface
import android.text.format.DateFormat
import android.widget.RemoteViews
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

object ClockWidgets {
    /** Re-renders the clock widget (the clock itself ticks on its own through TextClock). */
    fun updateAll(ctx: Context) {
        val mgr = AppWidgetManager.getInstance(ctx)
        val ids = mgr.getAppWidgetIds(ComponentName(ctx, ClockWidgetProvider::class.java))
        if (ids.isNotEmpty()) ClockWidgetProvider.render(ctx, mgr, ids)
    }

    fun openApp(ctx: Context, tab: Int, req: Int): PendingIntent = PendingIntent.getActivity(
        ctx, req, Intent(ctx, MainActivity::class.java).putExtra("tab", tab)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )
}

/** The only home-screen widget: transparent clock with the date. Tapping it opens the app. */
class ClockWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) = render(context, manager, ids)

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == ACTION_TICK) ClockWidgets.updateAll(context) else super.onReceive(context, intent)
    }

    companion object {
        private const val ACTION_TICK = "com.clock.android.WIDGET_TICK"

        /** Time and date drawn together, cropped tightly so nothing but the clock takes up room. */
        private fun clockImage(ctx: Context, time: String, date: String): Bitmap {
            val timePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                typeface = ctx.resources.getFont(R.font.dot_digits)
                textSize = 240f
                setShadowLayer(4f, 0f, 2f, 0x66000000)
            }
            val datePaint = Paint(timePaint).apply {
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                textSize = 56f
            }
            val timeBox = Rect()
            timePaint.getTextBounds(time, 0, time.length, timeBox)
            val dot = 10f
            val space = 24f
            val dateWidth = dot * 2 + space + datePaint.measureText(date)
            val pad = 6f
            val gap = 28f
            val dateHeight = datePaint.descent() - datePaint.ascent()
            val width = maxOf(timeBox.width().toFloat(), dateWidth) + 2 * pad
            val height = timeBox.height() + gap + dateHeight + 2 * pad
            val bitmap = Bitmap.createBitmap(width.toInt() + 1, height.toInt() + 1, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)
            canvas.drawText(time, (width - timeBox.width()) / 2 - timeBox.left, pad - timeBox.top, timePaint)
            val left = (width - dateWidth) / 2
            val top = pad + timeBox.height() + gap
            canvas.drawCircle(left + dot, top + dateHeight / 2, dot, Paint(datePaint).apply { color = 0xFFD71921.toInt() })
            canvas.drawText(date, left + dot * 2 + space, top - datePaint.ascent(), datePaint)
            return bitmap
        }

        /** Redraws at the next minute. Does not wake a sleeping phone. */
        private fun scheduleTick(ctx: Context) {
            val tick = PendingIntent.getBroadcast(
                ctx, 12, Intent(ctx, ClockWidgetProvider::class.java).setAction(ACTION_TICK),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val next = (System.currentTimeMillis() / 60_000 + 1) * 60_000
            val alarms = ctx.getSystemService(AlarmManager::class.java)
            try {
                alarms.setExact(AlarmManager.RTC, next, tick)
            } catch (e: SecurityException) {
                alarms.set(AlarmManager.RTC, next, tick)
            }
        }

        fun render(ctx: Context, manager: AppWidgetManager, ids: IntArray) {
            val views = RemoteViews(ctx.packageName, R.layout.widget_clock)
            views.setOnClickPendingIntent(R.id.widget_clock_root, ClockWidgets.openApp(ctx, 0, 11))
            val pattern = if (DateFormat.is24HourFormat(ctx)) "HH:mm" else "h:mm"
            val time = LocalTime.now().format(DateTimeFormatter.ofPattern(pattern, Locale.US))
            val date = LocalDate.now().format(DateTimeFormatter.ofPattern("EEE, MMM d", Locale.getDefault()))
            views.setImageViewBitmap(R.id.widget_clock_root, clockImage(ctx, time, date))
            views.setContentDescription(R.id.widget_clock_root, "$time, $date")
            manager.updateAppWidget(ids, views)
            scheduleTick(ctx)
        }
    }
}
