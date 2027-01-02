package com.luc4n3x.levyra.desktop.app.ui.components

import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.dp
import androidx.compose.ui.use
import com.luc4n3x.levyra.desktop.app.ui.i18n.LocalStrings
import com.luc4n3x.levyra.desktop.app.ui.i18n.stringsFor
import com.luc4n3x.levyra.desktop.app.ui.theme.LevyraTheme
import com.luc4n3x.levyra.desktop.core.model.AppLanguage
import com.luc4n3x.levyra.desktop.core.model.ThemeMode
import org.junit.Assert.assertEquals
import org.junit.Test

class MediaHeroTest {
    @Test
    fun typedDetailsSurviveTheSwitchBetweenWideAndNarrowLayouts() {
        val drafts = mutableSetOf<Any>()
        val heights = mutableListOf<Int>()
        var width by mutableStateOf(1000.dp)
        ImageComposeScene(1000, 800) {
            LevyraTheme(ThemeMode.DARK) {
                CompositionLocalProvider(LocalStrings provides stringsFor(AppLanguage.ENGLISH)) {
                    MediaHero(artworkUrl = "", onBack = {}, modifier = Modifier.width(width).onSizeChanged { heights += it.height }) {
                        val draft = remember { Any() }
                        SideEffect { drafts += draft }
                    }
                }
            }
        }.use { scene ->
            scene.render(0L)
            width = 500.dp
            scene.render(16_000_000L)
        }
        assertEquals("the cover moves above the text", 2, heights.distinct().size)
        assertEquals(1, drafts.size)
    }
}
