package com.luc4n3x.levyra.viewmodel

import java.nio.file.Files
import java.nio.file.Path
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StartupFavoritesMainThreadContractTest {

    private val viewModel = readSource("viewmodel/LevyraViewModel.kt")

    @Test
    fun `view model construction never waits on the favorites store`() {
        initBlocks(viewModel).forEach { block ->
            BlockingFavoriteReads.forEach { call ->
                assertFalse("ViewModel init must not call $call on the main thread", block.contains(call))
            }
        }
    }

    @Test
    fun `startup favorites load suspends under the favorite mutation lock`() {
        val startup = initBlocks(viewModel).single { it.contains("favoritesController.observeFavoriteStore()") }
        val load = startup.substringAfter("val startupFavorites = viewModelScope.async {", missingDelimiterValue = "")
            .substringBefore("val settings = startupSettings")

        assertTrue(load.contains("favoriteMutationMutex.withLock {"))
        assertTrue(load.contains("favoritesStore.loadSuspending()"))
        assertTrue(load.contains("favoritesStore.loadTimestampsSuspending()"))
        assertTrue(load.contains("favoritesController.refreshForgottenFavorites()"))
        assertTrue(startup.contains("val favorites = startupFavorites.await()"))

        val locked = load.substringAfter("favoriteMutationMutex.withLock {").substringBefore("favoritesController.refreshForgottenFavorites()")
        assertTrue(locked.indexOf("favoritesStore.loadSuspending()") in 0 until locked.indexOf("_state.update"))
    }

    @Test
    fun `startup work that reads favorites waits for them and queue restore does not`() {
        val startup = initBlocks(viewModel).single { it.contains("favoritesController.observeFavoriteStore()") }
        val ranking = startup.substringAfter("val startupTrackRanking = viewModelScope.async(Dispatchers.Default) {")
        val albums = ranking.substringAfter("val (rankedOrbit, rankedTracks) = startupTrackRanking.await()")
        val restore = startup.substringAfter("val restoreTransitionId = streamTransitionId").substringBefore("queueEngine.restore(")
        val pulse = startup.substringBefore("refreshListeningPulse(force = true)").substringAfterLast("viewModelScope.launch {")

        assertTrue(ranking.trimStart().startsWith("val favorites = startupFavorites.await()"))
        assertTrue(albums.trimStart().startsWith("val favorites = startupFavorites.await()"))
        assertTrue(pulse.trim().startsWith("startupFavorites.await()"))
        assertTrue(pulse.contains("listeningPulseRefreshJob?.join()"))
        assertFalse(restore.contains("startupFavorites"))
        assertFalse(restore.contains("startupTrackRanking"))
    }

    private fun initBlocks(source: String): List<String> =
        InitStart.findAll(source).map { match ->
            val rest = source.substring(match.range.last + 1)
            rest.substring(0, rest.indexOf("\n    }\n").takeIf { it >= 0 } ?: rest.length)
        }.toList().also { assertTrue("Missing init block", it.isNotEmpty()) }

    private fun readSource(relativePath: String): String =
        Files.readString(sourceFile(relativePath)).replace("\r\n", "\n")

    private fun sourceFile(relativePath: String): Path = sequenceOf(
        Path.of("app/src/main/java/com/luc4n3x/levyra/$relativePath"),
        Path.of("src/main/java/com/luc4n3x/levyra/$relativePath")
    ).firstOrNull(Files::exists) ?: error("Source file not found: $relativePath")

    private companion object {
        val InitStart = Regex("""\n {4}init \{""")
        val BlockingFavoriteReads = listOf("favoritesStore.load()", "favoritesStore.loadTimestamps()")
    }
}
