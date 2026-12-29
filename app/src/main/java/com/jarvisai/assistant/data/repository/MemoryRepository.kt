package com.jarvisai.assistant.data.repository

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import com.jarvisai.assistant.data.local.db.dao.MemoryDao
import com.jarvisai.assistant.data.local.db.entity.MemoryEntryEntity
import com.jarvisai.assistant.util.Constants
import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.util.UUID

@Serializable
data class ExportedMemoryEntry(
    val keyLabel: String,
    val content: String,
    val category: String,
    val updatedAtEpochMs: Long
)

class MemoryRepository(
    private val context: Context,
    private val memoryDao: MemoryDao
) {

    private val json = Json { prettyPrint = true }

    fun observeEntries(): Flow<List<MemoryEntryEntity>> = memoryDao.observeAll()

    suspend fun getAll(): List<MemoryEntryEntity> = memoryDao.getAll()

    suspend fun upsertEntry(
        existingId: String?,
        keyLabel: String,
        content: String,
        category: String
    ) {
        val now = System.currentTimeMillis()
        memoryDao.upsert(
            MemoryEntryEntity(
                id = existingId ?: UUID.randomUUID().toString(),
                keyLabel = keyLabel.trim(),
                content = content.trim(),
                category = category.trim().ifEmpty { "General" },
                createdAtEpochMs = now,
                updatedAtEpochMs = now
            )
        )
    }

    suspend fun deleteEntry(id: String) = memoryDao.deleteById(id)

    suspend fun clearAll() = memoryDao.clearAll()

    suspend fun shareMemoryJson(): Intent {
        val items = memoryDao.getAll().map {
            ExportedMemoryEntry(
                keyLabel = it.keyLabel,
                content = it.content,
                category = it.category,
                updatedAtEpochMs = it.updatedAtEpochMs
            )
        }
        val dir = File(context.cacheDir, Constants.EXPORTS_SUBDIR).apply { mkdirs() }
        val file = File(dir, "jarvis-ai-memory.json")
        file.writeText(json.encodeToString(items))
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        return Intent(Intent.ACTION_SEND).apply {
            type = "application/json"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "JARVIS AI Memory Export")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }
}
