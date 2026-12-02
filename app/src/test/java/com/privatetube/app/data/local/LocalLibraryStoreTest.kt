package com.privatetube.app.data.local

import com.privatetube.app.data.backup.BackupRestoreManager
import com.privatetube.app.data.backup.BackupSerializer
import com.privatetube.app.data.backup.FullBackupData
import com.privatetube.app.data.local.dao.PlaylistBundle
import com.privatetube.app.data.local.entity.HistoryEntity
import com.privatetube.app.data.local.entity.LocalPlaylistEntity
import com.privatetube.app.data.local.entity.PlaylistItemEntity
import com.privatetube.app.data.local.entity.SubscriptionEntity
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LocalLibraryStoreTest {

    @Test
    fun historyUpsertDeduplicatesAndUpdatesPosition() = runTest {
        val store = InMemoryLocalLibraryStore()
        store.recordHistory(HistoryEntity("https://yt/v1", "Story 1", "Author", lastPositionMs = 10_000L, watchedAtMs = 100L))
        store.recordHistory(HistoryEntity("https://yt/v1", "Story 1", "Author", lastPositionMs = 45_000L, watchedAtMs = 200L))

        val list = store.getHistoryOnce()
        assertEquals(1, list.size)
        assertEquals(45_000L, list.first().lastPositionMs)
    }

    @Test
    fun playlistPreservesOrderAndCascadeDeletesItems() = runTest {
        val store = InMemoryLocalLibraryStore()
        val id = store.createPlaylist("Audio Dramas")
        store.addVideoToPlaylist(id, PlaylistItemEntity(playlistId = id, videoUrl = "https://yt/a", positionIndex = 0, title = "First", uploaderName = "Ch"))
        store.addVideoToPlaylist(id, PlaylistItemEntity(playlistId = id, videoUrl = "https://yt/b", positionIndex = 1, title = "Second", uploaderName = "Ch"))

        val before = store.getPlaylistsWithItemsOnce()
        assertEquals(listOf("First", "Second"), before.first().items.map { it.title })

        store.deletePlaylist(id)
        assertTrue(store.getPlaylistsWithItemsOnce().isEmpty())
    }

    @Test
    fun fullRestoreIsIdempotent() = runTest {
        val store = InMemoryLocalLibraryStore()
        val manager = BackupRestoreManager(store)
        val backup = FullBackupData(
            subscriptions = listOf(SubscriptionEntity("https://yt/c1", "Ch1")),
            history = listOf(HistoryEntity("https://yt/v1", "V1", "Ch1")),
            playlists = listOf(
                PlaylistBundle(
                    LocalPlaylistEntity(name = "P1"),
                    listOf(PlaylistItemEntity(playlistId = 0L, videoUrl = "https://yt/v1", positionIndex = 0, title = "V1", uploaderName = "Ch1"))
                )
            )
        )
        val json = BackupSerializer.exportFullBackup(backup)
        manager.restoreFullBackup(json)
        manager.restoreFullBackup(json)

        assertEquals(1, store.getSubscriptionsOnce().size)
        assertEquals(1, store.getHistoryOnce().size)
        assertEquals(1, store.getPlaylistsWithItemsOnce().size)
    }
}
