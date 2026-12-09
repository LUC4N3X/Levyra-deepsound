package com.luc4n3x.levyra.desktop.app.ui.components

import com.luc4n3x.levyra.domain.LevyraAppIcon
import com.luc4n3x.levyra.ui.i18n.IconStudioText
import com.luc4n3x.levyra.desktop.app.ui.screens.iconStudioCopy
import java.io.File
import javax.imageio.ImageIO
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AppIconResourcesTest {
    @Test
    fun everyAlternativeIconShipsASquareDesktopImage() {
        val folder = listOf(File("src/main/launcher-icons"), File("app/src/main/launcher-icons")).first(File::isDirectory)
        LevyraAppIcon.entries.filterNot { it.isDefault }.forEach { icon ->
            val image = ImageIO.read(File(folder, "levyra_icon_${icon.id}.png"))
            assertEquals(icon.id, image.width, image.height)
            assertTrue(icon.id, image.width >= 128)
        }
    }

    @Test
    fun unknownStoredIconFallsBackToOriginal() {
        assertEquals(LevyraAppIcon.Aurora, LevyraAppIcon.fromId(""))
        assertEquals(LevyraAppIcon.Aurora, LevyraAppIcon.fromId("removed"))
        assertEquals(LevyraAppIcon.Gold, LevyraAppIcon.fromId("gold"))
    }

    @Test
    fun iconStudioCopyResolvesOnDesktop() {
        val copy = iconStudioCopy("en")
        assertEquals("Icon Studio", copy[IconStudioText.Title])
        assertTrue(LevyraAppIcon.entries.map(copy::name).none(String::isBlank))
    }
}
