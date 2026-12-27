package com.luc4n3x.levyra.ui.components

import android.Manifest
import android.os.Build
import android.os.SystemClock
import android.view.MotionEvent
import androidx.activity.compose.setContent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.luc4n3x.levyra.MainActivity
import com.luc4n3x.levyra.ui.theme.LevyraTheme
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class LevyraFastScrollbarTouchTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val density = instrumentation.targetContext.resources.displayMetrics.density
    private val listState = LazyListState()
    private val rowTaps = AtomicInteger()
    private val bottomInset = mutableStateOf(0.dp)

    @Test
    fun rowsBesideTheThumbStayTappableWhileTheScrollbarIsShown() = withScrolledList { width, height ->
        val x = width - 12 * density
        touch(MotionEvent.ACTION_DOWN, x, height * 0.85f)
        touch(MotionEvent.ACTION_UP, x, height * 0.85f)
        SystemClock.sleep(300)
        assertTrue("The scrollbar swallowed the tap", rowTaps.get() == 1)
    }

    @Test
    fun draggingTheThumbReachesTheEndOfTheList() = dragToTheEnd()

    @Test
    fun theDragSurvivesATrackHeightChange() = dragToTheEnd { bottomInset.value = 80.dp }

    private fun dragToTheEnd(halfway: () -> Unit = {}) = withScrolledList { width, height ->
        val x = width - 12 * density
        val thumb = 52 * density
        val visible = listState.layoutInfo.visibleItemsInfo.size - 1
        val start = listState.firstVisibleItemIndex / (ROWS - visible).toFloat() * (height - thumb) + thumb / 2f
        touch(MotionEvent.ACTION_DOWN, x, start)
        repeat(DRAG_STEPS) { step ->
            if (step == DRAG_STEPS / 2) halfway()
            touch(MotionEvent.ACTION_MOVE, x, start + (height - 1f - start) * (step + 1) / DRAG_STEPS)
            SystemClock.sleep(16)
        }
        touch(MotionEvent.ACTION_UP, x, height - 1f)
        SystemClock.sleep(300)
        assertFalse("The drag did not reach the last row", listState.canScrollForward)
        assertTrue("The drag tapped a row", rowTaps.get() == 0)
    }

    private fun withScrolledList(check: (width: Float, height: Float) -> Unit) {
        grantStartupPermission()
        val scrolled = CountDownLatch(1)
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            var width = 0f
            var height = 0f
            scenario.onActivity { activity ->
                activity.setContent {
                    LevyraTheme {
                        Box(Modifier.fillMaxSize()) {
                            LazyColumn(Modifier.fillMaxSize(), state = listState, contentPadding = PaddingValues(bottom = 160.dp)) {
                                items(ROWS) { index ->
                                    Box(Modifier.fillMaxWidth().height(64.dp).clickable { rowTaps.incrementAndGet() }) {
                                        Text("Row $index")
                                    }
                                }
                            }
                            LevyraExpressiveScrollbar(listState, Modifier.align(Alignment.TopEnd).padding(bottom = bottomInset.value))
                        }
                        LaunchedEffect(Unit) {
                            listState.animateScrollToItem(ROWS / 2)
                            scrolled.countDown()
                        }
                    }
                }
                width = activity.window.decorView.width.toFloat()
                height = activity.window.decorView.height.toFloat()
            }
            assertTrue("The list did not scroll", scrolled.await(20, TimeUnit.SECONDS))
            SystemClock.sleep(400)
            check(width, height)
        }
    }

    private fun grantStartupPermission() {
        val permission = when {
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU -> Manifest.permission.POST_NOTIFICATIONS
            Build.VERSION.SDK_INT <= Build.VERSION_CODES.P -> Manifest.permission.WRITE_EXTERNAL_STORAGE
            else -> return
        }
        instrumentation.uiAutomation.grantRuntimePermission(instrumentation.targetContext.packageName, permission)
    }

    private var downTime = 0L

    private fun touch(action: Int, x: Float, y: Float) {
        val now = SystemClock.uptimeMillis()
        if (action == MotionEvent.ACTION_DOWN) downTime = now
        val event = MotionEvent.obtain(downTime, now, action, x, y, 0)
        instrumentation.sendPointerSync(event)
        event.recycle()
    }

    private companion object {
        const val ROWS = 300
        const val DRAG_STEPS = 30
    }
}
