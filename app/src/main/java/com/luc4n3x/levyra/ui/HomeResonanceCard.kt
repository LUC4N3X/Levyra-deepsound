package com.luc4n3x.levyra.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.luc4n3x.levyra.domain.ResonanceCommentSnippet
import com.luc4n3x.levyra.domain.Track
import com.luc4n3x.levyra.ui.components.LevyraLoadingIndicator
import com.luc4n3x.levyra.ui.components.LevyraMediaTitle
import com.luc4n3x.levyra.ui.components.rememberLevyraPlayMorphShape
import com.luc4n3x.levyra.ui.i18n.LocalLevyraStrings
import com.luc4n3x.levyra.ui.theme.LevyraCardDesign
import com.luc4n3x.levyra.ui.theme.LevyraCyan
import com.luc4n3x.levyra.ui.theme.LevyraIsNocturne
import com.luc4n3x.levyra.ui.theme.LevyraMuted
import com.luc4n3x.levyra.ui.theme.LevyraText
import com.luc4n3x.levyra.ui.theme.LevyraType
import com.luc4n3x.levyra.ui.theme.Nocturne78Design

private val ResonanceCardShape = RoundedCornerShape(24.dp)
private val ResonanceQuoteHeight = 112.dp
private val ResonanceQuoteRule = 3.dp
private val ResonanceTones = listOf(
    Color(0xFFE57399),
    Color(0xFFE8A85C),
    Color(0xFF5FB8A6),
    Color(0xFFB98AE0)
)

@Composable
internal fun ResonanceFeaturedCard(
    toneIndex: Int,
    track: Track,
    snippet: ResonanceCommentSnippet?,
    active: Boolean,
    isPlaying: Boolean,
    isResolving: Boolean,
    cardWidth: Dp,
    onPlay: () -> Unit,
    onOpenComments: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    val nocturne = LevyraIsNocturne
    val shape = remember(nocturne) { if (nocturne) RoundedCornerShape(Nocturne78Design.cardCorner) else ResonanceCardShape }
    val tone = remember(toneIndex, colors.onSurface) {
        lerp(ResonanceTones[toneIndex.coerceAtLeast(0) % ResonanceTones.size], colors.onSurface, 0.15f)
    }
    Column(
        modifier = modifier
            .width(cardWidth)
            .clip(shape)
            .background(if (nocturne) colors.surfaceContainer else colors.surfaceContainerHigh)
            .then(if (nocturne) Modifier.border(1.dp, colors.outline, shape) else Modifier)
    ) {
        ResonanceComment(
            snippet = snippet,
            tone = tone,
            onOpenComments = onOpenComments
        )
        ResonanceTrackRow(
            track = track,
            active = active,
            isPlaying = isPlaying,
            isResolving = isResolving,
            onPlay = onPlay
        )
    }
}

@Composable
private fun ResonanceComment(snippet: ResonanceCommentSnippet?, tone: Color, onOpenComments: () -> Unit) {
    val strings = LocalLevyraStrings.current
    val author = snippet?.author?.trim().orEmpty()
    val count = snippet?.countText?.let(::youtubeCommentCountBadge)?.takeIf(String::isNotBlank)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) {}
            .pressable(onClick = onOpenComments)
            .padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ResonanceAvatar(snippet?.authorAvatarUrl.orEmpty(), tone)
            Text(
                text = author.ifBlank { strings.tapToOpenComments },
                color = if (author.isBlank()) LevyraMuted else LevyraText,
                style = LevyraType.caption,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            when {
                snippet?.isLoading == true -> LevyraLoadingIndicator(modifier = Modifier.size(12.dp), color = LevyraMuted)
                count != null -> {
                    Icon(Icons.Rounded.ChatBubbleOutline, contentDescription = null, tint = LevyraMuted, modifier = Modifier.size(14.dp))
                    Text(count, color = LevyraMuted, style = LevyraType.caption, fontWeight = FontWeight.SemiBold, maxLines = 1)
                }
            }
        }
        Row(Modifier.fillMaxWidth().height(ResonanceQuoteHeight - 40.dp)) {
            Box(Modifier.width(ResonanceQuoteRule).fillMaxHeight().clip(CircleShape).background(tone.copy(alpha = 0.7f)))
            Box(Modifier.weight(1f).fillMaxHeight().padding(start = 12.dp), contentAlignment = Alignment.CenterStart) {
                when {
                    snippet?.isLoading == true -> ResonanceCommentPlaceholder()
                    snippet?.disabled == true -> ResonanceQuoteText(strings.commentsDisabled, muted = true)
                    snippet?.hasComment == true -> ResonanceQuoteText(snippet.text, muted = false)
                    else -> ResonanceQuoteText(strings.tapToOpenComments, muted = true)
                }
            }
        }
    }
}

@Composable
private fun ResonanceAvatar(url: String, tone: Color) {
    if (url.isNotBlank()) {
        StableRemoteArtwork(
            url = url,
            contentDescription = null,
            modifier = Modifier.size(24.dp).clip(CircleShape),
            contentScale = ContentScale.Crop,
            highRes = false
        )
    } else {
        Box(Modifier.size(24.dp).background(tone.copy(alpha = 0.22f), CircleShape), contentAlignment = Alignment.Center) {
            Icon(Icons.Rounded.ChatBubbleOutline, contentDescription = null, tint = tone, modifier = Modifier.size(13.dp))
        }
    }
}

@Composable
private fun ResonanceQuoteText(text: String, muted: Boolean) {
    val nocturne = LevyraIsNocturne
    Text(
        text = text,
        color = if (muted) LevyraMuted else LevyraText,
        style = if (muted) MaterialTheme.typography.bodyMedium else MaterialTheme.typography.bodyLarge,
        fontFamily = if (nocturne && !muted) FontFamily.Serif else null,
        fontWeight = if (muted) FontWeight.Normal else FontWeight.Medium,
        maxLines = 3,
        overflow = TextOverflow.Ellipsis
    )
}

@Composable
private fun ResonanceCommentPlaceholder() {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(Modifier.fillMaxWidth(0.9f).height(10.dp).clip(RoundedCornerShape(5.dp)).background(LevyraAdaptiveTrack.copy(alpha = 0.35f)))
        Box(Modifier.fillMaxWidth(0.6f).height(10.dp).clip(RoundedCornerShape(5.dp)).background(LevyraAdaptiveTrack.copy(alpha = 0.22f)))
    }
}

@Composable
private fun ResonanceTrackRow(track: Track, active: Boolean, isPlaying: Boolean, isResolving: Boolean, onPlay: () -> Unit) {
    val strings = LocalLevyraStrings.current
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.onSurface.copy(alpha = 0.04f))
            .semantics(mergeDescendants = true) {}
            .pressable(onClick = onPlay)
            .padding(start = 12.dp, end = 12.dp, top = 10.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        CoverImage(track = track, modifier = Modifier.size(44.dp).clip(LevyraCardDesign.ThumbShape), highRes = false)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(LevyraCardDesign.CaptionLineGap)) {
            LevyraMediaTitle(
                text = track.title,
                explicit = track.explicit,
                color = if (active) LevyraCyan else LevyraText,
                style = LevyraType.cardTitle,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                marqueeEnabled = false
            )
            Text(track.artist, color = LevyraMuted, style = LevyraType.metadata, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(resonancePlayShape(active && isPlaying))
                .background(if (active) colors.primaryContainer else colors.onSurface.copy(alpha = 0.08f)),
            contentAlignment = Alignment.Center
        ) {
            when {
                active && isResolving -> LevyraLoadingIndicator(modifier = Modifier.size(18.dp), color = LevyraCyan)
                active -> ActiveTrackEqualizer(color = LevyraCyan, isPlaying = isPlaying, width = 16.dp, height = 12.dp)
                else -> Icon(Icons.Rounded.PlayArrow, contentDescription = strings.play, tint = LevyraText, modifier = Modifier.size(22.dp))
            }
        }
    }
}

@Composable
private fun resonancePlayShape(playing: Boolean): Shape =
    if (LevyraIsNocturne) RoundedCornerShape(Nocturne78Design.controlCorner)
    else rememberLevyraPlayMorphShape(playing = playing, animated = LocalAnimationsEnabled.current)
