package com.privatetube.app.player

import com.privatetube.app.domain.model.AudioStreamOption
import com.privatetube.app.domain.model.MediaStreamType
import com.privatetube.app.domain.model.VideoDetails
import com.privatetube.app.domain.model.VideoStreamOption
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class StreamResolverTest {

    private fun baseDetails(
        streamType: MediaStreamType = MediaStreamType.VIDEO,
        videoOnly: List<VideoStreamOption> = emptyList(),
        progressive: List<VideoStreamOption> = emptyList(),
        audio: List<AudioStreamOption> = emptyList(),
        hlsUrl: String? = null
    ) = VideoDetails(
        url = "https://www.youtube.com/watch?v=test",
        title = "Test",
        uploaderName = "Channel",
        uploaderUrl = null,
        uploaderAvatarUrl = null,
        thumbnailUrl = null,
        durationSeconds = 300,
        viewCount = 1000,
        streamType = streamType,
        description = "",
        videoOnlyStreams = videoOnly,
        progressiveStreams = progressive,
        audioStreams = audio,
        hlsUrl = hlsUrl,
        dashUrl = null,
        relatedItems = emptyList()
    )

    @Test
    fun prefersH264OverAv1WithinMaxResolution() {
        val av1 = VideoStreamOption("https://v/av1", "1080p", 1080, 60, "video/mp4", "av01.0.08M.08", true)
        val h264 = VideoStreamOption("https://v/h264", "1080p", 1080, 30, "video/mp4", "avc1.640028", true)
        val tooHigh = VideoStreamOption("https://v/4k", "2160p", 2160, 60, "video/webm", "vp9", true)
        val audio = AudioStreamOption("https://a/m4a", 128, "audio/mp4", "mp4a.40.2")

        val resolved = StreamResolver.resolve(
            baseDetails(videoOnly = listOf(av1, h264, tooHigh), audio = listOf(audio)),
            maxHeight = 1080,
            mode = PlaybackMode.VIDEO
        )

        assertTrue(resolved is ResolvedStream.AdaptivePair)
        assertEquals("https://v/h264", (resolved as ResolvedStream.AdaptivePair).video.url)
    }

    @Test
    fun fallsBackToProgressive360pWhenNoAdaptivePair() {
        val prog = VideoStreamOption("https://v/360", "360p", 360, 30, "video/mp4", "avc1", false)
        val resolved = StreamResolver.resolve(
            baseDetails(progressive = listOf(prog)),
            maxHeight = 1080,
            mode = PlaybackMode.VIDEO
        )
        assertTrue(resolved is ResolvedStream.Progressive)
        assertEquals("https://v/360", (resolved as ResolvedStream.Progressive).video.url)
    }

    @Test
    fun selectsAudioOnlyInAudioMode() {
        val v = VideoStreamOption("https://v/1080", "1080p", 1080, 30, "video/mp4", "avc1", true)
        val aLow = AudioStreamOption("https://a/64", 64, "audio/mp4", "mp4a")
        val aHigh = AudioStreamOption("https://a/128", 128, "audio/mp4", "mp4a")

        val resolved = StreamResolver.resolve(
            baseDetails(videoOnly = listOf(v), audio = listOf(aLow, aHigh)),
            mode = PlaybackMode.AUDIO
        )
        assertTrue(resolved is ResolvedStream.AudioOnly)
        assertEquals("https://a/128", (resolved as ResolvedStream.AudioOnly).audio.url)
    }

    @Test
    fun playsLiveStreamDirectlyViaHls() {
        val resolved = StreamResolver.resolve(
            baseDetails(streamType = MediaStreamType.LIVE, hlsUrl = "https://live/manifest.m3u8"),
            mode = PlaybackMode.AUDIO
        )
        assertTrue(resolved is ResolvedStream.Live)
        assertEquals("https://live/manifest.m3u8", (resolved as ResolvedStream.Live).url)
    }
}
