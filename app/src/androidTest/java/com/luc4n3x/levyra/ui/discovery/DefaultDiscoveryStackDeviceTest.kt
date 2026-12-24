package com.luc4n3x.levyra.ui.discovery

import android.graphics.Rect
import android.os.ParcelFileDescriptor
import android.os.SystemClock
import android.view.accessibility.AccessibilityNodeInfo
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.luc4n3x.levyra.MainActivity
import com.luc4n3x.levyra.ui.i18n.discoveryCopy
import com.luc4n3x.levyra.ui.i18n.smartMusicCopy
import com.luc4n3x.levyra.ui.theme.LevyraTheme
import com.luc4n3x.levyra.ui.theme.LevyraThemeController
import com.luc4n3x.levyra.ui.theme.LevyraThemes
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference
import kotlin.math.roundToInt

@RunWith(AndroidJUnit4::class)
class DefaultDiscoveryStackDeviceTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()

    @Test
    fun discoveryHandlesRecompositionAndSwipesAfterAnOverlay() {
        val copy = discoveryCopy("en")
        val openCount = AtomicInteger()
        val model = DiscoveryTeaserModel(emptyList(), true, copy, smartMusicCopy("en")) { openCount.incrementAndGet() }
        val animationsEnabled = mutableStateOf(true)
        val overlayOpen = mutableStateOf(false)
        val composedBackground = AtomicReference<Color>()

        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            var density = 1f
            scenario.onActivity { activity ->
                density = activity.resources.displayMetrics.density
                activity.setContent {
                    LevyraTheme(animationsEnabled = animationsEnabled.value) {
                        Box(Modifier.fillMaxSize()) {
                            LazyColumn {
                                item(key = "home-discovery") {
                                    val background = MaterialTheme.colorScheme.background
                                    SideEffect { composedBackground.set(background) }
                                    DefaultDiscoveryStack(model, 16.dp, animationsEnabled.value)
                                }
                            }
                            if (overlayOpen.value) Surface(Modifier.fillMaxSize()) {}
                        }
                    }
                }
            }
            discoveryTile(copy.start)
            for (enabled in listOf(false, true, false)) {
                scenario.onActivity { overlayOpen.value = true }
                instrumentation.waitForIdleSync()
                for (pureBlack in listOf(true, false)) {
                    val previousBackground = composedBackground.get()
                    scenario.onActivity { LevyraThemeController.apply(LevyraThemes.LEVYRA_AURA, pureBlack = pureBlack) }
                    val deadline = SystemClock.uptimeMillis() + 5_000
                    while (composedBackground.get() == previousBackground && SystemClock.uptimeMillis() < deadline) SystemClock.sleep(16)
                    assertNotEquals("Palette with pureBlack=$pureBlack was not composed", previousBackground, composedBackground.get())
                }
                scenario.onActivity { animationsEnabled.value = enabled }
                scenario.moveToState(Lifecycle.State.CREATED)
                scenario.moveToState(Lifecycle.State.RESUMED)
                scenario.onActivity { overlayOpen.value = false }
                val tile = discoveryTile(copy.start)
                val bounds = Rect().also(tile::getBoundsInScreen)
                val previousOpens = openCount.get()

                swipe(bounds, (36 * density).roundToInt())
                instrumentation.waitForIdleSync()
                assertEquals(previousOpens, openCount.get())
                swipe(bounds, (136 * density).roundToInt())
                instrumentation.waitForIdleSync()
                assertEquals(previousOpens + 1, openCount.get())
                assertTrue(discoveryTile(copy.start).performAction(AccessibilityNodeInfo.ACTION_CLICK))
                instrumentation.waitForIdleSync()
                assertEquals(previousOpens + 2, openCount.get())
            }
        }
    }

    private fun discoveryTile(actionLabel: String): AccessibilityNodeInfo {
        val deadline = SystemClock.uptimeMillis() + 5_000
        var currentWindow: AccessibilityNodeInfo?
        do {
            currentWindow = instrumentation.uiAutomation.rootInActiveWindow
            nodesIn(currentWindow).firstOrNull { node ->
                node.actionList.any { it.id == AccessibilityNodeInfo.ACTION_CLICK && it.label?.toString() == actionLabel }
            }?.let { return it }
            SystemClock.sleep(50)
        } while (SystemClock.uptimeMillis() < deadline)
        val labels = nodesIn(currentWindow).flatMap { node ->
            sequenceOf(node.text, node.contentDescription) + node.actionList.asSequence().map { it.label }
        }.filterNotNull().take(20).toList()
        error("Discovery action '$actionLabel' missing in ${currentWindow?.packageName}. Visible labels $labels")
    }

    private fun nodesIn(node: AccessibilityNodeInfo?): Sequence<AccessibilityNodeInfo> = sequence {
        if (node == null) return@sequence
        yield(node)
        for (index in 0 until node.childCount) {
            yieldAll(nodesIn(node.getChild(index)))
        }
    }

    private fun swipe(bounds: Rect, distancePx: Int) {
        val x = bounds.centerX() - distancePx / 2
        val y = bounds.centerY()
        val command = "input swipe $x $y ${x + distancePx} $y 250"
        val output = ParcelFileDescriptor.AutoCloseInputStream(instrumentation.uiAutomation.executeShellCommand(command))
            .bufferedReader().use { it.readText() }
        assertTrue(output, output.isBlank())
    }
}
