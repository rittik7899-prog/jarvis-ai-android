package com.jarvisai.assistant.data.local.db.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "memory_entries")
data class MemoryEntryEntity(
    @PrimaryKey val id: String,
    val keyLabel: String,
    val content: String,
    val category: String,
    val createdAtEpochMs: Long,
    val updatedAtEpochMs: Long
)
