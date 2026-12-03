package com.privatetube.app.data.backup

import com.privatetube.app.data.local.dao.PlaylistBundle
import com.privatetube.app.data.local.entity.HistoryEntity
import com.privatetube.app.data.local.entity.LocalPlaylistEntity
import com.privatetube.app.data.local.entity.PlaylistItemEntity
import com.privatetube.app.data.local.entity.SubscriptionEntity
import com.privatetube.app.player.PlaybackMode

data class BackupSettings(
    val playbackMode: PlaybackMode = PlaybackMode.VIDEO,
    val maxResolution: Int = 1080,
    val playbackSpeed: Float = 1.0f
)

data class NewPipeImportData(
    val subscriptions: List<SubscriptionEntity>,
    val skippedNonYouTubeCount: Int
)

data class FullBackupData(
    val schemaVersion: Int = 1,
    val exportedAtMs: Long = System.currentTimeMillis(),
    val settings: BackupSettings = BackupSettings(),
    val subscriptions: List<SubscriptionEntity> = emptyList(),
    val history: List<HistoryEntity> = emptyList(),
    val playlists: List<PlaylistBundle> = emptyList()
)

sealed interface ParsedBackup<out T> {
    data class Success<T>(val data: T) : ParsedBackup<T>
    data class Invalid(val reason: String) : ParsedBackup<Nothing>
}

object BackupSerializer {
    private const val YOUTUBE_SERVICE_ID = 0

    private fun sanitizeHttpsUrl(raw: String?): String? {
        val trimmed = raw?.trim().orEmpty()
        return if (trimmed.startsWith("https://", ignoreCase = true)) trimmed else null
    }

    fun exportNewPipeSubscriptions(
        subscriptions: List<SubscriptionEntity>,
        appVersion: String = "0.4.0",
        appVersionInt: Int = 400
    ): String {
        val subsArr = JsonVal.Arr(
            subscriptions.map { sub ->
                JsonVal.Obj(
                    mapOf(
                        "service_id" to JsonVal.Num(YOUTUBE_SERVICE_ID.toString()),
                        "url" to JsonVal.Str(sub.channelUrl),
                        "name" to JsonVal.Str(sub.name)
                    )
                )
            }
        )
        val root = JsonVal.Obj(
            mapOf(
                "app_version" to JsonVal.Str(appVersion),
                "app_version_int" to JsonVal.Num(appVersionInt.toString()),
                "subscriptions" to subsArr
            )
        )
        return SimpleJson.stringify(root)
    }

    fun parseNewPipeSubscriptions(json: String): ParsedBackup<NewPipeImportData> {
        if (json.isBlank()) {
            return ParsedBackup.Invalid("This file is empty and is not a valid NewPipe backup.")
        }
        return try {
            val root = SimpleJson.parse(json) as? JsonVal.Obj
                ?: return ParsedBackup.Invalid("This file isn't a valid PrivateTube or NewPipe backup.")
            val subsNode = root.entries["subscriptions"] as? JsonVal.Arr
                ?: return ParsedBackup.Invalid("Missing 'subscriptions' list — not a valid NewPipe subscriptions file.")

            val validSubs = mutableListOf<SubscriptionEntity>()
            var skipped = 0
            val now = System.currentTimeMillis()

            for ((idx, item) in subsNode.items.withIndex()) {
                val obj = item as? JsonVal.Obj
                    ?: return ParsedBackup.Invalid("Corrupt entry in subscriptions list at index $idx.")
                val serviceId = (obj.entries["service_id"] as? JsonVal.Num)?.asInt()
                    ?: return ParsedBackup.Invalid("Missing 'service_id' in subscriptions list at index $idx.")
                if (serviceId != YOUTUBE_SERVICE_ID) {
                    skipped++
                    continue
                }
                val url = (obj.entries["url"] as? JsonVal.Str)?.value?.trim()
                val name = (obj.entries["name"] as? JsonVal.Str)?.value?.trim()
                val safeUrl = sanitizeHttpsUrl(url)
                if (safeUrl == null || name.isNullOrBlank()) {
                    return ParsedBackup.Invalid("Invalid YouTube subscription entry (requires https:// url and name) at index $idx.")
                }
                validSubs.add(
                    SubscriptionEntity(
                        channelUrl = safeUrl,
                        name = name,
                        subscribedAtMs = now - idx
                    )
                )
            }
            ParsedBackup.Success(NewPipeImportData(validSubs, skipped))
        } catch (e: Exception) {
            ParsedBackup.Invalid("This file isn't a valid NewPipe backup (${e.message ?: "malformed JSON"}).")
        }
    }

    fun exportFullBackup(data: FullBackupData): String {
        val settingsObj = JsonVal.Obj(
            mapOf(
                "playback_mode" to JsonVal.Str(data.settings.playbackMode.name),
                "max_resolution" to JsonVal.Num(data.settings.maxResolution.toString()),
                "playback_speed" to JsonVal.Num(data.settings.playbackSpeed.toString())
            )
        )
        val subsArr = JsonVal.Arr(
            data.subscriptions.map { s ->
                JsonVal.Obj(
                    mapOf(
                        "channel_url" to JsonVal.Str(s.channelUrl),
                        "name" to JsonVal.Str(s.name),
                        "avatar_url" to (s.avatarUrl?.let { JsonVal.Str(it) } ?: JsonVal.Null),
                        "subscriber_count" to JsonVal.Num(s.subscriberCount.toString()),
                        "subscribed_at_ms" to JsonVal.Num(s.subscribedAtMs.toString())
                    )
                )
            }
        )
        val historyArr = JsonVal.Arr(
            data.history.map { h ->
                JsonVal.Obj(
                    mapOf(
                        "video_url" to JsonVal.Str(h.videoUrl),
                        "title" to JsonVal.Str(h.title),
                        "uploader_name" to JsonVal.Str(h.uploaderName),
                        "uploader_url" to (h.uploaderUrl?.let { JsonVal.Str(it) } ?: JsonVal.Null),
                        "thumbnail_url" to (h.thumbnailUrl?.let { JsonVal.Str(it) } ?: JsonVal.Null),
                        "duration_seconds" to JsonVal.Num(h.durationSeconds.toString()),
                        "last_position_ms" to JsonVal.Num(h.lastPositionMs.toString()),
                        "watched_at_ms" to JsonVal.Num(h.watchedAtMs.toString())
                    )
                )
            }
        )
        val playlistsArr = JsonVal.Arr(
            data.playlists.map { bundle ->
                JsonVal.Obj(
                    mapOf(
                        "name" to JsonVal.Str(bundle.playlist.name),
                        "created_at_ms" to JsonVal.Num(bundle.playlist.createdAtMs.toString()),
                        "updated_at_ms" to JsonVal.Num(bundle.playlist.updatedAtMs.toString()),
                        "items" to JsonVal.Arr(
                            bundle.items.map { item ->
                                JsonVal.Obj(
                                    mapOf(
                                        "video_url" to JsonVal.Str(item.videoUrl),
                                        "position_index" to JsonVal.Num(item.positionIndex.toString()),
                                        "title" to JsonVal.Str(item.title),
                                        "uploader_name" to JsonVal.Str(item.uploaderName),
                                        "thumbnail_url" to (item.thumbnailUrl?.let { JsonVal.Str(it) } ?: JsonVal.Null),
                                        "duration_seconds" to JsonVal.Num(item.durationSeconds.toString()),
                                        "added_at_ms" to JsonVal.Num(item.addedAtMs.toString())
                                    )
                                )
                            }
                        )
                    )
                )
            }
        )

        val root = JsonVal.Obj(
            mapOf(
                "schema_version" to JsonVal.Num(data.schemaVersion.toString()),
                "exported_at_ms" to JsonVal.Num(data.exportedAtMs.toString()),
                "settings" to settingsObj,
                "subscriptions" to subsArr,
                "history" to historyArr,
                "playlists" to playlistsArr
            )
        )
        return SimpleJson.stringify(root)
    }

    fun parseFullBackup(json: String): ParsedBackup<FullBackupData> {
        if (json.isBlank()) {
            return ParsedBackup.Invalid("This file is empty and is not a valid PrivateTube backup.")
        }
        return try {
            val root = SimpleJson.parse(json) as? JsonVal.Obj
                ?: return ParsedBackup.Invalid("This file isn't a valid PrivateTube backup.")
            val schemaVersion = (root.entries["schema_version"] as? JsonVal.Num)?.asInt()
                ?: return ParsedBackup.Invalid("Missing 'schema_version' — not a valid PrivateTube full backup.")
            if (schemaVersion < 1) {
                return ParsedBackup.Invalid("Unsupported backup schema version: $schemaVersion.")
            }
            val exportedAt = (root.entries["exported_at_ms"] as? JsonVal.Num)?.asLong() ?: 0L

            val settingsObj = root.entries["settings"] as? JsonVal.Obj
                ?: return ParsedBackup.Invalid("Missing 'settings' section in backup file.")
            val modeStr = (settingsObj.entries["playback_mode"] as? JsonVal.Str)?.value ?: PlaybackMode.VIDEO.name
            val mode = if (modeStr == PlaybackMode.AUDIO.name) PlaybackMode.AUDIO else PlaybackMode.VIDEO
            val maxRes = (settingsObj.entries["max_resolution"] as? JsonVal.Num)?.asInt() ?: 1080
            val speed = (settingsObj.entries["playback_speed"] as? JsonVal.Num)?.asFloat() ?: 1.0f

            val subsArr = root.entries["subscriptions"] as? JsonVal.Arr
                ?: return ParsedBackup.Invalid("Missing 'subscriptions' section in backup file.")
            val subscriptions = subsArr.items.map { node ->
                val o = node as? JsonVal.Obj ?: throw IllegalArgumentException("Invalid subscription object")
                SubscriptionEntity(
                    channelUrl = o.reqStr("channel_url"),
                    name = o.reqStr("name"),
                    avatarUrl = o.optStr("avatar_url"),
                    subscriberCount = o.optLong("subscriber_count", -1L),
                    subscribedAtMs = o.optLong("subscribed_at_ms", 0L)
                )
            }

            val historyArr = root.entries["history"] as? JsonVal.Arr
                ?: return ParsedBackup.Invalid("Missing 'history' section in backup file.")
            val history = historyArr.items.map { node ->
                val o = node as? JsonVal.Obj ?: throw IllegalArgumentException("Invalid history object")
                HistoryEntity(
                    videoUrl = o.reqStr("video_url"),
                    title = o.reqStr("title"),
                    uploaderName = o.reqStr("uploader_name"),
                    uploaderUrl = o.optStr("uploader_url"),
                    thumbnailUrl = o.optStr("thumbnail_url"),
                    durationSeconds = o.optLong("duration_seconds", 0L),
                    lastPositionMs = o.optLong("last_position_ms", 0L),
                    watchedAtMs = o.optLong("watched_at_ms", 0L)
                )
            }

            val playlistsArr = root.entries["playlists"] as? JsonVal.Arr
                ?: return ParsedBackup.Invalid("Missing 'playlists' section in backup file.")
            val playlists = playlistsArr.items.map { node ->
                val o = node as? JsonVal.Obj ?: throw IllegalArgumentException("Invalid playlist object")
                val pl = LocalPlaylistEntity(
                    id = 0L,
                    name = o.reqStr("name"),
                    createdAtMs = o.optLong("created_at_ms", 0L),
                    updatedAtMs = o.optLong("updated_at_ms", 0L)
                )
                val itemsNode = o.entries["items"] as? JsonVal.Arr
                    ?: throw IllegalArgumentException("Missing items array in playlist")
                val items = itemsNode.items.mapIndexed { idx, itemNode ->
                    val io = itemNode as? JsonVal.Obj ?: throw IllegalArgumentException("Invalid playlist item")
                    PlaylistItemEntity(
                        rowId = 0L,
                        playlistId = 0L,
                        videoUrl = io.reqStr("video_url"),
                        positionIndex = io.optInt("position_index", idx),
                        title = io.reqStr("title"),
                        uploaderName = io.reqStr("uploader_name"),
                        thumbnailUrl = io.optStr("thumbnail_url"),
                        durationSeconds = io.optLong("duration_seconds", 0L),
                        addedAtMs = io.optLong("added_at_ms", 0L)
                    )
                }
                PlaylistBundle(pl, items)
            }

            ParsedBackup.Success(
                FullBackupData(
                    schemaVersion = schemaVersion,
                    exportedAtMs = exportedAt,
                    settings = BackupSettings(mode, maxRes, speed),
                    subscriptions = subscriptions,
                    history = history,
                    playlists = playlists
                )
            )
        } catch (e: Exception) {
            ParsedBackup.Invalid("This file isn't a valid PrivateTube backup (${e.message ?: "malformed JSON"}).")
        }
    }

    private fun JsonVal.Obj.reqStr(key: String): String {
        val v = (entries[key] as? JsonVal.Str)?.value
        if (v.isNullOrBlank()) throw IllegalArgumentException("Missing required field '$key'")
        return v
    }

    private fun JsonVal.Obj.optStr(key: String): String? =
        (entries[key] as? JsonVal.Str)?.value

    private fun JsonVal.Obj.optLong(key: String, default: Long): Long =
        (entries[key] as? JsonVal.Num)?.asLong() ?: default

    private fun JsonVal.Obj.optInt(key: String, default: Int): Int =
        (entries[key] as? JsonVal.Num)?.asInt() ?: default
}
