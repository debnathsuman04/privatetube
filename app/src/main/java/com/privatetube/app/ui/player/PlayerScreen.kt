package com.privatetube.app.ui.player

import android.os.Build
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.unit.IntOffset
import kotlin.math.roundToInt
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Equalizer
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Lyrics
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PictureInPictureAlt
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.RepeatOne
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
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
import com.privatetube.app.data.preferences.AppSettingsState
import com.privatetube.app.data.preferences.PlaybackPreferences
import com.privatetube.app.domain.model.VideoSummary
import com.privatetube.app.player.PlaybackCoordinator
import com.privatetube.app.player.PlaybackMode
import com.privatetube.app.player.PlayerUiState
import com.privatetube.app.player.RepeatMode
import com.privatetube.app.ui.theme.LocalAmbientPalette
import kotlinx.coroutines.launch

@OptIn(UnstableApi::class)
@Composable
fun PlayerScreen(
    state: PlayerUiState,
    player: Player?,
    isInPipMode: Boolean,
    onCollapse: () -> Unit,
    onEnterPip: () -> Unit,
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
    var showRelatedSheet by remember { mutableStateOf(false) }
    var totalDragY by remember { mutableFloatStateOf(0f) }

    val activeItem = state.currentItem
    val isSubscribed = remember(subscriptions, activeItem?.uploaderUrl) {
        val chUrl = activeItem?.uploaderUrl ?: state.currentDetails?.uploaderUrl
        chUrl != null && subscriptions.any { it.channelUrl == chUrl }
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
        // Enlarged Gaussian-blurred current artwork backdrop with smooth crossfade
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
                AsyncImage(
                    model = thumbUrl,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = blurMod
                )
            }
        }

        // Dynamic colour overlay derived from extracted palette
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

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 24.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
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

            // Frosted circular effect buttons
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
                FrostedCircleButton(
                    icon = if (state.playbackMode == PlaybackMode.AUDIO) Icons.Default.Videocam else Icons.Default.Headphones,
                    contentDescription = "Toggle Audio/Video",
                    active = state.playbackMode == PlaybackMode.AUDIO,
                    onClick = { PlaybackCoordinator.togglePlaybackMode() }
                )
                FrostedCircleButton(
                    icon = Icons.Default.Lyrics,
                    contentDescription = "Live Lyrics",
                    active = showLyrics,
                    onClick = { showLyrics = !showLyrics }
                )
                FrostedCircleButton(
                    icon = Icons.Default.Equalizer,
                    contentDescription = "Equalizer",
                    active = state.equalizerState.isEnabled,
                    onClick = { showEqualizer = true }
                )
                Box {
                    FrostedCircleButton(
                        icon = Icons.Default.Download,
                        contentDescription = "Download",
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
                FrostedCircleButton(
                    icon = if (isSubscribed) Icons.Default.Check else Icons.Default.BookmarkAdd,
                    contentDescription = "Save or Subscribe",
                    active = isSubscribed,
                    onClick = { showPlaylistPicker = true }
                )
            }

            Spacer(modifier = Modifier.height(22.dp))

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
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(16f / 9f)
                                .shadow(18.dp, RoundedCornerShape(18.dp))
                                .clip(RoundedCornerShape(18.dp))
                                .border(1.dp, palette.glassBorder, RoundedCornerShape(18.dp))
                                .background(palette.background)
                        ) {
                            AndroidView(
                                factory = { ctx -> PlayerView(ctx).apply { useController = false; this.player = player } },
                                update = { it.player = player },
                                modifier = Modifier.fillMaxSize()
                            )
                            if (state.isLoading) CircularProgressIndicator(modifier = Modifier.align(Alignment.Center), color = palette.primaryText)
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
                                    .fillMaxWidth(0.84f)
                                    .aspectRatio(1f)
                                    .offset { IntOffset(animatedArtOffsetX.roundToInt(), 0) }
                                    .pointerInput(state.hasNext, state.hasPrevious) {
                                        detectHorizontalDragGestures(
                                            onDragEnd = {
                                                if (artDragX < -90f && state.hasNext) {
                                                    PlaybackCoordinator.skipNext()
                                                } else if (artDragX > 90f && state.hasPrevious) {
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

            Spacer(modifier = Modifier.height(16.dp))

            // Wide Frosted-Glass Control Pill matching active ambient colours + Swipe-Up / Tap Related Songs
            val relatedSongs = state.currentDetails?.relatedItems.orEmpty()
            var pillDragY by remember { mutableFloatStateOf(0f) }
            val glassPillGradient = Brush.verticalGradient(
                listOf(
                    palette.elevatedSurface.copy(alpha = 0.78f),
                    palette.background.copy(alpha = 0.86f)
                )
            )

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .shadow(20.dp, RoundedCornerShape(28.dp))
                    .clip(RoundedCornerShape(28.dp))
                    .background(glassPillGradient)
                    .border(
                        width = 1.dp,
                        brush = Brush.verticalGradient(
                            listOf(
                                palette.primaryText.copy(alpha = 0.26f),
                                palette.glassBorder.copy(alpha = 0.14f)
                            )
                        ),
                        shape = RoundedCornerShape(28.dp)
                    )
                    .pointerInput(showRelatedSheet) {
                        detectVerticalDragGestures(
                            onDragStart = { pillDragY = 0f },
                            onDragEnd = {
                                if (pillDragY < -55f) {
                                    showRelatedSheet = true
                                } else if (pillDragY > 55f && showRelatedSheet) {
                                    showRelatedSheet = false
                                }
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
                    // Track Title, Channel & Quality
                    Text(
                        text = activeItem?.title ?: "Nothing playing",
                        style = MaterialTheme.typography.titleLarge.copy(fontFamily = FontFamily.Serif),
                        color = palette.primaryText,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = activeItem?.uploaderName ?: "",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.secondaryText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (state.actualAudioBitrateKbps > 0 || state.activeResolutionLabel.isNotBlank()) {
                        Spacer(modifier = Modifier.height(2.dp))
                        val qualityText = if (state.playbackMode == PlaybackMode.AUDIO && state.actualAudioBitrateKbps > 0) {
                            "Target: ${state.targetAudioBitrateKbps} kbps · Using: ${state.actualAudioBitrateKbps} kbps"
                        } else {
                            state.activeResolutionLabel
                        }
                        if (qualityText.isNotBlank()) {
                            Text(qualityText, style = MaterialTheme.typography.labelSmall, color = palette.secondaryText.copy(alpha = 0.72f))
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    // Sleek Timeline Slider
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

                    Spacer(modifier = Modifier.height(8.dp))

                    // Minimalist Transport Controls inside the Glass Pill
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = { PlaybackCoordinator.toggleShuffle() }) {
                            Icon(Icons.Default.Shuffle, contentDescription = "Shuffle", tint = if (state.isShuffleEnabled) palette.primaryAccent else palette.secondaryText, modifier = Modifier.size(21.dp))
                        }
                        IconButton(onClick = { PlaybackCoordinator.skipPrevious() }, enabled = state.hasPrevious) {
                            Icon(Icons.Default.SkipPrevious, contentDescription = "Previous", tint = if (state.hasPrevious) palette.primaryText else palette.secondaryText.copy(alpha = 0.4f), modifier = Modifier.size(26.dp))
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
                            Icon(Icons.Default.SkipNext, contentDescription = "Next", tint = if (state.hasNext) palette.primaryText else palette.secondaryText.copy(alpha = 0.4f), modifier = Modifier.size(26.dp))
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

                    Spacer(modifier = Modifier.height(10.dp))

                    // Clickable / Swipe-Up Handle Pill to Open Related Songs
                    Surface(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .clickable { showRelatedSheet = !showRelatedSheet },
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

                    // Expandable Related Songs List directly inside the Glass Pill
                    AnimatedVisibility(
                        visible = showRelatedSheet,
                        enter = expandVertically() + fadeIn(),
                        exit = shrinkVertically() + fadeOut()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 12.dp)
                                .height(210.dp)
                        ) {
                            if (relatedSongs.isEmpty()) {
                                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                    Text("No related songs available yet.", style = MaterialTheme.typography.bodySmall, color = palette.secondaryText)
                                }
                            } else {
                                LazyColumn(
                                    modifier = Modifier.fillMaxSize(),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    items(relatedSongs.take(15), key = { it.url }) { rel ->
                                        Surface(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clickable {
                                                    PlaybackCoordinator.playVideo(rel)
                                                    showRelatedSheet = false
                                                },
                                            shape = RoundedCornerShape(14.dp),
                                            color = palette.cardBackground.copy(alpha = 0.72f),
                                            border = BorderStroke(1.dp, palette.glassBorder)
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(8.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                                            ) {
                                                AsyncImage(
                                                    model = rel.thumbnailUrl,
                                                    contentDescription = rel.title,
                                                    contentScale = ContentScale.Crop,
                                                    modifier = Modifier.size(52.dp, 40.dp).clip(RoundedCornerShape(8.dp))
                                                )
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

            Spacer(modifier = Modifier.height(6.dp))
        }
    }

    if (showEqualizer) {
        EqualizerDialog(
            state = state.equalizerState,
            onDismiss = { showEqualizer = false }
        )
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
            title = { Text("Save Track", color = palette.primaryText) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    val chUrl = activeItem.uploaderUrl ?: state.currentDetails?.uploaderUrl
                    if (chUrl != null) {
                        Button(
                            onClick = {
                                scope.launch {
                                    if (isSubscribed) store.removeSubscription(chUrl)
                                    else store.upsertSubscription(
                                        SubscriptionEntity(
                                            channelUrl = chUrl,
                                            name = activeItem.uploaderName.ifBlank { "Channel" },
                                            avatarUrl = state.currentDetails?.uploaderAvatarUrl
                                        )
                                    )
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.buttonColors(containerColor = if (isSubscribed) palette.secondaryAccent else palette.primaryAccent, contentColor = palette.background)
                        ) {
                            Text(if (isSubscribed) "Unsubscribe from ${activeItem.uploaderName}" else "Subscribe to ${activeItem.uploaderName}")
                        }
                    }
                    if (playlists.isEmpty()) {
                        Text("Create a playlist in Favorites first to save tracks.", style = MaterialTheme.typography.bodySmall, color = palette.secondaryText)
                    } else {
                        playlists.forEach { pl ->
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
                                shape = RoundedCornerShape(10.dp),
                                color = palette.cardBackground,
                                border = BorderStroke(1.dp, palette.glassBorder)
                            ) {
                                Text("Add to ${pl.name}", modifier = Modifier.padding(12.dp), color = palette.primaryText)
                            }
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
private fun FrostedCircleButton(
    icon: ImageVector,
    contentDescription: String,
    active: Boolean,
    onClick: () -> Unit
) {
    val palette = LocalAmbientPalette.current
    Surface(
        modifier = Modifier.size(40.dp).clip(CircleShape).clickable(onClick = onClick),
        shape = CircleShape,
        color = if (active) palette.controlHighlight else palette.glassOverlay,
        border = BorderStroke(1.dp, if (active) palette.primaryAccent else palette.glassBorder)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = contentDescription, tint = palette.primaryText, modifier = Modifier.size(19.dp))
        }
    }
}

private fun formatClock(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val mins = totalSec / 60L
    val secs = totalSec % 60L
    return "%d:%02d".format(mins, secs)
}
