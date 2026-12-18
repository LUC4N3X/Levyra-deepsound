package com.luc4n3x.levyra.ui.tv

import android.os.SystemClock
import android.view.KeyEvent
import android.view.accessibility.AccessibilityNodeInfo
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.luc4n3x.levyra.MainActivity
import com.luc4n3x.levyra.domain.LevyraTvMode
import com.luc4n3x.levyra.domain.ListeningInsightsMetrics
import com.luc4n3x.levyra.domain.ListeningInsightsSnapshot
import com.luc4n3x.levyra.domain.RewindSummary
import com.luc4n3x.levyra.ui.LocalAnimationsEnabled
import com.luc4n3x.levyra.ui.i18n.LevyraStrings
import com.luc4n3x.levyra.ui.i18n.LocalLevyraStrings
import com.luc4n3x.levyra.ui.rewind.RewindPresentation
import com.luc4n3x.levyra.ui.rewind.RewindState
import com.luc4n3x.levyra.ui.theme.LevyraTheme
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

private const val OpenLabel = "Open nested screen"

@RunWith(AndroidJUnit4::class)
class LevyraTvNestedOverlayDeviceTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val strings = LevyraStrings.forCode("en")

    @Test
    fun rewindInsideAnotherOverlayKeepsFocusAfterNext() {
        instrumentation.setInTouchMode(false)
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                activity.setContentView(ComposeView(activity).apply { setContent { NestedRewind() } })
            }
            awaitFocus(OpenLabel)
            press(KeyEvent.KEYCODE_DPAD_CENTER)
            awaitFocusChange(OpenLabel)

            press(KeyEvent.KEYCODE_DPAD_DOWN)
            repeat(3) { if (focusedLabel() != strings.next) press(KeyEvent.KEYCODE_DPAD_RIGHT) }
            awaitFocus(strings.next)
            press(KeyEvent.KEYCODE_DPAD_CENTER)
            SystemClock.sleep(600)

            assertEquals(strings.next, focusedLabel())
            press(KeyEvent.KEYCODE_DPAD_LEFT)
            awaitFocus("2 / 3")
            press(KeyEvent.KEYCODE_DPAD_RIGHT)
            awaitFocus(strings.next)
        }
    }

    @Composable
    private fun NestedRewind() {
        val summary = RewindSummary(
            year = 2026,
            snapshot = ListeningInsightsSnapshot(metrics = ListeningInsightsMetrics(listenedMs = 60_000L, countedPlays = 1)),
            albums = emptyList(),
            months = List(12) { 0L },
            activeDays = 1,
            firstDay = null,
            lastDay = null
        )
        CompositionLocalProvider(LocalLevyraStrings provides strings, LocalAnimationsEnabled provides false) {
            LevyraTheme {
                LevyraTvModeProvider(LevyraTvMode.Always) {
                    LevyraOverlayVisibility(visible = true, enter = EnterTransition.None, exit = ExitTransition.None) {
                        var rewind by remember { mutableStateOf(false) }
                        Box(Modifier.fillMaxSize()) {
                            TextButton(onClick = { rewind = true }) { Text(OpenLabel) }
                            if (rewind) {
                                RewindPresentation(RewindState(listOf(2026), 2026, summary, loading = false), { rewind = false }, {}, {})
                            }
                        }
                    }
                }
            }
        }
    }

    private fun press(keyCode: Int) {
        instrumentation.sendKeyDownUpSync(keyCode)
        instrumentation.waitForIdleSync()
        SystemClock.sleep(150)
    }

    private fun awaitFocus(label: String) = await("Focus did not reach $label") { it == label }

    private fun awaitFocusChange(label: String) = await("Focus did not leave $label") { it != null && it != label }

    private fun await(message: String, accepts: (String?) -> Boolean) {
        val deadline = SystemClock.uptimeMillis() + 10_000L
        while (SystemClock.uptimeMillis() < deadline) {
            if (accepts(focusedLabel())) return
            SystemClock.sleep(50)
        }
        throw AssertionError("$message, it is on ${focusedLabel()}")
    }

    private fun focusedLabel(): String? =
        instrumentation.uiAutomation.rootInActiveWindow?.findFocus(AccessibilityNodeInfo.FOCUS_INPUT)?.let(::labelOf)

    private fun labelOf(node: AccessibilityNodeInfo): String? =
        node.contentDescription?.toString()
            ?: node.text?.toString()
            ?: (0 until node.childCount).firstNotNullOfOrNull { index -> node.getChild(index)?.let(::labelOf) }
}
