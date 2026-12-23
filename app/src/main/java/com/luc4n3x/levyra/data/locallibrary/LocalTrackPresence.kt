package com.luc4n3x.levyra.data.locallibrary

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.mapNotNull

internal fun confirmedLocalTrackIds(
    status: StateFlow<LocalLibraryStatus>,
    readTrackIds: suspend () -> Set<String>
): Flow<Set<String>> = status
    .filter { it.provesMissingTracks() }
    .distinctUntilChangedBy { it.lastResult }
    .mapNotNull { confirmed ->
        readTrackIds().takeIf {
            val current = status.value
            current.lastResult == confirmed.lastResult && current.provesMissingTracks()
        }
    }

private fun LocalLibraryStatus.provesMissingTracks(): Boolean {
    val result = lastResult ?: return false
    val completed = permissionGranted && !scanning && lastScanAt > 0L && !result.failed && !result.permissionDenied
    return completed && excludedFolders.isEmpty() && result.excludedFolders.isEmpty()
}
