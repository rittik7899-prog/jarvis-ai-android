package com.jarvisai.assistant.presentation.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jarvisai.assistant.data.local.datastore.AppPreferences
import com.jarvisai.assistant.util.Constants
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * Shared application-level preferences ViewModel managing theme, onboarding completion,
 * and preferred language across screens.
 */
class AppSettingsViewModel(
    private val appPreferences: AppPreferences
) : ViewModel() {

    val onboardingCompleted: StateFlow<Boolean?> = appPreferences.onboardingCompleted
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.Eagerly,
            initialValue = null
        )

    val isDarkTheme: StateFlow<Boolean> = appPreferences.darkThemeEnabled
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.Eagerly,
            initialValue = true
        )

    val preferredLanguage: StateFlow<String> = appPreferences.preferredLanguage
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.Eagerly,
            initialValue = Constants.LANG_EN_US
        )

    fun completeOnboarding() {
        viewModelScope.launch {
            appPreferences.setOnboardingCompleted(true)
        }
    }

    fun setDarkTheme(enabled: Boolean) {
        viewModelScope.launch {
            appPreferences.setDarkThemeEnabled(enabled)
        }
    }

    fun setPreferredLanguage(languageTag: String) {
        viewModelScope.launch {
            appPreferences.setPreferredLanguage(languageTag)
        }
    }
}
