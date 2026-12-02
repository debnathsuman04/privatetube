package com.privatetube.app.data.backup

import com.privatetube.app.data.local.InMemoryLocalLibraryStore
import com.privatetube.app.data.local.dao.PlaylistBundle
import com.privatetube.app.data.local.entity.HistoryEntity
import com.privatetube.app.data.local.entity.LocalPlaylistEntity
import com.privatetube.app.data.local.entity.PlaylistItemEntity
import com.privatetube.app.data.local.entity.SubscriptionEntity
import com.privatetube.app.player.PlaybackMode
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BackupSerializerTest {

    @Test
    fun newPipeSubscriptionsRoundTripAndFiltersNonYouTube() = runTest {
        val store = InMemoryLocalLibraryStore()
        val manager = BackupRestoreManager(store)

        val original = listOf(
            SubscriptionEntity("https://www.youtube.com/channel/UC1", "Channel One"),
            SubscriptionEntity("https://www.youtube.com/channel/UC2", "Channel Two")
        )
        val exported = BackupSerializer.exportNewPipeSubscriptions(original)

        store.replaceSubscriptions(emptyList())
        val res = manager.restoreNewPipeSubscriptions(exported)
        assertTrue(res is RestoreResult.NewPipeSuccess)
        assertEquals(2, (res as RestoreResult.NewPipeSuccess).importedCount)
        assertEquals(0, res.skippedNonYouTubeCount)
        assertEquals(setOf("Channel One", "Channel Two"), store.getSubscriptionsOnce().map { it.name }.toSet())

        val mixedJson = "{\"app_version\":\"0.29.3\",\"subscriptions\":[" +
            "{\"service_id\":0,\"url\":\"https://www.youtube.com/channel/UC9\",\"name\":\"YT Only\"}," +
            "{\"service_id\":1,\"url\":\"https://soundcloud.com/artist\",\"name\":\"SC Artist\"}," +
            "{\"service_id\":3,\"url\":\"https://peertube.tv/c/demo\",\"name\":\"PT Demo\"}" +
            "]}"
        val mixedRes = manager.restoreNewPipeSubscriptions(mixedJson)
        assertTrue(mixedRes is RestoreResult.NewPipeSuccess)
        assertEquals(1, (mixedRes as RestoreResult.NewPipeSuccess).importedCount)
        assertEquals(2, mixedRes.skippedNonYouTubeCount)
        assertEquals(listOf("YT Only"), store.getSubscriptionsOnce().map { it.name })
    }

    @Test
    fun newPipeRestoreIsScopedAndLeavesHistoryAndPlaylistsUntouched() = runTest {
        val store = InMemoryLocalLibraryStore()
        val manager = BackupRestoreManager(store)

        store.recordHistory(HistoryEntity("https://yt/v1", "Keep Me", "Uploader", lastPositionMs = 55_000L))
        val plId = store.createPlaylist("My Playlist")
        store.addVideoToPlaylist(plId, PlaylistItemEntity(playlistId = plId, videoUrl = "https://yt/v1", positionIndex = 0, title = "Keep Me", uploaderName = "Uploader"))

        val json = BackupSerializer.exportNewPipeSubscriptions(
            listOf(SubscriptionEntity("https://www.youtube.com/channel/UC7", "New Sub"))
        )
        val res = manager.restoreNewPipeSubscriptions(json)
        assertTrue(res is RestoreResult.NewPipeSuccess)

        assertEquals(1, store.getHistoryOnce().size)
        assertEquals(55_000L, store.getHistoryOnce().first().lastPositionMs)
        assertEquals(1, store.getPlaylistsWithItemsOnce().size)
        assertEquals("My Playlist", store.getPlaylistsWithItemsOnce().first().playlist.name)
    }

    @Test
    fun fullBackupRoundTripRestoresEverythingIdentically() = runTest {
        val store = InMemoryLocalLibraryStore()
        var restoredSettings: BackupSettings? = null
        val manager = BackupRestoreManager(store) { restoredSettings = it }

        val original = FullBackupData(
            schemaVersion = 1,
            exportedAtMs = 1796190000000L,
            settings = BackupSettings(PlaybackMode.AUDIO, 720, 1.5f),
            subscriptions = listOf(SubscriptionEntity("https://yt/c1", "Mir Afsar Ali", subscribedAtMs = 1000L)),
            history = listOf(HistoryEntity("https://yt/v1", "Datta", "Mir Afsar Ali", lastPositionMs = 123_456L, watchedAtMs = 2000L)),
            playlists = listOf(
                PlaylistBundle(
                    LocalPlaylistEntity(name = "Night Stories", createdAtMs = 3000L, updatedAtMs = 3000L),
                    listOf(
                        PlaylistItemEntity(playlistId = 0L, videoUrl = "https://yt/v1", positionIndex = 0, title = "Datta", uploaderName = "Mir Afsar Ali"),
                        PlaylistItemEntity(playlistId = 0L, videoUrl = "https://yt/v2", positionIndex = 1, title = "Devdas", uploaderName = "Mir Afsar Ali")
                    )
                )
            )
        )

        val json = BackupSerializer.exportFullBackup(original)
        val res = manager.restoreFullBackup(json)
        assertTrue(res is RestoreResult.FullSuccess)
        assertEquals(BackupSettings(PlaybackMode.AUDIO, 720, 1.5f), restoredSettings)
        assertEquals("Mir Afsar Ali", store.getSubscriptionsOnce().first().name)
        assertEquals(123_456L, store.getHistoryOnce().first().lastPositionMs)
        assertEquals(listOf("Datta", "Devdas"), store.getPlaylistsWithItemsOnce().first().items.map { it.title })
    }

    @Test
    fun corruptBackupNeverWipesExistingData() = runTest {
        val store = InMemoryLocalLibraryStore()
        val manager = BackupRestoreManager(store)

        store.upsertSubscription(SubscriptionEntity("https://yt/keep", "Safe Channel"))
        store.recordHistory(HistoryEntity("https://yt/vkeep", "Safe Video", "Safe Channel"))

        val corruptRes = manager.restoreFullBackup("{ this is not valid json !!!")
        assertTrue(corruptRes is RestoreResult.Invalid)
        assertEquals(1, store.getSubscriptionsOnce().size)
        assertEquals("Safe Channel", store.getSubscriptionsOnce().first().name)
        assertEquals(1, store.getHistoryOnce().size)

        val wrongSchemaRes = manager.restoreNewPipeSubscriptions("{\"hello\": \"world\"}")
        assertTrue(wrongSchemaRes is RestoreResult.Invalid)
        assertEquals(1, store.getSubscriptionsOnce().size)
    }
}
