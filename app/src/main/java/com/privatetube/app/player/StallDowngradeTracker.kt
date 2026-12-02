package com.privatetube.app.player

/**
 * Tracks mid-playback STATE_BUFFERING events within a sliding 60-second window.
 * If 3 or more stalls occur inside 60 seconds, returns true once and clears the window
 * so repeated stalls never trigger multiple cascading downgrades at once.
 */
class StallDowngradeTracker(
    private val windowMs: Long = 60_000L,
    private val threshold: Int = 3
) {
    private val stallTimestamps = ArrayDeque<Long>()

    fun recordMidPlaybackBuffering(nowMs: Long): Boolean {
        while (stallTimestamps.isNotEmpty() && (nowMs - stallTimestamps.first()) > windowMs) {
            stallTimestamps.removeFirst()
        }
        stallTimestamps.addLast(nowMs)
        return if (stallTimestamps.size >= threshold) {
            stallTimestamps.clear()
            true
        } else {
            false
        }
    }

    fun reset() {
        stallTimestamps.clear()
    }

    companion object {
        private val STANDARD_LADDER = listOf(2160, 1440, 1080, 720, 480, 360, 240, 144)

        fun nextLowerResolution(currentHeight: Int, availableHeights: List<Int>): Int? {
            val distinctLower = availableHeights
                .filter { it in 1 until currentHeight }
                .distinct()
                .sortedDescending()
            if (availableHeights.isNotEmpty()) return distinctLower.firstOrNull()
            return STANDARD_LADDER.firstOrNull { it < currentHeight }
        }
    }
}
