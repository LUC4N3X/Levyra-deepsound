package com.luc4n3x.levyra.ui.artwork

import android.content.Context
import android.graphics.Bitmap
import android.os.Build
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.DefaultAlpha
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.isSpecified
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.transformations
import coil3.size.Precision
import coil3.size.Scale
import coil3.size.Size
import coil3.transform.Transformation
import com.luc4n3x.levyra.data.ArtworkTier
import com.luc4n3x.levyra.data.ArtworkTierOverride
import com.luc4n3x.levyra.data.LevyraArtworkCache
import com.luc4n3x.levyra.domain.artworkBlurPlan
import com.luc4n3x.levyra.domain.blurredArtwork
import com.luc4n3x.levyra.domain.coverCrop
import kotlin.coroutines.EmptyCoroutineContext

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
    unbounded: Boolean = false,
    area: DpSize = DpSize.Unspecified
) {
    val context = LocalContext.current
    val memory = remember { SeamlessArtworkMemory() }
    val transformationsAllowed = remember(context) {
        LevyraArtworkCache.memoryDeviceProfile(context).bitmapTransformationsAllowed
    }
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S || !transformationsAllowed) {
        val request = remember(context, model) {
            model?.let { artworkRequest(context, it).placeholderMemoryCacheKey(memory.lastKey).build() }
        }
        AsyncImage(
            model = request,
            contentDescription = null,
            modifier = modifier.blur(radius, if (unbounded) BlurredEdgeTreatment.Unbounded else BlurredEdgeTreatment.Rectangle),
            contentScale = ContentScale.Crop,
            alpha = alpha,
            colorFilter = colorFilter,
            onSuccess = { memory.lastKey = it.result.memoryCacheKey }
        )
        return
    }
    val bounds = if (unbounded) modifier else modifier.clipToBounds()
    if (area.isSpecified) {
        val areaPx = with(LocalDensity.current) { IntSize(area.width.roundToPx(), area.height.roundToPx()) }
        Box(bounds) { BlurredArtworkLayer(model, memory, radius, areaPx.width, areaPx.height, alpha, colorFilter, unbounded) }
    } else {
        BoxWithConstraints(bounds) {
            BlurredArtworkLayer(
                model = model,
                memory = memory,
                radius = radius,
                areaWidth = if (constraints.hasBoundedWidth) constraints.maxWidth else 0,
                areaHeight = if (constraints.hasBoundedHeight) constraints.maxHeight else 0,
                alpha = alpha,
                colorFilter = colorFilter,
                unbounded = unbounded
            )
        }
    }
}

@Composable
private fun BoxScope.BlurredArtworkLayer(
    model: Any?,
    memory: SeamlessArtworkMemory,
    radius: Dp,
    areaWidth: Int,
    areaHeight: Int,
    alpha: Float,
    colorFilter: ColorFilter?,
    unbounded: Boolean
) {
    val context = LocalContext.current
    val radiusPx = with(LocalDensity.current) { radius.toPx() }
    val plan = remember(areaWidth, areaHeight, radiusPx, unbounded) {
        artworkBlurPlan(areaWidth, areaHeight, radiusPx, unbounded)
    }
    if (plan == null || model == null) return
    val request = remember(context, model, plan, areaWidth, areaHeight) {
        artworkRequest(context, model)
            .size(plan.width, plan.height)
            .precision(Precision.INEXACT)
            .scale(Scale.FILL)
            .apply { extras.set(ArtworkTierOverride, ArtworkTier.Thumbnail) }
            .transformations(ArtworkBlurTransformation(areaWidth, areaHeight, radiusPx, unbounded))
            .placeholderMemoryCacheKey(memory.lastKey)
            .interceptorCoroutineContext(EmptyCoroutineContext)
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

private fun artworkRequest(context: Context, model: Any): ImageRequest.Builder =
    if (model is ImageRequest) model.newBuilder() else ImageRequest.Builder(context).data(model)
