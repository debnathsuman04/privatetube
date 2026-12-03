package com.privatetube.app.player

import com.privatetube.app.domain.model.VideoDetails
import com.privatetube.app.domain.model.VideoSummary
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class PlayerUiState(
    val queue: List<VideoSummary> = emptyList(),
    val currentIndex: Int = -1,
    val currentDetails: VideoDetails? = null,
    val playbackMode: PlaybackMode = PlaybackMode.VIDEO,
    val isShuffleEnabled: Boolean = false,
    val repeatMode: RepeatMode = RepeatMode.OFF,
    val maxResolution: Int = 1080,
    val playbackSpeed: Float = 1.0f,
    val sleepTimerRemainingSec: Int = 0,
    val targetAudioBitrateKbps: Int = 128,
    val actualAudioBitrateKbps: Int = 0,
    val dataSaverEnabled: Boolean = false,
    val isOfflineLocal: Boolean = false,
    val isLive: Boolean = false,
    val isLoading: Boolean = false,
    val isPlaying: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val activeResolutionLabel: String = "",
    val equalizerState: EqualizerState = EqualizerState(),
    val qualityDowngradeMessage: String? = null,
    val errorMessage: String? = null,
    val errorDetail: String? = null,
    val isRetryExhausted: Boolean = false
) {
    val currentItem: VideoSummary? get() = queue.getOrNull(currentIndex)
    val previousItem: VideoSummary? get() = queue.getOrNull(currentIndex - 1)
    val nextItem: VideoSummary? get() = queue.getOrNull(currentIndex + 1)
    val hasNext: Boolean
        get() = when {
            queue.isEmpty() -> false
            (repeatMode == RepeatMode.ALL || isShuffleEnabled) && queue.size > 1 -> true
            else -> currentIndex in 0 until (queue.size - 1)
        }
    val hasPrevious: Boolean
        get() = when {
            queue.isEmpty() -> false
            repeatMode == RepeatMode.ALL && queue.size > 1 -> true
            else -> currentIndex > 0
        }
}

object PlaybackCoordinator {
    private val _uiState = MutableStateFlow(PlayerUiState())
    val uiState: StateFlow<PlayerUiState> = _uiState.asStateFlow()

    internal var serviceCallback: ServiceCallback? = null

    interface ServiceCallback {
        fun playVideo(summary: VideoSummary)
        fun playQueue(items: List<VideoSummary>, shuffle: Boolean)
        fun playLocalFile(uriString: String, title: String, uploaderName: String, thumbnailUrl: String?, isAudioOnly: Boolean)
        fun playNext(summary: VideoSummary)
        fun addToQueue(summary: VideoSummary)
        fun togglePlayPause()
        fun stopAndDismiss()
        fun skipNext()
        fun skipPrevious()
        fun selectQueueIndex(index: Int)
        fun togglePlaybackMode()
        fun toggleShuffle()
        fun cycleRepeatMode()
        fun setMaxResolution(height: Int)
        fun setTargetAudioBitrate(kbps: Int)
        fun setPlaybackSpeed(speed: Float)
        fun setSleepTimerMinutes(minutes: Int)
        fun setEqualizerEnabled(enabled: Boolean)
        fun selectEqualizerPreset(presetIndex: Int)
        fun setEqualizerBandLevel(bandIndex: Int, levelMb: Int)
        fun dismissQualityDowngradeNotice()
        fun retryCurrent()
    }

    internal fun updateState(transform: (PlayerUiState) -> PlayerUiState) {
        _uiState.value = transform(_uiState.value)
    }

    fun playVideo(summary: VideoSummary) = serviceCallback?.playVideo(summary)
    fun playQueue(items: List<VideoSummary>, shuffle: Boolean = false) = serviceCallback?.playQueue(items, shuffle)
    fun playLocalFile(uriString: String, title: String, uploaderName: String, thumbnailUrl: String?, isAudioOnly: Boolean) =
        serviceCallback?.playLocalFile(uriString, title, uploaderName, thumbnailUrl, isAudioOnly)
    fun playNext(summary: VideoSummary) = serviceCallback?.playNext(summary)
    fun addToQueue(summary: VideoSummary) = serviceCallback?.addToQueue(summary)
    fun togglePlayPause() = serviceCallback?.togglePlayPause()
    fun stopAndDismiss() = serviceCallback?.stopAndDismiss()
    fun skipNext() = serviceCallback?.skipNext()
    fun skipPrevious() = serviceCallback?.skipPrevious()
    fun selectQueueIndex(index: Int) = serviceCallback?.selectQueueIndex(index)
    fun togglePlaybackMode() = serviceCallback?.togglePlaybackMode()
    fun toggleShuffle() = serviceCallback?.toggleShuffle()
    fun cycleRepeatMode() = serviceCallback?.cycleRepeatMode()
    fun setMaxResolution(height: Int) = serviceCallback?.setMaxResolution(height)
    fun setTargetAudioBitrate(kbps: Int) = serviceCallback?.setTargetAudioBitrate(kbps)
    fun setPlaybackSpeed(speed: Float) = serviceCallback?.setPlaybackSpeed(speed)
    fun setSleepTimerMinutes(minutes: Int) = serviceCallback?.setSleepTimerMinutes(minutes)
    fun setEqualizerEnabled(enabled: Boolean) = serviceCallback?.setEqualizerEnabled(enabled)
    fun selectEqualizerPreset(presetIndex: Int) = serviceCallback?.selectEqualizerPreset(presetIndex)
    fun setEqualizerBandLevel(bandIndex: Int, levelMb: Int) = serviceCallback?.setEqualizerBandLevel(bandIndex, levelMb)
    fun dismissQualityDowngradeNotice() = serviceCallback?.dismissQualityDowngradeNotice()
    fun retryCurrent() = serviceCallback?.retryCurrent()
}
