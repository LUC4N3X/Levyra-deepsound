package com.luc4n3x.levyra.desktop.app.ui.components

import com.luc4n3x.levyra.desktop.core.model.Track
import com.luc4n3x.levyra.desktop.core.storage.DownloadRecord
import com.luc4n3x.levyra.desktop.core.storage.DownloadStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DownloadProgressCapsuleTest {
    private fun record(id: String, status: DownloadStatus, done: Long = 0L) =
        DownloadRecord(id, Track(id, id, videoUrl = Track.watchUrlOf(id)), status, bytesDownloaded = done, totalBytes = 100L)

    @Test
    fun summarisesTheCurrentBatchOnly() {
        val start = listOf(record("old", DownloadStatus.COMPLETED), record("a", DownloadStatus.DOWNLOADING, 50), record("b", DownloadStatus.QUEUED))
        val session = extendDesktopDownloadSession(emptySet(), start)
        val later = listOf(record("old", DownloadStatus.COMPLETED), record("a", DownloadStatus.FAILED), record("b", DownloadStatus.DOWNLOADING, 40), record("c", DownloadStatus.QUEUED))
        val summary = desktopDownloadSummary(later, extendDesktopDownloadSession(session, later))!!

        assertEquals(setOf("a", "b"), session)
        assertEquals(3, summary.total)
        assertEquals(0, summary.completed)
        assertEquals(1, summary.failed)
        assertEquals(46, summary.overallPercent)
    }

    @Test
    fun endsTheBatchWhenNothingIsActive() {
        val done = listOf(record("a", DownloadStatus.COMPLETED))
        assertEquals(emptySet<String>(), extendDesktopDownloadSession(setOf("a"), done))
        assertNull(desktopDownloadSummary(done, setOf("a")))
    }
}
