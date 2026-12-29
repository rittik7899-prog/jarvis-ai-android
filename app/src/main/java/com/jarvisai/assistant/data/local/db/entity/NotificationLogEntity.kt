package com.jarvisai.assistant.data.local.db.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "notification_logs")
data class NotificationLogEntity(
    @PrimaryKey val id: String,
    val title: String,
    val body: String,
    val channelId: String,
    val createdAtEpochMs: Long
)
