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

    @Test
    fun `in-app logo tint matches the generated launcher artwork`() {
        val script = Files.readString(repoPath("scripts/generate_launcher_icons.py", "../scripts/generate_launcher_icons.py"))
        val pattern = Regex("""Icon\("(\w+)", Background\("#(\w{6})", "#(\w{6})"\), Glyph\((?:"#(\w{6})", "#(\w{6})")?\)\)""")
        val generated = pattern.findAll(script).associate { match -> match.groupValues[1] to match.groupValues.drop(2) }
        LevyraAppIcon.entries.filterNot { it.isDefault }.forEach { icon ->
            val (backgroundStart, backgroundEnd, glyphStart, glyphEnd) = generated.getValue(icon.id)
            val tint = icon.tint
            if (glyphStart.isEmpty()) {
                assertEquals(icon.id, null, tint)
            } else {
                assertEquals(icon.id, listOf(glyphStart, glyphEnd, backgroundStart, backgroundEnd).map { "FF$it".toLong(16) },
                    listOf(tint!!.glyphStart, tint.glyphEnd, tint.backgroundStart, tint.backgroundEnd))
            }
        }
    }

    @Test
    fun `in-app logo tint stays legible on dark and light surfaces`() {
        LevyraAppIcon.entries.mapNotNull { icon -> icon.tint?.let { icon to it } }.forEach { (icon, tint) ->
            assertTrue(icon.id, luminance(tint.logoColors(darkSurface = true).first) > 0.4)
            assertTrue(icon.id, luminance(tint.logoColors(darkSurface = false).first) < 0.2)
        }
    }

    @Test
    fun `every alternative icon ships its own splash icon and theme`() {
        val themes = Files.readString(repoPath("app/src/main/res/values-v31/themes.xml", "src/main/res/values-v31/themes.xml"))
        LevyraAppIcon.entries.filterNot { it.isDefault }.forEach { icon ->
            assertTrue(icon.id, themes.contains("""<style name="Theme.Levyra.SplashIcon.${icon.name}" parent="Theme.Levyra.SplashIcon">"""))
            assertTrue(icon.id, themes.contains("@mipmap/ic_launcher_${icon.id}_splash"))
            val splash = Files.readString(repoPath("app/src/main/res/mipmap-anydpi-v26/ic_launcher_${icon.id}_splash.xml", "src/main/res/mipmap-anydpi-v26/ic_launcher_${icon.id}_splash.xml"))
            assertTrue(icon.id, splash.contains("@drawable/ic_launcher_${icon.id}_background"))
        }
    }

    @Test
    fun `every language translates the icon studio copy`() {
        val root = repoPath("l10n", "../l10n")
        val keyPattern = Regex("""<string name="(icon_studio_\w+|desktop_icon_studio_note)">(.*?)</string>""")
        fun entries(file: Path): Map<String, String> =
            keyPattern.findAll(Files.readString(file)).associate { it.groupValues[1] to it.groupValues[2] }
        val app = entries(root.resolve("app/values/strings_skins.xml"))
        val sharedWords = setOf("icon_studio_title", "icon_studio_minimal")
        val desktop = entries(root.resolve("desktop/values/strings.xml"))
        val locales = Files.list(root.resolve("app")).use { dirs -> dirs.map { it.fileName.toString() }.filter { it.startsWith("values-") }.toList() }
        assertEquals(46, locales.size)
        locales.forEach { locale ->
            val translated = entries(root.resolve("app/$locale/strings_skins.xml"))
            assertEquals(locale, app.keys, translated.keys)
            assertTrue(locale, translated.all { (key, value) -> value.isNotBlank() && (key in sharedWords || key.startsWith("icon_studio_name_") || value != app[key]) })
            val note = entries(root.resolve("desktop/$locale/strings.xml"))["desktop_icon_studio_note"]
            assertTrue(locale, !note.isNullOrBlank() && note != desktop["desktop_icon_studio_note"])
        }
    }

    private fun luminance(argb: Long): Double {
        fun channel(shift: Int): Double {
            val value = ((argb shr shift) and 0xFF) / 255.0
            return if (value <= 0.03928) value / 12.92 else Math.pow((value + 0.055) / 1.055, 2.4)
        }
        return 0.2126 * channel(16) + 0.7152 * channel(8) + 0.0722 * channel(0)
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
