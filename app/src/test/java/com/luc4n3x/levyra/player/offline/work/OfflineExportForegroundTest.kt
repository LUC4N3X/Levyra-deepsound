package com.luc4n3x.levyra.player.offline.work

import kotlinx.coroutines.CancellationException
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OfflineExportForegroundTest {
    @Test
    fun refusedForegroundStartDoesNotFailTheDownloadButCancellationStillStopsIt() {
        assertTrue(isForegroundStartRefusal(IllegalStateException("startForeground not allowed")))
        assertFalse(isForegroundStartRefusal(CancellationException("stopped")))
    }
}
