package com.luc4n3x.levyra.desktop.app.state

import com.luc4n3x.levyra.desktop.app.DesktopDiagnostics
import com.luc4n3x.levyra.desktop.core.model.Track
import com.luc4n3x.levyra.desktop.core.storage.AudioVersionStore
import com.luc4n3x.levyra.domain.AudioVersionFinder
import com.luc4n3x.levyra.domain.AudioVersionRequest
import com.luc4n3x.levyra.domain.AudioVersionUiState
import com.luc4n3x.levyra.domain.AudioVersionUpload
import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class AudioVersionController(
    private val scope: CoroutineScope,
    searchUploads: suspend (query: String) -> List<AudioVersionUpload>,
    private val choices: AudioVersionStore,
    private val restart: (track: Track, versionChanged: Boolean) -> Unit
) {
    private val finder = AudioVersionFinder(scope) { query ->
        try {
            searchUploads(query)
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (error: Exception) {
            DesktopDiagnostics.background("audio version search", error)
            emptyList()
        }
    }
    private val storage = Dispatchers.IO.limitedParallelism(1)
    private val saveFailureFlow = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    val state: StateFlow<AudioVersionUiState> = finder.state
    val saveFailures: SharedFlow<Unit> = saveFailureFlow.asSharedFlow()

    fun offers(track: Track): Boolean = choices.offers(track)

    fun load(track: Track) = finder.find(
        AudioVersionRequest(
            trackId = track.id,
            title = track.title,
            artist = track.artist,
            durationMs = track.durationMs,
            officialVideoId = choices.officialVideoId(track),
            selectedVideoId = selectedVideoId(track)
        )
    )

    fun choose(track: Track, videoId: String) {
        if (state.value.trackId != track.id) return
        scope.launch {
            val versionChanged = try {
                withContext(storage) {
                    val alreadyChosen = selectedVideoId(track) == videoId
                    if (!alreadyChosen || choices.savedVideoId(track) != videoId) choices.choose(track, videoId)
                    !alreadyChosen
                }
            } catch (error: IOException) {
                DesktopDiagnostics.background("audio version choice", error)
                saveFailureFlow.tryEmit(Unit)
                return@launch
            }
            restart(track, versionChanged)
        }
    }

    private fun selectedVideoId(track: Track): String = choices.choiceFor(track)?.videoId ?: choices.officialVideoId(track)
}
