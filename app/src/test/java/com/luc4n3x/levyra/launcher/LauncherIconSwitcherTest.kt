package com.luc4n3x.levyra.launcher

import android.content.pm.PackageManager
import com.luc4n3x.levyra.domain.LevyraAppIcon
import com.luc4n3x.levyra.ui.i18n.LevyraStrings
import com.luc4n3x.levyra.ui.i18n.iconStudioCopy
import java.nio.file.Files
import java.nio.file.Path
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LauncherIconSwitcherTest {

    private val enabled = PackageManager.COMPONENT_ENABLED_STATE_ENABLED
    private val disabled = PackageManager.COMPONENT_ENABLED_STATE_DISABLED
    private val default = PackageManager.COMPONENT_ENABLED_STATE_DEFAULT

    @Test
    fun `fresh install keeps the original launcher entry`() {
        val states = LevyraAppIcon.entries.associateWith { default }

        assertEquals(LevyraAppIcon.Default, LauncherIconSwitcher.selectedIcon(states))
        assertTrue(LauncherIconSwitcher.isApplied(states, LevyraAppIcon.Default))
    }

    @Test
    fun `explicitly enabled alternative is the selected icon`() {
        val states = LevyraAppIcon.entries.associateWith { default } +
            mapOf(LevyraAppIcon.Default to disabled, LevyraAppIcon.Onyx to enabled)

        assertEquals(LevyraAppIcon.Onyx, LauncherIconSwitcher.selectedIcon(states))
        assertTrue(LauncherIconSwitcher.isApplied(states, LevyraAppIcon.Onyx))
    }

    @Test
    fun `every plan leaves exactly one launcher entry and enables the target first`() {
        LevyraAppIcon.entries.forEach { target ->
            val plan = LauncherIconSwitcher.plan(target)
            val states = plan.toMap()

            assertEquals(target, plan.first().first)
            assertEquals(LevyraAppIcon.entries.toSet(), states.keys)
            assertTrue(target.id, LauncherIconSwitcher.isApplied(states, target))
            assertEquals(target, LauncherIconSwitcher.selectedIcon(states))
            LevyraAppIcon.entries.filter { it != target }.forEach { other ->
                assertFalse("${target.id} vs ${other.id}", LauncherIconSwitcher.isApplied(states, other))
            }
        }
    }

    @Test
    fun `two visible launcher entries are not considered applied`() {
        val states = LevyraAppIcon.entries.associateWith { default } + mapOf(LevyraAppIcon.Ocean to enabled)

        assertEquals(LevyraAppIcon.Ocean, LauncherIconSwitcher.selectedIcon(states))
        assertFalse(LauncherIconSwitcher.isApplied(states, LevyraAppIcon.Ocean))
    }

    @Test
    fun `hidden original entry without alternative falls back to the original icon`() {
        val states = LevyraAppIcon.entries.associateWith { default } + mapOf(LevyraAppIcon.Default to disabled)

        assertEquals(LevyraAppIcon.Default, LauncherIconSwitcher.selectedIcon(states))
        assertFalse(LauncherIconSwitcher.isApplied(states, LevyraAppIcon.Default))
    }

    @Test
    fun `manifest declares one launcher alias per icon with its own artwork`() {
        val manifest = Files.readString(repoPath("app/src/main/AndroidManifest.xml", "src/main/AndroidManifest.xml"))
        LevyraAppIcon.entries.forEach { icon ->
            val relativeName = LauncherIconSwitcher.aliasClassName(icon).removePrefix("com.luc4n3x.levyra")
            val block = aliasBlock(manifest, relativeName)
            assertTrue(icon.id, block.contains("android.intent.category.LAUNCHER"))
            assertTrue(icon.id, block.contains("android:targetActivity=\".MainActivity\""))
            assertTrue(icon.id, block.contains("@xml/shortcuts"))
            if (icon.isDefault) {
                assertFalse(block.contains("android:enabled=\"false\""))
            } else {
                assertTrue(icon.id, block.contains("android:enabled=\"false\""))
                assertTrue(icon.id, block.contains("android:icon=\"@mipmap/ic_launcher_${icon.id}\""))
                assertTrue(icon.id, block.contains("android:roundIcon=\"@mipmap/ic_launcher_${icon.id}\""))
            }
        }
    }

    @Test
    fun `every alternative icon ships adaptive and themed resources`() {
        LevyraAppIcon.entries.filterNot { it.isDefault }.forEach { icon ->
            listOf("mipmap-anydpi-v26", "mipmap-anydpi-v33").forEach { folder ->
                val xml = Files.readString(repoPath("app/src/main/res/$folder/ic_launcher_${icon.id}.xml", "src/main/res/$folder/ic_launcher_${icon.id}.xml"))
                assertTrue(icon.id, xml.contains("@drawable/ic_launcher_${icon.id}_background"))
                assertEquals(icon.id, folder.endsWith("v33"), xml.contains("@drawable/ic_launcher_monochrome_safe"))
            }
        }
    }

    @Test
    fun `english icon studio copy names every icon`() {
        val copy = LevyraStrings.forCode("en").iconStudioCopy
        val names = LevyraAppIcon.entries.map(copy::name)

        assertTrue(names.none(String::isBlank))
        assertEquals(names.size, names.toSet().size)
    }

    private fun aliasBlock(manifest: String, relativeName: String): String {
        val start = manifest.indexOf("android:name=\"$relativeName\"")
        assertTrue(relativeName, start >= 0)
        val open = manifest.lastIndexOf("<activity-alias", start)
        val close = manifest.indexOf("</activity-alias>", start)
        return manifest.substring(open, close)
    }

    private fun repoPath(vararg candidates: String): Path =
        candidates.asSequence().map(Path::of).firstOrNull(Files::exists)
            ?: error("None of the expected paths exist: ${candidates.joinToString()}")
}
