package com.luc4n3x.levyra.data

import android.content.Context
import com.luc4n3x.levyra.domain.Track
import java.util.concurrent.ConcurrentHashMap

internal object AudioVersionChoices {
    private const val PREFERENCES = "levyra_audio_version_choices"
    private const val UNAVAILABLE_MS = 10L * 60L * 1000L
    private val youtubeId = Regex("[A-Za-z0-9_-]{11}")
    private val unavailableSince = ConcurrentHashMap<String, Long>()
    private val dropped: MutableSet<String> = ConcurrentHashMap.newKeySet()

    @Volatile
    private var store: VideoSourceChoiceStore? = null

    fun initialize(context: Context) = use(
        VideoSourceChoiceStore(context.applicationContext.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE))
    )

    fun use(choices: VideoSourceChoiceStore?) {
        store = choices
        unavailableSince.clear()
        dropped.clear()
    }

    fun chosenVideoId(track: Track): String? = chosenKey(track)?.let { store?.get(it) }?.videoId

    fun outdates(track: Track, savedAtMs: Long): Boolean =
        chosenKey(track)?.let { store?.chosenAt(it) }?.let { savedAtMs < it } == true

    fun choose(track: Track, videoId: String) {
        val choices = store ?: return
        val keys = keysOf(track)
        keys.mapNotNullTo(dropped) { choices.get(it)?.videoId }
        unavailableSince.remove(videoId)
        if (videoId.isBlank() || videoId == PlaybackSourceIdentity.catalogVideoId(track)) {
            keys.forEach(choices::remove)
        } else {
            keys.forEach { choices.put(it, VideoSourceChoice(videoId, "")) }
        }
    }

    fun markUnavailable(videoId: String) {
        unavailableSince[videoId] = System.currentTimeMillis()
    }

    fun allowsStream(track: Track): Boolean {
        val servedId = track.playbackManifest?.sourceVideoId.orEmpty()
        val chosen = chosenVideoId(track)
            ?: return servedId !in dropped || servedId == PlaybackSourceIdentity.catalogVideoId(track)
        return servedId == chosen && track.playbackManifest?.alternativeSource == null
    }

    private fun chosenKey(track: Track): String? {
        val choices = store ?: return null
        if (track.source.equals("Offline", ignoreCase = true) || PlaybackSourceIdentity.playsSelectedVideo(track)) return null
        return keysOf(track).firstOrNull { key -> choices.get(key)?.let { isAvailable(it.videoId) } == true }
    }

    private fun keysOf(track: Track): List<String> =
        listOf(PlaybackSourceIdentity.catalogVideoId(track), track.id.trim())
            .filter { youtubeId.matches(it) || it.startsWith("spotify:") }
            .distinct()

    private fun isAvailable(videoId: String): Boolean =
        unavailableSince[videoId]?.let { System.currentTimeMillis() - it >= UNAVAILABLE_MS } ?: true
}
