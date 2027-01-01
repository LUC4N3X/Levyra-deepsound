package com.luc4n3x.levyra.data

import android.content.Context
import com.luc4n3x.levyra.data.locallibrary.RecentKeys
import com.luc4n3x.levyra.domain.DownloadQualityUnavailableException
import com.luc4n3x.levyra.domain.Track
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.CancellationException

internal object AudioVersionChoices {
    private const val PREFERENCES = "levyra_audio_version_choices"
    private const val UNAVAILABLE_MS = 10L * 60L * 1000L
    private const val MAX_DROPPED = 64
    private const val STAND_IN_SOURCE = "stand_in"
    private val youtubeId = Regex("[A-Za-z0-9_-]{11}")
    private val unavailableSince = ConcurrentHashMap<String, Long>()

    @Volatile
    private var dropped = RecentKeys(MAX_DROPPED)

    @Volatile
    private var store: VideoSourceChoiceStore? = null

    fun initialize(context: Context) = use(
        VideoSourceChoiceStore(context.applicationContext.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE))
    )

    fun use(choices: VideoSourceChoiceStore?) {
        store = choices
        unavailableSince.clear()
        dropped = RecentKeys(MAX_DROPPED)
    }

    fun chosenVideoId(track: Track): String? = chosenKey(track)?.let { store?.get(it) }?.videoId

    fun standIn(track: Track): Track = track.copy(source = STAND_IN_SOURCE)

    fun savedVideoId(track: Track): String =
        keysOf(track).firstNotNullOfOrNull { store?.get(it)?.videoId } ?: PlaybackSourceIdentity.catalogVideoId(track)

    fun hasChanged(track: Track): Boolean =
        !track.source.equals("Offline", ignoreCase = true) && store?.let { choices -> keysOf(track).any { choices.get(it) != null } } == true

    fun outdates(track: Track, savedAtMs: Long): Boolean {
        val choices = store ?: return false
        chosenKey(track)?.let { key -> return savedAtMs <= (choices.chosenAt(key) ?: 0L) }
        return keysOf(track).any { key ->
            val official = choices.get(key)?.takeIf { isOfficial(track, key, it.videoId) } ?: return@any false
            savedAtMs in official.firstChosenAt..(choices.chosenAt(key) ?: 0L)
        }
    }

    @Synchronized
    fun choose(track: Track, videoId: String) {
        val choices = store ?: return
        val keys = keysOf(track)
        val picksOfficial = videoId == PlaybackSourceIdentity.catalogVideoId(track)
        unavailableSince.remove(videoId)
        keys.forEach { key ->
            val previous = choices.get(key)
            if (previous != null) dropped += previous.videoId
            if (picksOfficial && previous == null) return@forEach
            val firstChosenAt = previous?.firstChosenAt?.takeIf { it > 0L } ?: choices.chosenAt(key) ?: 0L
            choices.put(key, VideoSourceChoice(if (picksOfficial && youtubeId.matches(key)) key else videoId, "", firstChosenAt))
        }
    }

    @Synchronized
    fun noteDownloaded(track: Track, downloaded: Track) {
        val servedId = downloaded.playbackManifest?.sourceVideoId ?: return
        val savedId = savedVideoId(track)
        val isOfficial = savedId == PlaybackSourceIdentity.catalogVideoId(track)
        if (servedId == savedId || isOfficial && servedId !in dropped) return
        val missingSince = unavailableSince[savedId]
        choose(track, savedId)
        if (missingSince != null) unavailableSince[savedId] = missingSince
    }

    fun markUnavailable(videoId: String): Long {
        unavailableSince.keys.removeIf(::isAvailable)
        return System.currentTimeMillis().also { unavailableSince[videoId] = it }
    }

    fun setAsideUnplayable(track: Track): Boolean {
        val servedId = track.playbackManifest?.sourceVideoId ?: chosenVideoId(track)
        if (servedId == null || servedId == PlaybackSourceIdentity.catalogVideoId(track) || servedId != savedVideoId(track)) return false
        markUnavailable(servedId)
        return true
    }

    suspend fun withoutChosen(videoId: String, resolveOfficial: suspend () -> Track): Track {
        val missingSince = markUnavailable(videoId)
        return try {
            resolveOfficial()
        } catch (error: Throwable) {
            unavailableSince.remove(videoId, missingSince)
            throw error
        }
    }

    suspend fun resolvingOfficial(track: Track, resolve: suspend () -> Track): Track = try {
        resolve()
    } catch (error: Throwable) {
        if (error !is CancellationException && error !is DownloadQualityUnavailableException) unavailableSince.remove(savedVideoId(track))
        throw error
    }

    fun allowsStream(track: Track): Boolean {
        val servedId = track.playbackManifest?.sourceVideoId.orEmpty()
        val chosen = chosenVideoId(track)
        return when {
            chosen != null -> servedId == chosen && track.playbackManifest?.alternativeSource == null
            servedId.isEmpty() -> !hasChanged(track)
            servedId == PlaybackSourceIdentity.catalogVideoId(track) -> true
            else -> servedId !in dropped && isAvailable(servedId) && !predatesChoice(track, track.playbackManifest?.resolvedAtMs ?: 0L)
        }
    }

    private fun predatesChoice(track: Track, resolvedAtMs: Long): Boolean =
        keysOf(track).any { key -> store?.chosenAt(key)?.let { resolvedAtMs <= it } == true }

    private fun chosenKey(track: Track): String? {
        val choices = store ?: return null
        if (track.source == STAND_IN_SOURCE || track.source.equals("Offline", ignoreCase = true)) return null
        if (PlaybackSourceIdentity.playsSelectedVideo(track)) return null
        return keysOf(track).firstOrNull { key -> choices.get(key)?.let { !isOfficial(track, key, it.videoId) && isAvailable(it.videoId) } == true }
    }

    private fun isOfficial(track: Track, key: String, videoId: String): Boolean =
        videoId == key || videoId == PlaybackSourceIdentity.catalogVideoId(track)

    private fun keysOf(track: Track): List<String> =
        listOf(PlaybackSourceIdentity.catalogVideoId(track), track.id.trim())
            .filter { youtubeId.matches(it) || it.startsWith("spotify:") }
            .distinct()

    private fun isAvailable(videoId: String): Boolean =
        unavailableSince[videoId]?.let { System.currentTimeMillis() - it >= UNAVAILABLE_MS } ?: true
}
