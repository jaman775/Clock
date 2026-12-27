package com.clock.android

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import androidx.core.app.NotificationCompat
import android.text.format.DateUtils
import android.content.Intent
import android.app.PendingIntent
import android.content.res.Configuration
import android.media.AudioAttributes
import android.media.RingtoneManager
import androidx.annotation.StringRes
import java.util.Locale

object Notifications {
    const val CHANNEL_ALARM = "alarm"
    const val CHANNEL_TIMER = "timer"
    const val CHANNEL_TIMER_RUNNING = "timer_running"
    const val CHANNEL_BEDTIME = "bedtime"
    private const val CHANNEL_MISSED = "missed"

    fun showMissed(ctx: Context, alarm: AlarmData, atMs: Long) {
        val c = localized(ctx)
        val nm = ctx.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_MISSED, c.getString(R.string.channel_missed), NotificationManager.IMPORTANCE_DEFAULT)
        )
        val open = PendingIntent.getActivity(
            ctx, 5, Intent(ctx, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val time = DateUtils.formatDateTime(c, atMs, DateUtils.FORMAT_SHOW_TIME or DateUtils.FORMAT_SHOW_DATE)
        val n = NotificationCompat.Builder(ctx, CHANNEL_MISSED)
            .setSmallIcon(R.drawable.ic_stat_alarm)
            .setContentTitle(c.getString(R.string.alarm_missed))
            .setContentText(listOf(time, alarm.label).filter { it.isNotEmpty() }.joinToString(" - "))
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        nm.notify("missed", alarm.id, n)
    }

    /**
     * A context whose resources follow the language chosen inside the app. With "system"
     * (the default) the phone's own language is used, exactly like before.
     */
    fun localized(ctx: Context): Context {
        val lang = AlarmStore.language(ctx)
        if (lang.isEmpty() || lang == "system") return ctx
        val cfg = Configuration(ctx.resources.configuration)
        cfg.setLocale(Locale(lang))
        return ctx.createConfigurationContext(cfg)
    }

    fun str(ctx: Context, @StringRes id: Int): String = localized(ctx).getString(id)

    /** Safe to call repeatedly: re-creating a channel only refreshes its name and description. */
    fun ensureChannels(ctx: Context) {
        val nm = ctx.getSystemService(NotificationManager::class.java)
        val c = localized(ctx)

        // Sound for ringing alarms is played by AlarmService (MediaPlayer), so the
        // channel itself is silent. HIGH importance is needed for full-screen intents.
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_ALARM, c.getString(R.string.channel_alarm), NotificationManager.IMPORTANCE_HIGH).apply {
                description = c.getString(R.string.channel_alarm_desc)
                setSound(null, null)
                enableVibration(false)
                lockscreenVisibility = android.app.Notification.VISIBILITY_PUBLIC
            }
        )

        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_TIMER, c.getString(R.string.channel_timer), NotificationManager.IMPORTANCE_HIGH).apply {
                description = c.getString(R.string.channel_timer_desc)
                setSound(
                    RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM),
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ALARM)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                enableVibration(true)
                vibrationPattern = longArrayOf(0, 500, 300, 500, 300, 500)
                lockscreenVisibility = android.app.Notification.VISIBILITY_PUBLIC
            }
        )

        // Silent, ongoing countdown while a timer runs (no sound, no pop-up).
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_TIMER_RUNNING, c.getString(R.string.channel_timer_running), NotificationManager.IMPORTANCE_LOW).apply {
                description = c.getString(R.string.channel_timer_running_desc)
                setSound(null, null)
                enableVibration(false)
                lockscreenVisibility = android.app.Notification.VISIBILITY_PUBLIC
            }
        )

        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_BEDTIME, c.getString(R.string.channel_bedtime), NotificationManager.IMPORTANCE_DEFAULT).apply {
                description = c.getString(R.string.channel_bedtime_desc)
            }
        )
    }
}
