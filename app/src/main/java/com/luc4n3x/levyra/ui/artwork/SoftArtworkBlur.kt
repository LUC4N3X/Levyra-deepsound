package com.luc4n3x.levyra.ui.artwork

import android.graphics.Bitmap
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import coil3.request.transformations
import coil3.size.Size
import coil3.transform.Transformation
import com.luc4n3x.levyra.data.LevyraArtworkCache
import kotlin.math.roundToInt

internal class SoftArtworkBlurTransformation(
    private val widthPx: Int = SoftBlurWidthPx,
    private val radius: Int = SoftBlurRadius
) : Transformation() {
    override val cacheKey: String = "levyra-soft-blur-$widthPx-$radius"

    override suspend fun transform(input: Bitmap, size: Size): Bitmap {
        val width = widthPx.coerceAtMost(input.width).coerceAtLeast(1)
        val height = (input.height * width / input.width.toFloat()).roundToInt().coerceAtLeast(1)
        val small = Bitmap.createScaledBitmap(input, width, height, true)
        val pixels = IntArray(width * height)
        small.getPixels(pixels, 0, width, 0, 0, width, height)
        if (small !== input) small.recycle()
        softBlurPixels(pixels, width, height, radius, SoftBlurPasses)
        return Bitmap.createBitmap(pixels, width, height, Bitmap.Config.ARGB_8888)
    }

    override fun equals(other: Any?): Boolean =
        other is SoftArtworkBlurTransformation && other.widthPx == widthPx && other.radius == radius

    override fun hashCode(): Int = 31 * widthPx + radius
}

internal fun softBlurPixels(pixels: IntArray, width: Int, height: Int, radius: Int, passes: Int) {
    if (radius <= 0 || width <= 0 || height <= 0) return
    val scratch = IntArray(pixels.size)
    repeat(passes) {
        runningMeanPass(pixels, scratch, lines = height, length = width, lineStride = width, step = 1, radius = radius)
        runningMeanPass(scratch, pixels, lines = width, length = height, lineStride = 1, step = width, radius = radius)
    }
}

private fun runningMeanPass(
    source: IntArray,
    target: IntArray,
    lines: Int,
    length: Int,
    lineStride: Int,
    step: Int,
    radius: Int
) {
    val window = radius * 2 + 1
    for (line in 0 until lines) {
        val origin = line * lineStride
        fun at(index: Int): Int = source[origin + index.coerceIn(0, length - 1) * step]
        var alpha = 0
        var red = 0
        var green = 0
        var blue = 0
        for (offset in -radius..radius) {
            val color = at(offset)
            alpha += color ushr 24
            red += (color shr 16) and 0xFF
            green += (color shr 8) and 0xFF
            blue += color and 0xFF
        }
        for (index in 0 until length) {
            target[origin + index * step] =
                (alpha / window shl 24) or (red / window shl 16) or (green / window shl 8) or blue / window
            val outgoing = at(index - radius)
            val incoming = at(index + radius + 1)
            alpha += (incoming ushr 24) - (outgoing ushr 24)
            red += ((incoming shr 16) and 0xFF) - ((outgoing shr 16) and 0xFF)
            green += ((incoming shr 8) and 0xFF) - ((outgoing shr 8) and 0xFF)
            blue += (incoming and 0xFF) - (outgoing and 0xFF)
        }
    }
}

@Composable
internal fun SoftArtworkBand(
    artworkUrl: String,
    startFraction: Float,
    solidFraction: Float,
    modifier: Modifier = Modifier
) {
    if (artworkUrl.isBlank()) return
    val context = LocalContext.current
    val transformationsAllowed = remember(context) {
        LevyraArtworkCache.memoryDeviceProfile(context).bitmapTransformationsAllowed
    }
    if (!transformationsAllowed) return
    val request = remember(artworkUrl) {
        ImageRequest.Builder(context)
            .data(LevyraArtworkCache.small(artworkUrl))
            .size(SoftBlurSourcePx, SoftBlurSourcePx)
            .transformations(SoftArtworkBlurTransformation())
            .crossfade(true)
            .build()
    }
    AsyncImage(
        model = request,
        contentDescription = null,
        contentScale = ContentScale.Crop,
        modifier = modifier
            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
            .drawWithCache {
                val mask = Brush.verticalGradient(
                    0f to Color.Transparent,
                    startFraction to Color.Transparent,
                    solidFraction to Color.Black,
                    1f to Color.Black
                )
                onDrawWithContent {
                    drawContent()
                    drawRect(mask, blendMode = BlendMode.DstIn)
                }
            }
    )
}

private const val SoftBlurSourcePx = 160
private const val SoftBlurWidthPx = 48
private const val SoftBlurRadius = 2
private const val SoftBlurPasses = 3
