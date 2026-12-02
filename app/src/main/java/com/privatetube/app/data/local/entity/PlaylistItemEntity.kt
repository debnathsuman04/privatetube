package com.privatetube.app.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "playlist_items",
    foreignKeys = [
        ForeignKey(
            entity = LocalPlaylistEntity::class,
            parentColumns = ["id"],
            childColumns = ["playlistId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["playlistId"]),
        Index(value = ["playlistId", "videoUrl"], unique = true)
    ]
)
data class PlaylistItemEntity(
    @PrimaryKey(autoGenerate = true) val rowId: Long = 0L,
    val playlistId: Long,
    val videoUrl: String,
    val positionIndex: Int,
    val title: String,
    val uploaderName: String,
    val thumbnailUrl: String? = null,
    val durationSeconds: Long = 0L,
    val addedAtMs: Long = System.currentTimeMillis()
)
