package com.jarvisai.assistant.presentation.dashboard

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jarvisai.assistant.data.device.DeviceActionController
import com.jarvisai.assistant.data.local.datastore.AppPreferences
import com.jarvisai.assistant.data.local.db.dao.ConversationDao
import com.jarvisai.assistant.data.repository.ProviderRepository
import com.jarvisai.assistant.domain.model.AICoreState
import com.jarvisai.assistant.domain.model.RecentChatSummary
import com.jarvisai.assistant.util.DeviceStatusProvider
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class DashboardViewModel(
    deviceStatusProvider: DeviceStatusProvider,
    appPreferences: AppPreferences,
    conversationDao: ConversationDao,
    private val providerRepository: ProviderRepository,
    private val deviceActionController: DeviceActionController
) : ViewModel() {

    private data class CorePreviewState(
        val state: AICoreState = AICoreState.IDLE,
        val isManualPreview: Boolean = false
    )

    private val corePreview = MutableStateFlow(CorePreviewState())

    val torchEnabled: StateFlow<Boolean> = deviceActionController.torchEnabled

    init {
        viewModelScope.launch {
            providerRepository.ensureDefaultFreeProvider()
        }
    }

    val uiState: StateFlow<DashboardUiState> = combine(
        deviceStatusProvider.observeDeviceStatus(),
        appPreferences.activeProviderName,
        appPreferences.activeModelId,
        appPreferences.preferredLanguage,
        conversationDao.observeRecentConversations(5),
        corePreview
    ) { values ->
        val deviceStatus = values[0] as com.jarvisai.assistant.domain.model.DeviceStatus
        val providerName = values[1] as String?
        val modelId = values[2] as String?
        val languageTag = values[3] as String
        @Suppress("UNCHECKED_CAST")
        val conversations = values[4] as List<com.jarvisai.assistant.data.local.db.entity.ConversationEntity>
        val preview = values[5] as CorePreviewState

        val resolvedCoreState = when {
            preview.isManualPreview -> preview.state
            !deviceStatus.isOnline -> AICoreState.OFFLINE
            else -> AICoreState.IDLE
        }

        val summaries = conversations.map {
            RecentChatSummary(
                id = it.id,
                title = it.title,
                lastMessagePreview = it.lastMessagePreview.ifBlank { "Tap to continue conversation" },
                providerLabel = it.providerLabel,
                updatedAtEpochMs = it.updatedAtEpochMs
            )
        }

        DashboardUiState(
            coreState = resolvedCoreState,
            isPreviewingCoreState = preview.isManualPreview,
            deviceStatus = deviceStatus,
            activeProviderName = providerName,
            activeModelId = modelId,
            preferredLanguageTag = languageTag,
            recentChats = summaries
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = DashboardUiState()
    )

    fun toggleTorch() {
        deviceActionController.setTorch(!torchEnabled.value)
    }

    fun cycleCorePreviewState() {
        val currentLiveState = uiState.value.coreState
        corePreview.update {
            CorePreviewState(
                state = currentLiveState.nextPreviewState(),
                isManualPreview = true
            )
        }
    }

    fun selectCorePreviewState(state: AICoreState) {
        corePreview.value = CorePreviewState(state = state, isManualPreview = true)
    }

    fun resetCoreStateToLive() {
        corePreview.value = CorePreviewState(state = AICoreState.IDLE, isManualPreview = false)
    }
}
