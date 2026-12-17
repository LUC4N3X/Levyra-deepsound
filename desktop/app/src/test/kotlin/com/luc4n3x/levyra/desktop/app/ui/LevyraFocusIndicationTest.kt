package com.luc4n3x.levyra.desktop.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.InternalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.use
import com.luc4n3x.levyra.desktop.app.ui.components.CookieShape
import com.luc4n3x.levyra.desktop.app.ui.components.LevyraFocusIndication
import com.luc4n3x.levyra.desktop.app.ui.components.LevyraShapedFocusIndication
import org.jetbrains.skia.Bitmap
import org.junit.Assert.assertEquals
import org.junit.Test
import kotlin.math.cos
import kotlin.math.sin

@OptIn(ExperimentalComposeUiApi::class, InternalComposeUiApi::class)
class LevyraFocusIndicationTest {
    @Test
    fun keyboardFocusDrawsARingAroundTheControl() {
        ImageComposeScene(100, 100) {
            Box(Modifier.fillMaxSize().background(Color.Red).clickable(null, LevyraFocusIndication) {})
        }.use { scene ->
            assertEquals(RED, scene.topEdge())
            scene.pressTab()
            assertEquals(WHITE, scene.topEdge())
        }
    }

    @Test
    fun theRingFollowsAClippedShapeInEveryDirection() {
        ImageComposeScene(100, 100) {
            Box(
                Modifier.fillMaxSize().clip(CookieShape).background(Color.Red)
                    .clickable(null, LevyraShapedFocusIndication(CookieShape)) {}
            )
        }.use { scene ->
            scene.render().close()
            scene.pressTab()
            scene.render().use { image ->
                Bitmap.makeFromImage(image).use { bitmap ->
                    val visible = (0 until 360 step 5).count { degrees -> bitmap.hasRingAt(degrees) }
                    assertEquals(72, visible)
                }
            }
        }
    }

    private fun ImageComposeScene.pressTab() {
        sendKeyEvent(KeyEvent(Key.Tab, KeyEventType.KeyDown))
        sendKeyEvent(KeyEvent(Key.Tab, KeyEventType.KeyUp))
    }

    private fun Bitmap.hasRingAt(degrees: Int): Boolean {
        val angle = Math.toRadians(degrees.toDouble())
        return (30..49).any { radius ->
            getColor((50 + radius * cos(angle)).toInt(), (50 + radius * sin(angle)).toInt()) and 0xFF > 200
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
