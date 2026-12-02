package com.privatetube.app.ui.theme

import android.os.Build
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage

/**
 * Context-aware atmospheric backdrop:
 * Renders the active artwork softly blurred behind a subtle veil tinted by the extracted palette,
 * or a smooth dynamic gradient horizon when no artwork URL is present.
 */
@Composable
fun DynamicAtmosphericBackdrop(
    artworkUrl: String?,
    modifier: Modifier = Modifier
) {
    val palette = LocalAmbientPalette.current
    Box(modifier = modifier.fillMaxSize().background(palette.background)) {
        if (!artworkUrl.isNullOrBlank()) {
            val blurMod = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                Modifier.fillMaxSize().blur(44.dp, BlurredEdgeTreatment.Unbounded)
            } else {
                Modifier.fillMaxSize()
            }
            AsyncImage(
                model = artworkUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = blurMod
            )
        }

        // Dynamic palette-tinted atmospheric depth & readability veil
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height

            drawRect(
                brush = Brush.verticalGradient(
                    colorStops = arrayOf(
                        0.00f to palette.atmosphereTop.copy(alpha = if (artworkUrl.isNullOrBlank()) 0.95f else 0.56f),
                        0.38f to palette.atmosphereMid.copy(alpha = if (artworkUrl.isNullOrBlank()) 0.88f else 0.62f),
                        0.76f to palette.background.copy(alpha = 0.92f),
                        1.00f to palette.background
                    )
                )
            )

            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(palette.primaryAccent.copy(alpha = 0.22f), Color.Transparent),
                    center = Offset(w * 0.52f, h * 0.22f),
                    radius = w * 0.82f
                ),
                radius = w * 0.82f,
                center = Offset(w * 0.52f, h * 0.22f)
            )

            // Subtle layered silhouette horizon
            val ridge = Path().apply {
                moveTo(0f, h * 0.64f)
                cubicTo(w * 0.24f, h * 0.52f, w * 0.54f, h * 0.60f, w, h * 0.50f)
                lineTo(w, h)
                lineTo(0f, h)
                close()
            }
            drawPath(ridge, color = palette.background.copy(alpha = 0.68f))
        }
    }
}

/**
 * Miniature atmospheric mood artwork harmonized with the active palette.
 */
@Composable
fun AmbientMoodArtwork(moodKey: String, modifier: Modifier = Modifier) {
    val palette = LocalAmbientPalette.current
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val topTint = when (moodKey.lowercase()) {
            "walk" -> palette.primaryAccent.copy(alpha = 0.55f)
            "sleep" -> palette.atmosphereMid
            "meditate" -> palette.secondaryAccent.copy(alpha = 0.55f)
            "relax" -> palette.atmosphereTop
            else -> palette.primaryAccent.copy(alpha = 0.40f)
        }
        drawRect(
            brush = Brush.verticalGradient(
                listOf(topTint, palette.elevatedSurface, palette.background)
            )
        )
        drawCircle(
            color = palette.primaryText.copy(alpha = 0.24f),
            radius = w * 0.20f,
            center = Offset(w * 0.56f, h * 0.36f)
        )
        val ridge = Path().apply {
            moveTo(0f, h * 0.72f)
            cubicTo(w * 0.30f, h * 0.54f, w * 0.62f, h * 0.64f, w, h * 0.56f)
            lineTo(w, h)
            lineTo(0f, h)
            close()
        }
        drawPath(ridge, color = palette.background.copy(alpha = 0.78f))
    }
}

/**
 * Minimalist PrivateTube vector brand mark adapting smoothly to the active palette.
 */
@Composable
fun PrivateTubeLogoMark(modifier: Modifier = Modifier) {
    val palette = LocalAmbientPalette.current
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val strokeW = (w * 0.055f).coerceAtLeast(2.5f)

        drawCircle(
            color = palette.secondaryAccent,
            radius = w * 0.22f,
            center = Offset(w * 0.64f, h * 0.44f)
        )

        val mountain = Path().apply {
            moveTo(w * 0.40f, h * 0.52f)
            lineTo(w * 0.56f, h * 0.36f)
            lineTo(w * 0.67f, h * 0.44f)
            lineTo(w * 0.77f, h * 0.38f)
            lineTo(w * 0.90f, h * 0.52f)
            close()
        }
        drawPath(mountain, color = palette.primaryAccent)

        val wave = Path().apply {
            moveTo(w * 0.10f, h * 0.52f)
            lineTo(w * 0.19f, h * 0.52f)
            cubicTo(w * 0.23f, h * 0.26f, w * 0.28f, h * 0.26f, w * 0.31f, h * 0.52f)
            cubicTo(w * 0.34f, h * 0.76f, w * 0.38f, h * 0.16f, w * 0.42f, h * 0.52f)
            lineTo(w * 0.90f, h * 0.52f)
        }
        drawPath(
            path = wave,
            color = palette.primaryText,
            style = Stroke(width = strokeW, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )

        val leaf = Path().apply {
            moveTo(w * 0.48f, h * 0.80f)
            cubicTo(w * 0.52f, h * 0.62f, w * 0.70f, h * 0.58f, w * 0.86f, h * 0.58f)
            cubicTo(w * 0.82f, h * 0.75f, w * 0.66f, h * 0.84f, w * 0.48f, h * 0.80f)
            close()
        }
        drawPath(leaf, color = palette.secondaryAccent)

        drawLine(
            color = palette.background,
            start = Offset(w * 0.51f, h * 0.78f),
            end = Offset(w * 0.76f, h * 0.63f),
            strokeWidth = (strokeW * 0.55f).coerceAtLeast(1.5f),
            cap = StrokeCap.Round
        )
    }
}
