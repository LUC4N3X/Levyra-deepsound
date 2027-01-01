package com.luc4n3x.levyra.viewmodel

import java.nio.file.Files
import java.nio.file.Path
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class VideoSkipContractTest {

    private val viewModel = sequenceOf(
        Path.of("app/src/main/java/com/luc4n3x/levyra/viewmodel/LevyraViewModel.kt"),
        Path.of("src/main/java/com/luc4n3x/levyra/viewmodel/LevyraViewModel.kt")
    ).first(Files::exists).let(Files::readString).replace("\r\n", "\n")

    @Test
    fun `the next track is prepared from the same source that playback asks for`() {
        val playback = functionBody("private suspend fun CoroutineScope.resolveStandardPlayback(")
        val prefetch = functionBody("private suspend fun resolveQueuePrefetchTrack(")

        assertTrue(playback.contains("playbackSourceTrack(track, requestedVideoMode)"))
        assertTrue(prefetch.contains("playbackSourceTrack(track, videoMode)"))
        assertTrue(prefetch.contains("resolver.prefetch(source, videoMode)"))
    }

    @Test
    fun `the previous video stops before the next one is looked up`() {
        val playback = functionBody("private suspend fun CoroutineScope.resolveStandardPlayback(")
        val stop = playback.indexOf("!videoController.knowsVideoSource(track)) player.stop()")
        val lookup = playback.indexOf("playbackSourceTrack(")

        assertTrue(stop >= 0)
        assertTrue(lookup > stop)
    }

    @Test
    fun `skipping to the video being prepared keeps its preparation running`() {
        val cancel = functionBody("private fun cancelBackgroundWarmups(")
        val guard = "if (!isPreparingVideo(startingTrack)) {"

        assertTrue(functionBody("private fun startResolve(").contains("startingTrack = track)"))
        assertTrue(cancel.substringAfter(guard, "").substringBefore("}").contains("prefetchJob?.cancel()"))
        assertEquals(1, cancel.split("prefetchJob?.cancel()").size - 1)
    }

    private fun functionBody(signature: String): String {
        val body = viewModel.substringAfter("\n    $signature", "")
        assertTrue("Missing $signature", body.isNotEmpty())
        return body.substringBefore("\n    }\n")
    }
}
