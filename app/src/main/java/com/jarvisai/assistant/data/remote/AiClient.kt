package com.jarvisai.assistant.data.remote

import com.jarvisai.assistant.data.local.db.entity.ProviderConfigEntity
import com.jarvisai.assistant.domain.model.ProviderType
import com.jarvisai.assistant.util.Constants
import com.jarvisai.assistant.util.ErrorHandler
import com.jarvisai.assistant.util.ResultWrapper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import okhttp3.Call
import okhttp3.Callback
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import java.io.IOException
import java.util.concurrent.TimeUnit

/**
 * Multi-provider OkHttp SSE streaming and connectivity test client.
 * Never logs Authorization headers or API keys.
 */
class AiClient {

    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(Constants.HTTP_CONNECT_TIMEOUT_SECONDS, TimeUnit.SECONDS)
        .readTimeout(Constants.HTTP_READ_TIMEOUT_SECONDS, TimeUnit.SECONDS)
        .writeTimeout(Constants.HTTP_WRITE_TIMEOUT_SECONDS, TimeUnit.SECONDS)
        .build()

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()
    private val json = Json { ignoreUnknownKeys = true }

    fun streamChat(
        provider: ProviderConfigEntity,
        apiKey: String?,
        turns: List<AiChatTurn>,
        config: AiGenerationConfig
    ): Flow<AiStreamEvent> = callbackFlow {
        val type = ProviderType.fromNameOrDefault(provider.type)
        val request = runCatching {
            buildChatRequest(provider, type, apiKey, turns, config, stream = true)
        }.getOrElse { err ->
            trySend(AiStreamEvent.Error(ErrorHandler.toUserMessage(err)))
            close()
            return@callbackFlow
        }

        val call = httpClient.newCall(request)
        call.enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                if (!call.isCanceled()) {
                    trySend(AiStreamEvent.Error(ErrorHandler.toUserMessage(e)))
                }
                close()
            }

            override fun onResponse(call: Call, response: Response) {
                response.use { resp ->
                    if (!resp.isSuccessful) {
                        val rawErr = runCatching { resp.body?.string().orEmpty() }.getOrDefault("")
                        val parsedErr = AiStreamParser.extractErrorMessage(rawErr) ?: rawErr.take(220)
                        trySend(
                            AiStreamEvent.Error(
                                message = ErrorHandler.fromHttpCode(resp.code, parsedErr),
                                code = resp.code
                            )
                        )
                        close()
                        return
                    }

                    val body = resp.body
                    if (body == null) {
                        trySend(AiStreamEvent.Error("Empty response body from provider."))
                        close()
                        return
                    }

                    val contentType = resp.header("Content-Type").orEmpty()
                    if (contentType.contains("application/json", ignoreCase = true) &&
                        !contentType.contains("event-stream", ignoreCase = true)
                    ) {
                        val rawJson = runCatching { body.string() }.getOrDefault("")
                        val reply = AiStreamParser.extractNonStreamingReply(type, rawJson)
                        if (reply != null) {
                            trySend(AiStreamEvent.Delta(reply))
                            trySend(AiStreamEvent.Completed(reply))
                        } else {
                            val errMsg = AiStreamParser.extractErrorMessage(rawJson)
                                ?: "Unexpected JSON response format from provider."
                            trySend(AiStreamEvent.Error(ErrorHandler.redactPotentialSecrets(errMsg)))
                        }
                        close()
                        return
                    }

                    val fullReply = StringBuilder()
                    val dataBuffer = StringBuilder()
                    val source = body.source()

                    try {
                        while (!source.exhausted() && !call.isCanceled()) {
                            val line = source.readUtf8Line() ?: break
                            if (line.isEmpty()) {
                                if (dataBuffer.isNotEmpty()) {
                                    val payload = dataBuffer.toString().trim()
                                    dataBuffer.setLength(0)
                                    val delta = AiStreamParser.extractDeltaFromSseData(type, payload)
                                    if (!delta.isNullOrEmpty()) {
                                        fullReply.append(delta)
                                        trySend(AiStreamEvent.Delta(delta))
                                    }
                                }
                            } else if (line.startsWith("data:")) {
                                val content = line.removePrefix("data:").trimStart()
                                if (content == "[DONE]") {
                                    break
                                }
                                if (dataBuffer.isNotEmpty()) dataBuffer.append('\n')
                                dataBuffer.append(content)
                            }
                        }
                        if (dataBuffer.isNotEmpty()) {
                            val delta = AiStreamParser.extractDeltaFromSseData(type, dataBuffer.toString().trim())
                            if (!delta.isNullOrEmpty()) {
                                fullReply.append(delta)
                                trySend(AiStreamEvent.Delta(delta))
                            }
                        }
                        val assembled = fullReply.toString()
                        if (assembled.isNotBlank()) {
                            trySend(AiStreamEvent.Completed(assembled))
                        } else if (!call.isCanceled()) {
                            trySend(AiStreamEvent.Error("Provider returned an empty response."))
                        }
                    } catch (e: Exception) {
                        if (!call.isCanceled()) {
                            trySend(AiStreamEvent.Error(ErrorHandler.toUserMessage(e)))
                        }
                    } finally {
                        close()
                    }
                }
            }
        })

        awaitClose {
            call.cancel()
        }
    }.flowOn(Dispatchers.IO)

    suspend fun testConnection(
        provider: ProviderConfigEntity,
        apiKey: String?
    ): ResultWrapper<String> = withContext(Dispatchers.IO) {
        val type = ProviderType.fromNameOrDefault(provider.type)
        if (type.requiresApiKey && apiKey.isNullOrBlank()) {
            return@withContext ResultWrapper.Error("API key is required for ${type.displayName}.")
        }

        val request = runCatching {
            buildChatRequest(
                provider = provider,
                type = type,
                apiKey = apiKey,
                turns = listOf(AiChatTurn(role = "user", text = "Reply with OK.")),
                config = AiGenerationConfig(systemPrompt = null, temperature = 0.0, maxTokens = 16),
                stream = false
            )
        }.getOrElse { err ->
            return@withContext ResultWrapper.Error(ErrorHandler.toUserMessage(err), err)
        }

        return@withContext runCatching {
            httpClient.newCall(request).execute().use { resp ->
                val rawBody = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    val detail = AiStreamParser.extractErrorMessage(rawBody) ?: rawBody.take(220)
                    ResultWrapper.Error(
                        message = ErrorHandler.fromHttpCode(resp.code, detail),
                        code = resp.code
                    )
                } else {
                    val reply = AiStreamParser.extractNonStreamingReply(type, rawBody)
                    if (reply != null) {
                        ResultWrapper.Success("Connected (${provider.modelId}): ${reply.trim().take(60)}")
                    } else {
                        ResultWrapper.Success("Connected (${provider.modelId}) - HTTP ${resp.code}")
                    }
                }
            }
        }.getOrElse { err ->
            ResultWrapper.Error(ErrorHandler.toUserMessage(err), err)
        }
    }

    /**
     * Queries the provider's /models endpoint to list models actually accessible
     * with the configured endpoint and API key.
     */
    suspend fun fetchAvailableModels(
        type: ProviderType,
        baseUrl: String,
        apiKey: String?
    ): ResultWrapper<List<String>> = withContext(Dispatchers.IO) {
        val cleanBase = baseUrl.trim().trimEnd('/')
        if (!cleanBase.startsWith("https://") && !cleanBase.startsWith("http://")) {
            return@withContext ResultWrapper.Error("Base URL must start with https:// or http://")
        }

        if (type == ProviderType.FREE_AI) {
            return@withContext runCatching {
                val req = Request.Builder().url("https://text.pollinations.ai/models").get().build()
                httpClient.newCall(req).execute().use { resp ->
                    val raw = resp.body?.string().orEmpty()
                    if (!resp.isSuccessful) {
                        return@runCatching ResultWrapper.Success(type.suggestedModels)
                    }
                    val arr = json.parseToJsonElement(raw).jsonArray
                    val models = buildList {
                        arr.forEach { el ->
                            val obj = el.jsonObject
                            obj["name"]?.jsonPrimitive?.contentOrNull?.let { add(it) }
                            (obj["aliases"] as? JsonArray)?.forEach { alias ->
                                alias.jsonPrimitive.contentOrNull?.let { add(it) }
                            }
                        }
                    }.distinct()
                    ResultWrapper.Success(models.ifEmpty { type.suggestedModels })
                }
            }.getOrElse {
                ResultWrapper.Success(type.suggestedModels)
            }
        }

        if (type.requiresApiKey && apiKey.isNullOrBlank()) {
            return@withContext ResultWrapper.Error("Enter your ${type.displayName} API key first to fetch live models.")
        }

        val request = runCatching {
            when (type) {
                ProviderType.GEMINI -> Request.Builder()
                    .url("$cleanBase/models")
                    .header("x-goog-api-key", apiKey?.trim().orEmpty())
                    .get()
                    .build()

                ProviderType.ANTHROPIC -> Request.Builder()
                    .url("$cleanBase/models")
                    .header("x-api-key", apiKey?.trim().orEmpty())
                    .header("anthropic-version", "2023-06-01")
                    .get()
                    .build()

                else -> {
                    val modelsUrl = if (cleanBase.endsWith("/chat/completions")) {
                        cleanBase.removeSuffix("/chat/completions") + "/models"
                    } else {
                        "$cleanBase/models"
                    }
                    val builder = Request.Builder().url(modelsUrl).get()
                    if (!apiKey.isNullOrBlank()) {
                        builder.header("Authorization", "Bearer ${apiKey.trim()}")
                    }
                    builder.build()
                }
            }
        }.getOrElse { err ->
            return@withContext ResultWrapper.Error(ErrorHandler.toUserMessage(err), err)
        }

        return@withContext runCatching {
            httpClient.newCall(request).execute().use { resp ->
                val rawBody = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    val detail = AiStreamParser.extractErrorMessage(rawBody) ?: rawBody.take(220)
                    return@use ResultWrapper.Error(ErrorHandler.fromHttpCode(resp.code, detail), code = resp.code)
                }

                val root = json.parseToJsonElement(rawBody).jsonObject
                val ids = when (type) {
                    ProviderType.GEMINI -> {
                        (root["models"] as? JsonArray).orEmpty().mapNotNull { el ->
                            val obj = el.jsonObject
                            val methods = (obj["supportedGenerationMethods"] as? JsonArray)
                                ?.mapNotNull { it.jsonPrimitive.contentOrNull }
                                .orEmpty()
                            val supportsGen = methods.isEmpty() || methods.contains("generateContent")
                            if (supportsGen) {
                                obj["name"]?.jsonPrimitive?.contentOrNull?.removePrefix("models/")
                            } else {
                                null
                            }
                        }
                    }
                    else -> {
                        (root["data"] as? JsonArray).orEmpty().mapNotNull { el ->
                            el.jsonObject["id"]?.jsonPrimitive?.contentOrNull
                        }
                    }
                }.distinct().sorted()

                if (ids.isEmpty()) {
                    ResultWrapper.Error("No models returned by endpoint.")
                } else {
                    ResultWrapper.Success(ids)
                }
            }
        }.getOrElse { err ->
            ResultWrapper.Error(ErrorHandler.toUserMessage(err), err)
        }
    }

    private fun buildChatRequest(
        provider: ProviderConfigEntity,
        type: ProviderType,
        apiKey: String?,
        turns: List<AiChatTurn>,
        config: AiGenerationConfig,
        stream: Boolean
    ): Request {
        val cleanBase = provider.baseUrl.trim().trimEnd('/')
        require(cleanBase.startsWith("https://") || cleanBase.startsWith("http://")) {
            "Base URL must start with https:// or http://"
        }

        return when (type) {
            ProviderType.GEMINI -> {
                val cleanKey = apiKey?.trim().orEmpty()
                require(cleanKey.isNotEmpty()) { "Gemini API key is required." }
                val action = if (stream) "streamGenerateContent?alt=sse" else "generateContent"
                val url = "$cleanBase/models/${provider.modelId.trim()}:$action"
                val payload = buildGeminiPayload(turns, config)
                Request.Builder()
                    .url(url)
                    .header("x-goog-api-key", cleanKey)
                    .header("Content-Type", "application/json")
                    .post(payload.toString().toRequestBody(jsonMediaType))
                    .build()
            }

            ProviderType.ANTHROPIC -> {
                val cleanKey = apiKey?.trim().orEmpty()
                require(cleanKey.isNotEmpty()) { "Anthropic API key is required." }
                val url = if (cleanBase.endsWith("/messages")) cleanBase else "$cleanBase/messages"
                val payload = buildAnthropicPayload(provider.modelId.trim(), turns, config, stream)
                Request.Builder()
                    .url(url)
                    .header("x-api-key", cleanKey)
                    .header("anthropic-version", "2023-06-01")
                    .header("content-type", "application/json")
                    .post(payload.toString().toRequestBody(jsonMediaType))
                    .build()
            }

            ProviderType.FREE_AI -> {
                val url = if (cleanBase == "https://text.pollinations.ai/openai" ||
                    cleanBase.endsWith("/chat/completions")
                ) {
                    cleanBase
                } else {
                    "$cleanBase/chat/completions"
                }
                val payload = buildOpenAiPayload(provider.modelId.trim(), turns, config, stream)
                Request.Builder()
                    .url(url)
                    .header("Content-Type", "application/json")
                    .post(payload.toString().toRequestBody(jsonMediaType))
                    .build()
            }

            else -> {
                val url = if (cleanBase.endsWith("/chat/completions")) {
                    cleanBase
                } else {
                    "$cleanBase/chat/completions"
                }
                val payload = buildOpenAiPayload(provider.modelId.trim(), turns, config, stream)
                val builder = Request.Builder()
                    .url(url)
                    .header("Content-Type", "application/json")
                if (!apiKey.isNullOrBlank()) {
                    builder.header("Authorization", "Bearer ${apiKey.trim()}")
                }
                builder.post(payload.toString().toRequestBody(jsonMediaType)).build()
            }
        }
    }

    private fun buildOpenAiPayload(
        modelId: String,
        turns: List<AiChatTurn>,
        config: AiGenerationConfig,
        stream: Boolean
    ): JsonObject = buildJsonObject {
        put("model", modelId)
        put("stream", stream)
        put("temperature", config.temperature)
        put("max_tokens", config.maxTokens)
        put("messages", buildJsonArray {
            if (!config.systemPrompt.isNullOrBlank()) {
                add(buildJsonObject {
                    put("role", "system")
                    put("content", config.systemPrompt)
                })
            }
            turns.forEach { turn ->
                if (!turn.imageBase64.isNullOrBlank()) {
                    val mime = turn.imageMimeType ?: "image/jpeg"
                    add(buildJsonObject {
                        put("role", turn.role)
                        put("content", buildJsonArray {
                            add(buildJsonObject {
                                put("type", "text")
                                put("text", turn.text)
                            })
                            add(buildJsonObject {
                                put("type", "image_url")
                                put("image_url", buildJsonObject {
                                    put("url", "data:$mime;base64,${turn.imageBase64}")
                                })
                            })
                        })
                    })
                } else {
                    add(buildJsonObject {
                        put("role", turn.role)
                        put("content", turn.text)
                    })
                }
            }
        })
    }

    private fun buildGeminiPayload(
        turns: List<AiChatTurn>,
        config: AiGenerationConfig
    ): JsonObject = buildJsonObject {
        if (!config.systemPrompt.isNullOrBlank()) {
            put("systemInstruction", buildJsonObject {
                put("parts", buildJsonArray {
                    add(buildJsonObject { put("text", config.systemPrompt) })
                })
            })
        }
        put("contents", buildJsonArray {
            turns.forEach { turn ->
                val geminiRole = if (turn.role == "assistant") "model" else "user"
                add(buildJsonObject {
                    put("role", geminiRole)
                    put("parts", buildJsonArray {
                        if (turn.text.isNotBlank()) {
                            add(buildJsonObject { put("text", turn.text) })
                        }
                        if (!turn.imageBase64.isNullOrBlank()) {
                            add(buildJsonObject {
                                put("inlineData", buildJsonObject {
                                    put("mimeType", turn.imageMimeType ?: "image/jpeg")
                                    put("data", turn.imageBase64)
                                })
                            })
                        }
                    })
                })
            }
        })
        put("generationConfig", buildJsonObject {
            put("temperature", config.temperature)
            put("maxOutputTokens", config.maxTokens)
        })
    }

    private fun buildAnthropicPayload(
        modelId: String,
        turns: List<AiChatTurn>,
        config: AiGenerationConfig,
        stream: Boolean
    ): JsonObject = buildJsonObject {
        put("model", modelId)
        put("max_tokens", config.maxTokens)
        put("stream", stream)
        if (!config.systemPrompt.isNullOrBlank()) {
            put("system", config.systemPrompt)
        }
        put("messages", buildJsonArray {
            turns.forEach { turn ->
                val role = if (turn.role == "assistant") "assistant" else "user"
                if (!turn.imageBase64.isNullOrBlank()) {
                    add(buildJsonObject {
                        put("role", role)
                        put("content", buildJsonArray {
                            add(buildJsonObject {
                                put("type", "image")
                                put("source", buildJsonObject {
                                    put("type", "base64")
                                    put("media_type", turn.imageMimeType ?: "image/jpeg")
                                    put("data", turn.imageBase64)
                                })
                            })
                            add(buildJsonObject {
                                put("type", "text")
                                put("text", turn.text)
                            })
                        })
                    })
                } else {
                    add(buildJsonObject {
                        put("role", role)
                        put("content", turn.text)
                    })
                }
            }
        })
    }
}
