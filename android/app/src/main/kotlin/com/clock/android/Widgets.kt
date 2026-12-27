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
import android.text.format.DateFormat
import android.widget.RemoteViews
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

        /** 5x7 dot glyphs, one string per row. */
        private val GLYPHS = mapOf(
            '0' to "01110 10001 10011 10101 11001 10001 01110",
            '1' to "00100 01100 00100 00100 00100 00100 01110",
            '2' to "01110 10001 00001 00010 00100 01000 11111",
            '3' to "11110 00001 00001 01110 00001 00001 11110",
            '4' to "00010 00110 01010 10010 11111 00010 00010",
            '5' to "11111 10000 11110 00001 00001 10001 01110",
            '6' to "00110 01000 10000 11110 10001 10001 01110",
            '7' to "11111 00001 00010 00100 01000 01000 01000",
            '8' to "01110 10001 10001 01110 10001 10001 01110",
            '9' to "01110 10001 10001 01111 00001 00010 01100",
            ':' to "0 0 1 0 1 0 0",
        )

        private fun dots(time: String): Bitmap {
            val cell = 30f
            val rows = time.map { GLYPHS.getValue(it).split(" ") }
            val columns = rows.sumOf { it[0].length } + rows.size - 1
            val bitmap = Bitmap.createBitmap((columns * cell).toInt(), (7 * cell).toInt(), Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                setShadowLayer(4f, 0f, 2f, 0x66000000)
            }
            var left = 0
            for (glyph in rows) {
                glyph.forEachIndexed { y, row ->
                    row.forEachIndexed { x, on ->
                        if (on == '1') canvas.drawCircle((left + x + 0.5f) * cell, (y + 0.5f) * cell, cell * 0.42f, paint)
                    }
                }
                left += glyph[0].length + 1
            }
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
            views.setImageViewBitmap(R.id.widget_time, dots(time))
            views.setContentDescription(R.id.widget_time, time)
            manager.updateAppWidget(ids, views)
            scheduleTick(ctx)
        }
    }
}
