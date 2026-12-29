package com.jarvisai.assistant.presentation.providers

import android.content.Intent
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jarvisai.assistant.data.local.db.entity.ProviderConfigEntity
import com.jarvisai.assistant.data.repository.ProviderRepository
import com.jarvisai.assistant.data.repository.ProviderUiItem
import com.jarvisai.assistant.domain.model.ProviderType
import com.jarvisai.assistant.util.ResultWrapper
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ProvidersUiState(
    val providers: List<ProviderUiItem> = emptyList(),
    val testingProviderId: String? = null,
    val statusMessage: String? = null,
    val isErrorStatus: Boolean = false
)

class ProvidersViewModel(
    private val providerRepository: ProviderRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(ProvidersUiState())
    val uiState: StateFlow<ProvidersUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            providerRepository.observeProviders().collect {
                val items = providerRepository.getAllWithKeyStatus()
                _uiState.update { state -> state.copy(providers = items) }
            }
        }
    }

    fun saveProvider(
        existingId: String?,
        name: String,
        type: ProviderType,
        baseUrl: String,
        modelId: String,
        apiKey: String?,
        supportsVision: Boolean,
        makeDefault: Boolean
    ) {
        viewModelScope.launch {
            providerRepository.saveProvider(
                existingId = existingId,
                name = name,
                type = type,
                baseUrl = baseUrl,
                modelId = modelId,
                apiKey = apiKey,
                supportsVision = supportsVision,
                makeDefault = makeDefault
            )
            val items = providerRepository.getAllWithKeyStatus()
            _uiState.update {
                it.copy(
                    providers = items,
                    statusMessage = "Provider saved securely with Keystore AES-256-GCM.",
                    isErrorStatus = false
                )
            }
        }
    }

    fun setDefault(provider: ProviderConfigEntity) {
        viewModelScope.launch {
            providerRepository.setDefault(provider)
            val items = providerRepository.getAllWithKeyStatus()
            _uiState.update {
                it.copy(
                    providers = items,
                    statusMessage = "${provider.name} (${provider.modelId}) is now active.",
                    isErrorStatus = false
                )
            }
        }
    }

    fun deleteProvider(provider: ProviderConfigEntity) {
        viewModelScope.launch {
            providerRepository.deleteProvider(provider)
            val items = providerRepository.getAllWithKeyStatus()
            _uiState.update {
                it.copy(
                    providers = items,
                    statusMessage = "Deleted ${provider.name}.",
                    isErrorStatus = false
                )
            }
        }
    }

    fun testConnection(provider: ProviderConfigEntity) {
        viewModelScope.launch {
            _uiState.update { it.copy(testingProviderId = provider.id, statusMessage = null) }
            when (val res = providerRepository.testConnection(provider)) {
                is ResultWrapper.Success -> {
                    _uiState.update {
                        it.copy(
                            testingProviderId = null,
                            statusMessage = res.data,
                            isErrorStatus = false
                        )
                    }
                }
                is ResultWrapper.Error -> {
                    _uiState.update {
                        it.copy(
                            testingProviderId = null,
                            statusMessage = res.message,
                            isErrorStatus = true
                        )
                    }
                }
                ResultWrapper.Loading -> Unit
            }
        }
    }

    fun buildExportIntent(onReady: (Intent) -> Unit) {
        viewModelScope.launch {
            val intent = providerRepository.shareNonSecretConfig()
            onReady(intent)
        }
    }

    fun importConfigJson(rawJson: String) {
        viewModelScope.launch {
            runCatching { providerRepository.importNonSecretConfigJson(rawJson) }
                .onSuccess { count ->
                    val items = providerRepository.getAllWithKeyStatus()
                    _uiState.update {
                        it.copy(
                            providers = items,
                            statusMessage = "Imported $count provider configuration(s). Re-enter API keys for security.",
                            isErrorStatus = false
                        )
                    }
                }
                .onFailure {
                    _uiState.update {
                        it.copy(
                            statusMessage = "Invalid JSON configuration file.",
                            isErrorStatus = true
                        )
                    }
                }
        }
    }

    fun clearStatus() {
        _uiState.update { it.copy(statusMessage = null) }
    }
}
