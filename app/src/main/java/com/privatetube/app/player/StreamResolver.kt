package com.privatetube.app.player

import com.privatetube.app.domain.model.AudioStreamOption
import com.privatetube.app.domain.model.MediaStreamType
import com.privatetube.app.domain.model.VideoDetails
import com.privatetube.app.domain.model.VideoStreamOption

enum class PlaybackMode {
    VIDEO,
    AUDIO
}

sealed interface ResolvedStream {
    data class AdaptivePair(
        val video: VideoStreamOption,
        val audio: AudioStreamOption
    ) : ResolvedStream

    data class Progressive(val video: VideoStreamOption) : ResolvedStream
    data class AudioOnly(val audio: AudioStreamOption) : ResolvedStream
    data class Live(val url: String, val isHls: Boolean) : ResolvedStream
    data class Unavailable(val reason: String) : ResolvedStream
}

object StreamResolver {

    fun resolve(
        details: VideoDetails,
        maxHeight: Int = 1080,
        mode: PlaybackMode = PlaybackMode.VIDEO
    ): ResolvedStream {
        if (details.streamType == MediaStreamType.LIVE) {
            val hls = details.hlsUrl?.takeIf { it.isNotBlank() }
            if (hls != null) return ResolvedStream.Live(hls, isHls = true)
            val dash = details.dashUrl?.takeIf { it.isNotBlank() }
            if (dash != null) return ResolvedStream.Live(dash, isHls = false)
            return ResolvedStream.Unavailable("Live stream manifest URL is unavailable.")
        }

        val bestAudio = pickBestAudio(details.audioStreams)

        if (mode == PlaybackMode.AUDIO) {
            if (bestAudio != null) return ResolvedStream.AudioOnly(bestAudio)
            val prog = pickBestVideo(details.progressiveStreams, maxHeight)
            if (prog != null) return ResolvedStream.Progressive(prog)
            return ResolvedStream.Unavailable("No playable audio stream found.")
        }

        val bestAdaptiveVideo = pickBestVideo(details.videoOnlyStreams, maxHeight)
        if (bestAdaptiveVideo != null && bestAudio != null) {
            return ResolvedStream.AdaptivePair(bestAdaptiveVideo, bestAudio)
        }

        val bestProgressive = pickBestVideo(details.progressiveStreams, maxHeight)
        if (bestProgressive != null) {
            return ResolvedStream.Progressive(bestProgressive)
        }

        return ResolvedStream.Unavailable("No playable video stream found for this item.")
    }

    fun availableResolutions(details: VideoDetails): List<Int> {
        if (details.streamType == MediaStreamType.LIVE) return emptyList()
        return (details.videoOnlyStreams + details.progressiveStreams)
            .map { it.height }
            .filter { it > 0 }
            .distinct()
            .sortedDescending()
    }

    private fun pickBestVideo(
        streams: List<VideoStreamOption>,
        maxHeight: Int
    ): VideoStreamOption? {
        if (streams.isEmpty()) return null
        val withinCap = streams.filter { it.height in 1..maxHeight }
        val pool = withinCap.ifEmpty { streams }

        return pool.sortedWith(
            compareByDescending<VideoStreamOption> { it.height }
                .thenByDescending { codecPriority(it.codec, it.mimeType) }
                .thenByDescending { it.fps }
        ).firstOrNull()
    }

    private fun pickBestAudio(streams: List<AudioStreamOption>): AudioStreamOption? {
        if (streams.isEmpty()) return null
        return streams.sortedWith(
            compareByDescending<AudioStreamOption> { audioCodecPriority(it.codec, it.mimeType) }
                .thenByDescending { it.bitrateKbps }
        ).firstOrNull()
    }

    private fun codecPriority(codec: String?, mimeType: String): Int {
        val c = (codec ?: mimeType).lowercase()
        return when {
            c.contains("avc") || c.contains("h264") -> 3
            c.contains("vp9") || c.contains("vp09") || c.contains("webm") -> 2
            c.contains("av01") || c.contains("av1") -> 1
            else -> 2
        }
    }

    private fun audioCodecPriority(codec: String?, mimeType: String): Int {
        val c = (codec ?: mimeType).lowercase()
        return when {
            c.contains("mp4a") || c.contains("aac") || c.contains("m4a") -> 3
            c.contains("opus") || c.contains("webm") -> 2
            else -> 1
        }
    }
}
