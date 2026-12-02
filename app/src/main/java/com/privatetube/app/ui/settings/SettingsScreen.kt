package com.privatetube.app.ui.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material3.AssistChip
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.privatetube.app.data.preferences.AppSettingsState
import com.privatetube.app.data.preferences.PlaybackPreferences
import com.privatetube.app.ui.theme.GlassBorder
import com.privatetube.app.ui.theme.GlassSurface
import com.privatetube.app.ui.theme.OnWarmAmber
import com.privatetube.app.ui.theme.TextPrimary
import com.privatetube.app.ui.theme.TextSecondary
import com.privatetube.app.ui.theme.WarmAmber
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen(
    onOpenAbout: () -> Unit,
    onOpenBackup: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val prefs = remember { PlaybackPreferences(context) }
    val settings by prefs.settingsFlow.collectAsState(initial = AppSettingsState())

    val bitrateSteps = listOf(64, 96, 128, 160, 192, 256, 320)
    val resolutionSteps = listOf(360, 480, 720, 1080, 1440, 2160)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Settings", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)

        // Data Saver & Network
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

        // Selectable Audio Bitrate (64-320 kbps)
        SettingsCard("Target Audio Bitrate (Best Available Match)") {
            Text(
                text = if (settings.dataSaverEnabled) "Data Saver is ON — lowest available bitrate is enforced."
                else "Target: ${settings.targetAudioBitrateKbps} kbps (picks closest real YouTube stream <= target).",
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary
            )
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                bitrateSteps.forEach { kbps ->
                    val active = settings.targetAudioBitrateKbps == kbps
                    AssistChip(
                        onClick = { scope.launch { prefs.setTargetAudioBitrateKbps(kbps) } },
                        label = { Text("${kbps}k", color = if (active) OnWarmAmber else TextPrimary) },
                        colors = AssistChipDefaults.assistChipColors(containerColor = if (active) WarmAmber else GlassSurface),
                        border = BorderStroke(1.dp, if (active) WarmAmber else GlassBorder)
                    )
                }
            }
        }

        // Max Video Resolution
        SettingsCard("Max Video Resolution") {
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                resolutionSteps.forEach { h ->
                    val active = settings.maxResolution == h
                    AssistChip(
                        onClick = { scope.launch { prefs.setMaxResolution(h) } },
                        label = { Text("${h}p", color = if (active) OnWarmAmber else TextPrimary) },
                        colors = AssistChipDefaults.assistChipColors(containerColor = if (active) WarmAmber else GlassSurface),
                        border = BorderStroke(1.dp, if (active) WarmAmber else GlassBorder)
                    )
                }
            }
        }

        // Privacy & Feed
        SettingsCard("Privacy & Feed") {
            ToggleRow(
                title = "Show synced lyrics",
                subtitle = "Fetches live lyrics from LRCLIB using the cleaned song title. Turn off to disable all LRCLIB requests.",
                checked = settings.showSyncedLyrics,
                onCheckedChange = { scope.launch { prefs.setShowSyncedLyrics(it) } }
            )
            ToggleRow(
                title = "Hide Shorts in feeds",
                subtitle = "Filters out videos 60 seconds or shorter from Home feeds.",
                checked = settings.hideShorts,
                onCheckedChange = { scope.launch { prefs.setHideShorts(it) } }
            )
        }

        // Shortcuts
        Card(
            modifier = Modifier.fillMaxWidth().clickable { onOpenBackup() },
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = GlassSurface),
            border = BorderStroke(1.dp, GlassBorder)
        ) {
            Row(modifier = Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Backup & Restore", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
                Icon(Icons.Default.ChevronRight, contentDescription = null, tint = WarmAmber)
            }
        }

        Card(
            modifier = Modifier.fillMaxWidth().clickable { onOpenAbout() },
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = GlassSurface),
            border = BorderStroke(1.dp, GlassBorder)
        ) {
            Row(modifier = Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column {
                    Text("About PrivateTube", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
                    Text("Suman ❤️ Pragati", style = MaterialTheme.typography.labelSmall, color = WarmAmber)
                }
                Icon(Icons.Default.ChevronRight, contentDescription = null, tint = WarmAmber)
            }
        }
    }
}

@Composable
private fun SettingsCard(title: String, content: @Composable () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = GlassSurface),
        border = BorderStroke(1.dp, GlassBorder)
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(title, style = MaterialTheme.typography.labelLarge, color = WarmAmber, fontWeight = FontWeight.Bold)
            content()
        }
    }
}

@Composable
private fun ToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(checkedThumbColor = OnWarmAmber, checkedTrackColor = WarmAmber)
        )
    }
}
