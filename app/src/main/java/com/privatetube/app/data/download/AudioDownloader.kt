package com.privatetube.app.data.download

import com.privatetube.app.data.network.FastHttpClient
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.io.RandomAccessFile
import java.util.concurrent.Callable
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong

/**
 * High-speed YouTube media downloader using 4 parallel HTTP Range connections (1 MB chunks)
 * and 64 KB buffers to bypass YouTube's single-stream CDN throttling.
 * Falls back cleanly to a single buffered stream if the server does not return 206 Partial Content.
 */
class AudioDownloader(
    private val client: OkHttpClient = FastHttpClient.shared
) {
    fun downloadStreamToFile(
        url: String,
        destFile: File,
        isCancelled: () -> Boolean,
        onProgress: (Int) -> Unit
    ) {
        try {
            if (isCancelled()) throw InterruptedException("Download cancelled")

            // Step 1: Probe first 512 KB chunk to discover total size and verify HTTP 206 support
            val probeEnd = PROBE_CHUNK_BYTES - 1L
            val probeReq = buildRangeRequest(url, 0L, probeEnd)
            var totalLength = -1L
            var probeWritten = 0L
            var gotFullBody = false

            client.newCall(probeReq).execute().use { resp ->
                if (!resp.isSuccessful) {
                    throw IOException("HTTP ${resp.code} while downloading media")
                }
                if (resp.code == 206) {
                    totalLength = parseTotalFromContentRange(resp.header("Content-Range")) ?: -1L
                } else {
                    gotFullBody = true
                    totalLength = resp.body.contentLength()
                }

                val buf = ByteArray(BUFFER_SIZE)
                var lastPct = -1
                FileOutputStream(destFile).use { out ->
                    resp.body.byteStream().use { input ->
                        while (true) {
                            if (isCancelled()) throw InterruptedException("Download cancelled")
                            val read = input.read(buf)
                            if (read < 0) break
                            out.write(buf, 0, read)
                            probeWritten += read
                            if (totalLength > 0L) {
                                val pct = ((probeWritten * 100L) / totalLength).toInt().coerceIn(0, 99)
                                if (pct != lastPct) {
                                    lastPct = pct
                                    onProgress(pct)
                                }
                            }
                        }
                    }
                }
            }

            if (gotFullBody || (totalLength > 0L && probeWritten >= totalLength)) {
                if (destFile.length() == 0L) throw IOException("Downloaded file was empty")
                onProgress(100)
                return
            }

            if (totalLength <= 0L) {
                // Unknown total size: finish sequentially with 1 MB range chunks
                downloadRemainingSequentially(url, destFile, probeWritten, isCancelled)
                onProgress(100)
                return
            }

            // Step 2: Parallel 4-worker range download directly into RandomAccessFile
            RandomAccessFile(destFile, "rw").use { raf ->
                raf.setLength(totalLength)
            }

            val chunks = mutableListOf<Pair<Long, Long>>()
            var cursor = probeWritten
            while (cursor < totalLength) {
                val end = minOf(cursor + PARALLEL_CHUNK_BYTES - 1L, totalLength - 1L)
                chunks.add(cursor to end)
                cursor = end + 1L
            }

            val totalDownloaded = AtomicLong(probeWritten)
            val lastReportedPct = AtomicInteger(((probeWritten * 100L) / totalLength).toInt())
            val writeLock = Any()
            val pool = Executors.newFixedThreadPool(PARALLEL_WORKERS)

            try {
                RandomAccessFile(destFile, "rw").use { raf ->
                    val tasks = chunks.map { (start, end) ->
                        Callable {
                            if (isCancelled()) throw InterruptedException("Download cancelled")
                            val req = buildRangeRequest(url, start, end)
                            client.newCall(req).execute().use { resp ->
                                if (!resp.isSuccessful) {
                                    throw IOException("HTTP ${resp.code} on range $start-$end")
                                }
                                val buf = ByteArray(BUFFER_SIZE)
                                var offset = start
                                resp.body.byteStream().use { input ->
                                    while (true) {
                                        if (isCancelled()) throw InterruptedException("Download cancelled")
                                        val read = input.read(buf)
                                        if (read < 0) break
                                        synchronized(writeLock) {
                                            raf.seek(offset)
                                            raf.write(buf, 0, read)
                                        }
                                        offset += read
                                        val done = totalDownloaded.addAndGet(read.toLong())
                                        val pct = ((done * 100L) / totalLength).toInt().coerceIn(0, 99)
                                        val prev = lastReportedPct.get()
                                        if (pct > prev && lastReportedPct.compareAndSet(prev, pct)) {
                                            onProgress(pct)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    val futures = pool.invokeAll(tasks)
                    for (future in futures) {
                        future.get()
                    }
                }
            } finally {
                pool.shutdownNow()
            }

            if (destFile.length() == 0L) throw IOException("Downloaded file was empty")
            onProgress(100)
        } catch (t: Throwable) {
            if (destFile.exists()) destFile.delete()
            val root = if (t is java.util.concurrent.ExecutionException && t.cause != null) t.cause!! else t
            throw root
        }
    }

    private fun downloadRemainingSequentially(
        url: String,
        destFile: File,
        initialOffset: Long,
        isCancelled: () -> Boolean
    ) {
        var startByte = initialOffset
        val buf = ByteArray(BUFFER_SIZE)
        FileOutputStream(destFile, true).use { out ->
            while (true) {
                if (isCancelled()) throw InterruptedException("Download cancelled")
                val req = buildRangeRequest(url, startByte, startByte + PARALLEL_CHUNK_BYTES - 1L)
                var readInChunk = 0L
                client.newCall(req).execute().use { resp ->
                    if (resp.code == 416) return
                    if (!resp.isSuccessful) throw IOException("HTTP ${resp.code} while downloading media")
                    resp.body.byteStream().use { input ->
                        while (true) {
                            if (isCancelled()) throw InterruptedException("Download cancelled")
                            val read = input.read(buf)
                            if (read < 0) break
                            out.write(buf, 0, read)
                            readInChunk += read
                        }
                    }
                }
                if (readInChunk == 0L) break
                startByte += readInChunk
            }
        }
    }

    private fun buildRangeRequest(url: String, start: Long, end: Long): Request {
        return Request.Builder()
            .url(url)
            .header("User-Agent", FastHttpClient.USER_AGENT)
            .header("Origin", "https://www.youtube.com")
            .header("Referer", "https://www.youtube.com/")
            .header("Range", "bytes=$start-$end")
            .get()
            .build()
    }

    private fun parseTotalFromContentRange(header: String?): Long? {
        if (header.isNullOrBlank()) return null
        val slash = header.lastIndexOf('/')
        if (slash < 0 || slash >= header.lastIndex) return null
        return header.substring(slash + 1).trim().toLongOrNull()
    }

    companion object {
        private const val PROBE_CHUNK_BYTES = 512L * 1024L
        private const val PARALLEL_CHUNK_BYTES = 2L * 1024L * 1024L
        private const val PARALLEL_WORKERS = 6
        private const val BUFFER_SIZE = 128 * 1024
    }
}
