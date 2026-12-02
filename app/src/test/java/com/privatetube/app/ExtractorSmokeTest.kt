package com.privatetube.app

import com.privatetube.app.data.extractor.YouTubeRepository
import com.privatetube.app.domain.model.ExtractorResult
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test

class ExtractorSmokeTest {
    @Test
    fun extractPublicVideoSmokeTest() = runBlocking {
        assumeTrue(
            "Skipped unless -DrunSmokeExtract=true is set",
            System.getProperty("runSmokeExtract") == "true"
        )

        val repo = YouTubeRepository()
        val result = repo.getVideoDetails("https://www.youtube.com/watch?v=aqz-KE-bpKQ")
        assertTrue("Expected Success but got $result", result is ExtractorResult.Success)
        val details = (result as ExtractorResult.Success).data
        assertTrue("Expected non-empty title", details.title.isNotBlank())
    }
}
