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
import java.io.IOException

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

    override fun createDataSource(): DataSource = RangeChunkedDataSource(delegateFactory.createDataSource())

    private class RangeChunkedDataSource(
        private val upstream: DataSource,
        private val chunkSizeBytes: Long = 2L * 1024L * 1024L
    ) : DataSource {

        private var baseSpec: DataSpec? = null
        private var currentPosition: Long = 0L
        private var remainingLength: Long = C.LENGTH_UNSET.toLong()
        private var chunkBytesRemaining: Long = 0L
        private var isChunked: Boolean = false
        private var upstreamOpened: Boolean = false

        override fun addTransferListener(transferListener: TransferListener) {
            upstream.addTransferListener(transferListener)
        }

        @Throws(IOException::class)
        override fun open(dataSpec: DataSpec): Long {
            baseSpec = dataSpec
            currentPosition = dataSpec.position
            remainingLength = dataSpec.length

            val host = dataSpec.uri.host.orEmpty()
            val isGoogleVideo = host.contains("googlevideo.com", ignoreCase = true)
            isChunked = isGoogleVideo &&
                (dataSpec.length == C.LENGTH_UNSET.toLong() || dataSpec.length > chunkSizeBytes)

            if (!isChunked) {
                upstreamOpened = true
                return upstream.open(dataSpec)
            }

            openNextChunk()
            return remainingLength
        }

        @Throws(IOException::class)
        private fun openNextChunk(): Boolean {
            closeUpstream()
            val spec = baseSpec ?: return false
            if (remainingLength == 0L) return false

            val toRequest = if (remainingLength == C.LENGTH_UNSET.toLong()) {
                chunkSizeBytes
            } else {
                minOf(chunkSizeBytes, remainingLength)
            }

            val chunkSpec = spec.buildUpon()
                .setPosition(currentPosition)
                .setLength(toRequest)
                .build()

            val openedLen = upstream.open(chunkSpec)
            upstreamOpened = true
            chunkBytesRemaining = if (openedLen == C.LENGTH_UNSET.toLong()) toRequest else openedLen
            return chunkBytesRemaining > 0L
        }

        @Throws(IOException::class)
        override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
            if (length == 0) return 0
            if (!isChunked) return upstream.read(buffer, offset, length)

            if (chunkBytesRemaining == 0L) {
                if (remainingLength == 0L) return C.RESULT_END_OF_INPUT
                if (!openNextChunk()) return C.RESULT_END_OF_INPUT
            }

            val bytesToRead = minOf(length.toLong(), chunkBytesRemaining).toInt()
            val read = upstream.read(buffer, offset, bytesToRead)
            if (read == C.RESULT_END_OF_INPUT) {
                remainingLength = 0L
                chunkBytesRemaining = 0L
                return C.RESULT_END_OF_INPUT
            }

            currentPosition += read
            chunkBytesRemaining -= read
            if (remainingLength != C.LENGTH_UNSET.toLong()) {
                remainingLength = (remainingLength - read).coerceAtLeast(0L)
            }
            return read
        }

        override fun getUri(): Uri? = upstream.uri

        override fun getResponseHeaders(): Map<String, List<String>> = upstream.responseHeaders

        @Throws(IOException::class)
        override fun close() {
            closeUpstream()
            baseSpec = null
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
