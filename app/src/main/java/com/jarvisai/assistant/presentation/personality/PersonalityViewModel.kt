package com.jarvisai.assistant.presentation.personality

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jarvisai.assistant.data.local.db.entity.PersonalityProfileEntity
import com.jarvisai.assistant.data.repository.PersonalityRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class PersonalityViewModel(
    private val personalityRepository: PersonalityRepository
) : ViewModel() {

    val profiles: StateFlow<List<PersonalityProfileEntity>> = personalityRepository.observeProfiles()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = emptyList()
        )

    init {
        viewModelScope.launch {
            personalityRepository.ensureBuiltInPresets()
        }
    }

    fun selectProfile(id: String) {
        viewModelScope.launch {
            personalityRepository.setActive(id)
        }
    }

    fun saveCustomProfile(
        existingId: String?,
        name: String,
        description: String,
        systemPrompt: String,
        responseLength: String,
        preferredLanguageTag: String,
        activate: Boolean
    ) {
        viewModelScope.launch {
            personalityRepository.saveCustomProfile(
                existingId = existingId,
                name = name,
                description = description,
                systemPrompt = systemPrompt,
                responseLength = responseLength,
                preferredLanguageTag = preferredLanguageTag,
                activate = activate
            )
        }
    }

    fun deleteCustomProfile(id: String) {
        viewModelScope.launch {
            personalityRepository.deleteCustomProfile(id)
        }
    }
}
