package com.jarvisai.assistant.data.repository

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import com.jarvisai.assistant.data.local.db.dao.ProviderDao
import com.jarvisai.assistant.data.local.db.entity.ProviderConfigEntity
import com.jarvisai.assistant.data.local.datastore.AppPreferences
import com.jarvisai.assistant.data.remote.AiClient
import com.jarvisai.assistant.data.security.EncryptedSecretsStore
import com.jarvisai.assistant.domain.model.ProviderType
import com.jarvisai.assistant.util.Constants
import com.jarvisai.assistant.util.ResultWrapper
import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.util.UUID

@Serializable
data class ExportedProviderConfig(
    val name: String,
    val type: String,
    val baseUrl: String,
    val modelId: String,
    val supportsVision: Boolean,
    val isDefault: Boolean
)

@Serializable
data class ExportedProvidersBundle(
    val schemaVersion: Int = 1,
    val providers: List<ExportedProviderConfig>
)

data class ProviderUiItem(
    val entity: ProviderConfigEntity,
    val hasApiKey: Boolean
)

class ProviderRepository(
    private val context: Context,
    private val providerDao: ProviderDao,
    private val secretsStore: EncryptedSecretsStore,
    private val appPreferences: AppPreferences,
    private val aiClient: AiClient
) {

    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
    }

    fun observeProviders(): Flow<List<ProviderConfigEntity>> = providerDao.observeAll()

    suspend fun getAllWithKeyStatus(): List<ProviderUiItem> {
        return providerDao.getAll().map { entity ->
            ProviderUiItem(
                entity = entity,
                hasApiKey = secretsStore.hasApiKey(entity.id)
            )
        }
    }

    suspend fun ensureDefaultFreeProvider() {
        if (providerDao.getAll().isNotEmpty()) return
        val now = System.currentTimeMillis()
        val freeProvider = ProviderConfigEntity(
            id = "builtin_free_ai",
            name = ProviderType.FREE_AI.displayName,
            type = ProviderType.FREE_AI.name,
            baseUrl = ProviderType.FREE_AI.defaultBaseUrl,
            modelId = ProviderType.FREE_AI.defaultModel,
            supportsVision = false,
            isDefault = true,
            createdAtEpochMs = now,
            updatedAtEpochMs = now
        )
        providerDao.upsert(freeProvider)
        appPreferences.setActiveProvider(freeProvider.name, freeProvider.modelId)
    }

    fun buildFreeFallbackProvider(): ProviderConfigEntity {
        val now = System.currentTimeMillis()
        return ProviderConfigEntity(
            id = "builtin_free_ai_fallback",
            name = ProviderType.FREE_AI.displayName,
            type = ProviderType.FREE_AI.name,
            baseUrl = ProviderType.FREE_AI.defaultBaseUrl,
            modelId = ProviderType.FREE_AI.defaultModel,
            supportsVision = false,
            isDefault = false,
            createdAtEpochMs = now,
            updatedAtEpochMs = now
        )
    }

    suspend fun getActiveProvider(): Pair<ProviderConfigEntity, String?>? {
        ensureDefaultFreeProvider()
        val provider = providerDao.getDefault() ?: providerDao.getAll().firstOrNull() ?: return null
        val key = secretsStore.getApiKey(provider.id)
        return provider to key
    }

    suspend fun saveProvider(
        existingId: String?,
        name: String,
        type: ProviderType,
        baseUrl: String,
        modelId: String,
        apiKey: String?,
        supportsVision: Boolean,
        makeDefault: Boolean
    ): ProviderConfigEntity {
        val now = System.currentTimeMillis()
        val id = existingId ?: UUID.randomUUID().toString()
        val existing = existingId?.let { providerDao.getById(it) }
        val existingProviders = providerDao.getAll()
        val shouldBeDefault = makeDefault || existing?.isDefault == true || existingProviders.isEmpty()

        val entity = ProviderConfigEntity(
            id = id,
            name = name.trim().ifEmpty { type.displayName },
            type = type.name,
            baseUrl = baseUrl.trim().ifEmpty { type.defaultBaseUrl },
            modelId = modelId.trim().ifEmpty { type.defaultModel },
            supportsVision = supportsVision,
            isDefault = shouldBeDefault,
            createdAtEpochMs = existing?.createdAtEpochMs ?: now,
            updatedAtEpochMs = now
        )

        if (shouldBeDefault) {
            providerDao.clearDefault()
        }
        providerDao.upsert(entity)

        if (apiKey != null && apiKey.isNotBlank()) {
            secretsStore.saveApiKey(id, apiKey)
        }

        if (shouldBeDefault) {
            appPreferences.setActiveProvider(entity.name, entity.modelId)
        }
        return entity
    }

    suspend fun setDefault(provider: ProviderConfigEntity) {
        providerDao.setDefault(provider.id, System.currentTimeMillis())
        appPreferences.setActiveProvider(provider.name, provider.modelId)
    }

    suspend fun deleteProvider(provider: ProviderConfigEntity) {
        providerDao.deleteById(provider.id)
        secretsStore.deleteApiKey(provider.id)
        val remaining = providerDao.getAll()
        val nextDefault = remaining.firstOrNull { it.isDefault } ?: remaining.firstOrNull()
        if (nextDefault != null) {
            if (!nextDefault.isDefault) {
                providerDao.setDefault(nextDefault.id, System.currentTimeMillis())
            }
            appPreferences.setActiveProvider(nextDefault.name, nextDefault.modelId)
        } else {
            appPreferences.setActiveProvider(null, null)
        }
    }

    suspend fun testConnection(provider: ProviderConfigEntity, overrideKey: String? = null): ResultWrapper<String> {
        val key = overrideKey?.takeIf { it.isNotBlank() } ?: secretsStore.getApiKey(provider.id)
        return aiClient.testConnection(provider, key)
    }

    suspend fun fetchAvailableModels(
        type: ProviderType,
        baseUrl: String,
        overrideKey: String?,
        existingProviderId: String?
    ): ResultWrapper<List<String>> {
        val key = overrideKey?.takeIf { it.isNotBlank() }
            ?: existingProviderId?.let { secretsStore.getApiKey(it) }
        return aiClient.fetchAvailableModels(type, baseUrl, key)
    }

    suspend fun exportNonSecretConfigJson(): String {
        val list = providerDao.getAll().map {
            ExportedProviderConfig(
                name = it.name,
                type = it.type,
                baseUrl = it.baseUrl,
                modelId = it.modelId,
                supportsVision = it.supportsVision,
                isDefault = it.isDefault
            )
        }
        return json.encodeToString(ExportedProvidersBundle(providers = list))
    }

    suspend fun shareNonSecretConfig(): Intent {
        val content = exportNonSecretConfigJson()
        val exportDir = File(context.cacheDir, Constants.EXPORTS_SUBDIR).apply { mkdirs() }
        val file = File(exportDir, "jarvis-providers-config.json")
        file.writeText(content)
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        return Intent(Intent.ACTION_SEND).apply {
            type = "application/json"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "JARVIS AI Non-Secret Provider Config")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }

    suspend fun importNonSecretConfigJson(rawJson: String): Int {
        val bundle = json.decodeFromString<ExportedProvidersBundle>(rawJson)
        var count = 0
        bundle.providers.forEach { item ->
            val type = ProviderType.fromNameOrDefault(item.type)
            saveProvider(
                existingId = null,
                name = item.name,
                type = type,
                baseUrl = item.baseUrl,
                modelId = item.modelId,
                apiKey = null,
                supportsVision = item.supportsVision,
                makeDefault = item.isDefault
            )
            count++
        }
        return count
    }
}
