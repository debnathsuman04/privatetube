package com.privatetube.app.data.backup

import com.privatetube.app.data.local.LocalLibraryStore

sealed interface RestoreResult {
    data class NewPipeSuccess(val importedCount: Int, val skippedNonYouTubeCount: Int) : RestoreResult
    data class FullSuccess(
        val subscriptionsCount: Int,
        val historyCount: Int,
        val playlistsCount: Int
    ) : RestoreResult
    data class Invalid(val reason: String) : RestoreResult
}

class BackupRestoreManager(
    private val store: LocalLibraryStore,
    private val applySettings: suspend (BackupSettings) -> Unit = {}
) {
    suspend fun restoreNewPipeSubscriptions(json: String): RestoreResult {
        return when (val parsed = BackupSerializer.parseNewPipeSubscriptions(json)) {
            is ParsedBackup.Invalid -> RestoreResult.Invalid(parsed.reason)
            is ParsedBackup.Success -> {
                store.replaceSubscriptions(parsed.data.subscriptions)
                RestoreResult.NewPipeSuccess(
                    importedCount = parsed.data.subscriptions.size,
                    skippedNonYouTubeCount = parsed.data.skippedNonYouTubeCount
                )
            }
        }
    }

    suspend fun restoreValidatedFullBackup(data: FullBackupData): RestoreResult.FullSuccess {
        store.replaceFullLibrary(
            subscriptions = data.subscriptions,
            history = data.history,
            playlists = data.playlists
        )
        applySettings(data.settings)
        return RestoreResult.FullSuccess(
            subscriptionsCount = data.subscriptions.size,
            historyCount = data.history.size,
            playlistsCount = data.playlists.size
        )
    }

    suspend fun restoreFullBackup(json: String): RestoreResult {
        return when (val parsed = BackupSerializer.parseFullBackup(json)) {
            is ParsedBackup.Invalid -> RestoreResult.Invalid(parsed.reason)
            is ParsedBackup.Success -> restoreValidatedFullBackup(parsed.data)
        }
    }
}
