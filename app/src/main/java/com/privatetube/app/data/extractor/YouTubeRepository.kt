package com.privatetube.app.data.extractor

import com.privatetube.app.domain.model.ChannelDetails
import com.privatetube.app.domain.model.ExtractorResult
import com.privatetube.app.domain.model.PlaylistDetails
import com.privatetube.app.domain.model.SearchResultItem
import com.privatetube.app.domain.model.VideoDetails
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class YouTubeRepository(
    private val dataSource: YouTubeDataSource = NewPipeYouTubeDataSource(),
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO
) {
    suspend fun search(query: String): ExtractorResult<List<SearchResultItem>> =
        runSafe { dataSource.search(query.trim()) }

    suspend fun getVideoDetails(url: String): ExtractorResult<VideoDetails> =
        runSafe { dataSource.getStreamDetails(url) }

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
}
