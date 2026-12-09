package com.luc4n3x.levyra.ui.components

import android.graphics.Bitmap
import android.graphics.LinearGradient
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RectF
import android.graphics.Shader
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.res.painterResource
import com.luc4n3x.levyra.R
import com.luc4n3x.levyra.domain.LevyraAppIcon
import com.luc4n3x.levyra.launcher.LauncherIconSwitcher

internal val selectedAppIcon: LevyraAppIcon
    get() = LauncherIconSwitcher.selection.value ?: LevyraAppIcon.Default

@Composable
internal fun rememberSelectedAppIcon(): LevyraAppIcon {
    val icon by LauncherIconSwitcher.selection.collectAsState()
    return icon ?: LevyraAppIcon.Default
}

internal fun LevyraAppIcon.logoColors(darkSurface: Boolean): Pair<Color, Color>? =
    tint?.logoColors(darkSurface)?.let { (start, end) -> Color(start) to Color(end) }

internal fun levyraLogoBrush(colors: Pair<Color, Color>, left: Float, top: Float, width: Float, height: Float): Brush =
    Brush.linearGradient(
        listOf(colors.first, colors.second),
        start = Offset(left + width * LogoGradientStart, top + height * LogoGradientStart),
        end = Offset(left + width * LogoGradientEnd, top + height * LogoGradientEnd)
    )

@Composable
internal fun rememberLevyraLogoPainter(
    darkSurface: Boolean = MaterialTheme.colorScheme.surface.luminance() < 0.5f
): Painter {
    val base = painterResource(R.drawable.levyra_logo)
    val colors = rememberSelectedAppIcon().logoColors(darkSurface) ?: return base
    return remember(base, colors) { TintedLogoPainter(base, colors) }
}

@Composable
internal fun Modifier.levyraLogoTint(
    darkSurface: Boolean = MaterialTheme.colorScheme.surface.luminance() < 0.5f
): Modifier {
    val colors = rememberSelectedAppIcon().logoColors(darkSurface) ?: return this
    return graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
        .drawWithContent {
            drawContent()
            drawRect(levyraLogoBrush(colors, 0f, 0f, size.width, size.height), blendMode = BlendMode.SrcIn)
        }
}

internal fun DrawScope.drawTintedLogo(colors: Pair<Color, Color>, left: Float, top: Float, width: Float, height: Float, drawLogo: DrawScope.() -> Unit) {
    val bounds = Rect(left, top, left + width, top + height)
    drawContext.canvas.saveLayer(bounds, Paint())
    drawLogo()
    drawRect(levyraLogoBrush(colors, left, top, width, height), bounds.topLeft, bounds.size, blendMode = BlendMode.SrcIn)
    drawContext.canvas.restore()
}

internal fun android.graphics.Canvas.drawLevyraLogo(logo: Bitmap, target: RectF, paint: android.graphics.Paint, darkSurface: Boolean) {
    val colors = selectedAppIcon.tint?.logoColors(darkSurface)
    if (colors == null) {
        drawBitmap(logo, null, target, paint)
        return
    }
    val layer = saveLayer(target, null)
    drawBitmap(logo, null, target, paint)
    val tint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
        shader = LinearGradient(
            target.left + target.width() * LogoGradientStart,
            target.top + target.height() * LogoGradientStart,
            target.left + target.width() * LogoGradientEnd,
            target.top + target.height() * LogoGradientEnd,
            colors.first.toInt(),
            colors.second.toInt(),
            Shader.TileMode.CLAMP
        )
        xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_IN)
    }
    drawRect(target, tint)
    restoreToCount(layer)
}

private class TintedLogoPainter(private val base: Painter, private val colors: Pair<Color, Color>) : Painter() {
    override val intrinsicSize: Size get() = base.intrinsicSize

    override fun DrawScope.onDraw() {
        drawTintedLogo(colors, 0f, 0f, size.width, size.height) { with(base) { draw(size) } }
    }
}

private const val LogoGradientStart = 0.2f
private const val LogoGradientEnd = 0.8f
