package com.privatetube.app.domain.model

enum class MediaStreamType {
    VIDEO,
    LIVE,
    AUDIO_STREAM,
    UNKNOWN
}

data class VideoStreamOption(
    val url: String,
    val resolution: String,
    val height: Int,
    val fps: Int,
    val mimeType: String,
    val codec: String?,
    val isVideoOnly: Boolean
)

data class AudioStreamOption(
    val url: String,
    val bitrateKbps: Int,
    val mimeType: String,
    val codec: String?
)

data class VideoSummary(
    val url: String,
    val title: String,
    val uploaderName: String,
    val uploaderUrl: String?,
    val thumbnailUrl: String?,
    val durationSeconds: Long,
    val viewCount: Long,
    val isLive: Boolean
)

sealed interface SearchResultItem {
    data class Video(val summary: VideoSummary) : SearchResultItem
    data class Channel(
        val url: String,
        val name: String,
        val thumbnailUrl: String?,
        val subscriberCount: Long
    ) : SearchResultItem

    data class Playlist(
        val url: String,
        val name: String,
        val uploaderName: String?,
        val thumbnailUrl: String?,
        val streamCount: Long
    ) : SearchResultItem
}

data class VideoDetails(
    val url: String,
    val title: String,
    val uploaderName: String,
    val uploaderUrl: String?,
    val uploaderAvatarUrl: String?,
    val thumbnailUrl: String?,
    val durationSeconds: Long,
    val viewCount: Long,
    val streamType: MediaStreamType,
    val description: String,
    val videoOnlyStreams: List<VideoStreamOption>,
    val progressiveStreams: List<VideoStreamOption>,
    val audioStreams: List<AudioStreamOption>,
    val hlsUrl: String?,
    val dashUrl: String?,
    val relatedItems: List<VideoSummary>
)

data class ChannelDetails(
    val url: String,
    val name: String,
    val avatarUrl: String?,
    val subscriberCount: Long,
    val videos: List<VideoSummary>
)

data class PlaylistDetails(
    val url: String,
    val name: String,
    val uploaderName: String?,
    val thumbnailUrl: String?,
    val videos: List<VideoSummary>
)

sealed class ExtractorError(val userMessage: String) {
    data class Network(val detail: String? = null) : ExtractorError(
        "Network error. Check your internet connection and try again."
    )

    data class BotCheck(val detail: String? = null) : ExtractorError(
        "YouTube requested a bot check ('Sign in to confirm you're not a bot'). Try toggling mobile data for a fresh IP or updating the app."
    )

    data class AgeRestricted(val detail: String? = null) : ExtractorError(
        "This video is age-restricted and cannot be played without signing in."
    )

    data class Unavailable(val detail: String? = null) : ExtractorError(
        "This video or channel is unavailable, private, or region-locked."
    )

    data class Unknown(val detail: String? = null) : ExtractorError(
        detail?.takeIf { it.isNotBlank() } ?: "Something went wrong while loading YouTube data."
    )
}

sealed interface ExtractorResult<out T> {
    data class Success<T>(val data: T) : ExtractorResult<T>
    data class Error(val error: ExtractorError) : ExtractorResult<Nothing>
}
