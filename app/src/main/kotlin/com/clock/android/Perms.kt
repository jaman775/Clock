package com.clock.android

import android.app.AlarmManager
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.core.app.NotificationManagerCompat

object Perms {
    data class Status(val notifications: Boolean, val exactAlarm: Boolean, val fullScreen: Boolean, val battery: Boolean)

    fun status(ctx: Context): Status {
        val nm = ctx.getSystemService(NotificationManager::class.java)
        val am = ctx.getSystemService(AlarmManager::class.java)
        val pm = ctx.getSystemService(PowerManager::class.java)
        return Status(
            notifications = NotificationManagerCompat.from(ctx).areNotificationsEnabled(),
            exactAlarm = am.canScheduleExactAlarms(),
            fullScreen = if (Build.VERSION.SDK_INT >= 34) nm.canUseFullScreenIntent() else true,
            battery = pm.isIgnoringBatteryOptimizations(ctx.packageName),
        )
    }

    fun hasCamera(ctx: Context) =
        ctx.checkSelfPermission(android.Manifest.permission.CAMERA) == android.content.pm.PackageManager.PERMISSION_GRANTED

    /** Opens the system screen for [kind]: notifications | exactAlarm | fullScreen | battery | app. */
    fun openSettings(ctx: Context, kind: String) {
        val pkg = Uri.parse("package:${ctx.packageName}")
        val intent = when {
            kind == "exactAlarm" -> Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, pkg)
            kind == "battery" -> Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, pkg)
            kind == "fullScreen" && Build.VERSION.SDK_INT >= 34 -> Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT, pkg)
            kind == "notifications" -> Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, ctx.packageName)
            else -> Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, pkg)
        }.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        ctx.startActivity(intent)
    }
}
