package com.luc4n3x.levyra.feature.scrobbling

import com.luc4n3x.levyra.data.local.PendingScrobbleEntity
import com.luc4n3x.levyra.data.local.PendingScrobblesDao
import com.luc4n3x.levyra.domain.Track
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import timber.log.Timber

sealed interface ScrobbleBatchResult {
    data object Accepted : ScrobbleBatchResult
    data class Rejected(val reason: String) : ScrobbleBatchResult
    data class RetryLater(val retryAfterMs: Long? = null) : ScrobbleBatchResult
    data object Unauthorized : ScrobbleBatchResult
}

interface QueuedScrobbleProvider : ScrobbleProvider {
    val maxBatchSize: Int
    val maxListenAgeMs: Long?
    fun accountKey(): String?
    suspend fun submitBatch(accountKey: String, listens: List<ScrobbleListen>): ScrobbleBatchResult

    override suspend fun scrobble(listen: ScrobbleListen) {
        accountKey()?.let { submitBatch(it, listOf(listen)) }
    }
}

enum class ScrobbleDrainOutcome { Idle, Drained, RetryLater, AuthRequired }

class OfflineScrobbleQueue(
    private val dao: PendingScrobblesDao,
    private val providers: List<QueuedScrobbleProvider>,
    private val clock: () -> Long = System::currentTimeMillis
) {
    suspend fun enqueue(provider: QueuedScrobbleProvider, track: Track, startedAtMs: Long, listenedMs: Long): Boolean {
        if (track.title.isBlank() || track.artist.isBlank()) return false
        val accountKey = provider.accountKey() ?: return false
        val inserted = dao.insert(
            PendingScrobbleEntity(
                provider = provider.id,
                accountKey = accountKey,
                trackId = track.id,
                title = track.title,
                artist = track.artist,
                album = track.album,
                durationMs = track.durationMs,
                startedAt = startedAtMs,
                listenedMs = listenedMs,
                queuedAt = clock()
            )
        )
        dao.keepNewest(provider.id, accountKey, MAX_PENDING_PER_ACCOUNT)
        return inserted != -1L
    }

    suspend fun drain(respectBackoff: Boolean): ScrobbleDrainOutcome {
        val outcomes = providers.map { drain(it, respectBackoff) }
        return when {
            ScrobbleDrainOutcome.RetryLater in outcomes -> ScrobbleDrainOutcome.RetryLater
            ScrobbleDrainOutcome.AuthRequired in outcomes -> ScrobbleDrainOutcome.AuthRequired
            ScrobbleDrainOutcome.Drained in outcomes -> ScrobbleDrainOutcome.Drained
            else -> ScrobbleDrainOutcome.Idle
        }
    }

    suspend fun forget(providerId: String) = lockFor(providerId).withLock {
        retryNotBefore.remove(providerId)
        dao.deleteProvider(providerId)
    }

    suspend fun hasPending(): Boolean = dao.count() > 0

    private suspend fun drain(provider: QueuedScrobbleProvider, respectBackoff: Boolean): ScrobbleDrainOutcome {
        return lockFor(provider.id).withLock {
            if (respectBackoff && clock() < (retryNotBefore[provider.id] ?: 0L)) ScrobbleDrainOutcome.RetryLater else drainLocked(provider)
        }
    }

    private suspend fun drainLocked(provider: QueuedScrobbleProvider): ScrobbleDrainOutcome {
        val startedAt = clock()
        val accountKey = provider.accountKey() ?: return ScrobbleDrainOutcome.Idle
        dao.deleteOtherAccounts(provider.id, accountKey, startedAt)
        provider.maxListenAgeMs?.let { dao.deleteStartedBefore(provider.id, accountKey, clock() - it) }
        var sentAny = false
        var singlesLeft = 0
        repeat(MAX_REQUESTS_PER_DRAIN) {
            val limit = if (singlesLeft > 0) 1 else provider.maxBatchSize
            val batch = dao.oldest(provider.id, accountKey, limit)
            if (batch.isEmpty()) return if (sentAny) ScrobbleDrainOutcome.Drained else ScrobbleDrainOutcome.Idle
            if (provider.accountKey() != accountKey) return ScrobbleDrainOutcome.Idle
            when (val result = provider.submitBatch(accountKey, batch.map(PendingScrobbleEntity::toListen))) {
                ScrobbleBatchResult.Accepted -> {
                    dao.delete(batch.map(PendingScrobbleEntity::id))
                    retryNotBefore.remove(provider.id)
                    sentAny = true
                    if (singlesLeft > 0) singlesLeft--
                }
                is ScrobbleBatchResult.Rejected -> if (batch.size > 1) {
                    singlesLeft = batch.size
                } else {
                    Timber.w("Scrobble provider %s rejected a queued listen: %s", provider.id, result.reason)
                    dao.delete(batch.map(PendingScrobbleEntity::id))
                    if (singlesLeft > 0) singlesLeft--
                }
                is ScrobbleBatchResult.RetryLater -> {
                    retryNotBefore[provider.id] = clock() + (result.retryAfterMs ?: DEFAULT_RETRY_DELAY_MS)
                    return ScrobbleDrainOutcome.RetryLater
                }
                ScrobbleBatchResult.Unauthorized -> return ScrobbleDrainOutcome.AuthRequired
            }
        }
        return ScrobbleDrainOutcome.RetryLater
    }

    companion object {
        const val MAX_PENDING_PER_ACCOUNT = 1_000
        const val MAX_REQUESTS_PER_DRAIN = 40
        const val DEFAULT_RETRY_DELAY_MS = 60_000L
        private val locks = ConcurrentHashMap<String, Mutex>()
        private val retryNotBefore = ConcurrentHashMap<String, Long>()

        private fun lockFor(providerId: String): Mutex = locks.getOrPut(providerId) { Mutex() }

        internal fun resetForTest() {
            retryNotBefore.clear()
        }
    }
}

private fun PendingScrobbleEntity.toListen(): ScrobbleListen = ScrobbleListen(
    track = Track(
        id = trackId,
        title = title,
        artist = artist,
        album = album,
        durationMs = durationMs,
        streamUrl = "",
        videoUrl = "",
        thumbnailUrl = "",
        largeThumbnailUrl = "",
        source = "",
        moodTags = emptySet(),
        energy = 0,
        vocal = 0,
        replayScore = 0,
        cacheScore = 0,
        accentStart = 0,
        accentEnd = 0
    ),
    startedAtMs = startedAt,
    listenedMs = listenedMs
)
