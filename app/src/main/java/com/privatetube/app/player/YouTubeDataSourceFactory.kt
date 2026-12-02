package com.privatetube.app.player

import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.TransferListener
import androidx.media3.datasource.okhttp.OkHttpDataSource
import com.privatetube.app.data.network.FastHttpClient
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import java.io.ByteArrayOutputStream
import java.io.IOException

/**
 * Pure-Kotlin progressive chunk-size planner:
 * Starts at 1 MB for fast initial frame start, then doubles up to an 8 MB ceiling
 * (1 MB -> 2 MB -> 4 MB -> 8 MB) to minimize HTTP round-trips over long streams.
 */
object AdaptiveChunkPlanner {
    const val INITIAL_CHUNK_BYTES = 1L * 1024L * 1024L
    const val MAX_CHUNK_BYTES = 8L * 1024L * 1024L

    fun chunkSizeForIndex(
        chunkIndex: Int,
        initialBytes: Long = INITIAL_CHUNK_BYTES,
        maxBytes: Long = MAX_CHUNK_BYTES
    ): Long {
        if (chunkIndex <= 0) return initialBytes.coerceAtMost(maxBytes)
        var size = initialBytes
        repeat(chunkIndex.coerceAtMost(10)) {
            if (size >= maxBytes) return maxBytes
            size = (size * 2L).coerceAtMost(maxBytes)
        }
        return size.coerceAtMost(maxBytes)
    }
}

@OptIn(UnstableApi::class)
class YouTubeDataSourceFactory : DataSource.Factory {

    private val delegateFactory: OkHttpDataSource.Factory =
        OkHttpDataSource.Factory(FastHttpClient.shared)
            .setUserAgent(FastHttpClient.USER_AGENT)
            .setDefaultRequestProperties(
                mapOf(
                    "Origin" to "https://www.youtube.com",
                    "Referer" to "https://www.youtube.com/"
                )
            )

    override fun createDataSource(): DataSource = RangeChunkedDataSource(delegateFactory)

    private class RangeChunkedDataSource(
        private val delegateFactory: OkHttpDataSource.Factory
    ) : DataSource {

        private val upstream: DataSource = delegateFactory.createDataSource()
        private val prefetchScope = CoroutineScope(Dispatchers.IO + SupervisorJob())

        private var baseSpec: DataSpec? = null
        private var currentPosition: Long = 0L
        private var remainingLength: Long = C.LENGTH_UNSET.toLong()
        private var chunkBytesRemaining: Long = 0L
        private var currentChunkTotal: Long = 0L
        private var currentChunkConsumed: Long = 0L
        private var chunkIndex: Int = 0
        private var isChunked: Boolean = false
        private var upstreamOpened: Boolean = false

        // In-memory buffer when serving from a prefetched chunk
        private var prefetchedBytes: ByteArray? = null
        private var prefetchedOffset: Int = 0

        // Background prefetch state for the next sequential chunk
        private var prefetchJob: Job? = null
        private var nextChunkDeferred: CompletableDeferred<ByteArray?>? = null
        private var nextChunkStartPos: Long = -1L

        override fun addTransferListener(transferListener: TransferListener) {
            upstream.addTransferListener(transferListener)
        }

        @Throws(IOException::class)
        override fun open(dataSpec: DataSpec): Long {
            cancelPrefetch()
            prefetchedBytes = null
            prefetchedOffset = 0

            baseSpec = dataSpec
            currentPosition = dataSpec.position
            remainingLength = dataSpec.length
            chunkIndex = 0

            val host = dataSpec.uri.host.orEmpty()
            val isGoogleVideo = host.contains("googlevideo.com", ignoreCase = true)
            val initialSize = AdaptiveChunkPlanner.chunkSizeForIndex(0)
            isChunked = isGoogleVideo &&
                (dataSpec.length == C.LENGTH_UNSET.toLong() || dataSpec.length > initialSize)

            if (!isChunked) {
                upstreamOpened = true
                return upstream.open(dataSpec)
            }

            openNextChunkSync()
            return remainingLength
        }

        @Throws(IOException::class)
        private fun openNextChunkSync(): Boolean {
            closeUpstream()
            prefetchedBytes = null
            prefetchedOffset = 0

            val spec = baseSpec ?: return false
            if (remainingLength == 0L) return false

            val planned = AdaptiveChunkPlanner.chunkSizeForIndex(chunkIndex)
            val toRequest = if (remainingLength == C.LENGTH_UNSET.toLong()) {
                planned
            } else {
                minOf(planned, remainingLength)
            }

            val chunkSpec = spec.buildUpon()
                .setPosition(currentPosition)
                .setLength(toRequest)
                .build()

            val openedLen = upstream.open(chunkSpec)
            upstreamOpened = true
            chunkBytesRemaining = if (openedLen == C.LENGTH_UNSET.toLong()) toRequest else openedLen
            currentChunkTotal = chunkBytesRemaining
            currentChunkConsumed = 0L
            return chunkBytesRemaining > 0L
        }

        private fun maybeStartPrefetch() {
            if (prefetchJob != null || nextChunkDeferred != null) return
            val spec = baseSpec ?: return
            if (currentChunkTotal <= 0L || currentChunkConsumed < (currentChunkTotal / 2L)) return

            val nextPos = currentPosition + chunkBytesRemaining
            val nextRem = if (remainingLength == C.LENGTH_UNSET.toLong()) {
                C.LENGTH_UNSET.toLong()
            } else {
                (remainingLength - chunkBytesRemaining).coerceAtLeast(0L)
            }
            if (nextRem == 0L) return

            val nextIdx = chunkIndex + 1
            val planned = AdaptiveChunkPlanner.chunkSizeForIndex(nextIdx)
            val toRequest = if (nextRem == C.LENGTH_UNSET.toLong()) planned else minOf(planned, nextRem)
            if (toRequest <= 0L) return

            val deferred = CompletableDeferred<ByteArray?>()
            nextChunkDeferred = deferred
            nextChunkStartPos = nextPos

            prefetchJob = prefetchScope.launch {
                val bgSource = delegateFactory.createDataSource()
                try {
                    val bgSpec = spec.buildUpon()
                        .setPosition(nextPos)
                        .setLength(toRequest)
                        .build()
                    bgSource.open(bgSpec)
                    val out = ByteArrayOutputStream(toRequest.toInt().coerceAtMost(2 * 1024 * 1024))
                    val tmp = ByteArray(32 * 1024)
                    while (true) {
                        val n = bgSource.read(tmp, 0, tmp.size)
                        if (n == C.RESULT_END_OF_INPUT || n <= 0) break
                        out.write(tmp, 0, n)
                    }
                    deferred.complete(out.toByteArray())
                } catch (_: Throwable) {
                    deferred.complete(null)
                } finally {
                    try {
                        bgSource.close()
                    } catch (_: IOException) {
                    }
                }
            }
        }

        private fun advanceToNextChunk(): Boolean {
            chunkIndex++
            val deferred = nextChunkDeferred
            val expectedPos = nextChunkStartPos
            nextChunkDeferred = null
            prefetchJob = null
            nextChunkStartPos = -1L

            if (deferred != null && expectedPos == currentPosition) {
                val data = runBlocking { deferred.await() }
                if (data != null && data.isNotEmpty()) {
                    closeUpstream()
                    prefetchedBytes = data
                    prefetchedOffset = 0
                    chunkBytesRemaining = data.size.toLong()
                    currentChunkTotal = chunkBytesRemaining
                    currentChunkConsumed = 0L
                    return true
                }
            }
            return openNextChunkSync()
        }

        @Throws(IOException::class)
        override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
            if (length == 0) return 0
            if (!isChunked) return upstream.read(buffer, offset, length)

            if (chunkBytesRemaining == 0L) {
                if (remainingLength == 0L) return C.RESULT_END_OF_INPUT
                if (!advanceToNextChunk()) return C.RESULT_END_OF_INPUT
            }

            maybeStartPrefetch()

            val activeBuf = prefetchedBytes
            val read = if (activeBuf != null) {
                val available = activeBuf.size - prefetchedOffset
                if (available <= 0) {
                    C.RESULT_END_OF_INPUT
                } else {
                    val toCopy = minOf(length, available)
                    System.arraycopy(activeBuf, prefetchedOffset, buffer, offset, toCopy)
                    prefetchedOffset += toCopy
                    toCopy
                }
            } else {
                val bytesToRead = minOf(length.toLong(), chunkBytesRemaining).toInt()
                upstream.read(buffer, offset, bytesToRead)
            }

            if (read == C.RESULT_END_OF_INPUT) {
                if (activeBuf != null && (remainingLength == C.LENGTH_UNSET.toLong() || remainingLength > 0L)) {
                    chunkBytesRemaining = 0L
                    return if (advanceToNextChunk()) this.read(buffer, offset, length) else C.RESULT_END_OF_INPUT
                }
                remainingLength = 0L
                chunkBytesRemaining = 0L
                return C.RESULT_END_OF_INPUT
            }

            currentPosition += read
            chunkBytesRemaining = (chunkBytesRemaining - read).coerceAtLeast(0L)
            currentChunkConsumed += read
            if (remainingLength != C.LENGTH_UNSET.toLong()) {
                remainingLength = (remainingLength - read).coerceAtLeast(0L)
            }
            return read
        }

        override fun getUri(): Uri? = upstream.uri ?: baseSpec?.uri

        override fun getResponseHeaders(): Map<String, List<String>> = upstream.responseHeaders

        @Throws(IOException::class)
        override fun close() {
            cancelPrefetch()
            prefetchedBytes = null
            prefetchedOffset = 0
            closeUpstream()
            baseSpec = null
        }

        private fun cancelPrefetch() {
            prefetchJob?.cancel()
            prefetchJob = null
            nextChunkDeferred?.cancel()
            nextChunkDeferred = null
            nextChunkStartPos = -1L
        }

        private fun closeUpstream() {
            if (upstreamOpened) {
                upstreamOpened = false
                try {
                    upstream.close()
                } catch (_: IOException) {
                }
            }
        }
    }
}
