package com.luc4n3x.levyra.data

import coil3.Image
import coil3.decode.DataSource
import coil3.disk.DiskCache
import coil3.fetch.FetchResult
import coil3.fetch.ImageFetchResult
import coil3.network.ConcurrentRequestStrategy
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.mockito.Mockito.mock
import org.mockito.Mockito.never
import org.mockito.Mockito.verify
import org.mockito.Mockito.`when`

@OptIn(coil3.annotation.ExperimentalCoilApi::class)
class ArtworkFetchStrategyTest {
    private val result: FetchResult = ImageFetchResult(mock(Image::class.java), false, DataSource.NETWORK)

    private fun cacheWith(vararg keys: String): DiskCache {
        val cache = mock(DiskCache::class.java)
        keys.forEach { key -> `when`(cache.openSnapshot(key)).thenReturn(mock(DiskCache.Snapshot::class.java)) }
        return cache
    }

    @Test
    fun uncachedFetchWaitsForTheSettleWindow() = runBlocking<Unit> {
        val strategy = ArtworkFetchStrategy(diskCache = { cacheWith() }, settleMillis = 120)
        val started = System.nanoTime()
        strategy.apply("a") { result }
        assertTrue((System.nanoTime() - started) / 1_000_000 >= 110)
    }

    @Test
    fun diskHitSkipsTheSettleWindow() = runBlocking<Unit> {
        val strategy = ArtworkFetchStrategy(diskCache = { cacheWith("a") }, settleMillis = 2_000)
        val started = System.nanoTime()
        strategy.apply("a") { result }
        assertTrue((System.nanoTime() - started) / 1_000_000 < 1_000)
    }

    @Test
    fun immediateRequestsNeverWaitNorProbeTheDisk() = runBlocking<Unit> {
        val cache = cacheWith()
        val strategy = ArtworkFetchStrategy(diskCache = { cache }, settleMillis = 2_000)
        val started = System.nanoTime()
        withContext(ArtworkFetchImmediate.Instance) { strategy.apply("a") { result } }
        assertTrue((System.nanoTime() - started) / 1_000_000 < 1_000)
        verify(cache, never()).openSnapshot("a")
    }

    @Test
    fun requestCancelledWhileSettlingNeverReachesTheNetwork() = runBlocking<Unit> {
        val strategy = ArtworkFetchStrategy(diskCache = { cacheWith() }, settleMillis = 5_000)
        var fetches = 0
        val job = launch(start = CoroutineStart.UNDISPATCHED) {
            strategy.apply("a") {
                fetches++
                result
            }
        }
        job.cancelAndJoin()
        assertEquals(0, fetches)
    }

    @Test
    fun cancellingTheLeaderLetsAWaitingRequestFetch() = runBlocking<Unit> {
        val strategy = ArtworkFetchStrategy(diskCache = { null }, settleMillis = 0)
        val leader = launch(start = CoroutineStart.UNDISPATCHED) {
            strategy.apply("same") { awaitCancellation() }
        }
        val waiting = async(start = CoroutineStart.UNDISPATCHED) {
            strategy.apply("same") { result }
        }
        leader.cancelAndJoin()
        assertEquals(result, waiting.await())
    }

    private suspend fun networkCallsFor(strategy: ArtworkFetchStrategy): Int = coroutineScope {
        val response = CompletableDeferred<Unit>()
        var cached = false
        var networkCalls = 0
        val requests = List(6) {
            async(start = CoroutineStart.UNDISPATCHED) {
                withContext(ArtworkFetchImmediate.Instance) {
                    strategy.apply("same") {
                        if (!cached) {
                            networkCalls++
                            response.await()
                            cached = true
                        }
                        result
                    }
                }
            }
        }
        response.complete(Unit)
        requests.awaitAll()
        networkCalls
    }

    @Test
    fun concurrentRequestsForTheSameKeyShareOneNetworkFetch() = runBlocking<Unit> {
        val uncoordinated = ArtworkFetchStrategy(
            diskCache = { null },
            dedupe = ConcurrentRequestStrategy.UNCOORDINATED
        )
        val deduplicated = ArtworkFetchStrategy(diskCache = { null })
        assertEquals(6, networkCallsFor(uncoordinated))
        assertEquals(1, networkCallsFor(deduplicated))
    }
}
