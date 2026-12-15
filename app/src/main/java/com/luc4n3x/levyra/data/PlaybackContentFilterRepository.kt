package com.luc4n3x.levyra.data

import android.content.Context
import com.luc4n3x.levyra.data.local.AiTrackLabelEntity
import com.luc4n3x.levyra.data.local.BlockedTrackEntity
import com.luc4n3x.levyra.data.local.LevyraDatabase
import com.luc4n3x.levyra.domain.AiMusicClassifier
import com.luc4n3x.levyra.domain.AiMusicFilterSettings
import com.luc4n3x.levyra.domain.AiTrackLabel
import com.luc4n3x.levyra.domain.AiTrackRecord
import com.luc4n3x.levyra.domain.BlockedTrack
import com.luc4n3x.levyra.domain.ContentFilterRules
import com.luc4n3x.levyra.domain.Track
import com.luc4n3x.levyra.domain.contentTrackKeys
import com.luc4n3x.levyra.domain.disclosureIsOnAudioTrack
import com.luc4n3x.levyra.domain.primaryContentArtistId
import com.luc4n3x.levyra.domain.youtubeContentTrackKey
import com.luc4n3x.levyra.player.queue.PersistentQueueEngine
import java.util.Collections
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import timber.log.Timber

class ContentFilterState(
    val settings: AiMusicFilterSettings = AiMusicFilterSettings.Default,
    val blockedTracks: List<BlockedTrack> = emptyList(),
    val aiRecords: List<AiTrackRecord> = emptyList(),
    val loaded: Boolean = false
) {
    val classifier: AiMusicClassifier = AiMusicClassifier(aiRecords)
    val rules: ContentFilterRules = ContentFilterRules(settings, blockedTracks.map(BlockedTrack::trackKey), classifier)
    val userLabels: List<AiTrackRecord> get() = aiRecords.filter { it.label.isUserVerdict }
    val platformLabels: List<AiTrackRecord> get() = aiRecords.filterNot { it.label.isUserVerdict }
}

class PlaybackContentFilterRepository private constructor(context: Context) {
    private val appContext = context.applicationContext
    private val database by lazy { LevyraDatabase.get(appContext) }
    private val preferences by lazy { LevyraPreferences(appContext) }
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val mutex = Mutex()
    private val _state = MutableStateFlow(ContentFilterState())
    private val recordedDisclosures = Collections.synchronizedSet(LinkedHashSet<String>())
    @Volatile private var loadStarted = false

    val state: StateFlow<ContentFilterState> = _state.asStateFlow()

    fun ensureLoaded() {
        if (loadStarted) return
        synchronized(this) {
            if (loadStarted) return
            loadStarted = true
        }
        scope.launch { mutex.withLock { reload() } }
    }

    suspend fun setSettings(settings: AiMusicFilterSettings) = mutate {
        preferences.setAiMusicFilterSettings(settings)
    }

    suspend fun blockTrack(track: Track) {
        val key = contentTrackKeys(track).firstOrNull() ?: return
        mutate {
            database.blockedTracksDao().upsert(
                BlockedTrackEntity(
                    trackKey = key,
                    title = track.title.trim(),
                    artist = track.artist.trim(),
                    artworkUrl = track.thumbnailUrl.ifBlank { track.largeThumbnailUrl }.trim(),
                    blockedAt = System.currentTimeMillis()
                )
            )
        }
    }

    suspend fun unblockTrack(track: Track) = unblockKeys(contentTrackKeys(track))

    suspend fun unblockKeys(trackKeys: Collection<String>) {
        val keys = trackKeys.map(String::trim).filter(String::isNotEmpty).distinct()
        if (keys.isEmpty()) return
        mutate { database.blockedTracksDao().delete(keys) }
    }

    suspend fun setUserAiLabel(track: Track, label: AiTrackLabel) {
        val key = contentTrackKeys(track).firstOrNull() ?: return
        setUserAiLabel(
            AiTrackRecord(
                trackKey = key,
                label = label,
                primaryArtistId = primaryContentArtistId(track),
                title = track.title.trim(),
                artist = track.artist.trim()
            ),
            label
        )
    }

    suspend fun setUserAiLabel(record: AiTrackRecord, label: AiTrackLabel) {
        if (!label.isUserVerdict || record.trackKey.isBlank()) return
        mutate {
            database.aiTrackLabelsDao().upsert(
                AiTrackLabelEntity(
                    trackKey = record.trackKey,
                    label = label.storageValue,
                    primaryArtistId = record.primaryArtistId,
                    title = record.title,
                    artist = record.artist,
                    updatedAt = System.currentTimeMillis()
                )
            )
        }
    }

    suspend fun clearUserAiLabel(track: Track) {
        val keys = contentTrackKeys(track)
        val userKeys = _state.value.aiRecords.filter { it.label.isUserVerdict && it.trackKey in keys }.map { it.trackKey }
        clearAiLabels(userKeys)
    }

    suspend fun clearAiLabels(trackKeys: Collection<String>) {
        val keys = trackKeys.map(String::trim).filter(String::isNotEmpty).distinct()
        if (keys.isEmpty()) return
        synchronized(recordedDisclosures) {
            recordedDisclosures.removeAll { marker -> marker.substringBefore('|') in keys }
        }
        mutate { database.aiTrackLabelsDao().delete(keys) }
    }

    fun recordPlatformDisclosure(track: Track, sourceVideoId: String) {
        val key = youtubeContentTrackKey(sourceVideoId)
        if (key.isEmpty()) return
        val label = AiTrackLabel.platformDisclosure(disclosureIsOnAudioTrack(track, sourceVideoId))
        val marker = "$key|${label.storageValue}"
        if (!recordedDisclosures.add(marker)) return
        synchronized(recordedDisclosures) {
            while (recordedDisclosures.size > MAX_SESSION_DISCLOSURES) {
                recordedDisclosures.remove(recordedDisclosures.first())
            }
        }
        val protectedLabels = USER_LABELS + if (label == AiTrackLabel.PLATFORM_VIDEO_DISCLOSURE) {
            listOf(AiTrackLabel.PLATFORM_AUDIO_DISCLOSURE.storageValue)
        } else {
            emptyList()
        }
        val row = AiTrackLabelEntity(
            trackKey = key,
            label = label.storageValue,
            primaryArtistId = primaryContentArtistId(track),
            title = track.title.trim(),
            artist = track.artist.trim(),
            updatedAt = System.currentTimeMillis()
        )
        scope.launch {
            mutex.withLock {
                val changed = try {
                    database.aiTrackLabelsDao().upsertPlatformLabel(row, protectedLabels, PLATFORM_LABELS, MAX_PLATFORM_LABELS)
                } catch (cancelled: CancellationException) {
                    recordedDisclosures.remove(marker)
                    throw cancelled
                } catch (error: Exception) {
                    recordedDisclosures.remove(marker)
                    Timber.w(error, "AI disclosure write failed")
                    false
                }
                if (changed) reload()
            }
        }
    }

    private suspend fun mutate(block: suspend () -> Unit) = withContext(Dispatchers.IO) {
        mutex.withLock {
            try {
                block()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                Timber.w(error, "Content filter write failed")
            }
            reload()
        }
    }

    private suspend fun reload() {
        val loaded = try {
            ContentFilterState(
                settings = preferences.aiMusicFilterSettings(),
                blockedTracks = database.blockedTracksDao().all().map(BlockedTrackEntity::toDomain),
                aiRecords = database.aiTrackLabelsDao().all().mapNotNull(AiTrackLabelEntity::toDomain),
                loaded = true
            )
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            Timber.w(error, "Content filter load failed")
            if (!_state.value.loaded) loadStarted = false
            return
        }
        _state.value = loaded
        PersistentQueueEngine.get(appContext).setContentFilter(loaded.rules)
    }

    companion object {
        private const val MAX_PLATFORM_LABELS = 2_000
        private const val MAX_SESSION_DISCLOSURES = 512
        private val USER_LABELS = AiTrackLabel.entries.filter { it.isUserVerdict }.map { it.storageValue }
        private val PLATFORM_LABELS = AiTrackLabel.entries.filterNot { it.isUserVerdict }.map { it.storageValue }

        @Volatile private var instance: PlaybackContentFilterRepository? = null

        fun get(context: Context): PlaybackContentFilterRepository = (instance ?: synchronized(this) {
            instance ?: PlaybackContentFilterRepository(context).also { instance = it }
        }).also { it.ensureLoaded() }
    }
}

private fun BlockedTrackEntity.toDomain() = BlockedTrack(
    trackKey = trackKey,
    title = title,
    artist = artist,
    artworkUrl = artworkUrl,
    blockedAt = blockedAt
)

private fun AiTrackLabelEntity.toDomain(): AiTrackRecord? {
    val parsed = AiTrackLabel.fromStorage(label) ?: return null
    return AiTrackRecord(
        trackKey = trackKey,
        label = parsed,
        primaryArtistId = primaryArtistId,
        title = title,
        artist = artist,
        updatedAt = updatedAt
    )
}
