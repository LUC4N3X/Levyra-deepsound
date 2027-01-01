package com.luc4n3x.levyra.desktop.core.storage

import com.luc4n3x.levyra.desktop.core.localmusic.youtubeVideoIdFromUrl
import com.luc4n3x.levyra.desktop.core.model.Track
import java.util.concurrent.ConcurrentHashMap
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer

@Serializable
data class AudioVersionChoice(val videoId: String, val chosenAt: Long, val firstChosenAt: Long = chosenAt)

class AudioVersionStore(
    private val store: JsonFileStore<Map<String, AudioVersionChoice>>,
    private val nowMillis: () -> Long = System::currentTimeMillis
) {
    private val unavailableSince = ConcurrentHashMap<String, Long>()

    @Volatile
    private var choices = store.read()

    fun offers(track: Track): Boolean = track.artist.isNotBlank() && !track.musicVideo && officialVideoId(track).isNotEmpty()

    fun officialVideoId(track: Track): String =
        if (track.isOffline || track.live) "" else youtubeVideoIdFromUrl(track.videoUrl)

    fun choiceFor(track: Track): AudioVersionChoice? {
        val officialId = officialVideoId(track)
        return choices[officialId]?.takeIf { it.videoId != officialId && isAvailable(it.videoId) }
    }

    fun savedVideoId(track: Track): String = officialVideoId(track).let { choices[it]?.videoId ?: it }

    fun hasChanged(track: Track): Boolean = officialVideoId(track) in choices

    fun outdates(track: Track, savedAt: Long): Boolean {
        choiceFor(track)?.let { return savedAt <= it.chosenAt }
        val officialId = officialVideoId(track)
        val official = choices[officialId]?.takeIf { it.videoId == officialId } ?: return false
        return savedAt in official.firstChosenAt..official.chosenAt
    }

    @Synchronized
    fun choose(track: Track, videoId: String) {
        val officialId = officialVideoId(track)
        if (officialId.isEmpty()) return
        unavailableSince.remove(videoId)
        val previous = choices[officialId]
        if (videoId == officialId && previous == null) return
        val now = nowMillis()
        val kept = (choices - officialId).entries.sortedByDescending { it.value.chosenAt }.take(MAX_CHOICES - 1).associate { it.toPair() }
        val updated = kept + (officialId to AudioVersionChoice(videoId, now, previous?.firstChosenAt ?: now))
        store.write(updated)
        choices = updated
    }

    @Synchronized
    fun noteDownloaded(track: Track, chosenVideoId: String) {
        val savedId = savedVideoId(track)
        if (!hasChanged(track) || chosenVideoId.ifBlank { officialVideoId(track) } == savedId) return
        val missingSince = unavailableSince[savedId]
        choose(track, savedId)
        if (missingSince != null) unavailableSince[savedId] = missingSince
    }

    fun markUnavailable(videoId: String) {
        unavailableSince.keys.removeIf(::isAvailable)
        unavailableSince[videoId] = nowMillis()
    }

    fun clearUnavailable(track: Track) {
        unavailableSince.remove(savedVideoId(track))
    }

    private fun isAvailable(videoId: String): Boolean =
        unavailableSince[videoId]?.let { nowMillis() - it >= UNAVAILABLE_MS } ?: true

    companion object {
        private const val MAX_CHOICES = 500
        private const val UNAVAILABLE_MS = 10L * 60L * 1000L

        fun create(paths: AppPaths): AudioVersionStore = AudioVersionStore(
            JsonFileStore(
                file = paths.audioVersionsFile,
                serializer = MapSerializer(String.serializer(), AudioVersionChoice.serializer()),
                defaultValue = { emptyMap() }
            )
        )
    }
}
