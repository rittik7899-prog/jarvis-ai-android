package com.jarvisai.assistant.data.local.db.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "routines")
data class RoutineEntity(
    @PrimaryKey val id: String,
    val name: String,
    val description: String,
    val actionsJson: String,
    val isEnabled: Boolean,
    val lastRunEpochMs: Long? = null
)
