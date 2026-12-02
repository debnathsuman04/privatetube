package com.privatetube.app.player

import com.privatetube.app.domain.model.AudioStreamOption
import com.privatetube.app.domain.model.MediaStreamType
import com.privatetube.app.domain.model.VideoDetails
import com.privatetube.app.domain.model.VideoStreamOption
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BitrateAndDataSaverTest {

    private val audioPool = listOf(
        AudioStreamOption("https://a/64", 64, "audio/webm", "opus"),
        AudioStreamOption("https://a/128", 128, "audio/mp4", "mp4a"),
        AudioStreamOption("https://a/256", 256, "audio/mp4", "mp4a")
    )

    @Test
    fun picksNearestAvailableBelowTargetAndFallbackToLowest() {
        // Target 192 -> closest <= 192 is 128
        assertEquals(128, StreamResolver.pickAudioForTarget(audioPool, targetBitrateKbps = 192)?.bitrateKbps)
        // Target 320 -> highest available <= 320 is 256
        assertEquals(256, StreamResolver.pickAudioForTarget(audioPool, targetBitrateKbps = 320)?.bitrateKbps)
        // Edge case: Target 48 (no stream <= 48) -> lowest available (64)
        assertEquals(64, StreamResolver.pickAudioForTarget(audioPool, targetBitrateKbps = 48)?.bitrateKbps)
        // Honest UI fallback label
        assertEquals("Target: 320 kbps · Using: 256 kbps", StreamResolver.formatBitrateLabel(320, 256, false))
    }

    @Test
    fun dataSaverCapsVideoAt480pAndForcesLowestAudio() {
        val details = VideoDetails(
            url = "https://yt/v",
            title = "V",
            uploaderName = "Ch",
            uploaderUrl = null,
            uploaderAvatarUrl = null,
            thumbnailUrl = null,
            durationSeconds = 300,
            viewCount = 1000,
            streamType = MediaStreamType.VIDEO,
            description = "",
            videoOnlyStreams = listOf(
                VideoStreamOption("https://v/480", "480p", 480, 30, "video/mp4", "avc1", true),
                VideoStreamOption("https://v/1080", "1080p", 1080, 30, "video/mp4", "avc1", true)
            ),
            progressiveStreams = emptyList(),
            audioStreams = audioPool,
            hlsUrl = null,
            dashUrl = null,
            relatedItems = emptyList()
        )

        val resolved = StreamResolver.resolve(
            details = details,
            maxHeight = 1080,
            mode = PlaybackMode.VIDEO,
            targetAudioBitrateKbps = 320,
            dataSaverEnabled = true
        )
        assertTrue(resolved is ResolvedStream.AdaptivePair)
        val pair = resolved as ResolvedStream.AdaptivePair
        assertEquals(480, pair.video.height)
        assertEquals(64, pair.audio.bitrateKbps)
    }
}
