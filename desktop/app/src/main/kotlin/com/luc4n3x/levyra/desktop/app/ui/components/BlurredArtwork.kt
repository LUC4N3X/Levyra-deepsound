package com.luc4n3x.levyra.desktop.app.ui.components

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import coil3.Bitmap
import coil3.compose.AsyncImage
import coil3.memory.MemoryCache
import coil3.request.ImageRequest
import coil3.request.transformations
import coil3.size.Precision
import coil3.size.Scale
import coil3.size.Size
import coil3.transform.Transformation
import com.luc4n3x.levyra.data.ArtworkTier
import com.luc4n3x.levyra.data.ArtworkTierOverride
import com.luc4n3x.levyra.domain.artworkBlurPlan
import com.luc4n3x.levyra.domain.blurredArtwork
import com.luc4n3x.levyra.domain.coverCrop
import org.jetbrains.skia.ColorAlphaType
import org.jetbrains.skia.ColorType
import org.jetbrains.skia.ImageInfo

internal class ArtworkBlurTransformation(
    private val areaWidth: Int,
    private val areaHeight: Int,
    private val radiusPx: Float
) : Transformation() {
    override val cacheKey: String = "levyra-artwork-blur-${areaWidth}x$areaHeight-$radiusPx"

    override suspend fun transform(input: Bitmap, size: Size): Bitmap {
        val plan = artworkBlurPlan(areaWidth, areaHeight, radiusPx, unbounded = false) ?: return input
        val crop = coverCrop(input.width, input.height, areaWidth, areaHeight)
        val cropWidth = crop.right - crop.left
        val cropHeight = crop.bottom - crop.top
        val bytes = checkNotNull(input.readPixels(unpremultiplied(cropWidth, cropHeight), cropWidth * 4, crop.left, crop.top)) {
            "Artwork pixels unreadable"
        }
        val pixels = IntArray(cropWidth * cropHeight) { index ->
            val offset = index * 4
            (bytes[offset + 3].toInt() and 0xFF shl 24) or
                (bytes[offset + 2].toInt() and 0xFF shl 16) or
                (bytes[offset + 1].toInt() and 0xFF shl 8) or
                (bytes[offset].toInt() and 0xFF)
        }
        val blurred = blurredArtwork(pixels, cropWidth, cropHeight, plan)
        val output = ByteArray(blurred.size * 4)
        blurred.forEachIndexed { index, color ->
            val offset = index * 4
            output[offset] = color.toByte()
            output[offset + 1] = (color shr 8).toByte()
            output[offset + 2] = (color shr 16).toByte()
            output[offset + 3] = (color ushr 24).toByte()
        }
        return Bitmap().apply {
            check(installPixels(unpremultiplied(plan.outputWidth, plan.outputHeight), output, plan.outputWidth * 4)) {
                "Blurred artwork not installed"
            }
            setImmutable()
        }
    }

    override fun equals(other: Any?): Boolean = other is ArtworkBlurTransformation && other.cacheKey == cacheKey

    override fun hashCode(): Int = cacheKey.hashCode()
}

private class BlurredArtworkMemory {
    var lastKey: MemoryCache.Key? = null
}

private fun unpremultiplied(width: Int, height: Int) =
    ImageInfo(width, height, ColorType.BGRA_8888, ColorAlphaType.UNPREMUL)

@Composable
internal fun BlurredArtwork(
    request: ImageRequest?,
    radius: Dp,
    modifier: Modifier = Modifier
) {
    val radiusPx = with(LocalDensity.current) { radius.toPx() }
    val shown = remember { BlurredArtworkMemory() }
    BoxWithConstraints(modifier.clipToBounds()) {
        val areaWidth = if (constraints.hasBoundedWidth) constraints.maxWidth else 0
        val areaHeight = if (constraints.hasBoundedHeight) constraints.maxHeight else 0
        val plan = remember(areaWidth, areaHeight, radiusPx) { artworkBlurPlan(areaWidth, areaHeight, radiusPx, unbounded = false) }
        if (plan == null || request == null) return@BoxWithConstraints
        val blurred = remember(request, plan, areaWidth, areaHeight) {
            request.newBuilder()
                .size(plan.width, plan.height)
                .precision(Precision.INEXACT)
                .scale(Scale.FILL)
                .apply { extras.set(ArtworkTierOverride, ArtworkTier.Thumbnail) }
                .transformations(ArtworkBlurTransformation(areaWidth, areaHeight, radiusPx))
                .placeholderMemoryCacheKey(shown.lastKey)
                .build()
        }
        val spillX = areaWidth * plan.margin / plan.width
        val spillY = areaHeight * plan.margin / plan.height
        AsyncImage(
            model = blurred,
            contentDescription = null,
            contentScale = ContentScale.FillBounds,
            onSuccess = { shown.lastKey = it.result.memoryCacheKey },
            modifier = Modifier.matchParentSize().layout { measurable, slot ->
                val placeable = measurable.measure(Constraints.fixed(slot.maxWidth + 2 * spillX, slot.maxHeight + 2 * spillY))
                layout(slot.maxWidth, slot.maxHeight) { placeable.place(-spillX, -spillY) }
            }
        )
    }
}
