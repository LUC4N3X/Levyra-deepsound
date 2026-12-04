package com.luc4n3x.levyra.ui.discovery

import com.luc4n3x.levyra.ui.components.levyraExpressiveCorner
import androidx.compose.foundation.interaction.MutableInteractionSource
import com.luc4n3x.levyra.ui.components.levyraMarquee
import com.luc4n3x.levyra.ui.LocalAnimationsEnabled
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.foundation.gestures.ScrollableDefaults
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.luc4n3x.levyra.data.ArtworkPalette
import com.luc4n3x.levyra.domain.HomeStyle
import com.luc4n3x.levyra.feature.discovery.DiscoveryCard
import com.luc4n3x.levyra.ui.AtelierPaper
import com.luc4n3x.levyra.ui.AtelierSectionLabel
import com.luc4n3x.levyra.ui.AtelierSerif
import com.luc4n3x.levyra.ui.CoverImage
import com.luc4n3x.levyra.ui.HomeStyleSpec
import com.luc4n3x.levyra.ui.IvoryCornerBadge
import com.luc4n3x.levyra.ui.MonoSectionHeader
import com.luc4n3x.levyra.ui.PrismShelfHeader
import com.luc4n3x.levyra.ui.PrismSplitArtwork
import com.luc4n3x.levyra.ui.SkinSectionTitle
import com.luc4n3x.levyra.ui.StudioSectionHeader
import com.luc4n3x.levyra.ui.artwork.rememberArtworkPalette
import com.luc4n3x.levyra.ui.components.LevyraPressScale
import com.luc4n3x.levyra.ui.components.levyraPressable
import com.luc4n3x.levyra.ui.defaultRailItemMotion
import com.luc4n3x.levyra.ui.defaultRailMotionEnabled
import com.luc4n3x.levyra.ui.defaultRailParallax
import com.luc4n3x.levyra.ui.glacierRailItemMotion
import com.luc4n3x.levyra.ui.glacierRailMotionEnabled
import com.luc4n3x.levyra.ui.i18n.DiscoveryCopy
import com.luc4n3x.levyra.ui.i18n.LocalLevyraStrings
import com.luc4n3x.levyra.ui.i18n.HOME_SUBTITLE_DAILY_DISCOVER
import com.luc4n3x.levyra.ui.i18n.defaultHomeSubtitle
import com.luc4n3x.levyra.ui.i18n.discoveryCopy
import com.luc4n3x.levyra.ui.ivoryRailItemMotion
import com.luc4n3x.levyra.ui.ivoryRailMotionEnabled
import com.luc4n3x.levyra.ui.theme.AtelierDesign
import com.luc4n3x.levyra.ui.theme.IvoryDesign
import com.luc4n3x.levyra.ui.theme.LevyraActivePalette
import com.luc4n3x.levyra.ui.theme.LevyraIsAppleMusic
import com.luc4n3x.levyra.ui.theme.LevyraIsAtelier
import com.luc4n3x.levyra.ui.theme.LevyraIsIvory
import com.luc4n3x.levyra.ui.theme.LevyraIsMono
import com.luc4n3x.levyra.ui.theme.LevyraIsNocturne
import com.luc4n3x.levyra.ui.theme.LevyraIsPrism
import com.luc4n3x.levyra.ui.theme.LevyraIsQobuz
import com.luc4n3x.levyra.ui.theme.LevyraIsSpotify
import com.luc4n3x.levyra.ui.theme.LevyraIsTorque
import com.luc4n3x.levyra.ui.theme.LevyraIsYouTubeMusic
import com.luc4n3x.levyra.ui.theme.LevyraMuted
import com.luc4n3x.levyra.ui.theme.LevyraPanel
import com.luc4n3x.levyra.ui.theme.LevyraText
import com.luc4n3x.levyra.ui.theme.MonoDesign
import com.luc4n3x.levyra.ui.theme.Nocturne78Design
import com.luc4n3x.levyra.ui.theme.PrismAccent
import com.luc4n3x.levyra.ui.theme.PrismDesign
import com.luc4n3x.levyra.ui.theme.TorqueStripShape

private enum class DailyLook { Default, Nocturne, Prism, Torque, Ivory, Mono, Atelier }

private fun dailyLook(): DailyLook = when {
    LevyraIsTorque -> DailyLook.Torque
    LevyraIsIvory -> DailyLook.Ivory
    LevyraIsMono -> DailyLook.Mono
    LevyraIsAtelier -> DailyLook.Atelier
    LevyraIsPrism -> DailyLook.Prism
    LevyraIsNocturne -> DailyLook.Nocturne
    else -> DailyLook.Default
}

internal fun skinShowsDailyDiscovery(): Boolean =
    !LevyraIsQobuz && !LevyraIsAppleMusic && !LevyraIsYouTubeMusic && !LevyraIsSpotify

internal fun androidx.compose.foundation.lazy.LazyListScope.composedDailyDiscovery(skinFeedShown: Boolean) {
    if (!skinShowsDailyDiscovery() || (LevyraIsMono && skinFeedShown)) return
    item(key = "composed-daily-discovery", contentType = "home-daily-discovery") {
        DailyDiscoveryShelf(if (LevyraIsMono) MonoDesign.gutter else AtelierDesign.gutter)
    }
}

@Composable
internal fun DailyDiscoveryShelf(inset: Dp, style: HomeStyle? = null, spec: HomeStyleSpec? = null) {
    val handle = LocalDailyDiscovery.current ?: return
    if (!skinShowsDailyDiscovery()) return
    val ui by handle.state.collectAsStateWithLifecycle()
    LaunchedEffect(handle) { handle.onWarm() }
    val cards = ui.daily
    if (cards.isEmpty()) return
    val code = LocalLevyraStrings.current.code
    val copy = remember(code) { discoveryCopy(code) }
    val look = dailyLook()
    val rowState = rememberLazyListState()
    val defaultMotion = defaultRailMotionEnabled()
    val ivoryMotion = ivoryRailMotionEnabled()
    val monoMotion = glacierRailMotionEnabled()
    val playAll = { handle.onPlayDaily(cards, cards.first()) }
    val density = LocalDensity.current
    val containerWidthPx = LocalWindowInfo.current.containerSize.width
    val defaultCardWidth = remember(containerWidthPx, density, inset) {
        (with(density) { containerWidthPx.toDp() } - inset * 2 - DefaultDailyCardPeek).coerceIn(DefaultDailyCardMinWidth, DefaultDailyCardMaxWidth)
    }
    Column(Modifier.fillMaxWidth().padding(top = dailyTopGap(look, spec))) {
        if (style != null && spec != null) {
            Box(Modifier.padding(bottom = if (look == DailyLook.Default) 6.dp else 12.dp)) { StudioSectionHeader(style, spec, copy.dailyTitle, false, onPlayAll = playAll, subtitle = defaultHomeSubtitle(HOME_SUBTITLE_DAILY_DISCOVER, ""), medallionKey = HOME_SUBTITLE_DAILY_DISCOVER) }
        } else when (look) {
            DailyLook.Prism -> PrismShelfHeader(copy.dailyTitle, inset)
            DailyLook.Mono -> MonoSectionHeader(copy.dailyTitle, Modifier.padding(bottom = MonoDesign.headerToContent))
            DailyLook.Atelier -> AtelierSectionLabel(copy.dailyTitle)
            else -> SkinSectionTitle(copy.dailyTitle, inset)
        }
        LazyRow(
            state = rowState,
            flingBehavior = if (look == DailyLook.Default) rememberSnapFlingBehavior(rowState) else ScrollableDefaults.flingBehavior(),
            contentPadding = PaddingValues(horizontal = inset),
            horizontalArrangement = Arrangement.spacedBy(dailyCardGap(look))
        ) {
            itemsIndexed(cards, key = { _, card -> "daily-${card.key}" }, contentType = { _, _ -> "daily-discovery" }) { index, card ->
                val key = "daily-${card.key}"
                val reason = dailyDiscoveryReason(card, copy, index)
                val onPlay = { handle.onPlayDaily(cards, card) }
                val motion = Modifier
                    .defaultRailItemMotion(defaultMotion, rowState, key)
                    .ivoryRailItemMotion(ivoryMotion, rowState, key)
                    .glacierRailItemMotion(monoMotion, rowState, key)
                Box(motion) {
                    when (look) {
                        DailyLook.Default -> DefaultDailyCard(card, reason, defaultCardWidth, Modifier.defaultRailParallax(defaultMotion, rowState, key), onPlay)
                        DailyLook.Nocturne -> NocturneDailyCard(card, reason, onPlay)
                        DailyLook.Prism -> PrismDailyCard(card, reason, onPlay)
                        DailyLook.Torque -> TorqueDailyCard(card, reason, onPlay)
                        DailyLook.Ivory -> IvoryDailyCard(card, reason, onPlay)
                        DailyLook.Mono -> MonoDailyCard(card, reason, onPlay)
                        DailyLook.Atelier -> AtelierDailyCard(card, reason, onPlay)
                    }
                }
            }
        }
    }
}

private fun dailyTopGap(look: DailyLook, spec: HomeStyleSpec?): Dp = when (look) {
    DailyLook.Prism -> 0.dp
    DailyLook.Torque, DailyLook.Ivory -> 8.dp
    DailyLook.Mono -> MonoDesign.sectionGap
    DailyLook.Atelier -> 0.dp
    DailyLook.Default -> spec?.sectionGap?.plus(10.dp) ?: 24.dp
    DailyLook.Nocturne -> spec?.sectionGap ?: 24.dp
}

private fun dailyCardGap(look: DailyLook): Dp = when (look) {
    DailyLook.Mono -> MonoDesign.itemGap
    DailyLook.Atelier -> AtelierDesign.itemGap
    DailyLook.Prism, DailyLook.Ivory -> 14.dp
    else -> 12.dp
}

internal fun dailyDiscoveryReason(card: DiscoveryCard, copy: DiscoveryCopy, index: Int): String {
    val artist = primaryArtistName(card.reason.seedArtist)
    return if (index % 3 == 2) copy.reasonForFansOf(artist) else copy.reasonSimilarTo(card.reason.seedTitle, artist)
}

private fun primaryArtistName(artist: String): String =
    artist.split(PrimaryArtistSeparators).first().trim().ifBlank { artist.trim() }

@Composable
private fun Modifier.dailyCard(card: DiscoveryCard, reason: String, onPlay: () -> Unit): Modifier =
    levyraPressable(onClick = onPlay, pressedScale = LevyraPressScale.Tile, role = Role.Button)
        .semantics(mergeDescendants = true) { contentDescription = "${card.track.title}, ${card.track.artist}. $reason" }

private fun artworkUrl(card: DiscoveryCard): String = card.track.largeThumbnailUrl.ifBlank { card.track.thumbnailUrl }

private const val DAILY_TEXT_MARQUEE_DELAY = 3200

@Composable
private fun DailyReasonText(reason: String, color: Color, modifier: Modifier = Modifier) {
    val style = MaterialTheme.typography.labelMedium
    var overflows by remember(reason) { mutableStateOf(false) }
    val marquee = overflows && LocalAnimationsEnabled.current
    Box(modifier, contentAlignment = Alignment.CenterStart) {
        Text(
            reason, color = if (marquee) Color.Transparent else color, style = style, fontWeight = FontWeight.SemiBold,
            minLines = 2, maxLines = 2, overflow = TextOverflow.Ellipsis,
            onTextLayout = { layout -> if (layout.hasVisualOverflow) overflows = true }
        )
        if (marquee) {
            Text(
                reason, color = color, style = style, fontWeight = FontWeight.SemiBold, maxLines = 1,
                modifier = Modifier.fillMaxWidth().levyraMarquee(true, DAILY_TEXT_MARQUEE_DELAY, initialDelayMillis = 1600)
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun DefaultDailyCard(card: DiscoveryCard, reason: String, width: Dp, artworkMotion: Modifier, onPlay: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val interaction = remember { MutableInteractionSource() }
    val corner = levyraExpressiveCorner(interaction, rest = DefaultDailyCardCorner, pressed = DefaultDailyCardPressedCorner, label = "daily-card-corner")
    val fallback = remember(scheme.primary, scheme.tertiary) { ArtworkPalette(scheme.primary.toArgb(), scheme.tertiary.toArgb()) }
    val palette by rememberArtworkPalette(paletteKey = "daily-${card.key}", artworkUrl = card.track.thumbnailUrl, fallback = fallback)
    val tint = Color(palette.start)
    val base = lerp(tint, Color.Black, 0.55f)
    val play = lerp(tint, Color.White, 0.6f)
    val marquee = LocalAnimationsEnabled.current
    val locale = LocalConfiguration.current.locales[0]
    val title = remember(card.track.title, locale) { card.track.title.uppercase(locale) }
    Box(
        Modifier
            .width(width)
            .aspectRatio(1f)
            .clip(RoundedCornerShape(corner))
            .background(base)
            .levyraPressable(onClick = onPlay, interactionSource = interaction, pressedScale = LevyraPressScale.Tile, role = Role.Button)
            .semantics(mergeDescendants = true) { contentDescription = "${card.track.title}, ${card.track.artist}. $reason" }
    ) {
        CoverImage(track = card.track, modifier = Modifier.fillMaxSize().then(artworkMotion), highRes = true)
        Box(Modifier.fillMaxSize().background(DefaultDailyScrim))
        Column(
            Modifier.align(Alignment.TopStart).fillMaxWidth().padding(start = 18.dp, end = 18.dp, top = 16.dp).clearAndSetSemantics { },
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                title, color = Color.White, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold,
                maxLines = 1, overflow = if (marquee) TextOverflow.Clip else TextOverflow.Ellipsis,
                modifier = Modifier.fillMaxWidth().levyraMarquee(marquee, DAILY_TEXT_MARQUEE_DELAY, initialDelayMillis = 3000)
            )
            Text(
                card.track.artist, color = Color.White.copy(alpha = 0.78f), style = MaterialTheme.typography.bodyMedium,
                maxLines = 1, overflow = TextOverflow.Ellipsis
            )
        }
        Row(
            Modifier.align(Alignment.BottomStart).fillMaxWidth().padding(start = 18.dp, end = 12.dp, bottom = 12.dp).clearAndSetSemantics { },
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Rounded.AutoAwesome, null, tint = play, modifier = Modifier.size(14.dp))
            Text(
                reason, color = Color.White.copy(alpha = 0.92f), style = MaterialTheme.typography.labelLarge,
                maxLines = 1, overflow = if (marquee) TextOverflow.Clip else TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f).padding(start = 6.dp, end = 12.dp).levyraMarquee(marquee, DAILY_TEXT_MARQUEE_DELAY, initialDelayMillis = 1600)
            )
            Box(
                Modifier.size(48.dp).clip(MaterialShapes.Cookie9Sided.toShape()).background(play),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.PlayArrow, null, tint = base, modifier = Modifier.size(26.dp))
            }
        }
    }
}

private val DefaultDailyCardPeek = 40.dp
private val DefaultDailyCardMinWidth = 240.dp
private val DefaultDailyCardMaxWidth = 380.dp
private val DefaultDailyCardCorner = 28.dp
private val DefaultDailyCardPressedCorner = 36.dp
private val DefaultDailyScrim = Brush.verticalGradient(
    0f to Color.Black.copy(alpha = 0.66f),
    0.22f to Color.Black.copy(alpha = 0.5f),
    0.42f to Color.Transparent,
    0.62f to Color.Transparent,
    1f to Color.Black.copy(alpha = 0.7f)
)

@Composable
private fun NocturneDailyCard(card: DiscoveryCard, reason: String, onPlay: () -> Unit) {
    val accent = MaterialTheme.colorScheme.primary
    Column(Modifier.width(172.dp).dailyCard(card, reason, onPlay)) {
        Box(Modifier.fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(Nocturne78Design.artworkCorner)).background(Nocturne78Design.variant)) {
            CoverImage(track = card.track, modifier = Modifier.fillMaxSize(), highRes = true)
        }
        Column(Modifier.clearAndSetSemantics { }) {
            Box(Modifier.padding(top = 12.dp).width(24.dp).height(1.dp).background(accent))
            Text(
                reason.uppercase(), color = accent, style = MaterialTheme.typography.labelSmall,
                minLines = 2, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 8.dp)
            )
            Text(
                card.track.title, color = LevyraText, style = MaterialTheme.typography.titleLarge.copy(fontSize = 17.sp, lineHeight = 22.sp),
                maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 6.dp)
            )
            Text(card.track.artist, color = LevyraMuted, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun PrismDailyCard(card: DiscoveryCard, reason: String, onPlay: () -> Unit) {
    Box(
        Modifier.size(196.dp, 252.dp).clip(PrismDesign.cut(22.dp)).background(Color.Black).dailyCard(card, reason, onPlay)
    ) {
        PrismSplitArtwork(artworkUrl(card), Modifier.fillMaxSize().clearAndSetSemantics { })
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0.38f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.94f))))
        Column(Modifier.align(Alignment.BottomStart).padding(16.dp).clearAndSetSemantics { }) {
            Text(
                reason, color = Color.White, style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                maxLines = 1, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.clip(CircleShape).background(PrismAccent.gradient(false)).padding(horizontal = 10.dp, vertical = 4.dp)
            )
            Text(
                card.track.title, color = Color.White, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 10.dp)
            )
            Text(card.track.artist, color = Color.White.copy(alpha = 0.7f), style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun TorqueDailyCard(card: DiscoveryCard, reason: String, onPlay: () -> Unit) {
    Box(Modifier.size(212.dp, 276.dp).background(LevyraPanel).dailyCard(card, reason, onPlay)) {
        CoverImage(track = card.track, modifier = Modifier.fillMaxWidth().aspectRatio(1f).clearAndSetSemantics { }, highRes = true)
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0.35f to Color.Transparent, 0.7f to Color.Black.copy(alpha = 0.55f))))
        Box(Modifier.fillMaxSize().clip(TorqueStripShape).background(LevyraActivePalette.blue))
        Column(Modifier.align(Alignment.BottomStart).fillMaxWidth().padding(start = 14.dp, end = 14.dp, bottom = 14.dp).clearAndSetSemantics { }) {
            Text(
                reason.uppercase(), color = Color.White.copy(alpha = 0.85f), fontSize = 10.sp, lineHeight = 13.sp, fontWeight = FontWeight.Bold,
                letterSpacing = 1.sp, maxLines = 1, overflow = TextOverflow.Ellipsis
            )
            Text(
                card.track.title.uppercase(), color = Color.White, fontSize = 15.sp, lineHeight = 18.sp, fontWeight = FontWeight.Bold,
                letterSpacing = 1.4.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 2.dp)
            )
            Text(card.track.artist, color = Color.White.copy(alpha = 0.85f), fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun IvoryDailyCard(card: DiscoveryCard, reason: String, onPlay: () -> Unit) {
    Column(Modifier.width(188.dp).dailyCard(card, reason, onPlay)) {
        Box(Modifier.fillMaxWidth().aspectRatio(1f).clip(IvoryDesign.coverShape).background(LevyraPanel)) {
            CoverImage(track = card.track, modifier = Modifier.fillMaxSize().clearAndSetSemantics { }, highRes = true)
            IvoryCornerBadge(52.dp, Modifier.align(Alignment.BottomEnd)) {
                Icon(Icons.Rounded.PlayArrow, null, tint = IvoryDesign.onInk, modifier = Modifier.size(20.dp))
            }
        }
        Column(Modifier.padding(top = 10.dp).clearAndSetSemantics { }) {
            Text(reason, color = IvoryDesign.ink, style = MaterialTheme.typography.labelMedium, minLines = 2, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(
                card.track.title, color = LevyraText, style = MaterialTheme.typography.titleMedium, maxLines = 1,
                overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 4.dp)
            )
            Text(card.track.artist, color = LevyraMuted, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun MonoDailyCard(card: DiscoveryCard, reason: String, onPlay: () -> Unit) {
    val shape = RoundedCornerShape(MonoDesign.artCorner)
    Column(Modifier.width(MonoDesign.cardWide).dailyCard(card, reason, onPlay)) {
        Box(Modifier.fillMaxWidth().aspectRatio(1f).clip(shape).background(MonoDesign.surface).border(1.dp, MonoDesign.hairline, shape)) {
            CoverImage(track = card.track, modifier = Modifier.fillMaxSize(), highRes = true)
        }
        Column(Modifier.padding(top = 10.dp).clearAndSetSemantics { }) {
            Text(
                reason.uppercase(), color = MonoDesign.accent, style = MaterialTheme.typography.labelMedium,
                minLines = 2, maxLines = 2, overflow = TextOverflow.Ellipsis
            )
            Text(
                card.track.title, color = MonoDesign.text, style = MaterialTheme.typography.titleSmall, maxLines = 1,
                overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 4.dp)
            )
            Text(card.track.artist, color = MonoDesign.textSecondary, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun AtelierDailyCard(card: DiscoveryCard, reason: String, onPlay: () -> Unit) {
    Column(Modifier.width(168.dp).dailyCard(card, reason, onPlay)) {
        Box(
            Modifier.size(168.dp)
                .graphicsLayer {
                    shadowElevation = 12.dp.toPx()
                    shape = AtelierDesign.sleeveShape
                    clip = true
                }
                .background(AtelierPaper)
                .padding(5.dp)
        ) {
            CoverImage(track = card.track, modifier = Modifier.fillMaxSize().clearAndSetSemantics { }, highRes = true)
        }
        Column(Modifier.clearAndSetSemantics { }) {
            Text(
                reason, color = AtelierDesign.accent, style = MaterialTheme.typography.labelSmall, minLines = 2, maxLines = 2,
                overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 10.dp)
            )
            Text(
                card.track.title, fontFamily = AtelierSerif, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, lineHeight = 19.sp,
                color = AtelierDesign.text, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 4.dp)
            )
            Text(card.track.artist, style = MaterialTheme.typography.bodySmall, color = AtelierDesign.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

private val PrimaryArtistSeparators = Regex("""\s*(?:,|&|\s+x\s+|\s+feat\.?\s+|\s+ft\.?\s+)\s*""", RegexOption.IGNORE_CASE)
