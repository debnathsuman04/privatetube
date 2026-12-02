package com.privatetube.app.player

import com.privatetube.app.data.extractor.YouTubeDataSource
import com.privatetube.app.data.extractor.YouTubeRepository
import com.privatetube.app.domain.model.AudioStreamOption
import com.privatetube.app.domain.model.ChannelDetails
import com.privatetube.app.domain.model.MediaStreamType
import com.privatetube.app.domain.model.PlaylistDetails
import com.privatetube.app.domain.model.SearchResultItem
import com.privatetube.app.domain.model.VideoDetails
import com.privatetube.app.domain.model.VideoStreamOption
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class StreamRecoveryControllerTest {

    private fun makeDetails(url: String, extractionGeneration: Int) = VideoDetails(
        url = url,
        title = "Video $extractionGeneration",
        uploaderName = "Uploader",
        uploaderUrl = null,
        uploaderAvatarUrl = null,
        thumbnailUrl = null,
        durationSeconds = 600,
        viewCount = 5000,
        streamType = MediaStreamType.VIDEO,
        description = "",
        videoOnlyStreams = listOf(
            VideoStreamOption(
                url = "https://googlevideo.com/video?gen=$extractionGeneration",
                resolution = "1080p",
                height = 1080,
                fps = 30,
                mimeType = "video/mp4",
                codec = "avc1",
                isVideoOnly = true
            )
        ),
        progressiveStreams = emptyList(),
        audioStreams = listOf(
            AudioStreamOption(
                url = "https://googlevideo.com/audio?gen=$extractionGeneration",
                bitrateKbps = 128,
                mimeType = "audio/mp4",
                codec = "mp4a"
            )
        ),
        hlsUrl = null,
        dashUrl = null,
        relatedItems = emptyList()
    )

    private class CountingFakeDataSource(
        private val builder: (String, Int) -> VideoDetails
    ) : YouTubeDataSource {
        var streamExtractCalls = 0
            private set

        override fun search(query: String): List<SearchResultItem> = emptyList()
        override fun getStreamDetails(url: String): VideoDetails {
            streamExtractCalls++
            return builder(url, streamExtractCalls)
        }
        override fun getChannelDetails(url: String) = ChannelDetails(url, "", null, 0, emptyList())
        override fun getPlaylistDetails(url: String) = PlaylistDetails(url, "", null, null, emptyList())
    }

    @Test
    fun recoversBothVideoAndAudioFromSingleFreshExtractionAtSavedPosition() = runTest {
        val dataSource = CountingFakeDataSource(::makeDetails)
        val repo = YouTubeRepository(dataSource, UnconfinedTestDispatcher(testScheduler))
        val controller = StreamRecoveryController(repo)
        val url = "https://www.youtube.com/watch?v=pair123"

        // Initial load (generation 1, now cached)
        repo.getVideoDetails(url)
        assertEquals(1, dataSource.streamExtractCalls)

        // Simulate 403 -> recovery must bypass cache and rebuild BOTH tracks from generation 2
        val outcome = controller.recover(
            videoUrl = url,
            savedPositionMs = 42_500L,
            maxHeight = 1080,
            mode = PlaybackMode.VIDEO,
            isAutoRetry = true
        )

        assertTrue(outcome is RecoveryOutcome.Recovered)
        val recovered = outcome as RecoveryOutcome.Recovered
        assertEquals(2, dataSource.streamExtractCalls)
        assertEquals(42_500L, recovered.resumePositionMs)
        assertTrue(recovered.resolvedStream is ResolvedStream.AdaptivePair)
        val pair = recovered.resolvedStream as ResolvedStream.AdaptivePair
        assertEquals("https://googlevideo.com/video?gen=2", pair.video.url)
        assertEquals("https://googlevideo.com/audio?gen=2", pair.audio.url)
    }

    @Test
    fun capsAutoRetriesAtTwoAndAllowsManualRetryReset() = runTest {
        val dataSource = CountingFakeDataSource(::makeDetails)
        val repo = YouTubeRepository(dataSource, UnconfinedTestDispatcher(testScheduler))
        val controller = StreamRecoveryController(repo)
        val url = "https://www.youtube.com/watch?v=retry403"

        // 1st automatic 403 recovery
        val r1 = controller.recover(url, 10_000L, 1080, PlaybackMode.VIDEO, isAutoRetry = true)
        assertTrue(r1 is RecoveryOutcome.Recovered)
        assertEquals(1, dataSource.streamExtractCalls)

        // 2nd automatic 403 recovery
        val r2 = controller.recover(url, 10_000L, 1080, PlaybackMode.VIDEO, isAutoRetry = true)
        assertTrue(r2 is RecoveryOutcome.Recovered)
        assertEquals(2, dataSource.streamExtractCalls)

        // 3rd consecutive 403 -> must NOT call extractor again; must surface Exhausted state
        val r3 = controller.recover(url, 10_000L, 1080, PlaybackMode.VIDEO, isAutoRetry = true)
        assertTrue(r3 is RecoveryOutcome.Exhausted)
        assertEquals(2, dataSource.streamExtractCalls)
        assertEquals(StreamRecoveryController.EXHAUSTED_USER_MESSAGE, (r3 as RecoveryOutcome.Exhausted).userMessage)

        // Explicit manual Retry resets per-item counter and triggers fresh extraction (#3)
        val manual = controller.recover(url, 10_000L, 1080, PlaybackMode.VIDEO, isAutoRetry = false)
        assertTrue(manual is RecoveryOutcome.Recovered)
        assertEquals(3, dataSource.streamExtractCalls)
        assertEquals(0, controller.attemptsFor(url))
    }

    @Test
    fun retryCounterIsTrackedPerVideoNotGlobally() = runTest {
        val dataSource = CountingFakeDataSource(::makeDetails)
        val repo = YouTubeRepository(dataSource, UnconfinedTestDispatcher(testScheduler))
        val controller = StreamRecoveryController(repo)

        val videoA = "https://www.youtube.com/watch?v=A"
        val videoB = "https://www.youtube.com/watch?v=B"

        controller.recover(videoA, 0L, 1080, PlaybackMode.VIDEO, isAutoRetry = true)
        controller.recover(videoA, 0L, 1080, PlaybackMode.VIDEO, isAutoRetry = true)
        assertTrue(controller.recover(videoA, 0L, 1080, PlaybackMode.VIDEO, isAutoRetry = true) is RecoveryOutcome.Exhausted)

        // Switching to Video B still has its own fresh 2-retry budget
        assertTrue(controller.recover(videoB, 0L, 1080, PlaybackMode.VIDEO, isAutoRetry = true) is RecoveryOutcome.Recovered)
    }
}
