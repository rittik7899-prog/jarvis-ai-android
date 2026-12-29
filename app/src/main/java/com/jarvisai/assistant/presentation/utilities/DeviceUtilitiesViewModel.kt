package com.jarvisai.assistant.presentation.utilities

import android.media.AudioManager
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jarvisai.assistant.data.device.AudioVolumeSnapshot
import com.jarvisai.assistant.data.device.DeviceActionController
import com.jarvisai.assistant.data.device.LaunchableApp
import com.jarvisai.assistant.domain.action.SystemSettingTarget
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class DeviceUtilitiesUiState(
    val hasFlashlight: Boolean = false,
    val volumes: AudioVolumeSnapshot = AudioVolumeSnapshot(0, 15, 0, 7, 0, 7, 0, 7),
    val canWriteBrightness: Boolean = false,
    val brightness: Int = 128,
    val apps: List<LaunchableApp> = emptyList(),
    val appSearch: String = "",
    val feedback: String? = null
)

class DeviceUtilitiesViewModel(
    private val controller: DeviceActionController
) : ViewModel() {

    val torchEnabled: StateFlow<Boolean> = controller.torchEnabled
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), false)

    private val _uiState = MutableStateFlow(DeviceUtilitiesUiState())
    val uiState: StateFlow<DeviceUtilitiesUiState> = _uiState.asStateFlow()

    init {
        refresh()
    }

    fun refresh() {
        viewModelScope.launch {
            val apps = controller.listLaunchableApps()
            _uiState.update {
                it.copy(
                    hasFlashlight = controller.hasFlashlight(),
                    volumes = controller.getVolumeSnapshot(),
                    canWriteBrightness = controller.canWriteSystemSettings(),
                    brightness = controller.getScreenBrightness(),
                    apps = apps
                )
            }
        }
    }

    fun toggleTorch() {
        val next = !torchEnabled.value
        val ok = controller.setTorch(next)
        if (!ok) {
            _uiState.update { it.copy(feedback = "Flashlight unavailable on this device.") }
        }
    }

    fun setMediaVolume(value: Int) {
        controller.setStreamVolume(AudioManager.STREAM_MUSIC, value)
        _uiState.update { it.copy(volumes = controller.getVolumeSnapshot()) }
    }

    fun setRingVolume(value: Int) {
        controller.setStreamVolume(AudioManager.STREAM_RING, value)
        _uiState.update { it.copy(volumes = controller.getVolumeSnapshot()) }
    }

    fun setAlarmVolume(value: Int) {
        controller.setStreamVolume(AudioManager.STREAM_ALARM, value)
        _uiState.update { it.copy(volumes = controller.getVolumeSnapshot()) }
    }

    fun setBrightness(value: Int) {
        val ok = controller.setScreenBrightness(value)
        _uiState.update {
            it.copy(
                brightness = value,
                canWriteBrightness = controller.canWriteSystemSettings(),
                feedback = if (!ok) "Grant Modify System Settings permission first." else null
            )
        }
    }

    fun requestWriteSettings() {
        controller.openWriteSettingsPermission()
    }

    fun updateAppSearch(query: String) {
        _uiState.update { it.copy(appSearch = query) }
    }

    fun launchApp(app: LaunchableApp) {
        val ok = controller.launchPackage(app.packageName)
        if (!ok) {
            _uiState.update { it.copy(feedback = "Unable to launch ${app.label}.") }
        }
    }

    fun openSetting(target: SystemSettingTarget) {
        controller.openSystemSetting(target)
    }

    fun clearFeedback() {
        _uiState.update { it.copy(feedback = null) }
    }
}
