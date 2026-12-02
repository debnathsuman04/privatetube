package com.privatetube.app.player

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.ForwardingPlayer
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.HttpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.dash.DashMediaSource
import androidx.media3.exoplayer.hls.HlsMediaSource
import androidx.media3.exoplayer.source.MergingMediaSource
import androidx.media3.exoplayer.source.ProgressiveMediaSource
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import com.privatetube.app.MainActivity
import com.privatetube.app.data.extractor.YouTubeRepository
import com.privatetube.app.data.local.RoomLocalLibraryStore
import com.privatetube.app.data.local.entity.HistoryEntity
import com.privatetube.app.data.preferences.PlaybackPreferences
import com.privatetube.app.domain.model.ExtractorResult
import com.privatetube.app.domain.model.MediaStreamType
import com.privatetube.app.domain.model.VideoDetails
import com.privatetube.app.domain.model.VideoSummary
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

@OptIn(UnstableApi::class)
class PlaybackService : MediaSessionService(), PlaybackCoordinator.ServiceCallback {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private lateinit var preferences: PlaybackPreferences
    private lateinit var libraryStore: RoomLocalLibraryStore
    private lateinit var exoPlayer: ExoPlayer
    private var mediaSession: MediaSession? = null

    private val dataSourceFactory by lazy { YouTubeDataSourceFactory() }
    private val recoveryController by lazy { StreamRecoveryController(YouTubeRepository.shared) }
    private val queueManager = PlaybackQueueManager()
    private var currentDetails: VideoDetails? = null
    private var maxResolution: Int = 1080
    private var playbackSpeed: Float = 1.0f
    private var loadJob: Job? = null
    private var lastHistoryWriteMs: Long = 0L

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
        preferences = PlaybackPreferences(applicationContext)
        libraryStore = RoomLocalLibraryStore.getInstance(applicationContext)

        val loadControl = DefaultLoadControl.Builder()
            .setBufferDurationsMs(15_000, 45_000, 1_000, 2_000)
            .build()

        val audioAttributes = AudioAttributes.Builder()
            .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
            .setUsage(C.USAGE_MEDIA)
            .build()

        exoPlayer = ExoPlayer.Builder(this)
            .setLoadControl(loadControl)
            .build()
            .apply {
                setAudioAttributes(audioAttributes, true)
                setHandleAudioBecomingNoisy(true)
                setWakeMode(C.WAKE_MODE_NETWORK)
                addListener(playerListener)
            }

        val sessionPlayer = QueueForwardingPlayer(exoPlayer)
        val launchIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        mediaSession = MediaSession.Builder(this, sessionPlayer)
            .setSessionActivity(launchIntent)
            .build()

        PlaybackCoordinator.serviceCallback = this

        serviceScope.launch {
            val savedMode = preferences.playbackModeFlow.first()
            maxResolution = preferences.maxResolutionFlow.first()
            playbackSpeed = preferences.playbackSpeedFlow.first()
            queueManager.setPlaybackMode(savedMode)
            exoPlayer.playbackParameters = PlaybackParameters(playbackSpeed)
            syncCoordinatorState()
        }

        serviceScope.launch {
            while (isActive) {
                if (exoPlayer.isPlaying) {
                    val pos = exoPlayer.currentPosition.coerceAtLeast(0L)
                    val dur = exoPlayer.duration.coerceAtLeast(0L)
                    PlaybackCoordinator.updateState {
                        it.copy(positionMs = pos, durationMs = dur, isPlaying = true)
                    }
                    val now = System.currentTimeMillis()
                    if (now - lastHistoryWriteMs >= HISTORY_WRITE_THROTTLE_MS) {
                        persistCurrentWatchPosition(pos)
                    }
                }
                delay(500L)
            }
        }
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = mediaSession

    override fun onDestroy() {
        flushPositionSyncBestEffort()
        PlaybackCoordinator.serviceCallback = null
        loadJob?.cancel()
        mediaSession?.run {
            player.release()
            release()
        }
        mediaSession = null
        serviceScope.cancel()
        super.onDestroy()
    }

    override fun playVideo(summary: VideoSummary) {
        flushCurrentWatchPosition()
        recoveryController.resetAttempts(summary.url)
        queueManager.playNow(summary)
        loadCurrentQueueItem(resumePositionMs = null, forceRefresh = false)
    }

    override fun playNext(summary: VideoSummary) {
        queueManager.playNext(summary)
        syncCoordinatorState()
    }

    override fun addToQueue(summary: VideoSummary) {
        val wasEmpty = queueManager.currentState().currentItem == null
        queueManager.addToQueue(summary)
        if (wasEmpty) {
            loadCurrentQueueItem(resumePositionMs = null, forceRefresh = false)
        } else {
            syncCoordinatorState()
        }
    }

    override fun skipNext() {
        flushCurrentWatchPosition()
        val prevIndex = queueManager.currentState().currentIndex
        val next = queueManager.skipNext()
        if (next.currentIndex != prevIndex) {
            next.currentItem?.let { recoveryController.resetAttempts(it.url) }
            loadCurrentQueueItem(resumePositionMs = null, forceRefresh = false)
        }
    }

    override fun skipPrevious() {
        if (exoPlayer.currentPosition > 4_000L && !PlaybackCoordinator.uiState.value.isLive) {
            exoPlayer.seekTo(0L)
            return
        }
        flushCurrentWatchPosition()
        val prevIndex = queueManager.currentState().currentIndex
        val prev = queueManager.skipPrevious()
        if (prev.currentIndex != prevIndex) {
            prev.currentItem?.let { recoveryController.resetAttempts(it.url) }
            loadCurrentQueueItem(resumePositionMs = null, forceRefresh = false)
        }
    }

    override fun selectQueueIndex(index: Int) {
        flushCurrentWatchPosition()
        val updated = queueManager.selectIndex(index)
        updated.currentItem?.let { recoveryController.resetAttempts(it.url) }
        loadCurrentQueueItem(resumePositionMs = null, forceRefresh = false)
    }

    override fun togglePlaybackMode() {
        val currentMode = queueManager.currentState().playbackMode
        val newMode = if (currentMode == PlaybackMode.VIDEO) PlaybackMode.AUDIO else PlaybackMode.VIDEO
        queueManager.setPlaybackMode(newMode)
        serviceScope.launch { preferences.setPlaybackMode(newMode) }

        val details = currentDetails
        if (details != null && details.streamType != MediaStreamType.LIVE) {
            val savedPos = exoPlayer.currentPosition.coerceAtLeast(0L)
            val wasPlaying = exoPlayer.playWhenReady
            applyResolvedStream(details, StreamResolver.resolve(details, maxResolution, newMode), savedPos, wasPlaying)
        } else {
            syncCoordinatorState()
        }
    }

    override fun setMaxResolution(height: Int) {
        maxResolution = height
        serviceScope.launch { preferences.setMaxResolution(height) }
        val details = currentDetails
        val mode = queueManager.currentState().playbackMode
        if (details != null &&
            details.streamType != MediaStreamType.LIVE &&
            mode == PlaybackMode.VIDEO
        ) {
            val savedPos = exoPlayer.currentPosition.coerceAtLeast(0L)
            val wasPlaying = exoPlayer.playWhenReady
            applyResolvedStream(details, StreamResolver.resolve(details, maxResolution, mode), savedPos, wasPlaying)
        } else {
            syncCoordinatorState()
        }
    }

    override fun setPlaybackSpeed(speed: Float) {
        playbackSpeed = speed.coerceIn(0.5f, 2.5f)
        exoPlayer.playbackParameters = PlaybackParameters(playbackSpeed)
        serviceScope.launch { preferences.setPlaybackSpeed(playbackSpeed) }
        syncCoordinatorState()
    }

    override fun retryCurrent() {
        val item = queueManager.currentState().currentItem ?: return
        val savedPos = exoPlayer.currentPosition.coerceAtLeast(0L)
        runRecovery(item.url, savedPos, isAutoRetry = false)
    }

    private fun loadCurrentQueueItem(resumePositionMs: Long?, forceRefresh: Boolean) {
        val target = queueManager.currentState().currentItem ?: return
        loadJob?.cancel()
        loadJob = serviceScope.launch {
            PlaybackCoordinator.updateState {
                it.copy(
                    queue = queueManager.currentState().items,
                    currentIndex = queueManager.currentState().currentIndex,
                    playbackMode = queueManager.currentState().playbackMode,
                    isLoading = true,
                    errorMessage = null,
                    errorDetail = null,
                    isRetryExhausted = false
                )
            }

            val startPos = resumePositionMs
                ?: (libraryStore.getHistoryItem(target.url)?.lastPositionMs ?: 0L)

            when (val res = YouTubeRepository.shared.getVideoDetails(target.url, forceRefresh)) {
                is ExtractorResult.Success -> {
                    currentDetails = res.data
                    recordInitialHistory(res.data, startPos)
                    val mode = queueManager.currentState().playbackMode
                    val resolved = StreamResolver.resolve(res.data, maxResolution, mode)
                    applyResolvedStream(res.data, resolved, startPos, autoPlay = true)
                }
                is ExtractorResult.Error -> {
                    PlaybackCoordinator.updateState {
                        it.copy(
                            isLoading = false,
                            isPlaying = false,
                            errorMessage = StreamRecoveryController.EXHAUSTED_USER_MESSAGE,
                            errorDetail = res.error.userMessage,
                            isRetryExhausted = true
                        )
                    }
                }
            }
        }
    }

    private fun recordInitialHistory(details: VideoDetails, startPosMs: Long) {
        val now = System.currentTimeMillis()
        lastHistoryWriteMs = now
        serviceScope.launch(Dispatchers.IO) {
            libraryStore.recordHistory(
                HistoryEntity(
                    videoUrl = details.url,
                    title = details.title,
                    uploaderName = details.uploaderName,
                    uploaderUrl = details.uploaderUrl,
                    thumbnailUrl = details.thumbnailUrl,
                    durationSeconds = details.durationSeconds,
                    lastPositionMs = if (details.streamType == MediaStreamType.LIVE) 0L else startPosMs,
                    watchedAtMs = now
                )
            )
        }
    }

    private fun persistCurrentWatchPosition(positionMs: Long) {
        val details = currentDetails ?: return
        if (details.streamType == MediaStreamType.LIVE) return
        val now = System.currentTimeMillis()
        lastHistoryWriteMs = now
        serviceScope.launch(Dispatchers.IO) {
            libraryStore.updateWatchPosition(details.url, positionMs, now)
        }
    }

    private fun flushCurrentWatchPosition() {
        val details = currentDetails ?: return
        if (details.streamType == MediaStreamType.LIVE) return
        val pos = exoPlayer.currentPosition.coerceAtLeast(0L)
        persistCurrentWatchPosition(pos)
    }

    private fun flushPositionSyncBestEffort() {
        val details = currentDetails ?: return
        if (details.streamType == MediaStreamType.LIVE) return
        val pos = exoPlayer.currentPosition.coerceAtLeast(0L)
        val now = System.currentTimeMillis()
        CoroutineScope(Dispatchers.IO).launch {
            runCatching { libraryStore.updateWatchPosition(details.url, pos, now) }
        }
    }

    private fun runRecovery(videoUrl: String, savedPositionMs: Long, isAutoRetry: Boolean) {
        loadJob?.cancel()
        loadJob = serviceScope.launch {
            PlaybackCoordinator.updateState {
                it.copy(isLoading = true, errorMessage = null, errorDetail = null, isRetryExhausted = false)
            }
            val mode = queueManager.currentState().playbackMode
            when (val outcome = recoveryController.recover(videoUrl, savedPositionMs, maxResolution, mode, isAutoRetry)) {
                is RecoveryOutcome.Recovered -> {
                    currentDetails = outcome.freshDetails
                    applyResolvedStream(
                        details = outcome.freshDetails,
                        resolved = outcome.resolvedStream,
                        startPositionMs = outcome.resumePositionMs,
                        autoPlay = true
                    )
                }
                is RecoveryOutcome.Exhausted -> {
                    exoPlayer.stop()
                    PlaybackCoordinator.updateState {
                        it.copy(
                            isLoading = false,
                            isPlaying = false,
                            errorMessage = outcome.userMessage,
                            errorDetail = outcome.detail,
                            isRetryExhausted = true
                        )
                    }
                }
                is RecoveryOutcome.Failed -> {
                    exoPlayer.stop()
                    PlaybackCoordinator.updateState {
                        it.copy(
                            isLoading = false,
                            isPlaying = false,
                            errorMessage = StreamRecoveryController.EXHAUSTED_USER_MESSAGE,
                            errorDetail = outcome.userMessage,
                            isRetryExhausted = true
                        )
                    }
                }
            }
        }
    }

    private fun applyResolvedStream(
        details: VideoDetails,
        resolved: ResolvedStream,
        startPositionMs: Long,
        autoPlay: Boolean
    ) {
        val mode = queueManager.currentState().playbackMode
        val metadata = MediaMetadata.Builder()
            .setTitle(details.title)
            .setArtist(details.uploaderName)
            .setArtworkUri(details.thumbnailUrl?.let { Uri.parse(it) })
            .build()

        val label: String
        val mediaSource = when (resolved) {
            is ResolvedStream.AdaptivePair -> {
                label = "${resolved.video.height}p"
                val videoItem = MediaItem.Builder()
                    .setUri(resolved.video.url)
                    .setMediaMetadata(metadata)
                    .build()
                val audioItem = MediaItem.Builder()
                    .setUri(resolved.audio.url)
                    .build()
                val videoSource = ProgressiveMediaSource.Factory(dataSourceFactory).createMediaSource(videoItem)
                val audioSource = ProgressiveMediaSource.Factory(dataSourceFactory).createMediaSource(audioItem)
                MergingMediaSource(true, videoSource, audioSource)
            }
            is ResolvedStream.Progressive -> {
                label = "${resolved.video.height}p"
                val item = MediaItem.Builder()
                    .setUri(resolved.video.url)
                    .setMediaMetadata(metadata)
                    .build()
                ProgressiveMediaSource.Factory(dataSourceFactory).createMediaSource(item)
            }
            is ResolvedStream.AudioOnly -> {
                label = "Audio ${resolved.audio.bitrateKbps}kbps"
                val item = MediaItem.Builder()
                    .setUri(resolved.audio.url)
                    .setMediaMetadata(metadata)
                    .build()
                ProgressiveMediaSource.Factory(dataSourceFactory).createMediaSource(item)
            }
            is ResolvedStream.Live -> {
                label = "LIVE"
                val item = MediaItem.Builder()
                    .setUri(resolved.url)
                    .setMediaMetadata(metadata)
                    .build()
                if (resolved.isHls) {
                    HlsMediaSource.Factory(dataSourceFactory).createMediaSource(item)
                } else {
                    DashMediaSource.Factory(dataSourceFactory).createMediaSource(item)
                }
            }
            is ResolvedStream.Unavailable -> {
                PlaybackCoordinator.updateState {
                    it.copy(
                        isLoading = false,
                        isPlaying = false,
                        errorMessage = StreamRecoveryController.EXHAUSTED_USER_MESSAGE,
                        errorDetail = resolved.reason,
                        isRetryExhausted = true
                    )
                }
                return
            }
        }

        exoPlayer.setMediaSource(mediaSource, startPositionMs)
        exoPlayer.playbackParameters = PlaybackParameters(playbackSpeed)
        exoPlayer.prepare()
        exoPlayer.playWhenReady = autoPlay

        PlaybackCoordinator.updateState {
            it.copy(
                queue = queueManager.currentState().items,
                currentIndex = queueManager.currentState().currentIndex,
                currentDetails = details,
                playbackMode = mode,
                maxResolution = maxResolution,
                playbackSpeed = playbackSpeed,
                isLive = details.streamType == MediaStreamType.LIVE,
                isLoading = false,
                activeResolutionLabel = label,
                errorMessage = null,
                errorDetail = null,
                isRetryExhausted = false
            )
        }
    }

    private fun syncCoordinatorState() {
        val qs = queueManager.currentState()
        PlaybackCoordinator.updateState {
            it.copy(
                queue = qs.items,
                currentIndex = qs.currentIndex,
                playbackMode = qs.playbackMode,
                maxResolution = maxResolution,
                playbackSpeed = playbackSpeed
            )
        }
    }

    private val playerListener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            val pos = exoPlayer.currentPosition.coerceAtLeast(0L)
            PlaybackCoordinator.updateState {
                it.copy(
                    isPlaying = isPlaying,
                    positionMs = pos,
                    durationMs = exoPlayer.duration.coerceAtLeast(0L)
                )
            }
            if (!isPlaying) {
                persistCurrentWatchPosition(pos)
            }
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            if (playbackState == Player.STATE_ENDED) {
                persistCurrentWatchPosition(0L)
                if (queueManager.currentState().hasNext) {
                    skipNext()
                }
            }
        }

        override fun onPlayerError(error: PlaybackException) {
            val httpStatus = findHttpStatusCode(error)
            val item = queueManager.currentState().currentItem
            val savedPos = exoPlayer.currentPosition.coerceAtLeast(0L)

            if (item != null && recoveryController.isRecoverableHttpError(error.errorCode, httpStatus)) {
                runRecovery(item.url, savedPos, isAutoRetry = true)
            } else {
                PlaybackCoordinator.updateState {
                    it.copy(
                        isLoading = false,
                        isPlaying = false,
                        errorMessage = StreamRecoveryController.EXHAUSTED_USER_MESSAGE,
                        errorDetail = "Playback error (${error.errorCodeName}). Tap Retry or skip to the next item.",
                        isRetryExhausted = true
                    )
                }
            }
        }
    }

    private fun findHttpStatusCode(error: Throwable?): Int? {
        var current = error
        var depth = 0
        while (current != null && depth < 6) {
            if (current is HttpDataSource.InvalidResponseCodeException) {
                return current.responseCode
            }
            current = current.cause
            depth++
        }
        return null
    }

    private inner class QueueForwardingPlayer(player: Player) : ForwardingPlayer(player) {
        override fun getAvailableCommands(): Player.Commands {
            return super.getAvailableCommands().buildUpon()
                .add(COMMAND_SEEK_TO_NEXT)
                .add(COMMAND_SEEK_TO_NEXT_MEDIA_ITEM)
                .add(COMMAND_SEEK_TO_PREVIOUS)
                .add(COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM)
                .build()
        }

        override fun isCommandAvailable(command: Int): Boolean {
            return when (command) {
                COMMAND_SEEK_TO_NEXT, COMMAND_SEEK_TO_NEXT_MEDIA_ITEM -> queueManager.currentState().hasNext
                COMMAND_SEEK_TO_PREVIOUS, COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM -> true
                else -> super.isCommandAvailable(command)
            }
        }

        override fun seekToNext() = skipNext()
        override fun seekToNextMediaItem() = skipNext()
        override fun seekToPrevious() = skipPrevious()
        override fun seekToPreviousMediaItem() = skipPrevious()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(NotificationManager::class.java)
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Media Playback",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Background audio and video playback controls"
            }
            nm.createNotificationChannel(channel)
        }
    }

    companion object {
        const val CHANNEL_ID = "privatetube_playback"
        private const val HISTORY_WRITE_THROTTLE_MS = 5_000L
    }
}
