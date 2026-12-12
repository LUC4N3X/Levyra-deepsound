package com.luc4n3x.levyra.feature.scrobbling

import com.luc4n3x.levyra.domain.Track
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ScrobbleBatchPolicyTest {
    @Test fun `last fm errors are split into retry, auth and permanent`() {
        assertEquals(ScrobbleBatchResult.Accepted, lastFmBatchResult(200, 0, true))
        assertEquals(ScrobbleBatchResult.Accepted, lastFmBatchResult(200, null, true))
        assertTrue(lastFmBatchResult(503, null, true) is ScrobbleBatchResult.RetryLater)
        assertTrue(lastFmBatchResult(200, 11, true) is ScrobbleBatchResult.RetryLater)
        assertTrue(lastFmBatchResult(200, 16, true) is ScrobbleBatchResult.RetryLater)
        assertTrue((lastFmBatchResult(200, 29, true) as ScrobbleBatchResult.RetryLater).retryAfterMs!! > 0)
        listOf(4, 9, 10, 13, 14, 17, 26).forEach { assertEquals(ScrobbleBatchResult.Unauthorized, lastFmBatchResult(403, it, true)) }
        assertTrue(lastFmBatchResult(400, 6, true) is ScrobbleBatchResult.Rejected)
        assertTrue(lastFmBatchResult(404, null, true) is ScrobbleBatchResult.Rejected)
        assertTrue(lastFmBatchResult(200, null, false) is ScrobbleBatchResult.RetryLater)
    }

    @Test fun `listenbrainz statuses are split into retry, auth and permanent`() {
        assertEquals(ScrobbleBatchResult.Accepted, listenBrainzBatchResult(200, null))
        assertEquals(ScrobbleBatchResult.Unauthorized, listenBrainzBatchResult(401, null))
        assertEquals(ScrobbleBatchResult.RetryLater(7_000L), listenBrainzBatchResult(429, 7L))
        assertEquals(ScrobbleBatchResult.RetryLater(null), listenBrainzBatchResult(429, null))
        assertTrue(listenBrainzBatchResult(500, null) is ScrobbleBatchResult.RetryLater)
        assertTrue(listenBrainzBatchResult(400, null) is ScrobbleBatchResult.Rejected)
    }

    @Test fun `last fm batch keeps each original timestamp indexed`() {
        val params = lastFmBatchParameters(listOf(listen("a", 1_000_000L), listen("b", 2_000_000L)))
        assertEquals("1000", params["timestamp[0]"])
        assertEquals("2000", params["timestamp[1]"])
        assertEquals("Title b", params["track[1]"])
        assertEquals("200", params["duration[0]"])
        assertFalse(params.containsKey("album[0]"))
    }

    @Test fun `listenbrainz import payload carries every listen time`() {
        val body = listenBrainzPayload("import", listOf(listen("a", 1_000_000L), listen("b", 2_000_000L)))
        assertEquals("import", body.getString("listen_type"))
        val payload = body.getJSONArray("payload")
        assertEquals(1_000L, payload.getJSONObject(0).getLong("listened_at"))
        assertEquals(2_000L, payload.getJSONObject(1).getLong("listened_at"))
    }

    @Test fun `account key never contains the credential and changes with it`() {
        val key = scrobbleAccountKey("listenbrainz", "secret-token")
        assertFalse(key.contains("secret-token"))
        assertEquals(64, key.length)
        assertEquals(key, scrobbleAccountKey("listenbrainz", "secret-token"))
        assertNotEquals(key, scrobbleAccountKey("listenbrainz", "other-token"))
        assertNotEquals(key, scrobbleAccountKey("lastfm", "secret-token"))
    }

    @Test fun `coordinator queues a listen once even when persisted repeatedly`() = runBlocking {
        val provider = RecordingProvider()
        val dao = InMemoryDao()
        var scheduled = 0
        val coordinator = ScrobblingCoordinator(listOf(provider), OfflineScrobbleQueue(dao, listOf(provider)), { scheduled++ })
        val track = listen("a", 1_000L).track
        coordinator.scrobble(track, 1_000L, 120_000L)
        coordinator.scrobble(track, 1_000L, 150_000L)
        coordinator.scrobbleBlocking(track, 1_000L, 180_000L)
        assertEquals(1, provider.sent.size)
        assertEquals(1, scheduled)
    }

    @Test fun `coordinator schedules background work as soon as a listen is queued`() = runBlocking {
        val provider = RecordingProvider().apply { result = ScrobbleBatchResult.RetryLater() }
        val dao = InMemoryDao()
        var scheduled = 0
        val coordinator = ScrobblingCoordinator(listOf(provider), OfflineScrobbleQueue(dao, listOf(provider)), { scheduled++ })
        coordinator.scrobble(listen("a", 1_000L).track, 1_000L, 120_000L)
        assertTrue(scheduled >= 1)
        assertEquals(1, dao.count())
        OfflineScrobbleQueue.resetForTest()
    }

    @Test fun `close path persists without network`() {
        val provider = RecordingProvider()
        val dao = InMemoryDao()
        var scheduled = 0
        val coordinator = ScrobblingCoordinator(listOf(provider), OfflineScrobbleQueue(dao, listOf(provider)), { scheduled++ })
        coordinator.scrobbleBlocking(listen("a", 1_000L).track, 1_000L, 120_000L)
        assertTrue(provider.sent.isEmpty())
        assertEquals(1, scheduled)
        assertEquals(1, runBlocking { dao.count() })
    }

    private fun listen(id: String, startedAtMs: Long) = ScrobbleListen(
        Track(
            id = id, title = "Title $id", artist = "Artist", album = "", durationMs = 200_000,
            streamUrl = "", videoUrl = "", thumbnailUrl = "", largeThumbnailUrl = "", source = "",
            moodTags = emptySet(), energy = 0, vocal = 0, replayScore = 0, cacheScore = 0, accentStart = 0, accentEnd = 0
        ),
        startedAtMs,
        120_000L
    )

    private class RecordingProvider : QueuedScrobbleProvider {
        override val id = "recording"
        override val maxBatchSize = 50
        override val maxListenAgeMs: Long? = null
        var result: ScrobbleBatchResult = ScrobbleBatchResult.Accepted
        val sent = mutableListOf<ScrobbleListen>()
        override fun accountKey() = "account"
        override fun isConfigured() = true
        override suspend fun nowPlaying(listen: ScrobbleListen) = Unit
        override fun clear() = Unit
        override suspend fun submitBatch(accountKey: String, listens: List<ScrobbleListen>): ScrobbleBatchResult {
            sent += listens
            return result
        }
    }

    private class InMemoryDao : com.luc4n3x.levyra.data.local.PendingScrobblesDao {
        private val rows = mutableListOf<com.luc4n3x.levyra.data.local.PendingScrobbleEntity>()
        override suspend fun insert(row: com.luc4n3x.levyra.data.local.PendingScrobbleEntity): Long {
            if (rows.any { it.trackId == row.trackId && it.startedAt == row.startedAt && it.provider == row.provider }) return -1L
            rows += row.copy(id = rows.size + 1L)
            return rows.size.toLong()
        }
        override suspend fun oldest(provider: String, accountKey: String, limit: Int) =
            rows.filter { it.provider == provider && it.accountKey == accountKey }.sortedBy { it.startedAt }.take(limit)
        override suspend fun delete(ids: List<Long>) { rows.removeAll { it.id in ids } }
        override suspend fun deleteOtherAccounts(provider: String, accountKey: String, queuedUpTo: Long) { rows.removeAll { it.provider == provider && it.accountKey != accountKey && it.queuedAt <= queuedUpTo } }
        override suspend fun deleteProvider(provider: String) { rows.removeAll { it.provider == provider } }
        override suspend fun deleteStartedBefore(provider: String, accountKey: String, before: Long) = Unit
        override suspend fun keepNewest(provider: String, accountKey: String, keep: Int) = Unit
        override suspend fun count() = rows.size
    }
}
