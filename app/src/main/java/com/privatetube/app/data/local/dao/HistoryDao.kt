package com.privatetube.app.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.privatetube.app.data.local.entity.HistoryEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface HistoryDao {
    @Query("SELECT * FROM history ORDER BY watchedAtMs DESC")
    fun observeAll(): Flow<List<HistoryEntity>>

    @Query("SELECT * FROM history ORDER BY watchedAtMs DESC")
    suspend fun getAllOnce(): List<HistoryEntity>

    @Query("SELECT * FROM history WHERE videoUrl = :videoUrl LIMIT 1")
    suspend fun getByUrl(videoUrl: String): HistoryEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: HistoryEntity)

    @Query("UPDATE history SET lastPositionMs = :positionMs, watchedAtMs = :watchedAtMs WHERE videoUrl = :videoUrl")
    suspend fun updatePosition(videoUrl: String, positionMs: Long, watchedAtMs: Long)

    @Query("DELETE FROM history WHERE videoUrl = :videoUrl")
    suspend fun deleteByUrl(videoUrl: String)

    @Query("DELETE FROM history")
    suspend fun clearAll()
}
