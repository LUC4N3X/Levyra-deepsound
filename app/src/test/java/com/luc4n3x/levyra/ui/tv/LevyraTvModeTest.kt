package com.luc4n3x.levyra.ui.tv

import androidx.compose.ui.input.key.Key
import com.luc4n3x.levyra.domain.LevyraTvMode
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.w3c.dom.Element

class LevyraTvModeTest {
    @Test
    fun automaticFollowsTheDeviceAndExplicitChoicesWin() {
        assertTrue(LevyraTvMode.Auto.activeOn(television = true))
        assertFalse(LevyraTvMode.Auto.activeOn(television = false))
        assertTrue(LevyraTvMode.Always.activeOn(television = false))
        assertFalse(LevyraTvMode.Never.activeOn(television = true))
    }

    @Test
    fun storedValuesRoundTripAndUnknownOnesFallBackToAutomatic() {
        LevyraTvMode.entries.forEach { assertEquals(it, LevyraTvMode.from(it.storageId)) }
        assertEquals(LevyraTvMode.Auto, LevyraTvMode.from(null))
        assertEquals(LevyraTvMode.Auto, LevyraTvMode.from("projector"))
    }

    @Test
    fun firstKeyOnHiddenControlsOnlyRevealsThem() {
        val controls = LevyraTvControls()
        assertFalse(controls.onKey(Key.DirectionCenter, down = true))
        assertFalse(controls.onKey(Key.DirectionCenter, down = false))

        controls.visible = false
        assertTrue(controls.onKey(Key.DirectionCenter, down = true))
        controls.visible = true
        assertTrue(controls.onKey(Key.DirectionCenter, down = true))
        assertTrue(controls.onKey(Key.DirectionCenter, down = false))
        assertFalse(controls.onKey(Key.DirectionCenter, down = true))
    }

    @Test
    fun aTouchThatRevealsTheControlsDoesNotPressThem() {
        val controls = LevyraTvControls().apply { visible = false }
        assertTrue(controls.onPointer(down = true))
        controls.visible = true
        assertTrue(controls.onPointer(down = true))
        assertTrue(controls.onPointer(down = false))

        assertFalse(controls.onPointer(down = true))
        controls.visible = false
        assertFalse(controls.onPointer(down = true))
        assertFalse(controls.onPointer(down = false))
    }

    @Test
    fun backAndMediaKeysWorkWithHiddenControls() {
        val controls = LevyraTvControls().apply { visible = false }
        assertFalse(controls.onKey(Key.Back, down = true))
        assertFalse(controls.onKey(Key.MediaPlayPause, down = true))
    }

    @Test
    fun manifestOffersATelevisionLauncherWithoutRequiringTelevisionHardware() {
        val manifest = DocumentBuilderFactory.newInstance().newDocumentBuilder()
            .parse(File("src/main/AndroidManifest.xml"))
        val features = manifest.elements("uses-feature").associate {
            it.getAttribute("android:name") to it.getAttribute("android:required")
        }
        assertEquals("false", features["android.software.leanback"])
        assertEquals("false", features["android.hardware.touchscreen"])
        assertEquals("false", features["android.hardware.microphone"])
        assertEquals("@drawable/tv_banner", manifest.elements("application").single().getAttribute("android:banner"))
        val launcher = manifest.elements("activity-alias").single { it.getAttribute("android:name") == ".tv.TvLauncherActivity" }
        assertEquals(".MainActivity", launcher.getAttribute("android:targetActivity"))
        val categories = launcher.getElementsByTagName("category")
        assertEquals(1, categories.length)
        assertEquals(
            "android.intent.category.LEANBACK_LAUNCHER",
            (categories.item(0) as Element).getAttribute("android:name")
        )
    }

    private fun org.w3c.dom.Document.elements(name: String): List<Element> =
        getElementsByTagName(name).let { nodes -> List(nodes.length) { nodes.item(it) as Element } }
}
