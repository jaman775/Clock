package com.clock.android

import android.app.Application
import android.content.Context
import androidx.appcompat.app.AppCompatDelegate
import com.clock.android.alarm.NotificationHelper
import com.clock.android.data.AlarmRepository
import com.clock.android.data.AppDatabase

class ClockApp : Application() {
    val database: AppDatabase by lazy { AppDatabase.build(this) }
    val repository: AlarmRepository by lazy { AlarmRepository(database) }

    override fun onCreate() {
        super.onCreate()
        // Dark by default. The Settings step makes this user-configurable.
        AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_YES)
        NotificationHelper.createChannels(this)
    }
}

val Context.clockApp: ClockApp get() = applicationContext as ClockApp
