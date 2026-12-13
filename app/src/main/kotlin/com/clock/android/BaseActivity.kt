package com.clock.android

import android.app.Activity
import android.content.Intent
import android.media.RingtoneManager
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.IntentCompat

/** Applies the chosen theme and offers permission / picker helpers to both activities. */
open class BaseActivity : ComponentActivity() {
    private var cameraCb: ((Boolean) -> Unit)? = null
    private var ringtoneCb: ((String?) -> Unit)? = null

    private val cameraLauncher = registerForActivityResult(ActivityResultContracts.RequestPermission()) {
        cameraCb?.invoke(it); cameraCb = null
    }
    private val notificationLauncher = registerForActivityResult(ActivityResultContracts.RequestPermission()) { }
    private val ringtoneLauncher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
        val uri = if (r.resultCode == Activity.RESULT_OK && r.data != null)
            IntentCompat.getParcelableExtra(r.data!!, RingtoneManager.EXTRA_RINGTONE_PICKED_URI, Uri::class.java)
        else null
        ringtoneCb?.invoke(uri?.toString()); ringtoneCb = null
    }

    protected open fun themeRes(): Int = Prefs.themeRes(this)

    override fun onCreate(savedInstanceState: Bundle?) {
        setTheme(themeRes())
        super.onCreate(savedInstanceState)
    }

    fun requestCamera(cb: (Boolean) -> Unit) {
        if (Perms.hasCamera(this)) { cb(true); return }
        cameraCb = cb
        cameraLauncher.launch(android.Manifest.permission.CAMERA)
    }

    fun requestNotifications() {
        if (android.os.Build.VERSION.SDK_INT >= 33) notificationLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
    }

    /** System ringtone picker (alarm sounds). Calls back with the chosen content Uri, or null if cancelled. */
    fun pickRingtone(current: String?, cb: (String?) -> Unit) {
        ringtoneCb = cb
        val intent = Intent(RingtoneManager.ACTION_RINGTONE_PICKER)
            .putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE, RingtoneManager.TYPE_ALARM)
            .putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_DEFAULT, true)
            .putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_SILENT, false)
        current?.let { intent.putExtra(RingtoneManager.EXTRA_RINGTONE_EXISTING_URI, Uri.parse(it)) }
        ringtoneLauncher.launch(intent)
    }

    fun soundTitle(uri: String?): String? = try {
        if (uri == null) null else RingtoneManager.getRingtone(this, Uri.parse(uri))?.getTitle(this)
    } catch (e: Exception) { null }
}
