package com.jarvisai.assistant.data.local.db.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "personalities")
data class PersonalityProfileEntity(
    @PrimaryKey val id: String,
    val name: String,
    val description: String,
    val systemPrompt: String,
    val responseLength: String, // "concise", "balanced", "detailed"
    val preferredLanguageTag: String,
    val isBuiltIn: Boolean,
    val isActive: Boolean
)
