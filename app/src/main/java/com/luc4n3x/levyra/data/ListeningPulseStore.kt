package com.luc4n3x.levyra.data

import android.content.Context
import androidx.room.withTransaction
import com.luc4n3x.levyra.data.local.ARTIST_ID_SEPARATOR
import com.luc4n3x.levyra.data.local.LevyraDatabase
import com.luc4n3x.levyra.data.local.ListenEventEntity
import com.luc4n3x.levyra.data.local.toListenEvent
import com.luc4n3x.levyra.data.local.toListenEventEntity
import com.luc4n3x.levyra.data.local.toTrack
import com.luc4n3x.levyra.data.locallibrary.localMediaIdentityKey
import com.luc4n3x.levyra.domain.LifetimeArtist
import com.luc4n3x.levyra.domain.LifetimeListening
import com.luc4n3x.levyra.domain.ListenEvent
import com.luc4n3x.levyra.domain.ListenIdentity
import com.luc4n3x.levyra.domain.ListenPlayPolicy
import com.luc4n3x.levyra.domain.normalizeListeningGenre
import com.luc4n3x.levyra.domain.canonicalArtistBrowseIds
import com.luc4n3x.levyra.domain.primaryArtistCredit
import com.luc4n3x.levyra.domain.PulseTrack
import com.luc4n3x.levyra.domain.PersonalizedArtistCandidate
import com.luc4n3x.levyra.domain.SmartPlaylistListen
import com.luc4n3x.levyra.domain.rankPersonalizedArtistCandidates
import com.luc4n3x.levyra.domain.rankMostPlayedTracks
import com.luc4n3x.levyra.domain.Track
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withContext
import timber.log.Timber
import java.util.concurrent.TimeUnit

class ListeningPulseStore(
    context: Context,
    private val database: LevyraDatabase = LevyraDatabase.get(context.applicationContext)
) : com.luc4n3x.levyra.data.recap.ListeningPulseDataSource {
    private val dao = database.listenEventsDao()
    private val lifetimeDao = database.listenLifetimeDao()
    private val preferences = LevyraPreferences(context.applicationContext)
    private val writeLock = Mutex()

    suspend fun record(track: Track, listenedMs: Long, completed: Boolean, startedAt: Long) {
        if (!ListenPlayPolicy.isRecordableEvent(listenedMs) || track.title.isBlank()) return
        val cappedMs = if (track.durationMs > 0L) listenedMs.coerceAtMost(track.durationMs * MAX_LOOPS) else listenedMs
        withContext(Dispatchers.IO) {
            writeLock.withLock {
                try {
                    val cleanTrack = track.copy(streamUrl = "", videoStreamUrl = "")
                    database.withTransaction {
                        applySessionSnapshot(cleanTrack, cappedMs, completed, startedAt)
                    }
                    pruneIfDue(System.currentTimeMillis())
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (error: Exception) {
                    Timber.w(error, "Listen event write failed")
                }
            }
        }
    }

    private suspend fun applySessionSnapshot(
        track: Track,
        listenedMs: Long,
        completed: Boolean,
        startedAt: Long
    ) {
        val existing = dao.findSession(track.id, startedAt)
        val previousMs = existing?.listenedMs ?: 0L
        val previousCompleted = existing?.completed == true
        val durationMs = existing?.durationMs?.takeIf { it > 0L } ?: track.durationMs
        val newMs = maxOf(previousMs, listenedMs)
        val newCompleted = previousCompleted || completed
        val existingArtistIds = canonicalArtistBrowseIds(
            existing?.artistBrowseIds.orEmpty().split(ARTIST_ID_SEPARATOR)
        )
        val currentArtistIdentity = lifetimeArtistIdentity(
            artist = track.artist,
            rawBrowseIds = existingArtistIds + track.artistBrowseIds,
            preferredPrimaryId = existingArtistIds.firstOrNull().orEmpty()
        )
        val resolvedGenre = normalizeListeningGenre(track.genre)
            .ifBlank { existing?.genre.orEmpty() }
            .ifBlank { dao.latestGenre(track.id).orEmpty() }
            .ifBlank { localLibraryGenre(track) }
        val persistedTrack = track.copy(
            artistBrowseIds = currentArtistIdentity.browseIds,
            genre = resolvedGenre
        )

        if (existing == null) {
            dao.insert(persistedTrack.toListenEventEntity(newMs, newCompleted, startedAt))
        } else {
            dao.updateSession(
                trackId = track.id,
                startedAt = startedAt,
                listenedMs = newMs,
                completed = if (newCompleted) 1 else 0,
                artistBrowseIds = currentArtistIdentity.browseIds.joinToString(ARTIST_ID_SEPARATOR),
                genre = resolvedGenre
            )
            val previousArtistIdentity = lifetimeArtistIdentity(
                artist = existing.artist,
                rawBrowseIds = existingArtistIds
            )
            reconcileLifetimeArtistIdentity(previousArtistIdentity, currentArtistIdentity)
        }
        fillOlderPlays(track.id, existing?.genre.orEmpty(), resolvedGenre)

        val previousCounted = existing != null &&
            ListenPlayPolicy.isCountedPlay(previousMs, durationMs, previousCompleted)
        val newCounted = ListenPlayPolicy.isCountedPlay(newMs, durationMs, newCompleted)
        addLifetimeDelta(
            trackId = track.id,
            title = track.title,
            artist = track.artist,
            artistBrowseIds = currentArtistIdentity.browseIds,
            listenedMsDelta = newMs - previousMs,
            playDelta = if (!previousCounted && newCounted) 1 else 0,
            completionDelta = if (!previousCompleted && newCompleted) 1 else 0,
            eventDelta = if (existing == null) 1 else 0,
            playedAt = startedAt
        )
    }

    private suspend fun fillOlderPlays(trackId: String, savedGenre: String, resolvedGenre: String) {
        if (savedGenre.isEmpty() && resolvedGenre.isNotEmpty()) dao.fillMissingGenre(trackId, resolvedGenre)
    }

    private suspend fun addLifetimeDelta(
        trackId: String,
        title: String,
        artist: String,
        artistBrowseIds: List<String>,
        listenedMsDelta: Long,
        playDelta: Int,
        completionDelta: Int,
        eventDelta: Int,
        playedAt: Long
    ) {
        if (listenedMsDelta == 0L && playDelta == 0 && completionDelta == 0 && eventDelta == 0) return
        lifetimeDao.addTrackDelta(
            trackKey = ListenIdentity.trackKey(trackId, title, artist),
            trackId = trackId.trim(),
            title = title.trim(),
            artist = artist.trim(),
            listenedMs = listenedMsDelta,
            countedPlays = playDelta,
            completedCount = completionDelta,
            eventCount = eventDelta,
            playedAt = playedAt
        )
        val identity = lifetimeArtistIdentity(artist, artistBrowseIds)
        if (identity.key.isNotEmpty()) {
            lifetimeDao.addArtistDelta(
                artistKey = identity.key,
                name = identity.name,
                listenedMs = listenedMsDelta,
                countedPlays = playDelta,
                completedCount = completionDelta,
                eventCount = eventDelta,
                playedAt = playedAt
            )
        }
    }

    private suspend fun reconcileLifetimeArtistIdentity(
        previous: LifetimeArtistIdentity,
        current: LifetimeArtistIdentity
    ) {
        if (previous.key.isBlank() || current.key.isBlank() || previous.key == current.key) return
        val old = lifetimeDao.artistByKey(previous.key) ?: return

        lifetimeDao.addArtistDelta(
            artistKey = current.key,
            name = current.name,
            listenedMs = old.listenedMs,
            countedPlays = old.countedPlays,
            completedCount = old.completedCount,
            eventCount = old.eventCount,
            playedAt = old.firstPlayedAt
        )
        if (old.lastPlayedAt > old.firstPlayedAt) {
            lifetimeDao.addArtistDelta(
                artistKey = current.key,
                name = current.name,
                listenedMs = 0L,
                countedPlays = 0,
                completedCount = 0,
                eventCount = 0,
                playedAt = old.lastPlayedAt
            )
        }
        lifetimeDao.deleteArtistByKey(previous.key)
    }

    suspend fun ensureLifetimeBackfill(): Boolean = withContext(Dispatchers.IO) {
        writeLock.withLock {
            if (preferences.listeningLifetimeBackfillVersion() >= LIFETIME_BACKFILL_VERSION) {
                return@withLock false
            }
            try {
                database.withTransaction {
                    lifetimeDao.clearTracks()
                    lifetimeDao.clearArtists()
                    executeLifetimeBackfillPaging(
                        pageSize = BACKFILL_PAGE_SIZE,
                        fetchPage = { afterId, limit -> dao.pageAfter(afterId, limit) },
                        getId = { it.id },
                        processEvent = { entity -> backfillEvent(entity) }
                    )
                }
                preferences.setListeningLifetimeBackfillVersion(LIFETIME_BACKFILL_VERSION)
                true
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                Timber.w(error, "Lifetime listening backfill failed")
                false
            }
        }
    }

    private suspend fun backfillEvent(entity: ListenEventEntity) {
        if (!ListenPlayPolicy.isRecordableEvent(entity.listenedMs)) return
        val counted = ListenPlayPolicy.isCountedPlay(entity.listenedMs, entity.durationMs, entity.completed)
        addLifetimeDelta(
            trackId = entity.trackId,
            title = entity.title,
            artist = entity.artist,
            artistBrowseIds = canonicalArtistBrowseIds(entity.artistBrowseIds.split(ARTIST_ID_SEPARATOR)),
            listenedMsDelta = entity.listenedMs,
            playDelta = if (counted) 1 else 0,
            completionDelta = if (entity.completed) 1 else 0,
            eventDelta = 1,
            playedAt = entity.startedAt
        )
    }

    suspend fun lastPlayedByKey(trackKeys: List<String>): Map<String, Long> = withContext(Dispatchers.IO) {
        val keys = trackKeys.filter(String::isNotEmpty).distinct()
        if (keys.isEmpty()) return@withContext emptyMap()
        try {
            keys.chunked(LAST_PLAYED_QUERY_CHUNK)
                .flatMap { chunk -> lifetimeDao.lastPlayedFor(chunk) }
                .associate { it.trackKey to it.lastPlayedAt }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            Timber.w(error, "Last played lookup failed")
            emptyMap()
        }
    }

    override suspend fun firstPlayedByKey(trackKeys: List<String>): Map<String, Long> = withContext(Dispatchers.IO) {
        val keys = trackKeys.filter(String::isNotEmpty).distinct()
        if (keys.isEmpty()) return@withContext emptyMap()
        try {
            keys.chunked(LAST_PLAYED_QUERY_CHUNK)
                .flatMap { chunk -> lifetimeDao.firstPlayedFor(chunk) }
                .associate { it.trackKey to it.firstPlayedAt }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            Timber.w(error, "First played lookup failed")
            emptyMap()
        }
    }

    override suspend fun lifetime(): LifetimeListening = withContext(Dispatchers.IO) {
        try {
            val totals = lifetimeDao.trackTotals()
            LifetimeListening(
                totalListenMs = totals.listenedMs,
                countedPlays = totals.countedPlays,
                completedCount = totals.completedCount,
                eventCount = totals.eventCount,
                distinctTracks = totals.distinctTracks,
                distinctArtists = lifetimeDao.artistCount(),
                firstPlayedAt = totals.firstPlayedAt,
                lastPlayedAt = totals.lastPlayedAt,
                tracks = lifetimeDao.topTracks(LIFETIME_TOP_LIMIT).map { entity ->
                    PulseTrack(
                        trackId = entity.trackId,
                        title = entity.title,
                        artist = entity.artist,
                        plays = entity.countedPlays,
                        listenedMs = entity.listenedMs
                    )
                },
                artists = lifetimeDao.topArtists(LIFETIME_TOP_LIMIT).map { entity ->
                    LifetimeArtist(
                        name = entity.name,
                        countedPlays = entity.countedPlays,
                        listenedMs = entity.listenedMs
                    )
                }
            )
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            Timber.w(error, "Lifetime listening load failed")
            LifetimeListening()
        }
    }

    private suspend fun pruneIfDue(now: Long) {
        val lastPrune = preferences.listeningPulseLastPruneMs()
        if (now - lastPrune >= PRUNE_INTERVAL_MS) {
            dao.prune(now - RETENTION_MS)
            preferences.setListeningPulseLastPruneMs(now)
        }
    }

    fun recordSync(track: Track, listenedMs: Long, completed: Boolean, startedAt: Long) {
        runCatching {
            runBlocking {
                withTimeout(RECORD_SYNC_TIMEOUT_MS) {
                    record(track, listenedMs, completed, startedAt)
                }
            }
        }.onFailure { Timber.w(it, "Timed out while flushing listen event") }
    }

    override suspend fun eventsWindow(days: Int): List<ListenEvent> = withContext(Dispatchers.IO) {
        val since = System.currentTimeMillis() - TimeUnit.DAYS.toMillis(days.toLong())
        runCatching { dao.since(since).map { it.toListenEvent() } }
            .onFailure { Timber.w(it, "Listen events load failed") }
            .getOrDefault(emptyList())
    }

    suspend fun personalizedArtists(
        days: Int = PERSONALIZED_ARTIST_DAYS,
        limit: Int = PERSONALIZED_ARTIST_LIMIT
    ): List<PersonalizedArtistCandidate> = withContext(Dispatchers.IO) {
        val since = System.currentTimeMillis() - TimeUnit.DAYS.toMillis(days.coerceAtLeast(1).toLong())
        runCatching {
            rankPersonalizedArtistCandidates(
                events = dao.since(since).map { it.toListenEvent() },
                limit = limit.coerceIn(1, 32)
            )
        }
            .onFailure { Timber.w(it, "Personalized artists load failed") }
            .getOrDefault(emptyList())
    }

    suspend fun recentTracks(limit: Int = RECENT_LIMIT): List<Track> = withContext(Dispatchers.IO) {
        runCatching {
            dao.latest(limit * OVERSCAN)
                .map { it.toTrack() }
                .distinctBy { it.id.ifBlank { "${it.title.lowercase()}|${it.artist.lowercase()}" } }
                .take(limit)
        }
            .onFailure { Timber.w(it, "Recent listens load failed") }
            .getOrDefault(emptyList())
    }

    suspend fun mostPlayedTracks(
        days: Int = MOST_PLAYED_DAYS,
        limit: Int = RECENT_LIMIT
    ): List<Track> = withContext(Dispatchers.IO) {
        val since = System.currentTimeMillis() - TimeUnit.DAYS.toMillis(days.coerceAtLeast(1).toLong())
        try {
            rankMostPlayedTracks(
                listens = dao.since(since).map { event ->
                    SmartPlaylistListen(
                        track = event.toTrack(),
                        listenedMs = event.listenedMs,
                        startedAt = event.startedAt
                    )
                },
                limit = limit
            )
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            Timber.w(error, "Most-played smart playlist load failed")
            emptyList()
        }
    }

    private suspend fun localLibraryGenre(track: Track): String {
        val identityKey = localMediaIdentityKey(track) ?: return ""
        return normalizeListeningGenre(database.localMediaDao().byIdentityKey(identityKey)?.genre.orEmpty())
    }

    suspend fun hasGenre(trackId: String): Boolean = withContext(Dispatchers.IO) {
        !dao.latestGenre(trackId).isNullOrBlank()
    }

    suspend fun fillMissingGenres(tracks: Collection<Track>) {
        val updates = LinkedHashMap<String, String>()
        for (track in tracks) {
            val id = track.id.trim()
            if (id.isEmpty() || id in updates) continue
            val genre = normalizeListeningGenre(track.genre)
            if (genre.isNotEmpty()) updates[id] = genre
        }
        if (updates.isEmpty()) return
        withContext(Dispatchers.IO) {
            writeLock.withLock {
                try {
                    database.withTransaction {
                        updates.forEach { (trackId, genre) ->
                            dao.fillMissingGenre(trackId, genre)
                        }
                    }
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (error: Exception) {
                    Timber.w(error, "Listen event genre backfill failed")
                }
            }
        }
    }

    suspend fun clear() = withContext(Dispatchers.IO) {
        try {
            database.withTransaction {
                dao.clear()
                lifetimeDao.clearTracks()
                lifetimeDao.clearArtists()
            }
            preferences.setListeningLifetimeBackfillVersion(LIFETIME_BACKFILL_VERSION)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            Timber.w(error, "Listen events clear failed")
        }
        Unit
    }

    private companion object {
        const val RETENTION_DAYS = 1_095
        const val RECENT_LIMIT = 40
        const val MOST_PLAYED_DAYS = 30
        const val PERSONALIZED_ARTIST_DAYS = 180
        const val PERSONALIZED_ARTIST_LIMIT = 16
        const val OVERSCAN = 4
        const val MAX_LOOPS = 6L
        const val LIFETIME_BACKFILL_VERSION = 3
        const val LIFETIME_TOP_LIMIT = 8
        const val LAST_PLAYED_QUERY_CHUNK = 500
        const val BACKFILL_PAGE_SIZE = 400
        val RETENTION_MS = TimeUnit.DAYS.toMillis(RETENTION_DAYS.toLong())
        val PRUNE_INTERVAL_MS = TimeUnit.HOURS.toMillis(24L)
        val RECORD_SYNC_TIMEOUT_MS = TimeUnit.SECONDS.toMillis(2L)
    }
}

internal data class LifetimeArtistIdentity(
    val key: String,
    val name: String,
    val browseIds: List<String>
)

internal fun lifetimeArtistIdentity(
    artist: String,
    rawBrowseIds: Iterable<String>,
    preferredPrimaryId: String = ""
): LifetimeArtistIdentity {
    val normalized = canonicalArtistBrowseIds(rawBrowseIds)
    val preferred = preferredPrimaryId.trim()
    val browseIds = buildList {
        if (preferred.isNotBlank()) add(preferred)
        normalized.forEach { id ->
            if (none { it == id }) add(id)
        }
    }
    val name = primaryArtistCredit(artist, browseIds).ifBlank { artist.trim() }
    val primaryBrowseId = browseIds.firstOrNull().orEmpty()
    val key = if (primaryBrowseId.isNotBlank()) {
        "id:${primaryBrowseId.lowercase(java.util.Locale.ROOT)}"
    } else {
        ListenIdentity.artistKey(name)
    }
    return LifetimeArtistIdentity(key = key, name = name, browseIds = browseIds)
}

internal suspend fun <T> executeLifetimeBackfillPaging(
    pageSize: Int,
    fetchPage: suspend (afterId: Long, pageSize: Int) -> List<T>,
    getId: (T) -> Long,
    processEvent: suspend (T) -> Unit
): Int {
    var afterId = 0L
    var totalProcessed = 0
    while (true) {
        val page = fetchPage(afterId, pageSize)
        if (page.isEmpty()) break
        for (item in page) {
            processEvent(item)
        }
        afterId = getId(page.last())
        totalProcessed += page.size
        if (page.size < pageSize) break
    }
    return totalProcessed
}
