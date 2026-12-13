package com.clock.android

import android.app.Application

class ClockApp : Application() {
    override fun onCreate() {
        super.onCreate()
        Notifications.ensureChannels(this)
    }
}
