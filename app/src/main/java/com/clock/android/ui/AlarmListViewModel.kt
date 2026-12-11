package com.clock.android.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.clock.android.alarm.AlarmController
import com.clock.android.clockApp
import com.clock.android.data.AlarmEntity
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class AlarmListViewModel(app: Application) : AndroidViewModel(app) {
    private val controller = AlarmController(app)

    val alarms: StateFlow<List<AlarmEntity>> = app.clockApp.repository.observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun save(alarm: AlarmEntity) = viewModelScope.launch { controller.save(alarm) }
    fun setEnabled(alarm: AlarmEntity, enabled: Boolean) = viewModelScope.launch { controller.setEnabled(alarm.id, enabled) }
    fun delete(alarm: AlarmEntity) = viewModelScope.launch { controller.delete(alarm) }
    fun resync() = viewModelScope.launch { controller.rescheduleAll(AlarmController.Reason.APP_START) }
}
