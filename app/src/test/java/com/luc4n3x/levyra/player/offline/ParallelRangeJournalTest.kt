package com.luc4n3x.levyra.player.offline

import java.io.File
import java.io.IOException
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class ParallelRangeJournalTest {
    @get:Rule
    val temporaryFolder = TemporaryFolder()

    private val length = 3_000_000L
    private val identity = OfflineStreamIdentity("video", "140", length, "audio/mp4")

    private fun partial(): File = File(temporaryFolder.root, "resume-key.m4a.parallel.part")

    private fun allocate(file: File) {
        RandomAccessFile(file, "rw").use { it.setLength(length) }
    }

    @Test
    fun pausedDownloadKeepsFinishedRangesAndFetchesOnlyTheGaps() {
        val first = ParallelRangeJournal.open(partial(), identity, length)
        allocate(first.file)
        first.record(AudioDownloadRange(0L, 999_999L))
        first.record(AudioDownloadRange(2_000_000L, 2_999_999L))

        val resumed = ParallelRangeJournal.open(partial(), identity, length)
        val completed = resumed.completedRanges(length)

        assertEquals(listOf(AudioDownloadRange(0L, 999_999L), AudioDownloadRange(2_000_000L, 2_999_999L)), completed)
        assertEquals(
            listOf(AudioDownloadRange(1_000_000L, 1_999_999L)),
            missingAudioRanges(length, completed, 1_048_576L)
        )
        assertTrue(resumed.file.isFile)
    }

    @Test
    fun anotherStreamDiscardsTheSavedBytes() {
        val first = ParallelRangeJournal.open(partial(), identity, length)
        allocate(first.file)
        first.record(AudioDownloadRange(0L, 999_999L))

        val other = ParallelRangeJournal.open(partial(), identity.copy(itag = "139"), length)

        assertTrue(other.completedRanges(length).isEmpty())
        assertFalse(partial().exists())
    }

    @Test
    fun tornOrOutOfBoundsLinesAreIgnored() {
        val journal = ParallelRangeJournal.open(partial(), identity, length)
        allocate(journal.file)
        journal.record(AudioDownloadRange(0L, 999_999L))
        File(temporaryFolder.root, "resume-key.m4a.parallel.part.id")
            .appendText("1000000-\n2000000-9999999\n", Charsets.UTF_8)

        assertEquals(
            listOf(AudioDownloadRange(0L, 999_999L)),
            ParallelRangeJournal.open(partial(), identity, length).completedRanges(length)
        )
    }

    @Test
    fun fullyDownloadedFileSurvivesAnInterruptionBeforeCommit() {
        val journal = ParallelRangeJournal.open(partial(), identity, length)
        allocate(journal.file)
        journal.record(AudioDownloadRange(0L, length - 1L))

        val reopened = ParallelRangeJournal.open(partial(), identity, length)

        assertEquals(listOf(AudioDownloadRange(0L, length - 1L)), reopened.completedRanges(length))
        assertEquals(length, reopened.file.length())
        assertTrue(missingAudioRanges(length, reopened.completedRanges(length), 1_000_000L).isEmpty())
    }

    @Test
    fun cleanupDuringAssemblyLeavesTheJournalShortOfTheWholeFile() {
        val journal = ParallelRangeJournal.open(partial(), identity, length)
        allocate(journal.file)
        journal.record(AudioDownloadRange(0L, 1_499_999L))
        journal.file.delete()
        File(temporaryFolder.root, "resume-key.m4a.parallel.part.id").delete()
        allocate(journal.file)
        journal.record(AudioDownloadRange(1_500_000L, length - 1L))

        assertFalse(journal.coversWholeFile(length))
    }

    @Test
    fun rangeWriterNeverRecreatesADeletedStagedFile() {
        val journal = ParallelRangeJournal.open(partial(), identity, length)
        allocate(journal.file)
        openStagedRangeOutput(journal.file).use { it.position(10L).write(ByteBuffer.wrap(byteArrayOf(7))) }
        assertEquals(length, journal.file.length())
        assertEquals(7, RandomAccessFile(journal.file, "r").use { it.seek(10L); it.read() })
        journal.record(AudioDownloadRange(0L, 1_499_999L))
        journal.file.delete()

        assertThrows(IOException::class.java) { openStagedRangeOutput(journal.file).close() }
        assertFalse(journal.file.exists())
        assertEquals(listOf(AudioDownloadRange(0L, 1_499_999L)), journal.completedRanges(length))
    }

    @Test
    fun everyRecordedRangeCoversTheWholeFile() {
        val journal = ParallelRangeJournal.open(partial(), identity, length)
        allocate(journal.file)
        journal.record(AudioDownloadRange(1_500_000L, length - 1L))
        journal.record(AudioDownloadRange(0L, 1_499_999L))

        assertTrue(journal.coversWholeFile(length))
    }

    @Test
    fun pauseBeforeCommitKeepsOnlyResumableStagedFiles() {
        assertTrue(keepsResumableDownloadOnCancel(true, "resume-key.m4a.parallel.part"))
        assertTrue(keepsResumableDownloadOnCancel(true, "resume-key.m4a.part"))
        assertFalse(keepsResumableDownloadOnCancel(true, "raw-123.m4a"))
        assertFalse(keepsResumableDownloadOnCancel(false, "resume-key.m4a.parallel.part"))
    }

    @Test
    fun cancelledTaskCleanupRemovesParallelArtifacts() {
        assertTrue(isOfflineResumeArtifact("resume-key.m4a.parallel.part"))
        assertTrue(isOfflineResumeArtifact("resume-key.m4a.parallel.part.id"))
    }
}
