package com.privatetube.app.player

import com.privatetube.app.domain.model.VideoSummary

data class QueueState(
    val items: List<VideoSummary> = emptyList(),
    val currentIndex: Int = -1,
    val playbackMode: PlaybackMode = PlaybackMode.VIDEO
) {
    val currentItem: VideoSummary?
        get() = items.getOrNull(currentIndex)

    val hasNext: Boolean
        get() = currentIndex in 0 until (items.size - 1)

    val hasPrevious: Boolean
        get() = currentIndex > 0
}

class PlaybackQueueManager(
    initialMode: PlaybackMode = PlaybackMode.VIDEO
) {
    private var state = QueueState(playbackMode = initialMode)

    fun currentState(): QueueState = state

    fun setPlaybackMode(mode: PlaybackMode): QueueState {
        state = state.copy(playbackMode = mode)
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
        if (!state.hasNext) return state
        state = state.copy(currentIndex = state.currentIndex + 1)
        return state
    }

    fun skipPrevious(): QueueState {
        if (!state.hasPrevious) return state
        state = state.copy(currentIndex = state.currentIndex - 1)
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
}
