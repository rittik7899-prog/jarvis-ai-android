package com.jarvisai.assistant.presentation.dashboard

import com.jarvisai.assistant.domain.model.AICoreState
import com.jarvisai.assistant.domain.model.DeviceStatus
import com.jarvisai.assistant.domain.model.RecentChatSummary

data class DashboardUiState(
    val coreState: AICoreState = AICoreState.IDLE,
    val isPreviewingCoreState: Boolean = false,
    val deviceStatus: DeviceStatus = DeviceStatus(),
    val activeProviderName: String? = null,
    val activeModelId: String? = null,
    val preferredLanguageTag: String = "en-US",
    val recentChats: List<RecentChatSummary> = emptyList()
)
