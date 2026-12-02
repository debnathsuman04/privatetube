package com.privatetube.app.data.download

import com.privatetube.app.data.network.FastHttpClient
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.io.IOException

/**
 * Downloads YouTube media streams using 2 MB HTTP Range chunks to avoid
 * YouTube's aggressive single-GET throttling and HTTP 403 disconnects,
 * falling back transparently to a standard GET if the server returns 200 OK.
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
            FileOutputStream(destFile).use { out ->
                var startByte = 0L
                var totalLength = -1L
                val buf = ByteArray(16 * 1024)
                var lastReportedPct = -1

                while (true) {
                    if (isCancelled()) throw InterruptedException("Download cancelled")
                    val endByte = if (totalLength > 0L) {
                        minOf(startByte + CHUNK_SIZE_BYTES - 1L, totalLength - 1L)
                    } else {
                        startByte + CHUNK_SIZE_BYTES - 1L
                    }

                    val req = Request.Builder()
                        .url(url)
                        .header("User-Agent", FastHttpClient.USER_AGENT)
                        .header("Origin", "https://www.youtube.com")
                        .header("Referer", "https://www.youtube.com/")
                        .header("Range", "bytes=$startByte-$endByte")
                        .get()
                        .build()

                    var chunkBytes = 0L
                    var serverReturnedFullBody = false

                    client.newCall(req).execute().use { resp ->
                        if (!resp.isSuccessful) {
                            throw IOException("HTTP ${resp.code} while downloading media")
                        }
                        if (resp.code == 200) {
                            serverReturnedFullBody = true
                            val len = resp.body.contentLength()
                            if (len > 0L) totalLength = len
                        } else if (resp.code == 206) {
                            parseTotalFromContentRange(resp.header("Content-Range"))?.let { total ->
                                totalLength = total
                            }
                        }

                        val body = resp.body
                        body.byteStream().use { input ->
                            while (true) {
                                if (isCancelled()) throw InterruptedException("Download cancelled")
                                val read = input.read(buf)
                                if (read < 0) break
                                out.write(buf, 0, read)
                                chunkBytes += read
                                val written = startByte + chunkBytes
                                if (totalLength > 0L) {
                                    val pct = ((written * 100L) / totalLength).toInt().coerceIn(0, 100)
                                    if (pct != lastReportedPct) {
                                        lastReportedPct = pct
                                        onProgress(pct)
                                    }
                                }
                            }
                        }
                    }

                    startByte += chunkBytes
                    if (serverReturnedFullBody || chunkBytes == 0L) break
                    if (totalLength > 0L && startByte >= totalLength) break
                }

                if (destFile.length() == 0L) {
                    throw IOException("Downloaded file was empty")
                }
                onProgress(100)
            }
        } catch (t: Throwable) {
            if (destFile.exists()) destFile.delete()
            throw t
        }
    }

    private fun parseTotalFromContentRange(header: String?): Long? {
        if (header.isNullOrBlank()) return null
        val slash = header.lastIndexOf('/')
        if (slash < 0 || slash >= header.lastIndex) return null
        return header.substring(slash + 1).trim().toLongOrNull()
    }

    companion object {
        private const val CHUNK_SIZE_BYTES = 2L * 1024L * 1024L
    }
}
