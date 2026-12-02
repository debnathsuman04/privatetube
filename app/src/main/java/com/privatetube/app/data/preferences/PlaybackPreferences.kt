package com.privatetube.app.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.privatetube.app.player.PlaybackMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.playbackDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "playback_prefs"
)

data class AppSettingsState(
    val playbackMode: PlaybackMode = PlaybackMode.VIDEO,
    val maxResolution: Int = 1080,
    val playbackSpeed: Float = 1.0f,
    val showSyncedLyrics: Boolean = true,
    val dataSaverEnabled: Boolean = false,
    val downloadOnMobileData: Boolean = false,
    val targetAudioBitrateKbps: Int = 128,
    val hideShorts: Boolean = true,
    val eqEnabled: Boolean = false,
    val eqPresetIndex: Int = -1,
    val eqBandLevelsCsv: String = ""
)

class PlaybackPreferences(private val context: Context) {

    private val keyMode = stringPreferencesKey("playback_mode")
    private val keyMaxHeight = intPreferencesKey("max_resolution_height")
    private val keySpeed = floatPreferencesKey("playback_speed")
    private val keyLyrics = booleanPreferencesKey("show_synced_lyrics")
    private val keyDataSaver = booleanPreferencesKey("data_saver_enabled")
    private val keyDownloadMobile = booleanPreferencesKey("download_on_mobile_data")
    private val keyAudioBitrate = intPreferencesKey("target_audio_bitrate_kbps")
    private val keyHideShorts = booleanPreferencesKey("hide_shorts")
    private val keyEqEnabled = booleanPreferencesKey("eq_enabled")
    private val keyEqPreset = intPreferencesKey("eq_preset_index")
    private val keyEqBands = stringPreferencesKey("eq_band_levels_csv")

    val settingsFlow: Flow<AppSettingsState> = context.playbackDataStore.data.map { p ->
        AppSettingsState(
            playbackMode = if (p[keyMode] == PlaybackMode.AUDIO.name) PlaybackMode.AUDIO else PlaybackMode.VIDEO,
            maxResolution = p[keyMaxHeight] ?: 1080,
            playbackSpeed = p[keySpeed] ?: 1.0f,
            showSyncedLyrics = p[keyLyrics] ?: true,
            dataSaverEnabled = p[keyDataSaver] ?: false,
            downloadOnMobileData = p[keyDownloadMobile] ?: false,
            targetAudioBitrateKbps = p[keyAudioBitrate] ?: 128,
            hideShorts = p[keyHideShorts] ?: true,
            eqEnabled = p[keyEqEnabled] ?: false,
            eqPresetIndex = p[keyEqPreset] ?: -1,
            eqBandLevelsCsv = p[keyEqBands].orEmpty()
        )
    }

    val playbackModeFlow: Flow<PlaybackMode> = settingsFlow.map { it.playbackMode }
    val maxResolutionFlow: Flow<Int> = settingsFlow.map { it.maxResolution }
    val playbackSpeedFlow: Flow<Float> = settingsFlow.map { it.playbackSpeed }

    suspend fun setPlaybackMode(mode: PlaybackMode) = edit { it[keyMode] = mode.name }
    suspend fun setMaxResolution(height: Int) = edit { it[keyMaxHeight] = height }
    suspend fun setPlaybackSpeed(speed: Float) = edit { it[keySpeed] = speed.coerceIn(0.5f, 2.5f) }
    suspend fun setShowSyncedLyrics(enabled: Boolean) = edit { it[keyLyrics] = enabled }
    suspend fun setDataSaverEnabled(enabled: Boolean) = edit { it[keyDataSaver] = enabled }
    suspend fun setDownloadOnMobileData(enabled: Boolean) = edit { it[keyDownloadMobile] = enabled }
    suspend fun setTargetAudioBitrateKbps(kbps: Int) = edit { it[keyAudioBitrate] = kbps.coerceIn(64, 320) }
    suspend fun setHideShorts(hide: Boolean) = edit { it[keyHideShorts] = hide }
    suspend fun setEqSettings(enabled: Boolean, presetIndex: Int, bandLevelsCsv: String) = edit {
        it[keyEqEnabled] = enabled
        it[keyEqPreset] = presetIndex
        it[keyEqBands] = bandLevelsCsv
    }

    private suspend fun edit(block: (androidx.datastore.preferences.core.MutablePreferences) -> Unit) {
        context.playbackDataStore.edit(block)
    }
}
