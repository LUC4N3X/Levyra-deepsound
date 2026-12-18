package com.luc4n3x.levyra.ui

import android.content.Context
import android.os.SystemClock
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.findRootCoordinates
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.util.lerp
import coil3.SingletonImageLoader
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import com.luc4n3x.levyra.data.LevyraArtworkCache
import com.luc4n3x.levyra.ui.artwork.cachedArtworkKey
import com.luc4n3x.levyra.ui.theme.LevyraIsDefaultSkin
import com.luc4n3x.levyra.ui.theme.LevyraMotion
import com.luc4n3x.levyra.ui.theme.LocalLevyraVisualCapabilities
import com.luc4n3x.levyra.ui.tv.LevyraOverlayVisibility

@Stable
internal class CardTransformSource(val imageUrl: String, val cornerRadius: Dp) {
    internal var artwork: LayoutCoordinates? = null

    internal fun artworkBounds(): Rect? {
        val coordinates = artwork?.takeIf { it.isAttached } ?: return null
        if (coordinates.size.width <= 0 || coordinates.size.height <= 0) return null
        return coordinates.findRootCoordinates().localBoundingBoxOf(coordinates, clipBounds = false)
    }
}

internal class CardTransformOrigin(val source: CardTransformSource) {
    private var lastBounds: Rect? = source.artworkBounds()
    val coverAspect: Float = lastBounds?.let { it.width / it.height }?.takeIf { it.isFinite() && it > 0f } ?: 1f

    private fun liveBounds(): Rect? = source.artworkBounds() ?: CardTransformOrigins.attachedBounds(source.imageUrl)

    val canReturn: Boolean get() = liveBounds() != null

    fun bounds(): Rect? = liveBounds()?.also { lastBounds = it } ?: lastBounds
}

internal class CardTransformReturn(val origin: CardTransformOrigin, val from: Rect)

internal object CardTransformOrigins {
    private const val CLAIM_WINDOW_MS = 700L
    private var armed: CardTransformSource? = null
    private var armedAt = 0L
    private val attached = mutableSetOf<CardTransformSource>()
    private val hidden = mutableStateMapOf<String, Int>()
    var pendingReturn by mutableStateOf<CardTransformReturn?>(null)

    fun prefersQuietTabSwap(): Boolean =
        pendingReturn != null || (armed != null && SystemClock.uptimeMillis() - armedAt <= CLAIM_WINDOW_MS)

    fun arm(source: CardTransformSource) {
        armed = source
        armedAt = SystemClock.uptimeMillis()
    }

    fun claim(): CardTransformOrigin? {
        val source = armed ?: return null
        armed = null
        if (SystemClock.uptimeMillis() - armedAt > CLAIM_WINDOW_MS) return null
        if (source.artworkBounds() == null) return null
        return CardTransformOrigin(source)
    }

    fun attach(source: CardTransformSource) {
        attached += source
    }

    fun detach(source: CardTransformSource) {
        attached -= source
        if (armed === source) armed = null
    }

    fun attachedBounds(imageUrl: String): Rect? =
        if (imageUrl.isBlank()) null else attached.firstNotNullOfOrNull { it.takeIf { source -> source.imageUrl == imageUrl }?.artworkBounds() }

    fun isHidden(imageUrl: String): Boolean = imageUrl.isNotBlank() && imageUrl in hidden

    fun hide(imageUrl: String) {
        if (imageUrl.isNotBlank()) hidden[imageUrl] = (hidden[imageUrl] ?: 0) + 1
    }

    fun reveal(imageUrl: String) {
        val remaining = (hidden[imageUrl] ?: return) - 1
        if (remaining <= 0) hidden.remove(imageUrl) else hidden[imageUrl] = remaining
    }
}

private class CardFlight(private val imageUrl: String) {
    private var active = false

    fun start() {
        if (active) return
        active = true
        CardTransformOrigins.hide(imageUrl)
    }

    fun end() {
        if (!active) return
        active = false
        CardTransformOrigins.reveal(imageUrl)
    }
}

@Composable
private fun rememberCardFlight(origin: CardTransformOrigin?): CardFlight? {
    val flight = remember(origin) { origin?.let { CardFlight(it.source.imageUrl) } }
    DisposableEffect(flight) {
        flight?.start()
        onDispose { flight?.end() }
    }
    return flight
}

internal val LocalCardTransformImage = compositionLocalOf<String?> { null }

@Composable
internal fun rememberCardTransformSource(imageUrl: String, cornerRadius: Dp): CardTransformSource {
    val source = remember(imageUrl, cornerRadius) { CardTransformSource(imageUrl, cornerRadius) }
    DisposableEffect(source) {
        CardTransformOrigins.attach(source)
        onDispose {
            CardTransformOrigins.detach(source)
            source.artwork = null
        }
    }
    return source
}

internal fun Modifier.cardTransformTrigger(source: CardTransformSource): Modifier =
    pointerInput(source) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            val slop = viewConfiguration.touchSlop
            var stillTap = true
            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                if (event.changes.size > 1) stillTap = false
                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                if ((change.position - down.position).getDistance() > slop) stillTap = false
                if (!change.pressed) {
                    if (stillTap) CardTransformOrigins.arm(source)
                    break
                }
            }
        }
    }

internal fun Modifier.cardTransformArtwork(source: CardTransformSource): Modifier =
    onPlaced { source.artwork = it }.graphicsLayer { alpha = if (CardTransformOrigins.isHidden(source.imageUrl)) 0f else 1f }

internal data class CardTransformFrame(
    val scale: Float,
    val translationX: Float,
    val translationY: Float,
    val clipHeight: Float,
    val clipRadius: Float,
    val coverAlpha: Float
)

private const val COVER_HANDOFF_START = 0.35f
private const val COVER_HANDOFF_END = 0.8f

internal fun cardTransformFrame(origin: Rect, pagePosition: Offset, pageSize: Size, cornerPx: Float, progress: Float): CardTransformFrame {
    val p = progress.coerceIn(0f, 1f)
    val startScale = (origin.width / pageSize.width).coerceIn(0.01f, 1f)
    val scale = lerp(startScale, 1f, p)
    val visibleHeight = lerp(origin.height, pageSize.height, p * p)
    return CardTransformFrame(
        scale = scale,
        translationX = lerp(origin.left - pagePosition.x, 0f, p),
        translationY = lerp(origin.top - pagePosition.y, 0f, p),
        clipHeight = visibleHeight / scale,
        clipRadius = lerp(cornerPx, 0f, p) / scale,
        coverAlpha = cardCoverAlpha(p)
    )
}

internal fun cardCoverAlpha(progress: Float): Float {
    val handoff = ((progress - COVER_HANDOFF_START) / (COVER_HANDOFF_END - COVER_HANDOFF_START)).coerceIn(0f, 1f)
    return 1f - handoff * handoff * (3f - 2f * handoff)
}

private fun flyingCoverRequest(context: Context, url: String): ImageRequest {
    val cached = SingletonImageLoader.get(context).memoryCache?.let { cache ->
        cachedArtworkKey(cache.keys, listOf(url, LevyraArtworkCache.large(url), LevyraArtworkCache.small(url)))
    }
    return ImageRequest.Builder(context)
        .data(cached?.key ?: url)
        .placeholderMemoryCacheKey(cached)
        .build()
}

private data class CardMorphClip(val height: Float, val radius: Float) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline =
        Outline.Rounded(RoundRect(Rect(0f, 0f, size.width, height.coerceAtMost(size.height)), CornerRadius(radius)))
}

private val CardTransformScrim = Color.Black
private const val CARD_TRANSFORM_SCRIM_ALPHA = 0.36f

private val cardTransformOpenSpec: FiniteAnimationSpec<Float> = spring(dampingRatio = 0.9f, stiffness = 160f)
private val cardTransformCloseSpec: FiniteAnimationSpec<Float> = tween(460, easing = LevyraMotion.Easings.Emphasized)

private class CardTransformHostMemory {
    var identity: Any? = null
    var origin: CardTransformOrigin? = null
    var returning = true
    var wasVisible = false
}

@Composable
internal fun CardTransformHost(
    visible: Boolean,
    identity: Any?,
    enter: EnterTransition,
    exit: ExitTransition,
    modifier: Modifier = Modifier,
    zIndex: Float = 0f,
    content: @Composable () -> Unit
) {
    val enabled = LevyraIsDefaultSkin && LocalAnimationsEnabled.current && LocalLevyraVisualCapabilities.current.depthTransitions
    val memory = remember { CardTransformHostMemory() }
    if (visible) {
        if (identity != memory.identity) {
            val claimed = if (enabled && identity != null) CardTransformOrigins.claim() else null
            memory.origin = claimed ?: memory.origin.takeIf { memory.wasVisible }
            memory.identity = identity
        }
        memory.returning = true
    } else if (memory.wasVisible) {
        memory.identity = null
        memory.returning = memory.origin?.canReturn == true
    }
    memory.wasVisible = visible
    val origin = memory.origin?.takeIf { enabled }
    val morphing = origin != null && (visible || memory.returning)
    LevyraOverlayVisibility(
        visible = visible,
        modifier = modifier,
        zIndex = zIndex,
        enter = if (origin != null) EnterTransition.None else enter,
        exit = if (morphing) ExitTransition.None else exit
    ) {
        CardTransformedPage(origin.takeIf { morphing }, content)
    }
}

@Composable
private fun AnimatedVisibilityScope.CardTransformedPage(
    origin: CardTransformOrigin?,
    content: @Composable () -> Unit
) {
    val progress = transition.animateFloat(
        transitionSpec = {
            when {
                origin == null -> snap()
                targetState == EnterExitState.Visible -> cardTransformOpenSpec
                else -> cardTransformCloseSpec
            }
        },
        label = "card-transform"
    ) { state -> if (state == EnterExitState.Visible) 1f else 0f }
    rememberCardFlight(origin)
    CardMorphPage(origin, { progress.value }, content)
}

@Composable
internal fun CardTransformEntrance(identity: Any, content: @Composable (returnToCard: () -> Unit) -> Unit) {
    val enabled = LevyraIsDefaultSkin && LocalAnimationsEnabled.current && LocalLevyraVisualCapabilities.current.depthTransitions
    val origin = remember(identity) { if (enabled) CardTransformOrigins.claim() else null }
    val progress = remember(identity) { Animatable(if (origin != null) 0f else 1f) }
    val page = remember { arrayOfNulls<LayoutCoordinates>(1) }
    val flight = rememberCardFlight(origin)
    LaunchedEffect(origin) {
        if (origin == null) return@LaunchedEffect
        try {
            progress.animateTo(1f, cardTransformOpenSpec)
        } finally {
            flight?.end()
        }
    }
    val returnToCard: () -> Unit = {
        val coordinates = page[0]?.takeIf { it.isAttached }
        if (origin != null && enabled && coordinates != null) {
            val width = coordinates.size.width.toFloat()
            CardTransformOrigins.pendingReturn = CardTransformReturn(
                origin = origin,
                from = Rect(coordinates.positionInRoot(), Size(width, width / origin.coverAspect))
            )
        }
    }
    Box(Modifier.fillMaxSize().onPlaced { page[0] = it }) {
        CardMorphPage(origin, { progress.value }) { content(returnToCard) }
    }
}

@Composable
internal fun CardTransformReturnLayer(modifier: Modifier = Modifier) {
    val pending = CardTransformOrigins.pendingReturn ?: return
    val progress = remember(pending) { Animatable(0f) }
    rememberCardFlight(pending.origin)
    LaunchedEffect(pending) {
        try {
            progress.animateTo(1f, cardTransformCloseSpec)
        } finally {
            if (CardTransformOrigins.pendingReturn === pending) CardTransformOrigins.pendingReturn = null
        }
    }
    val context = LocalContext.current
    val density = LocalDensity.current
    val request = remember(context, pending) { flyingCoverRequest(context, pending.origin.source.imageUrl) }
    val layer = remember { arrayOfNulls<LayoutCoordinates>(1) }
    val from = pending.from
    Box(modifier.fillMaxSize().onPlaced { layer[0] = it }) {
        AsyncImage(
            model = request,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(with(density) { from.width.toDp() }, with(density) { from.height.toDp() })
                .graphicsLayer {
                    val origin = layer[0]?.takeIf { it.isAttached }?.positionInRoot() ?: Offset.Zero
                    val target = pending.origin.bounds() ?: from
                    val p = progress.value
                    val scale = lerp(1f, target.width / from.width, p)
                    transformOrigin = TransformOrigin(0f, 0f)
                    scaleX = scale
                    scaleY = scale
                    translationX = lerp(from.left, target.left, p) - origin.x
                    translationY = lerp(from.top, target.top, p) - origin.y
                    shape = RoundedCornerShape(lerp(0f, pending.origin.source.cornerRadius.toPx(), p) / scale)
                    clip = true
                }
        )
    }
}

@Composable
private fun CardMorphPage(
    origin: CardTransformOrigin?,
    progress: () -> Float,
    content: @Composable () -> Unit
) {
    val page = remember { arrayOfNulls<LayoutCoordinates>(1) }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .drawBehind {
                val value = progress()
                if (origin != null && value < 1f) {
                    drawRect(CardTransformScrim, alpha = CARD_TRANSFORM_SCRIM_ALPHA * value.coerceIn(0f, 1f))
                }
            }
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .onPlaced { page[0] = it }
                .graphicsLayer {
                    val value = progress()
                    val bounds = origin?.bounds()
                    val coordinates = page[0]
                    if (bounds == null || coordinates == null || !coordinates.isAttached || value >= 1f) {
                        clip = false
                        return@graphicsLayer
                    }
                    val current = cardTransformFrame(
                        origin = bounds,
                        pagePosition = coordinates.positionInRoot(),
                        pageSize = size,
                        cornerPx = origin.source.cornerRadius.toPx(),
                        progress = value
                    )
                    transformOrigin = TransformOrigin(0f, 0f)
                    scaleX = current.scale
                    scaleY = current.scale
                    translationX = current.translationX
                    translationY = current.translationY
                    shape = CardMorphClip(current.clipHeight, current.clipRadius)
                    clip = true
                }
        ) {
            CompositionLocalProvider(LocalCardTransformImage provides origin?.source?.imageUrl) {
                content()
            }
            if (origin != null && origin.source.imageUrl.isNotBlank()) {
                val context = LocalContext.current
                val cover = remember(context, origin) { flyingCoverRequest(context, origin.source.imageUrl) }
                AsyncImage(
                    model = cover,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(origin.coverAspect)
                        .graphicsLayer {
                            val value = progress()
                            alpha = if (value >= 1f) 0f else cardCoverAlpha(value)
                            compositingStrategy = CompositingStrategy.ModulateAlpha
                        }
                )
            }
        }
    }
}
