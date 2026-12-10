package com.luc4n3x.levyra.viewmodel

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertSame
import org.junit.Test

class DownloadProgressTest {
    @Test
    fun progressNeverMovesBackward() {
        assertEquals(36, monotonicDownloadProgress(current = 36, incoming = 12))
    }

    @Test
    fun progressStillMovesForward() {
        assertEquals(48, monotonicDownloadProgress(current = 36, incoming = 48))
    }

    @Test
    fun progressStaysInsideVisibleDownloadRange() {
        assertEquals(1, monotonicDownloadProgress(current = null, incoming = 0))
        assertEquals(99, monotonicDownloadProgress(current = 98, incoming = 100))
    }

    @Test
    fun unchangedProgressKeepsTheSameUiStateInstance() {
        val state = LevyraUiState(
            downloadingTrackIds = setOf("track"),
            downloadProgressByTrackId = mapOf("track" to 40)
        )

        assertSame(state, state.withDownloadProgress("track", 40))
        assertSame(state, state.withDownloadProgress("track", 12))
        assertSame(state, state.withDownloadProgress("other", 70))
    }

    @Test
    fun advancingProgressPublishesANewUiState() {
        val state = LevyraUiState(
            downloadingTrackIds = setOf("track"),
            downloadProgressByTrackId = mapOf("track" to 40)
        )

        val updated = state.withDownloadProgress("track", 55)

        assertNotSame(state, updated)
        assertEquals(55, updated.downloadProgressByTrackId["track"])
    }
}
