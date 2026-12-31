package com.luc4n3x.levyra.desktop.app.ui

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
import com.luc4n3x.levyra.desktop.app.ui.components.AddToPlaylistDialog
import com.luc4n3x.levyra.desktop.app.ui.i18n.LocalStrings
import com.luc4n3x.levyra.desktop.app.ui.i18n.stringsFor
import com.luc4n3x.levyra.desktop.app.ui.theme.LevyraTheme
import com.luc4n3x.levyra.desktop.core.model.AppLanguage
import com.luc4n3x.levyra.desktop.core.model.ThemeMode
import com.luc4n3x.levyra.desktop.core.model.Track
import com.luc4n3x.levyra.desktop.core.storage.LocalPlaylist
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalComposeUiApi::class)
class AddToPlaylistDialogTest {
    private val strings = stringsFor(AppLanguage.ENGLISH)
    private val song = Track("song", "Song", "Artist", videoUrl = "https://music.youtube.com/watch?v=song")
    private var playlists by mutableStateOf(
        listOf(
            LocalPlaylist("morning", "Morning", 0L, listOf(song)),
            LocalPlaylist("evening", "Evening", 0L),
            LocalPlaylist("night", "Night", 0L)
        )
    )
    private var closed = 0

    @Test
    fun aSongGoesIntoSeveralPlaylistsBeforeTheListIsClosed() = ImageComposeScene(700, 800) {
        LevyraTheme(ThemeMode.DARK) {
            CompositionLocalProvider(LocalStrings provides strings) {
                AddToPlaylistDialog(
                    track = song,
                    playlists = playlists,
                    onAdd = { id -> playlists = playlists.map { if (it.id == id) it.copy(tracks = it.tracks + song) else it } },
                    onCreate = {},
                    onClose = { closed++ }
                )
            }
        }
    }.use { scene ->
        scene.settle()
        assertTrue(scene.marks("Morning · 1"))
        assertFalse(scene.marks("Evening · 0"))

        scene.click("Evening · 0")
        scene.click("Night · 0")
        assertTrue(scene.marks("Evening · 1"))
        assertTrue(scene.marks("Night · 1"))
        assertEquals(0, closed)

        scene.click(strings.close)
        assertEquals(1, closed)
    }

    private fun ImageComposeScene.marks(text: String): Boolean =
        row(text).config.getOrNull(SemanticsProperties.Selected) == true

    private fun ImageComposeScene.click(text: String) {
        row(text).config[SemanticsActions.OnClick].action!!.invoke()
        settle()
    }

    private fun ImageComposeScene.row(text: String): SemanticsNode =
        semanticsOwners.flatMap { it.rootSemanticsNode.withDescendants() }.first { node ->
            node.config.contains(SemanticsActions.OnClick) &&
                node.config.getOrNull(SemanticsProperties.Text).orEmpty().any { it.text == text }
        }

    private fun SemanticsNode.withDescendants(): List<SemanticsNode> =
        listOf(this) + children.flatMap { it.withDescendants() }

    private var frame = 0L

    private fun ImageComposeScene.settle() = repeat(30) {
        frame += 16_000_000L
        render(frame).close()
    }
}
