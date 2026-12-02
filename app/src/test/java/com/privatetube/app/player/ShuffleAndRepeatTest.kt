package com.privatetube.app.player

import com.privatetube.app.domain.model.VideoSummary
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class ShuffleAndRepeatTest {

    private fun track(id: Int) = VideoSummary(
        url = "https://www.youtube.com/watch?v=track_$id",
        title = "Ambient Track $id",
        uploaderName = "Nature Soundscapes",
        uploaderUrl = null,
        thumbnailUrl = null,
        durationSeconds = 300L,
        viewCount = 1000L,
        isLive = false
    )

    @Test
    fun cycleRepeatMode_transitionsOffAllOneOff() {
        val qm = PlaybackQueueManager()
        assertEquals(RepeatMode.OFF, qm.currentState().repeatMode)
        assertEquals(RepeatMode.ALL, qm.cycleRepeatMode().repeatMode)
        assertEquals(RepeatMode.ONE, qm.cycleRepeatMode().repeatMode)
        assertEquals(RepeatMode.OFF, qm.cycleRepeatMode().repeatMode)
    }

    @Test
    fun repeatAll_wrapsAroundAtQueueBoundaries() {
        val qm = PlaybackQueueManager()
        qm.playNow(track(1))
        qm.addToQueue(track(2))
        qm.addToQueue(track(3))

        qm.cycleRepeatMode() // RepeatMode.ALL
        qm.selectIndex(2)
        assertTrue(qm.currentState().hasNext)
        assertEquals(0, qm.skipNext().currentIndex)

        assertTrue(qm.currentState().hasPrevious)
        assertEquals(2, qm.skipPrevious().currentIndex)
    }

    @Test
    fun shuffleEnabled_picksDifferentTrackWhenMultipleItemsExist() {
        val qm = PlaybackQueueManager(random = Random(42))
        qm.playNow(track(1))
        qm.addToQueue(track(2))
        qm.addToQueue(track(3))

        assertFalse(qm.currentState().isShuffleEnabled)
        qm.toggleShuffle()
        assertTrue(qm.currentState().isShuffleEnabled)

        val before = qm.currentState().currentIndex
        val after = qm.skipNext().currentIndex
        assertNotEquals(before, after)
    }
}
