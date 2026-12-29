package com.jarvisai.assistant.util

/**
 * Sealed result wrapper for repository and use-case operations.
 */
sealed interface ResultWrapper<out T> {
    data class Success<T>(val data: T) : ResultWrapper<T>
    data class Error(
        val message: String,
        val cause: Throwable? = null,
        val code: Int? = null
    ) : ResultWrapper<Nothing>
    data object Loading : ResultWrapper<Nothing>

    val isSuccess: Boolean
        get() = this is Success

    fun getOrNull(): T? = (this as? Success)?.data
}
