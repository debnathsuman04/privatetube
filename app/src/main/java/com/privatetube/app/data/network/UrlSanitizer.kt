package com.privatetube.app.data.network

object UrlSanitizer {
    private val TRACKING_PARAMS = setOf("si", "pp", "feature", "ab_channel", "fbclid", "gclid")

    fun stripTrackingParams(rawUrl: String): String {
        val qIdx = rawUrl.indexOf('?')
        if (qIdx < 0) return rawUrl
        val base = rawUrl.substring(0, qIdx)
        val query = rawUrl.substring(qIdx + 1)
        val kept = query.split('&')
            .filter { part ->
                if (part.isBlank()) return@filter false
                val key = part.substringBefore('=').lowercase()
                key !in TRACKING_PARAMS && !key.startsWith("utm_")
            }
        return if (kept.isEmpty()) base else "$base?${kept.joinToString("&")}"
    }
}
