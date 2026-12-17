package com.luc4n3x.levyra.desktop.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.InternalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.use
import com.luc4n3x.levyra.desktop.app.ui.components.LevyraFocusIndication
import org.jetbrains.skia.Bitmap
import org.junit.Assert.assertEquals
import org.junit.Test

@OptIn(ExperimentalComposeUiApi::class, InternalComposeUiApi::class)
class LevyraFocusIndicationTest {
    @Test
    fun keyboardFocusDrawsARingAroundTheControl() {
        ImageComposeScene(100, 100) {
            Box(Modifier.fillMaxSize().background(Color.Red).clickable(null, LevyraFocusIndication) {})
        }.use { scene ->
            assertEquals(RED, scene.topEdge())
            scene.sendKeyEvent(KeyEvent(Key.Tab, KeyEventType.KeyDown))
            scene.sendKeyEvent(KeyEvent(Key.Tab, KeyEventType.KeyUp))
            assertEquals(WHITE, scene.topEdge())
        }
    }

    private fun ImageComposeScene.topEdge(): Int = render().use { image ->
        Bitmap.makeFromImage(image).use { it.getColor(50, 0) }
    }

    private companion object {
        const val RED = 0xFFFF0000.toInt()
        const val WHITE = 0xFFFFFFFF.toInt()
    }
}
