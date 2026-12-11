package com.clock.android.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface AlarmDao {
    @Query("SELECT * FROM alarms ORDER BY hour, minute, id")
    fun observeAll(): Flow<List<AlarmEntity>>

    @Query("SELECT * FROM alarms")
    suspend fun getAll(): List<AlarmEntity>

    @Query("SELECT * FROM alarms WHERE id = :id")
    suspend fun get(id: Long): AlarmEntity?

    @Insert
    suspend fun insert(alarm: AlarmEntity): Long

    @Update
    suspend fun update(alarm: AlarmEntity)

    @Delete
    suspend fun delete(alarm: AlarmEntity)

    // Partial updates: avoid overwriting concurrent edits made from the UI.
    @Query("UPDATE alarms SET enabled = :enabled, nextTriggerAt = :next WHERE id = :id")
    suspend fun setSchedule(id: Long, enabled: Boolean, next: Long?)

    @Query("UPDATE alarms SET snoozeCount = :count, snoozedUntil = :until WHERE id = :id")
    suspend fun setSnooze(id: Long, count: Int, until: Long?)
}

@Dao
interface HistoryDao {
    @Insert
    suspend fun insert(entry: AlarmHistoryEntity)

    @Query("SELECT * FROM alarm_history ORDER BY firedAt DESC LIMIT :limit")
    fun observeRecent(limit: Int): Flow<List<AlarmHistoryEntity>>

    @Query("DELETE FROM alarm_history WHERE id NOT IN (SELECT id FROM alarm_history ORDER BY firedAt DESC LIMIT :keep)")
    suspend fun prune(keep: Int)
}

@Dao
interface ChallengeDao {
    @Query("SELECT * FROM challenge_state WHERE alarmId = :alarmId")
    suspend fun get(alarmId: Long): ChallengeStateEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(state: ChallengeStateEntity)

    @Query("DELETE FROM challenge_state WHERE alarmId = :alarmId")
    suspend fun delete(alarmId: Long)
}
