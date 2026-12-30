package com.jarvisai.assistant.domain.model

import kotlinx.serialization.Serializable

/**
 * Supported AI provider backends:
 * - FREE_AI works out-of-the-box without an API key.
 * - All other providers support Bring-Your-Own-Key (BYOK) encrypted via Android Keystore.
 */
@Serializable
enum class ProviderType(
    val displayName: String,
    val defaultBaseUrl: String,
    val defaultModel: String,
    val defaultSupportsVision: Boolean,
    val requiresApiKey: Boolean = true,
    val suggestedModels: List<String> = emptyList()
) {
    FREE_AI(
        displayName = "Free AI (No Key)",
        defaultBaseUrl = "https://text.pollinations.ai/openai",
        defaultModel = "openai",
        defaultSupportsVision = false,
        requiresApiKey = false,
        suggestedModels = listOf("openai", "openai-fast")
    ),
    GROQ(
        displayName = "Groq",
        defaultBaseUrl = "https://api.groq.com/openai/v1",
        defaultModel = "llama-3.1-8b-instant",
        defaultSupportsVision = false,
        suggestedModels = listOf(
            "llama-3.1-8b-instant",
            "openai/gpt-oss-120b",
            "openai/gpt-oss-20b"
        )
    ),
    GEMINI(
        displayName = "Google Gemini",
        defaultBaseUrl = "https://generativelanguage.googleapis.com/v1beta",
        defaultModel = "gemini-2.5-flash",
        defaultSupportsVision = true,
        suggestedModels = listOf(
            "gemini-2.5-flash",
            "gemini-2.5-pro",
            "gemini-2.0-flash"
        )
    ),
    OPENAI(
        displayName = "OpenAI",
        defaultBaseUrl = "https://api.openai.com/v1",
        defaultModel = "gpt-4o-mini",
        defaultSupportsVision = true,
        suggestedModels = listOf("gpt-4o-mini", "gpt-4o", "o3-mini")
    ),
    ANTHROPIC(
        displayName = "Anthropic Claude",
        defaultBaseUrl = "https://api.anthropic.com/v1",
        defaultModel = "claude-3-5-sonnet-latest",
        defaultSupportsVision = true,
        suggestedModels = listOf(
            "claude-3-5-sonnet-latest",
            "claude-3-5-haiku-latest"
        )
    ),
    OPENROUTER(
        displayName = "OpenRouter",
        defaultBaseUrl = "https://openrouter.ai/api/v1",
        defaultModel = "deepseek/deepseek-chat-v3-0324:free",
        defaultSupportsVision = true,
        suggestedModels = listOf(
            "deepseek/deepseek-chat-v3-0324:free",
            "openai/gpt-4o-mini",
            "google/gemini-2.0-flash-exp:free"
        )
    ),
    DEEPSEEK(
        displayName = "DeepSeek",
        defaultBaseUrl = "https://api.deepseek.com/v1",
        defaultModel = "deepseek-chat",
        defaultSupportsVision = false,
        suggestedModels = listOf("deepseek-chat", "deepseek-reasoner")
    ),
    CUSTOM(
        displayName = "Custom OpenAI-Compatible",
        defaultBaseUrl = "http://127.0.0.1:11434/v1",
        defaultModel = "llama3.2",
        defaultSupportsVision = false,
        requiresApiKey = false,
        suggestedModels = listOf("llama3.2", "qwen2.5", "mistral")
    );

    companion object {
        fun fromNameOrDefault(value: String?): ProviderType {
            return entries.firstOrNull { it.name.equals(value, ignoreCase = true) } ?: FREE_AI
        }
    }
}
