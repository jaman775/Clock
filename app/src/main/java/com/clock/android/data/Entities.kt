package com.clock.android.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

enum class ScheduleType {
    /** Rings at the next occurrence of the time, then turns itself off. */
    ONCE,
    /** Rings on the weekdays in [AlarmEntity.daysMask] (empty mask = every day). */
    WEEKLY,
    /** Rings only on the dates listed in [AlarmEntity.specificDates]. */
    SPECIFIC_DATES,
    /** Rings between [AlarmEntity.rangeStartEpochDay] and [AlarmEntity.rangeEndEpochDay] inclusive,
     *  on the weekdays in the mask (empty mask = every day). */
    DATE_RANGE,
}

enum class DismissMode { NORMAL, TEXT_TYPING, QR_CODE }

enum class HistoryOutcome { DISMISSED, SNOOZED, MISSED }

@Entity(tableName = "alarms")
data class AlarmEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val hour: Int,
    val minute: Int,
    val label: String = "",
    val enabled: Boolean = true,
    val scheduleType: ScheduleType = ScheduleType.ONCE,
    /** Bit 0 = Monday ... bit 6 = Sunday (java.time.DayOfWeek.value - 1). */
    val daysMask: Int = 0,
    /** Comma-separated epoch days (LocalDate.toEpochDay) for SPECIFIC_DATES. */
    val specificDates: String = "",
    val rangeStartEpochDay: Long? = null,
    val rangeEndEpochDay: Long? = null,
    /** Stored independently per alarm. */
    val dismissMode: DismissMode = DismissMode.NORMAL,
    /** null = system default alarm sound. */
    val soundUri: String? = null,
    val vibrate: Boolean = true,
    val risingVolume: Boolean = true,
    val risingSeconds: Int = 30,
    val snoozeMinutes: Int = 10,
    /** -1 = unlimited. */
    val maxSnoozes: Int = 3,
    val snoozeCount: Int = 0,
    val tag: String = "",
    /** 0 = no pre-alarm notification. */
    val preAlarmMinutes: Int = 0,
    val autoDeleteAfterDismiss: Boolean = false,
    /** Wall-clock millis of the scheduled regular occurrence (null when not scheduled). */
    val nextTriggerAt: Long? = null,
    /** Millis at which a pending snooze fires (null when not snoozed). */
    val snoozedUntil: Long? = null,
)

@Entity(tableName = "alarm_history", indices = [Index("alarmId")])
data class AlarmHistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val alarmId: Long,
    val label: String,
    val firedAt: Long,
    val outcome: HistoryOutcome,
)

/** Active challenge state, so a challenge survives process death (used by the dismissal step). */
@Entity(tableName = "challenge_state")
data class ChallengeStateEntity(
    @PrimaryKey val alarmId: Long,
    val mode: DismissMode,
    val payload: String,
    val startedAt: Long,
)
