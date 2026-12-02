package com.privatetube.app.data.extractor

import com.privatetube.app.domain.model.ChannelDetails
import com.privatetube.app.domain.model.ExtractorResult
import com.privatetube.app.domain.model.PlaylistDetails
import com.privatetube.app.domain.model.SearchResultItem
import com.privatetube.app.domain.model.VideoDetails
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap

class YouTubeRepository(
    private val dataSource: YouTubeDataSource = NewPipeYouTubeDataSource(),
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val clockMs: () -> Long = { System.currentTimeMillis() }
) {
    private data class CachedVideo(val details: VideoDetails, val timestampMs: Long)

    private val streamCache = ConcurrentHashMap<String, CachedVideo>()

    suspend fun search(query: String): ExtractorResult<List<SearchResultItem>> =
        runSafe { dataSource.search(query.trim()) }

    suspend fun getVideoDetails(
        url: String,
        forceRefresh: Boolean = false
    ): ExtractorResult<VideoDetails> {
        if (!forceRefresh) {
            val cached = streamCache[url]
            if (cached != null && (clockMs() - cached.timestampMs) < CACHE_TTL_MS) {
                return ExtractorResult.Success(cached.details)
            }
        } else {
            streamCache.remove(url)
        }

        return runSafe {
            val fresh = dataSource.getStreamDetails(url)
            streamCache[url] = CachedVideo(fresh, clockMs())
            fresh
        }
    }

    fun invalidateStreamCache(url: String) {
        streamCache.remove(url)
    }

    suspend fun getChannelDetails(url: String): ExtractorResult<ChannelDetails> =
        runSafe { dataSource.getChannelDetails(url) }

    suspend fun getPlaylistDetails(url: String): ExtractorResult<PlaylistDetails> =
        runSafe { dataSource.getPlaylistDetails(url) }

    private suspend fun <T> runSafe(block: () -> T): ExtractorResult<T> =
        withContext(ioDispatcher) {
            try {
                ExtractorResult.Success(block())
            } catch (t: Throwable) {
                ExtractorResult.Error(ExtractorErrorMapper.map(t))
            }
        }

    companion object {
        private const val CACHE_TTL_MS = 15L * 60L * 1000L
        val shared: YouTubeRepository by lazy { YouTubeRepository() }
    }
}
