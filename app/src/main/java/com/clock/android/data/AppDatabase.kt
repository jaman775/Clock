package com.clock.android.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

/**
 * Schema is exported to app/schemas. Never use fallbackToDestructiveMigration():
 * every schema change must ship a Migration (alarms are user data).
 */
@Database(
    entities = [AlarmEntity::class, AlarmHistoryEntity::class, ChallengeStateEntity::class],
    version = 1,
    exportSchema = true,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun alarmDao(): AlarmDao
    abstract fun historyDao(): HistoryDao
    abstract fun challengeDao(): ChallengeDao

    companion object {
        fun build(context: Context): AppDatabase =
            Room.databaseBuilder(context, AppDatabase::class.java, "clock.db").build()
    }
}
