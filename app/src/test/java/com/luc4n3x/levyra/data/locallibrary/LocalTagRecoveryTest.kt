package com.luc4n3x.levyra.data.locallibrary

import java.io.File
import java.io.FileNotFoundException
import java.io.IOException
import java.nio.file.Files
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeFalse
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class LocalTagRecoveryTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val original = ByteArray(200_000) { (it * 7).toByte() }
    private val edited = ByteArray(210_000) { (it * 11).toByte() }
    private val media by lazy { folder.newFile("song.mp3") }
    private val backups by lazy { File(folder.root, "backups") }
    private val synced = mutableListOf<Pair<File, Boolean>>()
    private val recovery by lazy { LocalTagRecovery(backups) { synced += it to File(it, "target").isFile } }

    @Test
    fun interruptedReplacementIsRestoredFromTheBackup() {
        listOf(0, 1_000, 150_000).forEach { writtenBytes ->
            interruptedReplacement()
            media.writeBytes(edited.copyOf(writtenBytes))

            assertTrue(recover().isEmpty())

            assertArrayEquals(original, media.readBytes())
            assertTrue(backups.listFiles().orEmpty().isEmpty())
        }
    }

    @Test
    fun finishedReplacementIsNotUndone() {
        interruptedReplacement()
        media.writeBytes(edited)

        recover()

        assertArrayEquals(edited, media.readBytes())
        assertTrue(backups.listFiles().orEmpty().isEmpty())
    }

    @Test
    fun backupSurvivesUntilTheMediaCanBeWritten() {
        interruptedReplacement()
        media.writeBytes(ByteArray(0))

        val failures = recovery.recover({ media.inputStream() }, { _, _, _ -> throw IOException("disk full") }, { true })

        assertEquals(setOf(TARGET), failures.keys)
        recover()
        assertArrayEquals(original, media.readBytes())
    }

    @Test
    fun fileChangedByAnotherAppIsLeftAlone() {
        interruptedReplacement()
        val foreign = ByteArray(5_000) { 42 }
        media.writeBytes(foreign)

        recover()

        assertArrayEquals(foreign, media.readBytes())
        assertEquals(1, backups.listFiles().orEmpty().size)
    }

    @Test
    fun workspaceThatNeverReachedTheMediaIsRemoved() {
        recovery.begin(".mp3").source.writeBytes(original)
        media.writeBytes(original)

        recover()

        assertTrue(backups.listFiles().orEmpty().isEmpty())
    }

    @Test
    fun markerIsSyncedToDiskBeforeTheMediaIsReplaced() {
        val session = interruptedReplacement()

        assertTrue(synced.contains(session.source.parentFile to true))
    }

    @Test
    fun cleanupStoppedHalfwayDoesNotBlockLaterRecoveries() {
        val session = interruptedReplacement()
        media.writeBytes(edited)
        session.source.delete()

        assertTrue(recover().isEmpty())
        assertTrue(backups.listFiles().orEmpty().isEmpty())
    }

    @Test
    fun unreadableMarkerDoesNotStopOtherRecoveries() {
        val broken = recovery.begin(".mp3")
        broken.source.writeBytes(original)
        broken.edited.writeBytes(edited)
        broken.markReplacing("content://media/external/audio/media/8")
        val marker = File(broken.source.parentFile, "target")
        marker.setReadable(false)
        assumeFalse(marker.canRead())
        interruptedReplacement()
        media.writeBytes(edited.copyOf(1_000))

        assertTrue(recover().isEmpty())

        assertArrayEquals(original, media.readBytes())
        assertTrue(marker.parentFile!!.exists())
        assertTrue(recovery.hasUnreadableSessions)

        marker.setReadable(true)
        recover()

        assertFalse(recovery.hasUnreadableSessions)
    }

    @Test
    fun sessionThatCannotBeListedKeepsItsBackupAndBlocksSaves() {
        val session = interruptedReplacement().source.parentFile!!
        session.setReadable(false)
        assumeFalse(session.listFiles() != null)

        assertTrue(recover().isEmpty())

        assertTrue(recovery.hasUnreadableSessions)
        session.setReadable(true)
        assertTrue(File(session, "target").isFile)
    }

    @Test
    fun listedMarkerThatCannotBeStatKeepsTheBackup() {
        val session = interruptedReplacement().source.parentFile!!
        val marker = File(session, "target")
        marker.delete()
        assumeTrue(runCatching { Files.createSymbolicLink(marker.toPath(), File(session, "gone").toPath()) }.isSuccess)

        assertTrue(recover().isEmpty())

        assertTrue(recovery.hasUnreadableSessions)
        assertTrue(File(session, "source.mp3").isFile)
    }

    @Test
    fun backupFolderThatCannotBeListedBlocksSaves() {
        interruptedReplacement()
        backups.setReadable(false)
        assumeFalse(backups.listFiles() != null)

        assertTrue(recover().isEmpty())

        assertTrue(recovery.hasUnreadableSessions)
        backups.setReadable(true)
    }

    @Test
    fun leftoverSessionThatCannotBeRemovedBlocksSaves() {
        val session = interruptedReplacement()
        session.source.delete()
        val leftover = session.edited.parentFile!!
        leftover.setWritable(false)
        assumeFalse(leftover.canWrite())

        assertTrue(recover().isEmpty())

        assertTrue(recovery.hasUnreadableSessions)
        leftover.setWritable(true)
    }

    @Test
    fun mediaChangedJustBeforeTheRestoreIsNotOverwritten() {
        interruptedReplacement()
        media.writeBytes(edited.copyOf(1_000))
        val foreign = ByteArray(5_000) { 42 }

        val failures = recovery.recover(
            { media.inputStream() },
            { _, source, unchanged ->
                media.writeBytes(foreign)
                if (!media.inputStream().use(unchanged)) throw IOException("media_changed")
                source.copyTo(media, overwrite = true)
            },
            { true }
        )

        assertEquals(setOf(TARGET), failures.keys)
        assertArrayEquals(foreign, media.readBytes())
        assertTrue(backups.listFiles().orEmpty().isNotEmpty())
    }

    @Test
    fun newerSaveSupersedesABackupLeftAfterAnotherAppChangedTheFile() {
        interruptedReplacement()
        val foreign = ByteArray(5_000) { 42 }
        media.writeBytes(foreign)
        assertTrue(recover().isEmpty())

        recovery.supersede(TARGET)
        val session = recovery.begin(".mp3")
        session.source.writeBytes(foreign)
        session.edited.writeBytes(edited)
        session.markReplacing(TARGET)
        media.writeBytes(ByteArray(0))

        assertTrue(recover().isEmpty())
        assertArrayEquals(foreign, media.readBytes())
        assertTrue(backups.listFiles().orEmpty().isEmpty())
    }

    @Test
    fun sessionRecoveryCouldNotReadIsNeverSuperseded() {
        val session = interruptedReplacement()
        media.writeBytes(edited.copyOf(1_000))
        val marker = File(session.source.parentFile, "target")
        marker.setReadable(false)
        assumeFalse(marker.canRead())
        assertTrue(recover().isEmpty())
        marker.setReadable(true)

        recovery.supersede(TARGET)

        assertTrue(recover().isEmpty())
        assertArrayEquals(original, media.readBytes())
    }

    @Test
    fun finishedSessionThatCannotBeRemovedIsReported() {
        val session = interruptedReplacement()
        media.writeBytes(edited)
        val folder = session.source.parentFile!!
        folder.setWritable(false)
        try {
            assumeFalse(folder.canWrite())
            assertEquals(setOf(TARGET), recover().keys)
        } finally {
            folder.setWritable(true)
        }
    }

    @Test
    fun backupOfMediaThatVanishedIsDroppedOnlyWhenAbandonedAndItsVolumeIsMounted() {
        val session = interruptedReplacement()
        val vanished: (String) -> java.io.InputStream = { throw FileNotFoundException("gone") }

        assertEquals(setOf(TARGET), recovery.recover(vanished, { _, _, _ -> }, { true }).keys)
        assertTrue(backups.listFiles().orEmpty().isNotEmpty())

        File(session.source.parentFile, "target").setLastModified(ABANDONED_AT)

        assertEquals(setOf(TARGET), recovery.recover(vanished, { _, _, _ -> }, { false }).keys)
        assertTrue(backups.listFiles().orEmpty().isNotEmpty())

        assertTrue(recovery.recover(vanished, { _, _, _ -> }, { true }).isEmpty())
        assertTrue(backups.listFiles().orEmpty().isEmpty())
    }

    @Test
    fun unreadableBackupIsNeverTakenForVanishedMedia() {
        val session = interruptedReplacement()
        media.writeBytes(edited.copyOf(1_000))
        session.source.setReadable(false)
        assumeFalse(session.source.canRead())
        File(session.source.parentFile, "target").setLastModified(ABANDONED_AT)

        assertEquals(setOf(TARGET), recover().keys)

        session.source.setReadable(true)
        assertTrue(session.source.isFile)
    }

    @Test
    fun backupOutgrownByAnotherAppIsDroppedWhenAbandoned() {
        val session = interruptedReplacement()
        val foreign = ByteArray(5_000) { 42 }
        media.writeBytes(foreign)

        assertTrue(recover().isEmpty())
        assertTrue(backups.listFiles().orEmpty().isNotEmpty())

        File(session.source.parentFile, "target").setLastModified(ABANDONED_AT)

        assertTrue(recover().isEmpty())
        assertTrue(backups.listFiles().orEmpty().isEmpty())
        assertArrayEquals(foreign, media.readBytes())
    }

    private fun interruptedReplacement(): LocalTagRecovery.Session {
        val session = recovery.begin(".mp3")
        session.source.writeBytes(original)
        session.edited.writeBytes(edited)
        session.markReplacing(TARGET)
        return session
    }

    private fun recover(): Map<String, Exception> =
        recovery.recover(
            { media.inputStream() },
            { _, source, unchanged ->
                if (!media.inputStream().use(unchanged)) throw IOException("media_changed")
                source.copyTo(media, overwrite = true)
            },
            { true }
        )

    private companion object {
        const val TARGET = "content://media/external/audio/media/7"
        const val ABANDONED_AT = 1_000L
    }
}
