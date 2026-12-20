package com.luc4n3x.levyra.desktop.app.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.InternalComposeUiApi
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.use
import com.luc4n3x.levyra.desktop.app.ui.screens.AnimationSpeedSlider
import com.luc4n3x.levyra.desktop.core.model.DesktopSettings
import com.luc4n3x.levyra.ui.i18n.LevyraL10n
import org.junit.Assert.assertEquals
import org.junit.Test

@OptIn(ExperimentalComposeUiApi::class, InternalComposeUiApi::class)
class AnimationSpeedSliderTest {
    @Test
    fun arrowKeysMoveOneSpeedStop() {
        var settings by mutableStateOf(DesktopSettings())
        ImageComposeScene(600, 300) {
            AnimationSpeedSlider(settings, LevyraL10n.app("en")) { settings = it(settings) }
        }.use { scene ->
            scene.press(Key.Tab)
            scene.press(Key.DirectionRight)
            assertEquals(1.25f, settings.animationSpeed)
            assertEquals("Animation speed · 1.25×", scene.shownSpeed())
            scene.press(Key.DirectionRight)
            assertEquals(1.5f, settings.animationSpeed)
            assertEquals("Animation speed · 1.5×", scene.shownSpeed())
            repeat(3) { scene.press(Key.DirectionLeft) }
            assertEquals(0.75f, settings.animationSpeed)
            assertEquals("Animation speed · 0.75×", scene.shownSpeed())
        }
    }

    private fun ImageComposeScene.press(key: Key) {
        render().close()
        sendKeyEvent(KeyEvent(key, KeyEventType.KeyDown))
        sendKeyEvent(KeyEvent(key, KeyEventType.KeyUp))
        render().close()
    }

    private fun ImageComposeScene.shownSpeed(): String? =
        semanticsOwners.flatMap { texts(it.rootSemanticsNode) }.singleOrNull { "×" in it }

    private fun texts(node: SemanticsNode): List<String> =
        node.config.getOrNull(SemanticsProperties.Text).orEmpty().map { it.text } + node.children.flatMap(::texts)
}
