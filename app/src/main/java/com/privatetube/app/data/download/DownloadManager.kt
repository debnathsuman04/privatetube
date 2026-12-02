package com.privatetube.app.data.download

import android.content.Context
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import com.privatetube.app.data.local.PrivateTubeDatabase
import com.privatetube.app.data.local.entity.DownloadEntity
import com.privatetube.app.domain.model.VideoSummary
import java.util.UUID

class DownloadManager(private val context: Context) {
    private val dao by lazy { PrivateTubeDatabase.getInstance(context).downloadDao() }
    private val workManager by lazy { WorkManager.getInstance(context) }

    suspend fun enqueueDownload(
        video: VideoSummary,
        mediaType: String, // "VIDEO" or "AUDIO"
        maxHeight: Int,
        targetBitrateKbps: Int,
        allowMobileData: Boolean
    ): String {
        val id = UUID.randomUUID().toString()
        val ext = if (mediaType == "VIDEO") "mp4" else "m4a"
        val mime = if (mediaType == "VIDEO") "video/mp4" else "audio/mp4"
        val quality = if (mediaType == "VIDEO") "${maxHeight}p MP4" else "Audio (${targetBitrateKbps} kbps target)"

        dao.upsert(
            DownloadEntity(
                downloadId = id,
                videoUrl = video.url,
                title = video.title,
                uploaderName = video.uploaderName,
                thumbnailUrl = video.thumbnailUrl,
                mediaType = mediaType,
                fileName = DownloadNaming.sanitizeFilename(video.title, ext),
                mimeType = mime,
                status = "QUEUED",
                progressPercent = 0,
                qualityLabel = quality
            )
        )

        val constraints = Constraints.Builder()
            .setRequiredNetworkType(if (allowMobileData) NetworkType.CONNECTED else NetworkType.UNMETERED)
            .build()

        val request = OneTimeWorkRequestBuilder<DownloadWorker>()
            .setConstraints(constraints)
            .addTag(id)
            .setInputData(
                workDataOf(
                    DownloadWorker.KEY_DOWNLOAD_ID to id,
                    DownloadWorker.KEY_VIDEO_URL to video.url,
                    DownloadWorker.KEY_TITLE to video.title,
                    DownloadWorker.KEY_MEDIA_TYPE to mediaType,
                    DownloadWorker.KEY_MAX_HEIGHT to maxHeight,
                    DownloadWorker.KEY_TARGET_BITRATE to targetBitrateKbps
                )
            )
            .build()

        workManager.enqueueUniqueWork("dl_$id", ExistingWorkPolicy.REPLACE, request)
        return id
    }

    suspend fun cancelDownload(downloadId: String) {
        workManager.cancelUniqueWork("dl_$downloadId")
        dao.updateStatus(downloadId, "CANCELLED", 0, errorMessage = "Cancelled")
    }

    suspend fun deleteRecord(downloadId: String) {
        workManager.cancelUniqueWork("dl_$downloadId")
        dao.deleteById(downloadId)
    }
}
