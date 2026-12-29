package com.jarvisai.assistant.data.local.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import com.jarvisai.assistant.data.local.db.entity.PersonalityProfileEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface PersonalityDao {

    @Query("SELECT * FROM personalities ORDER BY isActive DESC, isBuiltIn DESC, name ASC")
    fun observeAll(): Flow<List<PersonalityProfileEntity>>

    @Query("SELECT * FROM personalities ORDER BY isActive DESC, isBuiltIn DESC, name ASC")
    suspend fun getAll(): List<PersonalityProfileEntity>

    @Query("SELECT * FROM personalities WHERE isActive = 1 LIMIT 1")
    suspend fun getActive(): PersonalityProfileEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(profile: PersonalityProfileEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAllIgnore(profiles: List<PersonalityProfileEntity>)

    @Query("UPDATE personalities SET isActive = 0")
    suspend fun clearActive()

    @Query("UPDATE personalities SET isActive = 1 WHERE id = :id")
    suspend fun markActive(id: String)

    @Transaction
    suspend fun setActive(id: String) {
        clearActive()
        markActive(id)
    }

    @Query("DELETE FROM personalities WHERE id = :id AND isBuiltIn = 0")
    suspend fun deleteCustomById(id: String)
}
