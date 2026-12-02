package com.privatetube.app.data.download

import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Test
import java.io.File

class DownloadManagerTest {

    @Test
    fun selectsCorrectNativeAudioExtensionsAndSanitizesFilenames() {
        assertEquals("m4a" to "audio/mp4", DownloadNaming.audioExtensionForMime("audio/mp4"))
        assertEquals("opus" to "audio/ogg", DownloadNaming.audioExtensionForMime("audio/webm"))
        assertEquals("My Song 4K.mp4", DownloadNaming.sanitizeFilename("My:Song/4K?", "mp4"))
    }

    @Test
    fun cancelledDownloadCleansUpPartialFile() {
        val tempFile = File.createTempFile("pt_cancel_test", ".m4a")
        val client = OkHttpClient.Builder()
            .addInterceptor { chain ->
                Response.Builder()
                    .request(chain.request())
                    .protocol(Protocol.HTTP_1_1)
                    .code(200)
                    .message("OK")
                    .body("0123456789".repeat(200).toResponseBody("audio/mp4".toMediaType()))
                    .build()
            }
            .build()

        val downloader = AudioDownloader(client)
        assertThrows(InterruptedException::class.java) {
            downloader.downloadStreamToFile(
                url = "https://googlevideo.com/audio",
                destFile = tempFile,
                isCancelled = { true },
                onProgress = {}
            )
        }
        assertFalse("Partial file must be deleted on cancel", tempFile.exists())
    }
}
