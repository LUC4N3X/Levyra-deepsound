package com.luc4n3x.levyra.desktop.app.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.use
import com.luc4n3x.levyra.desktop.app.ui.components.TrackActions
import com.luc4n3x.levyra.desktop.app.ui.i18n.LocalStrings
import com.luc4n3x.levyra.desktop.app.ui.i18n.stringsFor
import com.luc4n3x.levyra.desktop.app.ui.screens.LibraryScreen
import com.luc4n3x.levyra.desktop.app.ui.theme.LevyraTheme
import com.luc4n3x.levyra.desktop.core.model.AppLanguage
import com.luc4n3x.levyra.desktop.core.model.ThemeMode
import com.luc4n3x.levyra.desktop.core.model.Track
import com.luc4n3x.levyra.desktop.core.storage.DownloadData
import com.luc4n3x.levyra.desktop.core.storage.DownloadRecord
import com.luc4n3x.levyra.desktop.core.storage.DownloadStatus
import com.luc4n3x.levyra.desktop.core.storage.LibraryData
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalComposeUiApi::class)
class LibraryDownloadsTest {
    private val strings = stringsFor(AppLanguage.ENGLISH)
    private var downloads by mutableStateOf(DownloadData(List(150) { record(it) }))

    @Test
    fun aLongDownloadQueueCanBeCancelledResumedAndClearedAtOnce() = ImageComposeScene(1200, 1000) {
        LevyraTheme(ThemeMode.DARK) {
            CompositionLocalProvider(LocalStrings provides strings) {
                Surface(color = MaterialTheme.colorScheme.background) {
                    LibraryScreen(
                        library = LibraryData(),
                        downloads = downloads,
                        actions = TrackActions("", { false }, { _, _ -> }, {}, {}, {}, {}),
                        onOpenPlaylist = {}, onOpenArtist = {}, onCreatePlaylist = {}, spotifyLibrary = {},
                        onImportUrl = {}, onImportPlaylist = {}, onClearHistory = {}, onOpenDownloadsFolder = {},
                        onCancelDownload = {},
                        onCancelDownloads = { downloads = DownloadData(downloads.records.map { it.copy(status = DownloadStatus.CANCELLED) }) },
                        onResumeCancelledDownloads = { downloads = DownloadData(downloads.records.map { it.copy(status = DownloadStatus.QUEUED) }) },
                        onDeleteCancelledDownloads = { downloads = DownloadData() },
                        onRetryDownload = {}, onDeleteDownload = {}
                    )
                }
            }
        }
    }.use { scene ->
        scene.settle()
        scene.click("Offline")
        assertTrue(scene.shows("Downloads in progress · 150"))

        scene.click(strings.downloadCancel)
        assertFalse(scene.nodes().any { it.text().startsWith("Downloads in progress") })
        assertTrue(downloads.records.none { it.isActive })
        assertTrue(scene.shows("Cancelled · 150"))

        scene.click("Resume download")
        assertTrue(scene.shows("Downloads in progress · 150"))

        scene.click(strings.downloadCancel)
        scene.click(strings.downloadRemove)
        assertTrue(downloads.records.isEmpty())
    }

    private fun record(index: Int) =
        DownloadRecord("song$index", Track("song$index", "Song $index", "Artist", videoUrl = "https://music.youtube.com/watch?v=song$index"), DownloadStatus.QUEUED, updatedAt = index.toLong())

    private fun ImageComposeScene.click(text: String) {
        nodes().first { it.text() == text && it.config.contains(SemanticsActions.OnClick) }
            .config[SemanticsActions.OnClick].action!!.invoke()
        settle()
    }

    private fun ImageComposeScene.shows(text: String): Boolean = nodes().any { it.text() == text }

    private var frame = 0L

    private fun ImageComposeScene.settle() = repeat(30) {
        frame += 16_000_000L
        render(frame).close()
    }

    private fun ImageComposeScene.nodes(): List<SemanticsNode> =
        semanticsOwners.flatMap { it.rootSemanticsNode.withDescendants() }

    private fun SemanticsNode.withDescendants(): List<SemanticsNode> =
        listOf(this) + children.flatMap { it.withDescendants() }

    private fun SemanticsNode.text(): String =
        config.getOrNull(SemanticsProperties.Text)?.firstOrNull()?.text.orEmpty()
}
