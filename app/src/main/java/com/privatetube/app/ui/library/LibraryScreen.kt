package com.privatetube.app.ui.library

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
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
import com.privatetube.app.ui.theme.ErrorRed
import com.privatetube.app.ui.theme.GlassBorder
import com.privatetube.app.ui.theme.GlassSurface
import com.privatetube.app.ui.theme.OnWarmAmber
import com.privatetube.app.ui.theme.TextPrimary
import com.privatetube.app.ui.theme.TextSecondary
import com.privatetube.app.ui.theme.WarmAmber
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

private enum class LibraryTab(val label: String) {
    HISTORY("History"),
    PLAYLISTS("Playlists"),
    SUBSCRIPTIONS("Subscriptions"),
    BACKUP("Backup")
}

@Composable
fun LibraryScreen(
    onBack: () -> Unit,
    onPlayVideo: (VideoSummary) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val store = remember { RoomLocalLibraryStore.getInstance(context) }
    val prefs = remember { PlaybackPreferences(context) }
    val restoreManager = remember {
        BackupRestoreManager(store) { settings ->
            prefs.setPlaybackMode(settings.playbackMode)
            prefs.setMaxResolution(settings.maxResolution)
            prefs.setPlaybackSpeed(settings.playbackSpeed)
        }
    }

    val history by store.observeHistory().collectAsState(initial = emptyList())
    val subscriptions by store.observeSubscriptions().collectAsState(initial = emptyList())
    val playlists by store.observePlaylists().collectAsState(initial = emptyList())

    var selectedTab by remember { mutableStateOf(LibraryTab.HISTORY) }
    var selectedPlaylistId by remember { mutableStateOf<Long?>(null) }
    var showCreatePlaylistDialog by remember { mutableStateOf(false) }
    var newPlaylistName by remember { mutableStateOf("") }

    var statusMessage by remember { mutableStateOf<String?>(null) }
    var isErrorStatus by remember { mutableStateOf(false) }
    var pendingFullBackup by remember { mutableStateOf<FullBackupData?>(null) }

    val exportNewPipeLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val subs = store.getSubscriptionsOnce()
            val json = BackupSerializer.exportNewPipeSubscriptions(subs, BuildConfig.VERSION_NAME, BuildConfig.VERSION_CODE)
            val ok = SafBackupHelper.writeUtf8(context, uri, json)
            isErrorStatus = !ok
            statusMessage = if (ok) "Exported ${subs.size} subscriptions (NewPipe JSON)." else "Failed to write export file."
        }
    }

    val importNewPipeLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val json = SafBackupHelper.readUtf8(context, uri) ?: return@launch
            when (val res = restoreManager.restoreNewPipeSubscriptions(json)) {
                is RestoreResult.NewPipeSuccess -> {
                    isErrorStatus = false
                    statusMessage = buildString {
                        append("Imported ${res.importedCount} YouTube subscriptions.")
                        if (res.skippedNonYouTubeCount > 0) {
                            append(" (${res.skippedNonYouTubeCount} non-YouTube entries skipped.)")
                        }
                    }
                }
                is RestoreResult.Invalid -> {
                    isErrorStatus = true
                    statusMessage = res.reason
                }
                else -> Unit
            }
        }
    }

    val exportFullLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val data = FullBackupData(
                settings = BackupSettings(
                    playbackMode = prefs.playbackModeFlow.first(),
                    maxResolution = prefs.maxResolutionFlow.first(),
                    playbackSpeed = prefs.playbackSpeedFlow.first()
                ),
                subscriptions = store.getSubscriptionsOnce(),
                history = store.getHistoryOnce(),
                playlists = store.getPlaylistsWithItemsOnce()
            )
            val json = BackupSerializer.exportFullBackup(data)
            val ok = SafBackupHelper.writeUtf8(context, uri, json)
            isErrorStatus = !ok
            statusMessage = if (ok) "Full backup exported successfully." else "Failed to write full backup."
        }
    }

    val importFullLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val json = SafBackupHelper.readUtf8(context, uri) ?: return@launch
            when (val parsed = BackupSerializer.parseFullBackup(json)) {
                is ParsedBackup.Invalid -> {
                    isErrorStatus = true
                    statusMessage = parsed.reason
                }
                is ParsedBackup.Success -> {
                    pendingFullBackup = parsed.data
                }
            }
        }
    }

    pendingFullBackup?.let { validated ->
        AlertDialog(
            onDismissRequest = { pendingFullBackup = null },
            title = { Text("Replace entire library?") },
            text = {
                Text(
                    "This will replace all current subscriptions, watch history, playlists, and settings with the backup (${validated.subscriptions.size} subscriptions, ${validated.history.size} history items, ${validated.playlists.size} playlists). This cannot be undone."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val toRestore = validated
                        pendingFullBackup = null
                        scope.launch {
                            val res = restoreManager.restoreValidatedFullBackup(toRestore)
                            isErrorStatus = false
                            statusMessage = "Restored ${res.subscriptionsCount} subscriptions, ${res.historyCount} history items, and ${res.playlistsCount} playlists."
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = WarmAmber, contentColor = OnWarmAmber)
                ) {
                    Text("Replace All", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingFullBackup = null }) {
                    Text("Cancel", color = TextSecondary)
                }
            }
        )
    }

    if (showCreatePlaylistDialog) {
        AlertDialog(
            onDismissRequest = { showCreatePlaylistDialog = false },
            title = { Text("New Local Playlist") },
            text = {
                OutlinedTextField(
                    value = newPlaylistName,
                    onValueChange = { newPlaylistName = it },
                    singleLine = true,
                    placeholder = { Text("Playlist name") }
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val trimmed = newPlaylistName.trim()
                        if (trimmed.isNotEmpty()) {
                            scope.launch { store.createPlaylist(trimmed) }
                        }
                        newPlaylistName = ""
                        showCreatePlaylistDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = WarmAmber, contentColor = OnWarmAmber)
                ) {
                    Text("Create")
                }
            },
            dismissButton = {
                TextButton(onClick = { showCreatePlaylistDialog = false }) {
                    Text("Cancel", color = TextSecondary)
                }
            }
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = TextPrimary)
                }
                Text("Library", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            }
            if (selectedTab == LibraryTab.PLAYLISTS) {
                IconButton(onClick = { showCreatePlaylistDialog = true }) {
                    Icon(Icons.Default.Add, contentDescription = "New Playlist", tint = WarmAmber)
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            LibraryTab.entries.forEach { tab ->
                val active = tab == selectedTab
                AssistChip(
                    onClick = {
                        selectedTab = tab
                        selectedPlaylistId = null
                    },
                    label = {
                        Text(
                            text = tab.label,
                            color = if (active) OnWarmAmber else TextPrimary,
                            fontWeight = if (active) FontWeight.Bold else FontWeight.Normal
                        )
                    },
                    colors = AssistChipDefaults.assistChipColors(
                        containerColor = if (active) WarmAmber else GlassSurface
                    ),
                    border = BorderStroke(1.dp, if (active) WarmAmber else GlassBorder)
                )
            }
        }

        statusMessage?.let { msg ->
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = GlassSurface),
                border = BorderStroke(1.dp, if (isErrorStatus) ErrorRed else WarmAmber)
            ) {
                Text(
                    text = msg,
                    modifier = Modifier.padding(12.dp),
                    color = if (isErrorStatus) ErrorRed else WarmAmber,
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }

        when (selectedTab) {
            LibraryTab.HISTORY -> {
                if (history.isEmpty()) {
                    Text("No watch history yet.", color = TextSecondary)
                } else {
                    LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(history, key = { it.videoUrl }) { h ->
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        onPlayVideo(
                                            VideoSummary(
                                                url = h.videoUrl,
                                                title = h.title,
                                                uploaderName = h.uploaderName,
                                                uploaderUrl = h.uploaderUrl,
                                                thumbnailUrl = h.thumbnailUrl,
                                                durationSeconds = h.durationSeconds,
                                                viewCount = 0L,
                                                isLive = false
                                            )
                                        )
                                    },
                                shape = RoundedCornerShape(14.dp),
                                colors = CardDefaults.cardColors(containerColor = GlassSurface),
                                border = BorderStroke(1.dp, GlassBorder)
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    AsyncImage(
                                        model = h.thumbnailUrl,
                                        contentDescription = h.title,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.size(88.dp, 50.dp).clip(RoundedCornerShape(8.dp))
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(h.title, maxLines = 2, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                                        Text(
                                            text = "${h.uploaderName} • Resume ${formatMs(h.lastPositionMs)}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = TextSecondary
                                        )
                                    }
                                    IconButton(onClick = { scope.launch { store.deleteHistoryItem(h.videoUrl) } }) {
                                        Icon(Icons.Default.Delete, contentDescription = "Delete", tint = TextSecondary)
                                    }
                                }
                            }
                        }
                    }
                }
            }
            LibraryTab.SUBSCRIPTIONS -> {
                if (subscriptions.isEmpty()) {
                    Text("No subscriptions yet. Tap Subscribe in the player or import a NewPipe JSON.", color = TextSecondary)
                } else {
                    LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(subscriptions, key = { it.channelUrl }) { sub ->
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(14.dp),
                                colors = CardDefaults.cardColors(containerColor = GlassSurface),
                                border = BorderStroke(1.dp, GlassBorder)
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(sub.name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                                        Text(sub.channelUrl, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                                    }
                                    IconButton(onClick = { scope.launch { store.removeSubscription(sub.channelUrl) } }) {
                                        Icon(Icons.Default.Delete, contentDescription = "Unsubscribe", tint = TextSecondary)
                                    }
                                }
                            }
                        }
                    }
                }
            }
            LibraryTab.PLAYLISTS -> {
                val openId = selectedPlaylistId
                if (openId != null) {
                    val items by store.observePlaylistItems(openId).collectAsState(initial = emptyList())
                    OutlinedButton(onClick = { selectedPlaylistId = null }) { Text("Back to Playlists") }
                    LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(items, key = { it.rowId }) { item ->
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        onPlayVideo(
                                            VideoSummary(
                                                url = item.videoUrl,
                                                title = item.title,
                                                uploaderName = item.uploaderName,
                                                uploaderUrl = null,
                                                thumbnailUrl = item.thumbnailUrl,
                                                durationSeconds = item.durationSeconds,
                                                viewCount = 0L,
                                                isLive = false
                                            )
                                        )
                                    },
                                shape = RoundedCornerShape(14.dp),
                                colors = CardDefaults.cardColors(containerColor = GlassSurface),
                                border = BorderStroke(1.dp, GlassBorder)
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(item.title, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyMedium)
                                        Text(item.uploaderName, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                                    }
                                    IconButton(onClick = { scope.launch { store.removeVideoFromPlaylist(openId, item.videoUrl) } }) {
                                        Icon(Icons.Default.Delete, contentDescription = "Remove", tint = TextSecondary)
                                    }
                                }
                            }
                        }
                    }
                } else {
                    if (playlists.isEmpty()) {
                        Text("No local playlists yet. Tap + above to create one.", color = TextSecondary)
                    } else {
                        LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(playlists, key = { it.id }) { pl ->
                                Card(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { selectedPlaylistId = pl.id },
                                    shape = RoundedCornerShape(14.dp),
                                    colors = CardDefaults.cardColors(containerColor = GlassSurface),
                                    border = BorderStroke(1.dp, GlassBorder)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(14.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(pl.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                        IconButton(onClick = { scope.launch { store.deletePlaylist(pl.id) } }) {
                                            Icon(Icons.Default.Delete, contentDescription = "Delete playlist", tint = TextSecondary)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
            LibraryTab.BACKUP -> {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = GlassSurface),
                    border = BorderStroke(1.dp, GlassBorder)
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("NewPipe Subscriptions (JSON)", color = WarmAmber, fontWeight = FontWeight.Bold)
                        Text("Replaces subscriptions only; history and playlists stay untouched.", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = { exportNewPipeLauncher.launch("privatetube-subscriptions.json") },
                                colors = ButtonDefaults.buttonColors(containerColor = WarmAmber, contentColor = OnWarmAmber)
                            ) { Text("Export") }
                            OutlinedButton(
                                onClick = { importNewPipeLauncher.launch(arrayOf("application/json", "*/*")) }
                            ) { Text("Import") }
                        }
                    }
                }

                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = GlassSurface),
                    border = BorderStroke(1.dp, GlassBorder)
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Full PrivateTube Backup (JSON)", color = WarmAmber, fontWeight = FontWeight.Bold)
                        Text("Includes subscriptions, watch history, local playlists, and settings.", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = { exportFullLauncher.launch("privatetube-full-backup.json") },
                                colors = ButtonDefaults.buttonColors(containerColor = WarmAmber, contentColor = OnWarmAmber)
                            ) { Text("Export Full") }
                            OutlinedButton(
                                onClick = { importFullLauncher.launch(arrayOf("application/json", "*/*")) }
                            ) { Text("Restore Full") }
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
