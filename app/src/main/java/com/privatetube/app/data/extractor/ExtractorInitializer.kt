package com.privatetube.app.data.extractor

import org.schabi.newpipe.extractor.NewPipe
import org.schabi.newpipe.extractor.localization.ContentCountry
import org.schabi.newpipe.extractor.localization.Localization
import java.util.Locale

object ExtractorInitializer {
    @Volatile
    private var initialized = false

    private val downloader: OkHttpDownloader by lazy { OkHttpDownloader() }

    @Synchronized
    fun ensureInitialized(
        languageCode: String = Locale.getDefault().language.ifBlank { "en" },
        countryCode: String = Locale.getDefault().country.ifBlank { "US" }
    ) {
        if (!initialized) {
            NewPipe.init(
                downloader,
                Localization(languageCode, countryCode),
                ContentCountry(countryCode)
            )
            initialized = true
        }
    }

    @Synchronized
    fun updateLocalization(languageCode: String, countryCode: String) {
        NewPipe.init(
            downloader,
            Localization(languageCode, countryCode),
            ContentCountry(countryCode)
        )
        initialized = true
    }
}
