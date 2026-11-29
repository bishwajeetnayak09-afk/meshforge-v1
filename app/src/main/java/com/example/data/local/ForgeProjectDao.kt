package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface ForgeProjectDao {
    @Query("SELECT * FROM forge_projects ORDER BY createdAtMillis DESC")
    fun observeAll(): Flow<List<ForgeProjectEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: ForgeProjectEntity): Long

    @Query("DELETE FROM forge_projects WHERE id = :id")
    suspend fun deleteById(id: Long)
}
