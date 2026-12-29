package com.jarvisai.assistant.domain.model

import kotlinx.serialization.Serializable

/**
 * Supported AI provider backends for Bring-Your-Own-Key (BYOK) configuration.
 */
@Serializable
enum class ProviderType(
    val displayName: String,
    val defaultBaseUrl: String,
    val defaultModel: String,
    val defaultSupportsVision: Boolean,
    val requiresApiKey: Boolean = true
) {
    OPENAI(
        displayName = "OpenAI",
        defaultBaseUrl = "https://api.openai.com/v1",
        defaultModel = "gpt-4o-mini",
        defaultSupportsVision = true
    ),
    GEMINI(
        displayName = "Google Gemini",
        defaultBaseUrl = "https://generativelanguage.googleapis.com/v1beta",
        defaultModel = "gemini-2.5-flash",
        defaultSupportsVision = true
    ),
    ANTHROPIC(
        displayName = "Anthropic Claude",
        defaultBaseUrl = "https://api.anthropic.com/v1",
        defaultModel = "claude-3-5-sonnet-latest",
        defaultSupportsVision = true
    ),
    GROQ(
        displayName = "Groq",
        defaultBaseUrl = "https://api.groq.com/openai/v1",
        defaultModel = "llama-3.3-70b-versatile",
        defaultSupportsVision = false
    ),
    OPENROUTER(
        displayName = "OpenRouter",
        defaultBaseUrl = "https://openrouter.ai/api/v1",
        defaultModel = "openai/gpt-4o-mini",
        defaultSupportsVision = true
    ),
    DEEPSEEK(
        displayName = "DeepSeek",
        defaultBaseUrl = "https://api.deepseek.com/v1",
        defaultModel = "deepseek-chat",
        defaultSupportsVision = false
    ),
    CUSTOM(
        displayName = "Custom OpenAI-Compatible",
        defaultBaseUrl = "http://127.0.0.1:11434/v1",
        defaultModel = "llama3.2",
        defaultSupportsVision = false,
        requiresApiKey = false
    );

    companion object {
        fun fromNameOrDefault(value: String?): ProviderType {
            return entries.firstOrNull { it.name.equals(value, ignoreCase = true) } ?: OPENAI
        }
    }
}
