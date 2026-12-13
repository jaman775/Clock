package com.clock.android

import android.Manifest
import android.app.Activity
import android.app.AlarmManager
import android.app.NotificationManager
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.MediaStore
import android.provider.Settings
import android.util.Log
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.FileProvider
import androidx.print.PrintHelper
import io.flutter.plugin.common.BinaryMessenger
import io.flutter.plugin.common.MethodCall
import io.flutter.plugin.common.MethodChannel
import org.json.JSONObject
import java.io.File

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
    }

    private var pendingRingtone: MethodChannel.Result? = null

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
                    val oldIds = AlarmStore.loadAll(ctx).map { it.id }
                    AlarmStore.saveAllRaw(ctx, call.argument<String>("json")!!)
                    val newIds = AlarmStore.loadAll(ctx).map { it.id }.toSet()
                    oldIds.filter { it !in newIds }.forEach { AlarmScheduler.cancel(ctx, it) }
                    AlarmScheduler.rescheduleAll(ctx)
                    result.success(null)
                }
                "saveSettings" -> { AlarmStore.saveSettings(ctx, call.argument<String>("json")!!); result.success(null) }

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

                "saveImage" -> result.success(saveImage(call.argument<ByteArray>("bytes")!!, call.argument<String>("name")!!))
                "shareImage" -> { shareImage(call.argument<ByteArray>("bytes")!!); result.success(null) }
                "printImage" -> { printImage(call.argument<ByteArray>("bytes")!!); result.success(null) }

                "secureRead" -> result.success(SecureStore.read(ctx, call.argument<String>("key")!!))
                "secureWrite" -> {
                    SecureStore.write(ctx, call.argument<String>("key")!!, call.argument<String>("value")!!)
                    result.success(null)
                }
                "secureDelete" -> { SecureStore.delete(ctx, call.argument<String>("key")!!); result.success(null) }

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

    // ---------------- QR image: save / share / print ----------------
    private fun saveImage(bytes: ByteArray, name: String): Boolean {
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, name)
            put(MediaStore.Images.Media.MIME_TYPE, "image/png")
            put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/Clock")
            put(MediaStore.Images.Media.IS_PENDING, 1)
        }
        val resolver = ctx.contentResolver
        val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: return false
        resolver.openOutputStream(uri)?.use { it.write(bytes) } ?: return false
        values.clear()
        values.put(MediaStore.Images.Media.IS_PENDING, 0)
        resolver.update(uri, values, null, null)
        return true
    }

    private fun shareImage(bytes: ByteArray) {
        val dir = File(ctx.cacheDir, "shared").apply { mkdirs() }
        val file = File(dir, "clock-qr.png").apply { writeBytes(bytes) }
        val uri = FileProvider.getUriForFile(ctx, "com.clock.android.fileprovider", file)
        val send = Intent(Intent.ACTION_SEND)
            .setType("image/png")
            .putExtra(Intent.EXTRA_STREAM, uri)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        ctx.startActivity(Intent.createChooser(send, null).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    private fun printImage(bytes: ByteArray) {
        val act = activity ?: throw IllegalStateException("Printing needs an activity")
        val bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
        PrintHelper(act).apply { scaleMode = PrintHelper.SCALE_MODE_FIT }.printBitmap("Clock QR code", bitmap)
    }
}
