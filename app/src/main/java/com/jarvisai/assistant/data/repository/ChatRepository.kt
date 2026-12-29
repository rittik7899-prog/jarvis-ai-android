package com.jarvisai.assistant.data.repository

import com.jarvisai.assistant.data.local.db.dao.ConversationDao
import com.jarvisai.assistant.data.local.db.dao.MemoryDao
import com.jarvisai.assistant.data.local.db.entity.ChatMessageEntity
import com.jarvisai.assistant.data.local.db.entity.ConversationEntity
import com.jarvisai.assistant.data.local.datastore.AppPreferences
import com.jarvisai.assistant.data.remote.AiChatTurn
import com.jarvisai.assistant.data.remote.AiClient
import com.jarvisai.assistant.data.remote.AiGenerationConfig
import com.jarvisai.assistant.data.remote.AiStreamEvent
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import java.util.UUID

class ChatRepository(
    private val conversationDao: ConversationDao,
    private val providerRepository: ProviderRepository,
    private val personalityRepository: PersonalityRepository,
    private val memoryDao: MemoryDao,
    private val appPreferences: AppPreferences,
    private val aiClient: AiClient
) {

    fun observeAllConversations(): Flow<List<ConversationEntity>> =
        conversationDao.observeAllConversations()

    fun observeRecentConversations(limit: Int = 5): Flow<List<ConversationEntity>> =
        conversationDao.observeRecentConversations(limit)

    fun searchConversations(query: String): Flow<List<ConversationEntity>> =
        if (query.isBlank()) conversationDao.observeAllConversations()
        else conversationDao.searchConversations(query.trim())

    fun observeMessages(conversationId: String): Flow<List<ChatMessageEntity>> =
        conversationDao.observeMessages(conversationId)

    suspend fun getConversation(id: String): ConversationEntity? =
        conversationDao.getConversationById(id)

    suspend fun createConversation(initialTitle: String = "New Conversation"): ConversationEntity {
        val now = System.currentTimeMillis()
        val activeProvider = providerRepository.getActiveProvider()?.first
        val activeProfile = personalityRepository.getActiveProfile()
        val conv = ConversationEntity(
            id = UUID.randomUUID().toString(),
            title = initialTitle.take(60),
            lastMessagePreview = "",
            providerLabel = activeProvider?.let { "${it.name} • ${it.modelId}" } ?: "Local / Device",
            personalityId = activeProfile.id,
            isPinned = false,
            createdAtEpochMs = now,
            updatedAtEpochMs = now
        )
        conversationDao.upsertConversation(conv)
        return conv
    }

    suspend fun appendMessage(
        conversationId: String,
        role: String,
        content: String,
        attachmentLabel: String? = null,
        providerLabel: String? = null,
        isError: Boolean = false
    ): ChatMessageEntity {
        val now = System.currentTimeMillis()
        val msg = ChatMessageEntity(
            id = UUID.randomUUID().toString(),
            conversationId = conversationId,
            role = role,
            content = content,
            attachmentLabel = attachmentLabel,
            providerLabel = providerLabel,
            isError = isError,
            createdAtEpochMs = now
        )
        conversationDao.upsertMessage(msg)

        val conv = conversationDao.getConversationById(conversationId)
        if (conv != null) {
            val newTitle = if (conv.title == "New Conversation" && role == "user") {
                content.trim().lineSequence().firstOrNull()?.take(48).orEmpty()
                    .ifBlank { "Conversation" }
            } else {
                conv.title
            }
            conversationDao.upsertConversation(
                conv.copy(
                    title = newTitle,
                    lastMessagePreview = content.trim().take(120),
                    providerLabel = providerLabel ?: conv.providerLabel,
                    updatedAtEpochMs = now
                )
            )
        }
        return msg
    }

    suspend fun deleteMessage(messageId: String) {
        conversationDao.deleteMessageById(messageId)
    }

    suspend fun renameConversation(id: String, newTitle: String) {
        conversationDao.renameConversation(id, newTitle.trim(), System.currentTimeMillis())
    }

    suspend fun togglePin(conversation: ConversationEntity) {
        conversationDao.setPinned(conversation.id, !conversation.isPinned, System.currentTimeMillis())
    }

    suspend fun deleteConversation(id: String) {
        conversationDao.deleteConversation(id)
    }

    /**
     * Builds the system prompt (active Personality + preferred language + opt-in Memory)
     * and streams the response from the active BYOK provider.
     */
    fun streamAssistantReply(
        conversationId: String,
        imageBase64: String? = null,
        imageMimeType: String? = null,
        systemPromptOverride: String? = null
    ): Flow<AiStreamEvent> = flow {
        val active = providerRepository.getActiveProvider()
        if (active == null) {
            emit(AiStreamEvent.Error("No AI provider configured yet. Open Providers to add an API key or custom endpoint."))
            return@flow
        }

        val (provider, apiKey) = active
        val history = conversationDao.getMessages(conversationId)
            .filter { !it.isError && (it.role == "user" || it.role == "assistant") }
            .takeLast(20)

        if (history.isEmpty()) {
            emit(AiStreamEvent.Error("No user prompt to send."))
            return@flow
        }

        val turns = history.mapIndexed { idx, msg ->
            val attachImage = idx == history.lastIndex && msg.role == "user" && !imageBase64.isNullOrBlank()
            AiChatTurn(
                role = msg.role,
                text = msg.content,
                imageBase64 = if (attachImage) imageBase64 else null,
                imageMimeType = if (attachImage) imageMimeType else null
            )
        }

        val systemPrompt = buildEffectiveSystemPrompt(systemPromptOverride)
        aiClient.streamChat(
            provider = provider,
            apiKey = apiKey,
            turns = turns,
            config = AiGenerationConfig(systemPrompt = systemPrompt)
        ).collect { event ->
            emit(event)
        }
    }

    fun streamSinglePrompt(
        prompt: String,
        systemPrompt: String,
        imageBase64: String? = null,
        imageMimeType: String? = null
    ): Flow<AiStreamEvent> = flow {
        val active = providerRepository.getActiveProvider()
        if (active == null) {
            emit(AiStreamEvent.Error("No AI provider configured yet. Open Providers to add an API key."))
            return@flow
        }
        val (provider, apiKey) = active
        val turns = listOf(
            AiChatTurn(
                role = "user",
                text = prompt,
                imageBase64 = imageBase64,
                imageMimeType = imageMimeType
            )
        )
        aiClient.streamChat(
            provider = provider,
            apiKey = apiKey,
            turns = turns,
            config = AiGenerationConfig(systemPrompt = systemPrompt)
        ).collect { event ->
            emit(event)
        }
    }

    private suspend fun buildEffectiveSystemPrompt(overridePrompt: String?): String {
        val profile = personalityRepository.getActiveProfile()
        val preferredLang = appPreferences.preferredLanguage.first()
        val memoryEnabled = appPreferences.memoryEnabled.first()
        val memories = if (memoryEnabled) memoryDao.getAll().take(15) else emptyList()

        return buildString {
            append(overridePrompt?.takeIf { it.isNotBlank() } ?: profile.systemPrompt)
            append("\nPreferred user language tag: ").append(preferredLang)
            append("\nResponse style preference: ").append(profile.responseLength)
            if (memories.isNotEmpty()) {
                append("\n\nUser-saved opt-in memory context:")
                memories.forEach { m ->
                    append("\n- [").append(m.category).append("] ").append(m.keyLabel).append(": ").append(m.content)
                }
            }
        }
    }
}
