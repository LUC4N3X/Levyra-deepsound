package com.luc4n3x.levyra.ui.artwork

import android.graphics.Bitmap
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.DefaultAlpha
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import coil3.compose.AsyncImage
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

internal class ArtworkBlurTransformation(
    private val areaWidth: Int,
    private val areaHeight: Int,
    private val radiusPx: Float,
    private val unbounded: Boolean
) : Transformation() {
    override val cacheKey: String = "levyra-artwork-blur-${areaWidth}x$areaHeight-$radiusPx-$unbounded"

    override suspend fun transform(input: Bitmap, size: Size): Bitmap {
        val plan = artworkBlurPlan(areaWidth, areaHeight, radiusPx, unbounded) ?: return input
        val crop = coverCrop(input.width, input.height, areaWidth, areaHeight)
        val cropWidth = crop.right - crop.left
        val cropHeight = crop.bottom - crop.top
        val pixels = IntArray(cropWidth * cropHeight)
        input.getPixels(pixels, 0, cropWidth, crop.left, crop.top, cropWidth, cropHeight)
        return Bitmap.createBitmap(
            blurredArtwork(pixels, cropWidth, cropHeight, plan),
            plan.outputWidth,
            plan.outputHeight,
            Bitmap.Config.ARGB_8888
        )
    }

    override fun equals(other: Any?): Boolean =
        other is ArtworkBlurTransformation && other.cacheKey == cacheKey

    override fun hashCode(): Int = cacheKey.hashCode()
}

@Composable
internal fun BlurredArtwork(
    model: Any?,
    radius: Dp,
    modifier: Modifier = Modifier,
    alpha: Float = DefaultAlpha,
    colorFilter: ColorFilter? = null,
    unbounded: Boolean = false
) {
    val context = LocalContext.current
    val radiusPx = with(LocalDensity.current) { radius.toPx() }
    val memory = remember { SeamlessArtworkMemory() }
    BoxWithConstraints(if (unbounded) modifier else modifier.clipToBounds()) {
        val areaWidth = if (constraints.hasBoundedWidth) constraints.maxWidth else 0
        val areaHeight = if (constraints.hasBoundedHeight) constraints.maxHeight else 0
        val plan = remember(areaWidth, areaHeight, radiusPx, unbounded) {
            artworkBlurPlan(areaWidth, areaHeight, radiusPx, unbounded)
        }
        if (plan == null || model == null) return@BoxWithConstraints
        val request = remember(context, model, plan, areaWidth, areaHeight) {
            val builder = if (model is ImageRequest) model.newBuilder() else ImageRequest.Builder(context).data(model)
            builder
                .size(plan.width, plan.height)
                .precision(Precision.INEXACT)
                .scale(Scale.FILL)
                .apply { extras.set(ArtworkTierOverride, ArtworkTier.Thumbnail) }
                .transformations(ArtworkBlurTransformation(areaWidth, areaHeight, radiusPx, unbounded))
                .placeholderMemoryCacheKey(memory.lastKey)
                .build()
        }
        val spillX = areaWidth * plan.margin / plan.width
        val spillY = areaHeight * plan.margin / plan.height
        AsyncImage(
            model = request,
            contentDescription = null,
            contentScale = ContentScale.FillBounds,
            alpha = alpha,
            colorFilter = colorFilter,
            onSuccess = { memory.lastKey = it.result.memoryCacheKey },
            modifier = Modifier.matchParentSize().layout { measurable, slot ->
                val placeable = measurable.measure(Constraints.fixed(slot.maxWidth + 2 * spillX, slot.maxHeight + 2 * spillY))
                layout(slot.maxWidth, slot.maxHeight) { placeable.place(-spillX, -spillY) }
            }
        )
    }
}
