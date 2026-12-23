package com.luc4n3x.levyra.player.offline.work

import kotlinx.coroutines.CancellationException
import org.junit.Assert.assertFalse
import org.junit.Test

class OfflineExportForegroundTest {
    @Test
    fun onlyThePlatformRefusalIsTreatedAsARefusedForegroundStart() {
        assertFalse(isForegroundStartRefusal(IllegalStateException("Calls to setForegroundAsync() must complete")))
        assertFalse(isForegroundStartRefusal(CancellationException("stopped")))
    }
}
