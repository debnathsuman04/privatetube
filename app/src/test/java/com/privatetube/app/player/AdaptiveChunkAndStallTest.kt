package com.privatetube.app.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AdaptiveChunkAndStallTest {

    @Test
    fun chunkSizeStartsAt1MbAndRampsTo8MbCeiling() {
        val mb = 1024L * 1024L
        assertEquals(1L * mb, AdaptiveChunkPlanner.chunkSizeForIndex(0))
        assertEquals(2L * mb, AdaptiveChunkPlanner.chunkSizeForIndex(1))
        assertEquals(4L * mb, AdaptiveChunkPlanner.chunkSizeForIndex(2))
        assertEquals(8L * mb, AdaptiveChunkPlanner.chunkSizeForIndex(3))
        assertEquals(8L * mb, AdaptiveChunkPlanner.chunkSizeForIndex(4))
        assertEquals(8L * mb, AdaptiveChunkPlanner.chunkSizeForIndex(10))
    }

    @Test
    fun stallTrackerTriggersExactlyOnceAfterThreeStallsIn60sWindow() {
        val tracker = StallDowngradeTracker(windowMs = 60_000L, threshold = 3)
        assertFalse(tracker.recordMidPlaybackBuffering(10_000L))
        assertFalse(tracker.recordMidPlaybackBuffering(25_000L))
        // 3rd stall within 60s triggers downgrade
        assertTrue(tracker.recordMidPlaybackBuffering(40_000L))
        // Immediately subsequent stall must NOT trigger another downgrade until 3 new stalls occur
        assertFalse(tracker.recordMidPlaybackBuffering(42_000L))
    }

    @Test
    fun stallTrackerExpiresOldStallsOutside60sWindow() {
        val tracker = StallDowngradeTracker(windowMs = 60_000L, threshold = 3)
        assertFalse(tracker.recordMidPlaybackBuffering(1_000L))
        assertFalse(tracker.recordMidPlaybackBuffering(20_000L))
        // 70_000L is > 60s after 1_000L, so 1_000L is pruned (remaining: 20_000L, 70_000L)
        assertFalse(tracker.recordMidPlaybackBuffering(70_000L))
        assertTrue(tracker.recordMidPlaybackBuffering(75_000L))
    }

    @Test
    fun nextLowerResolutionStepsDownCleanly() {
        assertEquals(720, StallDowngradeTracker.nextLowerResolution(1080, listOf(1080, 720, 480, 360)))
        assertEquals(480, StallDowngradeTracker.nextLowerResolution(720, listOf(1080, 720, 480, 360)))
        assertNull(StallDowngradeTracker.nextLowerResolution(360, listOf(1080, 720, 480, 360)))
    }
}
