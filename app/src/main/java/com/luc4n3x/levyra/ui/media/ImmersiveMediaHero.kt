package com.luc4n3x.levyra.ui.media

import com.luc4n3x.levyra.ui.components.LevyraShortPlayLabel
import com.luc4n3x.levyra.ui.theme.Nocturne78Palette
import com.luc4n3x.levyra.ui.theme.LevyraIsNocturne
import com.luc4n3x.levyra.ui.theme.LevyraIsDefaultSkin
import com.luc4n3x.levyra.ui.theme.LevyraIsPrism
import com.luc4n3x.levyra.ui.theme.LevyraIsTorque
import com.luc4n3x.levyra.ui.theme.LevyraIsIvory
import com.luc4n3x.levyra.ui.theme.LevyraIsSpotify

import com.luc4n3x.levyra.ui.components.LevyraBackButton
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import com.luc4n3x.levyra.ui.GlassBackdropState
import com.luc4n3x.levyra.ui.ProgressiveTopBlurLayer
import com.luc4n3x.levyra.ui.TopBlurFadeHeight
import com.luc4n3x.levyra.ui.artwork.SeamlessArtworkImage
import com.luc4n3x.levyra.ui.artwork.SoftArtworkBand
import androidx.compose.ui.unit.Density
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.max
import androidx.compose.ui.unit.min
import androidx.compose.ui.unit.sp
import com.luc4n3x.levyra.ui.PlayerMinimumContrast
import com.luc4n3x.levyra.ui.components.LevyraLoadingIndicator
import com.luc4n3x.levyra.ui.components.LevyraPressScale
import com.luc4n3x.levyra.ui.components.levyraExpressiveCorner
import com.luc4n3x.levyra.ui.components.levyraPressable
import com.luc4n3x.levyra.ui.harmonizePlayerAccents
import com.luc4n3x.levyra.ui.playerAdjustForegroundToward
import com.luc4n3x.levyra.ui.playerAmbienceOf
import com.luc4n3x.levyra.ui.playerContrastGradient
import com.luc4n3x.levyra.ui.playerMix
import com.luc4n3x.levyra.ui.theme.LevyraCardDesign
import com.luc4n3x.levyra.ui.theme.LevyraPlayerDesign
import com.luc4n3x.levyra.ui.theme.LevyraType

@Immutable
internal data class ImmersiveMediaColors(
    val fieldTop: Color,
    val fieldMid: Color,
    val base: Color,
    val content: Color,
    val contentMuted: Color,
    val accent: Color,
    val actionStart: Color,
    val actionEnd: Color,
    val actionContent: Color,
    val secondaryFill: Color,
    val hairline: Color
)

@Immutable
internal data class ImmersiveMediaPrimaryAction(
    val enabled: Boolean,
    val label: String,
    val contentDescription: String,
    val icon: ImageVector = Icons.Rounded.PlayArrow,
    val loading: Boolean = false,
    val onClick: () -> Unit
)

internal fun immersiveMediaColors(primary: Color, secondary: Color, lightTheme: Boolean, nocturne: Boolean = false): ImmersiveMediaColors {
    skinMediaColors(primary)?.let { return it }
    if (nocturne) {
        val p = Nocturne78Palette
        return ImmersiveMediaColors(p.black, p.black, p.ink, p.text, p.muted, p.cyan, p.panelSoft, p.panelSoft, p.cyan, p.panel, p.outline)
    }
    val accents = harmonizePlayerAccents(primary, secondary)
    val action = playerContrastGradient(accents.primary, accents.secondary, PlayerMinimumContrast)
    val fieldTop: Color
    val fieldMid: Color
    val base: Color
    val content: Color
    val mutedAlpha: Float
    if (lightTheme) {
        fieldTop = accents.primary.playerMix(Color.White, 0.80f).copy(alpha = 1f)
        fieldMid = accents.primary.playerMix(Color.White, 0.91f).copy(alpha = 1f)
        base = accents.primary.playerMix(Color.White, 0.96f).copy(alpha = 1f)
        content = Color(0xFF111218)
        mutedAlpha = 0.68f
    } else {
        val ambience = playerAmbienceOf(accents.primary, accents.secondary)
        fieldTop = ambience.tint.playerMix(ambience.control, 0.30f).copy(alpha = 1f)
        fieldMid = ambience.elevated.playerMix(ambience.tint, 0.18f).copy(alpha = 1f)
        base = ambience.base
        content = Color.White
        mutedAlpha = 0.70f
    }
    val fields = listOf(fieldTop, fieldMid, base)
    val muted = content.copy(alpha = mutedAlpha)
        .playerAdjustForegroundToward(content, fields, PlayerMinimumContrast)
        .color
    val accent = accents.primary
        .playerAdjustForegroundToward(content, fields, PlayerMinimumContrast)
        .color
    return ImmersiveMediaColors(
        fieldTop = fieldTop,
        fieldMid = fieldMid,
        base = base,
        content = content,
        contentMuted = muted,
        accent = accent,
        actionStart = action.start,
        actionEnd = action.end,
        actionContent = action.content,
        secondaryFill = content.copy(alpha = 0.10f),
        hairline = content.copy(alpha = 0.09f)
    )
}

internal fun immersivePortraitHeroHeight(width: Dp, height: Dp): Dp {
    val viewportTarget = height * 0.54f
    return min(viewportTarget, width)
}

internal fun immersiveWideArtworkSize(width: Dp, height: Dp): Dp =
    min(300.dp, max(240.dp, min(width * 0.34f, height * 0.58f)))

internal fun immersiveHeroHeight(wide: Boolean, width: Dp, height: Dp, topBarHeight: Dp): Dp =
    if (wide) {
        topBarHeight + immersiveWideArtworkSize(width, height) + 20.dp
    } else {
        immersivePortraitHeroHeight(width, height)
    }

@Composable
internal fun animatedImmersiveMediaColors(
    target: ImmersiveMediaColors,
    animated: Boolean,
    labelPrefix: String
): ImmersiveMediaColors {
    val spec: AnimationSpec<Color> = if (animated) {
        tween(LevyraPlayerDesign.PaletteMillis)
    } else {
        snap()
    }
    val fieldTop by animateColorAsState(target.fieldTop, spec, label = "$labelPrefix-field-top")
    val fieldMid by animateColorAsState(target.fieldMid, spec, label = "$labelPrefix-field-mid")
    val base by animateColorAsState(target.base, spec, label = "$labelPrefix-base")
    val content by animateColorAsState(target.content, spec, label = "$labelPrefix-content")
    val contentMuted by animateColorAsState(target.contentMuted, spec, label = "$labelPrefix-content-muted")
    val accent by animateColorAsState(target.accent, spec, label = "$labelPrefix-accent")
    val actionStart by animateColorAsState(target.actionStart, spec, label = "$labelPrefix-action-start")
    val actionEnd by animateColorAsState(target.actionEnd, spec, label = "$labelPrefix-action-end")
    val actionContent by animateColorAsState(target.actionContent, spec, label = "$labelPrefix-action-content")
    val secondaryFill by animateColorAsState(target.secondaryFill, spec, label = "$labelPrefix-secondary-fill")
    val hairline by animateColorAsState(target.hairline, spec, label = "$labelPrefix-hairline")
    return target.copy(
        fieldTop = fieldTop,
        fieldMid = fieldMid,
        base = base,
        content = content,
        contentMuted = contentMuted,
        accent = accent,
        actionStart = actionStart,
        actionEnd = actionEnd,
        actionContent = actionContent,
        secondaryFill = secondaryFill,
        hairline = hairline
    )
}

@Composable
internal fun ImmersiveMediaHero(
    title: String,
    subtitle: String,
    metadata: String,
    colors: ImmersiveMediaColors,
    wide: Boolean,
    viewportWidth: Dp,
    viewportHeight: Dp,
    topBarHeight: Dp,
    onSubtitleClick: (() -> Unit)?,
    actions: @Composable () -> Unit,
    artwork: @Composable BoxScope.() -> Unit,
    modifier: Modifier = Modifier,
    overline: String = "",
    centered: Boolean = false,
    artworkAspect: Float? = null,
    scroll: ImmersiveHeroScroll? = null,
    artworkUrl: String = ""
) {
    if (!wide && SkinMediaHero(title, overline, subtitle, metadata, colors, viewportWidth, topBarHeight, onSubtitleClick, actions, artwork, modifier)) return
    if (wide) scroll?.heroHeightPx = 0f
    val motion = scroll.takeIf { !wide }.activeMotion()
    if (!wide && centered) return CenteredAlbumHero(title, overline, subtitle, metadata, colors, viewportWidth, viewportHeight, artworkAspect, onSubtitleClick, actions, artwork, modifier, motion)
    val heroHeight = immersiveHeroHeight(wide, viewportWidth, viewportHeight, topBarHeight)
    val gutter = immersiveMediaGutter(viewportWidth)
    if (wide) {
        val artworkSize = immersiveWideArtworkSize(viewportWidth, viewportHeight)
        val artworkShape = RoundedCornerShape(LevyraCardDesign.EditorialCorner)
        Row(
            modifier = modifier
                .fillMaxWidth()
                .height(heroHeight)
                .padding(top = topBarHeight, start = 32.dp, end = 32.dp, bottom = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(32.dp),
            verticalAlignment = Alignment.Bottom
        ) {
            Box(
                modifier = Modifier
                    .size(artworkSize)
                    .shadow(
                        elevation = 18.dp,
                        shape = artworkShape,
                        clip = false,
                        ambientColor = Color.Black.copy(alpha = 0.40f),
                        spotColor = Color.Black.copy(alpha = 0.55f)
                    )
                    .clip(artworkShape)
            ) {
                artwork()
            }
            Column(modifier = Modifier.weight(1f)) {
                ImmersiveMediaMetadata(
                    title = title,
                    overline = overline,
                    subtitle = subtitle,
                    metadata = metadata,
                    colors = colors,
                    wide = true,
                    onSubtitleClick = onSubtitleClick
                )
                Spacer(modifier = Modifier.height(18.dp))
                actions()
            }
        }
    } else {
        Column(modifier = modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(heroHeight)
                    .immersiveHeroFrame(motion)
            ) {
                val blurBand = LevyraIsDefaultSkin && artworkUrl.isNotBlank()
                Box(modifier = Modifier.matchParentSize().immersiveHeroArtworkMotion(motion)) {
                    artwork()
                    if (blurBand) {
                        SoftArtworkBand(artworkUrl, ImmersiveHeroBandStart, ImmersiveHeroBandSolid, Modifier.matchParentSize())
                    }
                }
                val scrim = remember(colors.base, blurBand) { immersiveHeroScrim(colors.base, blurBand) }
                Box(modifier = Modifier.fillMaxSize().background(scrim).immersiveHeroDim(motion, colors.base))
                ImmersiveMediaMetadata(
                    title = title,
                    overline = overline,
                    subtitle = subtitle,
                    metadata = "",
                    colors = colors,
                    wide = false,
                    onSubtitleClick = onSubtitleClick,
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .fillMaxWidth()
                        .padding(start = gutter, end = gutter, bottom = 2.dp)
                        .immersiveHeroTitleMotion(motion)
                )
            }
            val tail = remember(colors.base) {
                Brush.verticalGradient(0f to colors.base, 1f to colors.base.copy(alpha = 0f))
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(tail)
                    .padding(start = gutter, end = gutter, bottom = 12.dp)
            ) {
                if (metadata.isNotBlank()) {
                    Text(
                        text = metadata,
                        color = colors.contentMuted,
                        style = LevyraType.metadata,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = if (subtitle.isBlank()) 8.dp else 0.dp)
                    )
                }
                Spacer(modifier = Modifier.height(14.dp))
                actions()
            }
        }
    }
}

private const val ImmersiveHeroBandStart = 0.44f
private const val ImmersiveHeroBandSolid = 0.80f
private val ImmersiveMediaMinimumGutter: Dp = 20.dp
private val ImmersiveMediaContentMaxWidth: Dp = 680.dp

internal fun immersiveMediaGutter(width: Dp): Dp =
    max(ImmersiveMediaMinimumGutter, (width - ImmersiveMediaContentMaxWidth) / 2)

private fun immersiveHeroScrim(base: Color, blurBand: Boolean): Brush = if (blurBand) {
    Brush.verticalGradient(
        0f to Color.Transparent,
        0.48f to Color.Transparent,
        0.70f to base.copy(alpha = 0.28f),
        0.88f to base.copy(alpha = 0.72f),
        1f to base
    )
} else {
    Brush.verticalGradient(
        0f to Color.Transparent,
        0.36f to Color.Transparent,
        0.58f to base.copy(alpha = 0.50f),
        0.80f to base.copy(alpha = 0.88f),
        1f to base
    )
}

@Composable
private fun ImmersiveMediaMetadata(
    title: String,
    overline: String,
    subtitle: String,
    metadata: String,
    colors: ImmersiveMediaColors,
    wide: Boolean,
    onSubtitleClick: (() -> Unit)?,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier, horizontalAlignment = Alignment.Start) {
        if (overline.isNotBlank()) {
            Text(
                text = overline.uppercase(),
                color = colors.contentMuted,
                style = LevyraType.overline,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(6.dp))
        }
        ImmersiveMediaTitle(title, colors, wide)
        if (subtitle.isNotBlank()) {
            ImmersiveMediaSubtitle(subtitle, colors, onSubtitleClick)
        }
        if (metadata.isNotBlank()) {
            Text(
                text = metadata,
                color = colors.contentMuted,
                style = LevyraType.metadata,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun ImmersiveMediaTitle(
    title: String,
    colors: ImmersiveMediaColors,
    wide: Boolean
) {
    val size = remember(title, wide) { LevyraType.heroTitleSize(title, wide) }
    Text(
        text = title,
        color = colors.content,
        style = LevyraType.heroTitle.copy(
            fontSize = size,
            lineHeight = LevyraType.heroLineHeight(size)
        ),
        maxLines = 3,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.semantics { heading() }
    )
}

@Composable
private fun ImmersiveMediaSubtitle(
    subtitle: String,
    colors: ImmersiveMediaColors,
    onClick: (() -> Unit)?
) {
    val interactionModifier = if (onClick != null) {
        Modifier
            .heightIn(min = LevyraPlayerDesign.MinimumTouchTarget)
            .clip(LevyraPlayerDesign.ShapeXs)
            .levyraPressable(onClick = onClick, role = Role.Button, pressedScale = LevyraPressScale.Row)
    } else {
        Modifier.padding(vertical = 6.dp)
    }
    Box(modifier = interactionModifier, contentAlignment = Alignment.CenterStart) {
        Text(
            text = subtitle,
            color = colors.content.copy(alpha = 0.92f),
            style = LevyraType.artist,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
internal fun ImmersiveMediaActionRow(
    primary: ImmersiveMediaPrimaryAction,
    shuffleLabel: String,
    downloadLabel: String,
    colors: ImmersiveMediaColors,
    shuffleEnabled: Boolean,
    downloadEnabled: Boolean,
    onShuffle: () -> Unit,
    onDownload: () -> Unit,
    modifier: Modifier = Modifier,
    centered: Boolean = false,
    secondary: @Composable RowScope.() -> Unit = {}
) {
    if (centered) return CenteredMediaActionRow(primary, shuffleLabel, colors, shuffleEnabled, onShuffle, modifier, secondary)
    if (com.luc4n3x.levyra.ui.theme.LevyraIsAtelier) return AtelierMediaActionRow(primary, shuffleLabel, downloadLabel, shuffleEnabled, downloadEnabled, onShuffle, onDownload, modifier, secondary)
    if (com.luc4n3x.levyra.ui.theme.LevyraIsMono) return MonoMediaActionRow(primary, shuffleLabel, downloadLabel, shuffleEnabled, downloadEnabled, onShuffle, onDownload, modifier, secondary)
    if (com.luc4n3x.levyra.ui.theme.LevyraIsYouTubeMusic) {
        YouTubeMusicMediaActionRow(primary, shuffleLabel, downloadLabel, shuffleEnabled, downloadEnabled, onShuffle, onDownload, modifier, secondary)
        return
    }
    if (com.luc4n3x.levyra.ui.theme.LevyraIsAppleMusic) {
        AppleMusicMediaActionRow(primary, shuffleLabel, downloadLabel, colors, shuffleEnabled, downloadEnabled, onShuffle, onDownload, modifier, secondary)
        return
    }
    if (LevyraIsSpotify) {
        SpotifyMediaActionRow(primary, shuffleLabel, downloadLabel, colors, shuffleEnabled, downloadEnabled, onShuffle, onDownload, modifier, secondary)
        return
    }
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = Modifier.weight(1f, fill = false),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ImmersiveMediaPlayButton(
                primary = primary,
                colors = colors,
                modifier = Modifier.weight(1f, fill = false)
            )
            Spacer(modifier = Modifier.width(12.dp))
            ImmersiveMediaShuffleButton(
                label = shuffleLabel,
                enabled = shuffleEnabled,
                colors = colors,
                onClick = onShuffle
            )
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            secondary()
            ImmersiveMediaQuietAction(
                icon = Icons.Rounded.Download,
                label = downloadLabel,
                enabled = downloadEnabled,
                colors = colors,
                onClick = onDownload
            )
        }
    }
}

private class ImmersivePlayStyle(
    val fill: Color,
    val content: Color,
    val labelStart: Dp,
    val labelEnd: Dp,
    val iconSize: Dp,
    val fontSize: TextUnit
)

private fun immersivePlayStyle(enabled: Boolean, compact: Boolean, colors: ImmersiveMediaColors): ImmersivePlayStyle {
    val (fill, content) = when {
        !enabled -> colors.secondaryFill to colors.contentMuted
        compact -> colors.content.copy(alpha = 0.94f) to colors.base
        else -> colors.actionStart to colors.actionContent
    }
    return if (compact) {
        ImmersivePlayStyle(fill, content, labelStart = 18.dp, labelEnd = 22.dp, iconSize = 22.dp, fontSize = 15.sp)
    } else {
        ImmersivePlayStyle(fill, content, labelStart = 22.dp, labelEnd = 26.dp, iconSize = 26.dp, fontSize = 16.sp)
    }
}

private val ImmersivePlayIconPadding = 16.dp

private fun primaryActionText(primary: ImmersiveMediaPrimaryAction): String =
    if (primary.icon == Icons.Rounded.PlayArrow) LevyraShortPlayLabel else primary.label

@Composable
private fun ImmersiveMediaPlayButton(
    primary: ImmersiveMediaPrimaryAction,
    colors: ImmersiveMediaColors,
    modifier: Modifier = Modifier
) {
    val style = immersivePlayStyle(primary.enabled, LevyraIsDefaultSkin, colors)
    val actionHeight = immersiveActionHeight()
    val interaction = remember { MutableInteractionSource() }
    val corner = levyraExpressiveCorner(
        interactionSource = interaction,
        rest = actionHeight / 2,
        pressed = ImmersiveMediaPressedCorner,
        label = "immersive-play-corner"
    )
    val shape = RoundedCornerShape(corner)
    val content = style.content
    BoxWithConstraints(modifier = modifier) {
        val showLabel = maxWidth >= ImmersiveMediaPlayLabelMinWidth
        Row(
            modifier = Modifier
                .widthIn(min = actionHeight, max = 220.dp)
                .height(actionHeight)
                .clip(shape)
                .background(style.fill)
                .levyraPressable(
                    onClick = primary.onClick,
                    enabled = primary.enabled && !primary.loading,
                    pressedScale = LevyraPressScale.Control,
                    interactionSource = interaction,
                    role = Role.Button,
                    onClickLabel = primary.contentDescription
                )
                .semantics(mergeDescendants = true) {
                    if (!showLabel) contentDescription = primary.contentDescription
                }
                .padding(
                    start = if (showLabel) style.labelStart else ImmersivePlayIconPadding,
                    end = if (showLabel) style.labelEnd else ImmersivePlayIconPadding
                ),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (primary.loading) {
                LevyraLoadingIndicator(
                    color = content,
                    modifier = Modifier.size(28.dp)
                )
            } else {
                Icon(
                    imageVector = primary.icon,
                    contentDescription = null,
                    tint = content,
                    modifier = Modifier.size(style.iconSize)
                )
            }
            if (showLabel) {
                Text(
                    text = primaryActionText(primary),
                    color = content,
                    fontSize = style.fontSize,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.2).sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun ImmersiveMediaShuffleButton(
    label: String,
    enabled: Boolean,
    colors: ImmersiveMediaColors,
    onClick: () -> Unit
) {
    val actionHeight = immersiveActionHeight()
    val interaction = remember { MutableInteractionSource() }
    val corner = levyraExpressiveCorner(
        interactionSource = interaction,
        rest = actionHeight / 2,
        pressed = ImmersiveMediaPressedCorner,
        label = "immersive-shuffle-corner"
    )
    Box(
        modifier = Modifier
            .size(actionHeight)
            .clip(RoundedCornerShape(corner))
            .background(colors.secondaryFill)
            .levyraPressable(
                onClick = onClick,
                enabled = enabled,
                pressedScale = LevyraPressScale.Control,
                interactionSource = interaction,
                role = Role.Button
            ),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = Icons.Rounded.Shuffle,
            contentDescription = label,
            tint = if (enabled) colors.content else colors.contentMuted.copy(alpha = 0.45f),
            modifier = Modifier.size(24.dp)
        )
    }
}

@Composable
internal fun ImmersiveMediaQuietAction(
    icon: ImageVector,
    label: String,
    enabled: Boolean,
    colors: ImmersiveMediaColors,
    onClick: () -> Unit,
    active: Boolean = false,
    activeTint: Color = colors.accent,
    toggleable: Boolean = false
) {
    if (com.luc4n3x.levyra.ui.theme.LevyraIsAtelier) return AtelierQuietAction(icon, label, enabled, onClick, active, toggleable)
    if (com.luc4n3x.levyra.ui.theme.LevyraIsMono) return MonoQuietAction(icon, label, enabled, onClick, active, toggleable)
    Box(
        modifier = Modifier
            .size(LevyraPlayerDesign.MinimumTouchTarget)
            .clip(CircleShape)
            .levyraPressable(
                onClick = onClick,
                enabled = enabled,
                pressedScale = LevyraPressScale.Control,
                role = Role.Button
            )
            .semantics {
                if (toggleable) toggleableState = ToggleableState(active)
            },
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = when {
                !enabled -> colors.contentMuted.copy(alpha = 0.40f)
                active -> activeTint
                else -> colors.contentMuted
            },
            modifier = Modifier.size(24.dp)
        )
    }
}

private val ImmersiveMediaActionHeight: Dp = 56.dp
private val ImmersiveMediaCompactActionHeight: Dp = 48.dp

private fun immersiveActionHeight(): Dp =
    if (LevyraIsDefaultSkin) ImmersiveMediaCompactActionHeight else ImmersiveMediaActionHeight
private val ImmersiveMediaPressedCorner: Dp = 16.dp
private val ImmersiveMediaPlayLabelMinWidth: Dp = 136.dp

@Composable
internal fun ImmersiveMediaTopBar(
    title: String,
    colors: ImmersiveMediaColors,
    collapsedState: State<Boolean>,
    height: Dp,
    animated: Boolean,
    backLabel: String,
    onBack: () -> Unit,
    actions: @Composable RowScope.() -> Unit,
    modifier: Modifier = Modifier,
    heroScroll: ImmersiveHeroScroll? = null,
    glass: GlassBackdropState? = null,
    artworkUrl: String = ""
) {
    val collapsed by collapsedState
    val collapseAnimation = animateFloatAsState(
        targetValue = if (collapsed) 1f else 0f,
        animationSpec = if (animated) tween(220) else snap(),
        label = "immersive-media-topbar"
    )
    val motion = heroScroll.activeMotion()
    if (LevyraIsDefaultSkin) {
        val heightPx = with(LocalDensity.current) { height.toPx() }
        val progress: () -> Float = remember(motion, heightPx, collapseAnimation) {
            { motion.measured()?.topBarProgress(heightPx) ?: collapseAnimation.value }
        }
        ImmersiveBlurTopBar(title, colors, height, progress, glass, artworkUrl, backLabel, onBack, actions, modifier)
        return
    }
    val continuous: () -> Boolean = { motion.measured() != null }
    val collapse: Density.() -> Float = { motion.measured()?.topBarProgress(height.toPx()) ?: collapseAnimation.value }
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .immersiveTopBarBackground(colors.fieldTop, continuous, collapse)
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            ImmersiveBackButton(onClick = onBack, contentDescription = backLabel)
            Text(
                text = title,
                color = colors.content,
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.2).sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .weight(1f)
                    .immersiveTopBarTitle(continuous, collapse)
                    .then(if (immersiveTopBarTitleHidden(continuous(), collapsed, collapseAnimation.value)) Modifier.clearAndSetSemantics {} else Modifier)
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
                content = actions
            )
        }
    }
}

internal val ImmersiveTopBarButtonSize: Dp = 40.dp
internal val ImmersiveTopBarButtonFill: Color = Color.Black.copy(alpha = 0.30f)

@Composable
internal fun ImmersiveBackButton(onClick: () -> Unit, contentDescription: String) {
    if (LevyraIsDefaultSkin) {
        LevyraBackButton(
            onClick = onClick,
            contentDescription = contentDescription,
            size = ImmersiveTopBarButtonSize,
            colors = IconButtonDefaults.iconButtonColors(containerColor = ImmersiveTopBarButtonFill, contentColor = Color.White)
        )
    } else {
        LevyraBackButton(onClick = onClick, contentDescription = contentDescription)
    }
}

@Composable
private fun ImmersiveBlurTopBar(
    title: String,
    colors: ImmersiveMediaColors,
    height: Dp,
    progress: () -> Float,
    glass: GlassBackdropState?,
    artworkUrl: String,
    backLabel: String,
    onBack: () -> Unit,
    actions: @Composable RowScope.() -> Unit,
    modifier: Modifier
) {
    Box(modifier = modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(height)
                .semantics {
                    heading()
                    contentDescription = title
                }
                .drawBehind {
                    val shade = 1f - progress()
                    if (shade > 0f) {
                        drawRect(Brush.verticalGradient(0f to Color.Black.copy(alpha = 0.42f * shade), 1f to Color.Transparent))
                    }
                }
        )
        ProgressiveTopBlurLayer(
            glass = glass,
            progress = progress,
            canvas = colors.base,
            veil = colors.base,
            modifier = Modifier
                .fillMaxWidth()
                .height(height + TopBlurFadeHeight),
            veilStrength = ImmersiveTopBarVeilStrength
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(height)
                .statusBarsPadding()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ImmersiveTopBarPill(artworkUrl, progress, backLabel, onBack)
            Spacer(modifier = Modifier.weight(1f))
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
                content = actions
            )
        }
    }
}

@Composable
private fun ImmersiveTopBarPill(
    artworkUrl: String,
    progress: () -> Float,
    backLabel: String,
    onBack: () -> Unit
) {
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    Row(
        modifier = Modifier
            .height(ImmersiveTopBarButtonSize)
            .drawBehind {
                val reach = size.height + (size.width - size.height) * progress()
                drawRoundRect(
                    color = ImmersiveTopBarButtonFill,
                    topLeft = Offset(if (rtl) size.width - reach else 0f, 0f),
                    size = Size(reach, size.height),
                    cornerRadius = CornerRadius(size.height / 2f)
                )
            },
        verticalAlignment = Alignment.CenterVertically
    ) {
        LevyraBackButton(
            onClick = onBack,
            contentDescription = backLabel,
            size = ImmersiveTopBarButtonSize,
            colors = IconButtonDefaults.iconButtonColors(containerColor = Color.Transparent, contentColor = Color.White)
        )
        if (artworkUrl.isNotBlank()) {
            SeamlessArtworkImage(
                url = artworkUrl,
                modifier = Modifier
                    .padding(end = 4.dp)
                    .size(ImmersiveTopBarArtworkSize)
                    .graphicsLayer {
                        val value = progress()
                        alpha = value
                        scaleX = 0.72f + 0.28f * value
                        scaleY = scaleX
                        shape = ImmersiveTopBarArtworkShape
                        clip = true
                    }
            ) {}
        }
    }
}

private const val ImmersiveTopBarVeilStrength = 0.35f
private val ImmersiveTopBarArtworkSize: Dp = 32.dp
private val ImmersiveTopBarArtworkShape = RoundedCornerShape(12.dp)

@Composable
private fun SkinMediaHero(
    title: String,
    overline: String,
    subtitle: String,
    metadata: String,
    colors: ImmersiveMediaColors,
    viewportWidth: Dp,
    topBarHeight: Dp,
    onSubtitleClick: (() -> Unit)?,
    actions: @Composable () -> Unit,
    artwork: @Composable BoxScope.() -> Unit,
    modifier: Modifier
): Boolean {
    when {
        com.luc4n3x.levyra.ui.theme.LevyraIsAtelier -> AtelierMediaHero(title, overline, subtitle, metadata, colors, viewportWidth, topBarHeight, onSubtitleClick, actions, artwork, modifier)
        com.luc4n3x.levyra.ui.theme.LevyraIsMono -> MonoMediaHero(title, overline, subtitle, metadata, colors, viewportWidth, topBarHeight, onSubtitleClick, actions, artwork, modifier)
        com.luc4n3x.levyra.ui.theme.LevyraIsQobuz -> QobuzMediaHero(title, overline, subtitle, metadata, colors, viewportWidth, topBarHeight, onSubtitleClick, actions, artwork, modifier)
        LevyraIsTorque -> TorqueMediaHero(title, overline, subtitle, metadata, colors, viewportWidth, onSubtitleClick, actions, artwork, modifier)
        com.luc4n3x.levyra.ui.theme.LevyraIsYouTubeMusic -> YouTubeMusicMediaHero(title, overline, subtitle, metadata, colors, viewportWidth, topBarHeight, onSubtitleClick, actions, artwork, modifier)
        com.luc4n3x.levyra.ui.theme.LevyraIsAppleMusic -> AppleMusicMediaHero(title, overline, subtitle, metadata, colors, viewportWidth, topBarHeight, onSubtitleClick, actions, artwork, modifier)
        LevyraIsSpotify -> SpotifyMediaHero(title, overline, subtitle, metadata, colors, viewportWidth, topBarHeight, onSubtitleClick, actions, artwork, modifier)
        LevyraIsIvory -> IvoryMediaHero(title, overline, subtitle, metadata, colors, viewportWidth, topBarHeight, onSubtitleClick, actions, artwork, modifier)
        LevyraIsPrism -> PrismMediaHero(title, overline, subtitle, metadata, colors, viewportWidth, topBarHeight, onSubtitleClick, actions, artwork, modifier)
        LevyraIsNocturne -> NocturneMediaHero(title, overline, subtitle, metadata, colors, topBarHeight, onSubtitleClick, actions, artwork, modifier)
        else -> return false
    }
    return true
}