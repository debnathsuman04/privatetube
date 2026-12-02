package com.privatetube.app.ui.player

import androidx.annotation.OptIn
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PictureInPictureAlt
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.QueueMusic
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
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
import com.privatetube.app.player.PlaybackCoordinator
import com.privatetube.app.player.PlaybackMode
import com.privatetube.app.player.PlayerUiState
import com.privatetube.app.player.StreamResolver
import com.privatetube.app.ui.theme.AmoledBlack
import com.privatetube.app.ui.theme.ErrorRed
import com.privatetube.app.ui.theme.GlassBorder
import com.privatetube.app.ui.theme.GlassSurface
import com.privatetube.app.ui.theme.OnWarmAmber
import com.privatetube.app.ui.theme.TextPrimary
import com.privatetube.app.ui.theme.TextSecondary
import com.privatetube.app.ui.theme.WarmAmber
import kotlinx.coroutines.launch

@OptIn(UnstableApi::class)
@Composable
fun PlayerScreen(
    state: PlayerUiState,
    player: Player?,
    isInPipMode: Boolean,
    onCollapse: () -> Unit,
    onEnterPip: () -> Unit
) {
    if (isInPipMode) {
        Box(modifier = Modifier.fillMaxSize().background(AmoledBlack)) {
            if (player != null) {
                AndroidView(
                    factory = { ctx ->
                        PlayerView(ctx).apply {
                            useController = false
                            this.player = player
                        }
                    },
                    update = { it.player = player },
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
        return
    }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val store = remember { RoomLocalLibraryStore.getInstance(context) }
    val subscriptions by store.observeSubscriptions().collectAsState(initial = emptyList())
    val playlists by store.observePlaylists().collectAsState(initial = emptyList())

    val channelUrl = state.currentDetails?.uploaderUrl ?: state.currentItem?.uploaderUrl
    val channelName = state.currentDetails?.uploaderName ?: state.currentItem?.uploaderName.orEmpty()
    val isSubscribed = channelUrl != null && subscriptions.any { it.channelUrl == channelUrl }

    var showQualityMenu by remember { mutableStateOf(false) }
    var showSpeedMenu by remember { mutableStateOf(false) }
    var showQueue by remember { mutableStateOf(false) }
    var showPlaylistPicker by remember { mutableStateOf(false) }

    val availableHeights = remember(state.currentDetails) {
        state.currentDetails?.let { StreamResolver.availableResolutions(it) }.orEmpty()
    }

    if (showPlaylistPicker) {
        AlertDialog(
            onDismissRequest = { showPlaylistPicker = false },
            title = { Text("Save to Playlist") },
            text = {
                if (playlists.isEmpty()) {
                    Text("No local playlists yet. Create one in Library -> Playlists.")
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        playlists.forEach { pl ->
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        val item = state.currentItem
                                        if (item != null) {
                                            scope.launch {
                                                store.addVideoToPlaylist(
                                                    pl.id,
                                                    PlaylistItemEntity(
                                                        playlistId = pl.id,
                                                        videoUrl = item.url,
                                                        positionIndex = 0,
                                                        title = state.currentDetails?.title ?: item.title,
                                                        uploaderName = channelName,
                                                        thumbnailUrl = item.thumbnailUrl,
                                                        durationSeconds = item.durationSeconds
                                                    )
                                                )
                                            }
                                        }
                                        showPlaylistPicker = false
                                    },
                                colors = CardDefaults.cardColors(containerColor = GlassSurface),
                                border = BorderStroke(1.dp, GlassBorder)
                            ) {
                                Text(pl.name, modifier = Modifier.padding(12.dp), color = TextPrimary)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showPlaylistPicker = false }) {
                    Text("Close", color = WarmAmber)
                }
            }
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(AmoledBlack)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            IconButton(onClick = onCollapse) {
                Icon(Icons.Default.KeyboardArrowDown, contentDescription = "Minimize", tint = TextPrimary)
            }
            Text(
                text = if (state.isLive) "LIVE STREAM" else if (state.playbackMode == PlaybackMode.AUDIO) "Audio Mode" else "Now Playing",
                style = MaterialTheme.typography.labelLarge,
                color = if (state.isLive) ErrorRed else WarmAmber,
                fontWeight = FontWeight.Bold
            )
            if (state.playbackMode == PlaybackMode.VIDEO) {
                IconButton(onClick = onEnterPip) {
                    Icon(Icons.Default.PictureInPictureAlt, contentDescription = "Picture in Picture", tint = TextPrimary)
                }
            } else {
                Spacer(modifier = Modifier.size(48.dp))
            }
        }

        if (state.isRetryExhausted && state.errorMessage != null) {
            Card(
                modifier = Modifier.fillMaxWidth().height(220.dp),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = GlassSurface),
                border = BorderStroke(1.dp, ErrorRed)
            ) {
                Column(
                    modifier = Modifier.fillMaxSize().padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Icon(Icons.Default.ErrorOutline, contentDescription = "Unavailable", tint = ErrorRed, modifier = Modifier.size(36.dp))
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(state.errorMessage, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = TextPrimary, textAlign = TextAlign.Center)
                    state.errorDetail?.let { detail ->
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(detail, style = MaterialTheme.typography.bodySmall, color = TextSecondary, textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                    Spacer(modifier = Modifier.height(14.dp))
                    Button(
                        onClick = { PlaybackCoordinator.retryCurrent() },
                        shape = RoundedCornerShape(24.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = WarmAmber, contentColor = OnWarmAmber)
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.size(6.dp))
                        Text("Retry", fontWeight = FontWeight.Bold)
                    }
                }
            }
        } else if (state.playbackMode == PlaybackMode.VIDEO || state.isLive) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
                    .clip(RoundedCornerShape(18.dp))
                    .background(Color(0xFF0A0A0A)),
                contentAlignment = Alignment.Center
            ) {
                if (player != null) {
                    AndroidView(
                        factory = { ctx ->
                            PlayerView(ctx).apply {
                                useController = false
                                this.player = player
                            }
                        },
                        update = { it.player = player },
                        modifier = Modifier.fillMaxSize()
                    )
                }
                if (state.isLoading) {
                    CircularProgressIndicator(color = WarmAmber)
                }
            }
        } else {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(230.dp)
                    .clip(RoundedCornerShape(22.dp))
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color(0xFF241A0A), GlassSurface, AmoledBlack)
                        )
                    ),
                contentAlignment = Alignment.Center
            ) {
                AsyncImage(
                    model = state.currentItem?.thumbnailUrl,
                    contentDescription = state.currentItem?.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.size(175.dp).clip(RoundedCornerShape(20.dp))
                )
                if (state.isLoading) {
                    CircularProgressIndicator(color = WarmAmber)
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = state.currentDetails?.title ?: state.currentItem?.title.orEmpty(),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = buildString {
                        append(channelName)
                        if (state.activeResolutionLabel.isNotBlank()) {
                            append(" • ")
                            append(state.activeResolutionLabel)
                        }
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (channelUrl != null) {
                AssistChip(
                    onClick = {
                        scope.launch {
                            if (isSubscribed) {
                                store.removeSubscription(channelUrl)
                            } else {
                                store.upsertSubscription(
                                    SubscriptionEntity(
                                        channelUrl = channelUrl,
                                        name = channelName.ifBlank { "Channel" },
                                        avatarUrl = state.currentDetails?.uploaderAvatarUrl
                                    )
                                )
                            }
                        }
                    },
                    label = {
                        Text(
                            text = if (isSubscribed) "Subscribed" else "Subscribe",
                            color = if (isSubscribed) TextPrimary else OnWarmAmber,
                            maxLines = 1
                        )
                    },
                    leadingIcon = if (isSubscribed) {
                        { Icon(Icons.Default.Check, contentDescription = null, tint = WarmAmber, modifier = Modifier.size(16.dp)) }
                    } else null,
                    colors = AssistChipDefaults.assistChipColors(
                        containerColor = if (isSubscribed) GlassSurface else WarmAmber
                    ),
                    border = BorderStroke(1.dp, WarmAmber)
                )
            }
        }

        if (!state.isLive && state.durationMs > 0L) {
            Column {
                Slider(
                    value = state.positionMs.toFloat().coerceIn(0f, state.durationMs.toFloat()),
                    onValueChange = { player?.seekTo(it.toLong()) },
                    valueRange = 0f..state.durationMs.toFloat(),
                    colors = SliderDefaults.colors(
                        thumbColor = WarmAmber,
                        activeTrackColor = WarmAmber,
                        inactiveTrackColor = GlassBorder
                    )
                )
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(formatMs(state.positionMs), style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                    Text(formatMs(state.durationMs), style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = { PlaybackCoordinator.skipPrevious() },
                enabled = state.hasPrevious || state.positionMs > 4_000L
            ) {
                Icon(Icons.Default.SkipPrevious, contentDescription = "Previous", tint = TextPrimary, modifier = Modifier.size(34.dp))
            }

            Surface(modifier = Modifier.size(62.dp), shape = CircleShape, color = WarmAmber) {
                IconButton(
                    onClick = {
                        if (state.isRetryExhausted) PlaybackCoordinator.retryCurrent()
                        else if (player?.isPlaying == true) player.pause()
                        else player?.play()
                    },
                    modifier = Modifier.fillMaxSize()
                ) {
                    Icon(
                        imageVector = if (state.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                        contentDescription = if (state.isPlaying) "Pause" else "Play",
                        tint = OnWarmAmber,
                        modifier = Modifier.size(34.dp)
                    )
                }
            }

            IconButton(
                onClick = { PlaybackCoordinator.skipNext() },
                enabled = state.hasNext
            ) {
                Icon(
                    Icons.Default.SkipNext,
                    contentDescription = "Next",
                    tint = if (state.hasNext) TextPrimary else TextSecondary,
                    modifier = Modifier.size(34.dp)
                )
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (!state.isLive) {
                AssistChip(
                    onClick = { PlaybackCoordinator.togglePlaybackMode() },
                    label = {
                        Text(
                            text = if (state.playbackMode == PlaybackMode.AUDIO) "Audio" else "Video",
                            color = if (state.playbackMode == PlaybackMode.AUDIO) OnWarmAmber else TextPrimary,
                            maxLines = 1
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = if (state.playbackMode == PlaybackMode.AUDIO) Icons.Default.Headphones else Icons.Default.Videocam,
                            contentDescription = "Toggle Video or Audio",
                            tint = if (state.playbackMode == PlaybackMode.AUDIO) OnWarmAmber else WarmAmber,
                            modifier = Modifier.size(18.dp)
                        )
                    },
                    colors = AssistChipDefaults.assistChipColors(
                        containerColor = if (state.playbackMode == PlaybackMode.AUDIO) WarmAmber else GlassSurface
                    ),
                    border = BorderStroke(1.dp, GlassBorder)
                )

                Box {
                    AssistChip(
                        onClick = { showQualityMenu = true },
                        enabled = state.playbackMode == PlaybackMode.VIDEO && availableHeights.isNotEmpty(),
                        label = { Text("${state.maxResolution}p", maxLines = 1) },
                        colors = AssistChipDefaults.assistChipColors(containerColor = GlassSurface),
                        border = BorderStroke(1.dp, GlassBorder)
                    )
                    DropdownMenu(expanded = showQualityMenu, onDismissRequest = { showQualityMenu = false }) {
                        availableHeights.forEach { h ->
                            DropdownMenuItem(
                                text = { Text("${h}p") },
                                onClick = {
                                    showQualityMenu = false
                                    PlaybackCoordinator.setMaxResolution(h)
                                }
                            )
                        }
                    }
                }
            }

            Box {
                AssistChip(
                    onClick = { showSpeedMenu = true },
                    label = { Text("${state.playbackSpeed}x", maxLines = 1) },
                    colors = AssistChipDefaults.assistChipColors(containerColor = GlassSurface),
                    border = BorderStroke(1.dp, GlassBorder)
                )
                DropdownMenu(expanded = showSpeedMenu, onDismissRequest = { showSpeedMenu = false }) {
                    listOf(0.75f, 1.0f, 1.25f, 1.5f, 1.75f, 2.0f).forEach { spd ->
                        DropdownMenuItem(
                            text = { Text("${spd}x") },
                            onClick = {
                                showSpeedMenu = false
                                PlaybackCoordinator.setPlaybackSpeed(spd)
                            }
                        )
                    }
                }
            }

            AssistChip(
                onClick = { showPlaylistPicker = true },
                label = { Text("Save", maxLines = 1) },
                leadingIcon = { Icon(Icons.Default.BookmarkAdd, contentDescription = "Save to playlist", tint = WarmAmber, modifier = Modifier.size(18.dp)) },
                colors = AssistChipDefaults.assistChipColors(containerColor = GlassSurface),
                border = BorderStroke(1.dp, GlassBorder)
            )

            AssistChip(
                onClick = { showQueue = !showQueue },
                label = { Text("Queue (${state.queue.size})", maxLines = 1) },
                leadingIcon = { Icon(Icons.Default.QueueMusic, contentDescription = "Queue", tint = WarmAmber, modifier = Modifier.size(18.dp)) },
                colors = AssistChipDefaults.assistChipColors(containerColor = GlassSurface),
                border = BorderStroke(1.dp, if (showQueue) WarmAmber else GlassBorder)
            )
        }

        LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (showQueue) {
                itemsIndexed(state.queue) { idx, qItem ->
                    val isCurrent = idx == state.currentIndex
                    Card(
                        modifier = Modifier.fillMaxWidth().clickable { PlaybackCoordinator.selectQueueIndex(idx) },
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = GlassSurface),
                        border = BorderStroke(1.dp, if (isCurrent) WarmAmber else GlassBorder)
                    ) {
                        Row(modifier = Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("${idx + 1}", color = if (isCurrent) WarmAmber else TextSecondary, fontWeight = FontWeight.Bold)
                            Column(modifier = Modifier.weight(1f)) {
                                Text(qItem.title, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyMedium, color = if (isCurrent) WarmAmber else TextPrimary)
                                Text(qItem.uploaderName, maxLines = 1, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                            }
                        }
                    }
                }
            } else {
                val related = state.currentDetails?.relatedItems.orEmpty()
                itemsIndexed(related) { _, rel ->
                    Card(
                        modifier = Modifier.fillMaxWidth().clickable { PlaybackCoordinator.playVideo(rel) },
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = GlassSurface),
                        border = BorderStroke(1.dp, GlassBorder)
                    ) {
                        Row(modifier = Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            AsyncImage(
                                model = rel.thumbnailUrl,
                                contentDescription = rel.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.size(width = 88.dp, height = 50.dp).clip(RoundedCornerShape(8.dp))
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(rel.title, maxLines = 2, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                                Text(rel.uploaderName, maxLines = 1, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                            }
                            Button(
                                onClick = { PlaybackCoordinator.addToQueue(rel) },
                                colors = ButtonDefaults.buttonColors(containerColor = GlassSurface, contentColor = WarmAmber),
                                border = BorderStroke(1.dp, GlassBorder),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Text("+Q", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun formatMs(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val mins = totalSec / 60L
    val secs = totalSec % 60L
    return "%d:%02d".format(mins, secs)
}
