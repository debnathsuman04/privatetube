package com.privatetube.app.player

import android.media.audiofx.Equalizer

data class EqualizerState(
    val isSupported: Boolean = false,
    val isEnabled: Boolean = false,
    val presetNames: List<String> = emptyList(),
    val selectedPresetIndex: Int = -1,
    val minLevelMb: Int = -1500,
    val maxLevelMb: Int = 1500,
    val centerFreqHz: List<Int> = emptyList(),
    val bandLevelsMb: List<Int> = emptyList()
)

class EqualizerController {
    private var equalizer: Equalizer? = null
    private var attachedSessionId: Int = 0
    private var enabled: Boolean = false
    private var selectedPreset: Int = -1
    private var savedBandLevels: List<Int> = emptyList()

    fun attachToSession(
        audioSessionId: Int,
        isEnabled: Boolean,
        presetIndex: Int,
        bandLevelsCsv: String
    ): EqualizerState {
        enabled = isEnabled
        selectedPreset = presetIndex
        savedBandLevels = parseCsv(bandLevelsCsv)

        if (audioSessionId == 0) {
            return currentState()
        }
        if (equalizer != null && attachedSessionId == audioSessionId) {
            applyCurrentSettings()
            return currentState()
        }

        release()
        return runCatching {
            val eq = Equalizer(0, audioSessionId)
            equalizer = eq
            attachedSessionId = audioSessionId
            applyCurrentSettings()
            currentState()
        }.getOrElse {
            EqualizerState(isSupported = false)
        }
    }

    fun setEnabled(isEnabled: Boolean): EqualizerState {
        enabled = isEnabled
        runCatching { equalizer?.enabled = isEnabled }
        return currentState()
    }

    fun selectPreset(presetIndex: Int): EqualizerState {
        selectedPreset = presetIndex
        val eq = equalizer ?: return currentState()
        runCatching {
            if (presetIndex in 0 until eq.numberOfPresets.toInt()) {
                eq.usePreset(presetIndex.toShort())
                savedBandLevels = readBandLevels(eq)
            }
        }
        return currentState()
    }

    fun setBandLevel(bandIndex: Int, levelMb: Int): EqualizerState {
        val eq = equalizer ?: return currentState()
        selectedPreset = -1
        runCatching {
            val range = eq.bandLevelRange
            val clamped = levelMb.coerceIn(range[0].toInt(), range[1].toInt()).toShort()
            eq.setBandLevel(bandIndex.toShort(), clamped)
            savedBandLevels = readBandLevels(eq)
        }
        return currentState()
    }

    fun bandLevelsAsCsv(): String = savedBandLevels.joinToString(",")

    fun currentState(): EqualizerState {
        val eq = equalizer ?: return EqualizerState(isSupported = false, isEnabled = enabled)
        return runCatching {
            val numBands = eq.numberOfBands.toInt()
            val numPresets = eq.numberOfPresets.toInt()
            val range = eq.bandLevelRange
            val presets = (0 until numPresets).map { eq.getPresetName(it.toShort()) }
            val freqs = (0 until numBands).map { eq.getCenterFreq(it.toShort()) / 1000 }
            val levels = readBandLevels(eq)
            EqualizerState(
                isSupported = true,
                isEnabled = enabled,
                presetNames = presets,
                selectedPresetIndex = selectedPreset,
                minLevelMb = range[0].toInt(),
                maxLevelMb = range[1].toInt(),
                centerFreqHz = freqs,
                bandLevelsMb = levels
            )
        }.getOrElse { EqualizerState(isSupported = false) }
    }

    fun release() {
        runCatching {
            equalizer?.enabled = false
            equalizer?.release()
        }
        equalizer = null
        attachedSessionId = 0
    }

    private fun applyCurrentSettings() {
        val eq = equalizer ?: return
        runCatching {
            eq.enabled = enabled
            if (selectedPreset in 0 until eq.numberOfPresets.toInt()) {
                eq.usePreset(selectedPreset.toShort())
                savedBandLevels = readBandLevels(eq)
            } else if (savedBandLevels.size == eq.numberOfBands.toInt()) {
                val range = eq.bandLevelRange
                savedBandLevels.forEachIndexed { idx, lvl ->
                    val clamped = lvl.coerceIn(range[0].toInt(), range[1].toInt()).toShort()
                    eq.setBandLevel(idx.toShort(), clamped)
                }
            }
        }
    }

    private fun readBandLevels(eq: Equalizer): List<Int> {
        val count = eq.numberOfBands.toInt()
        return (0 until count).map { eq.getBandLevel(it.toShort()).toInt() }
    }

    private fun parseCsv(csv: String): List<Int> =
        csv.split(",").mapNotNull { it.trim().toIntOrNull() }
}
