package com.privatetube.app.ui.player

import android.content.Intent
import android.os.Build
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Equalizer
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Lyrics
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PictureInPictureAlt
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.RepeatOne
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.PlayerView
import coil3.compose.AsyncImage
import com.privatetube.app.data.local.RoomLocalLibraryStore
import com.privatetube.app.data.local.entity.PlaylistItemEntity
import com.privatetube.app.data.local.entity.SubscriptionEntity
import com.privatetube.app.data.lyrics.LyricsRepository
import com.privatetube.app.data.lyrics.LyricsState
import com.privatetube.app.data.network.UrlSanitizer
import com.privatetube.app.data.preferences.AppSettingsState
import com.privatetube.app.data.preferences.PlaybackPreferences
import com.privatetube.app.domain.model.VideoSummary
import com.privatetube.app.player.PlaybackCoordinator
import com.privatetube.app.player.PlaybackMode
import com.privatetube.app.player.PlayerUiState
import com.privatetube.app.player.RepeatMode
import com.privatetube.app.ui.theme.LocalAmbientPalette
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@OptIn(UnstableApi::class)
@Composable
fun PlayerScreen(
    state: PlayerUiState,
    player: Player?,
    isInPipMode: Boolean,
    isFullscreenVideo: Boolean,
    onSetFullscreenVideo: (Boolean) -> Unit,
    onCollapse: () -> Unit,
    onEnterPip: () -> Unit,
    onOpenChannel: (channelUrl: String, channelName: String) -> Unit,
    onOpenSettings: () -> Unit,
    onRequestDownload: (VideoSummary, String) -> Unit
) {
    val palette = LocalAmbientPalette.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val store = remember { RoomLocalLibraryStore.getInstance(context) }
    val prefs = remember { PlaybackPreferences(context) }
    val settings by prefs.settingsFlow.collectAsState(initial = AppSettingsState())

    val playlists by store.observePlaylists().collectAsState(initial = emptyList())
    val subscriptions by store.observeSubscriptions().collectAsState(initial = emptyList())

    var showLyrics by remember { mutableStateOf(false) }
    var lyricsState by remember { mutableStateOf<LyricsState>(LyricsState.Idle) }
    var showEqualizer by remember { mutableStateOf(false) }
    var showQueueDialog by remember { mutableStateOf(false) }
    var showPlaylistPicker by remember { mutableStateOf(false) }
    var showDownloadMenu by remember { mutableStateOf(false) }
    var showSpeedMenu by remember { mutableStateOf(false) }
    var showQualityMenu by remember { mutableStateOf(false) }
    var showSleepMenu by remember { mutableStateOf(false) }
    var showRelatedSheet by remember { mutableStateOf(false) }
    var totalDragY by remember { mutableFloatStateOf(0f) }

    val activeItem = state.currentItem
    val channelUrl = activeItem?.uploaderUrl ?: state.currentDetails?.uploaderUrl
    val isSubscribed = remember(subscriptions, channelUrl) {
        channelUrl != null && subscriptions.any { it.channelUrl == channelUrl }
    }

    LaunchedEffect(showLyrics, activeItem?.url, settings.showSyncedLyrics) {
        if (!showLyrics || activeItem == null) return@LaunchedEffect
        if (!settings.showSyncedLyrics) {
            lyricsState = LyricsState.Idle
            return@LaunchedEffect
        }
        lyricsState = LyricsState.Loading
        lyricsState = LyricsRepository.shared.fetchLyrics(
            title = activeItem.title,
            artist = activeItem.uploaderName
        )
    }

    LaunchedEffect(state.playbackMode, isFullscreenVideo) {
        if (isFullscreenVideo && state.playbackMode != PlaybackMode.VIDEO) {
            onSetFullscreenVideo(false)
        }
    }

    if (isInPipMode) {
        Box(modifier = Modifier.fillMaxSize().background(palette.background)) {
            if (player != null) {
                AndroidView(
                    factory = { ctx -> PlayerView(ctx).apply { useController = false; this.player = player } },
                    update = { it.player = player },
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
        return
    }

    // Dedicated YouTube-Style Landscape Fullscreen Video Mode with 2.2s Auto-Hiding Shrunk Glass Control Pill
    if (isFullscreenVideo && state.playbackMode == PlaybackMode.VIDEO && player != null) {
        var showFsControls by remember { mutableStateOf(true) }
        var fsInteractionNonce by remember { mutableIntStateOf(0) }
        var seekFeedback by remember { mutableStateOf<String?>(null) }

        LaunchedEffect(showFsControls, state.isPlaying, fsInteractionNonce) {
            if (showFsControls && state.isPlaying) {
                delay(2200L)
                showFsControls = false
            }
        }

        LaunchedEffect(seekFeedback) {
            if (seekFeedback != null) {
                delay(700L)
                seekFeedback = null
            }
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
                .pointerInput(Unit) {
                    detectTapGestures(
                        onTap = {
                            showFsControls = !showFsControls
                            if (showFsControls) fsInteractionNonce++
                        },
                        onDoubleTap = { offset ->
                            val deltaMs = if (offset.x < size.width / 2f) -10_000L else 10_000L
                            val target = (player.currentPosition + deltaMs).coerceIn(0L, state.durationMs.coerceAtLeast(1L))
                            player.seekTo(target)
                            seekFeedback = if (deltaMs < 0) "« 10s" else "10s »"
                        }
                    )
                }
        ) {
            AndroidView(
                factory = { ctx -> PlayerView(ctx).apply { useController = false; this.player = player } },
                update = { it.player = player },
                modifier = Modifier.fillMaxSize()
            )

            if (state.isLoading) {
                CircularProgressIndicator(modifier = Modifier.align(Alignment.Center), color = palette.primaryText)
            }

            // Double-tap +/-10s feedback pill
            AnimatedVisibility(
                visible = seekFeedback != null,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier.align(Alignment.Center)
            ) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = Color.Black.copy(alpha = 0.65f),
                    border = BorderStroke(1.dp, palette.glassBorder)
                ) {
                    Text(
                        text = seekFeedback.orEmpty(),
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp),
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White
                    )
                }
            }

            // Auto-hiding top bar + compact shrunk bottom frosted-glass control pill
            AnimatedVisibility(
                visible = showFsControls,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier.fillMaxSize()
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.28f))
                        .padding(horizontal = 24.dp, vertical = 14.dp)
                ) {
                    // Top Row: Title + Quick Speed/Resolution + Exit Fullscreen
                    Row(
                        modifier = Modifier.align(Alignment.TopCenter).fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            IconButton(onClick = { onSetFullscreenVideo(false) }) {
                                Icon(Icons.Default.KeyboardArrowDown, contentDescription = "Exit fullscreen", tint = Color.White, modifier = Modifier.size(28.dp))
                            }
                            Text(
                                text = activeItem?.title ?: "",
                                style = MaterialTheme.typography.titleSmall,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Box {
                                QuickActionPill(
                                    icon = Icons.Default.Speed,
                                    label = "${formatSpeed(state.playbackSpeed)}x",
                                    active = state.playbackSpeed != 1.0f,
                                    onClick = {
                                        fsInteractionNonce++
                                        showSpeedMenu = true
                                    }
                                )
                                DropdownMenu(expanded = showSpeedMenu, onDismissRequest = { showSpeedMenu = false }, containerColor = palette.elevatedSurface) {
                                    listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 1.75f, 2.0f).forEach { spd ->
                                        DropdownMenuItem(
                                            text = { Text("${formatSpeed(spd)}x", color = if (state.playbackSpeed == spd) palette.primaryAccent else palette.primaryText) },
                                            onClick = { showSpeedMenu = false; fsInteractionNonce++; PlaybackCoordinator.setPlaybackSpeed(spd) }
                                        )
                                    }
                                }
                            }
                            Box {
                                QuickActionPill(
                                    icon = Icons.Default.Tune,
                                    label = "${state.maxResolution}p",
                                    active = false,
                                    onClick = {
                                        fsInteractionNonce++
                                        showQualityMenu = true
                                    }
                                )
                                DropdownMenu(expanded = showQualityMenu, onDismissRequest = { showQualityMenu = false }, containerColor = palette.elevatedSurface) {
                                    listOf(360, 480, 720, 1080, 1440, 2160).forEach { h ->
                                        DropdownMenuItem(
                                            text = { Text("${h}p", color = if (state.maxResolution == h) palette.primaryAccent else palette.primaryText) },
                                            onClick = { showQualityMenu = false; fsInteractionNonce++; PlaybackCoordinator.setMaxResolution(h) }
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Compact Shrunk Frosted-Glass Control Pill at Bottom Center
                    val fsDuration = state.durationMs.coerceAtLeast(1L)
                    val fsSliderPos = if (state.isLive) 1f else (state.positionMs.toFloat() / fsDuration.toFloat()).coerceIn(0f, 1f)
                    Surface(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .widthIn(max = 640.dp)
                            .fillMaxWidth(0.78f)
                            .shadow(16.dp, RoundedCornerShape(24.dp)),
                        shape = RoundedCornerShape(24.dp),
                        color = palette.elevatedSurface.copy(alpha = 0.78f),
                        border = BorderStroke(1.dp, palette.glassBorder)
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(if (state.isLive) "LIVE" else formatClock(state.positionMs), style = MaterialTheme.typography.labelSmall, color = palette.primaryText)
                                Slider(
                                    value = fsSliderPos,
                                    onValueChange = { frac ->
                                        fsInteractionNonce++
                                        if (!state.isLive && state.durationMs > 0L) player.seekTo((frac * state.durationMs).toLong())
                                    },
                                    modifier = Modifier.weight(1f).height(22.dp),
                                    colors = SliderDefaults.colors(
                                        thumbColor = palette.progressBar,
                                        activeTrackColor = palette.progressBar,
                                        inactiveTrackColor = palette.glassBorder
                                    )
                                )
                                Text(if (state.isLive) "" else formatClock(state.durationMs), style = MaterialTheme.typography.labelSmall, color = palette.secondaryText)
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    IconButton(onClick = { fsInteractionNonce++; PlaybackCoordinator.skipPrevious() }, modifier = Modifier.size(36.dp)) {
                                        Icon(Icons.Default.SkipPrevious, contentDescription = "Previous", tint = palette.primaryText, modifier = Modifier.size(22.dp))
                                    }
                                    Surface(
                                        modifier = Modifier.size(40.dp).clip(CircleShape).clickable {
                                            fsInteractionNonce++
                                            if (player.isPlaying) player.pause() else player.play()
                                        },
                                        shape = CircleShape,
                                        color = palette.controlHighlight,
                                        border = BorderStroke(1.dp, palette.glassBorder)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(if (state.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow, contentDescription = "Play/Pause", tint = palette.primaryText, modifier = Modifier.size(22.dp))
                                        }
                                    }
                                    IconButton(onClick = { fsInteractionNonce++; PlaybackCoordinator.skipNext() }, enabled = state.hasNext, modifier = Modifier.size(36.dp)) {
                                        Icon(Icons.Default.SkipNext, contentDescription = "Next", tint = if (state.hasNext) palette.primaryText else palette.secondaryText.copy(alpha = 0.4f), modifier = Modifier.size(22.dp))
                                    }
                                }
                                // Clear Exit Fullscreen Button to Return to Normal Mode
                                Surface(
                                    modifier = Modifier.clip(RoundedCornerShape(50)).clickable { onSetFullscreenVideo(false) },
                                    shape = RoundedCornerShape(50),
                                    color = palette.primaryText.copy(alpha = 0.14f),
                                    border = BorderStroke(1.dp, palette.glassBorder)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(Icons.Default.FullscreenExit, contentDescription = "Exit Fullscreen", tint = palette.primaryText, modifier = Modifier.size(18.dp))
                                        Text("Normal", style = MaterialTheme.typography.labelSmall, color = palette.primaryText)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        return
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(palette.atmosphereTop, palette.atmosphereMid, palette.background)))
            .pointerInput(Unit) {
                detectVerticalDragGestures(
                    onDragStart = { totalDragY = 0f },
                    onDragEnd = {
                        if (totalDragY > 120f) onCollapse()
                        totalDragY = 0f
                    },
                    onVerticalDrag = { _, dragAmount ->
                        if (dragAmount > 0f) totalDragY += dragAmount
                    }
                )
            }
    ) {
        // Blurred current artwork backdrop with smooth crossfade
        AnimatedContent(
            targetState = activeItem?.thumbnailUrl,
            transitionSpec = { fadeIn() togetherWith fadeOut() },
            label = "playerBackdrop"
        ) { thumbUrl ->
            if (!thumbUrl.isNullOrBlank()) {
                val blurMod = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    Modifier.fillMaxSize().blur(52.dp, BlurredEdgeTreatment.Unbounded)
                } else {
                    Modifier.fillMaxSize()
                }
                AsyncImage(model = thumbUrl, contentDescription = null, contentScale = ContentScale.Crop, modifier = blurMod)
            }
        }

        // Dynamic readability overlay
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colorStops = arrayOf(
                            0.00f to palette.atmosphereTop.copy(alpha = 0.52f),
                            0.45f to palette.atmosphereMid.copy(alpha = 0.56f),
                            0.78f to palette.background.copy(alpha = 0.84f),
                            1.00f to palette.background.copy(alpha = 0.96f)
                        )
                    )
                )
        )

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 20.dp, vertical = 12.dp)
        ) {
            val isTabletLandscape = maxWidth >= 720.dp && maxWidth > maxHeight
            val isTabletPortrait = maxWidth >= 600.dp && !isTabletLandscape

            Column(
                modifier = Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
            // Top bar: Collapse + Title + PiP + Queue
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onCollapse) {
                    Icon(Icons.Default.KeyboardArrowDown, contentDescription = "Collapse player", tint = palette.primaryText, modifier = Modifier.size(30.dp))
                }
                Text(
                    text = if (state.playbackMode == PlaybackMode.AUDIO) "Atmosphere" else "Now Playing",
                    style = MaterialTheme.typography.titleSmall,
                    color = palette.primaryText.copy(alpha = 0.90f)
                )
                Row {
                    if (state.playbackMode == PlaybackMode.VIDEO) {
                        IconButton(onClick = onEnterPip) {
                            Icon(Icons.Default.PictureInPictureAlt, contentDescription = "Picture in Picture", tint = palette.primaryText, modifier = Modifier.size(20.dp))
                        }
                    }
                    IconButton(onClick = { showQueueDialog = true }) {
                        Icon(Icons.AutoMirrored.Filled.QueueMusic, contentDescription = "Queue", tint = palette.primaryText, modifier = Modifier.size(22.dp))
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            // Scrollable Quick-Control Frosted Pill Strip (Audio/Video, Lyrics, Speed, Bitrate/Quality, EQ, Download, Save)
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                QuickActionPill(
                    icon = if (state.playbackMode == PlaybackMode.AUDIO) Icons.Default.Videocam else Icons.Default.Headphones,
                    label = if (state.playbackMode == PlaybackMode.AUDIO) "Video" else "Audio",
                    active = state.playbackMode == PlaybackMode.AUDIO,
                    onClick = { PlaybackCoordinator.togglePlaybackMode() }
                )
                QuickActionPill(
                    icon = Icons.Default.Lyrics,
                    label = "Lyrics",
                    active = showLyrics,
                    onClick = { showLyrics = !showLyrics }
                )
                // Playback Speed Selector
                Box {
                    QuickActionPill(
                        icon = Icons.Default.Speed,
                        label = "${formatSpeed(state.playbackSpeed)}x",
                        active = state.playbackSpeed != 1.0f,
                        onClick = { showSpeedMenu = true }
                    )
                    DropdownMenu(
                        expanded = showSpeedMenu,
                        onDismissRequest = { showSpeedMenu = false },
                        containerColor = palette.elevatedSurface
                    ) {
                        listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 1.75f, 2.0f).forEach { spd ->
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        "${formatSpeed(spd)}x",
                                        color = if (state.playbackSpeed == spd) palette.primaryAccent else palette.primaryText,
                                        fontWeight = if (state.playbackSpeed == spd) FontWeight.Bold else FontWeight.Normal
                                    )
                                },
                                onClick = {
                                    showSpeedMenu = false
                                    PlaybackCoordinator.setPlaybackSpeed(spd)
                                }
                            )
                        }
                    }
                }
                // Audio Bitrate (Audio mode) OR Video Resolution (Video mode)
                Box {
                    val qualityLabel = if (state.playbackMode == PlaybackMode.AUDIO) {
                        "${state.targetAudioBitrateKbps}k"
                    } else {
                        "${state.maxResolution}p"
                    }
                    QuickActionPill(
                        icon = Icons.Default.Tune,
                        label = qualityLabel,
                        active = false,
                        onClick = { showQualityMenu = true }
                    )
                    DropdownMenu(
                        expanded = showQualityMenu,
                        onDismissRequest = { showQualityMenu = false },
                        containerColor = palette.elevatedSurface
                    ) {
                        if (state.playbackMode == PlaybackMode.AUDIO) {
                            listOf(64, 96, 128, 160, 192, 256, 320).forEach { kbps ->
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            "$kbps kbps",
                                            color = if (state.targetAudioBitrateKbps == kbps) palette.primaryAccent else palette.primaryText,
                                            fontWeight = if (state.targetAudioBitrateKbps == kbps) FontWeight.Bold else FontWeight.Normal
                                        )
                                    },
                                    onClick = {
                                        showQualityMenu = false
                                        PlaybackCoordinator.setTargetAudioBitrate(kbps)
                                    }
                                )
                            }
                        } else {
                            listOf(360, 480, 720, 1080, 1440, 2160).forEach { h ->
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            "${h}p",
                                            color = if (state.maxResolution == h) palette.primaryAccent else palette.primaryText,
                                            fontWeight = if (state.maxResolution == h) FontWeight.Bold else FontWeight.Normal
                                        )
                                    },
                                    onClick = {
                                        showQualityMenu = false
                                        PlaybackCoordinator.setMaxResolution(h)
                                    }
                                )
                            }
                        }
                    }
                }
                QuickActionPill(
                    icon = Icons.Default.Equalizer,
                    label = "EQ",
                    active = state.equalizerState.isEnabled,
                    onClick = { showEqualizer = true }
                )
                Box {
                    QuickActionPill(
                        icon = Icons.Default.Download,
                        label = "Save",
                        active = false,
                        onClick = { showDownloadMenu = true }
                    )
                    DropdownMenu(
                        expanded = showDownloadMenu,
                        onDismissRequest = { showDownloadMenu = false },
                        containerColor = palette.elevatedSurface
                    ) {
                        DropdownMenuItem(
                            text = { Text("Download Audio (.m4a/.opus)", color = palette.primaryText) },
                            onClick = {
                                showDownloadMenu = false
                                activeItem?.let { onRequestDownload(it, "AUDIO") }
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Download Video (.mp4)", color = palette.primaryText) },
                            onClick = {
                                showDownloadMenu = false
                                activeItem?.let { onRequestDownload(it, "VIDEO") }
                            }
                        )
                    }
                }
                QuickActionPill(
                    icon = Icons.Default.BookmarkAdd,
                    label = "Playlist",
                    active = false,
                    onClick = { showPlaylistPicker = true }
                )
                Box {
                    val sleepSec = state.sleepTimerRemainingSec
                    val sleepLabel = when {
                        sleepSec == -1 -> "End"
                        sleepSec > 0 -> "${(sleepSec + 59) / 60}m"
                        else -> "Sleep"
                    }
                    QuickActionPill(
                        icon = Icons.Default.Bedtime,
                        label = sleepLabel,
                        active = sleepSec != 0,
                        onClick = { showSleepMenu = true }
                    )
                    DropdownMenu(
                        expanded = showSleepMenu,
                        onDismissRequest = { showSleepMenu = false },
                        containerColor = palette.elevatedSurface
                    ) {
                        listOf(
                            0 to "Off",
                            15 to "15 minutes",
                            30 to "30 minutes",
                            45 to "45 minutes",
                            60 to "60 minutes",
                            -1 to "End of track"
                        ).forEach { (mins, title) ->
                            DropdownMenuItem(
                                text = { Text(title, color = palette.primaryText) },
                                onClick = {
                                    showSleepMenu = false
                                    PlaybackCoordinator.setSleepTimerMinutes(mins)
                                }
                            )
                        }
                    }
                }
                QuickActionPill(
                    icon = Icons.Default.Share,
                    label = "Share",
                    active = false,
                    onClick = {
                        activeItem?.let { item ->
                            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_SUBJECT, item.title)
                                putExtra(Intent.EXTRA_TEXT, "${item.title}\n${UrlSanitizer.stripTrackingParams(item.url)}")
                            }
                            context.startActivity(Intent.createChooser(shareIntent, "Share via"))
                        }
                    }
                )
            }

            state.qualityDowngradeMessage?.let { msg ->
                Spacer(modifier = Modifier.height(8.dp))
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            PlaybackCoordinator.dismissQualityDowngradeNotice()
                            onCollapse()
                            onOpenSettings()
                        },
                    shape = RoundedCornerShape(14.dp),
                    color = palette.elevatedSurface.copy(alpha = 0.90f),
                    border = BorderStroke(1.dp, palette.primaryAccent.copy(alpha = 0.6f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(msg, modifier = Modifier.weight(1f), style = MaterialTheme.typography.labelSmall, color = palette.primaryText)
                        IconButton(
                            onClick = { PlaybackCoordinator.dismissQualityDowngradeNotice() },
                            modifier = Modifier.size(24.dp)
                        ) {
                            Icon(Icons.Default.Close, contentDescription = "Dismiss", tint = palette.secondaryText, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Centerpiece: Floating Artwork / Video / Animated Live Lyrics / Error Card
            Box(modifier = Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                when {
                    state.isRetryExhausted -> {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(20.dp),
                            color = palette.elevatedSurface.copy(alpha = 0.90f),
                            border = BorderStroke(1.dp, palette.error)
                        ) {
                            Column(modifier = Modifier.padding(22.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Icon(Icons.Default.ErrorOutline, contentDescription = null, tint = palette.error, modifier = Modifier.size(36.dp))
                                Text(state.errorMessage ?: "Stream interrupted", style = MaterialTheme.typography.titleMedium, color = palette.primaryText, textAlign = TextAlign.Center)
                                state.errorDetail?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = palette.secondaryText, textAlign = TextAlign.Center) }
                                Button(
                                    onClick = { PlaybackCoordinator.retryCurrent() },
                                    colors = ButtonDefaults.buttonColors(containerColor = palette.primaryAccent, contentColor = palette.background),
                                    shape = RoundedCornerShape(14.dp)
                                ) {
                                    Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.size(6.dp))
                                    Text("Retry")
                                }
                            }
                        }
                    }

                    showLyrics -> {
                        LiveLyricsPanel(
                            lyricsState = lyricsState,
                            positionMs = state.positionMs,
                            onSeekTo = { ms -> player?.seekTo(ms) },
                            modifier = Modifier.fillMaxSize()
                        )
                    }

                    state.playbackMode == PlaybackMode.VIDEO && player != null -> {
                        var portraitSeekFeedback by remember { mutableStateOf<String?>(null) }
                        LaunchedEffect(portraitSeekFeedback) {
                            if (portraitSeekFeedback != null) {
                                delay(650L)
                                portraitSeekFeedback = null
                            }
                        }
                        Box(
                            modifier = Modifier
                                .widthIn(max = 640.dp)
                                .fillMaxWidth()
                                .aspectRatio(16f / 9f)
                                .shadow(18.dp, RoundedCornerShape(18.dp))
                                .clip(RoundedCornerShape(18.dp))
                                .border(1.dp, palette.glassBorder, RoundedCornerShape(18.dp))
                                .background(Color.Black)
                                .pointerInput(Unit) {
                                    detectTapGestures(
                                        onDoubleTap = { offset ->
                                            val deltaMs = if (offset.x < size.width / 2f) -10_000L else 10_000L
                                            val target = (player.currentPosition + deltaMs).coerceIn(0L, state.durationMs.coerceAtLeast(1L))
                                            player.seekTo(target)
                                            portraitSeekFeedback = if (deltaMs < 0) "« 10s" else "10s »"
                                        }
                                    )
                                }
                        ) {
                            AndroidView(
                                factory = { ctx -> PlayerView(ctx).apply { useController = false; this.player = player } },
                                update = { it.player = player },
                                modifier = Modifier.fillMaxSize()
                            )
                            if (state.isLoading) {
                                CircularProgressIndicator(modifier = Modifier.align(Alignment.Center), color = palette.primaryText)
                            }
                            if (portraitSeekFeedback != null) {
                                Surface(
                                    modifier = Modifier.align(Alignment.Center),
                                    shape = RoundedCornerShape(50),
                                    color = Color.Black.copy(alpha = 0.65f)
                                ) {
                                    Text(portraitSeekFeedback.orEmpty(), modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp), color = Color.White, style = MaterialTheme.typography.labelLarge)
                                }
                            }
                            // Crisp Fullscreen Button on Bottom-Right Corner of Video
                            Surface(
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .padding(10.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { onSetFullscreenVideo(true) },
                                shape = RoundedCornerShape(12.dp),
                                color = Color.Black.copy(alpha = 0.62f),
                                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.28f))
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(Icons.Default.Fullscreen, contentDescription = "Fullscreen", tint = Color.White, modifier = Modifier.size(18.dp))
                                    Text("Full", style = MaterialTheme.typography.labelSmall, color = Color.White)
                                }
                            }
                        }
                    }

                    else -> {
                        var artDragX by remember { mutableFloatStateOf(0f) }
                        val animatedArtOffsetX by animateFloatAsState(
                            targetValue = artDragX.coerceIn(-120f, 120f),
                            animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                            label = "artSwipeOffset"
                        )
                        AnimatedContent(
                            targetState = activeItem?.thumbnailUrl,
                            transitionSpec = { fadeIn() togetherWith fadeOut() },
                            label = "artworkCrossfade"
                        ) { thumbUrl ->
                            Box(
                                modifier = Modifier
                                    .widthIn(max = if (isTabletLandscape) 380.dp else 360.dp)
                                    .heightIn(max = if (isTabletLandscape) 380.dp else 360.dp)
                                    .fillMaxWidth(0.82f)
                                    .aspectRatio(1f)
                                    .offset { IntOffset(animatedArtOffsetX.roundToInt(), 0) }
                                    .pointerInput(state.hasNext, state.hasPrevious) {
                                        detectHorizontalDragGestures(
                                            onDragEnd = {
                                                if (artDragX < -90f && state.hasNext) {
                                                    PlaybackCoordinator.skipNext()
                                                } else if (artDragX > 90f) {
                                                    PlaybackCoordinator.skipPrevious()
                                                }
                                                artDragX = 0f
                                            },
                                            onDragCancel = { artDragX = 0f },
                                            onHorizontalDrag = { _, dragAmount -> artDragX += dragAmount }
                                        )
                                    }
                                    .shadow(24.dp, RoundedCornerShape(20.dp))
                                    .clip(RoundedCornerShape(20.dp))
                                    .background(palette.elevatedSurface)
                                    .border(1.dp, palette.glassBorder, RoundedCornerShape(20.dp)),
                                contentAlignment = Alignment.Center
                            ) {
                                if (!thumbUrl.isNullOrBlank()) {
                                    AsyncImage(model = thumbUrl, contentDescription = activeItem?.title, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                                }
                                if (state.isLoading) CircularProgressIndicator(color = palette.primaryText)
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Wide Frosted-Glass Control Pill: Title, Channel + Subscribe Pill, Slider, Controls, & Swipe-Up Related Songs
            val relatedSongs = state.currentDetails?.relatedItems.orEmpty()
            var pillDragY by remember { mutableFloatStateOf(0f) }
            val glassPillGradient = Brush.verticalGradient(
                listOf(
                    palette.elevatedSurface.copy(alpha = 0.80f),
                    palette.background.copy(alpha = 0.88f)
                )
            )

            Box(
                modifier = Modifier
                    .widthIn(max = 580.dp)
                    .fillMaxWidth()
                    .shadow(20.dp, RoundedCornerShape(28.dp))
                    .clip(RoundedCornerShape(28.dp))
                    .background(glassPillGradient)
                    .border(
                        width = 1.dp,
                        brush = Brush.verticalGradient(
                            listOf(
                                palette.primaryText.copy(alpha = 0.28f),
                                palette.glassBorder.copy(alpha = 0.14f)
                            )
                        ),
                        shape = RoundedCornerShape(28.dp)
                    )
                    .pointerInput(showRelatedSheet) {
                        detectVerticalDragGestures(
                            onDragStart = { pillDragY = 0f },
                            onDragEnd = {
                                if (pillDragY < -55f) showRelatedSheet = true
                                else if (pillDragY > 55f && showRelatedSheet) showRelatedSheet = false
                                pillDragY = 0f
                            },
                            onVerticalDrag = { _, dragAmount -> pillDragY += dragAmount }
                        )
                    }
                    .padding(horizontal = 18.dp, vertical = 14.dp)
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = activeItem?.title ?: "Nothing playing",
                        style = MaterialTheme.typography.titleLarge.copy(fontFamily = FontFamily.Serif),
                        color = palette.primaryText,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(6.dp))

                    // Tappable Channel Name + Clear Dedicated Subscribe Button!
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = activeItem?.uploaderName ?: "",
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.secondaryText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .weight(1f, fill = false)
                                .clickable(enabled = channelUrl != null) {
                                    if (channelUrl != null && activeItem != null) {
                                        onCollapse()
                                        onOpenChannel(channelUrl, activeItem.uploaderName)
                                    }
                                }
                        )
                        if (channelUrl != null && activeItem != null) {
                            Spacer(modifier = Modifier.width(10.dp))
                            Surface(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .clickable {
                                        scope.launch {
                                            if (isSubscribed) store.removeSubscription(channelUrl)
                                            else store.upsertSubscription(
                                                SubscriptionEntity(
                                                    channelUrl = channelUrl,
                                                    name = activeItem.uploaderName.ifBlank { "Channel" },
                                                    avatarUrl = state.currentDetails?.uploaderAvatarUrl
                                                )
                                            )
                                        }
                                    },
                                shape = RoundedCornerShape(50),
                                color = if (isSubscribed) palette.cardBackground else palette.primaryAccent,
                                border = BorderStroke(1.dp, palette.primaryAccent)
                            ) {
                                Text(
                                    text = if (isSubscribed) "Subscribed ✓" else "Subscribe",
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isSubscribed) palette.primaryText else palette.background
                                )
                            }
                        }
                    }

                    if (state.actualAudioBitrateKbps > 0 || state.activeResolutionLabel.isNotBlank()) {
                        Spacer(modifier = Modifier.height(4.dp))
                        val qualityText = if (state.playbackMode == PlaybackMode.AUDIO && state.actualAudioBitrateKbps > 0) {
                            "Audio ${state.actualAudioBitrateKbps} kbps • ${formatSpeed(state.playbackSpeed)}x"
                        } else {
                            "${state.activeResolutionLabel} • ${formatSpeed(state.playbackSpeed)}x"
                        }
                        Text(qualityText, style = MaterialTheme.typography.labelSmall, color = palette.secondaryText.copy(alpha = 0.75f))
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    // Seekbar
                    val duration = state.durationMs.coerceAtLeast(1L)
                    val sliderPos = if (state.isLive) 1f else (state.positionMs.toFloat() / duration.toFloat()).coerceIn(0f, 1f)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(if (state.isLive) "LIVE" else formatClock(state.positionMs), style = MaterialTheme.typography.labelSmall, color = palette.secondaryText)
                        Slider(
                            value = sliderPos,
                            onValueChange = { frac -> if (!state.isLive && state.durationMs > 0L) player?.seekTo((frac * state.durationMs).toLong()) },
                            modifier = Modifier.weight(1f).height(28.dp),
                            colors = SliderDefaults.colors(
                                thumbColor = palette.progressBar,
                                activeTrackColor = palette.progressBar,
                                inactiveTrackColor = palette.glassBorder
                            )
                        )
                        Text(if (state.isLive) "" else formatClock(state.durationMs), style = MaterialTheme.typography.labelSmall, color = palette.secondaryText)
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    // Transport Controls: Shuffle | Previous (always enabled: restarts or skips back) | Play/Pause | Next | Repeat
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = { PlaybackCoordinator.toggleShuffle() }) {
                            Icon(Icons.Default.Shuffle, contentDescription = "Shuffle", tint = if (state.isShuffleEnabled) palette.primaryAccent else palette.secondaryText, modifier = Modifier.size(21.dp))
                        }
                        IconButton(onClick = { PlaybackCoordinator.skipPrevious() }) {
                            Icon(Icons.Default.SkipPrevious, contentDescription = "Previous", tint = palette.primaryText, modifier = Modifier.size(28.dp))
                        }
                        Surface(
                            modifier = Modifier.size(58.dp).clip(CircleShape).clickable { if (player?.isPlaying == true) player.pause() else player?.play() },
                            shape = CircleShape,
                            color = palette.controlHighlight,
                            border = BorderStroke(1.dp, palette.glassBorder)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(if (state.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow, contentDescription = "Play/Pause", tint = palette.primaryText, modifier = Modifier.size(28.dp))
                            }
                        }
                        IconButton(onClick = { PlaybackCoordinator.skipNext() }, enabled = state.hasNext) {
                            Icon(Icons.Default.SkipNext, contentDescription = "Next", tint = if (state.hasNext) palette.primaryText else palette.secondaryText.copy(alpha = 0.4f), modifier = Modifier.size(28.dp))
                        }
                        IconButton(onClick = { PlaybackCoordinator.cycleRepeatMode() }) {
                            Icon(
                                imageVector = if (state.repeatMode == RepeatMode.ONE) Icons.Default.RepeatOne else Icons.Default.Repeat,
                                contentDescription = "Repeat",
                                tint = if (state.repeatMode != RepeatMode.OFF) palette.primaryAccent else palette.secondaryText,
                                modifier = Modifier.size(21.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    // Clickable / Swipe-Up Handle Pill for Related Songs
                    Surface(
                        modifier = Modifier.clip(RoundedCornerShape(50)).clickable { showRelatedSheet = !showRelatedSheet },
                        shape = RoundedCornerShape(50),
                        color = palette.primaryText.copy(alpha = 0.10f),
                        border = BorderStroke(1.dp, palette.glassBorder)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = if (showRelatedSheet) Icons.Default.KeyboardArrowDown else Icons.Default.KeyboardArrowUp,
                                contentDescription = "Toggle Related Songs",
                                tint = palette.primaryAccent,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = if (showRelatedSheet) "Hide Related" else "Up Next & Related (${relatedSongs.size})",
                                style = MaterialTheme.typography.labelMedium,
                                color = palette.primaryText
                            )
                        }
                    }

                    AnimatedVisibility(
                        visible = showRelatedSheet,
                        enter = expandVertically() + fadeIn(),
                        exit = shrinkVertically() + fadeOut()
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(top = 12.dp).height(205.dp)
                        ) {
                            if (relatedSongs.isEmpty()) {
                                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                    Text("No related songs available yet.", style = MaterialTheme.typography.bodySmall, color = palette.secondaryText)
                                }
                            } else {
                                LazyColumn(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    items(relatedSongs.take(15), key = { it.url }) { rel ->
                                        Surface(
                                            modifier = Modifier.fillMaxWidth().clickable {
                                                PlaybackCoordinator.playVideo(rel)
                                                showRelatedSheet = false
                                            },
                                            shape = RoundedCornerShape(14.dp),
                                            color = palette.cardBackground.copy(alpha = 0.76f),
                                            border = BorderStroke(1.dp, palette.glassBorder)
                                        ) {
                                            Row(modifier = Modifier.padding(8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                                AsyncImage(model = rel.thumbnailUrl, contentDescription = rel.title, contentScale = ContentScale.Crop, modifier = Modifier.size(52.dp, 40.dp).clip(RoundedCornerShape(8.dp)))
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(rel.title, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyMedium, color = palette.primaryText)
                                                    Text(rel.uploaderName, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.labelSmall, color = palette.secondaryText)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(4.dp))
            }
        }
    }

    if (showEqualizer) {
        EqualizerDialog(state = state.equalizerState, onDismiss = { showEqualizer = false })
    }

    if (showQueueDialog) {
        AlertDialog(
            onDismissRequest = { showQueueDialog = false },
            containerColor = palette.elevatedSurface,
            title = { Text("Up Next (${state.queue.size})", color = palette.primaryText) },
            text = {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    itemsIndexed(state.queue) { index, item ->
                        val isCurrent = index == state.currentIndex
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (isCurrent) palette.controlHighlight else Color.Transparent)
                                .clickable {
                                    PlaybackCoordinator.selectQueueIndex(index)
                                    showQueueDialog = false
                                }
                                .padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(item.title, maxLines = 1, overflow = TextOverflow.Ellipsis, color = palette.primaryText, fontWeight = if (isCurrent) FontWeight.SemiBold else FontWeight.Normal)
                                Text(item.uploaderName, maxLines = 1, style = MaterialTheme.typography.labelSmall, color = palette.secondaryText)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showQueueDialog = false }) { Text("Close", color = palette.primaryAccent) }
            }
        )
    }

    if (showPlaylistPicker && activeItem != null) {
        AlertDialog(
            onDismissRequest = { showPlaylistPicker = false },
            containerColor = palette.elevatedSurface,
            title = { Text("Save to Playlist", color = palette.primaryText) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Surface(
                        modifier = Modifier.fillMaxWidth().clickable {
                            scope.launch {
                                val existing = playlists.firstOrNull { it.name.equals("Saved for Later", ignoreCase = true) }
                                val plId = existing?.id ?: store.createPlaylist("Saved for Later")
                                store.addVideoToPlaylist(
                                    plId,
                                    PlaylistItemEntity(
                                        playlistId = plId,
                                        videoUrl = activeItem.url,
                                        positionIndex = 0,
                                        title = activeItem.title,
                                        uploaderName = activeItem.uploaderName,
                                        thumbnailUrl = activeItem.thumbnailUrl,
                                        durationSeconds = activeItem.durationSeconds
                                    )
                                )
                            }
                            showPlaylistPicker = false
                        },
                        shape = RoundedCornerShape(12.dp),
                        color = palette.controlHighlight,
                        border = BorderStroke(1.dp, palette.primaryAccent)
                    ) {
                        Text("Saved for Later", modifier = Modifier.padding(12.dp), color = palette.primaryText, fontWeight = FontWeight.Bold)
                    }
                    playlists.filterNot { it.name.equals("Saved for Later", ignoreCase = true) }.forEach { pl ->
                        Surface(
                            modifier = Modifier.fillMaxWidth().clickable {
                                scope.launch {
                                    store.addVideoToPlaylist(
                                        pl.id,
                                        PlaylistItemEntity(
                                            playlistId = pl.id,
                                            videoUrl = activeItem.url,
                                            positionIndex = 0,
                                            title = activeItem.title,
                                            uploaderName = activeItem.uploaderName,
                                            thumbnailUrl = activeItem.thumbnailUrl,
                                            durationSeconds = activeItem.durationSeconds
                                        )
                                    )
                                }
                                showPlaylistPicker = false
                            },
                            shape = RoundedCornerShape(12.dp),
                            color = palette.cardBackground,
                            border = BorderStroke(1.dp, palette.glassBorder)
                        ) {
                            Text("Add to ${pl.name}", modifier = Modifier.padding(12.dp), color = palette.primaryText)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showPlaylistPicker = false }) { Text("Done", color = palette.primaryAccent) }
            }
        )
    }
}

@Composable
private fun QuickActionPill(
    icon: ImageVector,
    label: String,
    active: Boolean,
    onClick: () -> Unit
) {
    val palette = LocalAmbientPalette.current
    Surface(
        modifier = Modifier.clip(RoundedCornerShape(50)).clickable(onClick = onClick),
        shape = RoundedCornerShape(50),
        color = if (active) palette.controlHighlight else palette.glassOverlay,
        border = BorderStroke(1.dp, if (active) palette.primaryAccent else palette.glassBorder)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(icon, contentDescription = label, tint = if (active) palette.primaryAccent else palette.primaryText, modifier = Modifier.size(16.dp))
            Text(label, style = MaterialTheme.typography.labelSmall, color = palette.primaryText)
        }
    }
}

private fun formatSpeed(speed: Float): String {
    return if (speed == speed.toInt().toFloat()) "${speed.toInt()}.0" else speed.toString()
}

private fun formatClock(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val mins = totalSec / 60L
    val secs = totalSec % 60L
    return "%d:%02d".format(mins, secs)
}
