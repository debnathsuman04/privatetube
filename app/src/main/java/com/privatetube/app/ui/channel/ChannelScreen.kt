package com.privatetube.app.ui.channel

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.privatetube.app.data.extractor.YouTubeRepository
import com.privatetube.app.data.local.RoomLocalLibraryStore
import com.privatetube.app.data.local.entity.SubscriptionEntity
import com.privatetube.app.domain.model.ChannelDetails
import com.privatetube.app.domain.model.ExtractorResult
import com.privatetube.app.domain.model.PlaylistDetails
import com.privatetube.app.domain.model.SearchResultItem
import com.privatetube.app.domain.model.VideoSummary
import com.privatetube.app.ui.theme.LocalAmbientPalette
import kotlinx.coroutines.launch

@Composable
fun ChannelScreen(
    channelUrl: String,
    initialName: String,
    onBack: () -> Unit,
    onPlayVideo: (VideoSummary) -> Unit,
    onPlayAll: (List<VideoSummary>) -> Unit,
    onOpenPlaylist: (url: String, title: String) -> Unit,
    onRequestDownload: (VideoSummary, String) -> Unit
) {
    val palette = LocalAmbientPalette.current
    val isTablet = LocalConfiguration.current.screenWidthDp >= 600
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val store = remember { RoomLocalLibraryStore.getInstance(context) }
    val subscriptions by store.observeSubscriptions().collectAsState(initial = emptyList())
    val isSubscribed = subscriptions.any { it.channelUrl == channelUrl }

    var isLoading by remember { mutableStateOf(true) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var channel by remember { mutableStateOf<ChannelDetails?>(null) }
    var channelPlaylists by remember { mutableStateOf<List<SearchResultItem.Playlist>>(emptyList()) }
    var selectedTab by remember { mutableStateOf(0) } // 0 = Videos, 1 = Playlists

    LaunchedEffect(channelUrl) {
        isLoading = true
        errorMsg = null
        when (val res = YouTubeRepository.shared.getChannelDetails(channelUrl)) {
            is ExtractorResult.Success -> {
                channel = res.data
                // Also discover public playlists associated with this channel
                val plRes = YouTubeRepository.shared.search("${res.data.name} playlist")
                if (plRes is ExtractorResult.Success) {
                    channelPlaylists = plRes.data.filterIsInstance<SearchResultItem.Playlist>().take(12)
                }
            }
            is ExtractorResult.Error -> errorMsg = res.error.userMessage
        }
        isLoading = false
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background)
    ) {
        // Top Header
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = palette.primaryText)
            }
            Text(
                text = channel?.name ?: initialName,
                style = MaterialTheme.typography.titleLarge.copy(fontFamily = FontFamily.Serif),
                color = palette.primaryText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
        }

        if (isLoading) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = palette.primaryAccent)
            }
            return
        }

        errorMsg?.let { err ->
            Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                Text(err, color = palette.error, style = MaterialTheme.typography.bodyMedium)
            }
            return
        }

        val ch = channel ?: return
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 210.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Channel Banner Card + Subscribe + Play All
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    color = palette.cardBackground,
                    border = BorderStroke(1.dp, palette.glassBorder)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            AsyncImage(
                                model = ch.avatarUrl,
                                contentDescription = ch.name,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.size(62.dp).clip(CircleShape).background(palette.elevatedSurface)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(ch.name, style = MaterialTheme.typography.titleMedium, color = palette.primaryText, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                if (ch.subscriberCount > 0L) {
                                    Text("${formatCount(ch.subscriberCount)} subscribers", style = MaterialTheme.typography.labelSmall, color = palette.secondaryText)
                                }
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(
                                onClick = {
                                    scope.launch {
                                        if (isSubscribed) store.removeSubscription(channelUrl)
                                        else store.upsertSubscription(SubscriptionEntity(channelUrl, ch.name, ch.avatarUrl))
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (isSubscribed) palette.elevatedSurface else palette.primaryAccent,
                                    contentColor = if (isSubscribed) palette.primaryText else palette.background
                                ),
                                border = if (isSubscribed) BorderStroke(1.dp, palette.primaryAccent) else null,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(if (isSubscribed) "Subscribed ✓" else "Subscribe", fontWeight = FontWeight.Bold)
                            }
                            if (ch.videos.isNotEmpty()) {
                                OutlinedButton(
                                    onClick = { onPlayAll(ch.videos) },
                                    border = BorderStroke(1.dp, palette.glassBorder),
                                    shape = RoundedCornerShape(14.dp)
                                ) {
                                    Icon(Icons.Default.PlayArrow, contentDescription = null, tint = palette.primaryText, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Play All", color = palette.primaryText)
                                }
                            }
                        }
                    }
                }
            }

            // Tab Switcher: Videos vs Playlists
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    listOf("Videos (${ch.videos.size})", "Playlists (${channelPlaylists.size})").forEachIndexed { idx, label ->
                        val active = selectedTab == idx
                        Surface(
                            modifier = Modifier.clip(RoundedCornerShape(14.dp)).clickable { selectedTab = idx },
                            shape = RoundedCornerShape(14.dp),
                            color = if (active) palette.primaryAccent else palette.cardBackground,
                            border = BorderStroke(1.dp, if (active) palette.primaryAccent else palette.glassBorder)
                        ) {
                            Text(
                                text = label,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp),
                                style = MaterialTheme.typography.labelLarge,
                                color = if (active) palette.background else palette.primaryText
                            )
                        }
                    }
                }
            }

            if (selectedTab == 0) {
                val cols = if (isTablet) 2 else 1
                items(ch.videos.chunked(cols)) { pair ->
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        pair.forEach { video ->
                            Surface(
                                modifier = Modifier.weight(1f).clickable { onPlayVideo(video) },
                                shape = RoundedCornerShape(16.dp),
                                color = palette.cardBackground,
                                border = BorderStroke(1.dp, palette.glassBorder)
                            ) {
                                Row(modifier = Modifier.padding(10.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                    AsyncImage(model = video.thumbnailUrl, contentDescription = video.title, contentScale = ContentScale.Crop, modifier = Modifier.size(92.dp, 54.dp).clip(RoundedCornerShape(10.dp)))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(video.title, maxLines = 2, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyMedium, color = palette.primaryText)
                                        if (video.durationSeconds > 0L) {
                                            Text("${video.durationSeconds / 60L} mins", style = MaterialTheme.typography.labelSmall, color = palette.secondaryText)
                                        }
                                    }
                                    IconButton(onClick = { onRequestDownload(video, "AUDIO") }) {
                                        Icon(Icons.Default.Download, contentDescription = "Download audio", tint = palette.secondaryText, modifier = Modifier.size(20.dp))
                                    }
                                }
                            }
                        }
                        if (pair.size < cols) Spacer(modifier = Modifier.weight(1f))
                    }
                }
            } else {
                if (channelPlaylists.isEmpty()) {
                    item {
                        Text("No public playlists found for this channel.", style = MaterialTheme.typography.bodySmall, color = palette.secondaryText)
                    }
                } else {
                    items(channelPlaylists, key = { it.url }) { pl ->
                        Surface(
                            modifier = Modifier.fillMaxWidth().clickable { onOpenPlaylist(pl.url, pl.name) },
                            shape = RoundedCornerShape(16.dp),
                            color = palette.cardBackground,
                            border = BorderStroke(1.dp, palette.glassBorder)
                        ) {
                            Row(modifier = Modifier.padding(10.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                AsyncImage(model = pl.thumbnailUrl, contentDescription = pl.name, contentScale = ContentScale.Crop, modifier = Modifier.size(84.dp, 54.dp).clip(RoundedCornerShape(10.dp)))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(pl.name, maxLines = 2, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyMedium, color = palette.primaryText)
                                    Text("${pl.streamCount.coerceAtLeast(0L)} videos • ${pl.uploaderName.orEmpty()}", style = MaterialTheme.typography.labelSmall, color = palette.secondaryText, maxLines = 1)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun RemotePlaylistScreen(
    playlistUrl: String,
    initialTitle: String,
    onBack: () -> Unit,
    onPlayVideo: (VideoSummary) -> Unit,
    onPlayAll: (List<VideoSummary>) -> Unit
) {
    val palette = LocalAmbientPalette.current
    var isLoading by remember { mutableStateOf(true) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var details by remember { mutableStateOf<PlaylistDetails?>(null) }

    LaunchedEffect(playlistUrl) {
        isLoading = true
        errorMsg = null
        when (val res = YouTubeRepository.shared.getPlaylistDetails(playlistUrl)) {
            is ExtractorResult.Success -> details = res.data
            is ExtractorResult.Error -> errorMsg = res.error.userMessage
        }
        isLoading = false
    }

    Column(modifier = Modifier.fillMaxSize().background(palette.background)) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = palette.primaryText)
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(details?.name ?: initialTitle, style = MaterialTheme.typography.titleLarge.copy(fontFamily = FontFamily.Serif), color = palette.primaryText, maxLines = 1, overflow = TextOverflow.Ellipsis)
                details?.let { Text("${it.videos.size} tracks", style = MaterialTheme.typography.labelSmall, color = palette.secondaryText) }
            }
            details?.videos?.takeIf { it.isNotEmpty() }?.let { vids ->
                Button(
                    onClick = { onPlayAll(vids) },
                    colors = ButtonDefaults.buttonColors(containerColor = palette.primaryAccent, contentColor = palette.background),
                    shape = RoundedCornerShape(14.dp)
                ) { Text("Play All") }
            }
        }

        if (isLoading) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = palette.primaryAccent)
            }
            return
        }
        errorMsg?.let { err ->
            Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                Text(err, color = palette.error)
            }
            return
        }

        val vids = details?.videos.orEmpty()
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 210.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(vids, key = { it.url }) { v ->
                Surface(
                    modifier = Modifier.fillMaxWidth().clickable { onPlayVideo(v) },
                    shape = RoundedCornerShape(14.dp),
                    color = palette.cardBackground,
                    border = BorderStroke(1.dp, palette.glassBorder)
                ) {
                    Row(modifier = Modifier.padding(10.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        AsyncImage(model = v.thumbnailUrl, contentDescription = v.title, contentScale = ContentScale.Crop, modifier = Modifier.size(84.dp, 50.dp).clip(RoundedCornerShape(8.dp)))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(v.title, maxLines = 2, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyMedium, color = palette.primaryText)
                            Text(v.uploaderName, maxLines = 1, style = MaterialTheme.typography.labelSmall, color = palette.secondaryText)
                        }
                    }
                }
            }
        }
    }
}

fun formatCount(n: Long): String = when {
    n >= 1_000_000L -> String.format("%.1fM", n / 1_000_000.0)
    n >= 1_000L -> String.format("%.1fK", n / 1_000.0)
    else -> n.toString()
}
