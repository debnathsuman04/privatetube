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
import com.privatetube.app.data.preferences.AppSettingsState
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
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

@OptIn(UnstableApi::class)
class PlaybackService : MediaSessionService(), PlaybackCoordinator.ServiceCallback {

    private var sleepTimerJob: Job? = null
    private val stallTracker = StallDowngradeTracker()
    private var hasStartedPlayingCurrentItem: Boolean = false
    private var sessionMaxResolution: Int? = null
    private var activeVideoHeight: Int = 0
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private lateinit var preferences: PlaybackPreferences
    private lateinit var libraryStore: RoomLocalLibraryStore
    private lateinit var exoPlayer: ExoPlayer
    private var mediaSession: MediaSession? = null

    private val dataSourceFactory by lazy { YouTubeDataSourceFactory() }
    private val recoveryController by lazy { StreamRecoveryController(YouTubeRepository.shared) }
    private val equalizerController = EqualizerController()
    private val queueManager = PlaybackQueueManager()

    private var settings = AppSettingsState()
    private var currentDetails: VideoDetails? = null
    private var isPlayingLocalFile: Boolean = false
    private var loadJob: Job? = null
    private var lastHistoryWriteMs: Long = 0L

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
        preferences = PlaybackPreferences(applicationContext)
        libraryStore = RoomLocalLibraryStore.getInstance(applicationContext)

        val loadControl = DefaultLoadControl.Builder()
            .setBufferDurationsMs(
                30_000, // minBufferMs
                60_000, // maxBufferMs
                2_500,  // bufferForPlaybackMs
                5_000   // bufferForPlaybackAfterRebufferMs
            )
            .setPrioritizeTimeOverSizeThresholds(true)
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
            preferences.settingsFlow.collect { latest ->
                settings = latest
                queueManager.setPlaybackMode(latest.playbackMode)
                exoPlayer.playbackParameters = PlaybackParameters(latest.playbackSpeed)
                val eqState = equalizerController.attachToSession(
                    exoPlayer.audioSessionId,
                    latest.eqEnabled,
                    latest.eqPresetIndex,
                    latest.eqBandLevelsCsv
                )
                PlaybackCoordinator.updateState {
                    it.copy(
                        playbackMode = latest.playbackMode,
                        maxResolution = latest.maxResolution,
                        playbackSpeed = latest.playbackSpeed,
                        targetAudioBitrateKbps = latest.targetAudioBitrateKbps,
                        dataSaverEnabled = latest.dataSaverEnabled,
                        equalizerState = eqState
                    )
                }
            }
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
                    if (!isPlayingLocalFile && now - lastHistoryWriteMs >= HISTORY_WRITE_THROTTLE_MS) {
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
        equalizerController.release() // Explicit release to prevent audio-effect leaks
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
        isPlayingLocalFile = false
        flushCurrentWatchPosition()
        recoveryController.resetAttempts(summary.url)
        queueManager.playNow(summary)
        queueManager.clearUpcoming()
        syncCoordinatorState()
        loadCurrentQueueItem(resumePositionMs = null, forceRefresh = false)
    }

    override fun playQueue(items: List<VideoSummary>, shuffle: Boolean) {
        if (items.isEmpty()) return
        isPlayingLocalFile = false
        flushCurrentWatchPosition()
        val ordered = if (shuffle) items.shuffled() else items
        queueManager.playNow(ordered.first())
        ordered.drop(1).forEach { queueManager.addToQueue(it) }
        loadCurrentQueueItem(resumePositionMs = null, forceRefresh = false)
    }

    override fun playLocalFile(
        uriString: String,
        title: String,
        uploaderName: String,
        thumbnailUrl: String?,
        isAudioOnly: Boolean
    ) {
        isPlayingLocalFile = true
        loadJob?.cancel()
        currentDetails = null
        val localSummary = VideoSummary(
            url = uriString,
            title = title,
            uploaderName = uploaderName,
            uploaderUrl = null,
            thumbnailUrl = thumbnailUrl,
            durationSeconds = 0L,
            viewCount = 0L,
            isLive = false
        )
        queueManager.playNow(localSummary)
        val mode = if (isAudioOnly) PlaybackMode.AUDIO else PlaybackMode.VIDEO
        queueManager.setPlaybackMode(mode)

        val metadata = MediaMetadata.Builder()
            .setTitle(title)
            .setArtist(uploaderName)
            .setArtworkUri(thumbnailUrl?.let { Uri.parse(it) })
            .build()
        val mediaItem = MediaItem.Builder()
            .setUri(Uri.parse(uriString))
            .setMediaMetadata(metadata)
            .build()

        exoPlayer.setMediaItem(mediaItem)
        exoPlayer.playbackParameters = PlaybackParameters(settings.playbackSpeed)
        exoPlayer.prepare()
        exoPlayer.playWhenReady = true

        PlaybackCoordinator.updateState {
            it.copy(
                queue = queueManager.currentState().items,
                currentIndex = queueManager.currentState().currentIndex,
                currentDetails = null,
                playbackMode = mode,
                isOfflineLocal = true,
                isLive = false,
                isLoading = false,
                activeResolutionLabel = if (isAudioOnly) "Offline Audio" else "Offline Video",
                errorMessage = null,
                errorDetail = null,
                isRetryExhausted = false
            )
        }
    }

    override fun playNext(summary: VideoSummary) {
        queueManager.playNext(summary)
        syncCoordinatorState()
    }

    override fun addToQueue(summary: VideoSummary) {
        val wasEmpty = queueManager.currentState().currentItem == null
        queueManager.addToQueue(summary)
        if (wasEmpty) {
            isPlayingLocalFile = false
            loadCurrentQueueItem(resumePositionMs = null, forceRefresh = false)
        } else {
            syncCoordinatorState()
        }
    }

    override fun togglePlayPause() {
        if (exoPlayer.isPlaying) {
            exoPlayer.pause()
            return
        }
        val current = queueManager.currentState().currentItem
        val savedPos = PlaybackCoordinator.uiState.value.positionMs.coerceAtLeast(0L)
        if (exoPlayer.playbackState == Player.STATE_IDLE || exoPlayer.mediaItemCount == 0) {
            if (current != null && !isPlayingLocalFile) {
                loadCurrentQueueItem(resumePositionMs = savedPos, forceRefresh = true)
            } else {
                exoPlayer.prepare()
                exoPlayer.play()
            }
        } else if (exoPlayer.playbackState == Player.STATE_ENDED) {
            exoPlayer.seekTo(0L)
            exoPlayer.play()
        } else {
            exoPlayer.play()
        }
    }

    override fun stopAndDismiss() {
        flushCurrentWatchPosition()
        sleepTimerJob?.cancel()
        sleepTimerJob = null
        exoPlayer.pause()
        exoPlayer.stop()
        exoPlayer.clearMediaItems()
        currentDetails = null
        isPlayingLocalFile = false
        hasStartedPlayingCurrentItem = false
        sessionMaxResolution = null
        activeVideoHeight = 0
        stallTracker.reset()
        queueManager.clearAll()
        PlaybackCoordinator.updateState {
            PlayerUiState(
                playbackMode = queueManager.currentState().playbackMode,
                maxResolution = settings.maxResolution,
                playbackSpeed = settings.playbackSpeed,
                targetAudioBitrateKbps = settings.targetAudioBitrateKbps,
                dataSaverEnabled = settings.dataSaverEnabled,
                equalizerState = it.equalizerState
            )
        }
    }

    override fun skipNext() {
        flushCurrentWatchPosition()
        val prevIndex = queueManager.currentState().currentIndex
        val next = queueManager.skipNext()
        if (next.currentIndex != prevIndex) {
            isPlayingLocalFile = false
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
            isPlayingLocalFile = false
            prev.currentItem?.let { recoveryController.resetAttempts(it.url) }
            loadCurrentQueueItem(resumePositionMs = null, forceRefresh = false)
        }
    }

    override fun selectQueueIndex(index: Int) {
        flushCurrentWatchPosition()
        val updated = queueManager.selectIndex(index)
        isPlayingLocalFile = false
        updated.currentItem?.let { recoveryController.resetAttempts(it.url) }
        loadCurrentQueueItem(resumePositionMs = null, forceRefresh = false)
    }

    override fun togglePlaybackMode() {
        if (isPlayingLocalFile) return
        val currentMode = queueManager.currentState().playbackMode
        val newMode = if (currentMode == PlaybackMode.VIDEO) PlaybackMode.AUDIO else PlaybackMode.VIDEO
        queueManager.setPlaybackMode(newMode)
        serviceScope.launch { preferences.setPlaybackMode(newMode) }

        val details = currentDetails
        if (details != null && details.streamType != MediaStreamType.LIVE) {
            val savedPos = exoPlayer.currentPosition.coerceAtLeast(0L)
            val wasPlaying = exoPlayer.playWhenReady
            val resolved = StreamResolver.resolve(
                details,
                settings.maxResolution,
                newMode,
                settings.targetAudioBitrateKbps,
                settings.dataSaverEnabled
            )
            applyResolvedStream(details, resolved, savedPos, wasPlaying)
        } else {
            syncCoordinatorState()
        }
    }

    override fun toggleShuffle() {
        queueManager.toggleShuffle()
        syncCoordinatorState()
    }

    override fun cycleRepeatMode() {
        queueManager.cycleRepeatMode()
        syncCoordinatorState()
    }

    override fun setMaxResolution(height: Int) {
        sessionMaxResolution = null
        PlaybackCoordinator.updateState { it.copy(qualityDowngradeMessage = null) }
        serviceScope.launch { preferences.setMaxResolution(height) }
        val details = currentDetails
        val mode = queueManager.currentState().playbackMode
        if (details != null &&
            !isPlayingLocalFile &&
            details.streamType != MediaStreamType.LIVE &&
            mode == PlaybackMode.VIDEO
        ) {
            val savedPos = exoPlayer.currentPosition.coerceAtLeast(0L)
            val wasPlaying = exoPlayer.playWhenReady
            val resolved = StreamResolver.resolve(
                details,
                height,
                mode,
                settings.targetAudioBitrateKbps,
                settings.dataSaverEnabled
            )
            applyResolvedStream(details, resolved, savedPos, wasPlaying)
        }
    }

    override fun setTargetAudioBitrate(kbps: Int) {
        serviceScope.launch { preferences.setTargetAudioBitrateKbps(kbps) }
        val details = currentDetails
        val mode = queueManager.currentState().playbackMode
        if (details != null &&
            !isPlayingLocalFile &&
            details.streamType != MediaStreamType.LIVE
        ) {
            val savedPos = exoPlayer.currentPosition.coerceAtLeast(0L)
            val wasPlaying = exoPlayer.playWhenReady
            val resolved = StreamResolver.resolve(
                details,
                (sessionMaxResolution ?: settings.maxResolution),
                mode,
                kbps,
                settings.dataSaverEnabled
            )
            applyResolvedStream(details, resolved, savedPos, wasPlaying)
        }
    }

    override fun setPlaybackSpeed(speed: Float) {
        val clamped = speed.coerceIn(0.5f, 2.5f)
        exoPlayer.playbackParameters = PlaybackParameters(clamped)
        PlaybackCoordinator.updateState { it.copy(playbackSpeed = clamped) }
        serviceScope.launch { preferences.setPlaybackSpeed(clamped) }
    }

    override fun setSleepTimerMinutes(minutes: Int) {
        sleepTimerJob?.cancel()
        sleepTimerJob = null
        if (minutes == 0) {
            PlaybackCoordinator.updateState { it.copy(sleepTimerRemainingSec = 0) }
            return
        }
        if (minutes < 0) {
            // -1 means pause at end of current track
            PlaybackCoordinator.updateState { it.copy(sleepTimerRemainingSec = -1) }
            return
        }
        val totalSec = minutes * 60
        PlaybackCoordinator.updateState { it.copy(sleepTimerRemainingSec = totalSec) }
        sleepTimerJob = serviceScope.launch {
            var remaining = totalSec
            while (remaining > 0) {
                delay(1_000L)
                remaining -= 1
                PlaybackCoordinator.updateState { it.copy(sleepTimerRemainingSec = remaining) }
            }
            exoPlayer.pause()
            PlaybackCoordinator.updateState { it.copy(sleepTimerRemainingSec = 0) }
        }
    }

    override fun setEqualizerEnabled(enabled: Boolean) {
        val eqState = equalizerController.setEnabled(enabled)
        PlaybackCoordinator.updateState { it.copy(equalizerState = eqState) }
        serviceScope.launch {
            preferences.setEqSettings(enabled, eqState.selectedPresetIndex, equalizerController.bandLevelsAsCsv())
        }
    }

    override fun selectEqualizerPreset(presetIndex: Int) {
        val eqState = equalizerController.selectPreset(presetIndex)
        PlaybackCoordinator.updateState { it.copy(equalizerState = eqState) }
        serviceScope.launch {
            preferences.setEqSettings(eqState.isEnabled, presetIndex, equalizerController.bandLevelsAsCsv())
        }
    }

    override fun setEqualizerBandLevel(bandIndex: Int, levelMb: Int) {
        val eqState = equalizerController.setBandLevel(bandIndex, levelMb)
        PlaybackCoordinator.updateState { it.copy(equalizerState = eqState) }
        serviceScope.launch {
            preferences.setEqSettings(eqState.isEnabled, -1, equalizerController.bandLevelsAsCsv())
        }
    }

    override fun dismissQualityDowngradeNotice() {
        PlaybackCoordinator.updateState { it.copy(qualityDowngradeMessage = null) }
    }

    override fun retryCurrent() {
        val item = queueManager.currentState().currentItem ?: return
        val savedPos = exoPlayer.currentPosition.coerceAtLeast(0L)
        runRecovery(item.url, savedPos, isAutoRetry = false)
    }

    private fun loadCurrentQueueItem(resumePositionMs: Long?, forceRefresh: Boolean) {
        hasStartedPlayingCurrentItem = false
        sessionMaxResolution = null
        activeVideoHeight = 0
        stallTracker.reset()
        PlaybackCoordinator.updateState { it.copy(qualityDowngradeMessage = null) }
        val target = queueManager.currentState().currentItem ?: return
        loadJob?.cancel()
        loadJob = serviceScope.launch {
            PlaybackCoordinator.updateState {
                it.copy(
                    queue = queueManager.currentState().items,
                    currentIndex = queueManager.currentState().currentIndex,
                    playbackMode = queueManager.currentState().playbackMode,
                    isOfflineLocal = false,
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
                    val resolved = StreamResolver.resolve(
                        res.data,
                        settings.maxResolution,
                        mode,
                        settings.targetAudioBitrateKbps,
                        settings.dataSaverEnabled
                    )
                    if (!queueManager.currentState().hasNext && res.data.relatedItems.isNotEmpty()) {
                        val existingUrls = queueManager.currentState().items.map { it.url }.toMutableSet()
                        res.data.relatedItems.take(15).forEach { rel ->
                            if (existingUrls.add(rel.url)) {
                                queueManager.addToQueue(rel)
                            }
                        }
                        syncCoordinatorState()
                    }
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
        if (isPlayingLocalFile || details.streamType == MediaStreamType.LIVE) return
        val now = System.currentTimeMillis()
        lastHistoryWriteMs = now
        serviceScope.launch(Dispatchers.IO) {
            libraryStore.updateWatchPosition(details.url, positionMs, now)
        }
    }

    private fun flushCurrentWatchPosition() {
        val details = currentDetails ?: return
        if (isPlayingLocalFile || details.streamType == MediaStreamType.LIVE) return
        val pos = exoPlayer.currentPosition.coerceAtLeast(0L)
        persistCurrentWatchPosition(pos)
    }

    private fun flushPositionSyncBestEffort() {
        val details = currentDetails ?: return
        if (isPlayingLocalFile || details.streamType == MediaStreamType.LIVE) return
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
            val effHeight = if (settings.dataSaverEnabled) minOf(settings.maxResolution, StreamResolver.DATA_SAVER_MAX_HEIGHT) else settings.maxResolution
            when (val outcome = recoveryController.recover(videoUrl, savedPositionMs, effHeight, mode, isAutoRetry)) {
                is RecoveryOutcome.Recovered -> {
                    currentDetails = outcome.freshDetails
                    applyResolvedStream(outcome.freshDetails, outcome.resolvedStream, outcome.resumePositionMs, autoPlay = true)
                }
                is RecoveryOutcome.Exhausted -> {
                    exoPlayer.stop()
                    PlaybackCoordinator.updateState {
                        it.copy(isLoading = false, isPlaying = false, errorMessage = outcome.userMessage, errorDetail = outcome.detail, isRetryExhausted = true)
                    }
                }
                is RecoveryOutcome.Failed -> {
                    exoPlayer.stop()
                    PlaybackCoordinator.updateState {
                        it.copy(isLoading = false, isPlaying = false, errorMessage = StreamRecoveryController.EXHAUSTED_USER_MESSAGE, errorDetail = outcome.userMessage, isRetryExhausted = true)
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

        var actualBitrate = 0
        val label: String
        val mediaSource = when (resolved) {
            is ResolvedStream.AdaptivePair -> {
                activeVideoHeight = resolved.video.height
                actualBitrate = resolved.audio.bitrateKbps
                label = if (settings.dataSaverEnabled) "${resolved.video.height}p (Data Saver)" else "${resolved.video.height}p"
                val videoItem = MediaItem.Builder().setUri(resolved.video.url).setMediaMetadata(metadata).build()
                val audioItem = MediaItem.Builder().setUri(resolved.audio.url).build()
                val videoSource = ProgressiveMediaSource.Factory(dataSourceFactory).createMediaSource(videoItem)
                val audioSource = ProgressiveMediaSource.Factory(dataSourceFactory).createMediaSource(audioItem)
                MergingMediaSource(true, videoSource, audioSource)
            }
            is ResolvedStream.Progressive -> {
                activeVideoHeight = resolved.video.height
                label = "${resolved.video.height}p"
                val item = MediaItem.Builder().setUri(resolved.video.url).setMediaMetadata(metadata).build()
                ProgressiveMediaSource.Factory(dataSourceFactory).createMediaSource(item)
            }
            is ResolvedStream.AudioOnly -> {
                actualBitrate = resolved.audio.bitrateKbps
                label = StreamResolver.formatBitrateLabel(settings.targetAudioBitrateKbps, actualBitrate, settings.dataSaverEnabled)
                val item = MediaItem.Builder().setUri(resolved.audio.url).setMediaMetadata(metadata).build()
                ProgressiveMediaSource.Factory(dataSourceFactory).createMediaSource(item)
            }
            is ResolvedStream.Live -> {
                label = "LIVE"
                val item = MediaItem.Builder().setUri(resolved.url).setMediaMetadata(metadata).build()
                if (resolved.isHls) HlsMediaSource.Factory(dataSourceFactory).createMediaSource(item)
                else DashMediaSource.Factory(dataSourceFactory).createMediaSource(item)
            }
            is ResolvedStream.Unavailable -> {
                PlaybackCoordinator.updateState {
                    it.copy(isLoading = false, isPlaying = false, errorMessage = StreamRecoveryController.EXHAUSTED_USER_MESSAGE, errorDetail = resolved.reason, isRetryExhausted = true)
                }
                return
            }
        }

        exoPlayer.setMediaSource(mediaSource, startPositionMs)
        exoPlayer.playbackParameters = PlaybackParameters(settings.playbackSpeed)
        exoPlayer.prepare()
        exoPlayer.playWhenReady = autoPlay

        PlaybackCoordinator.updateState {
            it.copy(
                queue = queueManager.currentState().items,
                currentIndex = queueManager.currentState().currentIndex,
                currentDetails = details,
                playbackMode = mode,
                maxResolution = settings.maxResolution,
                playbackSpeed = settings.playbackSpeed,
                targetAudioBitrateKbps = settings.targetAudioBitrateKbps,
                actualAudioBitrateKbps = actualBitrate,
                dataSaverEnabled = settings.dataSaverEnabled,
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
                isShuffleEnabled = qs.isShuffleEnabled,
                repeatMode = qs.repeatMode
            )
        }
    }

    private val playerListener = object : Player.Listener {
        override fun onAudioSessionIdChanged(audioSessionId: Int) {
            // Reattach Equalizer whenever Media3 assigns a new audio session ID
            val eqState = equalizerController.attachToSession(
                audioSessionId,
                settings.eqEnabled,
                settings.eqPresetIndex,
                settings.eqBandLevelsCsv
            )
            PlaybackCoordinator.updateState { it.copy(equalizerState = eqState) }
        }

        override fun onIsPlayingChanged(isPlaying: Boolean) {
            val pos = exoPlayer.currentPosition.coerceAtLeast(0L)
            PlaybackCoordinator.updateState {
                it.copy(isPlaying = isPlaying, positionMs = pos, durationMs = exoPlayer.duration.coerceAtLeast(0L))
            }
            if (!isPlaying) persistCurrentWatchPosition(pos)
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            if (playbackState == Player.STATE_READY) {
                hasStartedPlayingCurrentItem = true
            } else if (playbackState == Player.STATE_BUFFERING && hasStartedPlayingCurrentItem) {
                val details = currentDetails
                val mode = queueManager.currentState().playbackMode
                if (!isPlayingLocalFile &&
                    mode == PlaybackMode.VIDEO &&
                    details != null &&
                    details.streamType != MediaStreamType.LIVE &&
                    stallTracker.recordMidPlaybackBuffering(System.currentTimeMillis())
                ) {
                    val currentCap = if (activeVideoHeight > 0) activeVideoHeight else (sessionMaxResolution ?: settings.maxResolution)
                    val availableHeights = (details.videoOnlyStreams + details.progressiveStreams).map { it.height }
                    val lowerHeight = StallDowngradeTracker.nextLowerResolution(currentCap, availableHeights)
                    if (lowerHeight != null) {
                        sessionMaxResolution = lowerHeight
                        val savedPos = exoPlayer.currentPosition.coerceAtLeast(0L)
                        val wasPlaying = exoPlayer.playWhenReady
                        val resolved = StreamResolver.resolve(
                            details,
                            lowerHeight,
                            mode,
                            settings.targetAudioBitrateKbps,
                            settings.dataSaverEnabled
                        )
                        applyResolvedStream(details, resolved, savedPos, wasPlaying)
                        PlaybackCoordinator.updateState {
                            it.copy(qualityDowngradeMessage = "Lowered quality to reduce buffering — tap to change in Settings.")
                        }
                    }
                }
            }
            if (playbackState == Player.STATE_ENDED) {
                persistCurrentWatchPosition(0L)
                if (PlaybackCoordinator.uiState.value.sleepTimerRemainingSec == -1) {
                    PlaybackCoordinator.updateState { it.copy(sleepTimerRemainingSec = 0) }
                    exoPlayer.pause()
                    return
                }
                val qs = queueManager.currentState()
                when {
                    qs.repeatMode == RepeatMode.ONE -> {
                        exoPlayer.seekTo(0L)
                        exoPlayer.play()
                    }
                    qs.hasNext -> skipNext()
                }
            }
        }

        override fun onPlayerError(error: PlaybackException) {
            if (isPlayingLocalFile) {
                PlaybackCoordinator.updateState {
                    it.copy(isLoading = false, isPlaying = false, errorMessage = "Unable to play local file", errorDetail = error.errorCodeName, isRetryExhausted = true)
                }
                return
            }
            val httpStatus = findHttpStatusCode(error)
            val item = queueManager.currentState().currentItem
            val savedPos = exoPlayer.currentPosition.coerceAtLeast(0L)
            if (item != null && recoveryController.isRecoverableHttpError(error.errorCode, httpStatus)) {
                runRecovery(item.url, savedPos, isAutoRetry = true)
            } else {
                PlaybackCoordinator.updateState {
                    it.copy(isLoading = false, isPlaying = false, errorMessage = StreamRecoveryController.EXHAUSTED_USER_MESSAGE, errorDetail = "Playback error (${error.errorCodeName}).", isRetryExhausted = true)
                }
            }
        }
    }

    private fun findHttpStatusCode(error: Throwable?): Int? {
        var current = error
        var depth = 0
        while (current != null && depth < 6) {
            if (current is HttpDataSource.InvalidResponseCodeException) return current.responseCode
            current = current.cause
            depth++
        }
        return null
    }

    private inner class QueueForwardingPlayer(player: Player) : ForwardingPlayer(player) {
        override fun getAvailableCommands(): Player.Commands =
            super.getAvailableCommands().buildUpon()
                .add(COMMAND_SEEK_TO_NEXT)
                .add(COMMAND_SEEK_TO_NEXT_MEDIA_ITEM)
                .add(COMMAND_SEEK_TO_PREVIOUS)
                .add(COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM)
                .build()

        override fun isCommandAvailable(command: Int): Boolean = when (command) {
            COMMAND_SEEK_TO_NEXT, COMMAND_SEEK_TO_NEXT_MEDIA_ITEM -> queueManager.currentState().hasNext
            COMMAND_SEEK_TO_PREVIOUS, COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM -> true
            else -> super.isCommandAvailable(command)
        }

        override fun seekToNext() = skipNext()
        override fun seekToNextMediaItem() = skipNext()
        override fun seekToPrevious() = skipPrevious()
        override fun seekToPreviousMediaItem() = skipPrevious()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(NotificationManager::class.java)
            nm.createNotificationChannel(
                NotificationChannel(CHANNEL_ID, "Media Playback", NotificationManager.IMPORTANCE_LOW)
            )
        }
    }

    companion object {
        const val CHANNEL_ID = "privatetube_playback"
        private const val HISTORY_WRITE_THROTTLE_MS = 5_000L
    }
}
