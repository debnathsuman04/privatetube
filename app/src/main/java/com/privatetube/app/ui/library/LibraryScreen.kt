package com.privatetube.app.ui.library

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.privatetube.app.BuildConfig
import com.privatetube.app.data.backup.BackupRestoreManager
import com.privatetube.app.data.backup.BackupSerializer
import com.privatetube.app.data.backup.BackupSettings
import com.privatetube.app.data.backup.FullBackupData
import com.privatetube.app.data.backup.ParsedBackup
import com.privatetube.app.data.backup.RestoreResult
import com.privatetube.app.data.backup.SafBackupHelper
import com.privatetube.app.data.local.RoomLocalLibraryStore
import com.privatetube.app.data.preferences.PlaybackPreferences
import com.privatetube.app.domain.model.VideoSummary
import com.privatetube.app.ui.theme.LocalAmbientPalette
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

private enum class FavoritesMode(val label: String) {
    OVERVIEW("Favorites"),
    SUBSCRIPTIONS("Subscriptions"),
    BACKUP("Backups")
}

@Composable
fun LibraryScreen(
    onBack: () -> Unit,
    onActiveArtworkDetected: (String?) -> Unit,
    onPlayVideo: (VideoSummary) -> Unit
) {
    val palette = LocalAmbientPalette.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val store = remember { RoomLocalLibraryStore.getInstance(context) }
    val prefs = remember { PlaybackPreferences(context) }
    val restoreManager = remember { BackupRestoreManager(store, prefs) }

    val history by store.observeHistory().collectAsState(initial = emptyList())
    val subscriptions by store.observeSubscriptions().collectAsState(initial = emptyList())
    val playlists by store.observePlaylists().collectAsState(initial = emptyList())

    val topHistoryArt = history.firstOrNull { !it.thumbnailUrl.isNullOrBlank() }?.thumbnailUrl
    LaunchedEffect(topHistoryArt) {
        onActiveArtworkDetected(topHistoryArt)
    }

    var mode by remember { mutableStateOf(FavoritesMode.OVERVIEW) }
    var openPlaylistId by remember { mutableStateOf<Long?>(null) }
    var showCreatePlaylistDialog by remember { mutableStateOf(false) }
    var newPlaylistName by remember { mutableStateOf("") }
    var statusMessage by remember { mutableStateOf<String?>(null) }
    var isErrorStatus by remember { mutableStateOf(false) }
    var pendingFullRestore by remember { mutableStateOf<FullBackupData?>(null) }

    val exportNewPipeLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            runCatching {
                val subs = store.getSubscriptionsOnce()
                val json = BackupSerializer.exportNewPipeSubscriptions(subs)
                SafBackupHelper.writeUtf8(context.contentResolver, uri, json)
                subs.size
            }.onSuccess { count ->
                isErrorStatus = false
                statusMessage = "Exported $count subscriptions (NewPipe format)."
            }.onFailure { err ->
                isErrorStatus = true
                statusMessage = "Export failed: ${err.message ?: "Unable to write file."}"
            }
        }
    }

    val importNewPipeLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val raw = SafBackupHelper.readUtf8(context.contentResolver, uri)
            if (raw == null) {
                isErrorStatus = true
                statusMessage = "Could not read selected file."
                return@launch
            }
            when (val res = restoreManager.importNewPipeSubscriptions(raw)) {
                is RestoreResult.SubscriptionsImported -> {
                    isErrorStatus = false
                    statusMessage = "Imported ${res.importedCount} subscriptions" +
                        if (res.skippedNonYouTubeCount > 0) " (${res.skippedNonYouTubeCount} non-YouTube skipped)." else "."
                }
                is RestoreResult.Failed -> {
                    isErrorStatus = true
                    statusMessage = res.reason
                }
                else -> Unit
            }
        }
    }

    val exportFullLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            runCatching {
                val s = prefs.settingsFlow.first()
                val data = FullBackupData(
                    schemaVersion = 1,
                    appVersion = BuildConfig.VERSION_NAME,
                    exportedAtMs = System.currentTimeMillis(),
                    subscriptions = store.getSubscriptionsOnce(),
                    history = store.getHistoryOnce(),
                    playlists = store.getPlaylistsWithItemsOnce(),
                    settings = BackupSettings(s.playbackMode.name, s.maxResolution, s.playbackSpeed)
                )
                val json = BackupSerializer.exportFullBackup(data)
                SafBackupHelper.writeUtf8(context.contentResolver, uri, json)
            }.onSuccess {
                isErrorStatus = false
                statusMessage = "Full PrivateTube backup saved."
            }.onFailure { err ->
                isErrorStatus = true
                statusMessage = "Full backup export failed: ${err.message ?: "Unable to write file."}"
            }
        }
    }

    val importFullLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val raw = SafBackupHelper.readUtf8(context.contentResolver, uri)
            if (raw == null) {
                isErrorStatus = true
                statusMessage = "Could not read selected backup file."
                return@launch
            }
            when (val parsed = BackupSerializer.parseFullBackup(raw)) {
                is ParsedBackup.Success -> pendingFullRestore = parsed.data
                is ParsedBackup.Invalid -> {
                    isErrorStatus = true
                    statusMessage = parsed.reason
                }
            }
        }
    }

    pendingFullRestore?.let { backup ->
        AlertDialog(
            onDismissRequest = { pendingFullRestore = null },
            containerColor = palette.elevatedSurface,
            title = { Text("Replace Local Library?", color = palette.primaryText) },
            text = {
                Text(
                    "Restoring this full backup will replace all current subscriptions, watch history, playlists, and settings. This cannot be undone.",
                    color = palette.secondaryText
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val toRestore = backup
                        pendingFullRestore = null
                        scope.launch {
                            when (val res = restoreManager.applyValidatedFullBackup(toRestore)) {
                                is RestoreResult.FullLibraryRestored -> {
                                    isErrorStatus = false
                                    statusMessage = "Restored ${res.subscriptionsCount} subscriptions, ${res.historyCount} history items, and ${res.playlistsCount} playlists."
                                }
                                is RestoreResult.Failed -> {
                                    isErrorStatus = true
                                    statusMessage = res.reason
                                }
                                else -> Unit
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = palette.primaryAccent, contentColor = palette.background)
                ) { Text("Replace All") }
            },
            dismissButton = {
                TextButton(onClick = { pendingFullRestore = null }) { Text("Cancel", color = palette.secondaryText) }
            }
        )
    }

    if (showCreatePlaylistDialog) {
        AlertDialog(
            onDismissRequest = { showCreatePlaylistDialog = false },
            containerColor = palette.elevatedSurface,
            title = { Text("New Playlist", color = palette.primaryText) },
            text = {
                OutlinedTextField(
                    value = newPlaylistName,
                    onValueChange = { newPlaylistName = it },
                    placeholder = { Text("e.g., Shrouded, Light, Night Rain", color = palette.secondaryText) },
                    singleLine = true
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val trimmed = newPlaylistName.trim()
                        if (trimmed.isNotEmpty()) scope.launch { store.createPlaylist(trimmed) }
                        newPlaylistName = ""
                        showCreatePlaylistDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = palette.primaryAccent, contentColor = palette.background)
                ) { Text("Create") }
            },
            dismissButton = {
                TextButton(onClick = { showCreatePlaylistDialog = false }) { Text("Cancel", color = palette.secondaryText) }
            }
        )
    }

    val openedId = openPlaylistId
    if (openedId != null) {
        val openedPlaylist = playlists.firstOrNull { it.id == openedId }
        val items by store.observePlaylistItems(openedId).collectAsState(initial = emptyList())
        Column(
            modifier = Modifier.fillMaxSize().background(palette.background).padding(horizontal = 20.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { openPlaylistId = null }) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = palette.primaryText)
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(openedPlaylist?.name ?: "Playlist", style = MaterialTheme.typography.titleLarge.copy(fontFamily = FontFamily.Serif), color = palette.primaryText)
                    Text("${items.size} tracks", style = MaterialTheme.typography.labelSmall, color = palette.secondaryText)
                }
                if (openedPlaylist != null) {
                    IconButton(onClick = {
                        scope.launch { store.deletePlaylist(openedPlaylist.id) }
                        openPlaylistId = null
                    }) {
                        Icon(Icons.Default.Delete, contentDescription = "Delete playlist", tint = palette.secondaryText)
                    }
                }
            }
            LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(items, key = { it.videoUrl }) { item ->
                    Surface(
                        modifier = Modifier.fillMaxWidth().clickable {
                            onPlayVideo(VideoSummary(item.videoUrl, item.title, item.uploaderName, null, item.thumbnailUrl, item.durationSeconds, 0L, false))
                        },
                        shape = RoundedCornerShape(14.dp),
                        color = palette.cardBackground,
                        border = BorderStroke(1.dp, palette.glassBorder)
                    ) {
                        Row(modifier = Modifier.padding(10.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            AsyncImage(model = item.thumbnailUrl, contentDescription = item.title, contentScale = ContentScale.Crop, modifier = Modifier.size(56.dp, 42.dp).clip(RoundedCornerShape(8.dp)))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(item.title, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyMedium, color = palette.primaryText)
                                Text(item.uploaderName, maxLines = 1, style = MaterialTheme.typography.labelSmall, color = palette.secondaryText)
                            }
                            IconButton(onClick = { scope.launch { store.removeVideoFromPlaylist(openedId, item.videoUrl) } }) {
                                Icon(Icons.Default.Delete, contentDescription = "Remove", tint = palette.secondaryText)
                            }
                        }
                    }
                }
            }
        }
        return
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().background(palette.background),
        contentPadding = PaddingValues(top = 20.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        item {
            Column(modifier = Modifier.padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Favorites", style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Medium, color = palette.primaryText)
                Text("Your quiet library — stored privately on this device", style = MaterialTheme.typography.bodySmall, color = palette.secondaryText)
                Spacer(modifier = Modifier.height(6.dp))
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FavoritesMode.entries.forEach { tab ->
                        val selected = mode == tab
                        AssistChip(
                            onClick = { mode = tab },
                            label = { Text(tab.label) },
                            shape = RoundedCornerShape(14.dp),
                            colors = AssistChipDefaults.assistChipColors(
                                containerColor = if (selected) palette.controlHighlight else palette.cardBackground,
                                labelColor = if (selected) palette.primaryText else palette.secondaryText
                            ),
                            border = BorderStroke(1.dp, if (selected) palette.primaryAccent else palette.glassBorder)
                        )
                    }
                }
            }
        }

        statusMessage?.let { msg ->
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),
                    shape = RoundedCornerShape(14.dp),
                    color = palette.cardBackground,
                    border = BorderStroke(1.dp, if (isErrorStatus) palette.error else palette.primaryAccent)
                ) {
                    Text(msg, modifier = Modifier.padding(14.dp), style = MaterialTheme.typography.bodySmall, color = if (isErrorStatus) palette.error else palette.primaryText)
                }
            }
        }

        when (mode) {
            FavoritesMode.OVERVIEW -> {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text("Last listened", modifier = Modifier.padding(horizontal = 20.dp), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Medium, color = palette.primaryText)
                        if (history.isEmpty()) {
                            Surface(modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp), shape = RoundedCornerShape(16.dp), color = palette.cardBackground, border = BorderStroke(1.dp, palette.glassBorder)) {
                                Text("Tracks you listen to will appear here.", modifier = Modifier.padding(16.dp), style = MaterialTheme.typography.bodySmall, color = palette.secondaryText)
                            }
                        } else {
                            LazyRow(contentPadding = PaddingValues(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                items(history.take(15), key = { it.videoUrl }) { h ->
                                    Box(
                                        modifier = Modifier
                                            .width(126.dp)
                                            .height(164.dp)
                                            .clip(RoundedCornerShape(16.dp))
                                            .background(palette.elevatedSurface)
                                            .clickable {
                                                onPlayVideo(VideoSummary(h.videoUrl, h.title, h.uploaderName, null, h.thumbnailUrl, h.durationSeconds, 0L, false))
                                            }
                                    ) {
                                        AsyncImage(model = h.thumbnailUrl, contentDescription = h.title, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                                        Box(
                                            modifier = Modifier.fillMaxSize().background(
                                                Brush.verticalGradient(listOf(palette.background.copy(alpha = 0.56f), Color.Transparent, palette.background.copy(alpha = 0.82f)))
                                            )
                                        )
                                        Column(modifier = Modifier.fillMaxSize().padding(12.dp), verticalArrangement = Arrangement.SpaceBetween) {
                                            Text(h.title, style = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Serif), color = palette.primaryText, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                            Text(if (h.durationSeconds >= 60L) "${h.durationSeconds / 60L} mins" else "${h.durationSeconds}s", style = MaterialTheme.typography.labelSmall, color = palette.secondaryText)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                item {
                    Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Playlists", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Medium, color = palette.primaryText)
                        TextButton(onClick = { showCreatePlaylistDialog = true }) {
                            Icon(Icons.Default.Add, contentDescription = null, tint = palette.primaryAccent, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("New", color = palette.primaryAccent)
                        }
                    }
                }

                if (playlists.isEmpty()) {
                    item {
                        Surface(modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp), shape = RoundedCornerShape(16.dp), color = palette.cardBackground, border = BorderStroke(1.dp, palette.glassBorder)) {
                            Text("Create a playlist to group your favorite sessions.", modifier = Modifier.padding(16.dp), style = MaterialTheme.typography.bodySmall, color = palette.secondaryText)
                        }
                    }
                } else {
                    val rows = playlists.chunked(2)
                    items(rows) { pair ->
                        Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                            pair.forEach { pl ->
                                val plItems by store.observePlaylistItems(pl.id).collectAsState(initial = emptyList())
                                val thumbs = plItems.mapNotNull { it.thumbnailUrl }.take(4)
                                Column(modifier = Modifier.weight(1f).clickable { openPlaylistId = pl.id }, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    PlaylistCollageCard(thumbnails = thumbs)
                                    Text(pl.name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium, color = palette.primaryText, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text("${plItems.size} tracks", style = MaterialTheme.typography.labelSmall, color = palette.secondaryText)
                                }
                            }
                            if (pair.size == 1) Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }

            FavoritesMode.SUBSCRIPTIONS -> {
                if (subscriptions.isEmpty()) {
                    item {
                        Surface(modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp), shape = RoundedCornerShape(16.dp), color = palette.cardBackground, border = BorderStroke(1.dp, palette.glassBorder)) {
                            Text("No local subscriptions yet. Tap Save in the player or import a NewPipe file under Backups.", modifier = Modifier.padding(16.dp), style = MaterialTheme.typography.bodySmall, color = palette.secondaryText)
                        }
                    }
                } else {
                    items(subscriptions, key = { it.channelUrl }) { sub ->
                        Surface(modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp), shape = RoundedCornerShape(14.dp), color = palette.cardBackground, border = BorderStroke(1.dp, palette.glassBorder)) {
                            Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                AsyncImage(model = sub.avatarUrl, contentDescription = sub.name, contentScale = ContentScale.Crop, modifier = Modifier.size(40.dp).clip(RoundedCornerShape(10.dp)))
                                Text(sub.name, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, color = palette.primaryText, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                IconButton(onClick = { scope.launch { store.removeSubscription(sub.channelUrl) } }) {
                                    Icon(Icons.Default.Delete, contentDescription = "Unsubscribe", tint = palette.secondaryText)
                                }
                            }
                        }
                    }
                }
            }

            FavoritesMode.BACKUP -> {
                item {
                    Column(modifier = Modifier.padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Card(shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = palette.cardBackground), border = BorderStroke(1.dp, palette.glassBorder)) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text("NewPipe Subscriptions (JSON)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = palette.primaryText)
                                Text("Imports or exports only subscriptions — history and playlists stay untouched.", style = MaterialTheme.typography.bodySmall, color = palette.secondaryText)
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    OutlinedButton(onClick = { exportNewPipeLauncher.launch("privatetube-subscriptions.json") }, border = BorderStroke(1.dp, palette.primaryAccent)) {
                                        Text("Export", color = palette.primaryText)
                                    }
                                    Button(onClick = { importNewPipeLauncher.launch(arrayOf("application/json", "*/*")) }, colors = ButtonDefaults.buttonColors(containerColor = palette.primaryAccent, contentColor = palette.background)) {
                                        Text("Import")
                                    }
                                }
                            }
                        }
                        Card(shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = palette.cardBackground), border = BorderStroke(1.dp, palette.glassBorder)) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text("Full PrivateTube Backup (JSON)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = palette.primaryText)
                                Text("Saves subscriptions, watch history, playlists, and settings together. Files are validated before replacing anything.", style = MaterialTheme.typography.bodySmall, color = palette.secondaryText)
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    OutlinedButton(onClick = { exportFullLauncher.launch("privatetube-full-backup.json") }, border = BorderStroke(1.dp, palette.primaryAccent)) {
                                        Text("Export Full", color = palette.primaryText)
                                    }
                                    Button(onClick = { importFullLauncher.launch(arrayOf("application/json", "*/*")) }, colors = ButtonDefaults.buttonColors(containerColor = palette.secondaryAccent, contentColor = palette.background)) {
                                        Text("Restore Full")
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
private fun PlaylistCollageCard(thumbnails: List<String>) {
    val palette = LocalAmbientPalette.current
    Box(modifier = Modifier.fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(16.dp)).background(palette.elevatedSurface)) {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
                CollageTile(url = thumbnails.getOrNull(0), color = palette.atmosphereTop, modifier = Modifier.weight(1f).fillMaxHeight())
                CollageTile(url = thumbnails.getOrNull(1), color = palette.atmosphereMid, modifier = Modifier.weight(1f).fillMaxHeight())
            }
            Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
                CollageTile(url = thumbnails.getOrNull(2), color = palette.cardBackground, modifier = Modifier.weight(1f).fillMaxHeight())
                CollageTile(url = thumbnails.getOrNull(3), color = palette.elevatedSurface, modifier = Modifier.weight(1f).fillMaxHeight())
            }
        }
    }
}

@Composable
private fun CollageTile(url: String?, color: Color, modifier: Modifier) {
    Box(modifier = modifier.background(color)) {
        if (!url.isNullOrBlank()) {
            AsyncImage(model = url, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        }
    }
}
