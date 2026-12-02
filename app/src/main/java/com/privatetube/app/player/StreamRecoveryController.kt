package com.privatetube.app.player

import androidx.media3.common.PlaybackException
import com.privatetube.app.data.extractor.YouTubeRepository
import com.privatetube.app.domain.model.ExtractorResult
import com.privatetube.app.domain.model.VideoDetails
import java.util.concurrent.ConcurrentHashMap

sealed interface RecoveryOutcome {
    data class Recovered(
        val freshDetails: VideoDetails,
        val resolvedStream: ResolvedStream,
        val resumePositionMs: Long,
        val attemptNumber: Int
    ) : RecoveryOutcome

    data class Exhausted(
        val userMessage: String,
        val detail: String? = null
    ) : RecoveryOutcome

    data class Failed(
        val userMessage: String
    ) : RecoveryOutcome
}

/**
 * Coordinates HTTP 403/410 stream recovery per MediaItem URL:
 * - Tracks automatic retries per video URL (max 2 auto retries per item).
 * - Invalidates cache and re-extracts a SINGLE fresh StreamInfo so both video and audio
 *   tracks in an AdaptivePair are rebuilt together from the exact same extraction window.
 * - Resets the per-item counter on explicit manual Retry.
 */
class StreamRecoveryController(
    private val repository: YouTubeRepository,
    private val maxAutoRetries: Int = DEFAULT_MAX_AUTO_RETRIES
) {
    private val retryCountByUrl = ConcurrentHashMap<String, Int>()

    fun isRecoverableHttpError(errorCode: Int, httpStatusCode: Int?): Boolean {
        if (httpStatusCode == 403 || httpStatusCode == 410) return true
        return errorCode == PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS &&
            (httpStatusCode == null || httpStatusCode == 403 || httpStatusCode == 410)
    }

    fun attemptsFor(videoUrl: String): Int = retryCountByUrl[videoUrl] ?: 0

    fun resetAttempts(videoUrl: String) {
        retryCountByUrl.remove(videoUrl)
    }

    suspend fun recover(
        videoUrl: String,
        savedPositionMs: Long,
        maxHeight: Int,
        mode: PlaybackMode,
        isAutoRetry: Boolean
    ): RecoveryOutcome {
        val nextAttempt = if (isAutoRetry) {
            val current = retryCountByUrl[videoUrl] ?: 0
            if (current >= maxAutoRetries) {
                return RecoveryOutcome.Exhausted(
                    userMessage = EXHAUSTED_USER_MESSAGE,
                    detail = "Stream expired or returned HTTP 403/410 after $maxAutoRetries automatic retries."
                )
            }
            val incremented = current + 1
            retryCountByUrl[videoUrl] = incremented
            incremented
        } else {
            // Explicit user Retry resets the per-item counter and starts fresh
            retryCountByUrl.remove(videoUrl)
            0
        }

        repository.invalidateStreamCache(videoUrl)
        return when (val result = repository.getVideoDetails(videoUrl, forceRefresh = true)) {
            is ExtractorResult.Success -> {
                val freshDetails = result.data
                val resolved = StreamResolver.resolve(freshDetails, maxHeight, mode)
                if (resolved is ResolvedStream.Unavailable) {
                    RecoveryOutcome.Exhausted(EXHAUSTED_USER_MESSAGE, resolved.reason)
                } else {
                    RecoveryOutcome.Recovered(
                        freshDetails = freshDetails,
                        resolvedStream = resolved,
                        resumePositionMs = savedPositionMs.coerceAtLeast(0L),
                        attemptNumber = nextAttempt
                    )
                }
            }
            is ExtractorResult.Error -> {
                if (isAutoRetry && (retryCountByUrl[videoUrl] ?: 0) >= maxAutoRetries) {
                    RecoveryOutcome.Exhausted(EXHAUSTED_USER_MESSAGE, result.error.userMessage)
                } else {
                    RecoveryOutcome.Failed(result.error.userMessage)
                }
            }
        }
    }

    companion object {
        const val DEFAULT_MAX_AUTO_RETRIES = 2
        const val EXHAUSTED_USER_MESSAGE = "This video is unavailable right now"
    }
}
