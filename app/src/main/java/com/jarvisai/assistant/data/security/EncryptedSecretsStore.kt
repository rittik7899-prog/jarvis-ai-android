package com.jarvisai.assistant.data.security

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.jarvisai.assistant.util.Constants
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException

private val Context.secretsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = Constants.SECRETS_DATASTORE_NAME
)

/**
 * Dedicated encrypted DataStore for API keys.
 * Excluded from Android Auto Backup & device transfer in backup_rules.xml and data_extraction_rules.xml.
 */
class EncryptedSecretsStore(private val context: Context) {

    private fun keyFor(providerId: String) = stringPreferencesKey("api_key_$providerId")

    private val safeData = context.secretsDataStore.data
        .catch { exception ->
            if (exception is IOException) emit(emptyPreferences()) else throw exception
        }

    suspend fun saveApiKey(providerId: String, apiKey: String) {
        val trimmed = apiKey.trim()
        context.secretsDataStore.edit { prefs ->
            if (trimmed.isEmpty()) {
                prefs.remove(keyFor(providerId))
            } else {
                prefs[keyFor(providerId)] = KeystoreCrypto.encrypt(trimmed)
            }
        }
    }

    suspend fun getApiKey(providerId: String): String? {
        val encrypted = safeData.map { it[keyFor(providerId)] }.first() ?: return null
        return runCatching { KeystoreCrypto.decrypt(encrypted) }.getOrNull()?.takeIf { it.isNotBlank() }
    }

    suspend fun hasApiKey(providerId: String): Boolean {
        return safeData.map { !it[keyFor(providerId)].isNullOrBlank() }.first()
    }

    suspend fun deleteApiKey(providerId: String) {
        context.secretsDataStore.edit { prefs ->
            prefs.remove(keyFor(providerId))
        }
    }
}
