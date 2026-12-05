package com.luc4n3x.levyra.automix.model

import java.io.ByteArrayInputStream
import java.nio.file.Files
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class BeatModelStoreTest {
    private val payload = Random(3).nextBytes(200_000)
    private val sha = BeatModelStore.sha256Hex(ByteArrayInputStream(payload))

    private fun descriptor(hash: String = sha, size: Long = payload.size.toLong(), version: Int = 1) =
        BeatModelDescriptor("beat-model", version, "https://example.invalid/model.ort", size, hash)

    @Test
    fun installsVerifiedModelAndDeletesIt() {
        val directory = Files.createTempDirectory("automix-model").toFile()
        try {
            val store = BeatModelStore(directory, descriptor())
            assertNull(store.installedFile())
            var progress = 0L
            store.install(ByteArrayInputStream(payload), onProgress = { progress = it })
            assertEquals(payload.size.toLong(), progress)
            assertNotNull(store.installedFile())
            assertTrue(store.verifyInstalled())
            assertTrue(store.delete())
            assertNull(store.installedFile())
        } finally {
            directory.deleteRecursively()
        }
    }

    @Test
    fun rejectsTamperedOrTruncatedDownloads() {
        val directory = Files.createTempDirectory("automix-model").toFile()
        try {
            val tampered = payload.copyOf().also { it[10] = (it[10] + 1).toByte() }
            assertFailsWith<ModelIntegrityException> { BeatModelStore(directory, descriptor()).install(ByteArrayInputStream(tampered)) }
            assertFailsWith<ModelIntegrityException> {
                BeatModelStore(directory, descriptor()).install(ByteArrayInputStream(payload.copyOf(1000)))
            }
            assertFailsWith<ModelIntegrityException> {
                BeatModelStore(directory, descriptor(size = 1000)).install(ByteArrayInputStream(payload))
            }
            assertEquals(0, directory.listFiles()!!.size)
        } finally {
            directory.deleteRecursively()
        }
    }

    @Test
    fun newVersionReplacesOldOne() {
        val directory = Files.createTempDirectory("automix-model").toFile()
        try {
            BeatModelStore(directory, descriptor(version = 1)).install(ByteArrayInputStream(payload))
            val second = BeatModelStore(directory, descriptor(version = 2))
            second.install(ByteArrayInputStream(payload))
            assertEquals(listOf(second.modelFile.name), directory.listFiles()!!.map { it.name })
            assertFalse(BeatModelStore(directory, descriptor(version = 1)).modelFile.exists())
        } finally {
            directory.deleteRecursively()
        }
    }
}
