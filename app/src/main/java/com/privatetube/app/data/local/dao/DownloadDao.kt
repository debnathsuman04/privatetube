package com.privatetube.app.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.privatetube.app.data.local.entity.DownloadEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface DownloadDao {
    @Query("SELECT * FROM downloads ORDER BY createdAtMs DESC")
    fun observeAll(): Flow<List<DownloadEntity>>

    @Query("SELECT * FROM downloads WHERE downloadId = :id LIMIT 1")
    suspend fun getById(id: String): DownloadEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: DownloadEntity)

    @Query("UPDATE downloads SET status = :status, progressPercent = :progress, fileUri = COALESCE(:fileUri, fileUri), errorMessage = :errorMessage WHERE downloadId = :id")
    suspend fun updateStatus(
        id: String,
        status: String,
        progress: Int,
        fileUri: String? = null,
        errorMessage: String? = null
    )

    @Query("DELETE FROM downloads WHERE downloadId = :id")
    suspend fun deleteById(id: String)
}
