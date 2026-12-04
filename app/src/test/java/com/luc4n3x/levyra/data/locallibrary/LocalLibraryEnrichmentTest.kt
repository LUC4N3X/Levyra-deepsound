package com.luc4n3x.levyra.data.locallibrary

import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LocalLibraryEnrichmentTest {
    @Test
    fun staleEnrichmentCannotOverwriteEditsReplacementsMissingRowsOrFolderExclusions() {
        val seed = ScannedLocalAudio(
            volumeName = "external_primary", mediaStoreId = 7L,
            contentUri = "content://media/external_primary/audio/media/7", filePath = "", relativePath = "Music/",
            displayName = "Song.mp3", title = "Song", artist = "Artist", album = "Album", albumArtist = "",
            genre = "", year = 0, trackField = 0, trackText = "", discText = "", durationMs = 180_000L,
            mimeType = "audio/mpeg", bitrate = 320_000, sizeBytes = 3_000_000L, dateAddedMs = 1L,
            dateModifiedMs = 1_000L, albumId = 3L
        ).toLocalMediaEntity("", 1L).copy(id = 7L)
        val enriched = seed.withDeepTags(LocalDeepTags(composer = "Composer"))

        assertTrue(canPublishLocalEnrichment(seed, seed, enriched, emptySet()))
        assertFalse(canPublishLocalEnrichment(seed, seed.copy(composer = "User edit"), enriched, emptySet()))
        assertFalse(canPublishLocalEnrichment(seed, seed.copy(dateModifiedMs = 2_000L), enriched, emptySet()))
        assertFalse(canPublishLocalEnrichment(seed, seed.copy(sizeBytes = 4_000_000L), enriched, emptySet()))
        assertFalse(canPublishLocalEnrichment(seed, seed.copy(available = false), enriched, emptySet()))
        assertFalse(canPublishLocalEnrichment(seed, null, enriched, emptySet()))
        assertFalse(canPublishLocalEnrichment(null, seed, enriched, emptySet()))
        assertFalse(canPublishLocalEnrichment(seed, seed, enriched, setOf("external_primary:music/")))
        assertFalse(canPublishLocalEnrichment(seed, seed, seed, emptySet()))
        assertFalse(canPublishLocalEnrichment(seed, seed, enriched.copy(identityKey = "another"), emptySet()))
    }

    @Test
    fun publishesPlayableRowsBeforeReadingAnyDeepTagAndBoundsReaders() = runBlocking {
        val events = mutableListOf<String>()
        val active = AtomicInteger()
        val peak = AtomicInteger()
        val batches = mutableListOf<List<Int>>()
        publishAndEnrichLocalRows(
            publishEssential = { events += "available"; (0 until 300).toList() },
            enrich = { value ->
                assertEquals("available", events.first())
                val count = active.incrementAndGet()
                peak.updateAndGet { maxOf(it, count) }
                delay(1)
                active.decrementAndGet()
                value + 1
            },
            publishEnriched = { batches += it }
        )
        assertEquals((1..300).toList(), batches.flatten())
        assertTrue(peak.get() <= 2)
        assertTrue(batches.all { it.size <= 128 })
    }

    @Test
    fun cancelledReaderDoesNotPublishAPartialEnrichmentBatch() = runBlocking {
        var available = false
        var published = false
        try {
            publishAndEnrichLocalRows(
                publishEssential = { available = true; listOf(1, 2) },
                enrich = { _: Int -> throw CancellationException("cancelled") },
                publishEnriched = { published = true }
            )
            error("Cancellation was swallowed")
        } catch (_: CancellationException) {
            assertTrue(available)
            assertTrue(!published)
        }
    }
}
