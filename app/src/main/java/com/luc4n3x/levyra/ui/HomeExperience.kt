package com.luc4n3x.levyra.ui
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.lerp
import androidx.compose.material.icons.rounded.Podcasts
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Swipe

import com.luc4n3x.levyra.ui.components.LevyraMediaTitle
import com.luc4n3x.levyra.ui.components.LevyraPlayingIndicator
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.translate
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.material3.toShape
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import com.luc4n3x.levyra.ui.theme.LevyraCyan
import com.luc4n3x.levyra.ui.theme.LevyraIsDefaultSkin
import com.luc4n3x.levyra.ui.components.LevyraCardCaption
import com.luc4n3x.levyra.ui.components.LevyraPressScale
import com.luc4n3x.levyra.ui.components.carouselDepthEnabled
import com.luc4n3x.levyra.ui.components.levyraExpressiveCorner
import com.luc4n3x.levyra.ui.components.levyraPressable
import com.luc4n3x.levyra.ui.components.levyraCarouselDepth
import com.luc4n3x.levyra.domain.Track
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.Alignment
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.Column
import com.luc4n3x.levyra.ui.theme.LevyraType
import com.luc4n3x.levyra.ui.theme.LevyraText
import androidx.compose.foundation.border
import com.luc4n3x.levyra.domain.ExploreZone
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.draw.clip
import androidx.compose.material3.MaterialTheme
import com.luc4n3x.levyra.ui.player.horizontalFadeEdges
import androidx.compose.material3.Text
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.dp
import com.luc4n3x.levyra.ui.theme.LevyraBlack
import com.luc4n3x.levyra.ui.theme.LevyraCardDesign
import com.luc4n3x.levyra.ui.theme.LevyraHomeDesign
import kotlin.math.min
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.carousel.HorizontalMultiBrowseCarousel
import androidx.compose.material3.carousel.rememberCarouselState
import androidx.compose.foundation.layout.Row
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.shape.CircleShape

internal val LocalHomeCompactDensity = staticCompositionLocalOf { false }

@Composable
internal fun homeHeaderContentGap(): Dp =
    LevyraHomeDesign.headerContentGap(LocalHomeCompactDensity.current)

internal fun homeCanvasColor(isLight: Boolean): Color =
    if (isLight) LevyraHomeDesign.CanvasLight else LevyraBlack

@Composable
internal fun LevyraHomeAtmosphere(
    isLight: Boolean,
    accent: Color,
    modifier: Modifier = Modifier
) {
    if (com.luc4n3x.levyra.ui.theme.LevyraIsPrism) {
        com.luc4n3x.levyra.ui.theme.PrismAtmosphere(modifier)
        return
    }
    if (LevyraIsDefaultSkin) {
        DefaultPageGlow(isLight = isLight, accent = accent, modifier = modifier)
        return
    }
    if (com.luc4n3x.levyra.ui.theme.LevyraIsNocturne || com.luc4n3x.levyra.ui.theme.LevyraFlatCanvas) {
        Box(modifier.fillMaxSize().background(LevyraBlack))
        return
    }
    Box(
        modifier = modifier
            .fillMaxSize()
            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
            .drawBehind {
                drawHomeBackdrop(
                    canvas = homeCanvasColor(isLight),
                    isLight = isLight,
                    accent = accent
                )
            }
    )
}

@Composable
private fun DefaultPageGlow(isLight: Boolean, accent: Color, modifier: Modifier) {
    val canvas = homeCanvasColor(isLight)
    val target = remember(accent, isLight, canvas) { defaultPageGlowColor(accent, isLight, canvas) }
    val glow by animateColorAsState(
        target,
        if (LocalAnimationsEnabled.current) tween(DefaultPageGlowFadeMillis) else snap(),
        label = "default-page-glow"
    )
    Box(
        modifier = modifier
            .fillMaxSize()
            .drawBehind {
                drawRect(canvas)
                val height = min(size.height, DefaultPageGlowHeight.toPx())
                if (size.width <= 0f || height <= 0f) return@drawBehind
                val reach = height * DefaultPageGlowSlope
                drawRect(
                    brush = Brush.linearGradient(
                        colorStops = defaultPageGlowStops(glow, canvas),
                        start = Offset(0f, 0f),
                        end = Offset(reach, height)
                    ),
                    size = Size(size.width, height)
                )
            }
    )
}

private fun defaultPageGlowColor(accent: Color, isLight: Boolean, canvas: Color): Color {
    if (isLight) return lerp(accent, canvas, 0.78f)
    val luminance = 0.299f * accent.red + 0.587f * accent.green + 0.114f * accent.blue
    return lerp(accent, Color.Black, 0.35f + 0.45f * luminance)
}

private fun defaultPageGlowStops(from: Color, to: Color): Array<Pair<Float, Color>> =
    Array(DefaultPageGlowSteps + 1) { index ->
        val t = index / DefaultPageGlowSteps.toFloat()
        t to lerp(from, to, t * t * (3f - 2f * t))
    }

private const val DefaultPageGlowFadeMillis = 500
private const val DefaultPageGlowSteps = 24
private const val DefaultPageGlowSlope = 0.4663f
private val DefaultPageGlowHeight = 560.dp

private fun DrawScope.drawHomeBackdrop(
    canvas: Color,
    isLight: Boolean,
    accent: Color
) {
    drawRect(canvas)
    val height = min(size.height, HomeBackdropHeight.toPx())
    if (size.width <= 0f || height <= 0f) return

    val primary = mixHomeBackdropColor(accent, HomeBackdropBlue, 0.18f)
    val secondary = mixHomeBackdropColor(accent, HomeBackdropIndigo, 0.46f)
    val tertiary = mixHomeBackdropColor(accent, Color.White, if (isLight) 0.20f else 0.08f)

    val primaryCenter = Offset(
        x = size.width * 0.18f,
        y = height * 0.02f
    )
    val primaryRadius = maxOf(size.width, height) * 0.92f
    val secondaryCenter = Offset(
        x = size.width * 0.96f,
        y = height * 0.12f
    )
    val secondaryRadius = size.width * 0.72f
    val tertiaryCenter = Offset(
        x = size.width * 0.52f,
        y = height * 0.38f
    )
    val tertiaryRadius = maxOf(size.width, height) * 0.58f

    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                primary.copy(alpha = if (isLight) 0.09f else 0.13f),
                primary.copy(alpha = if (isLight) 0.025f else 0.035f),
                Color.Transparent
            ),
            center = primaryCenter,
            radius = primaryRadius
        ),
        center = primaryCenter,
        radius = primaryRadius
    )
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                secondary.copy(alpha = if (isLight) 0.045f else 0.065f),
                Color.Transparent
            ),
            center = secondaryCenter,
            radius = secondaryRadius
        ),
        center = secondaryCenter,
        radius = secondaryRadius
    )
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                tertiary.copy(alpha = if (isLight) 0.028f else 0.04f),
                Color.Transparent
            ),
            center = tertiaryCenter,
            radius = tertiaryRadius
        ),
        center = tertiaryCenter,
        radius = tertiaryRadius
    )
}

private fun mixHomeBackdropColor(first: Color, second: Color, amount: Float): Color {
    val ratio = amount.coerceIn(0f, 1f)
    return Color(
        red = first.red + (second.red - first.red) * ratio,
        green = first.green + (second.green - first.green) * ratio,
        blue = first.blue + (second.blue - first.blue) * ratio,
        alpha = 1f
    )
}

private val HomeBackdropHeight = 420.dp
private val HomeChipVisualHeight = 40.dp
private val HomeChipRestCorner = 20.dp
private val HomeChipPressedCorner = 12.dp
private val HomeBackdropBlue = Color(0xFF0A84FF)
private val HomeBackdropIndigo = Color(0xFF5E5CE6)

internal fun homeChipZones(strings: com.luc4n3x.levyra.ui.i18n.LevyraStrings): List<ExploreZone> {
    val zones = com.luc4n3x.levyra.domain.ExploreCatalog.getZones(strings)
    val podcasts = ExploreZone(
        com.luc4n3x.levyra.domain.EXPLORE_PODCASTS_REQUEST,
        com.luc4n3x.levyra.ui.i18n.podcastCopy(strings.code).title,
        "🎙",
        "",
        0xFF7C4DFF.toInt(),
        0xFF00B0FF.toInt()
    )
    return zones.take(1) + podcasts + zones.drop(1)
}

internal const val DEFAULT_MOODS_CHIP = "default:moods"
private const val DEFAULT_SAMPLES_CHIP = com.luc4n3x.levyra.domain.EXPLORE_SAMPLES_REQUEST + "0"

internal fun defaultHomeChipZones(strings: com.luc4n3x.levyra.ui.i18n.LevyraStrings): List<ExploreZone> = listOf(
    ExploreZone(com.luc4n3x.levyra.domain.EXPLORE_PODCASTS_REQUEST, com.luc4n3x.levyra.ui.i18n.podcastCopy(strings.code).title, "", "", 0, 0),
    ExploreZone(DEFAULT_MOODS_CHIP, strings.exploreMoods, "", "", 0, 0),
    ExploreZone(DEFAULT_SAMPLES_CHIP, strings.exploreSamples, "", "", 0, 0)
)

private fun defaultHomeChipIcon(id: String): androidx.compose.ui.graphics.vector.ImageVector? = when (id) {
    com.luc4n3x.levyra.domain.EXPLORE_PODCASTS_REQUEST -> androidx.compose.material.icons.Icons.Rounded.Podcasts
    DEFAULT_MOODS_CHIP -> androidx.compose.material.icons.Icons.Rounded.Palette
    DEFAULT_SAMPLES_CHIP -> androidx.compose.material.icons.Icons.Rounded.Swipe
    else -> null
}

internal fun com.luc4n3x.levyra.viewmodel.HomeViewModel.openHomeChip(zone: ExploreZone) {
    when (zone.id) {
        com.luc4n3x.levyra.domain.EXPLORE_PODCASTS_REQUEST -> openExplorePodcasts()
        DEFAULT_SAMPLES_CHIP -> openExploreSamples(0)
        else -> openExploreZone(zone)
    }
}

@Composable
internal fun HomeGenreChips(
    zones: List<ExploreZone>,
    contentPadding: PaddingValues,
    onSelect: (ExploreZone) -> Unit,
    modifier: Modifier = Modifier,
    compactPills: Boolean = false,
    state: LazyListState = rememberLazyListState()
) {
    if (com.luc4n3x.levyra.ui.theme.LevyraIsSpotify) {
        LazyRow(state = state, modifier = modifier.fillMaxWidth(), contentPadding = contentPadding, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(zones, key = { zone -> "home-chip-${zone.id}" }, contentType = { "HomeExperience-zones" }) { zone ->
                com.luc4n3x.levyra.ui.components.LevyraFilterPill(label = zone.label, selected = false, onClick = { onSelect(zone) }, role = Role.Button)
            }
        }
        return
    }
    val edges = if (compactPills) {
        Modifier.horizontalFadeEdges(state.canScrollBackward, state.canScrollForward, 12.dp)
    } else Modifier
    LazyRow(
        state = state,
        modifier = modifier.fillMaxWidth().then(edges),
        contentPadding = contentPadding,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items(zones, key = { zone -> "home-chip-${zone.id}" }, contentType = { "HomeExperience-zones" }) { zone ->
            HomeGenreChip(
                label = zone.label,
                compact = compactPills,
                icon = if (compactPills) defaultHomeChipIcon(zone.id) else null,
                onClick = { onSelect(zone) }
            )
        }
    }
}

@Composable
private fun HomeGenreChip(label: String, compact: Boolean, icon: androidx.compose.ui.graphics.vector.ImageVector?, onClick: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val corner = if (LocalAnimationsEnabled.current) {
        levyraExpressiveCorner(
            interactionSource = interaction,
            rest = HomeChipRestCorner,
            pressed = HomeChipPressedCorner,
            label = "homeGenreChipCorner"
        )
    } else {
        HomeChipRestCorner
    }
    Box(
        modifier = Modifier
            .heightIn(min = 48.dp)
            .levyraPressable(
                onClick = onClick,
                interactionSource = interaction,
                pressedScale = LevyraPressScale.Control,
                role = Role.Button
            ),
        contentAlignment = Alignment.Center
    ) {
        Row(
            modifier = homeChipSurface(compact, RoundedCornerShape(corner)),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            if (icon != null) {
                androidx.compose.material3.Icon(
                    icon,
                    contentDescription = null,
                    tint = com.luc4n3x.levyra.ui.components.levyraUtilityColors(com.luc4n3x.levyra.ui.components.LevyraUtilitySeed).accent,
                    modifier = Modifier.size(15.dp)
                )
            }
            Text(
                text = label,
                color = if (compact) LevyraText.copy(alpha = 0.94f) else MaterialTheme.colorScheme.onSurface,
                style = if (compact) MaterialTheme.typography.labelLarge else LevyraType.cardTitle.copy(fontWeight = FontWeight.Bold, letterSpacing = (-0.1).sp),
                maxLines = 1
            )
        }
    }
}

@Composable
private fun homeChipSurface(compact: Boolean, shape: RoundedCornerShape): Modifier {
    if (!compact) {
        return Modifier
            .height(HomeChipVisualHeight)
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .padding(horizontal = 18.dp)
    }
    val fill = if (LevyraIsLight) Color.White.copy(alpha = 0.62f) else Color.Black.copy(alpha = 0.30f)
    val edge = if (LevyraIsLight) Color(0x1F11131F) else Color.White.copy(alpha = 0.16f)
    return Modifier
        .heightIn(min = 36.dp)
        .clip(shape)
        .background(fill)
        .border(1.dp, edge, shape)
        .padding(start = 10.dp, end = 12.dp, top = 6.dp, bottom = 6.dp)
}

private const val PODIUM_PARALLAX_ZOOM = 1.06f
private const val PODIUM_PARALLAX_FOLLOW = 0.35f

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun HomeChartPodium(
    tracks: List<Track>,
    currentId: String?,
    isPlaying: Boolean,
    contentPadding: PaddingValues,
    onPlay: (Track) -> Unit,
    modifier: Modifier = Modifier
) {
    if (tracks.isEmpty()) return
    val carouselState = rememberCarouselState { tracks.size }
    val podiumMotion = defaultRailMotionEnabled()
    val podiumTone = com.luc4n3x.levyra.ui.components.levyraUtilityColors(com.luc4n3x.levyra.ui.components.LevyraUtilitySeed)
    HorizontalMultiBrowseCarousel(
        state = carouselState,
        preferredItemWidth = if (LevyraIsDefaultSkin) LevyraHomeDesign.ArtworkCardWidth else PodiumPreferredWidth,
        itemSpacing = 8.dp,
        contentPadding = contentPadding,
        modifier = modifier
            .fillMaxWidth()
            .height(if (LevyraIsDefaultSkin) LevyraHomeDesign.ArtworkCardWidth + DefaultPodiumCaptionHeight else PodiumCarouselHeight)
    ) { index ->
        val track = tracks[index]
        val active = track.id == currentId
        val shape = if (LevyraIsDefaultSkin) LevyraHomeDesign.ArtworkShape else MaterialTheme.shapes.extraLarge
        if (LevyraIsDefaultSkin) {
            Column(
                Modifier
                    .fillMaxSize()
                    .levyraPressable(onClick = { onPlay(track) }, role = Role.Button, pressedScale = LevyraPressScale.Tile)
            ) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .graphicsLayer {
                            val mask = carouselItemDrawInfo.maskRect
                            this.shape = MaskedWidthShape(mask.left, mask.width, shape)
                            clip = true
                        }
                ) {
                    CoverImage(
                        track = track,
                        modifier = Modifier.fillMaxSize().graphicsLayer {
                            if (podiumMotion) {
                                val info = carouselItemDrawInfo
                                scaleX = PODIUM_PARALLAX_ZOOM
                                scaleY = PODIUM_PARALLAX_ZOOM
                                translationX = (info.maskRect.center.x - size.width / 2f) * PODIUM_PARALLAX_FOLLOW
                            }
                        },
                        highRes = true
                    )
                    PodiumRankBadge(
                        rank = index + 1,
                        active = active,
                        isPlaying = isPlaying,
                        fill = podiumTone.accent,
                        ink = podiumTone.onAccent,
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .graphicsLayer { translationX = carouselItemDrawInfo.maskRect.left }
                    )
                }
                Column(
                    Modifier
                        .fillMaxWidth()
                        .height(DefaultPodiumCaptionHeight)
                        .graphicsLayer {
                            val info = carouselItemDrawInfo
                            translationX = info.maskRect.left
                            alpha = ((info.size - info.minSize) / (info.maxSize - info.minSize).coerceAtLeast(1f))
                                .coerceIn(0f, 1f)
                        }
                        .padding(start = 4.dp, end = 8.dp, top = 8.dp)
                ) {
                    LevyraMediaTitle(
                        text = track.title, explicit = track.explicit,
                        color = if (active) podiumTone.accent else MaterialTheme.colorScheme.onSurface,
                        style = LevyraType.cardTitle,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = track.artist,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = LevyraType.caption,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            return@HorizontalMultiBrowseCarousel
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .maskClip(shape)
                .levyraPressable(onClick = { onPlay(track) }, role = Role.Button, pressedScale = LevyraPressScale.Tile)
        ) {
            CoverImage(
                track = track,
                modifier = Modifier.fillMaxSize().graphicsLayer {
                    if (podiumMotion) {
                        val info = carouselItemDrawInfo
                        scaleX = PODIUM_PARALLAX_ZOOM
                        scaleY = PODIUM_PARALLAX_ZOOM
                        translationX = (info.maskRect.center.x - size.width / 2f) * PODIUM_PARALLAX_FOLLOW
                    }
                },
                highRes = true
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(PodiumScrim)
            )
            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .graphicsLayer {
                        val info = carouselItemDrawInfo
                        translationX = info.maskRect.left
                        alpha = ((info.size - info.minSize) / (info.maxSize - info.minSize).coerceAtLeast(1f))
                            .coerceIn(0f, 1f)
                    }
                    .padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                LevyraMediaTitle(
                    text = track.title, explicit = track.explicit,
                    color = if (active) PodiumActiveInk else Color.White,
                    style = LevyraType.cardTitle.copy(fontSize = 17.sp, lineHeight = 21.sp, fontWeight = FontWeight.ExtraBold),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = track.artist,
                    color = Color.White.copy(alpha = 0.76f),
                    style = LevyraType.caption,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Row(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .graphicsLayer { translationX = carouselItemDrawInfo.maskRect.left }
                    .padding(10.dp)
                    .clip(CircleShape)
                    .background(if (LevyraIsDefaultSkin) podiumTone.accent else Color.Black.copy(alpha = 0.46f))
                    .padding(horizontal = 10.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (active) {
                    LevyraPlayingIndicator(
                        playing = isPlaying,
                        color = PodiumActiveInk,
                        size = 12.dp
                    )
                }
                Text(
                    text = "#${index + 1}",
                    color = if (LevyraIsDefaultSkin) podiumTone.onAccent else Color.White,
                    style = LevyraType.overline.copy(fontSize = 12.sp, fontWeight = FontWeight.Black, letterSpacing = 0.4.sp),
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun PodiumRankBadge(rank: Int, active: Boolean, isPlaying: Boolean, fill: Color, ink: Color, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .padding(10.dp)
            .clip(CircleShape)
            .background(fill)
            .padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        if (active) LevyraPlayingIndicator(playing = isPlaying, color = ink, size = 12.dp)
        Text(
            text = "#$rank",
            color = ink,
            style = LevyraType.overline.copy(fontSize = 12.sp, fontWeight = FontWeight.Black, letterSpacing = 0.4.sp),
            maxLines = 1
        )
    }
}

private class MaskedWidthShape(private val left: Float, private val width: Float, private val base: Shape) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val offset = Offset(left, 0f)
        return when (val outline = base.createOutline(Size(width, size.height), layoutDirection, density)) {
            is Outline.Rounded -> Outline.Rounded(outline.roundRect.translate(offset))
            is Outline.Rectangle -> Outline.Rectangle(outline.rect.translate(offset))
            is Outline.Generic -> Outline.Generic(Path().apply { addPath(outline.path, offset) })
        }
    }
}

private val DefaultPodiumCaptionHeight = 52.dp
private val PodiumPreferredWidth = 236.dp
private val PodiumCarouselHeight = 252.dp
private val PodiumActiveInk = Color(0xFF8FE3FF)
private val PodiumScrim = Brush.verticalGradient(
    0.00f to Color.Black.copy(alpha = 0.30f),
    0.24f to Color.Transparent,
    0.55f to Color.Transparent,
    1.00f to Color.Black.copy(alpha = 0.78f)
)
