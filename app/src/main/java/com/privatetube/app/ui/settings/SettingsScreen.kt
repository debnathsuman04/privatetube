package com.privatetube.app.ui.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronRight
import android.widget.Toast
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.TextButton
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.privatetube.app.BuildConfig
import com.privatetube.app.data.preferences.AppSettingsState
import com.privatetube.app.data.local.RoomLocalLibraryStore
import com.privatetube.app.data.preferences.PlaybackPreferences
import com.privatetube.app.ui.theme.LocalAmbientPalette
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen(
    onOpenAbout: () -> Unit,
    onOpenBackup: () -> Unit
) {
    val palette = LocalAmbientPalette.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val prefs = remember { PlaybackPreferences(context) }
    val store = remember { RoomLocalLibraryStore.getInstance(context) }
    var showClearHistoryConfirm by remember { mutableStateOf(false) }
    val settings by prefs.settingsFlow.collectAsState(initial = AppSettingsState())

    val bitrateSteps = listOf(64, 96, 128, 160, 192, 256, 320)
    val resolutionSteps = listOf(360, 480, 720, 1080, 1440, 2160)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background)
            .verticalScroll(rememberScrollState()),
        contentAlignment = Alignment.TopCenter
    ) {
    Column(
        modifier = Modifier
            .widthIn(max = 720.dp)
            .fillMaxWidth()
            .padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 48.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text("Profile & Settings", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Medium, color = palette.primaryText)

        SettingsCard("Data & Downloads") {
            ToggleRow(
                title = "Data Saver",
                subtitle = "Caps video at 480p, uses lowest audio bitrate, and pauses auto feed refresh on metered networks.",
                checked = settings.dataSaverEnabled,
                onCheckedChange = { scope.launch { prefs.setDataSaverEnabled(it) } }
            )
            ToggleRow(
                title = "Download on mobile data",
                subtitle = "When off, downloads wait for an unmetered Wi-Fi network.",
                checked = settings.downloadOnMobileData,
                onCheckedChange = { scope.launch { prefs.setDownloadOnMobileData(it) } }
            )
        }

        SettingsCard("Audio & Video Quality") {
            Text("Target Audio Bitrate (${settings.targetAudioBitrateKbps} kbps)", style = MaterialTheme.typography.bodyMedium, color = palette.primaryText)
            Text("Picks the closest available stream at or below your target.", style = MaterialTheme.typography.labelSmall, color = palette.secondaryText)
            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                bitrateSteps.forEach { kbps ->
                    val selected = settings.targetAudioBitrateKbps == kbps
                    AssistChip(
                        onClick = { scope.launch { prefs.setTargetAudioBitrateKbps(kbps) } },
                        label = { Text("${kbps}k") },
                        shape = RoundedCornerShape(12.dp),
                        colors = AssistChipDefaults.assistChipColors(
                            containerColor = if (selected) palette.controlHighlight else palette.background,
                            labelColor = if (selected) palette.primaryText else palette.secondaryText
                        ),
                        border = BorderStroke(1.dp, if (selected) palette.primaryAccent else palette.glassBorder)
                    )
                }
            }
            Text("Max Video Resolution (${settings.maxResolution}p)", style = MaterialTheme.typography.bodyMedium, color = palette.primaryText)
            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                resolutionSteps.forEach { h ->
                    val selected = settings.maxResolution == h
                    AssistChip(
                        onClick = { scope.launch { prefs.setMaxResolution(h) } },
                        label = { Text("${h}p") },
                        shape = RoundedCornerShape(12.dp),
                        colors = AssistChipDefaults.assistChipColors(
                            containerColor = if (selected) palette.controlHighlight else palette.background,
                            labelColor = if (selected) palette.primaryText else palette.secondaryText
                        ),
                        border = BorderStroke(1.dp, if (selected) palette.primaryAccent else palette.glassBorder)
                    )
                }
            }
        }

        SettingsCard("Privacy & Lyrics") {
            ToggleRow(
                title = "Show synced lyrics",
                subtitle = "Fetches timed lyrics from LRCLIB while playing. Turn off to disable all lyrics requests.",
                checked = settings.showSyncedLyrics,
                onCheckedChange = { scope.launch { prefs.setShowSyncedLyrics(it) } }
            )
        }

        SettingsCard("Library & App") {
            LinkRow("Backup & Import", "Export or restore subscriptions, history, and playlists", onOpenBackup)
            LinkRow("Clear Cache", "Free temporary image & stream cache without affecting saved data", {
                runCatching {
                    context.cacheDir.listFiles()?.forEach { f ->
                        if (!f.name.startsWith("dl_")) f.deleteRecursively()
                    }
                }
                Toast.makeText(context, "Temporary cache cleared", Toast.LENGTH_SHORT).show()
            })
            LinkRow("Clear Watch History", "Erase all locally saved watch history", { showClearHistoryConfirm = true })
            LinkRow("About PrivateTube", "Version ${BuildConfig.VERSION_NAME} • Philosophy & privacy", onOpenAbout)
        }
    }
    }

    if (showClearHistoryConfirm) {
        AlertDialog(
            onDismissRequest = { showClearHistoryConfirm = false },
            containerColor = palette.elevatedSurface,
            title = { Text("Clear Watch History?", color = palette.primaryText) },
            text = { Text("This will remove all locally stored watch history on this device. Subscriptions and playlists are kept.", color = palette.secondaryText) },
            confirmButton = {
                Button(
                    onClick = {
                        showClearHistoryConfirm = false
                        scope.launch {
                            store.clearHistory()
                            Toast.makeText(context, "Watch history cleared", Toast.LENGTH_SHORT).show()
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = palette.primaryAccent, contentColor = palette.background)
                ) { Text("Clear") }
            },
            dismissButton = {
                TextButton(onClick = { showClearHistoryConfirm = false }) { Text("Cancel", color = palette.secondaryText) }
            }
        )
    }
}

@Composable
private fun SettingsCard(title: String, content: @Composable () -> Unit) {
    val palette = LocalAmbientPalette.current
    Card(shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = palette.cardBackground), border = BorderStroke(1.dp, palette.glassBorder)) {
        Column(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = palette.primaryAccent, fontWeight = FontWeight.SemiBold)
            content()
        }
    }
}

@Composable
private fun ToggleRow(title: String, subtitle: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    val palette = LocalAmbientPalette.current
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = MaterialTheme.typography.bodyMedium, color = palette.primaryText)
            Text(subtitle, style = MaterialTheme.typography.labelSmall, color = palette.secondaryText)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = palette.background,
                checkedTrackColor = palette.primaryAccent,
                uncheckedThumbColor = palette.secondaryText,
                uncheckedTrackColor = palette.background
            )
        )
    }
}

@Composable
private fun LinkRow(title: String, subtitle: String, onClick: () -> Unit) {
    val palette = LocalAmbientPalette.current
    Row(modifier = Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 4.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyMedium, color = palette.primaryText)
            Text(subtitle, style = MaterialTheme.typography.labelSmall, color = palette.secondaryText)
        }
        Icon(Icons.Default.ChevronRight, contentDescription = null, tint = palette.secondaryText)
    }
}
