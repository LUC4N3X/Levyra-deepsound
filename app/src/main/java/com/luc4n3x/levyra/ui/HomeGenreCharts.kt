package com.luc4n3x.levyra.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.runtime.remember
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.ContentScale
import coil3.compose.AsyncImage
import com.luc4n3x.levyra.ui.theme.LevyraHomeDesign
import com.luc4n3x.levyra.ui.theme.LevyraCardDesign
import com.luc4n3x.levyra.ui.components.LevyraCardCaption
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.luc4n3x.levyra.domain.ExploreZone
import com.luc4n3x.levyra.ui.components.LevyraPressScale
import com.luc4n3x.levyra.ui.components.levyraPressable
import com.luc4n3x.levyra.ui.theme.LevyraMuted
import com.luc4n3x.levyra.ui.theme.LevyraText
import com.luc4n3x.levyra.ui.theme.LevyraType
import androidx.compose.ui.unit.Dp

private val HomeGenreChartCardWidth: Dp get() = if (com.luc4n3x.levyra.ui.theme.LevyraIsDefaultSkin) com.luc4n3x.levyra.ui.theme.LevyraHomeDesign.ArtworkCardWidth else 168.dp

@Composable
internal fun HomeGenreChartCarousel(
    zones: List<ExploreZone>,
    kicker: String,
    contentPadding: PaddingValues,
    onOpen: (ExploreZone) -> Unit,
    modifier: Modifier = Modifier
) {
    if (zones.isEmpty()) return
    val listState = rememberLazyListState()
    val motion = defaultRailMotionEnabled()
    LazyRow(
        state = listState,
        contentPadding = contentPadding,
        horizontalArrangement = Arrangement.spacedBy(if (com.luc4n3x.levyra.ui.theme.LevyraIsDefaultSkin) com.luc4n3x.levyra.ui.theme.LevyraHomeDesign.ShelfItemGap else 14.dp),
        modifier = modifier
    ) {
        items(items = zones, key = { zone -> "home-genre-chart-${zone.id}" }, contentType = { "HomeGenreCharts-zones" }) { zone ->
            val cover = rememberGenreChartCover(zone)
            val transformSource = rememberCardTransformSource(cover.artworkUrl, GenreChartCoverCorner)
            Column(
                modifier = Modifier
                    .width(HomeGenreChartCardWidth)
                    .cardTransformTrigger(transformSource)
                    .defaultRailItemMotion(motion, listState, "home-genre-chart-${zone.id}")
                    .levyraPressable(
                        onClick = { onOpen(zone) },
                        role = Role.Button,
                        pressedScale = LevyraPressScale.Tile,
                        onClickLabel = "$kicker ${zone.label}"
                    )
            ) {
                if (com.luc4n3x.levyra.ui.theme.LevyraIsDefaultSkin) {
                    DefaultGenreChartCard(
                        title = zone.label,
                        subtitle = remember(kicker, cover.artists) { (listOf(kicker) + cover.artists.take(3)).joinToString(" · ") },
                        accent = genreChartCoverTone(zone),
                        artworkUrl = cover.artworkUrl,
                        artworkModifier = Modifier.fillMaxWidth().cardTransformArtwork(transformSource)
                    )
                } else {
                    GenreChartCover(
                        genreKey = zone.id,
                        genreTitle = zone.label,
                        accent = genreChartCoverTone(zone),
                        artworkUrl = cover.artworkUrl,
                        kicker = kicker,
                        modifier = Modifier.fillMaxWidth().cardTransformArtwork(transformSource)
                    )
                }
                if (!com.luc4n3x.levyra.ui.theme.LevyraIsDefaultSkin) {
                    Text(
                        text = cover.artists.joinToString(", "),
                        style = LevyraType.caption,
                        color = LevyraMuted,
                        minLines = 2,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 10.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun DefaultGenreChartCard(
    title: String,
    subtitle: String,
    accent: Color,
    artworkUrl: String?,
    artworkModifier: Modifier
) {
    Box(
        modifier = artworkModifier
            .aspectRatio(1f)
            .clip(LevyraHomeDesign.ArtworkShape)
            .background(lerp(accent, Color.Black, 0.62f))
    ) {
        artworkUrl?.trim()?.takeIf(String::isNotEmpty)?.let { photo ->
            AsyncImage(model = photo, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        }
    }
    LevyraCardCaption(
        title = title,
        subtitle = subtitle,
        marqueeTitle = false,
        titleLines = 1,
        modifier = Modifier.padding(top = LevyraCardDesign.CaptionTopGap)
    )
}
