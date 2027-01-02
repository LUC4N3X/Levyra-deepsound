package com.luc4n3x.levyra.desktop.app.ui.components

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.asSkiaBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.painter.Painter
import com.luc4n3x.levyra.domain.LevyraAppIcon
import com.luc4n3x.levyra.desktop.app.generated.resources.Res
import com.luc4n3x.levyra.desktop.app.generated.resources.levyra
import com.luc4n3x.levyra.desktop.app.generated.resources.levyra_icon_daylight
import com.luc4n3x.levyra.desktop.app.generated.resources.levyra_icon_ember
import com.luc4n3x.levyra.desktop.app.generated.resources.levyra_icon_forest
import com.luc4n3x.levyra.desktop.app.generated.resources.levyra_icon_gold
import com.luc4n3x.levyra.desktop.app.generated.resources.levyra_icon_graphite
import com.luc4n3x.levyra.desktop.app.generated.resources.levyra_icon_midnight
import com.luc4n3x.levyra.desktop.app.generated.resources.levyra_icon_ocean
import com.luc4n3x.levyra.desktop.app.generated.resources.levyra_icon_onyx
import com.luc4n3x.levyra.desktop.app.generated.resources.levyra_icon_porcelain
import com.luc4n3x.levyra.desktop.app.generated.resources.levyra_icon_rose
import com.luc4n3x.levyra.desktop.app.generated.resources.levyra_icon_violet
import com.luc4n3x.levyra.desktop.app.generated.resources.levyra_logo
import com.luc4n3x.levyra.desktop.app.generated.resources.levyra_mark
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.imageResource
import org.jetbrains.skia.FilterMipmap
import org.jetbrains.skia.FilterMode
import org.jetbrains.skia.Image
import org.jetbrains.skia.MipmapMode
import org.jetbrains.skia.Rect as SkiaRect

private const val APP_ICON_MARGIN = 14f / 512f

val LocalLevyraAppIcon = compositionLocalOf { LevyraAppIcon.Default }

@Composable
fun levyraIconPainter(): Painter = levyraAppIconPainter(LocalLevyraAppIcon.current)

@Composable
fun levyraAppIconPainter(icon: LevyraAppIcon): Painter {
    val image = imageResource(appIconResource(icon))
    return remember(image) { TrilinearPainter(image, margin = image.width * APP_ICON_MARGIN) }
}

internal fun appIconResource(icon: LevyraAppIcon): DrawableResource = when (icon) {
    LevyraAppIcon.Aurora -> Res.drawable.levyra
    LevyraAppIcon.Midnight -> Res.drawable.levyra_icon_midnight
    LevyraAppIcon.Daylight -> Res.drawable.levyra_icon_daylight
    LevyraAppIcon.Onyx -> Res.drawable.levyra_icon_onyx
    LevyraAppIcon.Porcelain -> Res.drawable.levyra_icon_porcelain
    LevyraAppIcon.Graphite -> Res.drawable.levyra_icon_graphite
    LevyraAppIcon.Ocean -> Res.drawable.levyra_icon_ocean
    LevyraAppIcon.Forest -> Res.drawable.levyra_icon_forest
    LevyraAppIcon.Ember -> Res.drawable.levyra_icon_ember
    LevyraAppIcon.Rose -> Res.drawable.levyra_icon_rose
    LevyraAppIcon.Violet -> Res.drawable.levyra_icon_violet
    LevyraAppIcon.Gold -> Res.drawable.levyra_icon_gold
}

@Composable
fun levyraLogoPainter(darkSurface: Boolean = MaterialTheme.colorScheme.surface.luminance() < 0.5f): Painter =
    tintedLogo(brandPainter(Res.drawable.levyra_logo), darkSurface)

@Composable
fun levyraMarkPainter(darkSurface: Boolean = MaterialTheme.colorScheme.surface.luminance() < 0.5f): Painter =
    tintedLogo(brandPainter(Res.drawable.levyra_mark), darkSurface)

@Composable
private fun brandPainter(resource: DrawableResource): Painter {
    val image = imageResource(resource)
    return remember(image) { TrilinearPainter(image) }
}

@Composable
private fun tintedLogo(base: Painter, darkSurface: Boolean): Painter {
    val (start, end) = LocalLevyraAppIcon.current.tint?.logoColors(darkSurface) ?: return base
    return remember(base, start, end) { TintedLogoPainter(base, Color(start), Color(end)) }
}

private class TrilinearPainter(image: ImageBitmap, margin: Float = 0f) : Painter() {
    private val pixels = Image.makeFromBitmap(image.asSkiaBitmap())
    private val source = SkiaRect.makeLTRB(margin, margin, image.width - margin, image.height - margin)

    override val intrinsicSize = Size(source.width, source.height)

    override fun DrawScope.onDraw() {
        drawIntoCanvas { canvas ->
            canvas.nativeCanvas.drawImageRect(pixels, source, SkiaRect.makeWH(size.width, size.height), Trilinear, null, false)
        }
    }
}

private val Trilinear = FilterMipmap(FilterMode.LINEAR, MipmapMode.LINEAR)

private class TintedLogoPainter(private val base: Painter, private val start: Color, private val end: Color) : Painter() {
    override val intrinsicSize: Size get() = base.intrinsicSize

    override fun DrawScope.onDraw() {
        val bounds = Rect(Offset.Zero, size)
        drawContext.canvas.saveLayer(bounds, Paint())
        with(base) { draw(size) }
        drawRect(
            Brush.linearGradient(listOf(start, end), start = Offset(size.width * 0.2f, size.height * 0.2f), end = Offset(size.width * 0.8f, size.height * 0.8f)),
            blendMode = BlendMode.SrcIn
        )
        drawContext.canvas.restore()
    }
}
