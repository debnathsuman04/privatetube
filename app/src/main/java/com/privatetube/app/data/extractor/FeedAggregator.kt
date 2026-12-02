package com.privatetube.app.data.extractor

import android.content.Context
import android.net.ConnectivityManager
import com.privatetube.app.domain.model.ExtractorResult
import com.privatetube.app.domain.model.SearchResultItem
import com.privatetube.app.domain.model.VideoSummary
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit

object NetworkMeterHelper {
    fun isMetered(context: Context): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return false
        return cm.isActiveNetworkMetered
    }
}

class FeedAggregator(
    private val fetchChannelVideos: suspend (String) -> List<VideoSummary>,
    private val fetchTrendingVideos: suspend () -> List<VideoSummary>,
    private val maxConcurrency: Int = 4
) {
    private var cachedSubscriptionsFeed: List<VideoSummary>? = null
    private var cachedSubsTimestampMs: Long = 0L
    private var cachedTrending: List<VideoSummary>? = null
    private var cachedTrendingTimestampMs: Long = 0L

    suspend fun loadSubscriptionsFeed(
        channelUrls: List<String>,
        hideShorts: Boolean,
        forceRefresh: Boolean = false
    ): List<VideoSummary> {
        if (channelUrls.isEmpty()) return emptyList()
        val now = System.currentTimeMillis()
        val cached = cachedSubscriptionsFeed
        if (!forceRefresh && cached != null && (now - cachedSubsTimestampMs) < FEED_CACHE_TTL_MS) {
            return applyShortsFilter(cached, hideShorts)
        }

        val semaphore = Semaphore(maxConcurrency.coerceAtLeast(1))
        val all = coroutineScope {
            channelUrls.map { url ->
                async {
                    semaphore.withPermit {
                        runCatching { fetchChannelVideos(url) }.getOrDefault(emptyList())
                    }
                }
            }.awaitAll().flatten()
        }

        val deduped = all.distinctBy { it.url }
        cachedSubscriptionsFeed = deduped
        cachedSubsTimestampMs = now
        return applyShortsFilter(deduped, hideShorts)
    }

    suspend fun loadTrending(
        hideShorts: Boolean,
        forceRefresh: Boolean = false
    ): List<VideoSummary> {
        val now = System.currentTimeMillis()
        val cached = cachedTrending
        if (!forceRefresh && cached != null && (now - cachedTrendingTimestampMs) < FEED_CACHE_TTL_MS) {
            return applyShortsFilter(cached, hideShorts)
        }
        val fresh = runCatching { fetchTrendingVideos() }.getOrDefault(emptyList())
        if (fresh.isNotEmpty()) {
            cachedTrending = fresh
            cachedTrendingTimestampMs = now
        }
        return applyShortsFilter(fresh, hideShorts)
    }

    fun applyShortsFilter(items: List<VideoSummary>, hideShorts: Boolean): List<VideoSummary> {
        if (!hideShorts) return items
        return items.filter { item ->
            item.isLive || item.durationSeconds <= 0L || item.durationSeconds > SHORTS_MAX_SECONDS
        }
    }

    companion object {
        private const val FEED_CACHE_TTL_MS = 10L * 60L * 1000L
        private const val SHORTS_MAX_SECONDS = 60L

        val shared: FeedAggregator by lazy {
            FeedAggregator(
                fetchChannelVideos = { url ->
                    when (val res = YouTubeRepository.shared.getChannelDetails(url)) {
                        is ExtractorResult.Success -> res.data.videos.take(8)
                        is ExtractorResult.Error -> emptyList()
                    }
                },
                fetchTrendingVideos = {
                    when (val res = YouTubeRepository.shared.search("trending music documentary tech")) {
                        is ExtractorResult.Success -> res.data.filterIsInstance<SearchResultItem.Video>().map { it.summary }
                        is ExtractorResult.Error -> emptyList()
                    }
                }
            )
        }
    }
}
