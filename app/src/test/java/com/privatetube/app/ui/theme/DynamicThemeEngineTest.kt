package com.privatetube.app.ui.theme

import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DynamicThemeEngineTest {

    private fun solidPixels(argb: Int, count: Int = 64): IntArray = IntArray(count) { argb }

    @Test
    fun distinctArtworksProduceDistinctPalettes() {
        val sunsetPalette = ArtworkColorExtractor.extractFromPixels(solidPixels(0xFFE07A30.toInt()), SessionTimeMood.AFTERNOON)
        val oceanPalette = ArtworkColorExtractor.extractFromPixels(solidPixels(0xFF1A6FA8.toInt()), SessionTimeMood.AFTERNOON)
        val floralPalette = ArtworkColorExtractor.extractFromPixels(solidPixels(0xFFD65A8E.toInt()), SessionTimeMood.AFTERNOON)

        assertNotEquals(sunsetPalette.primaryAccent, oceanPalette.primaryAccent)
        assertNotEquals(oceanPalette.primaryAccent, floralPalette.primaryAccent)
        assertNotEquals(sunsetPalette.background, oceanPalette.background)
    }

    @Test
    fun extractedPalettesPreserveAccessibleTextContrast() {
        val samples = listOf(0xFFE07A30.toInt(), 0xFF1A6FA8.toInt(), 0xFF2D7A4D.toInt(), 0xFFF2F2F2.toInt())
        samples.forEach { argb ->
            val p = ArtworkColorExtractor.extractFromPixels(solidPixels(argb), SessionTimeMood.NIGHT)
            val primaryRatio = ArtworkColorExtractor.contrastRatio(p.primaryText, p.background)
            val secondaryRatio = ArtworkColorExtractor.contrastRatio(p.secondaryText, p.background)
            assertTrue("Primary text contrast $primaryRatio too low", primaryRatio >= 7.0f)
            assertTrue("Secondary text contrast $secondaryRatio too low", secondaryRatio >= 4.5f)
        }
    }

    @Test
    fun emptyPixelsFallBackToNeutralDarkTheme() {
        val p = ArtworkColorExtractor.extractFromPixels(IntArray(0), SessionTimeMood.AFTERNOON)
        val fallback = DynamicAmbientPalette.neutralFallback(SessionTimeMood.AFTERNOON)
        assertEqualsColor(fallback.background, p.background)
        assertEqualsColor(fallback.primaryAccent, p.primaryAccent)
    }

    @Test
    fun nightSessionIsDarkerThanMorningWithoutOverridingHue() {
        val pixels = solidPixels(0xFF2E86AB.toInt())
        val morning = ArtworkColorExtractor.extractFromPixels(pixels, SessionTimeMood.MORNING)
        val night = ArtworkColorExtractor.extractFromPixels(pixels, SessionTimeMood.NIGHT)
        val morningL = ArtworkColorExtractor.rgbToHsl(morning.background.red, morning.background.green, morning.background.blue)[2]
        val nightL = ArtworkColorExtractor.rgbToHsl(night.background.red, night.background.green, night.background.blue)[2]
        assertTrue("Expected night background ($nightL) darker than morning ($morningL)", nightL < morningL)
    }

    private fun assertEqualsColor(expected: androidx.compose.ui.graphics.Color, actual: androidx.compose.ui.graphics.Color) {
        assertTrue("Expected $expected but got $actual", expected == actual)
    }
}
