package com.privatetube.app.data.download

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.ContentValues
import android.content.Context
import android.content.pm.ServiceInfo
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.app.NotificationCompat
import androidx.work.CoroutineWorker
import androidx.work.ForegroundInfo
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.privatetube.app.data.extractor.ExtractorInitializer
import com.privatetube.app.data.extractor.YouTubeRepository
import com.privatetube.app.data.local.PrivateTubeDatabase
import com.privatetube.app.domain.model.ExtractorResult
import com.privatetube.app.player.StreamResolver
import kotlinx.coroutines.runBlocking
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream

class DownloadWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    private val dao by lazy { PrivateTubeDatabase.getInstance(applicationContext).downloadDao() }
    private val downloader by lazy { AudioDownloader() }

    override suspend fun doWork(): Result {
        val downloadId = inputData.getString(KEY_DOWNLOAD_ID) ?: return Result.failure()
        val videoUrl = inputData.getString(KEY_VIDEO_URL) ?: return Result.failure()
        val title = inputData.getString(KEY_TITLE) ?: "PrivateTube Media"
        val mediaType = inputData.getString(KEY_MEDIA_TYPE) ?: "AUDIO"
        val maxHeight = inputData.getInt(KEY_MAX_HEIGHT, 1080)
        val targetBitrate = inputData.getInt(KEY_TARGET_BITRATE, 128)

        val tempDir = File(applicationContext.cacheDir, "dl_$downloadId").apply { mkdirs() }

        return try {
            ExtractorInitializer.ensureInitialized()
            runCatching { setForeground(createForegroundInfo(downloadId, title, 0)) }
            dao.updateStatus(downloadId, "RUNNING", 1)

            val details = when (val res = YouTubeRepository.shared.getVideoDetails(videoUrl, forceRefresh = true)) {
                is ExtractorResult.Success -> res.data
                is ExtractorResult.Error -> {
                    dao.updateStatus(downloadId, "FAILED", 0, errorMessage = res.error.userMessage)
                    return Result.failure()
                }
            }

            var lastDbPct = 1
            fun reportProgress(pct: Int) {
                val clamped = pct.coerceIn(1, 99)
                if (clamped >= lastDbPct + 4 || clamped == 99) {
                    lastDbPct = clamped
                    runCatching { setForegroundAsync(createForegroundInfo(downloadId, title, clamped)) }
                    runCatching { runBlocking { dao.updateStatus(downloadId, "RUNNING", clamped) } }
                }
            }

            val finalFile: File
            val finalFileName: String
            val finalMime: String

            if (mediaType == "AUDIO") {
                val audio = StreamResolver.pickAudioForTarget(details.audioStreams, targetBitrate, dataSaverEnabled = false)
                    ?: throw IllegalStateException("No audio stream available")
                val (ext, mime) = DownloadNaming.audioExtensionForMime(audio.mimeType)
                finalFileName = DownloadNaming.sanitizeFilename(title, ext)
                finalMime = mime
                finalFile = File(tempDir, finalFileName)
                downloader.downloadStreamToFile(audio.url, finalFile, isCancelled = { isStopped }) { pct ->
                    reportProgress(pct)
                }
            } else {
                val mp4Video = details.videoOnlyStreams
                    .filter { it.mimeType.contains("mp4", ignoreCase = true) && it.height in 1..maxHeight }
                    .maxByOrNull { it.height }
                val m4aAudio = details.audioStreams
                    .filter { it.mimeType.contains("mp4", ignoreCase = true) }
                    .maxByOrNull { it.bitrateKbps }

                finalFileName = DownloadNaming.sanitizeFilename(title, "mp4")
                finalMime = "video/mp4"
                finalFile = File(tempDir, finalFileName)

                if (mp4Video != null && m4aAudio != null) {
                    val tempVideo = File(tempDir, "video.mp4")
                    val tempAudio = File(tempDir, "audio.m4a")
                    downloader.downloadStreamToFile(mp4Video.url, tempVideo, isCancelled = { isStopped }) { pct ->
                        reportProgress((pct * 0.65f).toInt())
                    }
                    downloader.downloadStreamToFile(m4aAudio.url, tempAudio, isCancelled = { isStopped }) { pct ->
                        reportProgress(65 + (pct * 0.25f).toInt())
                    }
                    if (isStopped) throw InterruptedException("Cancelled before mux")
                    reportProgress(95)
                    VideoMuxer.muxMp4(tempVideo, tempAudio, finalFile)
                } else {
                    val prog = details.progressiveStreams.maxByOrNull { it.height }
                        ?: throw IllegalStateException("No downloadable MP4 stream found")
                    downloader.downloadStreamToFile(prog.url, finalFile, isCancelled = { isStopped }) { pct ->
                        reportProgress(pct)
                    }
                }
            }

            if (isStopped) throw InterruptedException("Download cancelled")
            val savedUri = publishToDownloadsFolder(finalFile, finalFileName, finalMime)
            dao.updateStatus(downloadId, "COMPLETED", 100, fileUri = savedUri.toString())
            Result.success()
        } catch (_: InterruptedException) {
            dao.updateStatus(downloadId, "CANCELLED", 0, errorMessage = "Cancelled")
            Result.failure()
        } catch (t: Throwable) {
            dao.updateStatus(downloadId, "FAILED", 0, errorMessage = t.message ?: "Download failed")
            Result.failure()
        } finally {
            tempDir.deleteRecursively()
        }
    }

    private fun publishToDownloadsFolder(sourceFile: File, displayName: String, mimeType: String): Uri {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, displayName)
                put(MediaStore.Downloads.MIME_TYPE, mimeType)
                put(MediaStore.Downloads.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/PrivateTube")
                put(MediaStore.Downloads.IS_PENDING, 1)
            }
            val resolver = applicationContext.contentResolver
            val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                ?: throw IllegalStateException("Could not create MediaStore entry")
            resolver.openOutputStream(uri)?.use { out ->
                FileInputStream(sourceFile).use { it.copyTo(out) }
            } ?: throw IllegalStateException("Could not open MediaStore output stream")
            values.clear()
            values.put(MediaStore.Downloads.IS_PENDING, 0)
            resolver.update(uri, values, null, null)
            uri
        } else {
            @Suppress("DEPRECATION")
            val dir = File(
                Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
                "PrivateTube"
            ).apply { mkdirs() }
            val dest = File(dir, displayName)
            val canonicalDir = dir.canonicalPath
            val canonicalDest = dest.canonicalPath
            if (!canonicalDest.startsWith("$canonicalDir${File.separator}")) {
                throw SecurityException("Invalid download destination path")
            }
            FileInputStream(sourceFile).use { input ->
                FileOutputStream(dest).use { output -> input.copyTo(output) }
            }
            Uri.fromFile(dest)
        }
    }

    private fun createForegroundInfo(downloadId: String, title: String, progress: Int): ForegroundInfo {
        ensureNotificationChannel()
        val cancelIntent = WorkManager.getInstance(applicationContext).createCancelPendingIntent(id)
        val notification = NotificationCompat.Builder(applicationContext, CHANNEL_ID)
            .setContentTitle("Downloading: $title")
            .setContentText("$progress%")
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setOngoing(true)
            .setProgress(100, progress, progress == 0)
            .addAction(android.R.drawable.ic_menu_close_clear_cancel, "Cancel", cancelIntent)
            .build()

        val notifId = downloadId.hashCode()
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ForegroundInfo(notifId, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        } else {
            ForegroundInfo(notifId, notification)
        }
    }

    private fun ensureNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = applicationContext.getSystemService(NotificationManager::class.java)
            nm.createNotificationChannel(
                NotificationChannel(CHANNEL_ID, "Downloads", NotificationManager.IMPORTANCE_LOW)
            )
        }
    }

    companion object {
        const val CHANNEL_ID = "privatetube_downloads"
        const val KEY_DOWNLOAD_ID = "download_id"
        const val KEY_VIDEO_URL = "video_url"
        const val KEY_TITLE = "title"
        const val KEY_MEDIA_TYPE = "media_type"
        const val KEY_MAX_HEIGHT = "max_height"
        const val KEY_TARGET_BITRATE = "target_bitrate"
    }
}
