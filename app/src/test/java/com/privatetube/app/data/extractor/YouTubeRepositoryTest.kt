package com.privatetube.app.data.extractor

import com.privatetube.app.domain.model.ChannelDetails
import com.privatetube.app.domain.model.ExtractorError
import com.privatetube.app.domain.model.ExtractorResult
import com.privatetube.app.domain.model.MediaStreamType
import com.privatetube.app.domain.model.PlaylistDetails
import com.privatetube.app.domain.model.SearchResultItem
import com.privatetube.app.domain.model.VideoDetails
import com.privatetube.app.domain.model.VideoSummary
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.schabi.newpipe.extractor.exceptions.AgeRestrictedContentException
import org.schabi.newpipe.extractor.exceptions.ContentNotAvailableException
import org.schabi.newpipe.extractor.exceptions.ReCaptchaException
import java.io.IOException

@OptIn(ExperimentalCoroutinesApi::class)
class YouTubeRepositoryTest {

    private val sampleVideo = VideoSummary(
        url = "https://www.youtube.com/watch?v=abc123",
        title = "Sample Video",
        uploaderName = "Sample Channel",
        uploaderUrl = "https://www.youtube.com/channel/UC123",
        thumbnailUrl = "https://i.ytimg.com/vi/abc123/hqdefault.jpg",
        durationSeconds = 245,
        viewCount = 12000,
        isLive = false
    )

    private fun fakeDataSource(
        onSearch: (String) -> List<SearchResultItem> = { listOf(SearchResultItem.Video(sampleVideo)) },
        onStream: (String) -> VideoDetails = {
            VideoDetails(
                url = sampleVideo.url,
                title = sampleVideo.title,
                uploaderName = sampleVideo.uploaderName,
                uploaderUrl = sampleVideo.uploaderUrl,
                uploaderAvatarUrl = null,
                thumbnailUrl = sampleVideo.thumbnailUrl,
                durationSeconds = sampleVideo.durationSeconds,
                viewCount = sampleVideo.viewCount,
                streamType = MediaStreamType.VIDEO,
                description = "Test description",
                videoOnlyStreams = emptyList(),
                progressiveStreams = emptyList(),
                audioStreams = emptyList(),
                hlsUrl = null,
                dashUrl = null,
                relatedItems = listOf(sampleVideo)
            )
        }
    ): YouTubeDataSource = object : YouTubeDataSource {
        override fun search(query: String) = onSearch(query)
        override fun getStreamDetails(url: String) = onStream(url)
        override fun getChannelDetails(url: String) = ChannelDetails(
            url = url,
            name = "Sample Channel",
            avatarUrl = null,
            subscriberCount = 5000,
            videos = listOf(sampleVideo)
        )
        override fun getPlaylistDetails(url: String) = PlaylistDetails(
            url = url,
            name = "Sample Playlist",
            uploaderName = "Sample Channel",
            thumbnailUrl = null,
            videos = listOf(sampleVideo)
        )
    }

    @Test
    fun searchReturnsCleanDomainModels() = runTest {
        val repo = YouTubeRepository(fakeDataSource(), UnconfinedTestDispatcher(testScheduler))
        val result = repo.search("  kotlin  ")
        assertTrue(result is ExtractorResult.Success)
        val items = (result as ExtractorResult.Success).data
        assertEquals(1, items.size)
        assertEquals("Sample Video", (items.first() as SearchResultItem.Video).summary.title)
    }

    @Test
    fun mapsBotCheckError() = runTest {
        val repo = YouTubeRepository(
            fakeDataSource(onStream = { throw ContentNotAvailableException("Sign in to confirm you're not a bot") }),
            UnconfinedTestDispatcher(testScheduler)
        )
        val result = repo.getVideoDetails("https://www.youtube.com/watch?v=test")
        assertTrue(result is ExtractorResult.Error)
        assertTrue((result as ExtractorResult.Error).error is ExtractorError.BotCheck)
    }

    @Test
    fun mapsReCaptchaToBotCheckError() = runTest {
        val repo = YouTubeRepository(
            fakeDataSource(onSearch = { throw ReCaptchaException("429", "https://youtube.com") }),
            UnconfinedTestDispatcher(testScheduler)
        )
        val result = repo.search("test")
        assertTrue((result as ExtractorResult.Error).error is ExtractorError.BotCheck)
    }

    @Test
    fun mapsAgeRestrictedError() = runTest {
        val repo = YouTubeRepository(
            fakeDataSource(onStream = { throw AgeRestrictedContentException("Age restricted") }),
            UnconfinedTestDispatcher(testScheduler)
        )
        val result = repo.getVideoDetails("https://www.youtube.com/watch?v=age")
        assertTrue((result as ExtractorResult.Error).error is ExtractorError.AgeRestricted)
    }

    @Test
    fun mapsNetworkIOException() = runTest {
        val repo = YouTubeRepository(
            fakeDataSource(onSearch = { throw IOException("No route to host") }),
            UnconfinedTestDispatcher(testScheduler)
        )
        val result = repo.search("test")
        assertTrue((result as ExtractorResult.Error).error is ExtractorError.Network)
    }
}
