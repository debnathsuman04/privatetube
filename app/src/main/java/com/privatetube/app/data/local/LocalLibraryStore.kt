package com.privatetube.app.data.local

import android.content.Context
import com.privatetube.app.data.local.dao.PlaylistBundle
import com.privatetube.app.data.local.entity.HistoryEntity
import com.privatetube.app.data.local.entity.LocalPlaylistEntity
import com.privatetube.app.data.local.entity.PlaylistItemEntity
import com.privatetube.app.data.local.entity.SubscriptionEntity
import kotlinx.coroutines.flow.Flow

interface LocalLibraryStore {
    fun observeSubscriptions(): Flow<List<SubscriptionEntity>>
    fun observeHistory(): Flow<List<HistoryEntity>>
    fun observePlaylists(): Flow<List<LocalPlaylistEntity>>
    fun observePlaylistItems(playlistId: Long): Flow<List<PlaylistItemEntity>>

    suspend fun getSubscriptionsOnce(): List<SubscriptionEntity>
    suspend fun getHistoryOnce(): List<HistoryEntity>
    suspend fun getPlaylistsWithItemsOnce(): List<PlaylistBundle>

    suspend fun upsertSubscription(entity: SubscriptionEntity)
    suspend fun removeSubscription(channelUrl: String)

    suspend fun recordHistory(entity: HistoryEntity)
    suspend fun updateWatchPosition(videoUrl: String, positionMs: Long, watchedAtMs: Long)
    suspend fun getHistoryItem(videoUrl: String): HistoryEntity?
    suspend fun deleteHistoryItem(videoUrl: String)
    suspend fun clearHistory()

    suspend fun createPlaylist(name: String): Long
    suspend fun deletePlaylist(playlistId: Long)
    suspend fun addVideoToPlaylist(playlistId: Long, item: PlaylistItemEntity)
    suspend fun removeVideoFromPlaylist(playlistId: Long, videoUrl: String)

    suspend fun replaceSubscriptions(subscriptions: List<SubscriptionEntity>)
    suspend fun replaceFullLibrary(
        subscriptions: List<SubscriptionEntity>,
        history: List<HistoryEntity>,
        playlists: List<PlaylistBundle>
    )
}

class RoomLocalLibraryStore(private val db: PrivateTubeDatabase) : LocalLibraryStore {
    override fun observeSubscriptions() = db.subscriptionDao().observeAll()
    override fun observeHistory() = db.historyDao().observeAll()
    override fun observePlaylists() = db.playlistDao().observePlaylists()
    override fun observePlaylistItems(playlistId: Long) = db.playlistDao().observeItems(playlistId)

    override suspend fun getSubscriptionsOnce() = db.subscriptionDao().getAllOnce()
    override suspend fun getHistoryOnce() = db.historyDao().getAllOnce()

    override suspend fun getPlaylistsWithItemsOnce(): List<PlaylistBundle> {
        return db.playlistDao().getPlaylistsOnce().map { pl ->
            PlaylistBundle(pl, db.playlistDao().getItemsOnce(pl.id))
        }
    }

    override suspend fun upsertSubscription(entity: SubscriptionEntity) = db.subscriptionDao().upsert(entity)
    override suspend fun removeSubscription(channelUrl: String) = db.subscriptionDao().deleteByUrl(channelUrl)

    override suspend fun recordHistory(entity: HistoryEntity) = db.historyDao().upsert(entity)
    override suspend fun updateWatchPosition(videoUrl: String, positionMs: Long, watchedAtMs: Long) =
        db.historyDao().updatePosition(videoUrl, positionMs, watchedAtMs)

    override suspend fun getHistoryItem(videoUrl: String) = db.historyDao().getByUrl(videoUrl)
    override suspend fun deleteHistoryItem(videoUrl: String) = db.historyDao().deleteByUrl(videoUrl)
    override suspend fun clearHistory() = db.historyDao().clearAll()

    override suspend fun createPlaylist(name: String): Long {
        val now = System.currentTimeMillis()
        return db.playlistDao().insertPlaylist(
            LocalPlaylistEntity(name = name.trim(), createdAtMs = now, updatedAtMs = now)
        )
    }

    override suspend fun deletePlaylist(playlistId: Long) = db.playlistDao().deletePlaylist(playlistId)

    override suspend fun addVideoToPlaylist(playlistId: Long, item: PlaylistItemEntity) {
        val nextPos = db.playlistDao().getMaxPosition(playlistId) + 1
        db.playlistDao().insertItem(item.copy(playlistId = playlistId, positionIndex = nextPos))
    }

    override suspend fun removeVideoFromPlaylist(playlistId: Long, videoUrl: String) =
        db.playlistDao().removeItem(playlistId, videoUrl)

    override suspend fun replaceSubscriptions(subscriptions: List<SubscriptionEntity>) =
        db.backupRestoreDao().replaceSubscriptions(subscriptions)

    override suspend fun replaceFullLibrary(
        subscriptions: List<SubscriptionEntity>,
        history: List<HistoryEntity>,
        playlists: List<PlaylistBundle>
    ) = db.backupRestoreDao().replaceFullLibrary(subscriptions, history, playlists)

    companion object {
        @Volatile
        private var INSTANCE: RoomLocalLibraryStore? = null

        fun getInstance(context: Context): RoomLocalLibraryStore {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: RoomLocalLibraryStore(PrivateTubeDatabase.getInstance(context)).also {
                    INSTANCE = it
                }
            }
        }
    }
}
