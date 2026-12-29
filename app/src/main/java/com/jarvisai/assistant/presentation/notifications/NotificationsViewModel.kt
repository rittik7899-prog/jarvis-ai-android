package com.jarvisai.assistant.presentation.notifications

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jarvisai.assistant.data.device.DeviceActionController
import com.jarvisai.assistant.data.local.db.entity.NotificationLogEntity
import com.jarvisai.assistant.data.repository.AutomationRepository
import com.jarvisai.assistant.domain.action.SystemSettingTarget
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class NotificationsViewModel(
    private val automationRepository: AutomationRepository,
    private val deviceActionController: DeviceActionController
) : ViewModel() {

    val logs: StateFlow<List<NotificationLogEntity>> = automationRepository.observeNotificationLogs()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = emptyList()
        )

    fun clearLogs() {
        viewModelScope.launch {
            automationRepository.clearNotificationLogs()
        }
    }

    fun openSystemNotificationSettings() {
        deviceActionController.openSystemSetting(SystemSettingTarget.NOTIFICATIONS)
    }
}
