package com.privatetube.app.data.download

import com.privatetube.app.data.network.FastHttpClient
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.io.IOException

class AudioDownloader(
    private val client: OkHttpClient = FastHttpClient.shared
) {
    fun downloadStreamToFile(
        url: String,
        destFile: File,
        isCancelled: () -> Boolean,
        onProgress: (Int) -> Unit
    ) {
        val req = Request.Builder()
            .url(url)
            .header("User-Agent", FastHttpClient.USER_AGENT)
            .header("Origin", "https://www.youtube.com")
            .header("Referer", "https://www.youtube.com/")
            .get()
            .build()

        try {
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    throw IOException("HTTP ${resp.code} while downloading media")
                }
                val body = resp.body ?: throw IOException("Empty media body")
                val total = body.contentLength()
                var downloaded = 0L
                val buf = ByteArray(16 * 1024)

                FileOutputStream(destFile).use { out ->
                    body.byteStream().use { input ->
                        while (true) {
                            if (isCancelled()) {
                                throw InterruptedException("Download cancelled")
                            }
                            val read = input.read(buf)
                            if (read < 0) break
                            out.write(buf, 0, read)
                            downloaded += read
                            if (total > 0L) {
                                onProgress(((downloaded * 100L) / total).toInt().coerceIn(0, 100))
                            }
                        }
                    }
                }
            }
        } catch (t: Throwable) {
            if (destFile.exists()) destFile.delete()
            throw t
        }
    }
}
