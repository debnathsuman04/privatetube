package com.privatetube.app.player

import com.privatetube.app.domain.model.VideoSummary
import org.junit.Assert.assertEquals
import org.junit.Test

class PlaybackQueueManagerTest {

    private fun item(id: String) = VideoSummary(
        url = "https://www.youtube.com/watch?v=$id",
        title = "Video $id",
        uploaderName = "Uploader",
        uploaderUrl = null,
        thumbnailUrl = null,
        durationSeconds = 120,
        viewCount = 100,
        isLive = false
    )

    @Test
    fun playbackModePersistsAcrossQueueSkips() {
        val manager = PlaybackQueueManager(initialMode = PlaybackMode.VIDEO)
        manager.playNow(item("1"))
        manager.addToQueue(item("2"))
        manager.addToQueue(item("3"))

        manager.setPlaybackMode(PlaybackMode.AUDIO)
        assertEquals(PlaybackMode.AUDIO, manager.currentState().playbackMode)

        val afterNext = manager.skipNext()
        assertEquals("Video 2", afterNext.currentItem?.title)
        assertEquals(PlaybackMode.AUDIO, afterNext.playbackMode)

        val afterPrev = manager.skipPrevious()
        assertEquals("Video 1", afterPrev.currentItem?.title)
        assertEquals(PlaybackMode.AUDIO, afterPrev.playbackMode)
    }
}
