package com.luc4n3x.levyra.desktop.app.state

import com.luc4n3x.levyra.desktop.core.storage.ListeningEventRecord
import org.junit.Assert.assertEquals
import org.junit.Test

class UnsavedListensTest {
    private val play = ListeningEventRecord("one", startedAt = 1_000L, durationMs = 0L)

    @Test
    fun anOlderTotalAddedLateDoesNotShortenThePlay() {
        val saved = mutableListOf<ListeningEventRecord>()
        val unsaved = UnsavedListens(saved::add)

        unsaved.add(play.copy(durationMs = 62_000L))
        unsaved.add(play.copy(durationMs = 60_000L))
        unsaved.write()

        assertEquals(listOf(play.copy(durationMs = 62_000L)), saved)
    }

    @Test
    fun aLongerTotalAddedDuringTheWriteIsSavedNext() {
        val saved = mutableListOf<Long>()
        lateinit var unsaved: UnsavedListens
        unsaved = UnsavedListens { event ->
            saved += event.durationMs
            if (event.durationMs == 60_000L) unsaved.add(play.copy(durationMs = 62_000L))
        }

        unsaved.add(play.copy(durationMs = 60_000L))
        unsaved.write()
        unsaved.write()

        assertEquals(listOf(60_000L, 62_000L), saved)
    }
}
