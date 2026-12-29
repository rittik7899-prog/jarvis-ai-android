package com.jarvisai.assistant.data.local.db

import androidx.room.Database
import androidx.room.RoomDatabase
import com.jarvisai.assistant.data.local.db.dao.AutomationDao
import com.jarvisai.assistant.data.local.db.dao.ConversationDao
import com.jarvisai.assistant.data.local.db.dao.MemoryDao
import com.jarvisai.assistant.data.local.db.dao.PersonalityDao
import com.jarvisai.assistant.data.local.db.dao.ProviderDao
import com.jarvisai.assistant.data.local.db.entity.ChatMessageEntity
import com.jarvisai.assistant.data.local.db.entity.ConversationEntity
import com.jarvisai.assistant.data.local.db.entity.MemoryEntryEntity
import com.jarvisai.assistant.data.local.db.entity.NotificationLogEntity
import com.jarvisai.assistant.data.local.db.entity.PersonalityProfileEntity
import com.jarvisai.assistant.data.local.db.entity.ProviderConfigEntity
import com.jarvisai.assistant.data.local.db.entity.ReminderEntity
import com.jarvisai.assistant.data.local.db.entity.RoutineEntity

@Database(
    entities = [
        ProviderConfigEntity::class,
        ConversationEntity::class,
        ChatMessageEntity::class,
        PersonalityProfileEntity::class,
        MemoryEntryEntity::class,
        ReminderEntity::class,
        RoutineEntity::class,
        NotificationLogEntity::class
    ],
    version = 1,
    exportSchema = true
)
abstract class JarvisDatabase : RoomDatabase() {
    abstract fun providerDao(): ProviderDao
    abstract fun conversationDao(): ConversationDao
    abstract fun personalityDao(): PersonalityDao
    abstract fun memoryDao(): MemoryDao
    abstract fun automationDao(): AutomationDao
}
