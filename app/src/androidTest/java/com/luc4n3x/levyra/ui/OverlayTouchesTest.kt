package com.luc4n3x.levyra.ui

import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import androidx.activity.compose.setContent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.luc4n3x.levyra.MainActivity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class OverlayTouchesTest {
    private var overlayTaps = 0
    private var behindTaps = 0

    @Test
    fun aTapThatMovesSlightlyStillPressesTheOverlayButton() {
        touchOverlay(stepPx = 1f, steps = 3) {
            Box(Modifier.fillMaxSize().clickable { overlayTaps++ })
        }

        assertEquals(1, overlayTaps)
        assertEquals(0, behindTaps)
    }

    @Test
    fun aSlowDragScrollsTheOverlayList() {
        val listState = LazyListState()
        touchOverlay(stepPx = -4f, steps = 60) {
            LazyColumn(Modifier.fillMaxSize(), state = listState) {
                items(80) { Box(Modifier.fillMaxWidth().height(96.dp)) }
            }
        }

        assertTrue(listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 0)
        assertEquals(0, behindTaps)
    }

    @Test
    fun anEmptyOverlayAreaKeepsTapsAwayFromTheScreenBehind() {
        touchOverlay(stepPx = 0f, steps = 0) {}

        assertEquals(0, behindTaps)
    }

    private fun touchOverlay(stepPx: Float, steps: Int, content: @Composable () -> Unit) {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                activity.setContent {
                    Box(Modifier.fillMaxSize()) {
                        Box(Modifier.fillMaxSize().clickable { behindTaps++ })
                        Box(Modifier.fillMaxSize().blockTouchesBehind()) { content() }
                    }
                }
            }
            instrumentation.waitForIdleSync()
            scenario.onActivity { it.window.decorView.dispatchDrag(stepPx, steps) }
            instrumentation.waitForIdleSync()
        }
    }

    private fun View.dispatchDrag(stepPx: Float, steps: Int) {
        val downTime = SystemClock.uptimeMillis()
        fun send(action: Int, step: Int) {
            val event = MotionEvent.obtain(downTime, downTime + step * 8L, action, width / 2f, height / 2f + step * stepPx, 0)
            dispatchTouchEvent(event)
            event.recycle()
        }
        send(MotionEvent.ACTION_DOWN, 0)
        for (step in 1..steps) send(MotionEvent.ACTION_MOVE, step)
        send(MotionEvent.ACTION_UP, steps + 1)
    }
}
