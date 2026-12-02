package com.privatetube.app.data.extractor

import com.privatetube.app.domain.model.AudioStreamOption
import com.privatetube.app.domain.model.ChannelDetails
import com.privatetube.app.domain.model.MediaStreamType
import com.privatetube.app.domain.model.PlaylistDetails
import com.privatetube.app.domain.model.SearchResultItem
import com.privatetube.app.domain.model.VideoDetails
import com.privatetube.app.domain.model.VideoStreamOption
import com.privatetube.app.domain.model.VideoSummary
import org.schabi.newpipe.extractor.InfoItem
import org.schabi.newpipe.extractor.ServiceList
import org.schabi.newpipe.extractor.channel.ChannelInfo
import org.schabi.newpipe.extractor.channel.ChannelInfoItem
import org.schabi.newpipe.extractor.channel.tabs.ChannelTabInfo
import org.schabi.newpipe.extractor.channel.tabs.ChannelTabs
import org.schabi.newpipe.extractor.playlist.PlaylistInfo
import org.schabi.newpipe.extractor.playlist.PlaylistInfoItem
import org.schabi.newpipe.extractor.search.SearchInfo
import org.schabi.newpipe.extractor.stream.AudioStream
import org.schabi.newpipe.extractor.stream.Description
import org.schabi.newpipe.extractor.stream.StreamInfo
import org.schabi.newpipe.extractor.stream.StreamInfoItem
import org.schabi.newpipe.extractor.stream.StreamType
import org.schabi.newpipe.extractor.stream.VideoStream

interface YouTubeDataSource {
    fun search(query: String): List<SearchResultItem>
    fun getStreamDetails(url: String): VideoDetails
    fun getChannelDetails(url: String): ChannelDetails
    fun getPlaylistDetails(url: String): PlaylistDetails
}

class NewPipeYouTubeDataSource : YouTubeDataSource {

    override fun search(query: String): List<SearchResultItem> {
        ExtractorInitializer.ensureInitialized()
        val service = ServiceList.YouTube
        val handler = service.searchQHFactory.fromQuery(query)
        val searchInfo = SearchInfo.getInfo(service, handler)
        return searchInfo.relatedItems.mapNotNull { mapInfoItem(it) }
    }

    override fun getStreamDetails(url: String): VideoDetails {
        ExtractorInitializer.ensureInitialized()
        val info = StreamInfo.getInfo(ServiceList.YouTube, url)

        val videoOnly = info.videoOnlyStreams.mapNotNull { it.toDomain(isVideoOnly = true) }
        val progressive = info.videoStreams.mapNotNull { it.toDomain(isVideoOnly = false) }
        val audio = info.audioStreams.mapNotNull { it.toDomain() }
        val related = info.relatedItems
            .filterIsInstance<StreamInfoItem>()
            .map { it.toSummary() }

        return VideoDetails(
            url = info.url,
            title = info.name.orEmpty(),
            uploaderName = info.uploaderName.orEmpty(),
            uploaderUrl = info.uploaderUrl,
            uploaderAvatarUrl = info.uploaderAvatars.lastOrNull()?.url,
            thumbnailUrl = info.thumbnails.lastOrNull()?.url,
            durationSeconds = info.duration,
            viewCount = info.viewCount,
            streamType = mapStreamType(info.streamType),
            description = extractDescriptionText(info.description),
            videoOnlyStreams = videoOnly,
            progressiveStreams = progressive,
            audioStreams = audio,
            hlsUrl = info.hlsUrl?.takeIf { it.isNotBlank() },
            dashUrl = info.dashMpdUrl?.takeIf { it.isNotBlank() },
            relatedItems = related
        )
    }

    override fun getChannelDetails(url: String): ChannelDetails {
        ExtractorInitializer.ensureInitialized()
        val service = ServiceList.YouTube
        val channelInfo = ChannelInfo.getInfo(service, url)
        val videosTab = channelInfo.tabs.firstOrNull { tab ->
            tab.contentFilters.contains(ChannelTabs.VIDEOS)
        } ?: channelInfo.tabs.firstOrNull()

        val videos = if (videosTab != null) {
            val tabInfo = ChannelTabInfo.getInfo(service, videosTab)
            tabInfo.relatedItems.filterIsInstance<StreamInfoItem>().map { it.toSummary() }
        } else {
            emptyList()
        }

        return ChannelDetails(
            url = channelInfo.url,
            name = channelInfo.name.orEmpty(),
            avatarUrl = channelInfo.avatars.lastOrNull()?.url,
            subscriberCount = channelInfo.subscriberCount,
            videos = videos
        )
    }

    override fun getPlaylistDetails(url: String): PlaylistDetails {
        ExtractorInitializer.ensureInitialized()
        val info = PlaylistInfo.getInfo(ServiceList.YouTube, url)
        val videos = info.relatedItems.map { it.toSummary() }

        return PlaylistDetails(
            url = info.url,
            name = info.name.orEmpty(),
            uploaderName = info.uploaderName,
            thumbnailUrl = info.thumbnails.lastOrNull()?.url,
            videos = videos
        )
    }

    private fun mapInfoItem(item: InfoItem): SearchResultItem? = when (item) {
        is StreamInfoItem -> SearchResultItem.Video(item.toSummary())
        is ChannelInfoItem -> SearchResultItem.Channel(
            url = item.url,
            name = item.name.orEmpty(),
            thumbnailUrl = item.thumbnails.lastOrNull()?.url,
            subscriberCount = item.subscriberCount
        )
        is PlaylistInfoItem -> SearchResultItem.Playlist(
            url = item.url,
            name = item.name.orEmpty(),
            uploaderName = item.uploaderName,
            thumbnailUrl = item.thumbnails.lastOrNull()?.url,
            streamCount = item.streamCount
        )
        else -> null
    }

    private fun StreamInfoItem.toSummary(): VideoSummary = VideoSummary(
        url = url,
        title = name.orEmpty(),
        uploaderName = uploaderName.orEmpty(),
        uploaderUrl = uploaderUrl,
        thumbnailUrl = thumbnails.lastOrNull()?.url,
        durationSeconds = duration,
        viewCount = viewCount,
        isLive = streamType == StreamType.LIVE_STREAM || streamType == StreamType.AUDIO_LIVE_STREAM
    )

    private fun VideoStream.toDomain(isVideoOnly: Boolean): VideoStreamOption? {
        val streamUrl = content?.takeIf { it.isNotBlank() } ?: return null
        val parsedHeight = resolution.filter { it.isDigit() }.toIntOrNull() ?: height
        return VideoStreamOption(
            url = streamUrl,
            resolution = resolution.ifBlank { "${parsedHeight}p" },
            height = parsedHeight,
            fps = fps,
            mimeType = format?.mimeType ?: "video/mp4",
            codec = codec,
            isVideoOnly = isVideoOnly
        )
    }

    private fun AudioStream.toDomain(): AudioStreamOption? {
        val streamUrl = content?.takeIf { it.isNotBlank() } ?: return null
        return AudioStreamOption(
            url = streamUrl,
            bitrateKbps = averageBitrate,
            mimeType = format?.mimeType ?: "audio/mp4",
            codec = codec
        )
    }

    private fun mapStreamType(type: StreamType?): MediaStreamType = when (type) {
        StreamType.VIDEO_STREAM -> MediaStreamType.VIDEO
        StreamType.LIVE_STREAM, StreamType.AUDIO_LIVE_STREAM -> MediaStreamType.LIVE
        StreamType.AUDIO_STREAM -> MediaStreamType.AUDIO_STREAM
        else -> MediaStreamType.UNKNOWN
    }

    private fun extractDescriptionText(description: Description?): String {
        if (description == null) return ""
        return runCatching {
            description.javaClass.getMethod("content").invoke(description) as? String
        }.getOrNull()
            ?: runCatching {
                description.javaClass.getMethod("getContent").invoke(description) as? String
            }.getOrNull()
            ?: ""
    }
}
