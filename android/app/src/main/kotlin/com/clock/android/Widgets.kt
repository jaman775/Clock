package com.clock.android

import android.util.TypedValue
import android.text.style.RelativeSizeSpan
import android.text.SpannableString
import android.os.Bundle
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
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.widget.RemoteViews
import java.time.LocalTime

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

    override fun onAppWidgetOptionsChanged(
        context: Context, manager: AppWidgetManager, id: Int, options: Bundle
    ) = ClockWidgets.updateAll(context)

    companion object {
        /** Scales the text with the arc: the picture is 560 x 370 units, fitted into the widget. */
        private fun fitText(ctx: Context, manager: AppWidgetManager, id: Int, views: RemoteViews) {
            val options = manager.getAppWidgetOptions(id)
            val width = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 0).takeIf { it > 0 } ?: 250
            val height = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 0).takeIf { it > 0 } ?: 180
            val unit = minOf(width / 560f, height / 370f)
            views.setTextViewTextSize(R.id.widget_time, TypedValue.COMPLEX_UNIT_DIP, 108f * unit)
            views.setTextViewTextSize(R.id.widget_date, TypedValue.COMPLEX_UNIT_DIP, 26f * unit)
            // "AM"/"PM" is a third of the size of the digits.
            val twelve = SpannableString("h:mm a").apply { setSpan(RelativeSizeSpan(0.34f), 4, 6, 0) }
            views.setCharSequence(R.id.widget_time, "setFormat12Hour", twelve)
            // Push the text down into the lower half of the arc.
            val top = (210f * unit * ctx.resources.displayMetrics.density).toInt()
            views.setViewPadding(R.id.widget_text, 0, top, 0, 0)
        }

        private const val ACTION_TICK = "com.clock.android.WIDGET_TICK"

        private const val SUNRISE = 6 * 60
        private const val SUNSET = 18 * 60
        private const val TWILIGHT = 30 // minutes on each side during which sun and moon swap

        /** A sun or moon on the arc: [progress] 0 is the left end (rising), 1 the right (setting). */
        private class Sky(val sun: Boolean, val progress: Float, val alpha: Float)

        private fun sky(minute: Int): List<Sky> {
            val day = minute in SUNRISE until SUNSET
            val passed = (minute - SUNRISE + 1440) % 720
            val main = Sky(day, passed / 720f, minOf(1f, 0.5f + minOf(passed, 720 - passed) / (2f * TWILIGHT)))
            val other = when {
                passed < TWILIGHT -> Sky(!day, 1f, 0.5f - passed / (2f * TWILIGHT))
                720 - passed < TWILIGHT -> Sky(!day, 0f, 0.5f - (720 - passed) / (2f * TWILIGHT))
                else -> null
            }
            return listOfNotNull(other, main)
        }

        private fun position(progress: Float): Pair<Float, Float> {
            val angle = Math.toRadians(167.0 + 206.0 * progress)
            return Pair((336 + 212 * Math.cos(angle)).toFloat(), (445 + 212 * Math.sin(angle)).toFloat())
        }

        /** 0 high in the sky, 1 on the horizon. */
        private fun low(progress: Float) = maxOf(0f, 1f - minOf(progress, 1f - progress) / 0.15f)

        private fun blend(from: Int, to: Int, t: Float): Int = Color.rgb(
            (Color.red(from) + (Color.red(to) - Color.red(from)) * t).toInt(),
            (Color.green(from) + (Color.green(to) - Color.green(from)) * t).toInt(),
            (Color.blue(from) + (Color.blue(to) - Color.blue(from)) * t).toInt()
        )

        private fun light(sky: Sky): Int =
            if (sky.sun) blend(0xFFFFD36B.toInt(), 0xFFFF7A30.toInt(), low(sky.progress))
            else blend(0xFFDCE6FF.toInt(), 0xFFFFC98A.toInt(), low(sky.progress))

        private fun withAlpha(color: Int, alpha: Float) = (color and 0x00FFFFFF) or ((alpha * 255).toInt() shl 24)

        private fun skyImage(): Bitmap {
            val now = LocalTime.now()
            val bodies = sky(now.hour * 60 + now.minute)
            val main = bodies.last()

            val bitmap = Bitmap.createBitmap(840, 555, Bitmap.Config.ARGB_8888)
            val c = Canvas(bitmap)
            c.scale(1.5f, 1.5f)
            c.translate(-56f, -165f)

            // Faint track, then a trail that brightens towards the sun or moon.
            val arc = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 7f
                strokeCap = Paint.Cap.ROUND
                color = 0x40FFFFFF
            }
            val oval = RectF(124f, 233f, 548f, 657f)
            // The line ends, with rounded tips, a little before and after the sun or moon.
            // Degrees are measured from the left end of the arc.
            fun gap(sky: Sky) = if (sky.sun) 11f else 8f
            var first = 0f
            var last = 206f
            for (other in bodies.dropLast(1)) {
                if (other.progress < 0.5f) first = gap(other) else last = 206f - gap(other)
            }
            val at = 206f * main.progress
            val before = minOf(at - gap(main), last)
            val after = maxOf(at + gap(main), first)
            if (before > first) c.drawArc(oval, 167f + first, before - first, false, arc)
            if (last > after) c.drawArc(oval, 167f + after, last - after, false, arc)
            val tint = light(main)
            val trail = before - first
            val steps = (trail / 4f).toInt()
            for (i in 0 until steps) {
                arc.color = blend(0xFF3E3E3E.toInt(), tint, (i + 1f) / steps)
                c.drawArc(oval, 167f + first + trail * i / steps, trail / steps, false, arc)
            }

            for (sky in bodies) {
                val (x, y) = position(sky.progress)
                val color = light(sky)
                // Flat shapes in their natural colours: no glow and no shading.
                val body = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    this.color = withAlpha(color, sky.alpha)
                    strokeWidth = 5.2f
                    strokeCap = Paint.Cap.ROUND
                }
                if (sky.sun) {
                    c.drawCircle(x, y, 15f, body)
                    repeat(8) {
                        c.drawLine(x + 23.5f, y, x + 29.5f, y, body)
                        c.rotate(45f, x, y)
                    }
                } else {
                    val moon = Path().apply { addCircle(x, y, 22f, Path.Direction.CW) }
                    val bite = Path().apply { addCircle(x + 11.6f, y - 7f, 22f, Path.Direction.CW) }
                    moon.op(bite, Path.Op.DIFFERENCE)
                    c.drawPath(moon, body)
                }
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
            views.setImageViewBitmap(R.id.widget_picture, skyImage())
            for (id in ids) {
                fitText(ctx, manager, id, views)
                manager.updateAppWidget(id, views)
            }
            scheduleTick(ctx)
        }
    }
}
