package com.privatetube.app.ui.about

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.privatetube.app.BuildConfig
import com.privatetube.app.ui.theme.GlassBorder
import com.privatetube.app.ui.theme.GlassSurface
import com.privatetube.app.ui.theme.TextPrimary
import com.privatetube.app.ui.theme.TextSecondary
import com.privatetube.app.ui.theme.WarmAmber

@Composable
fun AboutScreen(onBack: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            IconButton(onClick = onBack) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back",
                    tint = TextPrimary
                )
            }
            Text(
                text = "About PrivateTube",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
        }

        AboutCard(title = "Project & Developer") {
            Text(
                text = "PrivateTube v${BuildConfig.VERSION_NAME}",
                style = MaterialTheme.typography.titleMedium,
                color = WarmAmber,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Developer: SuPra D",
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.SemiBold,
                color = TextPrimary
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "PrivateTube is a lightweight, ad-free, privacy-first YouTube client engineered for speed, distraction-free viewing, background audio playback, and battery-friendly AMOLED dark design.",
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary
            )
        }

        AboutCard(title = "Privacy & Update Guarantees") {
            Text(
                text = """
                    • Zero Google Play Services, Firebase, ads, or analytics SDKs.
                    • No Google account sign-in required; all data stays locally on your device.
                    • android:allowBackup="false" prevents automatic cloud backup of local data.
                    • Manual updates only: PrivateTube never checks for or downloads updates in the background — it updates only when you install a new signed release APK.
                """.trimIndent(),
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary
            )
        }

        AboutCard(title = "Technical Architecture") {
            Text(
                text = """
                    • Language & UI: Kotlin + Jetpack Compose (Material 3 AMOLED #000000 + Warm Amber #F5A623).
                    • Extraction: Powered by NewPipeExtractor via a shared HTTP/2 OkHttp pool with in-memory stream caching.
                    • Playback: AndroidX Media3 (ExoPlayer) with range-chunked streaming, MergingMediaSource for 1080p+, persistent Video/Audio mode, dynamic-aspect PiP, and background MediaSessionService.
                    • Build Pipeline: Automated signed APK builds via GitHub Actions.
                """.trimIndent(),
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary
            )
        }

        AboutCard(title = "License & Notices") {
            Text(
                text = """
                    Licensed under GNU GPL-3.0 (personal use; source must remain open under GPL-3.0 if redistributed).

                    Open-source attributions: NewPipeExtractor (GPL-3.0), AndroidX / Jetpack Compose / Media3 / Room / DataStore (Apache-2.0), OkHttp (Apache-2.0), and Coil (Apache-2.0).
                """.trimIndent(),
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary
            )
        }
    }
}

@Composable
private fun AboutCard(title: String, content: @Composable () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = GlassSurface),
        border = BorderStroke(1.dp, GlassBorder)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge,
                color = WarmAmber,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(modifier = Modifier.height(8.dp))
            content()
        }
    }
}
