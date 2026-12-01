package com.luc4n3x.levyra.desktop.app.ui.motion

import androidx.compose.material3.Surface
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.use
import com.luc4n3x.levyra.desktop.app.state.CollectionUiState
import com.luc4n3x.levyra.desktop.app.ui.components.TrackActions
import com.luc4n3x.levyra.desktop.app.ui.i18n.LocalStrings
import com.luc4n3x.levyra.desktop.app.ui.i18n.stringsFor
import com.luc4n3x.levyra.desktop.app.ui.screens.CollectionScreen
import com.luc4n3x.levyra.desktop.app.ui.theme.LevyraTheme
import com.luc4n3x.levyra.desktop.core.model.AppLanguage
import com.luc4n3x.levyra.desktop.core.model.CatalogPage
import com.luc4n3x.levyra.desktop.core.model.CollectionKind
import com.luc4n3x.levyra.desktop.core.model.CollectionRef
import com.luc4n3x.levyra.desktop.core.model.ThemeMode
import com.luc4n3x.levyra.desktop.core.model.Track
import java.nio.file.Files
import java.nio.file.Path
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalComposeUiApi::class)
class CollectionHeaderPreviewTest {
    @Test fun collectionHeaderStaysReachableAcrossWidthsAndDirections() {
        val strings = stringsFor(AppLanguage.ENGLISH)
        val state = CollectionUiState(
            ref = CollectionRef("preview", "Music for the long way home", "A collection with a longer artist name", url = "", kind = CollectionKind.ALBUM),
            page = CatalogPage(tracks = List(30) { Track("track-$it", "Recording ${it + 1}", "Artist", videoUrl = "", durationMs = 200_000) })
        )
        val actions = TrackActions("", { false }, { _, _ -> }, {}, {}, {}, {})
        val output = Files.createDirectories(Path.of("build", "previews"))
        for (width in listOf(800, 1200)) {
            for (direction in listOf(LayoutDirection.Ltr, LayoutDirection.Rtl)) {
                ImageComposeScene(width, 700) {
                    LevyraTheme(if (direction == LayoutDirection.Ltr) ThemeMode.DARK else ThemeMode.LIGHT) {
                        CompositionLocalProvider(LocalStrings provides strings, LocalLayoutDirection provides direction) {
                            Surface(Modifier.fillMaxSize()) {
                                CollectionScreen(state, actions, {}, {}, {}, {}, {}, {})
                            }
                        }
                    }
                }.use { scene ->
                    scene.render(0L).close()
                    scene.render(16_000_000L).use { image ->
                        val bytes = image.encodeToData()!!.bytes
                        Files.write(output.resolve("collection-$width-$direction.png"), bytes)
                        val bitmap = javax.imageio.ImageIO.read(java.io.ByteArrayInputStream(bytes))
                        val background = bitmap.getRGB(width / 2, 4)
                        assertTrue("Collapsed title/artwork must be invisible before scrolling at $width/$direction",
                            (80 until width - 80).all { x -> (12 until 56).all { y -> bitmap.getRGB(x, y) == background } })
                    }
                    val back = scene.semanticsOwners.firstNotNullOfOrNull { owner ->
                        findNode(owner.rootSemanticsNode) { it.config.getOrNull(SemanticsProperties.ContentDescription)?.contains(strings.close) == true }
                    }
                    assertNotNull("Missing collection back button at $width/$direction", back)
                    val bounds = back!!.boundsInRoot
                    assertTrue("Unreachable collection back button at $width/$direction: $bounds", bounds.left >= 0f && bounds.right <= width && bounds.top >= 0f && bounds.bottom <= 80f)
                }
            }
        }
    }

    private fun findNode(node: SemanticsNode, predicate: (SemanticsNode) -> Boolean): SemanticsNode? =
        if (predicate(node)) node else node.children.firstNotNullOfOrNull { findNode(it, predicate) }
}
