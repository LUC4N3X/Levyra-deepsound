package com.luc4n3x.levyra.data.locallibrary

import com.luc4n3x.levyra.data.local.LocalMediaEntity
import kotlin.coroutines.coroutineContext
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.ensureActive

internal const val LOCAL_DEEP_TAG_VERSION = 1
internal const val LOCAL_DEEP_TAG_FAILED_VERSION = -1

internal suspend fun <T> publishAndEnrichLocalRows(
    publishEssential: suspend () -> List<T>,
    enrich: suspend (T) -> T,
    publishEnriched: suspend (List<T>) -> Unit
) {
    val rows = publishEssential()
    for (batch in rows.chunked(128)) {
        coroutineContext.ensureActive()
        val indexed = coroutineScope {
            List(2) { worker ->
                async {
                    buildList {
                        var index = worker
                        while (index < batch.size) {
                            coroutineContext.ensureActive()
                            add(index to enrich(batch[index]))
                            index += 2
                        }
                    }
                }
            }.awaitAll().flatten().sortedBy { it.first }.map { it.second }
        }
        coroutineContext.ensureActive()
        publishEnriched(indexed)
    }
}

internal fun canPublishLocalEnrichment(
    seed: LocalMediaEntity?,
    current: LocalMediaEntity?,
    enriched: LocalMediaEntity,
    excludedFolders: Set<String>
): Boolean = seed != null && enriched != seed && seed == current &&
    seed.id == enriched.id && seed.identityKey == enriched.identityKey &&
    seed.sizeBytes == enriched.sizeBytes && seed.dateModifiedMs == enriched.dateModifiedMs &&
    localFolderAllowed(enriched.folderKey, excludedFolders)
