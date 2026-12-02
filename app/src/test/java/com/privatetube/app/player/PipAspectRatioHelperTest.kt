package com.privatetube.app.player

import org.junit.Assert.assertEquals
import org.junit.Test

class PipAspectRatioHelperTest {

    @Test
    fun keepsStandard16By9AndVertical9By16() {
        assertEquals(1920 to 1080, PipAspectRatioHelper.computeSafeRatioPair(1920, 1080))
        assertEquals(1080 to 1920, PipAspectRatioHelper.computeSafeRatioPair(1080, 1920))
    }

    @Test
    fun clampsExtremeWideAndTallRatiosToAndroidPipBounds() {
        assertEquals(239 to 100, PipAspectRatioHelper.computeSafeRatioPair(4000, 1000))
        assertEquals(100 to 239, PipAspectRatioHelper.computeSafeRatioPair(1000, 4000))
    }

    @Test
    fun defaultsTo16By9WhenDimensionsUnknown() {
        assertEquals(16 to 9, PipAspectRatioHelper.computeSafeRatioPair(0, 0))
    }
}
