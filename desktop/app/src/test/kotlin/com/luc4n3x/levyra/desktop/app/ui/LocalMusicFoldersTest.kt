package com.luc4n3x.levyra.desktop.app.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.use
import com.luc4n3x.levyra.desktop.app.state.LocalMusicUiState
import com.luc4n3x.levyra.desktop.app.ui.components.TrackActions
import com.luc4n3x.levyra.desktop.app.ui.i18n.LocalStrings
import com.luc4n3x.levyra.desktop.app.ui.i18n.stringsFor
import com.luc4n3x.levyra.desktop.app.ui.screens.LocalMusicScreen
import com.luc4n3x.levyra.desktop.app.ui.theme.LevyraTheme
import com.luc4n3x.levyra.desktop.core.localmusic.LocalFolder
import com.luc4n3x.levyra.desktop.core.localmusic.LocalLibraryData
import com.luc4n3x.levyra.desktop.core.localmusic.LocalTrack
import com.luc4n3x.levyra.desktop.core.model.AppLanguage
import com.luc4n3x.levyra.desktop.core.model.ThemeMode
import com.luc4n3x.levyra.desktop.core.model.Track
import java.nio.file.Files
import java.nio.file.Path
import java.util.Locale
import java.util.concurrent.CompletableFuture
import java.util.concurrent.TimeUnit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalComposeUiApi::class)
class LocalMusicFoldersTest {
    private val strings = stringsFor(AppLanguage.ENGLISH)
    private val library = LocalLibraryData(
        folders = listOf(LocalFolder("music", "/music")),
        tracks = (1..60).map { track("/music/Artist %02d/Song %02d.mp3".format(Locale.ROOT, it, it)) } +
            (1..40).map { track("/music/Artist 50/Disc %02d/Take %02d.mp3".format(Locale.ROOT, it, it)) } +
            track("/music/Loose.mp3")
    )

    @Test
    fun aSingleLibraryFolderShowsItsContentAndBackReturnsToTheParent() = scene { _ ->
        openFolders()
        preview("root")
        assertTrue(shows("Artist 01"))
        assertFalse(shows(BACK))

        scrollTo(HEADER_ITEMS + 49)
        click("Artist 50")
        preview("folder")
        assertTrue(shows("Disc 01"))
        assertFalse(shows("Artist 02"))

        click("Disc 01")
        preview("tracks")
        assertTrue(shows("Take 01"))

        click(BACK)
        assertTrue(shows("Disc 02"))
        click(BACK)
        assertTrue(shows("Artist 50"))
        assertFalse(shows(BACK))
    }

    @Test
    fun severalLibraryFoldersAreListedFirst() = scene(
        LocalLibraryData(
            folders = listOf(LocalFolder("a", "/music"), LocalFolder("b", "/podcasts")),
            tracks = listOf(track("/music/One.mp3"), track("/podcasts/Two.mp3"))
        )
    ) { _ ->
        openFolders()
        assertTrue(shows("podcasts"))

        click("music")
        assertTrue(shows("One"))
        assertFalse(shows("Two"))

        click(BACK)
        assertTrue(shows("podcasts"))
    }

    @Test
    fun aLongFolderKeepsItsPositionWhileASubfolderStartsAtTheTop() = scene { _ ->
        openFolders()
        scrollTo(HEADER_ITEMS + 49)
        assertTrue(shows("Artist 50"))
        assertFalse(shows("Artist 01"))

        click("Artist 50")
        assertTrue(shows("Disc 01"))

        click(BACK)
        assertTrue(shows("Artist 50"))
        assertFalse(shows("Artist 01"))
    }

    @Test
    fun searchingListsMatchingFoldersAndOpensThem() = scene { _ ->
        openFolders()
        search("disc 07")
        awaitText("/music/Artist 50/Disc 07 · 1 track · 0:01")
        assertFalse(shows("Take 07"))
        assertFalse(shows("Artist 07"))

        click("Disc 07")
        assertTrue(shows("Take 07"))

        click(BACK)
        assertTrue(shows("Disc 01"))
        click(BACK)
        assertTrue(shows("Artist 01"))

        search("nothing like this")
        awaitText(strings.searchNoResults)
    }

    @Test
    fun playingATrackQueuesOnlyTheTracksOfItsFolder() = scene { played ->
        openFolders()
        click("Artist 01")
        click("Song 01")

        val (queue, index) = played.get(10, TimeUnit.SECONDS)
        assertEquals(listOf("Song 01"), queue.map { it.title })
        assertEquals(0, index)
    }

    @Test
    fun aSingleLibraryFolderCanBePlayedWhole() = scene(
        LocalLibraryData(
            folders = listOf(LocalFolder("music", "/music")),
            tracks = listOf(track("/music/Loose.mp3"), track("/music/Rock/Song.mp3"))
        )
    ) { played ->
        assertFalse(shows(strings.playAll))
        openFolders()
        assertTrue(shows(strings.localMusicAddFolder))
        preview("play-all")
        press(clickable(strings.playAll).first())

        val (queue, index) = played.get(10, TimeUnit.SECONDS)
        assertEquals(listOf("Loose", "Song"), queue.map { it.title })
        assertEquals(0, index)
    }

    private fun scene(
        library: LocalLibraryData = this.library,
        block: ImageComposeScene.(CompletableFuture<Pair<List<Track>, Int>>) -> Unit
    ) {
        val played = CompletableFuture<Pair<List<Track>, Int>>()
        val actions = TrackActions("", { false }, { tracks, index -> played.complete(tracks to index) }, {}, {}, {}, {})
        ImageComposeScene(1200, 1000) {
            LevyraTheme(ThemeMode.DARK) {
                CompositionLocalProvider(LocalStrings provides strings) {
                    Surface(color = MaterialTheme.colorScheme.background) {
                        LocalMusicScreen(LocalMusicUiState(library.folders, library.index), actions, {}, {}, {}, {})
                    }
                }
            }
        }.use {
            it.settle()
            it.block(played)
        }
    }

    private fun ImageComposeScene.openFolders() = click(strings.filterFolders)

    private fun ImageComposeScene.click(text: String) = press(clickable(text).last())

    private fun ImageComposeScene.clickable(text: String): List<SemanticsNode> =
        nodes().filter { it.has(text) && it.config.contains(SemanticsActions.OnClick) }

    private fun ImageComposeScene.press(node: SemanticsNode) {
        node.config[SemanticsActions.OnClick].action!!.invoke()
        settle()
    }

    private fun ImageComposeScene.search(text: String) {
        val field = nodes().first { it.config.contains(SemanticsActions.SetText) }
        field.config[SemanticsActions.SetText].action!!.invoke(AnnotatedString(text))
        settle()
    }

    private fun ImageComposeScene.awaitText(text: String) {
        val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(10)
        while (!shows(text)) {
            assertTrue("Timed out waiting for $text", System.nanoTime() < deadline)
            Thread.sleep(20)
            settle()
        }
    }

    private fun ImageComposeScene.scrollTo(index: Int) {
        val list = nodes().first { it.config.contains(SemanticsActions.ScrollToIndex) }
        list.config[SemanticsActions.ScrollToIndex].action!!.invoke(index)
        settle()
    }

    private fun ImageComposeScene.shows(text: String): Boolean = nodes().any { it.has(text) }

    private var frame = 0L

    private fun ImageComposeScene.settle() = repeat(30) {
        frame += 16_000_000L
        render(frame).close()
    }

    private fun ImageComposeScene.preview(name: String) {
        val output = Files.createDirectories(Path.of("build", "previews"))
        render(frame).use { Files.write(output.resolve("local-$name.png"), it.encodeToData()!!.bytes) }
    }

    private fun ImageComposeScene.nodes(): List<SemanticsNode> =
        semanticsOwners.flatMap { it.rootSemanticsNode.withDescendants() }

    private fun SemanticsNode.withDescendants(): List<SemanticsNode> =
        listOf(this) + children.flatMap { it.withDescendants() }

    private fun SemanticsNode.has(text: String): Boolean =
        config.getOrNull(SemanticsProperties.Text)?.any { it.text == text } == true ||
            config.getOrNull(SemanticsProperties.ContentDescription)?.contains(text) == true

    private fun track(path: String) = LocalTrack(
        id = path,
        path = path,
        title = path.substringAfterLast('/').removeSuffix(".mp3"),
        durationMs = 1_000L
    )

    private companion object {
        const val HEADER_ITEMS = 4
        const val BACK = "Back"
    }
}
