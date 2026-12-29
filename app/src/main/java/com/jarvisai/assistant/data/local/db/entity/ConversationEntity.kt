package com.jarvisai.assistant.data.local.db.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "conversations")
data class ConversationEntity(
    @PrimaryKey val id: String,
    val title: String,
    val lastMessagePreview: String,
    val providerLabel: String,
    val personalityId: String?,
    val isPinned: Boolean,
    val createdAtEpochMs: Long,
    val updatedAtEpochMs: Long
)
