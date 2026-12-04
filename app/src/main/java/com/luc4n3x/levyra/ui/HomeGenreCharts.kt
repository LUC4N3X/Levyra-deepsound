package com.luc4n3x.levyra.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.em
import coil3.compose.AsyncImage
import com.luc4n3x.levyra.ui.theme.LevyraHomeDesign
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.sp
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.text.style.TextAlign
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
                    DefaultGenreChartTile(
                        title = zone.label,
                        kicker = kicker,
                        accent = genreChartCoverTone(zone),
                        artworkUrl = cover.artworkUrl,
                        modifier = Modifier.fillMaxWidth().cardTransformArtwork(transformSource)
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
                run {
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
private fun DefaultGenreChartTile(
    title: String,
    kicker: String,
    accent: Color,
    artworkUrl: String?,
    modifier: Modifier = Modifier
) {
    val description = "$kicker $title"
    val locale = LocalConfiguration.current.locales[0]
    val label = remember(kicker, locale) { kicker.uppercase(locale) }
    BoxWithConstraints(
        modifier = modifier
            .aspectRatio(1f)
            .clip(RoundedCornerShape(LevyraHomeDesign.ArtworkCorner))
            .background(lerp(accent, Color.Black, 0.62f))
            .clearAndSetSemantics {
                contentDescription = description
                role = Role.Image
            },
        contentAlignment = Alignment.Center
    ) {
        val unit = maxWidth
        val density = LocalDensity.current
        val photo = artworkUrl?.trim()?.takeIf(String::isNotEmpty)
        if (photo != null) {
            AsyncImage(
                model = photo,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                colorFilter = DefaultGenrePhotoGrade,
                modifier = Modifier.fillMaxSize()
            )
        }
        Box(Modifier.fillMaxSize().background(DefaultGenreDim))
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(horizontal = unit * 0.08f)
        ) {
            Text(
                text = title,
                color = Color.White,
                style = MaterialTheme.typography.titleLarge.copy(
                    fontSize = with(density) { (unit * genreChartTitleScale(title) * 1.1f).toSp() },
                    lineHeight = 1.05.em,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = (-0.01).em,
                    textAlign = TextAlign.Center,
                    shadow = DefaultGenreTextShadow
                ),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = label,
                color = Color.White.copy(alpha = 0.82f),
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.6.sp,
                    shadow = DefaultGenreTextShadow
                ),
                maxLines = 1,
                modifier = Modifier.padding(top = 4.dp)
            )
        }
    }
}

private val DefaultGenrePhotoGrade = ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0.94f) })
private val DefaultGenreDim = Brush.radialGradient(listOf(Color.Black.copy(alpha = 0.58f), Color.Black.copy(alpha = 0.32f)))
private val DefaultGenreTextShadow = Shadow(Color.Black.copy(alpha = 0.45f), Offset(0f, 2f), 10f)
