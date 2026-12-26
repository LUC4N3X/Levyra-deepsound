package com.luc4n3x.levyra.desktop.app

import java.awt.AlphaComposite
import java.awt.RenderingHints
import java.awt.Taskbar
import java.awt.geom.RoundRectangle2D
import java.awt.image.BufferedImage
import javax.imageio.ImageIO

internal object MacDockIcon {
    private const val CANVAS = 512
    private const val BODY = 412
    private const val CORNER_DIAMETER = 184.0
    private const val SOURCE_BODY_RATIO = 0.94

    fun apply(png: ByteArray) {
        val taskbar = Taskbar.getTaskbar()
        if (taskbar.isSupported(Taskbar.Feature.ICON_IMAGE)) taskbar.iconImage = render(png)
    }

    fun render(png: ByteArray): BufferedImage {
        val source = ImageIO.read(png.inputStream())
        val inset = (CANVAS - BODY) / 2
        val drawn = (BODY / SOURCE_BODY_RATIO).toInt()
        val offset = (CANVAS - drawn) / 2
        return BufferedImage(CANVAS, CANVAS, BufferedImage.TYPE_INT_ARGB).apply {
            val graphics = createGraphics()
            graphics.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON)
            graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC)
            val body = RoundRectangle2D.Double(
                inset.toDouble(), inset.toDouble(), BODY.toDouble(), BODY.toDouble(), CORNER_DIAMETER, CORNER_DIAMETER
            )
            graphics.fill(body)
            graphics.composite = AlphaComposite.SrcIn
            graphics.drawImage(source, offset, offset, drawn, drawn, null)
            graphics.dispose()
        }
    }
}
