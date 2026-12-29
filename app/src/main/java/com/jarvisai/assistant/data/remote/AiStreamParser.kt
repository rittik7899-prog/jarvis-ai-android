package com.jarvisai.assistant.data.remote

import com.jarvisai.assistant.domain.model.ProviderType
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/**
 * Pure SSE payload parser for OpenAI-compatible, Google Gemini, and Anthropic Claude streams.
 */
object AiStreamParser {

    private val json = Json { ignoreUnknownKeys = true }

    fun extractDeltaFromSseData(type: ProviderType, dataLine: String): String? {
        val trimmed = dataLine.trim()
        if (trimmed.isEmpty() || trimmed == "[DONE]") return null

        val root = runCatching { json.parseToJsonElement(trimmed).jsonObject }.getOrNull() ?: return null
        return when (type) {
            ProviderType.GEMINI -> extractGeminiText(root)
            ProviderType.ANTHROPIC -> extractAnthropicDelta(root)
            else -> extractOpenAiDelta(root)
        }
    }

    fun extractNonStreamingReply(type: ProviderType, rawJson: String): String? {
        val root = runCatching { json.parseToJsonElement(rawJson).jsonObject }.getOrNull() ?: return null
        return when (type) {
            ProviderType.GEMINI -> extractGeminiText(root)
            ProviderType.ANTHROPIC -> {
                val content = root["content"] as? JsonArray ?: return null
                content.mapNotNull { item ->
                    item.jsonObject["text"]?.jsonPrimitive?.contentOrNull
                }.joinToString("").takeIf { it.isNotBlank() }
            }
            else -> {
                val choices = root["choices"] as? JsonArray ?: return null
                val first = choices.firstOrNull()?.jsonObject ?: return null
                first["message"]?.jsonObject?.get("content")?.jsonPrimitive?.contentOrNull
            }
        }
    }

    fun extractErrorMessage(rawBody: String): String? {
        val root = runCatching { json.parseToJsonElement(rawBody).jsonObject }.getOrNull() ?: return null
        val errObj = root["error"] as? JsonObject
        if (errObj != null) {
            return errObj["message"]?.jsonPrimitive?.contentOrNull
        }
        return root["message"]?.jsonPrimitive?.contentOrNull
    }

    private fun extractOpenAiDelta(root: JsonObject): String? {
        val choices = root["choices"] as? JsonArray ?: return null
        val first = choices.firstOrNull()?.jsonObject ?: return null
        val delta = first["delta"]?.jsonObject
        val deltaText = delta?.get("content")?.jsonPrimitive?.contentOrNull
        if (!deltaText.isNullOrEmpty()) return deltaText
        return first["message"]?.jsonObject?.get("content")?.jsonPrimitive?.contentOrNull
    }

    private fun extractGeminiText(root: JsonObject): String? {
        val candidates = root["candidates"] as? JsonArray ?: return null
        val first = candidates.firstOrNull()?.jsonObject ?: return null
        val content = first["content"]?.jsonObject ?: return null
        val parts = content["parts"] as? JsonArray ?: return null
        val text = parts.mapNotNull { it.jsonObject["text"]?.jsonPrimitive?.contentOrNull }
            .joinToString("")
        return text.takeIf { it.isNotEmpty() }
    }

    private fun extractAnthropicDelta(root: JsonObject): String? {
        val eventType = root["type"]?.jsonPrimitive?.contentOrNull
        if (eventType == "content_block_delta") {
            val delta = root["delta"]?.jsonObject ?: return null
            return delta["text"]?.jsonPrimitive?.contentOrNull
        }
        if (eventType == "message" || eventType == null) {
            val content = root["content"] as? JsonArray
            if (content != null) {
                return content.mapNotNull { it.jsonObject["text"]?.jsonPrimitive?.contentOrNull }
                    .joinToString("")
                    .takeIf { it.isNotEmpty() }
            }
        }
        return null
    }
}
