package com.luc4n3x.levyra.desktop.app

import com.luc4n3x.levyra.domain.LevyraAppIcon
import java.awt.image.BufferedImage
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.file.Path
import javax.imageio.ImageIO
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Test

class DesktopLauncherShortcutsTest {

    @Test
    fun icoHoldsASharpEntryForEveryShellSizeAndKeepsTheOriginal() {
        val original = BufferedImage(256, 256, BufferedImage.TYPE_INT_ARGB).apply { setRGB(128, 128, 0xFF2997FF.toInt()) }
        val png = ByteArrayOutputStream().also { ImageIO.write(original, "png", it) }.toByteArray()
        val ico = DesktopLauncherShortcuts.icoFromPng(png)
        val header = ByteBuffer.wrap(ico).order(ByteOrder.LITTLE_ENDIAN)
        val sizes = listOf(16, 20, 24, 32, 40, 48, 64, 128, 256)

        assertEquals(0, header.getShort(0).toInt())
        assertEquals(1, header.getShort(2).toInt())
        assertEquals(sizes.size, header.getShort(4).toInt())
        sizes.forEachIndexed { index, size ->
            val entry = 6 + 16 * index
            val length = header.getInt(entry + 8)
            val offset = header.getInt(entry + 12)
            val image = ImageIO.read(ico.copyOfRange(offset, offset + length).inputStream())
            assertEquals(size.toByte(), ico[entry])
            assertEquals(32, header.getShort(entry + 6).toInt())
            assertEquals(size, image.width)
            assertEquals(size, image.height)
        }
        assertArrayEquals(png, ico.copyOfRange(ico.size - png.size, ico.size))
    }

    @Test
    fun linuxOverrideSwapsOnlyTheIconAndMarksTheEntry() {
        val installed = "[Desktop Entry]\nName=Levyra\nExec=/opt/levyra/bin/Levyra\nIcon=/opt/levyra/lib/Levyra.png\nTerminal=false\nType=Application\n"
        val icon = Path.of("/home/user/.local/share/Levyra/icons/levyra_icon_onyx.png")

        val override = DesktopLauncherShortcuts.linuxOverride(installed, icon, LevyraAppIcon.Onyx)

        assertEquals(
            "[Desktop Entry]\nName=Levyra\nExec=/opt/levyra/bin/Levyra\nIcon=${icon.toAbsolutePath()}\nX-Levyra-AppIcon=onyx\nTerminal=false\nType=Application\n",
            override
        )
        assertEquals(override.replace("onyx", "ocean"), DesktopLauncherShortcuts.linuxOverride(override.replace("onyx", "ocean"), icon.resolveSibling("levyra_icon_ocean.png"), LevyraAppIcon.Ocean))
    }
}
