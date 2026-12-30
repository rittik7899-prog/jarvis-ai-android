package com.jarvisai.assistant.data.local.datastore

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.jarvisai.assistant.util.Constants
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException

private val Context.appPreferencesDataStore: DataStore<Preferences> by preferencesDataStore(
    name = Constants.PREFERENCES_DATASTORE_NAME
)

/**
 * Non-secret app preferences stored via Jetpack Preferences DataStore.
 * API keys and sensitive secrets NEVER go here (they use Android Keystore AES-256-GCM storage).
 */
class AppPreferences(private val context: Context) {

    private object Keys {
        val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
        val DARK_THEME_ENABLED = booleanPreferencesKey("dark_theme_enabled")
        val PREFERRED_LANGUAGE = stringPreferencesKey("preferred_language")
        val ACTIVE_PROVIDER_NAME = stringPreferencesKey("active_provider_name")
        val ACTIVE_MODEL_ID = stringPreferencesKey("active_model_id")
        val MEMORY_ENABLED = booleanPreferencesKey("memory_enabled")
        val AUTO_FALLBACK_FREE_AI = booleanPreferencesKey("auto_fallback_free_ai")
        val HUD_SFX_ENABLED = booleanPreferencesKey("hud_sfx_enabled")
        val CHAT_AUTO_SPEAK = booleanPreferencesKey("chat_auto_speak")
    }

    private val safeData: Flow<Preferences> = context.appPreferencesDataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }

    val onboardingCompleted: Flow<Boolean> = safeData.map { prefs ->
        prefs[Keys.ONBOARDING_COMPLETED] ?: false
    }

    val darkThemeEnabled: Flow<Boolean> = safeData.map { prefs ->
        prefs[Keys.DARK_THEME_ENABLED] ?: true
    }

    val preferredLanguage: Flow<String> = safeData.map { prefs ->
        prefs[Keys.PREFERRED_LANGUAGE] ?: Constants.LANG_EN_US
    }

    val activeProviderName: Flow<String?> = safeData.map { prefs ->
        prefs[Keys.ACTIVE_PROVIDER_NAME]
    }

    val activeModelId: Flow<String?> = safeData.map { prefs ->
        prefs[Keys.ACTIVE_MODEL_ID]
    }

    val memoryEnabled: Flow<Boolean> = safeData.map { prefs ->
        prefs[Keys.MEMORY_ENABLED] ?: true
    }

    val autoFallbackFreeAi: Flow<Boolean> = safeData.map { prefs ->
        prefs[Keys.AUTO_FALLBACK_FREE_AI] ?: true
    }

    val hudSfxEnabled: Flow<Boolean> = safeData.map { prefs ->
        prefs[Keys.HUD_SFX_ENABLED] ?: true
    }

    val chatAutoSpeak: Flow<Boolean> = safeData.map { prefs ->
        prefs[Keys.CHAT_AUTO_SPEAK] ?: true
    }

    suspend fun setOnboardingCompleted(completed: Boolean) {
        context.appPreferencesDataStore.edit { prefs ->
            prefs[Keys.ONBOARDING_COMPLETED] = completed
        }
    }

    suspend fun setDarkThemeEnabled(enabled: Boolean) {
        context.appPreferencesDataStore.edit { prefs ->
            prefs[Keys.DARK_THEME_ENABLED] = enabled
        }
    }

    suspend fun setPreferredLanguage(languageTag: String) {
        context.appPreferencesDataStore.edit { prefs ->
            prefs[Keys.PREFERRED_LANGUAGE] = languageTag
        }
    }

    suspend fun setActiveProvider(providerName: String?, modelId: String?) {
        context.appPreferencesDataStore.edit { prefs ->
            if (providerName.isNullOrBlank()) {
                prefs.remove(Keys.ACTIVE_PROVIDER_NAME)
            } else {
                prefs[Keys.ACTIVE_PROVIDER_NAME] = providerName
            }
            if (modelId.isNullOrBlank()) {
                prefs.remove(Keys.ACTIVE_MODEL_ID)
            } else {
                prefs[Keys.ACTIVE_MODEL_ID] = modelId
            }
        }
    }

    suspend fun setMemoryEnabled(enabled: Boolean) {
        context.appPreferencesDataStore.edit { prefs ->
            prefs[Keys.MEMORY_ENABLED] = enabled
        }
    }

    suspend fun setAutoFallbackFreeAi(enabled: Boolean) {
        context.appPreferencesDataStore.edit { prefs ->
            prefs[Keys.AUTO_FALLBACK_FREE_AI] = enabled
        }
    }

    suspend fun setHudSfxEnabled(enabled: Boolean) {
        context.appPreferencesDataStore.edit { prefs ->
            prefs[Keys.HUD_SFX_ENABLED] = enabled
        }
    }

    suspend fun setChatAutoSpeak(enabled: Boolean) {
        context.appPreferencesDataStore.edit { prefs ->
            prefs[Keys.CHAT_AUTO_SPEAK] = enabled
        }
    }
}
