package com.luc4n3x.levyra.data.locallibrary

import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import androidx.core.content.ContextCompat
import androidx.room.InvalidationTracker
import com.luc4n3x.levyra.data.LevyraPreferences
import com.luc4n3x.levyra.data.collections.isPersonalCollectionTrack
import com.luc4n3x.levyra.data.hqaudio.RetiredAudioProviders
import com.luc4n3x.levyra.data.local.LevyraDatabase
import com.luc4n3x.levyra.data.runCatchingPreservingCancellation
import com.luc4n3x.levyra.domain.Track
import com.luc4n3x.levyra.feature.radio.isLiveRadio
import com.luc4n3x.levyra.player.PlaybackService
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import timber.log.Timber

class PreferredLocalAudio private constructor(context: Context) {
    private val appContext = context.applicationContext
    private val database = LevyraDatabase.get(appContext)
    private val dao = database.localMediaDao()
    private val preferences = LevyraPreferences(appContext)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val indexMutex = Mutex()
    private val generation = AtomicLong()
    private val libraryRefreshRequested = AtomicBoolean(false)
    private val observerRegistered = AtomicBoolean(false)
    private val decisions = ConcurrentHashMap<String, List<String>>()
    private val unreadableUris: MutableSet<String> = ConcurrentHashMap.newKeySet()

    @Volatile
    private var index: LocalAudioMatchIndex? = null

    init {
        if (enabled()) scope.launch { warmUp() }
    }

    fun enabled(): Boolean = preferences.preferLocalAudio()

    fun setEnabled(value: Boolean) {
        preferences.setPreferLocalAudio(value)
        if (value) scope.launch { warmUp() } else PlaybackService.clearPreparedQueueNext()
    }

    fun playbackPriority(): com.luc4n3x.levyra.domain.PlaybackPriority = preferences.playbackPriority()

    fun setPlaybackPriority(value: com.luc4n3x.levyra.domain.PlaybackPriority) {
        preferences.setPlaybackPriority(value)
    }

    fun hasPermission(): Boolean =
        ContextCompat.checkSelfPermission(appContext, LocalMediaStoreScanner.requiredPermission()) ==
            PackageManager.PERMISSION_GRANTED

    suspend fun playableMatch(track: Track, isVideoMode: Boolean = false): Track? {
        if (isVideoMode || PlaybackService.remotePlaybackStateFlow.value.connected) return null
        val online = track.withoutPreferredLocalStream()
        if (!eligibleForPreferredLocalAudio(online)) return null
        return withContext(Dispatchers.IO) {
            runCatchingPreservingCancellation { downloadedCopy(online) ?: localTrackFor(online) }
                .onFailure { Timber.w(it, "Preferred local audio lookup failed") }
                .getOrNull()
        }
    }

    suspend fun isOnDevice(track: Track): Boolean = withContext(Dispatchers.IO) {
        val stored = track.withoutPreferredLocalStream()
        (!isRejectedPreferredLocalStream(stored.streamUrl) && openable(stored.streamUrl)) ||
            downloadedCopy(stored) != null ||
            playableMatch(stored) != null
    }

    /** Quality label ("Auto", "High", "Low", ...) stored with this track's download, if any. */
    suspend fun downloadedQualityKey(track: Track): String? = withContext(Dispatchers.IO) {
        if (track.id.isBlank()) return@withContext null
        runCatchingPreservingCancellation { database.downloadedTracksDao().byTrackId(track.id)?.downloadQuality }
            .getOrNull()?.trim()?.takeIf { it.isNotEmpty() && it != "Unknown" }
    }

    private suspend fun warmUp() {
        if (!hasPermission()) return
        observeLibraryChanges()
        refreshLibraryOnce()
        runCatchingPreservingCancellation { currentIndex() }
            .onFailure { Timber.w(it, "Preferred local audio index unavailable") }
    }

    private suspend fun downloadedCopy(track: Track): Track? {
        if (track.id.isBlank()) return null
        val uri = runCatchingPreservingCancellation { database.downloadedTracksDao().byTrackId(track.id) }
            .onFailure { Timber.w(it, "Download lookup failed") }
            .getOrNull()?.uri?.trim().orEmpty()
        if (uri.isEmpty() || uri in rejectedLocalStreams || !openable(uri)) return null
        return track.withPreferredLocalStream(uri)
    }

    private suspend fun localTrackFor(track: Track): Track? {
        if (!enabled() || !hasPermission()) return null
        observeLibraryChanges()
        refreshLibraryOnce()
        val key = decisionKey(track)
        val uris = decisions[key] ?: run {
            val observed = generation.get()
            val found = currentIndex().find(track).map { it.contentUri }
            if (decisions.size >= MAX_DECISIONS) decisions.clear()
            if (observed == generation.get()) decisions[key] = found
            found
        }
        val playable = uris.firstOrNull { it !in rejectedLocalStreams && it !in unreadableUris && readable(it) } ?: return null
        return track.withPreferredLocalStream(playable)
    }

    private fun openable(uri: String): Boolean = runCatching {
        appContext.contentResolver.openFileDescriptor(Uri.parse(uri), "r")?.use { it.statSize != 0L } ?: false
    }.getOrDefault(false)

    private fun readable(uri: String): Boolean {
        val openable = openable(uri)
        if (!openable) {
            unreadableUris += uri
            LocalLibraryRepository.get(appContext).requestScan(LocalScanMode.Quick, force = true)
        }
        return openable
    }

    private fun observeLibraryChanges() {
        if (!observerRegistered.compareAndSet(false, true)) return
        database.invalidationTracker.addObserver(
            object : InvalidationTracker.Observer(LOCAL_MEDIA_TABLE) {
                override fun onInvalidated(tables: Set<String>) {
                    generation.incrementAndGet()
                    index = null
                    decisions.clear()
                    unreadableUris.clear()
                }
            }
        )
    }

    private fun refreshLibraryOnce() {
        if (libraryRefreshRequested.compareAndSet(false, true)) {
            LocalLibraryRepository.get(appContext).requestScan(LocalScanMode.Quick)
        }
    }

    private suspend fun currentIndex(): LocalAudioMatchIndex {
        index?.let { return it }
        return indexMutex.withLock {
            index ?: run {
                val observed = generation.get()
                LocalAudioMatchIndex(dao.availableMatchRows()).also {
                    if (observed == generation.get()) index = it
                }
            }
        }
    }

    companion object {
        private const val LOCAL_MEDIA_TABLE = "local_media"
        private const val MAX_DECISIONS = 2_048

        @Volatile
        private var instance: PreferredLocalAudio? = null

        fun get(context: Context): PreferredLocalAudio = instance ?: synchronized(this) {
            instance ?: PreferredLocalAudio(context.applicationContext).also { instance = it }
        }
    }
}

private val handedOutLocalStreams = RecentKeys(MAX_TRACKED_STREAMS)
private val handedOutSubstitutions = RecentKeys(MAX_TRACKED_STREAMS)
private val rejectedLocalStreams = RecentKeys(MAX_TRACKED_STREAMS)

internal class RecentKeys(private val capacity: Int) {
    private val keys = object : LinkedHashMap<String, Unit>(capacity, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Unit>?): Boolean = size > capacity
    }

    operator fun plusAssign(key: String) = synchronized(keys) { keys[key] = Unit }

    operator fun contains(key: String): Boolean = synchronized(keys) { keys[key] != null }
}

fun rejectPreferredLocalStream(uri: String): Boolean {
    if (uri !in handedOutLocalStreams) return false
    rejectedLocalStreams += uri
    return true
}

fun isRejectedPreferredLocalStream(uri: String): Boolean =
    uri in handedOutLocalStreams && uri in rejectedLocalStreams

fun Track.isPreferredLocalSubstitute(): Boolean =
    streamUrl.isNotEmpty() &&
        !source.equals(OFFLINE_SOURCE, ignoreCase = true) &&
        substitutionKey(this) in handedOutSubstitutions

internal fun Track.withPreferredLocalStream(uri: String): Track {
    val substitute = copy(streamUrl = uri, videoStreamUrl = "", playbackManifest = null)
    handedOutLocalStreams += uri
    handedOutSubstitutions += substitutionKey(substitute)
    return substitute
}

fun Track.withoutPreferredLocalStream(): Track =
    if (isPreferredLocalSubstitute() || isRestoredLosslessManifest() || hasExpiredAlternativeStream()) {
        copy(streamUrl = "", videoStreamUrl = "")
    } else {
        this
    }

private fun Track.hasExpiredAlternativeStream(): Boolean =
    playbackManifest?.let { it.alternativeSource != null && it.selectedAudioUrl == streamUrl && !it.isFresh() } == true

private fun Track.isRestoredLosslessManifest(): Boolean =
    playbackManifest == null && RetiredAudioProviders.isTidalManifestUri(streamUrl)

private fun substitutionKey(track: Track): String =
    listOf(track.id, track.source, track.streamUrl).joinToString("\u001f")

internal fun eligibleForPreferredLocalAudio(track: Track): Boolean {
    if (track.title.isBlank() || track.source.equals(OFFLINE_SOURCE, ignoreCase = true)) return false
    if (track.source.equals(SPOTIFY_SAMPLES_SOURCE, ignoreCase = true)) return false
    if (track.isPersonalCollectionTrack() || track.isLiveRadio()) return false
    val stream = track.streamUrl.trim()
    return !stream.startsWith("content://", ignoreCase = true) && !stream.startsWith("file://", ignoreCase = true)
}

private fun decisionKey(track: Track): String =
    listOf(track.id, track.title, track.artist, track.albumArtist, track.album, track.durationMs, track.explicit)
        .joinToString("\u001f")

private const val MAX_TRACKED_STREAMS = 4_096
private const val OFFLINE_SOURCE = "Offline"
private const val SPOTIFY_SAMPLES_SOURCE = "Spotify Samples"
