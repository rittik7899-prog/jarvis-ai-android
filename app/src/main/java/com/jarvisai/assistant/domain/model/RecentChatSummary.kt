package com.jarvisai.assistant.domain.model

/**
 * Lightweight summary displayed in the Dashboard's Recent Conversations list.
 */
data class RecentChatSummary(
    val id: String,
    val title: String,
    val lastMessagePreview: String,
    val providerLabel: String,
    val updatedAtEpochMs: Long
)
