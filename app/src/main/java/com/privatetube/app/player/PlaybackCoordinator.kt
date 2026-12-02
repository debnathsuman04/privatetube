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
    val maxResolution: Int = 1080,
    val playbackSpeed: Float = 1.0f,
    val isLive: Boolean = false,
    val isLoading: Boolean = false,
    val isPlaying: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val activeResolutionLabel: String = "",
    val errorMessage: String? = null,
    val errorDetail: String? = null,
    val isRetryExhausted: Boolean = false
) {
    val currentItem: VideoSummary? get() = queue.getOrNull(currentIndex)
    val hasNext: Boolean get() = currentIndex in 0 until (queue.size - 1)
    val hasPrevious: Boolean get() = currentIndex > 0
}

object PlaybackCoordinator {
    private val _uiState = MutableStateFlow(PlayerUiState())
    val uiState: StateFlow<PlayerUiState> = _uiState.asStateFlow()

    internal var serviceCallback: ServiceCallback? = null

    interface ServiceCallback {
        fun playVideo(summary: VideoSummary)
        fun playNext(summary: VideoSummary)
        fun addToQueue(summary: VideoSummary)
        fun skipNext()
        fun skipPrevious()
        fun selectQueueIndex(index: Int)
        fun togglePlaybackMode()
        fun setMaxResolution(height: Int)
        fun setPlaybackSpeed(speed: Float)
        fun retryCurrent()
    }

    internal fun updateState(transform: (PlayerUiState) -> PlayerUiState) {
        _uiState.value = transform(_uiState.value)
    }

    fun playVideo(summary: VideoSummary) = serviceCallback?.playVideo(summary)
    fun playNext(summary: VideoSummary) = serviceCallback?.playNext(summary)
    fun addToQueue(summary: VideoSummary) = serviceCallback?.addToQueue(summary)
    fun skipNext() = serviceCallback?.skipNext()
    fun skipPrevious() = serviceCallback?.skipPrevious()
    fun selectQueueIndex(index: Int) = serviceCallback?.selectQueueIndex(index)
    fun togglePlaybackMode() = serviceCallback?.togglePlaybackMode()
    fun setMaxResolution(height: Int) = serviceCallback?.setMaxResolution(height)
    fun setPlaybackSpeed(speed: Float) = serviceCallback?.setPlaybackSpeed(speed)
    fun retryCurrent() = serviceCallback?.retryCurrent()
}
