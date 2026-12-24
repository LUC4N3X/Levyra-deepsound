package com.luc4n3x.levyra.ui.player

import androidx.compose.ui.semantics.contentDescription
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.luc4n3x.levyra.domain.ArtistHit
import com.luc4n3x.levyra.domain.Track
import com.luc4n3x.levyra.ui.artwork.SeamlessArtworkImage
import com.luc4n3x.levyra.ui.searchArtistAudienceDetail
import com.luc4n3x.levyra.ui.theme.LevyraPlayerDesign
import com.luc4n3x.levyra.viewmodel.listedArtistHits
import kotlinx.coroutines.delay

private const val PlayerArtistAvatarLimit = 2
private val PlayerTopArtistAvatarSize = 46.dp
private val PlayerTopArtistAvatarStep = 34.dp
private val PlayerArtistPickerAvatar = 56.dp
private const val PlayerArtistLookupPatienceMs = 2_000L

@Composable
internal fun PlayerTopArtistCluster(
    artists: List<ArtistHit>,
    surfaces: PlayerSurfaceTokens,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (artists.size < 2) return

    val visible = artists.take(PlayerArtistAvatarLimit)
    val overflow = (artists.size - visible.size).coerceAtLeast(0)
    val slots = visible.size + if (overflow > 0) 1 else 0
    val totalWidth = PlayerTopArtistAvatarSize +
        PlayerTopArtistAvatarStep * (slots - 1).coerceAtLeast(0).toFloat()

    Box(
        modifier = modifier
            .width(totalWidth)
            .height(PlayerTopArtistAvatarSize)
            .clickable(
                role = Role.Button,
                onClickLabel = contentDescription,
                onClick = onClick
            )
    ) {
        visible.forEachIndexed { index, artist ->
            PlayerTopArtistAvatar(
                artist = artist,
                surfaces = surfaces,
                modifier = Modifier
                    .offset(x = PlayerTopArtistAvatarStep * index.toFloat())
                    .zIndex(index.toFloat())
            )
        }
        if (overflow > 0) {
            Box(
                modifier = Modifier
                    .offset(x = PlayerTopArtistAvatarStep * visible.size.toFloat())
                    .zIndex(visible.size.toFloat())
                    .size(PlayerTopArtistAvatarSize)
                    .shadow(8.dp, CircleShape)
                    .clip(CircleShape)
                    .background(surfaces.control)
                    .border(1.dp, surfaces.content.copy(alpha = 0.20f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "+$overflow",
                    color = surfaces.content,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun PlayerTopArtistAvatar(
    artist: ArtistHit,
    surfaces: PlayerSurfaceTokens,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .size(PlayerTopArtistAvatarSize)
            .shadow(8.dp, CircleShape)
            .clip(CircleShape)
            .background(surfaces.controlQuiet)
            .border(2.dp, surfaces.outline.copy(alpha = 0.72f), CircleShape)
    ) {
        SeamlessArtworkImage(
            url = artist.thumbnailUrl,
            contentDescription = artist.name,
            modifier = Modifier.fillMaxSize()
        ) {
            PlayerArtistInitial(artist.name, surfaces, 15.sp)
        }
    }
}

@Composable
private fun PlayerArtistInitial(
    name: String,
    surfaces: PlayerSurfaceTokens,
    fontSize: androidx.compose.ui.unit.TextUnit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(surfaces.control),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = name.trim().firstOrNull()?.uppercaseChar()?.toString().orEmpty(),
            color = surfaces.content,
            fontSize = fontSize,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
internal fun PlayerArtistPickerSheet(
    track: Track,
    artists: List<ArtistHit>,
    title: String,
    surfaces: PlayerSurfaceTokens,
    animated: Boolean,
    onArtistClick: (ArtistHit) -> Unit,
    onDismissStart: () -> Unit,
    onDismiss: () -> Unit
) {
    var listedArtists by remember(track.id, track.artist) { mutableStateOf(emptyList<ArtistHit>()) }
    LaunchedEffect(track.id, track.artist) {
        delay(PlayerArtistLookupPatienceMs)
        listedArtists = listedArtistHits(track)
    }
    val shownArtists = artists.ifEmpty { listedArtists }
    PlayerSheetFrame(
        surfaces = surfaces,
        animated = animated,
        onDismiss = onDismiss,
        onDismissStart = onDismissStart
    ) { dismiss ->
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = LevyraPlayerDesign.SpaceXl),
            verticalArrangement = Arrangement.spacedBy(LevyraPlayerDesign.SpaceLg)
        ) {
            Column(
                modifier = Modifier.padding(horizontal = LevyraPlayerDesign.Gutter),
                verticalArrangement = Arrangement.spacedBy(LevyraPlayerDesign.SpaceXs)
            ) {
                Text(
                    text = title,
                    color = surfaces.content,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.4).sp,
                    modifier = Modifier.semantics { heading() }
                )
                Text(
                    text = track.artist,
                    color = surfaces.contentMuted,
                    fontSize = 13.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (shownArtists.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(132.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(26.dp),
                        strokeWidth = 2.dp,
                        color = surfaces.content
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = LevyraPlayerDesign.GutterCompact)
                        .clip(LevyraPlayerDesign.ShapeMd),
                    verticalArrangement = Arrangement.spacedBy(LevyraPlayerDesign.DockGap)
                ) {
                    itemsIndexed(
                        items = shownArtists,
                        key = { index, artist -> artist.browseId.ifBlank { "$index:${artist.name}" } },
                        contentType = { _, _ -> "PlayerArtistIdentity-artists" }
                    ) { _, artist ->
                        PlayerArtistPickerRow(
                            artist = artist,
                            surfaces = surfaces,
                            onClick = {
                                dismiss()
                                onArtistClick(artist)
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PlayerArtistPickerRow(
    artist: ArtistHit,
    surfaces: PlayerSurfaceTokens,
    onClick: () -> Unit
) {
    val audience = searchArtistAudienceDetail(artist.subscribers)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(LevyraPlayerDesign.DockInnerCorner))
            .background(surfaces.controlQuiet)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(
                horizontal = LevyraPlayerDesign.SpaceLg,
                vertical = LevyraPlayerDesign.SpaceMd
            ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(LevyraPlayerDesign.SpaceLg)
    ) {
        Box(
            modifier = Modifier
                .size(PlayerArtistPickerAvatar)
                .clip(CircleShape)
                .background(surfaces.control)
        ) {
            SeamlessArtworkImage(
                url = artist.thumbnailUrl,
                contentDescription = null,
                modifier = Modifier.fillMaxSize()
            ) {
                PlayerArtistInitial(artist.name, surfaces, 20.sp)
            }
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(LevyraPlayerDesign.SpaceXxs)
        ) {
            Text(
                text = artist.name,
                color = surfaces.content,
                fontSize = 16.sp,
                lineHeight = 20.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            if (audience.isNotBlank()) {
                Text(
                    text = audience,
                    color = surfaces.contentMuted,
                    fontSize = 13.sp,
                    lineHeight = 17.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        Icon(
            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
            contentDescription = null,
            tint = surfaces.contentMuted,
            modifier = Modifier.size(LevyraPlayerDesign.DockGlyph)
        )
    }
}
