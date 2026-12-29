package com.luc4n3x.levyra

import android.app.Activity
import android.content.Intent
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.runner.lifecycle.ActivityLifecycleMonitorRegistry
import androidx.test.runner.lifecycle.Stage
import com.luc4n3x.levyra.ui.restartLevyra
import org.junit.After
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertSame
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MainActivitySingleInstanceDeviceTest {

    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context = instrumentation.targetContext

    @After
    fun closeScreens() = liveMainActivities().forEach(Activity::finish)

    @Test
    fun openingFromPlaybackNotificationReusesTheOpenScreen() {
        val screen = openFromLauncher()
        repeat(3) {
            open(Intent(context, MainActivity::class.java))
            assertSame(screen, liveMainActivities().single())
        }
    }

    @Test
    fun restartReplacesTheOpenScreen() {
        val screen = openFromLauncher()
        instrumentation.runOnMainSync { restartLevyra(screen) }
        Thread.sleep(3_000L)
        assertNotSame(screen, liveMainActivities().single())
    }

    private fun openFromLauncher(): Activity {
        open(requireNotNull(context.packageManager.getLaunchIntentForPackage(context.packageName)))
        return liveMainActivities().single()
    }

    private fun open(intent: Intent) {
        context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        Thread.sleep(3_000L)
    }

    private fun liveMainActivities(): List<Activity> {
        val live = mutableListOf<Activity>()
        instrumentation.runOnMainSync {
            Stage.entries.filter { it != Stage.DESTROYED }
                .flatMapTo(live, ActivityLifecycleMonitorRegistry.getInstance()::getActivitiesInStage)
        }
        return live.filterIsInstance<MainActivity>()
    }
}
