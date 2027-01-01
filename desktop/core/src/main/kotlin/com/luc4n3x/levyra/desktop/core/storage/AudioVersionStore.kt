package com.luc4n3x.levyra.desktop.core.storage

import com.luc4n3x.levyra.desktop.core.localmusic.youtubeVideoIdFromUrl
import com.luc4n3x.levyra.desktop.core.model.Track
import java.util.concurrent.ConcurrentHashMap
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer

@Serializable
data class AudioVersionChoice(val videoId: String, val chosenAt: Long)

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

    fun choiceFor(track: Track): AudioVersionChoice? = choices[officialVideoId(track)]?.takeIf { isAvailable(it.videoId) }

    fun outdates(track: Track, savedAt: Long): Boolean = choiceFor(track)?.let { savedAt < it.chosenAt } == true

    @Synchronized
    fun choose(track: Track, videoId: String) {
        val officialId = officialVideoId(track)
        if (officialId.isEmpty()) return
        unavailableSince.remove(videoId)
        val others = choices - officialId
        val updated = if (videoId == officialId) {
            others
        } else {
            val kept = others.entries.sortedByDescending { it.value.chosenAt }.take(MAX_CHOICES - 1).associate { it.toPair() }
            kept + (officialId to AudioVersionChoice(videoId, nowMillis()))
        }
        store.write(updated)
        choices = updated
    }

    fun markUnavailable(videoId: String) {
        unavailableSince[videoId] = nowMillis()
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
