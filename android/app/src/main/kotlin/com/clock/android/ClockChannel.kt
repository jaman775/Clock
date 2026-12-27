package com.clock.android

import android.Manifest
import android.app.Activity
import android.app.AlarmManager
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import android.util.Log
import androidx.core.app.NotificationManagerCompat
import io.flutter.plugin.common.BinaryMessenger
import io.flutter.plugin.common.MethodCall
import io.flutter.plugin.common.MethodChannel
import org.json.JSONObject

/**
 * The single, explicit Flutter <-> Kotlin interface (channel "com.clock.android/native").
 * See README "Native interface" for the method list.
 */
class ClockChannel(
    private val ctx: Context,
    private val activity: Activity?,
    messenger: BinaryMessenger,
) : MethodChannel.MethodCallHandler {

    companion object {
        const val CHANNEL = "com.clock.android/native"
        private const val TAG = "ClockChannel"
        private const val REQ_RINGTONE = 9001
        private const val REQ_NOTIFICATIONS = 9002
        private const val REQ_SCAN = 9003
    }

    private var pendingRingtone: MethodChannel.Result? = null
    private var pendingScan: MethodChannel.Result? = null

    init {
        MethodChannel(messenger, CHANNEL).setMethodCallHandler(this)
    }

    override fun onMethodCall(call: MethodCall, result: MethodChannel.Result) {
        try {
            when (call.method) {
                "permissionStatus" -> result.success(permissionStatus())
                "requestPermission" -> { requestPermission(call.argument<String>("kind")!!); result.success(null) }
                "openSettings" -> { openSettings(call.argument<String>("kind")!!); result.success(null) }

                "loadAlarms" -> result.success(AlarmStore.loadAllRaw(ctx))
                "saveAlarms" -> {
                    val old = AlarmStore.loadAll(ctx)
                    AlarmStore.saveAllRaw(ctx, call.argument<String>("json")!!)
                    val new = AlarmStore.loadAll(ctx).associateBy { it.id }
                    // Deleted, switched off or edited: drop its pending snooze too.
                    old.filter { new[it.id] != it }.forEach { AlarmScheduler.cancel(ctx, it.id) }
                    AlarmScheduler.rescheduleAll(ctx)
                    result.success(null)
                }
                "saveSettings" -> {
                    AlarmStore.saveSettings(ctx, call.argument<String>("json")!!)
                    Notifications.ensureChannels(ctx) // refresh channel names after a language change
                    TimerScheduler.refreshRunningNotifications(ctx)
                    result.success(null)
                }

                "scheduleTimer" -> {
                    TimerScheduler.schedule(
                        ctx, call.argument<Int>("id")!!,
                        (call.argument<Number>("endAtMs")!!).toLong(),
                        call.argument<String>("label") ?: ""
                    )
                    result.success(null)
                }
                "cancelTimer" -> { TimerScheduler.cancel(ctx, call.argument<Int>("id")!!); result.success(null) }
                "configureBedtimeReminder" -> {
                    ReminderScheduler.configure(ctx, call.argument<String>("json")!!); result.success(null)
                }

                "getRingContext" -> result.success(ringContext())
                "getLaunchTab" -> result.success((activity as? MainActivity)?.launchTab ?: 0)
                "stopAlarm" -> {
                    AlarmService.stopRinging(ctx, call.argument<Int>("id")!!)
                    result.success(null)
                }
                "snoozeAlarm" -> {
                    AlarmService.snooze(ctx, call.argument<Int>("id")!!)
                    result.success(null)
                }

                "pickRingtone" -> pickRingtone(call.argument<String>("current"), result)
                "ringtoneTitle" -> result.success(ringtoneTitle(call.argument<String>("uri")))

                "renderQr" -> result.success(ImageActions.toPng(ImageActions.renderQr(call.argument<String>("content")!!, call.argument<Int>("size") ?: 1024)))
                "scanQr" -> startScan(result)
                "saveImage" -> result.success(ImageActions.save(ctx, decode(call.argument<ByteArray>("bytes")!!), call.argument<String>("name")!!) != null)
                "shareImage" -> result.success(ImageActions.share(ctx, decode(call.argument<ByteArray>("bytes")!!)))
                "printImage" -> { ImageActions.print(activity ?: ctx, decode(call.argument<ByteArray>("bytes")!!)); result.success(null) }

                "secureRead" -> result.success(SecureStore.read(ctx, call.argument<String>("key")!!))
                "secureWrite" -> {
                    SecureStore.write(ctx, call.argument<String>("key")!!, call.argument<String>("value")!!)
                    result.success(null)
                }
                "secureDelete" -> { SecureStore.delete(ctx, call.argument<String>("key")!!); result.success(null) }

                "appVersion" -> result.success(ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName)
                "updateWidgets" -> { ClockWidgets.updateAll(ctx); result.success(null) }
                else -> result.notImplemented()
            }
        } catch (e: Exception) {
            Log.e(TAG, "Method ${call.method} failed", e)
            result.error("native_error", e.message, null)
        }
    }

    // ---------------- permissions ----------------
    private fun permissionStatus(): Map<String, Boolean> {
        val nm = ctx.getSystemService(NotificationManager::class.java)
        val am = ctx.getSystemService(AlarmManager::class.java)
        return mapOf(
            "notifications" to NotificationManagerCompat.from(ctx).areNotificationsEnabled(),
            "exactAlarm" to am.canScheduleExactAlarms(),
            "fullScreenIntent" to (if (Build.VERSION.SDK_INT >= 34) nm.canUseFullScreenIntent() else true),
            "batteryUnrestricted" to ctx.getSystemService(PowerManager::class.java).isIgnoringBatteryOptimizations(ctx.packageName),
        )
    }

    private fun requestPermission(kind: String) {
        if (kind == "notifications" && Build.VERSION.SDK_INT >= 33 && activity != null) {
            activity.requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), REQ_NOTIFICATIONS)
        } else {
            openSettings(kind)
        }
    }

    private fun openSettings(kind: String) {
        val pkg = Uri.parse("package:${ctx.packageName}")
        val intent = when {
            kind == "exactAlarm" -> Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, pkg)
            kind == "battery" -> Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, pkg)
            kind == "fullScreenIntent" && Build.VERSION.SDK_INT >= 34 ->
                Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT, pkg)
            kind == "notifications" -> Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                .putExtra(Settings.EXTRA_APP_PACKAGE, ctx.packageName)
            else -> Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, pkg)
        }.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        ctx.startActivity(intent)
    }

    // ---------------- ringing ----------------
    private fun ringContext(): String? {
        val ring = activity as? AlarmActivity ?: return null
        val alarm = AlarmStore.get(ctx, ring.alarmId) ?: return null
        return JSONObject().put("alarm", alarm.toJson()).put("startedAtMs", AlarmService.startedAtMs).toString()
    }

    // ---------------- ringtone picker ----------------
    private fun pickRingtone(current: String?, result: MethodChannel.Result) {
        val act = activity ?: return result.error("no_activity", "No activity", null)
        pendingRingtone?.success(null)
        pendingRingtone = result
        val intent = Intent(RingtoneManager.ACTION_RINGTONE_PICKER)
            .putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE, RingtoneManager.TYPE_ALARM)
            .putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_DEFAULT, true)
            .putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_SILENT, false)
        current?.let { intent.putExtra(RingtoneManager.EXTRA_RINGTONE_EXISTING_URI, Uri.parse(it)) }
        @Suppress("DEPRECATION")
        act.startActivityForResult(intent, REQ_RINGTONE)
    }

    fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        if (requestCode == REQ_SCAN) {
            val pending = pendingScan ?: return
            pendingScan = null
            pending.success(if (resultCode == Activity.RESULT_OK) data?.getStringExtra("code") else null)
            return
        }
        if (requestCode != REQ_RINGTONE) return
        val pending = pendingRingtone ?: return
        pendingRingtone = null
        if (resultCode != Activity.RESULT_OK || data == null) return pending.success(null)
        val uri: Uri? = if (Build.VERSION.SDK_INT >= 33)
            data.getParcelableExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI, Uri::class.java)
        else @Suppress("DEPRECATION") data.getParcelableExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI)
        pending.success(uri?.toString())
    }

    private fun ringtoneTitle(uri: String?): String? = try {
        if (uri == null) null else RingtoneManager.getRingtone(ctx, Uri.parse(uri))?.getTitle(ctx)
    } catch (e: Exception) { null }

    // ---------------- QR: render image, scan with the camera, save / share / print ----------------
    private fun decode(bytes: ByteArray) = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)

    /** Opens the native scanner (CameraX + ZXing, with flashlight); the result is the code or null. */
    private fun startScan(result: MethodChannel.Result) {
        val act = activity ?: return result.error("no_activity", "No activity", null)
        pendingScan?.success(null)
        pendingScan = result
        @Suppress("DEPRECATION")
        act.startActivityForResult(Intent(act, QrScanActivity::class.java), REQ_SCAN)
    }
}
