package com.jarvisai.assistant.util

import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import javax.net.ssl.SSLException

/**
 * Converts throwables and HTTP status codes into user-friendly, secret-free error messages.
 * Never embeds API keys, authorization headers, or raw bearer tokens.
 */
object ErrorHandler {

    fun toUserMessage(throwable: Throwable): String {
        return when (throwable) {
            is UnknownHostException -> "No internet connection or unreachable server host."
            is SocketTimeoutException -> "The request timed out. Please check your connection and try again."
            is SSLException -> "Secure TLS connection failed. Verify the endpoint URL and device clock."
            is IOException -> throwable.message?.take(200)?.let { redactPotentialSecrets(it) }
                ?: "A network or storage error occurred."
            is SecurityException -> "Permission denied. Please grant the required permission in Settings."
            else -> throwable.message?.take(200)?.let { redactPotentialSecrets(it) }
                ?: "An unexpected error occurred."
        }
    }

    fun fromHttpCode(code: Int, serverMessage: String? = null): String {
        val sanitizedDetail = serverMessage
            ?.take(220)
            ?.let(::redactPotentialSecrets)
            ?.takeIf { it.isNotBlank() }

        val base = when (code) {
            400 -> "Bad request. Check your model ID or input format."
            401 -> "Authentication failed (401). Verify your API key."
            403 -> "Access forbidden (403). Check API key permissions or billing status."
            404 -> "Endpoint or model not found (404). Verify the base URL and model ID."
            408 -> "Request timed out (408). Try again shortly."
            429 -> "Rate limit or quota exceeded (429). Check your provider account limits."
            in 500..599 -> "AI provider server error ($code). Please retry shortly."
            else -> "Request failed with HTTP $code."
        }

        return if (sanitizedDetail != null) "$base ($sanitizedDetail)" else base
    }

    private val secretPatterns = listOf(
        Regex("sk-[A-Za-z0-9_\\-]{8,}"),
        Regex("AIza[A-Za-z0-9_\\-]{10,}"),
        Regex("sk-ant-[A-Za-z0-9_\\-]{8,}"),
        Regex("Bearer\\s+[A-Za-z0-9._\\-]{8,}", RegexOption.IGNORE_CASE),
        Regex("([?&]key=)[^&\\s]+", RegexOption.IGNORE_CASE)
    )

    fun redactPotentialSecrets(input: String): String {
        var result = input
        for (pattern in secretPatterns) {
            result = pattern.replace(result) { match ->
                if (match.groupValues.size > 1 && match.groupValues[1].isNotEmpty()) {
                    "${match.groupValues[1]}[REDACTED]"
                } else {
                    "[REDACTED]"
                }
            }
        }
        return result
    }
}
