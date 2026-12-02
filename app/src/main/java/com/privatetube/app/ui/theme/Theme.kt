package com.privatetube.app.ui.theme

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

val LocalAmbientPalette = staticCompositionLocalOf {
    DynamicAmbientPalette.neutralFallback()
}

@Composable
private fun animated(target: Color, label: String): Color {
    val value by animateColorAsState(
        targetValue = target,
        animationSpec = tween(durationMillis = 650, easing = FastOutSlowInEasing),
        label = label
    )
    return value
}

/**
 * Central adaptive theme provider.
 * Priority:
 *  1. Currently playing track artwork (playingArtworkUrl)
 *  2. Active screen featured artwork (screenArtworkUrl)
 *  3. Neutral dark charcoal fallback
 * Smoothly animates all semantic colours across every screen without flashing or reloading.
 */
@Composable
fun PrivateTubeTheme(
    playingArtworkUrl: String? = null,
    screenArtworkUrl: String? = null,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val sessionMood = remember { SessionTimeMood.current() }
    val effectiveUrl = playingArtworkUrl?.takeIf { it.isNotBlank() }
        ?: screenArtworkUrl?.takeIf { it.isNotBlank() }

    var targetPalette by remember(sessionMood) {
        mutableStateOf(DynamicAmbientPalette.neutralFallback(sessionMood))
    }

    LaunchedEffect(effectiveUrl, sessionMood) {
        targetPalette = ArtworkPaletteCache.getOrExtract(context, effectiveUrl, sessionMood)
    }

    val animatedPalette = DynamicAmbientPalette(
        primaryAccent = animated(targetPalette.primaryAccent, "primaryAccent"),
        secondaryAccent = animated(targetPalette.secondaryAccent, "secondaryAccent"),
        background = animated(targetPalette.background, "background"),
        elevatedSurface = animated(targetPalette.elevatedSurface, "elevatedSurface"),
        cardBackground = animated(targetPalette.cardBackground, "cardBackground"),
        glassOverlay = animated(targetPalette.glassOverlay, "glassOverlay"),
        glassBorder = animated(targetPalette.glassBorder, "glassBorder"),
        primaryText = animated(targetPalette.primaryText, "primaryText"),
        secondaryText = animated(targetPalette.secondaryText, "secondaryText"),
        progressBar = animated(targetPalette.progressBar, "progressBar"),
        controlHighlight = animated(targetPalette.controlHighlight, "controlHighlight"),
        navSelectionBackground = animated(targetPalette.navSelectionBackground, "navSelectionBg"),
        navSelectionIcon = animated(targetPalette.navSelectionIcon, "navSelectionIcon"),
        atmosphereTop = animated(targetPalette.atmosphereTop, "atmosphereTop"),
        atmosphereMid = animated(targetPalette.atmosphereMid, "atmosphereMid"),
        error = targetPalette.error
    )

    val colorScheme = darkColorScheme(
        primary = animatedPalette.primaryAccent,
        onPrimary = animatedPalette.background,
        primaryContainer = animatedPalette.elevatedSurface,
        onPrimaryContainer = animatedPalette.primaryText,
        secondary = animatedPalette.secondaryAccent,
        onSecondary = animatedPalette.background,
        background = animatedPalette.background,
        onBackground = animatedPalette.primaryText,
        surface = animatedPalette.background,
        onSurface = animatedPalette.primaryText,
        surfaceVariant = animatedPalette.cardBackground,
        onSurfaceVariant = animatedPalette.secondaryText,
        outline = animatedPalette.glassBorder,
        error = animatedPalette.error,
        onError = animatedPalette.background
    )

    CompositionLocalProvider(LocalAmbientPalette provides animatedPalette) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = PrivateTubeTypography,
            content = content
        )
    }
}
