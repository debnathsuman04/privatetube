package com.privatetube.app.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "downloads",
    indices = [Index(value = ["createdAtMs"], orders = [Index.Order.DESC])]
)
data class DownloadEntity(
    @PrimaryKey val downloadId: String,
    val videoUrl: String,
    val title: String,
    val uploaderName: String,
    val thumbnailUrl: String? = null,
    val mediaType: String, // "VIDEO" or "AUDIO"
    val fileUri: String? = null,
    val fileName: String,
    val mimeType: String,
    val status: String, // "QUEUED", "RUNNING", "COMPLETED", "FAILED", "CANCELLED"
    val progressPercent: Int = 0,
    val qualityLabel: String = "",
    val errorMessage: String? = null,
    val createdAtMs: Long = System.currentTimeMillis()
)
