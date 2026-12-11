package com.clock.android.data

import kotlinx.coroutines.flow.Flow

class AlarmRepository(db: AppDatabase) {
    private val alarms = db.alarmDao()
    private val history = db.historyDao()
    private val challenges = db.challengeDao()

    fun observeAll(): Flow<List<AlarmEntity>> = alarms.observeAll()
    fun observeHistory(limit: Int = 100): Flow<List<AlarmHistoryEntity>> = history.observeRecent(limit)

    suspend fun getAll() = alarms.getAll()
    suspend fun get(id: Long) = alarms.get(id)
    suspend fun insert(a: AlarmEntity) = alarms.insert(a)
    suspend fun update(a: AlarmEntity) = alarms.update(a)
    suspend fun delete(a: AlarmEntity) { alarms.delete(a); challenges.delete(a.id) }
    suspend fun setSchedule(id: Long, enabled: Boolean, next: Long?) = alarms.setSchedule(id, enabled, next)
    suspend fun setSnooze(id: Long, count: Int, until: Long?) = alarms.setSnooze(id, count, until)

    suspend fun addHistory(alarm: AlarmEntity, outcome: HistoryOutcome, at: Long = System.currentTimeMillis()) {
        history.insert(AlarmHistoryEntity(alarmId = alarm.id, label = alarm.label, firedAt = at, outcome = outcome))
        history.prune(keep = 200)
    }

    suspend fun getChallenge(alarmId: Long) = challenges.get(alarmId)
    suspend fun saveChallenge(state: ChallengeStateEntity) = challenges.upsert(state)
    suspend fun clearChallenge(alarmId: Long) = challenges.delete(alarmId)
}
