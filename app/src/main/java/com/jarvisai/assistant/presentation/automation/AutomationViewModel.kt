package com.jarvisai.assistant.presentation.automation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jarvisai.assistant.data.local.db.entity.ReminderEntity
import com.jarvisai.assistant.data.local.db.entity.RoutineEntity
import com.jarvisai.assistant.data.repository.AutomationRepository
import com.jarvisai.assistant.data.repository.RoutineStep
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class AutomationViewModel(
    private val automationRepository: AutomationRepository
) : ViewModel() {

    val reminders: StateFlow<List<ReminderEntity>> = automationRepository.observeReminders()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), emptyList())

    val routines: StateFlow<List<RoutineEntity>> = automationRepository.observeRoutines()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), emptyList())

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    init {
        viewModelScope.launch {
            automationRepository.ensureDefaultRoutines()
        }
    }

    fun addReminder(title: String, message: String, delayMinutes: Long, repeatMinutes: Long) {
        viewModelScope.launch {
            automationRepository.saveReminder(title, message, delayMinutes, repeatMinutes)
            _statusMessage.value = "Reminder scheduled in $delayMinutes minute(s)."
        }
    }

    fun toggleReminder(reminder: ReminderEntity, enabled: Boolean) {
        viewModelScope.launch {
            automationRepository.toggleReminder(reminder, enabled)
        }
    }

    fun deleteReminder(id: String) {
        viewModelScope.launch {
            automationRepository.deleteReminder(id)
        }
    }

    fun createRoutine(name: String, description: String, steps: List<RoutineStep>) {
        if (name.isBlank() || steps.isEmpty()) return
        viewModelScope.launch {
            automationRepository.createRoutine(name, description, steps)
            _statusMessage.value = "Routine \"$name\" saved."
        }
    }

    fun runRoutine(routine: RoutineEntity) {
        viewModelScope.launch {
            val result = automationRepository.runRoutine(routine)
            _statusMessage.value = result
        }
    }

    fun deleteRoutine(id: String) {
        viewModelScope.launch {
            automationRepository.deleteRoutine(id)
        }
    }

    fun clearStatus() {
        _statusMessage.value = null
    }
}
