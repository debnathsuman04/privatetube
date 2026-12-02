package com.privatetube.app.data.network

import com.privatetube.app.data.backup.BackupSerializer
import com.privatetube.app.data.backup.ParsedBackup
import com.privatetube.app.data.download.DownloadNaming
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SecurityHardeningTest {

    @Test
    fun stripTrackingParamsRemovesSiAndUtmWhileKeepingVideoId() {
        val dirty = "https://www.youtube.com/watch?v=abc123XYZ&si=track999&pp=ygU&utm_source=share"
        assertEquals("https://www.youtube.com/watch?v=abc123XYZ", UrlSanitizer.stripTrackingParams(dirty))
    }

    @Test
    fun stripTrackingParamsHandlesCleanUrlsUnchanged() {
        val clean = "https://www.youtube.com/watch?v=abc123XYZ&list=PL123"
        assertEquals(clean, UrlSanitizer.stripTrackingParams(clean))
    }

    @Test
    fun deeplyNestedJsonIsRejectedWithoutStackOverflow() {
        val nested = "[".repeat(80) + "]".repeat(80)
        val result = BackupSerializer.parseFullBackup(nested)
        assertTrue(result is ParsedBackup.Invalid)
    }

    @Test
    fun downloadNamingStripsTraversalDotsAndControlChars() {
        val name = DownloadNaming.sanitizeFilename(".../..\u0000secret/../../track", ".mp4")
        assertFalse(name.startsWith("."))
        assertFalse(name.contains("/"))
        assertFalse(name.contains("\\"))
        assertTrue(name.endsWith(".mp4"))
    }
}
