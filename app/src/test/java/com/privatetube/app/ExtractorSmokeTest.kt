package com.privatetube.app

import org.junit.Assume.assumeTrue
import org.junit.Test
import org.schabi.newpipe.extractor.NewPipe
import org.schabi.newpipe.extractor.ServiceList
import org.schabi.newpipe.extractor.downloader.Downloader
import org.schabi.newpipe.extractor.downloader.Request
import org.schabi.newpipe.extractor.downloader.Response
import okhttp3.OkHttpClient
import okhttp3.RequestBody.Companion.toRequestBody
import org.junit.Assert.assertTrue

class ExtractorSmokeTest {
    @Test
    fun extractPublicVideoSmokeTest() {
        assumeTrue(
            "Skipped unless -DrunSmokeExtract=true is set",
            System.getProperty("runSmokeExtract") == "true"
        )

        val client = OkHttpClient()
        NewPipe.init(object : Downloader() {
            override fun execute(request: Request): Response {
                val builder = okhttp3.Request.Builder().url(request.url())
                request.headers().forEach { (k, values) ->
                    values.forEach { v -> builder.addHeader(k, v) }
                }
                val body = request.dataToSend()?.toRequestBody()
                when (request.httpMethod()) {
                    "POST" -> builder.post(body ?: ByteArray(0).toRequestBody())
                    "HEAD" -> builder.head()
                    else -> builder.get()
                }
                client.newCall(builder.build()).execute().use { resp ->
                    return Response(
                        resp.code,
                        resp.message,
                        resp.headers.toMultimap(),
                        resp.body?.string() ?: "",
                        resp.request.url.toString()
                    )
                }
            }
        })

        val extractor = ServiceList.YouTube.getStreamExtractor("https://www.youtube.com/watch?v=aqz-KE-bpKQ")
        extractor.fetchPage()
        assertTrue("Expected non-empty title", extractor.name.isNotBlank())
    }
}
