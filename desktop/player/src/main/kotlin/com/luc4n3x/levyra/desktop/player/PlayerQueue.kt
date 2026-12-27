package com.luc4n3x.levyra.desktop.player

import com.luc4n3x.levyra.desktop.core.model.Track
import kotlin.random.Random

val Track.playbackQueueKey: String
    get() = if (isOffline) "offline:$offlinePath" else id

data class PlayerQueue(
    val items: List<Track> = emptyList(),
    val original: List<Track> = emptyList(),
    val index: Int = -1,
    val shuffle: Boolean = false,
    val repeat: RepeatMode = RepeatMode.OFF
) {
    val current: Track? get() = items.getOrNull(index)

    val isEmpty: Boolean get() = items.isEmpty()

    val upcoming: List<Track> get() = if (index < 0) items else items.drop(index + 1)

    val hasNext: Boolean
        get() = when {
            items.isEmpty() -> false
            repeat != RepeatMode.OFF -> true
            else -> index + 1 < items.size
        }

    val hasPrevious: Boolean
        get() = when {
            items.isEmpty() -> false
            repeat == RepeatMode.ALL -> true
            else -> index > 0
        }

    fun replace(tracks: List<Track>, startIndex: Int = 0, random: Random = Random.Default): PlayerQueue {
        val startKey = tracks.getOrNull(startIndex)?.playbackQueueKey
        val unique = tracks
            .filterIndexed { position, track -> position == startIndex || track.playbackQueueKey != startKey }
            .distinctBy { it.playbackQueueKey }
        if (unique.isEmpty()) return copy(items = emptyList(), original = emptyList(), index = -1)
        val safeStart = unique.indexOfFirst { it.playbackQueueKey == startKey }.takeIf { it >= 0 }
            ?: startIndex.coerceIn(0, unique.lastIndex)
        return if (shuffle) {
            val head = unique[safeStart]
            val rest = unique.filterIndexed { position, _ -> position != safeStart }.shuffled(random)
            copy(items = listOf(head) + rest, original = unique, index = 0)
        } else {
            copy(items = unique, original = unique, index = safeStart)
        }
    }

    fun withShuffle(enabled: Boolean, random: Random = Random.Default): PlayerQueue {
        if (enabled == shuffle) return this
        if (items.isEmpty()) return copy(shuffle = enabled)
        val playing = current ?: return copy(shuffle = enabled)
        return if (enabled) {
            val rest = items.filter { it.playbackQueueKey != playing.playbackQueueKey }.shuffled(random)
            copy(
                shuffle = true,
                items = listOf(playing) + rest,
                index = 0
            )
        } else {
            val remainingKeys = items.mapTo(hashSetOf()) { it.playbackQueueKey }
            val restored = original.filter { it.playbackQueueKey in remainingKeys }
            val restoredIndex = restored.indexOfFirst { it.playbackQueueKey == playing.playbackQueueKey }
            copy(
                shuffle = false,
                items = restored,
                index = if (restoredIndex >= 0) restoredIndex else 0
            )
        }
    }

    fun withRepeat(mode: RepeatMode): PlayerQueue = copy(repeat = mode)

    fun advance(automatic: Boolean): PlayerQueue? {
        if (items.isEmpty()) return null
        if (automatic && repeat == RepeatMode.ONE) return this
        val nextIndex = index + 1
        return when {
            nextIndex < items.size -> copy(index = nextIndex)
            repeat == RepeatMode.ALL || repeat == RepeatMode.ONE -> copy(index = 0)
            else -> null
        }
    }

    fun advance(automatic: Boolean, skip: (Track) -> Boolean): PlayerQueue? {
        val playing = current
        if (automatic && repeat == RepeatMode.ONE && playing != null && !skip(playing)) return this
        var step = advance(automatic = false) ?: return null
        var remaining = items.size
        while (remaining-- > 0) {
            val candidate = step.current ?: return null
            if (!skip(candidate)) return step
            step = step.advance(automatic = false) ?: return null
        }
        return null
    }

    fun rewind(skip: (Track) -> Boolean): PlayerQueue? {
        var step = rewind() ?: return null
        var remaining = items.size
        while (remaining-- > 0) {
            val candidate = step.current ?: return null
            if (!skip(candidate)) return step
            step = step.rewind() ?: return null
        }
        return null
    }

    fun rewind(): PlayerQueue? {
        if (items.isEmpty()) return null
        return when {
            index > 0 -> copy(index = index - 1)
            repeat == RepeatMode.ALL -> copy(index = items.lastIndex)
            else -> null
        }
    }

    fun jumpTo(position: Int): PlayerQueue {
        if (position !in items.indices) return this
        return copy(index = position)
    }

    fun jumpToTrack(trackId: String): PlayerQueue {
        val position = items.indexOfFirst { it.id == trackId }
        return if (position >= 0) copy(index = position) else this
    }

    fun enqueueNext(tracks: List<Track>): PlayerQueue {
        val additions = tracks.distinctBy { it.playbackQueueKey }
            .filterNot { track -> items.any { it.playbackQueueKey == track.playbackQueueKey } }
        if (additions.isEmpty()) return this
        if (items.isEmpty()) return replace(additions)
        val insertAt = (index + 1).coerceIn(0, items.size)
        return copy(
            items = items.toMutableList().apply { addAll(insertAt, additions) },
            original = original + additions
        )
    }

    fun enqueueLast(tracks: List<Track>): PlayerQueue {
        val additions = tracks.distinctBy { it.playbackQueueKey }
            .filterNot { track -> items.any { it.playbackQueueKey == track.playbackQueueKey } }
        if (additions.isEmpty()) return this
        if (items.isEmpty()) return replace(additions)
        return copy(items = items + additions, original = original + additions)
    }

    fun continueFrom(started: List<Track>, added: List<Track>, mix: Boolean, random: Random = Random.Default): PlayerQueue {
        val queued = items.mapTo(hashSetOf()) { it.playbackQueueKey }
        if (started.count { it.playbackQueueKey in queued } * 2 <= started.size) return this
        val extended = enqueueLast(added)
        if (!mix || !shuffle || extended === this) return extended
        val mixedKeys = (started + extended.items.drop(items.size)).mapTo(hashSetOf()) { it.playbackQueueKey }
        val (mixed, picked) = extended.upcoming.partition { it.playbackQueueKey in mixedKeys }
        return extended.copy(items = extended.items.take(extended.index + 1) + picked + mixed.shuffled(random))
    }

    fun removeAt(position: Int): PlayerQueue {
        if (position !in items.indices) return this
        val removed = items[position]
        val updatedItems = items.toMutableList().apply { removeAt(position) }
        val updatedOriginal = original.filterNot { it.playbackQueueKey == removed.playbackQueueKey }
        if (updatedItems.isEmpty()) {
            return copy(items = emptyList(), original = emptyList(), index = -1)
        }
        val updatedIndex = when {
            position < index -> index - 1
            position == index -> index.coerceAtMost(updatedItems.lastIndex)
            else -> index
        }
        return copy(items = updatedItems, original = updatedOriginal, index = updatedIndex)
    }

    fun trimPlayed(maxSize: Int): PlayerQueue {
        if (maxSize <= 0 || items.size <= maxSize || index <= 0) return this
        val excess = (items.size - maxSize).coerceAtMost(index)
        val dropped = items.take(excess).mapTo(hashSetOf()) { it.playbackQueueKey }
        return copy(
            items = items.drop(excess),
            original = original.filterNot { it.playbackQueueKey in dropped },
            index = index - excess
        )
    }

    fun clear(): PlayerQueue = copy(items = emptyList(), original = emptyList(), index = -1)
}
