package com.privatetube.app.ui.player

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.privatetube.app.player.EqualizerState
import com.privatetube.app.player.PlaybackCoordinator
import com.privatetube.app.ui.theme.GlassBorder
import com.privatetube.app.ui.theme.GlassSurface
import com.privatetube.app.ui.theme.OnWarmAmber
import com.privatetube.app.ui.theme.TextPrimary
import com.privatetube.app.ui.theme.TextSecondary
import com.privatetube.app.ui.theme.WarmAmber

@Composable
fun EqualizerDialog(
    state: EqualizerState,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Equalizer")
                Switch(
                    checked = state.isEnabled,
                    onCheckedChange = { PlaybackCoordinator.setEqualizerEnabled(it) },
                    colors = SwitchDefaults.colors(checkedThumbColor = OnWarmAmber, checkedTrackColor = WarmAmber)
                )
            }
        },
        text = {
            if (!state.isSupported) {
                Text("Start playing audio first to attach the device Equalizer.", color = TextSecondary)
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (state.presetNames.isNotEmpty()) {
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            state.presetNames.forEachIndexed { idx, name ->
                                val selected = idx == state.selectedPresetIndex
                                AssistChip(
                                    onClick = { PlaybackCoordinator.selectEqualizerPreset(idx) },
                                    label = { Text(name, color = if (selected) OnWarmAmber else TextPrimary) },
                                    colors = AssistChipDefaults.assistChipColors(
                                        containerColor = if (selected) WarmAmber else GlassSurface
                                    ),
                                    border = BorderStroke(1.dp, if (selected) WarmAmber else GlassBorder)
                                )
                            }
                        }
                    }

                    state.centerFreqHz.forEachIndexed { idx, freqHz ->
                        val level = state.bandLevelsMb.getOrElse(idx) { 0 }
                        val freqLabel = if (freqHz >= 1000) "${freqHz / 1000} kHz" else "$freqHz Hz"
                        Column {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(freqLabel, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                                Text("${level / 100} dB", style = MaterialTheme.typography.labelSmall, color = WarmAmber)
                            }
                            Slider(
                                value = level.toFloat(),
                                onValueChange = { PlaybackCoordinator.setEqualizerBandLevel(idx, it.toInt()) },
                                valueRange = state.minLevelMb.toFloat()..state.maxLevelMb.toFloat(),
                                enabled = state.isEnabled,
                                colors = SliderDefaults.colors(thumbColor = WarmAmber, activeTrackColor = WarmAmber)
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Done", color = WarmAmber) }
        }
    )
}
