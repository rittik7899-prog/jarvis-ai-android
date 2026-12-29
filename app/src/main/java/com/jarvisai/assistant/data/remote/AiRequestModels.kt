package com.jarvisai.assistant.data.remote

data class AiChatTurn(
    val role: String, // "user" | "assistant"
    val text: String,
    val imageBase64: String? = null,
    val imageMimeType: String? = null
)

data class AiGenerationConfig(
    val systemPrompt: String? = null,
    val temperature: Double = 0.7,
    val maxTokens: Int = 2048
)

sealed interface AiStreamEvent {
    data class Delta(val text: String) : AiStreamEvent
    data class Completed(val fullText: String) : AiStreamEvent
    data class Error(val message: String, val code: Int? = null) : AiStreamEvent
}
