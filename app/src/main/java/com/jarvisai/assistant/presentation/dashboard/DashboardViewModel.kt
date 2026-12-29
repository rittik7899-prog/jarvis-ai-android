package com.jarvisai.assistant.presentation.dashboard

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jarvisai.assistant.data.local.datastore.AppPreferences
import com.jarvisai.assistant.domain.model.AICoreState
import com.jarvisai.assistant.util.DeviceStatusProvider
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update

class DashboardViewModel(
    deviceStatusProvider: DeviceStatusProvider,
    appPreferences: AppPreferences
) : ViewModel() {

    private data class CorePreviewState(
        val state: AICoreState = AICoreState.IDLE,
        val isManualPreview: Boolean = false
    )

    private val corePreview = MutableStateFlow(CorePreviewState())

    val uiState: StateFlow<DashboardUiState> = combine(
        deviceStatusProvider.observeDeviceStatus(),
        appPreferences.activeProviderName,
        appPreferences.activeModelId,
        appPreferences.preferredLanguage,
        corePreview
    ) { deviceStatus, providerName, modelId, languageTag, preview ->
        val resolvedCoreState = when {
            preview.isManualPreview -> preview.state
            !deviceStatus.isOnline -> AICoreState.OFFLINE
            else -> AICoreState.IDLE
        }
        DashboardUiState(
            coreState = resolvedCoreState,
            isPreviewingCoreState = preview.isManualPreview,
            deviceStatus = deviceStatus,
            activeProviderName = providerName,
            activeModelId = modelId,
            preferredLanguageTag = languageTag
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = DashboardUiState()
    )

    /**
     * Cycles through all 6 AI Core animation states so the user can visually verify
     * Idle, Listening, Thinking, Speaking, Error, and Offline modes directly on the Dashboard.
     */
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
