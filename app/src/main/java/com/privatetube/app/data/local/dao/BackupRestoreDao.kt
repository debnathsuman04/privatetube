package com.privatetube.app.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import com.privatetube.app.data.local.entity.HistoryEntity
import com.privatetube.app.data.local.entity.LocalPlaylistEntity
import com.privatetube.app.data.local.entity.PlaylistItemEntity
import com.privatetube.app.data.local.entity.SubscriptionEntity

data class PlaylistBundle(
    val playlist: LocalPlaylistEntity,
    val items: List<PlaylistItemEntity>
)

@Dao
interface BackupRestoreDao {

    @Query("DELETE FROM subscriptions")
    suspend fun clearSubscriptions()

    @Query("DELETE FROM history")
    suspend fun clearHistory()

    @Query("DELETE FROM local_playlists")
    suspend fun clearPlaylists()

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSubscriptions(items: List<SubscriptionEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertHistory(items: List<HistoryEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPlaylist(playlist: LocalPlaylistEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPlaylistItems(items: List<PlaylistItemEntity>)

    @Transaction
    suspend fun replaceSubscriptions(subscriptions: List<SubscriptionEntity>) {
        clearSubscriptions()
        if (subscriptions.isNotEmpty()) {
            insertSubscriptions(subscriptions)
        }
    }

    @Transaction
    suspend fun replaceFullLibrary(
        subscriptions: List<SubscriptionEntity>,
        history: List<HistoryEntity>,
        playlists: List<PlaylistBundle>
    ) {
        clearSubscriptions()
        clearHistory()
        clearPlaylists()

        if (subscriptions.isNotEmpty()) {
            insertSubscriptions(subscriptions)
        }
        if (history.isNotEmpty()) {
            insertHistory(history)
        }
        for (bundle in playlists) {
            val newId = insertPlaylist(bundle.playlist.copy(id = 0L))
            if (bundle.items.isNotEmpty()) {
                val mappedItems = bundle.items.mapIndexed { idx, item ->
                    item.copy(rowId = 0L, playlistId = newId, positionIndex = idx)
                }
                insertPlaylistItems(mappedItems)
            }
        }
    }
}
