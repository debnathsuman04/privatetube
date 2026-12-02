package com.privatetube.app.ui.home

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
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
import androidx.compose.foundation.layout.offset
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
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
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
import com.privatetube.app.ui.theme.AmbientMoodArtwork
import com.privatetube.app.ui.theme.DynamicAtmosphericBackdrop
import com.privatetube.app.ui.theme.LocalAmbientPalette
import kotlinx.coroutines.launch

private enum class HomeSection(val label: String) {
    TRENDING("Trending"),
    SUBSCRIPTIONS("Subscriptions"),
    HISTORY("Watch History"),
    SAVED("Saved for Later"),
    DOWNLOADS("Downloads")
}

private data class AmbientCategory(val label: String, val query: String)

private val AmbientCategories = listOf(
    AmbientCategory("Walk", "ambient walking nature peaceful music"),
    AmbientCategory("Sleep", "deep sleep rain ambient soundscape"),
    AmbientCategory("Meditate", "mindfulness meditation calm ambient"),
    AmbientCategory("Relax", "relaxing forest acoustic ambient music"),
    AmbientCategory("Read", "quiet study reading lo-fi ambient")
)

@Composable
fun HomeScreen(
    activeBackdropArtworkUrl: String?,
    onActiveArtworkDetected: (String?) -> Unit,
    onOpenSearch: () -> Unit,
    onSearchMood: (String) -> Unit,
    onPlayVideo: (VideoSummary) -> Unit,
    onPlayOffline: (uri: String, title: String, uploader: String, thumb: String?, isAudio: Boolean) -> Unit,
    onRequestDownload: (VideoSummary, String) -> Unit
) {
    val palette = LocalAmbientPalette.current
    val isTablet = LocalConfiguration.current.screenWidthDp >= 600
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

    val savedPlaylist = playlists.firstOrNull {
        it.name.equals("Watch Later", ignoreCase = true) ||
            it.name.equals("Saved for Later", ignoreCase = true)
    } ?: playlists.firstOrNull()
    val savedItems by remember(savedPlaylist?.id) {
        if (savedPlaylist != null) store.observePlaylistItems(savedPlaylist.id)
        else kotlinx.coroutines.flow.flowOf(emptyList())
    }.collectAsState(initial = emptyList())

    var selectedSection by remember { mutableStateOf(HomeSection.TRENDING) }
    var trendingItems by remember { mutableStateOf<List<VideoSummary>>(emptyList()) }
    var subscriptionFeed by remember { mutableStateOf<List<VideoSummary>>(emptyList()) }
    var isLoadingFeed by remember { mutableStateOf(false) }
    var feedMessage by remember { mutableStateOf<String?>(null) }
    var sectionSwipeDrag by remember { mutableFloatStateOf(0f) }

    fun loadTrending(force: Boolean = false) {
        scope.launch {
            if (!force && settings.dataSaverEnabled && NetworkMeterHelper.isMetered(context)) {
                feedMessage = "Data Saver paused auto-refresh on mobile data. Tap Refresh to load."
                return@launch
            }
            isLoadingFeed = true
            feedMessage = null
            val realTrending = FeedAggregator.shared.loadTrending(settings.hideShorts, force)
            trendingItems = realTrending
            if (realTrending.isEmpty()) {
                feedMessage = "Could not load YouTube Trending right now. Tap Refresh to retry."
            }
            isLoadingFeed = false
        }
    }

    fun loadSubscriptionsFeed(force: Boolean = false) {
        scope.launch {
            if (subscriptions.isEmpty()) {
                subscriptionFeed = emptyList()
                return@launch
            }
            if (!force && settings.dataSaverEnabled && NetworkMeterHelper.isMetered(context)) {
                feedMessage = "Data Saver paused auto-refresh on mobile data. Tap Refresh to load."
                return@launch
            }
            isLoadingFeed = true
            feedMessage = null
            val urls = subscriptions.map { it.channelUrl }
            val items = FeedAggregator.shared.loadSubscriptionsFeed(urls, settings.hideShorts, force)
            subscriptionFeed = items
            if (items.isEmpty()) {
                feedMessage = "No recent uploads found from your subscribed channels."
            }
            isLoadingFeed = false
        }
    }

    LaunchedEffect(selectedSection, subscriptions.size) {
        when (selectedSection) {
            HomeSection.TRENDING -> if (trendingItems.isEmpty()) loadTrending(force = false)
            HomeSection.SUBSCRIPTIONS -> if (subscriptionFeed.isEmpty()) loadSubscriptionsFeed(force = false)
            else -> feedMessage = null
        }
    }

    val featuredCards: List<VideoSummary> = remember(subscriptionFeed, trendingItems, history) {
        when {
            subscriptionFeed.isNotEmpty() -> subscriptionFeed.take(8)
            trendingItems.isNotEmpty() -> trendingItems.take(8)
            else -> history.take(8).map {
                VideoSummary(it.videoUrl, it.title, it.uploaderName, null, it.thumbnailUrl, it.durationSeconds, 0L, false)
            }
        }
    }

    val visibleScreenArt = featuredCards.firstOrNull { !it.thumbnailUrl.isNullOrBlank() }?.thumbnailUrl
    LaunchedEffect(visibleScreenArt) {
        onActiveArtworkDetected(visibleScreenArt)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background)
            .pointerInput(selectedSection) {
                detectHorizontalDragGestures(
                    onDragStart = { sectionSwipeDrag = 0f },
                    onDragEnd = {
                        val all = HomeSection.entries
                        val idx = all.indexOf(selectedSection)
                        if (sectionSwipeDrag < -110f && idx < all.lastIndex) {
                            selectedSection = all[idx + 1]
                        } else if (sectionSwipeDrag > 110f && idx > 0) {
                            selectedSection = all[idx - 1]
                        }
                        sectionSwipeDrag = 0f
                    },
                    onHorizontalDrag = { _, dragAmount -> sectionSwipeDrag += dragAmount }
                )
            }
    ) {
        DynamicAtmosphericBackdrop(
            artworkUrl = activeBackdropArtworkUrl ?: visibleScreenArt,
            modifier = Modifier.fillMaxSize()
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 210.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            // Greeting Header + Subtle Search Trigger
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 20.dp, end = 20.dp, top = 22.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = timeGreeting(),
                            style = MaterialTheme.typography.headlineLarge,
                            color = palette.primaryText
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Try to be a rainbow in someone's cloud",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.secondaryText
                        )
                    }
                    Surface(
                        modifier = Modifier
                            .size(44.dp)
                            .shadow(8.dp, CircleShape)
                            .clip(CircleShape)
                            .clickable(onClick = onOpenSearch),
                        shape = CircleShape,
                        color = palette.glassOverlay,
                        border = BorderStroke(1.dp, palette.glassBorder)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Default.Search, contentDescription = "Search", tint = palette.primaryText, modifier = Modifier.size(20.dp))
                        }
                    }
                }
            }

            // "New release" Horizontally Scrollable Frosted Cards
            item {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("New release", style = MaterialTheme.typography.titleMedium, color = palette.primaryText)
                        if (isLoadingFeed) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = palette.primaryAccent)
                        }
                    }

                    if (featuredCards.isEmpty()) {
                        Surface(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),
                            shape = RoundedCornerShape(18.dp),
                            color = palette.glassOverlay,
                            border = BorderStroke(1.dp, palette.glassBorder)
                        ) {
                            Text(
                                text = "Search or tap an ambience below to begin listening.",
                                modifier = Modifier.padding(18.dp),
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.secondaryText
                            )
                        }
                    } else {
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 20.dp),
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            items(featuredCards, key = { it.url }) { item ->
                                FrostedReleaseCard(video = item, onPlay = { onPlayVideo(item) })
                            }
                        }
                    }
                }
            }

            // "Ambience for..." Mood Cards
            item {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Ambience for...", modifier = Modifier.padding(horizontal = 20.dp), style = MaterialTheme.typography.titleMedium, color = palette.primaryText)
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 20.dp),
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        items(AmbientCategories) { cat ->
                            Column(
                                modifier = Modifier.width(86.dp).clickable { onSearchMood(cat.query) },
                                horizontalAlignment = Alignment.Start
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(86.dp)
                                        .shadow(8.dp, RoundedCornerShape(16.dp))
                                        .clip(RoundedCornerShape(16.dp))
                                        .border(1.dp, palette.glassBorder, RoundedCornerShape(16.dp))
                                ) {
                                    AmbientMoodArtwork(moodKey = cat.label, modifier = Modifier.fillMaxSize())
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(cat.label, style = MaterialTheme.typography.labelMedium, color = palette.primaryText, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            }

            // 3D Elevated Tactile Section Buttons (Trending, Subscriptions, Watch History, Saved, Downloads)
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 20.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    HomeSection.entries.forEach { section ->
                        ElevatedSectionPill(
                            label = section.label,
                            selected = selectedSection == section,
                            onClick = { selectedSection = section }
                        )
                    }
                    if (selectedSection == HomeSection.TRENDING || selectedSection == HomeSection.SUBSCRIPTIONS) {
                        IconButton(onClick = {
                            if (selectedSection == HomeSection.TRENDING) loadTrending(force = true)
                            else loadSubscriptionsFeed(force = true)
                        }) {
                            Icon(Icons.Default.Refresh, contentDescription = "Refresh", tint = palette.primaryText)
                        }
                    }
                }
            }

            if (feedMessage != null) {
                item {
                    Surface(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),
                        shape = RoundedCornerShape(14.dp),
                        color = palette.glassOverlay,
                        border = BorderStroke(1.dp, palette.glassBorder)
                    ) {
                        Text(feedMessage ?: "", modifier = Modifier.padding(14.dp), style = MaterialTheme.typography.bodySmall, color = palette.secondaryText)
                    }
                }
            }

            // Animated Section Content
            item {
                AnimatedContent(
                    targetState = selectedSection,
                    transitionSpec = { fadeIn() togetherWith fadeOut() },
                    label = "homeSectionContent"
                ) { activeSec ->
                    val cols = if (isTablet) 2 else 1
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        when (activeSec) {
                            HomeSection.TRENDING -> {
                                trendingItems.chunked(cols).forEach { pair ->
                                    Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                        pair.forEach { video ->
                                            Box(modifier = Modifier.weight(1f)) {
                                                AmbientTrackRow(video = video, horizontalPad = 0.dp, onPlay = { onPlayVideo(video) }, onDownload = { onRequestDownload(video, "AUDIO") })
                                            }
                                        }
                                        if (pair.size < cols) Spacer(modifier = Modifier.weight(1f))
                                    }
                                }
                            }
                            HomeSection.SUBSCRIPTIONS -> {
                                if (subscriptions.isEmpty()) {
                                    EmptyAmbientHint("Subscribe to channels in the player to see their calm releases here.")
                                } else {
                                    subscriptionFeed.chunked(cols).forEach { pair ->
                                        Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                            pair.forEach { video ->
                                                Box(modifier = Modifier.weight(1f)) {
                                                    AmbientTrackRow(video = video, horizontalPad = 0.dp, onPlay = { onPlayVideo(video) }, onDownload = { onRequestDownload(video, "AUDIO") })
                                                }
                                            }
                                            if (pair.size < cols) Spacer(modifier = Modifier.weight(1f))
                                        }
                                    }
                                }
                            }
                            HomeSection.HISTORY -> {
                                if (history.isEmpty()) {
                                    EmptyAmbientHint("Your recently listened tracks will appear here.")
                                } else {
                                    history.take(20).map { h ->
                                        VideoSummary(h.videoUrl, h.title, h.uploaderName, null, h.thumbnailUrl, h.durationSeconds, 0L, false)
                                    }.chunked(cols).forEach { pair ->
                                        Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                            pair.forEach { v ->
                                                Box(modifier = Modifier.weight(1f)) {
                                                    AmbientTrackRow(video = v, horizontalPad = 0.dp, onPlay = { onPlayVideo(v) }, onDownload = { onRequestDownload(v, "AUDIO") })
                                                }
                                            }
                                            if (pair.size < cols) Spacer(modifier = Modifier.weight(1f))
                                        }
                                    }
                                }
                            }
                            HomeSection.SAVED -> {
                                if (savedItems.isEmpty()) {
                                    EmptyAmbientHint("Save tracks to a playlist from the player to keep them here.")
                                } else {
                                    savedItems.map { item ->
                                        VideoSummary(item.videoUrl, item.title, item.uploaderName, null, item.thumbnailUrl, item.durationSeconds, 0L, false)
                                    }.chunked(cols).forEach { pair ->
                                        Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                            pair.forEach { v ->
                                                Box(modifier = Modifier.weight(1f)) {
                                                    AmbientTrackRow(video = v, horizontalPad = 0.dp, onPlay = { onPlayVideo(v) }, onDownload = { onRequestDownload(v, "AUDIO") })
                                                }
                                            }
                                            if (pair.size < cols) Spacer(modifier = Modifier.weight(1f))
                                        }
                                    }
                                }
                            }
                            HomeSection.DOWNLOADS -> {
                                if (downloads.isEmpty()) {
                                    EmptyAmbientHint("Offline audio & video downloads will appear here. Saved to Download/PrivateTube/.")
                                } else {
                                    downloads.forEach { dl ->
                                        Card(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 20.dp)
                                                .clickable(enabled = dl.status == "COMPLETED" && dl.fileUri != null) {
                                                    dl.fileUri?.let { uri ->
                                                        onPlayOffline(uri, dl.title, dl.uploaderName, dl.thumbnailUrl, dl.mediaType == "AUDIO")
                                                    }
                                                },
                                            shape = RoundedCornerShape(16.dp),
                                            colors = CardDefaults.cardColors(containerColor = palette.cardBackground.copy(alpha = 0.88f)),
                                            border = BorderStroke(1.dp, palette.glassBorder)
                                        ) {
                                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                                    AsyncImage(
                                                        model = dl.thumbnailUrl,
                                                        contentDescription = dl.title,
                                                        contentScale = ContentScale.Crop,
                                                        modifier = Modifier.size(64.dp, 46.dp).clip(RoundedCornerShape(10.dp))
                                                    )
                                                    Column(modifier = Modifier.weight(1f)) {
                                                        Text(dl.title, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyMedium, color = palette.primaryText)
                                                        val statusLine = when (dl.status) {
                                                            "RUNNING" -> "${dl.mediaType} • Downloading ${dl.progressPercent}%"
                                                            "QUEUED" -> "${dl.mediaType} • Queued (waiting for network)"
                                                            "COMPLETED" -> "${dl.mediaType} • Ready offline"
                                                            "FAILED" -> "${dl.mediaType} • Failed: ${dl.errorMessage ?: "error"}"
                                                            else -> "${dl.mediaType} • ${dl.status}"
                                                        }
                                                        Text(statusLine, maxLines = 2, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.labelSmall, color = if (dl.status == "FAILED") palette.error else palette.secondaryText)
                                                    }
                                                    if (dl.status == "RUNNING" || dl.status == "QUEUED") {
                                                        IconButton(onClick = { scope.launch { downloadManager.cancelDownload(dl.downloadId) } }) {
                                                            Icon(Icons.Default.Close, contentDescription = "Cancel", tint = palette.secondaryText)
                                                        }
                                                    } else {
                                                        IconButton(onClick = { scope.launch { downloadManager.deleteRecord(dl.downloadId) } }) {
                                                            Icon(Icons.Default.Delete, contentDescription = "Remove", tint = palette.secondaryText)
                                                        }
                                                    }
                                                }
                                                if (dl.status == "RUNNING" || dl.status == "QUEUED") {
                                                    LinearProgressIndicator(
                                                        progress = { (dl.progressPercent / 100f).coerceIn(0f, 1f) },
                                                        modifier = Modifier.fillMaxWidth().height(3.dp).clip(RoundedCornerShape(2.dp)),
                                                        color = palette.progressBar,
                                                        trackColor = palette.glassBorder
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
        }
    }
}

/**
 * Tactile 3D-feel section button: lifts upward, grows slightly taller & bolder,
 * and reveals a bevel highlight & drop shadow when selected.
 */
@Composable
private fun ElevatedSectionPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val palette = LocalAmbientPalette.current
    val liftY by animateDpAsState(
        targetValue = if (selected) (-3).dp else 0.dp,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "pillLift"
    )
    val verticalPad by animateDpAsState(
        targetValue = if (selected) 11.dp else 8.dp,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "pillPad"
    )
    val scale by animateFloatAsState(
        targetValue = if (selected) 1.05f else 1.0f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "pillScale"
    )
    val elevation by animateDpAsState(
        targetValue = if (selected) 12.dp else 2.dp,
        label = "pillElevation"
    )

    val bgBrush = if (selected) {
        Brush.verticalGradient(
            listOf(
                palette.primaryAccent.copy(alpha = 0.92f),
                palette.primaryAccent.copy(alpha = 0.68f)
            )
        )
    } else {
        Brush.verticalGradient(
            listOf(
                palette.elevatedSurface.copy(alpha = 0.88f),
                palette.cardBackground.copy(alpha = 0.72f)
            )
        )
    }

    Box(
        modifier = Modifier
            .offset(y = liftY)
            .scale(scale)
            .shadow(elevation, RoundedCornerShape(18.dp))
            .clip(RoundedCornerShape(18.dp))
            .background(bgBrush)
            .border(
                width = if (selected) 1.5.dp else 1.dp,
                color = if (selected) palette.primaryText.copy(alpha = 0.55f) else palette.glassBorder,
                shape = RoundedCornerShape(18.dp)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = verticalPad),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
            color = if (selected) palette.background else palette.primaryText.copy(alpha = 0.90f)
        )
    }
}

@Composable
private fun FrostedReleaseCard(video: VideoSummary, onPlay: () -> Unit) {
    val palette = LocalAmbientPalette.current
    Surface(
        modifier = Modifier.width(292.dp).shadow(10.dp, RoundedCornerShape(18.dp)).clickable(onClick = onPlay),
        shape = RoundedCornerShape(18.dp),
        color = palette.glassOverlay,
        border = BorderStroke(1.dp, palette.glassBorder)
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = video.title,
                    style = MaterialTheme.typography.titleMedium.copy(fontFamily = FontFamily.Serif),
                    color = palette.primaryText,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                if (video.durationSeconds > 0L) {
                    Text(formatMinutes(video.durationSeconds), style = MaterialTheme.typography.labelSmall, color = palette.secondaryText)
                }
                Text(
                    text = video.uploaderName,
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.secondaryText.copy(alpha = 0.85f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Box(
                modifier = Modifier.size(96.dp).clip(RoundedCornerShape(14.dp)),
                contentAlignment = Alignment.Center
            ) {
                AsyncImage(model = video.thumbnailUrl, contentDescription = video.title, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(palette.background.copy(alpha = 0.56f))
                        .border(1.dp, palette.primaryText.copy(alpha = 0.45f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Default.PlayArrow, contentDescription = "Play", tint = palette.primaryText, modifier = Modifier.size(20.dp))
                }
            }
        }
    }
}

@Composable
private fun AmbientTrackRow(video: VideoSummary, horizontalPad: Dp = 20.dp, onPlay: () -> Unit, onDownload: () -> Unit) {
    val palette = LocalAmbientPalette.current
    Surface(
        modifier = Modifier.fillMaxWidth().padding(horizontal = horizontalPad).clickable(onClick = onPlay),
        shape = RoundedCornerShape(16.dp),
        color = palette.cardBackground.copy(alpha = 0.86f),
        border = BorderStroke(1.dp, palette.glassBorder)
    ) {
        Row(
            modifier = Modifier.padding(10.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AsyncImage(model = video.thumbnailUrl, contentDescription = video.title, contentScale = ContentScale.Crop, modifier = Modifier.size(64.dp, 48.dp).clip(RoundedCornerShape(10.dp)))
            Column(modifier = Modifier.weight(1f)) {
                Text(video.title, style = MaterialTheme.typography.bodyMedium, color = palette.primaryText, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = buildString {
                        append(video.uploaderName)
                        if (video.durationSeconds > 0L) {
                            append(" • ")
                            append(formatMinutes(video.durationSeconds))
                        }
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.secondaryText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            IconButton(onClick = onDownload) {
                Icon(Icons.Default.Download, contentDescription = "Download audio", tint = palette.secondaryText, modifier = Modifier.size(20.dp))
            }
        }
    }
}

@Composable
private fun EmptyAmbientHint(message: String) {
    val palette = LocalAmbientPalette.current
    Surface(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),
        shape = RoundedCornerShape(16.dp),
        color = palette.glassOverlay,
        border = BorderStroke(1.dp, palette.glassBorder)
    ) {
        Text(message, modifier = Modifier.padding(16.dp), style = MaterialTheme.typography.bodySmall, color = palette.secondaryText)
    }
}

private fun formatMinutes(durationSeconds: Long): String {
    val mins = durationSeconds / 60L
    val secs = durationSeconds % 60L
    return if (mins >= 1L) "${mins} mins" else "${secs}s"
}
