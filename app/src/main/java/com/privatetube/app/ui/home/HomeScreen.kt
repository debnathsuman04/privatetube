package com.privatetube.app.ui.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.privatetube.app.data.download.DownloadManager
import com.privatetube.app.data.extractor.FeedAggregator
import com.privatetube.app.data.extractor.NetworkMeterHelper
import com.privatetube.app.data.local.PrivateTubeDatabase
import com.privatetube.app.data.local.RoomLocalLibraryStore
import com.privatetube.app.data.preferences.AppSettingsState
import com.privatetube.app.data.preferences.PlaybackPreferences
import com.privatetube.app.domain.model.VideoSummary
import com.privatetube.app.ui.splash.timeGreeting
import com.privatetube.app.ui.theme.ErrorRed
import com.privatetube.app.ui.theme.GlassBorder
import com.privatetube.app.ui.theme.GlassSurface
import com.privatetube.app.ui.theme.OnWarmAmber
import com.privatetube.app.ui.theme.TextPrimary
import com.privatetube.app.ui.theme.TextSecondary
import com.privatetube.app.ui.theme.WarmAmber
import kotlinx.coroutines.launch

enum class HomeSection(val label: String) {
    TRENDING("Trending"),
    SUBSCRIPTIONS("Subscriptions"),
    WATCH_HISTORY("Watch History"),
    SAVED_FOR_LATER("Saved for Later"),
    DOWNLOADS("Downloads")
}

@Composable
fun HomeScreen(
    onOpenSearch: () -> Unit,
    onPlayVideo: (VideoSummary) -> Unit,
    onPlayOffline: (uri: String, title: String, uploader: String, thumb: String?, isAudio: Boolean) -> Unit,
    onRequestDownload: (VideoSummary, String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val store = remember { RoomLocalLibraryStore.getInstance(context) }
    val downloadDao = remember { PrivateTubeDatabase.getInstance(context).downloadDao() }
    val downloadManager = remember { DownloadManager(context) }
    val prefs = remember { PlaybackPreferences(context) }

    val settings by prefs.settingsFlow.collectAsState(initial = AppSettingsState())
    val history by store.observeHistory().collectAsState(initial = emptyList())
    val subscriptions by store.observeSubscriptions().collectAsState(initial = emptyList())
    val playlists by store.observePlaylists().collectAsState(initial = emptyList())
    val downloads by downloadDao.observeAll().collectAsState(initial = emptyList())

    val savedPlaylist = playlists.firstOrNull { it.name.equals("Saved for Later", ignoreCase = true) }
    val savedItems by remember(savedPlaylist?.id) {
        if (savedPlaylist != null) store.observePlaylistItems(savedPlaylist.id)
        else kotlinx.coroutines.flow.flowOf(emptyList())
    }.collectAsState(initial = emptyList())

    var selectedSection by remember { mutableStateOf(HomeSection.TRENDING) }
    var trendingVideos by remember { mutableStateOf<List<VideoSummary>>(emptyList()) }
    var subVideos by remember { mutableStateOf<List<VideoSummary>>(emptyList()) }
    var isLoadingFeed by remember { mutableStateOf(false) }
    var deferredByDataSaver by remember { mutableStateOf(false) }

    fun loadFeeds(force: Boolean) {
        val metered = NetworkMeterHelper.isMetered(context)
        if (!force && settings.dataSaverEnabled && metered) {
            deferredByDataSaver = true
            return
        }
        deferredByDataSaver = false
        scope.launch {
            isLoadingFeed = true
            when (selectedSection) {
                HomeSection.TRENDING -> {
                    trendingVideos = FeedAggregator.shared.loadTrending(settings.hideShorts, force)
                }
                HomeSection.SUBSCRIPTIONS -> {
                    subVideos = FeedAggregator.shared.loadSubscriptionsFeed(
                        subscriptions.map { it.channelUrl },
                        settings.hideShorts,
                        force
                    )
                }
                else -> Unit
            }
            isLoadingFeed = false
        }
    }

    LaunchedEffect(selectedSection, subscriptions.size, settings.hideShorts, settings.dataSaverEnabled) {
        if (selectedSection == HomeSection.TRENDING || selectedSection == HomeSection.SUBSCRIPTIONS) {
            loadFeeds(force = false)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Greeting Header (Design 1)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(timeGreeting(), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                Text("PrivateTube", style = MaterialTheme.typography.labelMedium, color = WarmAmber)
            }
            IconButton(onClick = { loadFeeds(force = true) }) {
                Icon(Icons.Default.Refresh, contentDescription = "Refresh", tint = WarmAmber)
            }
        }

        // Top Rounded Search Pill (Design 2)
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(28.dp))
                .clickable { onOpenSearch() },
            shape = RoundedCornerShape(28.dp),
            color = GlassSurface,
            border = BorderStroke(1.dp, GlassBorder)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 13.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(Icons.Default.Search, contentDescription = "Search", tint = WarmAmber)
                Text("Search YouTube videos, music, stories...", color = TextSecondary, style = MaterialTheme.typography.bodyMedium)
            }
        }

        // Startup Section Chips (Design 3 Warm Amber active pill)
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            HomeSection.entries.forEach { section ->
                val active = section == selectedSection
                AssistChip(
                    onClick = { selectedSection = section },
                    label = {
                        Text(
                            text = section.label,
                            color = if (active) OnWarmAmber else TextPrimary,
                            fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
                            maxLines = 1
                        )
                    },
                    colors = AssistChipDefaults.assistChipColors(
                        containerColor = if (active) WarmAmber else GlassSurface
                    ),
                    border = BorderStroke(1.dp, if (active) WarmAmber else GlassBorder)
                )
            }
        }

        // Last Listened / Continue Watching Strip (Design 1 + Design 2 frosted play pill)
        if (history.isNotEmpty() && selectedSection == HomeSection.TRENDING) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Last listened", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(history.take(8), key = { it.videoUrl }) { h ->
                        val summary = VideoSummary(
                            url = h.videoUrl,
                            title = h.title,
                            uploaderName = h.uploaderName,
                            uploaderUrl = h.uploaderUrl,
                            thumbnailUrl = h.thumbnailUrl,
                            durationSeconds = h.durationSeconds,
                            viewCount = 0L,
                            isLive = false
                        )
                        Box(
                            modifier = Modifier
                                .width(164.dp)
                                .height(112.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .clickable { onPlayVideo(summary) }
                        ) {
                            AsyncImage(
                                model = h.thumbnailUrl,
                                contentDescription = h.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                            Surface(
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .fillMaxWidth()
                                    .padding(6.dp),
                                shape = RoundedCornerShape(12.dp),
                                color = Color(0xCC101010),
                                border = BorderStroke(1.dp, GlassBorder)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(h.title, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold)
                                        Text(h.uploaderName, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                                    }
                                    Box(
                                        modifier = Modifier.size(24.dp).background(WarmAmber, CircleShape),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(Icons.Default.PlayArrow, contentDescription = null, tint = OnWarmAmber, modifier = Modifier.size(16.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        if (deferredByDataSaver) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = GlassSurface),
                border = BorderStroke(1.dp, WarmAmber)
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Data Saver paused feed refresh on metered network.", modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                    Button(
                        onClick = { loadFeeds(force = true) },
                        colors = ButtonDefaults.buttonColors(containerColor = WarmAmber, contentColor = OnWarmAmber),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
                    ) { Text("Load", style = MaterialTheme.typography.labelSmall) }
                }
            }
        }

        if (isLoadingFeed) {
            Box(modifier = Modifier.fillMaxWidth().padding(20.dp), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = WarmAmber)
            }
        }

        LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            when (selectedSection) {
                HomeSection.TRENDING -> {
                    items(trendingVideos, key = { it.url }) { v ->
                        FeedVideoCard(v, onPlay = { onPlayVideo(v) }, onDownload = { onRequestDownload(v, "AUDIO") })
                    }
                }
                HomeSection.SUBSCRIPTIONS -> {
                    if (subscriptions.isEmpty()) {
                        item {
                            Text("No subscriptions yet. Subscribe to channels from the player or import a NewPipe backup in Library.", color = TextSecondary)
                        }
                    } else {
                        items(subVideos, key = { it.url }) { v ->
                            FeedVideoCard(v, onPlay = { onPlayVideo(v) }, onDownload = { onRequestDownload(v, "AUDIO") })
                        }
                    }
                }
                HomeSection.WATCH_HISTORY -> {
                    if (history.isEmpty()) {
                        item { Text("Your watch history will appear here once you play a video.", color = TextSecondary) }
                    } else {
                        items(history, key = { it.videoUrl }) { h ->
                            val summary = VideoSummary(h.videoUrl, h.title, h.uploaderName, h.uploaderUrl, h.thumbnailUrl, h.durationSeconds, 0L, false)
                            FeedVideoCard(summary, onPlay = { onPlayVideo(summary) }, onDownload = { onRequestDownload(summary, "AUDIO") })
                        }
                    }
                }
                HomeSection.SAVED_FOR_LATER -> {
                    if (savedItems.isEmpty()) {
                        item { Text("No videos saved for later yet. Tap Save inside the player to add to 'Saved for Later'.", color = TextSecondary) }
                    } else {
                        items(savedItems, key = { it.rowId }) { item ->
                            val summary = VideoSummary(item.videoUrl, item.title, item.uploaderName, null, item.thumbnailUrl, item.durationSeconds, 0L, false)
                            FeedVideoCard(summary, onPlay = { onPlayVideo(summary) }, onDownload = { onRequestDownload(summary, "AUDIO") })
                        }
                    }
                }
                HomeSection.DOWNLOADS -> {
                    if (downloads.isEmpty()) {
                        item { Text("No downloads yet. Tap the download icon on any video or inside the player to save offline.", color = TextSecondary) }
                    } else {
                        items(downloads, key = { it.downloadId }) { dl ->
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable(enabled = dl.status == "COMPLETED" && dl.fileUri != null) {
                                        dl.fileUri?.let { uri ->
                                            onPlayOffline(uri, dl.title, dl.uploaderName, dl.thumbnailUrl, dl.mediaType == "AUDIO")
                                        }
                                    },
                                shape = RoundedCornerShape(16.dp),
                                colors = CardDefaults.cardColors(containerColor = GlassSurface),
                                border = BorderStroke(1.dp, if (dl.status == "COMPLETED") WarmAmber else GlassBorder)
                            ) {
                                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(dl.title, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                                            Text(
                                                text = "${dl.qualityLabel} • ${dl.status}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (dl.status == "FAILED") ErrorRed else TextSecondary
                                            )
                                        }
                                        if (dl.status == "QUEUED" || dl.status == "RUNNING") {
                                            IconButton(onClick = { scope.launch { downloadManager.cancelDownload(dl.downloadId) } }) {
                                                Icon(Icons.Default.Close, contentDescription = "Cancel", tint = ErrorRed)
                                            }
                                        } else {
                                            IconButton(onClick = { scope.launch { downloadManager.deleteRecord(dl.downloadId) } }) {
                                                Icon(Icons.Default.Delete, contentDescription = "Remove", tint = TextSecondary)
                                            }
                                        }
                                    }
                                    if (dl.status == "RUNNING") {
                                        LinearProgressIndicator(
                                            progress = { (dl.progressPercent / 100f).coerceIn(0f, 1f) },
                                            modifier = Modifier.fillMaxWidth().height(3.dp),
                                            color = WarmAmber,
                                            trackColor = GlassBorder
                                        )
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

@Composable
private fun FeedVideoCard(
    video: VideoSummary,
    onPlay: () -> Unit,
    onDownload: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth().clickable { onPlay() },
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = GlassSurface),
        border = BorderStroke(1.dp, GlassBorder)
    ) {
        Row(
            modifier = Modifier.padding(10.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AsyncImage(
                model = video.thumbnailUrl,
                contentDescription = video.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.size(width = 112.dp, height = 64.dp).clip(RoundedCornerShape(10.dp))
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(video.title, maxLines = 2, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                Spacer(modifier = Modifier.height(4.dp))
                Text(video.uploaderName, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
            }
            IconButton(onClick = onDownload) {
                Icon(Icons.Default.Download, contentDescription = "Download", tint = WarmAmber)
            }
        }
    }
}
