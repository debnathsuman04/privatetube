package com.privatetube.app.ui.theme

import android.content.Context
import androidx.compose.ui.graphics.Color
import coil3.SingletonImageLoader
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.request.allowHardware
import coil3.toBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Calendar
import java.util.Collections
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

enum class SessionTimeMood {
    MORNING,
    AFTERNOON,
    EVENING,
    NIGHT;

    companion object {
        fun fromHour(hourOfDay: Int): SessionTimeMood = when (hourOfDay) {
            in 5..11 -> MORNING
            in 12..16 -> AFTERNOON
            in 17..20 -> EVENING
            else -> NIGHT
        }

        fun current(): SessionTimeMood = fromHour(Calendar.getInstance().get(Calendar.HOUR_OF_DAY))
    }
}

/**
 * Complete semantic ambient colour palette derived dynamically from real artwork pixels.
 */
data class DynamicAmbientPalette(
    val primaryAccent: Color,
    val secondaryAccent: Color,
    val background: Color,
    val elevatedSurface: Color,
    val cardBackground: Color,
    val glassOverlay: Color,
    val glassBorder: Color,
    val primaryText: Color,
    val secondaryText: Color,
    val progressBar: Color,
    val controlHighlight: Color,
    val navSelectionBackground: Color,
    val navSelectionIcon: Color,
    val atmosphereTop: Color,
    val atmosphereMid: Color,
    val error: Color = Color(0xFFD96B6B)
) {
    companion object {
        /**
         * Neutral dark charcoal fallback used only when no artwork is available yet.
         */
        fun neutralFallback(mood: SessionTimeMood = SessionTimeMood.AFTERNOON): DynamicAmbientPalette {
            val baseBgL = when (mood) {
                SessionTimeMood.MORNING -> 0.085f
                SessionTimeMood.AFTERNOON -> 0.068f
                SessionTimeMood.EVENING -> 0.062f
                SessionTimeMood.NIGHT -> 0.048f
            }
            val bg = ArtworkColorExtractor.hslToColor(0f, 0f, baseBgL)
            val surface = ArtworkColorExtractor.hslToColor(0f, 0f, baseBgL + 0.038f)
            val card = ArtworkColorExtractor.hslToColor(0f, 0f, baseBgL + 0.055f)
            return DynamicAmbientPalette(
                primaryAccent = Color(0xFFD0D4DA),
                secondaryAccent = Color(0xFF9EA4AE),
                background = bg,
                elevatedSurface = surface,
                cardBackground = card,
                glassOverlay = Color(0x331E1E22),
                glassBorder = Color(0x26F5F5F5),
                primaryText = Color(0xFFF5F5F5),
                secondaryText = Color(0xFFB8B8B8),
                progressBar = Color(0xFFE5E7EB),
                controlHighlight = Color(0x38F5F5F5),
                navSelectionBackground = Color(0xFFF5F5F5),
                navSelectionIcon = Color(0xFF0F0F0F),
                atmosphereTop = ArtworkColorExtractor.hslToColor(0f, 0f, baseBgL + 0.09f),
                atmosphereMid = ArtworkColorExtractor.hslToColor(0f, 0f, baseBgL + 0.04f)
            )
        }
    }
}

/**
 * Pure-Kotlin artwork colour extractor: quantizes real ARGB pixels into hue bins,
 * picks dominant & complementary hues, builds an accessible dark ambient theme,
 * and applies subtle session/time-of-day lighting modulation without overriding hue identity.
 */
object ArtworkColorExtractor {

    private const val HUE_BINS = 24

    fun extractFromPixels(
        argbPixels: IntArray,
        mood: SessionTimeMood = SessionTimeMood.current()
    ): DynamicAmbientPalette {
        if (argbPixels.isEmpty()) return DynamicAmbientPalette.neutralFallback(mood)

        val binWeight = FloatArray(HUE_BINS)
        val binHueSum = FloatArray(HUE_BINS)
        val binSatSum = FloatArray(HUE_BINS)
        val binLightSum = FloatArray(HUE_BINS)

        var totalSamples = 0
        var chromaticSamples = 0
        var avgLightness = 0f

        val step = max(1, argbPixels.size / 1024)
        var i = 0
        while (i < argbPixels.size) {
            val px = argbPixels[i]
            i += step
            val alpha = (px ushr 24) and 0xFF
            if (alpha < 128) continue

            val r = ((px ushr 16) and 0xFF) / 255f
            val g = ((px ushr 8) and 0xFF) / 255f
            val b = (px and 0xFF) / 255f

            val hsl = rgbToHsl(r, g, b)
            val h = hsl[0]
            val s = hsl[1]
            val l = hsl[2]

            totalSamples++
            avgLightness += l

            // Skip near-black / near-white / near-grey pixels for chromatic hue voting
            if (s < 0.12f || l < 0.07f || l > 0.94f) continue

            chromaticSamples++
            val bin = (((h / 360f) * HUE_BINS).toInt()).coerceIn(0, HUE_BINS - 1)
            // Weight mid-lightness, saturated pixels higher so true artwork tones dominate
            val lightnessScore = 1f - abs(l - 0.50f) * 1.4f
            val weight = (0.35f + s * 1.35f) * lightnessScore.coerceIn(0.15f, 1f)

            binWeight[bin] += weight
            binHueSum[bin] += h * weight
            binSatSum[bin] += s * weight
            binLightSum[bin] += l * weight
        }

        if (totalSamples == 0 || chromaticSamples < max(4, totalSamples / 40)) {
            return DynamicAmbientPalette.neutralFallback(mood)
        }

        // Find dominant hue bin
        var domBin = 0
        for (b in 1 until HUE_BINS) {
            if (binWeight[b] > binWeight[domBin]) domBin = b
        }
        val domWeight = binWeight[domBin]
        if (domWeight <= 0f) return DynamicAmbientPalette.neutralFallback(mood)

        val domHue = (binHueSum[domBin] / domWeight).coerceIn(0f, 360f)
        val domSat = (binSatSum[domBin] / domWeight).coerceIn(0.14f, 0.95f)

        // Find secondary distinct hue bin (>= 40 degrees away) or synthesize harmonious analogous hue
        var secBin = -1
        for (b in 0 until HUE_BINS) {
            if (binWeight[b] <= 0f) continue
            val candidateHue = binHueSum[b] / binWeight[b]
            if (hueDistance(domHue, candidateHue) >= 40f) {
                if (secBin == -1 || binWeight[b] > binWeight[secBin]) {
                    secBin = b
                }
            }
        }
        val secHue = if (secBin >= 0 && binWeight[secBin] > domWeight * 0.15f) {
            (binHueSum[secBin] / binWeight[secBin]).coerceIn(0f, 360f)
        } else {
            (domHue + 34f) % 360f
        }
        val secSat = if (secBin >= 0 && binWeight[secBin] > domWeight * 0.15f) {
            (binSatSum[secBin] / binWeight[secBin]).coerceIn(0.16f, 0.85f)
        } else {
            (domSat * 0.78f).coerceIn(0.16f, 0.65f)
        }

        // Apply subtle session / time-of-day atmospheric adjustments WITHOUT overriding artwork hue
        val brightnessOffset = when (mood) {
            SessionTimeMood.MORNING -> +0.018f
            SessionTimeMood.AFTERNOON -> 0.000f
            SessionTimeMood.EVENING -> -0.008f
            SessionTimeMood.NIGHT -> -0.022f
        }
        val satScale = when (mood) {
            SessionTimeMood.MORNING -> 1.04f
            SessionTimeMood.AFTERNOON -> 1.00f
            SessionTimeMood.EVENING -> 0.96f
            SessionTimeMood.NIGHT -> 0.86f
        }
        val warmHueNudge = when (mood) {
            SessionTimeMood.MORNING -> nudgeTowardsWarmth(domHue, 3.5f)
            SessionTimeMood.EVENING -> nudgeTowardsWarmth(domHue, 4.5f)
            else -> domHue
        }

        val bgSat = (domSat * 0.42f * satScale).coerceIn(0.12f, 0.34f)
        val bgLight = (0.068f + brightnessOffset).coerceIn(0.042f, 0.105f)

        val background = hslToColor(warmHueNudge, bgSat, bgLight)
        val elevatedSurface = hslToColor(warmHueNudge, (bgSat * 0.92f).coerceIn(0.10f, 0.32f), (bgLight + 0.042f).coerceIn(0.08f, 0.16f))
        val cardBackground = hslToColor(warmHueNudge, (bgSat * 0.88f).coerceIn(0.10f, 0.30f), (bgLight + 0.062f).coerceIn(0.10f, 0.18f))

        // Tasteful ambient accents (never neon, always legible against dark surfaces)
        val accentSat = (domSat * 0.72f * satScale).coerceIn(0.28f, 0.64f)
        val accentLight = (0.58f + brightnessOffset).coerceIn(0.50f, 0.68f)
        val primaryAccent = hslToColor(warmHueNudge, accentSat, accentLight)

        val secondaryAccent = hslToColor(
            secHue,
            (secSat * 0.68f * satScale).coerceIn(0.24f, 0.58f),
            (0.54f + brightnessOffset).coerceIn(0.46f, 0.64f)
        )

        val atmosphereTop = hslToColor(warmHueNudge, (domSat * 0.58f * satScale).coerceIn(0.18f, 0.46f), (0.20f + brightnessOffset).coerceIn(0.14f, 0.26f))
        val atmosphereMid = hslToColor(secHue, (secSat * 0.45f * satScale).coerceIn(0.14f, 0.38f), (0.12f + brightnessOffset).coerceIn(0.08f, 0.17f))

        val glassOverlay = hslToColor(warmHueNudge, (bgSat * 0.9f).coerceIn(0.10f, 0.30f), (bgLight + 0.10f).coerceIn(0.12f, 0.22f)).copy(alpha = 0.26f)
        val glassBorder = hslToColor(warmHueNudge, 0.16f, 0.90f).copy(alpha = 0.16f)

        // Guarantee WCAG AA contrast >= 4.5:1 for primary & secondary text
        val primaryText = ensureContrast(hslToColor(warmHueNudge, 0.08f, 0.96f), background, 7.0f)
        val secondaryText = ensureContrast(hslToColor(warmHueNudge, 0.12f, 0.74f), background, 4.5f)
        val progressBar = ensureContrast(hslToColor(warmHueNudge, (accentSat * 0.85f).coerceIn(0.25f, 0.65f), 0.72f), elevatedSurface, 4.5f)
        val controlHighlight = primaryAccent.copy(alpha = 0.32f)

        return DynamicAmbientPalette(
            primaryAccent = primaryAccent,
            secondaryAccent = secondaryAccent,
            background = background,
            elevatedSurface = elevatedSurface,
            cardBackground = cardBackground,
            glassOverlay = glassOverlay,
            glassBorder = glassBorder,
            primaryText = primaryText,
            secondaryText = secondaryText,
            progressBar = progressBar,
            controlHighlight = controlHighlight,
            navSelectionBackground = primaryText,
            navSelectionIcon = background,
            atmosphereTop = atmosphereTop,
            atmosphereMid = atmosphereMid
        )
    }

    fun contrastRatio(fg: Color, bg: Color): Float {
        val l1 = relativeLuminance(fg)
        val l2 = relativeLuminance(bg)
        val lighter = max(l1, l2)
        val darker = min(l1, l2)
        return (lighter + 0.05f) / (darker + 0.05f)
    }

    private fun ensureContrast(candidate: Color, bg: Color, minRatio: Float): Color {
        if (contrastRatio(candidate, bg) >= minRatio) return candidate
        return Color(0xFFF5F5F5)
    }

    private fun relativeLuminance(c: Color): Float {
        fun lin(v: Float): Float = if (v <= 0.03928f) v / 12.92f else ((v + 0.055f) / 1.055f).pow(2.4f)
        return 0.2126f * lin(c.red) + 0.7152f * lin(c.green) + 0.0722f * lin(c.blue)
    }

    private fun hueDistance(a: Float, b: Float): Float {
        val diff = abs(a - b) % 360f
        return if (diff > 180f) 360f - diff else diff
    }

    private fun nudgeTowardsWarmth(hue: Float, maxDegrees: Float): Float {
        val warmTarget = 32f
        val delta = ((warmTarget - hue + 540f) % 360f) - 180f
        val shift = delta.coerceIn(-maxDegrees, maxDegrees)
        return (hue + shift + 360f) % 360f
    }

    fun rgbToHsl(r: Float, g: Float, b: Float): FloatArray {
        val maxC = max(r, max(g, b))
        val minC = min(r, min(g, b))
        val l = (maxC + minC) / 2f
        if (maxC == minC) return floatArrayOf(0f, 0f, l)
        val d = maxC - minC
        val s = if (l > 0.5f) d / (2f - maxC - minC) else d / (maxC + minC)
        val h = when (maxC) {
            r -> ((g - b) / d + (if (g < b) 6f else 0f)) * 60f
            g -> ((b - r) / d + 2f) * 60f
            else -> ((r - g) / d + 4f) * 60f
        }
        return floatArrayOf((h + 360f) % 360f, s.coerceIn(0f, 1f), l.coerceIn(0f, 1f))
    }

    fun hslToColor(h: Float, s: Float, l: Float): Color {
        val hue = ((h % 360f) + 360f) % 360f
        val sat = s.coerceIn(0f, 1f)
        val light = l.coerceIn(0f, 1f)
        val c = (1f - abs(2f * light - 1f)) * sat
        val x = c * (1f - abs((hue / 60f) % 2f - 1f))
        val m = light - c / 2f
        val (r1, g1, b1) = when {
            hue < 60f -> Triple(c, x, 0f)
            hue < 120f -> Triple(x, c, 0f)
            hue < 180f -> Triple(0f, c, x)
            hue < 240f -> Triple(0f, x, c)
            hue < 300f -> Triple(x, 0f, c)
            else -> Triple(c, 0f, x)
        }
        return Color(
            red = (r1 + m).coerceIn(0f, 1f),
            green = (g1 + m).coerceIn(0f, 1f),
            blue = (b1 + m).coerceIn(0f, 1f),
            alpha = 1f
        )
    }
}

/**
 * In-memory LRU cache + Coil 3 bitmap loader for fast, jank-free artwork palette extraction.
 */
object ArtworkPaletteCache {
    private const val MAX_ENTRIES = 64

    private val cache: MutableMap<String, DynamicAmbientPalette> = Collections.synchronizedMap(
        object : LinkedHashMap<String, DynamicAmbientPalette>(MAX_ENTRIES, 0.75f, true) {
            override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, DynamicAmbientPalette>?): Boolean {
                return size > MAX_ENTRIES
            }
        }
    )

    suspend fun getOrExtract(
        context: Context,
        artworkUrl: String?,
        mood: SessionTimeMood
    ): DynamicAmbientPalette {
        if (artworkUrl.isNullOrBlank()) return DynamicAmbientPalette.neutralFallback(mood)
        val key = "${mood.name}|$artworkUrl"
        cache[key]?.let { return it }

        val extracted = withContext(Dispatchers.IO) {
            runCatching {
                val request = ImageRequest.Builder(context)
                    .data(artworkUrl)
                    .size(64, 64)
                    .allowHardware(false)
                    .build()
                val result = SingletonImageLoader.get(context).execute(request)
                if (result is SuccessResult) {
                    val bmp = result.image.toBitmap()
                    val w = bmp.width
                    val h = bmp.height
                    if (w > 0 && h > 0) {
                        val pixels = IntArray(w * h)
                        bmp.getPixels(pixels, 0, w, 0, 0, w, h)
                        withContext(Dispatchers.Default) {
                            ArtworkColorExtractor.extractFromPixels(pixels, mood)
                        }
                    } else {
                        DynamicAmbientPalette.neutralFallback(mood)
                    }
                } else {
                    DynamicAmbientPalette.neutralFallback(mood)
                }
            }.getOrElse {
                DynamicAmbientPalette.neutralFallback(mood)
            }
        }
        cache[key] = extracted
        return extracted
    }
}
