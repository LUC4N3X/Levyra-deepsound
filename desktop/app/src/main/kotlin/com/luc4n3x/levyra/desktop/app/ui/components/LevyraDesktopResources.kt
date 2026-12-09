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
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.painter.BitmapPainter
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
import org.jetbrains.compose.resources.painterResource

val LocalLevyraAppIcon = compositionLocalOf { LevyraAppIcon.Default }

@Composable
fun levyraIconPainter(): Painter = levyraAppIconPainter(LocalLevyraAppIcon.current)

@Composable
fun levyraAppIconPainter(icon: LevyraAppIcon): Painter = painterResource(appIconResource(icon))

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
    tintedLogo(painterResource(Res.drawable.levyra_logo), darkSurface)

@Composable
fun levyraMarkPainter(darkSurface: Boolean = MaterialTheme.colorScheme.surface.luminance() < 0.5f): Painter {
    val image = imageResource(Res.drawable.levyra_mark)
    return tintedLogo(remember(image) { BitmapPainter(image, filterQuality = FilterQuality.High) }, darkSurface)
}

@Composable
private fun tintedLogo(base: Painter, darkSurface: Boolean): Painter {
    val (start, end) = LocalLevyraAppIcon.current.tint?.logoColors(darkSurface) ?: return base
    return remember(base, start, end) { TintedLogoPainter(base, Color(start), Color(end)) }
}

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
