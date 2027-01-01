package com.luc4n3x.levyra.data.locallibrary

import android.content.Context
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.SystemClock
import androidx.core.content.ContextCompat
import androidx.room.InvalidationTracker
import com.luc4n3x.levyra.data.AudioVersionChoices
import com.luc4n3x.levyra.data.LevyraPreferences
import com.luc4n3x.levyra.data.PlaybackSourceIdentity
import com.luc4n3x.levyra.data.collections.isPersonalCollectionTrack
import com.luc4n3x.levyra.data.hqaudio.RetiredAudioProviders
import com.luc4n3x.levyra.data.local.LevyraDatabase
import com.luc4n3x.levyra.data.runCatchingPreservingCancellation
import com.luc4n3x.levyra.domain.AudioQualityTier
import com.luc4n3x.levyra.domain.LevyraAudioQuality
import com.luc4n3x.levyra.domain.PlaybackStreamKind
import com.luc4n3x.levyra.domain.Track
import com.luc4n3x.levyra.domain.audioQualityTier
import com.luc4n3x.levyra.domain.expectedStreamTier
import com.luc4n3x.levyra.domain.savedCopyTier
import com.luc4n3x.levyra.feature.radio.isLiveRadio
import com.luc4n3x.levyra.player.PlaybackService
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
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
    private val decisions = ConcurrentHashMap<String, Map<String, Long>>()
    private val unreadableUris: MutableSet<String> = ConcurrentHashMap.newKeySet()
    private val failedStreams = RecentStreamFailures(SystemClock::elapsedRealtime)
    private val requestedIds = ConcurrentHashMap<String, String>()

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

    fun prefersOnline(): Boolean = preferences.preferOnlineAudio()

    fun prefersHighestQuality(): Boolean = preferences.highestQualityAudio()

    fun streamMayReplaceCopy(): Boolean = prefersOnline() || prefersHighestQuality()

    fun streamMayReplaceCopy(track: Track): Boolean = streamMayReplaceCopy() || AudioVersionChoices.hasChanged(track)

    fun forgetStreamFailure(track: Track) = failedStreams.forget(track.id)

    fun setPrefersHighestQuality(value: Boolean) {
        preferences.setHighestQualityAudio(value)
        PlaybackService.clearPreparedQueueNext()
    }

    fun setPrefersOnline(value: Boolean) {
        preferences.setPreferOnlineAudio(value)
        PlaybackService.clearPreparedQueueNext()
    }

    suspend fun streamedIdentity(track: Track): Track = if (streamsFirst(track)) onlineIdentity(track) else track

    private fun onlineIdentity(track: Track): Track =
        if (track.isDownloadedOnlineTrack()) track.copy(streamUrl = "", source = STREAMED_SOURCE)
        else track.withoutPreferredLocalStream()

    suspend fun streamOrCopy(track: Track, isVideoMode: Boolean = false, resolve: suspend () -> Track): Track {
        if (isVideoMode || isCasting()) return resolve()
        if (!streamsFirst(track) && !AudioVersionChoices.hasChanged(track)) return resolve()
        val copy = copyOf(track.withoutPreferredLocalStream(), includeOutdated = true) ?: return resolve()
        streamWithin(STREAM_WAIT_MS, resolve)?.let { return acceptStream(track, it) }
        failedStreams.note(track.id)
        return copy
    }

    suspend fun acceptStream(track: Track, streamed: Track): Track {
        betterCopy(track, streamed)?.let { return it }
        rememberRequested(track, streamed)
        return streamed
    }

    private suspend fun betterCopy(track: Track, streamed: Track): Track? {
        if (!prefersHighestQuality() || isCasting()) return null
        val streamTier = streamed.streamTier() ?: return null
        val requested = track.withoutPreferredLocalStream()
        val timed = if (requested.durationMs > 0L) requested else requested.copy(durationMs = streamed.durationMs)
        return copyOf(timed)?.takeIf { copyTier(it) >= streamTier }
    }

    private fun rememberRequested(requested: Track, streamed: Track) {
        if (!streamMayReplaceCopy(requested) || requested.id == streamed.id) return
        if (requestedIds.size >= MAX_DECISIONS) requestedIds.clear()
        requestedIds[streamed.id] = requested.id
    }

    suspend fun fallsBackToCopy(track: Track): Boolean {
        if (!streamMayReplaceCopy(track) || isCasting()) return false
        failedStreams.note(track.id)
        return playableMatch(track) != null
    }

    private suspend fun streamsFirst(track: Track): Boolean =
        !LocalModePolicy.isEnabled() && track.id !in failedStreams && hasInternetCapableNetwork() &&
            if (prefersHighestQuality()) !copyMatchesExpectedStream(track) else prefersOnline()

    private suspend fun copyMatchesExpectedStream(track: Track): Boolean {
        val copy = copyOf(onlineIdentity(track)) ?: return false
        val dataSaver = preferences.audioQuality() == LevyraAudioQuality.LOW
        return copyTier(copy) >= expectedStreamTier(dataSaver, preferences.highQualityAudioMode())
    }

    private suspend fun copyTier(copy: Track): AudioQualityTier = withContext(Dispatchers.IO) {
        val mimeType = runCatching { appContext.contentResolver.getType(Uri.parse(copy.streamUrl)) }.getOrNull()
        val format = mimeType ?: copy.streamUrl.substringAfterLast('.')
        savedCopyTier(format, sizeOf(copy.streamUrl) ?: 0L, copy.durationMs)
    }

    private fun isCasting(): Boolean = PlaybackService.remotePlaybackStateFlow.value.connected

    private fun hasInternetCapableNetwork(): Boolean {
        val connectivity = appContext.getSystemService(ConnectivityManager::class.java) ?: return false
        return connectivity.getNetworkCapabilities(connectivity.activeNetwork)
            ?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true
    }

    fun hasPermission(): Boolean =
        ContextCompat.checkSelfPermission(appContext, LocalMediaStoreScanner.requiredPermission()) ==
            PackageManager.PERMISSION_GRANTED

    suspend fun playableMatch(track: Track, isVideoMode: Boolean = false): Track? {
        if (isVideoMode || isCasting()) return null
        val online = track.withoutPreferredLocalStream()
        return if (streamsFirst(online)) null else copyOf(online)
    }

    fun copyIsOutdated(track: Track, savedAtMs: Long): Boolean =
        AudioVersionChoices.outdates(track, savedAtMs) && !LocalModePolicy.isEnabled() &&
            track.id !in failedStreams && hasInternetCapableNetwork()

    private suspend fun copyOf(online: Track, includeOutdated: Boolean = false): Track? {
        if (!eligibleForPreferredLocalAudio(online)) return null
        return withContext(Dispatchers.IO) {
            val downloaded = downloadedCopy(online, includeOutdated = includeOutdated) ?: requestedCopy(online, includeOutdated)
            if (downloaded != null && !prefersHighestQuality()) return@withContext downloaded
            if (!includeOutdated && copyIsOutdated(online, savedAtMs = 0L)) return@withContext downloaded
            val library = runCatchingPreservingCancellation { localTrackFor(online, includeOutdated) }
                .onFailure { Timber.w(it, "Preferred local audio lookup failed") }
                .getOrNull()
            listOfNotNull(downloaded, library).maxByOrNull { copyTier(it) }
        }
    }

    suspend fun isOnDevice(track: Track): Boolean = withContext(Dispatchers.IO) {
        val stored = track.withoutPreferredLocalStream()
        (!isRejectedPreferredLocalStream(stored.streamUrl) && openable(stored.streamUrl)) ||
            downloadedCopy(stored) != null ||
            playableMatch(stored) != null
    }

    private suspend fun warmUp() {
        if (!hasPermission()) return
        observeLibraryChanges()
        refreshLibraryOnce()
        runCatchingPreservingCancellation { currentIndex() }
            .onFailure { Timber.w(it, "Preferred local audio index unavailable") }
    }

    private suspend fun requestedCopy(track: Track, includeOutdated: Boolean): Track? =
        requestedIds[track.id]?.let { downloadedCopy(track, downloadId = it, includeOutdated = includeOutdated) }

    private suspend fun downloadedCopy(track: Track, downloadId: String = track.id, includeOutdated: Boolean = false): Track? {
        if (downloadId.isBlank()) return null
        val download = runCatchingPreservingCancellation { database.downloadedTracksDao().byTrackId(downloadId) }
            .onFailure { Timber.w(it, "Download lookup failed") }
            .getOrNull() ?: return null
        val uri = download.uri.trim()
        if (uri.isEmpty() || uri in rejectedLocalStreams || !openable(uri)) return null
        if (!includeOutdated && copyIsOutdated(track, download.savedAt)) return null
        return track.copy(durationMs = track.durationMs.takeIf { it > 0L } ?: download.durationMs)
            .withPreferredLocalStream(uri)
    }

    private suspend fun localTrackFor(track: Track, includeOutdated: Boolean): Track? {
        if (!enabled() || !hasPermission()) return null
        observeLibraryChanges()
        refreshLibraryOnce()
        val key = decisionKey(track)
        val addedAtByUri = decisions[key] ?: run {
            val observed = generation.get()
            val found = currentIndex().find(track).associate { it.contentUri to it.dateAddedMs }
            if (decisions.size >= MAX_DECISIONS) decisions.clear()
            if (observed == generation.get()) decisions[key] = found
            found
        }
        val playable = addedAtByUri.entries.firstOrNull { (uri, addedAtMs) ->
            uri !in rejectedLocalStreams && uri !in unreadableUris &&
                (includeOutdated || !copyIsOutdated(track, addedAtMs)) && readable(uri)
        }?.key ?: return null
        return track.withPreferredLocalStream(playable)
    }

    private fun openable(uri: String): Boolean = sizeOf(uri).let { it != null && it != 0L }

    private fun sizeOf(uri: String): Long? = runCatching {
        appContext.contentResolver.openFileDescriptor(Uri.parse(uri), "r")?.use { it.statSize }
    }.getOrNull()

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
        private const val STREAM_WAIT_MS = 12_000L
        private const val STREAMED_SOURCE = "YouTube Music"

        @Volatile
        private var instance: PreferredLocalAudio? = null

        fun get(context: Context): PreferredLocalAudio = instance ?: synchronized(this) {
            instance ?: PreferredLocalAudio(context.applicationContext).also { instance = it }
        }
    }
}

internal class RecentStreamFailures(private val elapsedMs: () -> Long) {
    private val failedAt = ConcurrentHashMap<String, Long>()

    fun note(trackId: String) {
        failedAt.values.removeIf(::expired)
        failedAt[trackId] = elapsedMs()
    }

    fun forget(trackId: String) {
        failedAt.remove(trackId)
    }

    operator fun contains(trackId: String): Boolean = failedAt[trackId]?.let { !expired(it) } ?: false

    private fun expired(at: Long): Boolean = elapsedMs() - at >= STREAM_FAILURE_WINDOW_MS
}

internal suspend fun streamWithin(waitMs: Long, resolve: suspend () -> Track): Track? {
    val pending = CoroutineScope(currentCoroutineContext().minusKey(Job)).async { resolve() }
    return try {
        withTimeoutOrNull(waitMs) { pending.await() }
    } catch (error: Throwable) {
        currentCoroutineContext().ensureActive()
        if (error is CancellationException && error !is TimeoutCancellationException) throw error
        Timber.w(error, "Stream unavailable; using the saved copy")
        null
    } finally {
        pending.cancel()
    }
}

internal fun Track.streamTier(): AudioQualityTier? = playbackManifest?.streams
    ?.firstOrNull { it.selected && it.url == streamUrl && it.kind == PlaybackStreamKind.AUDIO }
    ?.let { stream ->
        val bitsPerSecond = stream.averageBitrate.takeIf { it > 0 } ?: stream.bitrate
        audioQualityTier("${stream.mimeType} ${stream.codec}", bitsPerSecond / 1_000L)
    }

internal fun Track.isDownloadedOnlineTrack(): Boolean =
    source.equals(OFFLINE_SOURCE, ignoreCase = true) && videoUrl.isNotBlank()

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
    if (
        isPreferredLocalSubstitute() || isRestoredLosslessManifest() || hasExpiredAlternativeStream() ||
        !AudioVersionChoices.allowsStream(this)
    ) {
        copy(streamUrl = "", videoStreamUrl = "")
    } else {
        this
    }

internal fun Track.sponsorVideoId(): String =
    if (playsAlternativeAudio()) "" else PlaybackSourceIdentity.sourceVideoId(this)

private fun Track.playsAlternativeAudio(): Boolean =
    playbackManifest?.let { it.isAlternativeSource && it.selectedAudioUrl == streamUrl } == true

private fun Track.hasExpiredAlternativeStream(): Boolean =
    playsAlternativeAudio() && playbackManifest?.isFresh() == false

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
internal const val STREAM_FAILURE_WINDOW_MS = 300_000L
private const val OFFLINE_SOURCE = "Offline"
private const val SPOTIFY_SAMPLES_SOURCE = "Spotify Samples"
