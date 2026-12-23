package com.luc4n3x.levyra.data.locallibrary

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test

class LocalTrackPresenceTest {
    private val hidden = setOf("external_primary:music/")
    private val status = MutableStateFlow(LocalLibraryStatus(permissionGranted = true, lastScanAt = 1L))

    @Test
    fun hidingAndRestoringAFolderNeverReportsItsTracksAsMissing() {
        var stored = setOf("a", "b")

        val reported = collectWhile({ stored }) {
            finishScan(1L)
            status.value = status.value.copy(excludedFolders = hidden)
            startScan()
            stored = setOf("a")
            finishScan(2L, hidden)
            status.value = status.value.copy(excludedFolders = emptySet())
            startScan()
            stored = setOf("a", "b")
            finishScan(3L)
        }

        assertEquals(listOf(setOf("a", "b"), setOf("a", "b")), reported)
    }

    @Test
    fun aFileDeletedFromTheDeviceIsReportedAfterTheScan() {
        var stored = setOf("a", "b")

        val reported = collectWhile({ stored }) {
            startScan()
            stored = setOf("a")
            finishScan(2L)
        }

        assertEquals(listOf(setOf("a")), reported)
    }

    @Test
    fun aFolderHiddenWhileTheTracksAreReadDiscardsThem() {
        val reported = collectWhile({
            status.value = status.value.copy(excludedFolders = hidden)
            setOf("a")
        }) { finishScan(2L) }

        assertEquals(emptyList<Set<String>>(), reported)
    }

    @Test
    fun failedAndDeniedScansProveNothing() {
        val reported = collectWhile({ emptySet() }) {
            status.value = status.value.copy(lastResult = LocalScanResult(LocalScanMode.Quick, failed = true))
            status.value = status.value.copy(lastResult = LocalScanResult(LocalScanMode.Quick, permissionDenied = true))
        }

        assertEquals(emptyList<Set<String>>(), reported)
    }

    private fun startScan() {
        status.value = status.value.copy(scanning = true)
    }

    private fun finishScan(at: Long, excluded: Set<String> = emptySet()) {
        val result = LocalScanResult(LocalScanMode.Quick, finishedAt = at, excludedFolders = excluded)
        status.value = status.value.copy(scanning = false, lastResult = result, lastScanAt = at)
    }

    private fun collectWhile(readTrackIds: suspend () -> Set<String>, changes: () -> Unit): List<Set<String>> {
        val reported = ArrayList<Set<String>>()
        runBlocking {
            val job = launch(Dispatchers.Unconfined) {
                confirmedLocalTrackIds(status, readTrackIds).collect { reported += it }
            }
            changes()
            job.cancel()
        }
        return reported
    }
}
