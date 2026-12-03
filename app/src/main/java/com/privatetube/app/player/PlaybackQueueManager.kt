package com.privatetube.app.player

import com.privatetube.app.domain.model.VideoSummary
import kotlin.random.Random

enum class RepeatMode {
    OFF,
    ALL,
    ONE
}

data class QueueState(
    val items: List<VideoSummary> = emptyList(),
    val currentIndex: Int = -1,
    val playbackMode: PlaybackMode = PlaybackMode.VIDEO,
    val isShuffleEnabled: Boolean = false,
    val repeatMode: RepeatMode = RepeatMode.OFF
) {
    val currentItem: VideoSummary?
        get() = items.getOrNull(currentIndex)

    val hasNext: Boolean
        get() = when {
            items.isEmpty() -> false
            repeatMode == RepeatMode.ALL && items.size > 1 -> true
            isShuffleEnabled && items.size > 1 -> true
            else -> currentIndex in 0 until (items.size - 1)
        }

    val hasPrevious: Boolean
        get() = when {
            items.isEmpty() -> false
            repeatMode == RepeatMode.ALL && items.size > 1 -> true
            else -> currentIndex > 0
        }
}

class PlaybackQueueManager(
    initialMode: PlaybackMode = PlaybackMode.VIDEO,
    private val random: Random = Random.Default
) {
    private var state = QueueState(playbackMode = initialMode)

    fun currentState(): QueueState = state

    fun setPlaybackMode(mode: PlaybackMode): QueueState {
        state = state.copy(playbackMode = mode)
        return state
    }

    fun toggleShuffle(): QueueState {
        state = state.copy(isShuffleEnabled = !state.isShuffleEnabled)
        return state
    }

    fun cycleRepeatMode(): QueueState {
        val next = when (state.repeatMode) {
            RepeatMode.OFF -> RepeatMode.ALL
            RepeatMode.ALL -> RepeatMode.ONE
            RepeatMode.ONE -> RepeatMode.OFF
        }
        state = state.copy(repeatMode = next)
        return state
    }

    fun playNow(item: VideoSummary): QueueState {
        val existingIdx = state.items.indexOfFirst { it.url == item.url }
        state = if (existingIdx >= 0) {
            state.copy(currentIndex = existingIdx)
        } else {
            val mutable = state.items.toMutableList()
            val insertAt = if (state.currentIndex in mutable.indices) state.currentIndex + 1 else mutable.size
            mutable.add(insertAt, item)
            state.copy(items = mutable, currentIndex = insertAt)
        }
        return state
    }

    fun playNext(item: VideoSummary): QueueState {
        val mutable = state.items.toMutableList()
        val insertAt = if (state.currentIndex in mutable.indices) state.currentIndex + 1 else 0
        mutable.add(insertAt, item)
        val newIndex = if (state.currentIndex < 0) 0 else state.currentIndex
        state = state.copy(items = mutable, currentIndex = newIndex)
        return state
    }

    fun addToQueue(item: VideoSummary): QueueState {
        val mutable = state.items.toMutableList()
        mutable.add(item)
        val newIndex = if (state.currentIndex < 0) 0 else state.currentIndex
        state = state.copy(items = mutable, currentIndex = newIndex)
        return state
    }

    fun skipNext(): QueueState {
        if (state.items.isEmpty()) return state
        if (state.isShuffleEnabled && state.items.size > 1) {
            val candidates = state.items.indices.filter { it != state.currentIndex }
            val picked = candidates[random.nextInt(candidates.size)]
            state = state.copy(currentIndex = picked)
            return state
        }
        if (state.currentIndex in 0 until (state.items.size - 1)) {
            state = state.copy(currentIndex = state.currentIndex + 1)
            return state
        }
        if (state.repeatMode == RepeatMode.ALL && state.items.size > 1) {
            state = state.copy(currentIndex = 0)
            return state
        }
        return state
    }

    fun skipPrevious(): QueueState {
        if (state.items.isEmpty()) return state
        if (state.currentIndex > 0) {
            state = state.copy(currentIndex = state.currentIndex - 1)
            return state
        }
        if (state.repeatMode == RepeatMode.ALL && state.items.size > 1) {
            state = state.copy(currentIndex = state.items.lastIndex)
            return state
        }
        return state
    }

    fun selectIndex(index: Int): QueueState {
        if (index !in state.items.indices) return state
        state = state.copy(currentIndex = index)
        return state
    }

    fun removeAt(index: Int): QueueState {
        if (index !in state.items.indices) return state
        val mutable = state.items.toMutableList()
        mutable.removeAt(index)
        val newIndex = when {
            mutable.isEmpty() -> -1
            index < state.currentIndex -> state.currentIndex - 1
            index == state.currentIndex -> minOf(state.currentIndex, mutable.lastIndex)
            else -> state.currentIndex
        }
        state = state.copy(items = mutable, currentIndex = newIndex)
        return state
    }

    fun clearUpcoming(): QueueState {
        if (state.currentIndex !in state.items.indices) return state
        val kept = state.items.subList(0, state.currentIndex + 1).toList()
        state = state.copy(items = kept)
        return state
    }

    fun clearAll(): QueueState {
        state = state.copy(items = emptyList(), currentIndex = -1)
        return state
    }
}
