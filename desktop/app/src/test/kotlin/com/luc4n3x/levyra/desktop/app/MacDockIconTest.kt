package com.luc4n3x.levyra.desktop.app

import java.awt.Color
import java.awt.image.BufferedImage
import java.io.ByteArrayOutputStream
import javax.imageio.ImageIO
import org.junit.Assert.assertEquals
import org.junit.Test

class MacDockIconTest {

    @Test
    fun iconKeepsTheMacMarginAndRoundedCorners() {
        val source = BufferedImage(256, 256, BufferedImage.TYPE_INT_ARGB).apply {
            createGraphics().run {
                color = Color.RED
                fillRect(0, 0, 256, 256)
                dispose()
            }
        }
        val png = ByteArrayOutputStream().also { ImageIO.write(source, "png", it) }.toByteArray()

        val icon = MacDockIcon.render(png)

        assertEquals(512, icon.width)
        assertEquals(0, icon.getRGB(40, 256) ushr 24)
        assertEquals(0, icon.getRGB(54, 54) ushr 24)
        assertEquals(Color.RED.rgb, icon.getRGB(60, 256))
        assertEquals(Color.RED.rgb, icon.getRGB(256, 256))
    }
}
