package com.clock.android

import android.content.Context
import android.content.pm.PackageManager

/** Small permission helper used by the native QR scanner screen. */
object Perms {
    fun hasCamera(ctx: Context) =
        ctx.checkSelfPermission(android.Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
}
