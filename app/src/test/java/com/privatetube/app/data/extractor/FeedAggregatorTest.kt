package com.privatetube.app.data.extractor

import com.privatetube.app.domain.model.VideoSummary
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.atomic.AtomicInteger

class FeedAggregatorTest {

    private fun video(id: String, durationSec: Long) = VideoSummary(
        url = "https://yt/$id",
        title = "Title $id",
        uploaderName = "Ch",
        uploaderUrl = null,
        thumbnailUrl = null,
        durationSeconds = durationSec,
        viewCount = 100,
        isLive = false
    )

    @Test
    fun respectsMaxConcurrencyAndFiltersShorts() = runTest {
        val active = AtomicInteger(0)
        val peak = AtomicInteger(0)

        val aggregator = FeedAggregator(
            fetchChannelVideos = { ch ->
                val cur = active.incrementAndGet()
                peak.accumulateAndGet(cur, Math::max)
                delay(20)
                active.decrementAndGet()
                listOf(video("${ch}_short", 45), video("${ch}_long", 420))
            },
            fetchTrendingVideos = { emptyList() },
            maxConcurrency = 4
        )

        val channels = (1..10).map { "ch$it" }
        val filtered = aggregator.loadSubscriptionsFeed(channels, hideShorts = true)
        assertTrue("Concurrency exceeded 4: ${peak.get()}", peak.get() <= 4)
        assertEquals(10, filtered.size)
        assertTrue(filtered.all { it.durationSeconds > 60 })

        val unfiltered = aggregator.loadSubscriptionsFeed(channels, hideShorts = false)
        assertEquals(20, unfiltered.size)
    }
}
