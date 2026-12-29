package com.jarvisai.assistant.data.local.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import com.jarvisai.assistant.data.local.db.entity.ProviderConfigEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ProviderDao {

    @Query("SELECT * FROM providers ORDER BY isDefault DESC, updatedAtEpochMs DESC")
    fun observeAll(): Flow<List<ProviderConfigEntity>>

    @Query("SELECT * FROM providers ORDER BY isDefault DESC, updatedAtEpochMs DESC")
    suspend fun getAll(): List<ProviderConfigEntity>

    @Query("SELECT * FROM providers WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): ProviderConfigEntity?

    @Query("SELECT * FROM providers WHERE isDefault = 1 LIMIT 1")
    suspend fun getDefault(): ProviderConfigEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(provider: ProviderConfigEntity)

    @Query("UPDATE providers SET isDefault = 0")
    suspend fun clearDefault()

    @Query("UPDATE providers SET isDefault = 1, updatedAtEpochMs = :now WHERE id = :id")
    suspend fun markDefault(id: String, now: Long)

    @Transaction
    suspend fun setDefault(id: String, now: Long) {
        clearDefault()
        markDefault(id, now)
    }

    @Query("DELETE FROM providers WHERE id = :id")
    suspend fun deleteById(id: String)
}
