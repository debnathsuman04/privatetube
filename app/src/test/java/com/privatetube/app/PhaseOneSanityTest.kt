package com.privatetube.app

import org.junit.Assert.assertTrue
import org.junit.Test

class PhaseOneSanityTest {
    @Test
    fun versionCodeIsPositive() {
        assertTrue(BuildConfig.VERSION_CODE > 0)
    }
}
