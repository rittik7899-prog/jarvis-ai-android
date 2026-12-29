package com.jarvisai.assistant.presentation.memory

import android.content.Intent
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jarvisai.assistant.data.local.datastore.AppPreferences
import com.jarvisai.assistant.data.local.db.entity.MemoryEntryEntity
import com.jarvisai.assistant.data.repository.MemoryRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class MemoryViewModel(
    private val memoryRepository: MemoryRepository,
    private val appPreferences: AppPreferences
) : ViewModel() {

    val entries: StateFlow<List<MemoryEntryEntity>> = memoryRepository.observeEntries()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = emptyList()
        )

    val memoryEnabled: StateFlow<Boolean> = appPreferences.memoryEnabled
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = true
        )

    fun setMemoryEnabled(enabled: Boolean) {
        viewModelScope.launch {
            appPreferences.setMemoryEnabled(enabled)
        }
    }

    fun saveEntry(existingId: String?, keyLabel: String, content: String, category: String) {
        if (keyLabel.isBlank() || content.isBlank()) return
        viewModelScope.launch {
            memoryRepository.upsertEntry(existingId, keyLabel, content, category)
        }
    }

    fun deleteEntry(id: String) {
        viewModelScope.launch {
            memoryRepository.deleteEntry(id)
        }
    }

    fun clearAll() {
        viewModelScope.launch {
            memoryRepository.clearAll()
        }
    }

    fun buildExportIntent(onReady: (Intent) -> Unit) {
        viewModelScope.launch {
            onReady(memoryRepository.shareMemoryJson())
        }
    }
}
