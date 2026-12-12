package com.luc4n3x.levyra.feature.scrobbling

import com.luc4n3x.levyra.data.local.PendingScrobbleEntity
import com.luc4n3x.levyra.data.local.PendingScrobblesDao
import com.luc4n3x.levyra.domain.Track
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OfflineScrobbleQueueTest {
    private val dao = FakePendingScrobblesDao()
    private var now = 1_000_000_000_000L
    private val provider = FakeQueuedProvider()
    private val queue = OfflineScrobbleQueue(dao, listOf(provider)) { now }

    @After fun reset() = OfflineScrobbleQueue.resetForTest()

    @Test fun `offline listens survive and are sent oldest first in batches`() = runBlocking {
        provider.results += ScrobbleBatchResult.RetryLater()
        queue.enqueue(provider, track("b"), startedAtMs = 2_000, listenedMs = 60_000)
        queue.enqueue(provider, track("a"), startedAtMs = 1_000, listenedMs = 60_000)
        queue.enqueue(provider, track("c"), startedAtMs = 3_000, listenedMs = 60_000)
        assertEquals(ScrobbleDrainOutcome.RetryLater, queue.drain(respectBackoff = false))
        assertEquals(3, dao.rows.size)

        assertEquals(ScrobbleDrainOutcome.Drained, queue.drain(respectBackoff = false))
        assertEquals(listOf(listOf(1_000L, 2_000L), listOf(3_000L)), provider.sent.drop(1).map { batch -> batch.map { it.startedAtMs } })
        assertTrue(dao.rows.isEmpty())
    }

    @Test fun `same listen is stored once`() = runBlocking {
        assertTrue(queue.enqueue(provider, track("a"), 1_000, 60_000))
        assertFalse(queue.enqueue(provider, track("a"), 1_000, 90_000))
        assertEquals(1, dao.rows.size)
    }

    @Test fun `concurrent drains never send the same row twice`() = runBlocking {
        provider.maxBatch = 1
        repeat(5) { queue.enqueue(provider, track("t$it"), 1_000L + it, 60_000) }
        (1..4).map { async(kotlinx.coroutines.Dispatchers.Default) { queue.drain(respectBackoff = false) } }.awaitAll()
        assertEquals(5, provider.sent.flatten().size)
        assertEquals(5, provider.sent.flatten().map { it.startedAtMs }.toSet().size)
    }

    @Test fun `rows of another account are never sent and are purged`() = runBlocking {
        queue.enqueue(provider, track("old"), 1_000, 60_000)
        provider.account = "account-b"
        queue.enqueue(provider, track("new"), 2_000, 60_000)
        queue.drain(respectBackoff = false)
        assertEquals(listOf("new"), provider.sent.flatten().map { it.track.id })
        assertTrue(dao.rows.isEmpty())
    }

    @Test fun `rows queued after a drain started survive the account purge`() = runBlocking {
        now += 10
        queue.enqueue(provider, track("late"), 1_000, 60_000)
        now -= 10
        provider.account = "account-b"
        queue.drain(respectBackoff = false)
        assertTrue(provider.sent.isEmpty())
        assertEquals(listOf("late"), dao.rows.map { it.trackId })
    }

    @Test fun `drains waiting on the lock honor a rate limit set meanwhile`() = runBlocking {
        provider.latencyMs = 50
        provider.results += ScrobbleBatchResult.RetryLater(retryAfterMs = 10_000)
        queue.enqueue(provider, track("a"), 1_000, 60_000)
        val outcomes = (1..3).map { async(kotlinx.coroutines.Dispatchers.Default) { queue.drain(respectBackoff = true) } }.awaitAll()
        assertEquals(1, provider.sent.size)
        assertTrue(outcomes.all { it == ScrobbleDrainOutcome.RetryLater })
    }

    @Test fun `logout forgets the provider queue`() = runBlocking {
        queue.enqueue(provider, track("a"), 1_000, 60_000)
        queue.forget(provider.id)
        assertFalse(queue.hasPending())
    }

    @Test fun `auth failure keeps the rows for later`() = runBlocking {
        provider.results += ScrobbleBatchResult.Unauthorized
        queue.enqueue(provider, track("a"), 1_000, 60_000)
        assertEquals(ScrobbleDrainOutcome.AuthRequired, queue.drain(respectBackoff = false))
        assertEquals(1, dao.rows.size)
    }

    @Test fun `rejected batch is retried one by one so only the bad listen is dropped`() = runBlocking {
        provider.results += ScrobbleBatchResult.Rejected("bad")
        provider.results += ScrobbleBatchResult.Accepted
        provider.results += ScrobbleBatchResult.Rejected("bad")
        provider.results += ScrobbleBatchResult.Accepted
        queue.enqueue(provider, track("ok1"), 1_000, 60_000)
        queue.enqueue(provider, track("bad"), 2_000, 60_000)
        queue.enqueue(provider, track("ok2"), 3_000, 60_000)
        assertEquals(ScrobbleDrainOutcome.Drained, queue.drain(respectBackoff = false))
        assertEquals(listOf(2, 1, 1, 1), provider.sent.map { it.size })
        assertTrue(dao.rows.isEmpty())
    }

    @Test fun `rate limit gates foreground drains until it expires`() = runBlocking {
        provider.results += ScrobbleBatchResult.RetryLater(retryAfterMs = 10_000)
        queue.enqueue(provider, track("a"), 1_000, 60_000)
        assertEquals(ScrobbleDrainOutcome.RetryLater, queue.drain(respectBackoff = true))
        assertEquals(ScrobbleDrainOutcome.RetryLater, queue.drain(respectBackoff = true))
        assertEquals(1, provider.sent.size)
        now += 10_001
        assertEquals(ScrobbleDrainOutcome.Drained, queue.drain(respectBackoff = true))
    }

    @Test fun `queue is bounded and too old listens are dropped`() = runBlocking {
        repeat(OfflineScrobbleQueue.MAX_PENDING_PER_ACCOUNT + 5) { queue.enqueue(provider, track("t$it"), now - 1_000L + it, 60_000) }
        assertEquals(OfflineScrobbleQueue.MAX_PENDING_PER_ACCOUNT, dao.rows.size)
        assertEquals(now - 1_000L + 5, dao.rows.minOf { it.startedAt })

        provider.maxAge = 500L
        provider.maxBatch = 2_000
        queue.drain(respectBackoff = false)
        assertTrue(provider.sent.flatten().all { it.startedAtMs >= now - 500L })
    }

    @Test fun `listens without title or artist are not queued`() = runBlocking {
        assertFalse(queue.enqueue(provider, track("a").copy(artist = " "), 1_000, 60_000))
        assertTrue(dao.rows.isEmpty())
    }

    @Test fun `unconfigured provider keeps nothing`() = runBlocking {
        provider.account = null
        assertFalse(queue.enqueue(provider, track("a"), 1_000, 60_000))
        assertEquals(ScrobbleDrainOutcome.Idle, queue.drain(respectBackoff = false))
    }

    private fun track(id: String) = Track(
        id = id, title = "Title $id", artist = "Artist", album = "", durationMs = 200_000,
        streamUrl = "", videoUrl = "", thumbnailUrl = "", largeThumbnailUrl = "", source = "",
        moodTags = emptySet(), energy = 0, vocal = 0, replayScore = 0, cacheScore = 0, accentStart = 0, accentEnd = 0
    )
}

private class FakeQueuedProvider : QueuedScrobbleProvider {
    override val id = "fake"
    var maxBatch = 2
    var maxAge: Long? = null
    var account: String? = "account-a"
    val results = ArrayDeque<ScrobbleBatchResult>()
    val sent = java.util.Collections.synchronizedList(mutableListOf<List<ScrobbleListen>>())
    override val maxBatchSize get() = maxBatch
    override val maxListenAgeMs get() = maxAge
    override fun accountKey(): String? = account
    override fun isConfigured() = account != null
    override suspend fun nowPlaying(listen: ScrobbleListen) = Unit
    override fun clear() = Unit
    var latencyMs = 0L
    override suspend fun submitBatch(accountKey: String, listens: List<ScrobbleListen>): ScrobbleBatchResult {
        sent += listens
        if (latencyMs > 0) kotlinx.coroutines.delay(latencyMs)
        return synchronized(results) { results.removeFirstOrNull() } ?: ScrobbleBatchResult.Accepted
    }
}

private class FakePendingScrobblesDao : PendingScrobblesDao {
    val rows = mutableListOf<PendingScrobbleEntity>()
    private var nextId = 1L

    override suspend fun insert(row: PendingScrobbleEntity): Long = synchronized(rows) {
        if (rows.any { it.provider == row.provider && it.accountKey == row.accountKey && it.trackId == row.trackId && it.startedAt == row.startedAt }) return -1L
        val id = nextId++
        rows += row.copy(id = id)
        id
    }

    override suspend fun oldest(provider: String, accountKey: String, limit: Int) = synchronized(rows) {
        rows.filter { it.provider == provider && it.accountKey == accountKey }.sortedWith(compareBy({ it.startedAt }, { it.id })).take(limit)
    }

    override suspend fun delete(ids: List<Long>) = synchronized(rows) { rows.removeAll { it.id in ids }; Unit }

    override suspend fun deleteOtherAccounts(provider: String, accountKey: String, queuedUpTo: Long) =
        synchronized(rows) { rows.removeAll { it.provider == provider && it.accountKey != accountKey && it.queuedAt <= queuedUpTo }; Unit }

    override suspend fun deleteProvider(provider: String) = synchronized(rows) { rows.removeAll { it.provider == provider }; Unit }

    override suspend fun deleteStartedBefore(provider: String, accountKey: String, before: Long) =
        synchronized(rows) { rows.removeAll { it.provider == provider && it.accountKey == accountKey && it.startedAt < before }; Unit }

    override suspend fun keepNewest(provider: String, accountKey: String, keep: Int) = synchronized(rows) {
        val kept = rows.filter { it.provider == provider && it.accountKey == accountKey }
            .sortedWith(compareByDescending<PendingScrobbleEntity> { it.startedAt }.thenByDescending { it.id }).take(keep).map { it.id }.toSet()
        rows.removeAll { it.provider == provider && it.accountKey == accountKey && it.id !in kept }
        Unit
    }

    override suspend fun count(): Int = synchronized(rows) { rows.size }
}
