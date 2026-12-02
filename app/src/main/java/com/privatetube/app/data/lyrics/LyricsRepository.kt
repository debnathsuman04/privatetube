package com.privatetube.app.data.lyrics

import com.privatetube.app.data.backup.JsonVal
import com.privatetube.app.data.backup.SimpleJson
import com.privatetube.app.data.network.FastHttpClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.Request
import java.util.concurrent.ConcurrentHashMap

sealed interface LyricsState {
    data object Idle : LyricsState
    data object Loading : LyricsState
    data class Synced(val lines: List<LyricLine>) : LyricsState
    data class Plain(val text: String) : LyricsState
    data object NotFound : LyricsState
}

class LyricsRepository {
    private val cache = ConcurrentHashMap<String, LyricsState>()

    suspend fun fetchLyrics(title: String, artist: String): LyricsState {
        val cleaned = LrcParser.cleanYouTubeTitle(title)
        if (cleaned.isBlank()) return LyricsState.NotFound
        val cacheKey = "$cleaned|$artist"
        cache[cacheKey]?.let { return it }

        val result = withContext(Dispatchers.IO) {
            runCatching {
                val url = "https://lrclib.net/api/search".toHttpUrl().newBuilder()
                    .addQueryParameter("q", cleaned)
                    .build()
                val req = Request.Builder()
                    .url(url)
                    .header("User-Agent", "PrivateTube/0.5.0 (Android)")
                    .get()
                    .build()
                FastHttpClient.shared.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) return@runCatching LyricsState.NotFound
                    val body = resp.body?.string().orEmpty()
                    val arr = SimpleJson.parse(body) as? JsonVal.Arr ?: return@runCatching LyricsState.NotFound

                    for (node in arr.items) {
                        val obj = node as? JsonVal.Obj ?: continue
                        val synced = (obj.entries["syncedLyrics"] as? JsonVal.Str)?.value
                        if (!synced.isNullOrBlank()) {
                            val parsed = LrcParser.parse(synced)
                            if (parsed.isNotEmpty()) return@runCatching LyricsState.Synced(parsed)
                        }
                    }
                    for (node in arr.items) {
                        val obj = node as? JsonVal.Obj ?: continue
                        val plain = (obj.entries["plainLyrics"] as? JsonVal.Str)?.value
                        if (!plain.isNullOrBlank()) {
                            return@runCatching LyricsState.Plain(plain.trim())
                        }
                    }
                    LyricsState.NotFound
                }
            }.getOrDefault(LyricsState.NotFound)
        }

        cache[cacheKey] = result
        return result
    }

    companion object {
        val shared: LyricsRepository by lazy { LyricsRepository() }
    }
}
