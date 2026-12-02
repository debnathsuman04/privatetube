package com.privatetube.app.data.extractor

import com.privatetube.app.domain.model.ExtractorError
import org.schabi.newpipe.extractor.exceptions.AgeRestrictedContentException
import org.schabi.newpipe.extractor.exceptions.ContentNotAvailableException
import org.schabi.newpipe.extractor.exceptions.ReCaptchaException
import java.io.IOException

object ExtractorErrorMapper {

    fun map(throwable: Throwable): ExtractorError {
        val message = collectMessages(throwable)
        val lower = message.lowercase()

        if (throwable is ReCaptchaException || isBotCheckMessage(lower)) {
            return ExtractorError.BotCheck(message)
        }

        if (throwable is AgeRestrictedContentException ||
            lower.contains("age-restricted") ||
            lower.contains("confirm your age")
        ) {
            return ExtractorError.AgeRestricted(message)
        }

        if (throwable is ContentNotAvailableException) {
            return ExtractorError.Unavailable(message)
        }

        if (throwable is IOException) {
            return ExtractorError.Network(message)
        }

        return ExtractorError.Unknown(message)
    }

    private fun isBotCheckMessage(lower: String): Boolean {
        return lower.contains("sign in to confirm") ||
            lower.contains("not a bot") ||
            lower.contains("recaptcha") ||
            lower.contains("http 429")
    }

    private fun collectMessages(throwable: Throwable): String {
        val parts = mutableListOf<String>()
        var current: Throwable? = throwable
        var depth = 0
        while (current != null && depth < 5) {
            current.message?.takeIf { it.isNotBlank() }?.let { parts.add(it) }
            current = current.cause
            depth++
        }
        return parts.distinct().joinToString(" — ")
    }
}
