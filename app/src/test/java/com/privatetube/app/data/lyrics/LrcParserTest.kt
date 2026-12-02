package com.privatetube.app.data.lyrics

import org.junit.Assert.assertEquals
import org.junit.Test

class LrcParserTest {

    @Test
    fun parsesTimestampsAndFindsActiveLine() {
        val sample = """
            [00:04.50] First line
            [00:12.00] Second line
            [01:05.250] Third line
            invalid line
        """.trimIndent()
        val lines = LrcParser.parse(sample)

        assertEquals(3, lines.size)
        assertEquals(4_500L, lines[0].timeMs)
        assertEquals(12_000L, lines[1].timeMs)
        assertEquals(65_250L, lines[2].timeMs)

        assertEquals(-1, LrcParser.activeLineIndex(lines, 1_000L))
        assertEquals(0, LrcParser.activeLineIndex(lines, 5_000L))
        assertEquals(1, LrcParser.activeLineIndex(lines, 30_000L))
        assertEquals(2, LrcParser.activeLineIndex(lines, 70_000L))
    }

    @Test
    fun cleansYouTubeTitleNoise() {
        assertEquals("Runaway", LrcParser.cleanYouTubeTitle("Runaway (Official Music Video) [4K] | Aurora"))
    }
}
