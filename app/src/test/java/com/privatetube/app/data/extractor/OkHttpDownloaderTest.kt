package com.privatetube.app.data.extractor

import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import org.schabi.newpipe.extractor.downloader.Request
import org.schabi.newpipe.extractor.exceptions.ReCaptchaException

class OkHttpDownloaderTest {

    @Test
    fun mapsHttp429ToReCaptchaException() {
        val fakeClient = OkHttpClient.Builder()
            .addInterceptor { chain ->
                Response.Builder()
                    .request(chain.request())
                    .protocol(Protocol.HTTP_1_1)
                    .code(429)
                    .message("Too Many Requests")
                    .body("rate limited".toResponseBody("text/plain".toMediaType()))
                    .build()
            }
            .build()

        val downloader = OkHttpDownloader(fakeClient)
        val request = Request.Builder()
            .get("https://www.youtube.com/watch?v=test")
            .build()

        assertThrows(ReCaptchaException::class.java) {
            downloader.execute(request)
        }
    }

    @Test
    fun returnsResponseBodyOnHttp200() {
        val fakeClient = OkHttpClient.Builder()
            .addInterceptor { chain ->
                Response.Builder()
                    .request(chain.request())
                    .protocol(Protocol.HTTP_1_1)
                    .code(200)
                    .message("OK")
                    .body("hello-youtube".toResponseBody("text/plain".toMediaType()))
                    .build()
            }
            .build()

        val downloader = OkHttpDownloader(fakeClient)
        val request = Request.Builder()
            .get("https://www.youtube.com/")
            .build()

        val result = downloader.execute(request)
        assertEquals(200, result.responseCode())
        assertEquals("hello-youtube", result.responseBody())
    }
}
