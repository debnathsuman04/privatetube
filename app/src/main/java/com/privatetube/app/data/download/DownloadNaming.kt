package com.privatetube.app.data.download

object DownloadNaming {
    fun sanitizeFilename(rawTitle: String, extension: String): String {
        val clean = rawTitle
            .replace(Regex("""[\\/:*?"<>|]"""), " ")
            .replace(Regex("""\s+"""), " ")
            .trim()
            .take(64)
            .ifBlank { "PrivateTube_Media" }
        val ext = extension.trimStart('.')
        return "$clean.$ext"
    }

    fun audioExtensionForMime(mimeType: String): Pair<String, String> {
        val lower = mimeType.lowercase()
        return when {
            lower.contains("mp4") || lower.contains("m4a") || lower.contains("aac") -> "m4a" to "audio/mp4"
            lower.contains("webm") || lower.contains("opus") -> "opus" to "audio/ogg"
            else -> "m4a" to "audio/mp4"
        }
    }
}
