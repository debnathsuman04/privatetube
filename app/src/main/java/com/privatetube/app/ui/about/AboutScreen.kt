package com.privatetube.app.ui.about

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.privatetube.app.BuildConfig
import com.privatetube.app.ui.theme.LocalAmbientPalette
import com.privatetube.app.ui.theme.PrivateTubeLogoMark

@Composable
fun AboutScreen(onBack: () -> Unit) {
    val palette = LocalAmbientPalette.current
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = palette.primaryText)
            }
            Text("About", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Medium, color = palette.primaryText)
        }

        Column(modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            PrivateTubeLogoMark(modifier = Modifier.size(84.dp))
            Spacer(modifier = Modifier.height(12.dp))
            Text("PrivateTube", style = MaterialTheme.typography.headlineSmall.copy(letterSpacing = 2.sp, fontWeight = FontWeight.Light), color = palette.primaryText)
            Text("Version ${BuildConfig.VERSION_NAME}", style = MaterialTheme.typography.bodySmall, color = palette.secondaryText)
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Made with love by Suman ❤️ Pragati",
                style = MaterialTheme.typography.titleSmall.copy(fontFamily = FontFamily.Serif),
                color = palette.primaryAccent,
                textAlign = TextAlign.Center
            )
        }

        Card(shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = palette.cardBackground), border = BorderStroke(1.dp, palette.glassBorder)) {
            Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Designed for Calm Listening", style = MaterialTheme.typography.titleSmall, color = palette.primaryAccent, fontWeight = FontWeight.SemiBold)
                Text(
                    "PrivateTube adapts its entire atmosphere to the artwork of what you are playing—giving you an ad-free, peaceful space for music, live synced lyrics, and offline listening.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.primaryText
                )
            }
        }

        Card(shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = palette.cardBackground), border = BorderStroke(1.dp, palette.glassBorder)) {
            Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Your Privacy", style = MaterialTheme.typography.titleSmall, color = palette.primaryAccent, fontWeight = FontWeight.SemiBold)
                Text("• No ads, no tracking, and no account sign-in needed.", style = MaterialTheme.typography.bodySmall, color = palette.secondaryText)
                Text("• Subscriptions, watch history, playlists, and downloads stay on your phone.", style = MaterialTheme.typography.bodySmall, color = palette.secondaryText)
                Text("• Live lyrics are fetched from LRCLIB only when lyrics are turned on in Settings.", style = MaterialTheme.typography.bodySmall, color = palette.secondaryText)
                Text("• Open-source software licensed under GPL-3.0.", style = MaterialTheme.typography.bodySmall, color = palette.secondaryText)
            }
        }
    }
}
