package com.luc4n3x.levyra.desktop.app.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.unit.dp
import androidx.compose.ui.use
import com.luc4n3x.levyra.desktop.core.model.AppLanguage
import com.luc4n3x.levyra.desktop.app.ui.i18n.LocalStrings
import com.luc4n3x.levyra.desktop.app.ui.i18n.stringsFor
import com.luc4n3x.levyra.desktop.app.ui.player.PlayerArtistSubtitle
import com.luc4n3x.levyra.desktop.app.ui.theme.LevyraTheme
import com.luc4n3x.levyra.desktop.core.model.ThemeMode
import com.luc4n3x.levyra.desktop.core.model.CollectionKind
import com.luc4n3x.levyra.desktop.core.model.CollectionRef
import com.luc4n3x.levyra.desktop.core.model.Track
import java.nio.file.Files
import java.nio.file.Path
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

@OptIn(ExperimentalComposeUiApi::class)
class PlayerArtistLinkTest {
    @Test fun severalArtistsOpenAMenuAndTheChosenOneOpens() {
        for (theme in listOf(ThemeMode.DARK, ThemeMode.LIGHT)) {
            val opened = mutableListOf<String>()
            scene("Fred De Palma, Anitta", opened, listOf("Fred De Palma", "Anitta"), theme).use { scene ->
                scene.settle()
                scene.click("Fred De Palma, Anitta")
                scene.settle()
                assertEquals(emptyList<String>(), opened)
                val output = Files.createDirectories(Path.of("build", "previews"))
                scene.render(SETTLED_NANOS).use { Files.write(output.resolve("artist-menu-$theme.png"), it.encodeToData()!!.bytes) }
                scene.click("Anitta")
                assertEquals(listOf("resolved:Anitta"), opened)
            }
        }
    }

    @Test fun aSingleArtistOpensDirectly() {
        val opened = mutableListOf<String>()
        scene("Queen", opened, emptyList()).use { scene ->
            scene.settle()
            scene.click("Queen")
            assertEquals(listOf("Queen"), opened)
        }
    }

    @Test fun aCombinedNameOpensItsOwnArtistWithoutAMenu() {
        val opened = mutableListOf<String>()
        scene("Tyler, The Creator", opened, listOf("Tyler, The Creator")).use { scene ->
            scene.settle()
            scene.click("Tyler, The Creator")
            scene.settle()
            assertEquals(listOf("resolved:Tyler, The Creator"), opened)
            assertNull(scene.node("Tyler"))
        }
    }

    private fun scene(credit: String, opened: MutableList<String>, artists: List<String>, theme: ThemeMode = ThemeMode.DARK) =
        ImageComposeScene(420, 260) {
            LevyraTheme(theme) {
                CompositionLocalProvider(LocalStrings provides stringsFor(AppLanguage.ENGLISH)) {
                    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                        Box(Modifier.padding(24.dp)) {
                            PlayerArtistSubtitle(
                                track = Track("id", "Title", credit, "Album", videoUrl = ""),
                                style = MaterialTheme.typography.bodyLarge,
                                onOpenArtist = { opened += it.url.ifBlank { it.title } },
                                resolveArtists = { artists.map { CollectionRef(it, it, url = "resolved:$it", kind = CollectionKind.ARTIST) } }
                            )
                        }
                    }
                }
            }
        }

    private fun ImageComposeScene.settle() {
        repeat(40) { frame -> render(frame * SETTLED_NANOS / 40).close() }
    }

    private fun ImageComposeScene.click(text: String) {
        var target = node(text)
        while (target != null && target.config.getOrNull(SemanticsActions.OnClick) == null) target = target.parent
        requireNotNull(target) { "No clickable node for $text" }
        target.config[SemanticsActions.OnClick].action!!.invoke()
    }

    private fun ImageComposeScene.node(text: String): SemanticsNode? =
        semanticsOwners.toList().asReversed().firstNotNullOfOrNull { find(it.rootSemanticsNode, text) }

    private fun find(node: SemanticsNode, text: String): SemanticsNode? {
        if (node.config.getOrNull(SemanticsProperties.Text).orEmpty().any { it.text == text }) return node
        return node.children.firstNotNullOfOrNull { find(it, text) }
    }

    private companion object {
        const val SETTLED_NANOS = 2_000_000_000L
    }
}
