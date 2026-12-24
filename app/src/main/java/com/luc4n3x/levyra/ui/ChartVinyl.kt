package com.luc4n3x.levyra.ui

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

internal const val ChartVinylSleeve = 0.58f
private const val VINYL_RADIUS = 0.41f
private const val VINYL_LABEL = 0.34f
private const val VINYL_GROOVES = 9
private val VinylBlack = Color(0xFF0A0D10)
private const val VINYL_ROLL = 1f
private const val VINYL_TUCK = 0.6f
private const val VINYL_TUCK_LEAD = 0.45f
private const val DEGREES_PER_RADIAN = 57.29578f

internal val NoChartTravel: () -> Float = { 0f }

private const val CITY_RISE = 0.7f
private const val CITY_RISE_DEPTH = 0.6f

internal fun Modifier.cityRise(travel: () -> Float): Modifier = drawWithContent {
    val lift = (travel() * CITY_RISE).coerceIn(0f, size.height * CITY_RISE_DEPTH)
    translate(top = lift) { this@drawWithContent.drawContent() }
}

internal fun LazyListState.itemTravel(index: Int): Float {
    val info = layoutInfo
    val item = info.visibleItemsInfo.firstOrNull { it.index == index } ?: return 0f
    return (item.offset + item.size - info.viewportEndOffset).toFloat()
}

internal fun Modifier.chartVinyl(base: Color, sleeve: Color, label: Color, travel: () -> Float = NoChartTravel): Modifier = drawWithCache {
    val radius = size.height * VINYL_RADIUS
    val rest = Offset(size.width - radius - size.height * 0.07f, size.height / 2f)
    val tuckLimit = radius * 0.9f
    val tuckLead = size.width * VINYL_TUCK_LEAD
    val sleeveWidth = size.width * ChartVinylSleeve
    val hairline = 0.7.dp.toPx()
    val grooveStart = radius * (VINYL_LABEL + 0.08f)
    val grooveStep = (radius * 0.94f - grooveStart) / VINYL_GROOVES
    val sheen = Brush.sweepGradient(
        0f to Color.White.copy(alpha = 0f),
        0.08f to Color.White.copy(alpha = 0.16f),
        0.16f to Color.White.copy(alpha = 0f),
        0.5f to Color.White.copy(alpha = 0f),
        0.58f to Color.White.copy(alpha = 0.11f),
        0.66f to Color.White.copy(alpha = 0f),
        1f to Color.White.copy(alpha = 0f),
        center = rest
    )
    val wash = Brush.verticalGradient(listOf(lerp(base, label, 0.16f), lerp(base, Color.White, 0.03f)))
    val shade = 14.dp.toPx()
    val shadow = Brush.horizontalGradient(
        listOf(Color.Black.copy(alpha = 0.45f), Color.Transparent),
        startX = sleeveWidth,
        endX = sleeveWidth + shade
    )
    val sleeveFill = Brush.verticalGradient(listOf(lerp(sleeve, Color.White, 0.04f), sleeve))
    val edge = lerp(sleeve, Color.White, 0.10f)
    val labelRing = lerp(label, Color.White, 0.55f)
    val labelRadius = radius * VINYL_LABEL
    val markRadius = labelRadius * 0.72f
    val mark = Stroke(2.2.dp.toPx(), cap = StrokeCap.Round)
    val markSize = Size(markRadius * 2f, markRadius * 2f)
    val mirror = if (layoutDirection == LayoutDirection.Rtl) -1f else 1f
    onDrawBehind {
        scale(mirror, 1f) {
            val shift = travel()
            val center = Offset(rest.x - ((shift + tuckLead) * VINYL_TUCK).coerceIn(0f, tuckLimit), rest.y)
            val markTopLeft = Offset(center.x - markRadius, center.y - markRadius)
            drawRect(wash)
            drawCircle(VinylBlack, radius, center)
            for (ring in 0 until VINYL_GROOVES) {
                drawCircle(
                    Color.White.copy(alpha = if (ring % 3 == 0) 0.11f else 0.055f),
                    grooveStart + grooveStep * ring,
                    center,
                    style = Stroke(hairline)
                )
            }
            translate(left = center.x - rest.x) { drawCircle(sheen, radius, rest) }
            drawCircle(Color.White.copy(alpha = 0.16f), radius - hairline / 2f, center, style = Stroke(hairline))
            rotate(-shift / radius * VINYL_ROLL * DEGREES_PER_RADIAN, center) {
                drawCircle(label, labelRadius, center)
                drawArc(labelRing, 200f, 70f, false, markTopLeft, markSize, style = mark)
                drawArc(labelRing, 20f, 70f, false, markTopLeft, markSize, style = mark)
                drawCircle(VinylBlack, radius * 0.045f, center)
            }
            drawRect(shadow, topLeft = Offset(sleeveWidth, 0f), size = Size(shade, size.height))
            drawRect(sleeveFill, size = Size(sleeveWidth, size.height))
            drawRect(edge, topLeft = Offset(sleeveWidth - hairline, 0f), size = Size(hairline, size.height))
        }
    }
}
