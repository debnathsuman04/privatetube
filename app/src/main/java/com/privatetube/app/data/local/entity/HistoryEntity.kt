package com.privatetube.app.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "history",
    indices = [Index(value = ["watchedAtMs"], orders = [Index.Order.DESC])]
)
data class HistoryEntity(
    @PrimaryKey val videoUrl: String,
    val title: String,
    val uploaderName: String,
    val uploaderUrl: String? = null,
    val thumbnailUrl: String? = null,
    val durationSeconds: Long = 0L,
    val lastPositionMs: Long = 0L,
    val watchedAtMs: Long = System.currentTimeMillis()
)
