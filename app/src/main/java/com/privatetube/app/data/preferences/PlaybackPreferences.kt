package com.privatetube.app.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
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

class PlaybackPreferences(private val context: Context) {

    private val keyMode = stringPreferencesKey("playback_mode")
    private val keyMaxHeight = intPreferencesKey("max_resolution_height")
    private val keySpeed = floatPreferencesKey("playback_speed")

    val playbackModeFlow: Flow<PlaybackMode> = context.playbackDataStore.data.map { prefs ->
        when (prefs[keyMode]) {
            PlaybackMode.AUDIO.name -> PlaybackMode.AUDIO
            else -> PlaybackMode.VIDEO
        }
    }

    val maxResolutionFlow: Flow<Int> = context.playbackDataStore.data.map { prefs ->
        prefs[keyMaxHeight] ?: 1080
    }

    val playbackSpeedFlow: Flow<Float> = context.playbackDataStore.data.map { prefs ->
        prefs[keySpeed] ?: 1.0f
    }

    suspend fun setPlaybackMode(mode: PlaybackMode) {
        context.playbackDataStore.edit { it[keyMode] = mode.name }
    }

    suspend fun setMaxResolution(height: Int) {
        context.playbackDataStore.edit { it[keyMaxHeight] = height }
    }

    suspend fun setPlaybackSpeed(speed: Float) {
        context.playbackDataStore.edit { it[keySpeed] = speed.coerceIn(0.5f, 2.5f) }
    }
}
