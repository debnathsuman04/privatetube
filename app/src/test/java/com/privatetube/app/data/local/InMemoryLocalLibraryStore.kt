package com.privatetube.app.data.local

import com.privatetube.app.data.local.dao.PlaylistBundle
import com.privatetube.app.data.local.entity.HistoryEntity
import com.privatetube.app.data.local.entity.LocalPlaylistEntity
import com.privatetube.app.data.local.entity.PlaylistItemEntity
import com.privatetube.app.data.local.entity.SubscriptionEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map

class InMemoryLocalLibraryStore : LocalLibraryStore {
    private val subs = LinkedHashMap<String, SubscriptionEntity>()
    private val hist = LinkedHashMap<String, HistoryEntity>()
    private val playlists = LinkedHashMap<Long, LocalPlaylistEntity>()
    private val items = mutableListOf<PlaylistItemEntity>()
    private var nextPlaylistId = 1L
    private var nextRowId = 1L

    private val subsFlow = MutableStateFlow<List<SubscriptionEntity>>(emptyList())
    private val histFlow = MutableStateFlow<List<HistoryEntity>>(emptyList())
    private val plFlow = MutableStateFlow<List<LocalPlaylistEntity>>(emptyList())
    private val itemsFlow = MutableStateFlow<List<PlaylistItemEntity>>(emptyList())

    private fun emitAll() {
        subsFlow.value = subs.values.sortedByDescending { it.subscribedAtMs }
        histFlow.value = hist.values.sortedByDescending { it.watchedAtMs }
        plFlow.value = playlists.values.sortedByDescending { it.updatedAtMs }
        itemsFlow.value = items.toList()
    }

    override fun observeSubscriptions(): Flow<List<SubscriptionEntity>> = subsFlow
    override fun observeHistory(): Flow<List<HistoryEntity>> = histFlow
    override fun observePlaylists(): Flow<List<LocalPlaylistEntity>> = plFlow
    override fun observePlaylistItems(playlistId: Long): Flow<List<PlaylistItemEntity>> =
        itemsFlow.map { list -> list.filter { it.playlistId == playlistId }.sortedBy { it.positionIndex } }

    override suspend fun getSubscriptionsOnce() = subs.values.sortedByDescending { it.subscribedAtMs }
    override suspend fun getHistoryOnce() = hist.values.sortedByDescending { it.watchedAtMs }
    override suspend fun getPlaylistsWithItemsOnce() = playlists.values.map { pl ->
        PlaylistBundle(pl, items.filter { it.playlistId == pl.id }.sortedBy { it.positionIndex })
    }

    override suspend fun upsertSubscription(entity: SubscriptionEntity) {
        subs[entity.channelUrl] = entity
        emitAll()
    }

    override suspend fun removeSubscription(channelUrl: String) {
        subs.remove(channelUrl)
        emitAll()
    }

    override suspend fun recordHistory(entity: HistoryEntity) {
        hist[entity.videoUrl] = entity
        emitAll()
    }

    override suspend fun updateWatchPosition(videoUrl: String, positionMs: Long, watchedAtMs: Long) {
        hist[videoUrl]?.let { existing ->
            hist[videoUrl] = existing.copy(lastPositionMs = positionMs, watchedAtMs = watchedAtMs)
            emitAll()
        }
    }

    override suspend fun getHistoryItem(videoUrl: String) = hist[videoUrl]

    override suspend fun deleteHistoryItem(videoUrl: String) {
        hist.remove(videoUrl)
        emitAll()
    }

    override suspend fun clearHistory() {
        hist.clear()
        emitAll()
    }

    override suspend fun createPlaylist(name: String): Long {
        val id = nextPlaylistId++
        val now = System.currentTimeMillis()
        playlists[id] = LocalPlaylistEntity(id = id, name = name, createdAtMs = now, updatedAtMs = now)
        emitAll()
        return id
    }

    override suspend fun deletePlaylist(playlistId: Long) {
        playlists.remove(playlistId)
        items.removeAll { it.playlistId == playlistId }
        emitAll()
    }

    override suspend fun addVideoToPlaylist(playlistId: Long, item: PlaylistItemEntity) {
        items.removeAll { it.playlistId == playlistId && it.videoUrl == item.videoUrl }
        val maxPos = items.filter { it.playlistId == playlistId }.maxOfOrNull { it.positionIndex } ?: -1
        items.add(item.copy(rowId = nextRowId++, playlistId = playlistId, positionIndex = maxPos + 1))
        emitAll()
    }

    override suspend fun removeVideoFromPlaylist(playlistId: Long, videoUrl: String) {
        items.removeAll { it.playlistId == playlistId && it.videoUrl == videoUrl }
        emitAll()
    }

    override suspend fun replaceSubscriptions(subscriptions: List<SubscriptionEntity>) {
        subs.clear()
        subscriptions.forEach { subs[it.channelUrl] = it }
        emitAll()
    }

    override suspend fun replaceFullLibrary(
        subscriptions: List<SubscriptionEntity>,
        history: List<HistoryEntity>,
        playlists: List<PlaylistBundle>
    ) {
        subs.clear()
        hist.clear()
        this.playlists.clear()
        items.clear()
        subscriptions.forEach { subs[it.channelUrl] = it }
        history.forEach { hist[it.videoUrl] = it }
        for (bundle in playlists) {
            val newId = nextPlaylistId++
            this.playlists[newId] = bundle.playlist.copy(id = newId)
            bundle.items.forEachIndexed { idx, item ->
                items.add(item.copy(rowId = nextRowId++, playlistId = newId, positionIndex = idx))
            }
        }
        emitAll()
    }
}
