package com.luc4n3x.levyra.data

import coil3.annotation.ExperimentalCoilApi
import coil3.disk.DiskCache
import coil3.fetch.FetchResult
import coil3.network.ConcurrentRequestStrategy
import coil3.network.DeDupeConcurrentRequestStrategy
import kotlinx.coroutines.delay
import kotlin.coroutines.AbstractCoroutineContextElement
import kotlin.coroutines.CoroutineContext
import kotlin.coroutines.coroutineContext

internal class ArtworkFetchImmediate private constructor() : AbstractCoroutineContextElement(Key) {
    companion object Key : CoroutineContext.Key<ArtworkFetchImmediate> {
        val Instance = ArtworkFetchImmediate()
    }
}

@OptIn(ExperimentalCoilApi::class)
internal class ArtworkFetchStrategy(
    private val diskCache: () -> DiskCache?,
    private val settleMillis: Long = DEFAULT_SETTLE_MILLIS,
    private val dedupe: ConcurrentRequestStrategy = DeDupeConcurrentRequestStrategy()
) : ConcurrentRequestStrategy {
    override suspend fun apply(key: String, block: suspend () -> FetchResult): FetchResult {
        if (coroutineContext[ArtworkFetchImmediate] == null && !isOnDisk(key)) delay(settleMillis)
        return dedupe.apply(key) { block() }
    }

    private fun isOnDisk(key: String): Boolean {
        val snapshot = diskCache()?.openSnapshot(key) ?: return false
        snapshot.close()
        return true
    }

    companion object {
        const val DEFAULT_SETTLE_MILLIS = 45L
    }
}
