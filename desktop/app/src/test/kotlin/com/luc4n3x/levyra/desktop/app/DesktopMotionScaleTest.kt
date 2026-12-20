package com.luc4n3x.levyra.desktop.app

import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.awaitApplication
import androidx.compose.ui.window.rememberWindowState
import com.luc4n3x.levyra.desktop.core.model.DesktopSettings
import java.awt.GraphicsEnvironment
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assume.assumeFalse
import org.junit.Test

class DesktopMotionScaleTest {
    @Test
    fun scaleFollowsSpeedAndTheOffSwitch() {
        val scale = DesktopMotionScale()
        assertEquals(1f, scale.scaleFactor)
        scale.follow(DesktopSettings(animationSpeed = 2f))
        assertEquals(0.5f, scale.scaleFactor)
        scale.follow(DesktopSettings(animationSpeed = 0.5f))
        assertEquals(2f, scale.scaleFactor)
        scale.follow(DesktopSettings(animationsEnabled = false))
        assertEquals(0f, scale.scaleFactor)
    }

    @Test
    fun effectsInsideAWindowReadTheApplicationScale() {
        assumeFalse(GraphicsEnvironment.isHeadless())
        val scale = DesktopMotionScale().apply { follow(DesktopSettings(animationSpeed = 2f)) }
        var seen: Float? = null
        runBlocking(scale) {
            withTimeout(30_000) {
                awaitApplication {
                    Window(onCloseRequest = ::exitApplication, state = rememberWindowState(size = DpSize(120.dp, 80.dp))) {
                        LaunchedEffect(Unit) {
                            seen = coroutineContext[MotionDurationScale]?.scaleFactor
                            exitApplication()
                        }
                    }
                }
            }
        }
        assertEquals(0.5f, seen)
    }
}
