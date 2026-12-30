package com.jarvisai.assistant.data.repository

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import com.jarvisai.assistant.data.local.datastore.AppPreferences
import com.jarvisai.assistant.data.local.db.dao.ConversationDao
import com.jarvisai.assistant.data.local.db.dao.MemoryDao
import com.jarvisai.assistant.data.local.db.entity.ChatMessageEntity
import com.jarvisai.assistant.data.local.db.entity.ConversationEntity
import com.jarvisai.assistant.data.remote.AiChatTurn
import com.jarvisai.assistant.data.remote.AiClient
import com.jarvisai.assistant.data.remote.AiGenerationConfig
import com.jarvisai.assistant.data.remote.AiStreamEvent
import com.jarvisai.assistant.data.remote.WebToolsClient
import com.jarvisai.assistant.domain.model.ProviderType
import com.jarvisai.assistant.util.Constants
import com.jarvisai.assistant.util.ResultWrapper
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import java.io.File
import java.util.UUID

class ChatRepository(
    private val context: Context,
    private val conversationDao: ConversationDao,
    private val providerRepository: ProviderRepository,
    private val personalityRepository: PersonalityRepository,
    private val memoryDao: MemoryDao,
    private val appPreferences: AppPreferences,
    private val aiClient: AiClient,
    private val webToolsClient: WebToolsClient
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
            providerLabel = activeProvider?.let { "${it.name} • ${it.modelId}" } ?: "Free AI",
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

    suspend fun shareConversationIntent(conversationId: String): Intent? {
        val conv = conversationDao.getConversationById(conversationId) ?: return null
        val msgs = conversationDao.getMessages(conversationId)
        val markdown = buildString {
            append("# ").append(conv.title).append("\n\n")
            msgs.forEach { m ->
                val who = if (m.role == "user") "You" else "JARVIS (${m.providerLabel ?: "AI"})"
                append("### ").append(who).append("\n")
                append(m.content).append("\n\n")
            }
        }
        val dir = File(context.cacheDir, Constants.EXPORTS_SUBDIR).apply { mkdirs() }
        val file = File(dir, "jarvis-chat-${conversationId.take(8)}.md")
        file.writeText(markdown)
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        return Intent(Intent.ACTION_SEND).apply {
            type = "text/markdown"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, conv.title)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }

    /**
     * Streams AI response using the active provider (auto-seeded Free AI if none exists),
     * optionally enriching with live web search context and falling back to Free AI if enabled.
     */
    fun streamAssistantReply(
        conversationId: String,
        imageBase64: String? = null,
        imageMimeType: String? = null,
        systemPromptOverride: String? = null,
        useWebSearch: Boolean = false
    ): Flow<AiStreamEvent> = flow {
        val active = providerRepository.getActiveProvider()
        if (active == null) {
            emit(AiStreamEvent.Error("No AI provider available."))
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

        var webContext: String? = null
        if (useWebSearch) {
            val latestUserText = history.lastOrNull { it.role == "user" }?.content.orEmpty()
            if (latestUserText.isNotBlank()) {
                val searchRes = webToolsClient.searchWeb(latestUserText.take(180))
                if (searchRes is ResultWrapper.Success) {
                    webContext = searchRes.data
                }
            }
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

        val systemPrompt = buildEffectiveSystemPrompt(systemPromptOverride, webContext)
        streamWithFallback(provider, apiKey, turns, AiGenerationConfig(systemPrompt = systemPrompt))
            .collect { emit(it) }
    }

    fun streamSinglePrompt(
        prompt: String,
        systemPrompt: String,
        imageBase64: String? = null,
        imageMimeType: String? = null
    ): Flow<AiStreamEvent> = flow {
        val active = providerRepository.getActiveProvider()
        if (active == null) {
            emit(AiStreamEvent.Error("No AI provider available."))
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
        streamWithFallback(provider, apiKey, turns, AiGenerationConfig(systemPrompt = systemPrompt))
            .collect { emit(it) }
    }

    private fun streamWithFallback(
        provider: com.jarvisai.assistant.data.local.db.entity.ProviderConfigEntity,
        apiKey: String?,
        turns: List<AiChatTurn>,
        config: AiGenerationConfig
    ): Flow<AiStreamEvent> = flow {
        var emittedAnyDelta = false
        var primaryError: AiStreamEvent.Error? = null

        aiClient.streamChat(provider, apiKey, turns, config).collect { event ->
            when (event) {
                is AiStreamEvent.Delta -> {
                    emittedAnyDelta = true
                    emit(event)
                }
                is AiStreamEvent.Completed -> emit(event)
                is AiStreamEvent.Error -> {
                    val isPrimaryKeyed = ProviderType.fromNameOrDefault(provider.type) != ProviderType.FREE_AI
                    val allowFallback = isPrimaryKeyed &&
                        !emittedAnyDelta &&
                        turns.none { !it.imageBase64.isNullOrBlank() } &&
                        appPreferences.autoFallbackFreeAi.first()

                    if (allowFallback) {
                        primaryError = event
                    } else {
                        emit(event)
                    }
                }
            }
        }

        val fallbackTrigger = primaryError
        if (fallbackTrigger != null) {
            val notice = "[${provider.name} failed (${fallbackTrigger.message}) — Switched to Free AI]\n\n"
            emit(AiStreamEvent.Delta(notice))
            val fallbackProvider = providerRepository.buildFreeFallbackProvider()
            val assembled = StringBuilder(notice)
            var fallbackErrored = false
            aiClient.streamChat(fallbackProvider, null, turns, config).collect { fbEvent ->
                when (fbEvent) {
                    is AiStreamEvent.Delta -> {
                        assembled.append(fbEvent.text)
                        emit(fbEvent)
                    }
                    is AiStreamEvent.Completed -> emit(AiStreamEvent.Completed(assembled.toString()))
                    is AiStreamEvent.Error -> {
                        fallbackErrored = true
                        emit(AiStreamEvent.Error("${fallbackTrigger.message} | Free AI fallback: ${fbEvent.message}"))
                    }
                }
            }
            if (!fallbackErrored && assembled.length == notice.length) {
                emit(AiStreamEvent.Error(fallbackTrigger.message))
            }
        }
    }

    private suspend fun buildEffectiveSystemPrompt(
        overridePrompt: String?,
        webSearchContext: String?
    ): String {
        val profile = personalityRepository.getActiveProfile()
        val preferredLang = appPreferences.preferredLanguage.first()
        val memoryEnabled = appPreferences.memoryEnabled.first()
        val memories = if (memoryEnabled) memoryDao.getAll().take(15) else emptyList()

        return buildString {
            append(overridePrompt?.takeIf { it.isNotBlank() } ?: profile.systemPrompt)
            append("\nPreferred user language tag: ").append(preferredLang)
            append("\nResponse style preference: ").append(profile.responseLength)
            append(
                "\n\nDevice Action Capability: You are JARVIS running natively on Android. " +
                    "When the user asks you to open an app, send a message, dial, toggle flashlight, " +
                    "search YouTube/web, open maps, or set a reminder, perform it by adding an exact " +
                    "tag at the end of your reply:\n" +
                    "[[ACTION:OPEN_APP|app_name]]\n" +
                    "[[ACTION:SEND_WHATSAPP|recipient_or_empty|message_text]]\n" +
                    "[[ACTION:SEND_SMS|recipient_or_empty|message_text]]\n" +
                    "[[ACTION:DIAL|phone_or_name]]\n" +
                    "[[ACTION:TORCH|on]] or [[ACTION:TORCH|off]]\n" +
                    "[[ACTION:YOUTUBE|search_query]]\n" +
                    "[[ACTION:WEB_SEARCH|query]]\n" +
                    "[[ACTION:MAP|place]]\n" +
                    "[[ACTION:REMINDER|minutes_integer|title]]\n" +
                    "Only include an [[ACTION:...]] tag when the user clearly requested that action."
            )
            if (memories.isNotEmpty()) {
                append("\n\nUser-saved opt-in memory context:")
                memories.forEach { m ->
                    append("\n- [").append(m.category).append("] ").append(m.keyLabel).append(": ").append(m.content)
                }
            }
            if (!webSearchContext.isNullOrBlank()) {
                append("\n\nLive Web Context (use this to answer accurately if relevant):\n")
                append(webSearchContext)
            }
        }
    }
}
