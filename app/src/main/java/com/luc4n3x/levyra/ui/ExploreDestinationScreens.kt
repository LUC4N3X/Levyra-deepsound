@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)
package com.luc4n3x.levyra.ui

import com.luc4n3x.levyra.ui.components.LevyraMediaTitle
import com.luc4n3x.levyra.ui.components.LevyraBackButton
import com.luc4n3x.levyra.ui.components.LevyraSectionHeader
import com.luc4n3x.levyra.ui.components.LevyraPlayAllIconButton
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.layout.layout
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.runtime.derivedStateOf
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.animation.core.animateFloatAsState
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import com.luc4n3x.levyra.ui.components.LevyraLoadingIndicator
import com.luc4n3x.levyra.ui.i18n.GenreChartCopy
import com.luc4n3x.levyra.ui.i18n.genreChartCopy
import com.luc4n3x.levyra.ui.i18n.genreDiscoveryCopy
import com.luc4n3x.levyra.viewmodel.ExploreGenreDiscoveryState
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.toShape
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.geometry.Offset
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import com.luc4n3x.levyra.ui.components.LevyraPressScale
import com.luc4n3x.levyra.ui.components.levyraPressable
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import coil3.compose.AsyncImage
import com.luc4n3x.levyra.domain.AlbumHit
import com.luc4n3x.levyra.domain.ExploreCategory
import com.luc4n3x.levyra.domain.ExploreZone
import com.luc4n3x.levyra.domain.Track
import com.luc4n3x.levyra.ui.components.carouselDepthEnabled
import com.luc4n3x.levyra.ui.components.levyraCarouselDepth
import com.luc4n3x.levyra.ui.i18n.LevyraStrings
import com.luc4n3x.levyra.ui.theme.LevyraBlack
import com.luc4n3x.levyra.ui.theme.LevyraBlue
import com.luc4n3x.levyra.ui.theme.LevyraCyan
import com.luc4n3x.levyra.ui.theme.LevyraMuted
import com.luc4n3x.levyra.ui.theme.LevyraOrange
import com.luc4n3x.levyra.ui.theme.LevyraPanel
import com.luc4n3x.levyra.ui.theme.LevyraPanelSoft
import com.luc4n3x.levyra.ui.theme.LevyraPink
import com.luc4n3x.levyra.ui.theme.LevyraText
import com.luc4n3x.levyra.ui.theme.LevyraTypeRhythm
import com.luc4n3x.levyra.ui.theme.LevyraViolet
import java.nio.charset.StandardCharsets
import java.util.Base64

internal const val ExploreNewReleasesDestination = "explore-destination-new-releases"
internal const val ExploreMoodsDestination = "explore-destination-moods"
private const val ExploreMoodDestinationPrefix = "explore-destination-mood:"
private const val ExploreCategoryDestinationPrefix = "explore-destination-provider-category:"
private val ExploreDestinationHeaderHeight = 66.dp
private val ExploreMoodsHeroHeight = 184.dp
private val ExploreDestinationBottomInset = 130.dp

internal fun exploreMoodDestination(zoneId: String): String = "$ExploreMoodDestinationPrefix$zoneId"
internal fun exploreMoodDestinationId(destination: String?): String? =
    destination?.takeIf { it.startsWith(ExploreMoodDestinationPrefix) }
        ?.removePrefix(ExploreMoodDestinationPrefix)
        ?.takeIf(String::isNotBlank)

internal fun exploreCategoryDestination(category: ExploreCategory): String {
    val encoder = Base64.getUrlEncoder().withoutPadding()
    val fields = listOf(category.params, category.title, category.section).map { value ->
        encoder.encodeToString(value.toByteArray(StandardCharsets.UTF_8))
    }
    return ExploreCategoryDestinationPrefix + fields.joinToString(".") + ".${category.sectionIndex}"
}

internal fun exploreCategoryDestinationValue(destination: String?): ExploreCategory? {
    val payload = destination
        ?.takeIf { value -> value.startsWith(ExploreCategoryDestinationPrefix) }
        ?.removePrefix(ExploreCategoryDestinationPrefix)
        ?: return null
    val fields = payload.split('.', limit = 4)
    if (fields.size != 4) return null
    return runCatching {
        val decoder = Base64.getUrlDecoder()
        fun decode(value: String): String = String(decoder.decode(value), StandardCharsets.UTF_8)
        ExploreCategory(
            params = decode(fields[0]),
            title = decode(fields[1]),
            section = decode(fields[2]),
            sectionIndex = fields[3].toInt()
        )
    }.getOrNull()?.takeIf { category -> category.params.isNotBlank() && category.title.isNotBlank() }
}

@Composable
internal fun ExploreCollectionDestinationScreen(
    identity: String,
    title: String,
    subtitle: String?,
    zone: ExploreZone?,
    tracks: List<Track>,
    isLoading: Boolean,
    currentTrackId: String?,
    isPlaying: Boolean,
    strings: LevyraStrings,
    backEnabled: Boolean,
    onBack: () -> Unit,
    onPlayAll: () -> Unit,
    onPlayTrack: (Track) -> Unit,
    onRequestTrackArtwork: (Track) -> Unit,
    bottomInset: Dp = ExploreDestinationBottomInset,
    chart: List<Track> = emptyList(),
    chartLoading: Boolean = false,
    discovery: ExploreGenreDiscoveryState = ExploreGenreDiscoveryState(),
    discoveryActions: GenreDiscoveryActions? = null,
    chartActions: GenreChartActions? = null
) {
    BackHandler(enabled = backEnabled, onBack = onBack)
    val rotationBucket = remember(identity) {
        exploreGenreRotationBucket(System.currentTimeMillis())
    }
    val trackStructure = remember(tracks) { tracks.map { track -> track.id } }
    val chartStructure = remember(chart) { chart.map { track -> track.id } }
    val editorialStructure = remember(trackStructure, chartStructure, chartLoading, identity, rotationBucket) {
        buildExploreGenreEditorial(
            tracks = tracks,
            zoneId = zone?.id ?: identity,
            rotationBucket = rotationBucket,
            chart = chart,
            chartLoading = chartLoading
        )
    }
    val editorial = remember(editorialStructure, tracks, chart) {
        refreshExploreGenreEditorialMetadata(editorialStructure, tracks + chart)
    }
    val pageDiscovery = remember(editorialStructure, discovery) { dedupeGenreDiscovery(editorialStructure, discovery) }
    if (com.luc4n3x.levyra.ui.theme.LevyraIsIvory) {
        IvoryCollectionDestination(
            title, subtitle, tracks, editorial, isLoading, currentTrackId, strings, bottomInset,
            onBack, onPlayAll, onPlayTrack, onRequestTrackArtwork, pageDiscovery, discoveryActions
        )
        return
    }
    if (com.luc4n3x.levyra.ui.theme.LevyraIsTorque) {
        TorqueCollectionDestination(
            title, subtitle, tracks, editorial, isLoading, currentTrackId, strings, bottomInset,
            onBack, onPlayAll, onPlayTrack, onRequestTrackArtwork, pageDiscovery, discoveryActions
        )
        return
    }
    if (LevyraIsPrismOnly) {
        PrismCollectionDestination(
            title, subtitle, tracks, editorial, isLoading, currentTrackId, strings, bottomInset,
            onBack, onPlayAll, onPlayTrack, onRequestTrackArtwork, pageDiscovery, discoveryActions
        )
        return
    }
    if (com.luc4n3x.levyra.ui.theme.LevyraIsAtelier) {
        AtelierCollectionDestination(
            title, subtitle, tracks, editorial, isLoading, currentTrackId, strings, bottomInset,
            onBack, onPlayAll, onPlayTrack, onRequestTrackArtwork, pageDiscovery, discoveryActions
        )
        return
    }
    val categoryPalette = exploreCategoryPalette(identity)
    val accent = zone?.let { value -> Color(value.accentStart) } ?: categoryPalette.first
    val headerColor = remember(accent) { lerp(accent, LevyraBlack, ExploreCollectionHeaderShade) }
    val listState = rememberLazyListState()
    val heroScrolledAway by remember(listState) {
        derivedStateOf { listState.firstVisibleItemIndex > 0 }
    }
    var chartOpen by rememberSaveable(identity) { mutableStateOf(false) }

    ExploreDestinationSurface(
        title = title,
        subtitle = subtitle,
        strings = strings,
        onBack = onBack,
        headerColor = headerColor,
        titleVisible = (tracks.isEmpty() && editorial.chart.isEmpty()) || heroScrolledAway,
        trailing = if ((tracks.isNotEmpty() || editorial.chart.isNotEmpty()) && heroScrolledAway) {
            { ExploreCollectionPlayAllButton(strings = strings, onPlayAll = onPlayAll) }
        } else {
            null
        },
        bottomInset = bottomInset
    ) { contentPadding ->
        ExploreCollectionDestinationContent(
            title = title,
            subtitle = subtitle,
            tracks = tracks,
            editorial = editorial,
            isLoading = isLoading,
            currentTrackId = currentTrackId,
            isPlaying = isPlaying,
            strings = strings,
            contentPadding = contentPadding,
            listState = listState,
            headerColor = headerColor,
            genreKey = zone?.id ?: identity,
            accent = accent,
            onPlayAll = onPlayAll,
            onPlayTrack = onPlayTrack,
            onRequestTrackArtwork = onRequestTrackArtwork,
            onOpenChart = { chartOpen = true },
            discovery = pageDiscovery,
            discoveryActions = discoveryActions
        )
    }
    if (chartOpen && editorial.chart.isNotEmpty()) {
        val lead = editorial.chart.first()
        GenreChartDestinationScreen(
            genreKey = zone?.id ?: identity,
            genreTitle = title,
            accent = accent,
            artworkUrl = lead.largeThumbnailUrl.ifBlank { lead.thumbnailUrl },
            chart = editorial.chart,
            loading = editorial.chartLoading,
            currentTrackId = currentTrackId,
            isPlaying = isPlaying,
            strings = strings,
            backEnabled = backEnabled,
            onBack = { chartOpen = false },
            onPlayTrack = onPlayTrack,
            onRequestTrackArtwork = onRequestTrackArtwork,
            bottomInset = bottomInset,
            actions = chartActions
        )
    }
}

@Composable
private fun ExploreCollectionPlayAllButton(
    strings: LevyraStrings,
    onPlayAll: () -> Unit,
    size: Dp = 42.dp
) {
    LevyraPlayAllIconButton(onClick = onPlayAll, size = size, contentDescription = strings.playAll)
}

@Composable
private fun ExploreCollectionDestinationContent(
    title: String,
    subtitle: String?,
    tracks: List<Track>,
    editorial: ExploreGenreEditorial,
    isLoading: Boolean,
    currentTrackId: String?,
    isPlaying: Boolean,
    strings: LevyraStrings,
    contentPadding: PaddingValues,
    listState: LazyListState,
    headerColor: Color,
    genreKey: String,
    accent: Color,
    onPlayAll: () -> Unit,
    onPlayTrack: (Track) -> Unit,
    onRequestTrackArtwork: (Track) -> Unit,
    onOpenChart: () -> Unit,
    discovery: ExploreGenreDiscoveryState,
    discoveryActions: GenreDiscoveryActions?
) {
    val empty = tracks.isEmpty() && editorial.chart.isEmpty() && !discovery.hasVisibleContent
    when {
        empty && (isLoading || editorial.chartLoading || discovery.isLoading) -> ExploreCollectionLoading(contentPadding)
        empty -> ExploreCollectionEmpty(
            contentPadding = contentPadding,
            message = strings.exploreEmpty
        )
        else -> ExploreCollectionList(
            title = title,
            subtitle = subtitle,
            tracks = tracks,
            editorial = editorial,
            currentTrackId = currentTrackId,
            isPlaying = isPlaying,
            strings = strings,
            contentPadding = contentPadding,
            listState = listState,
            headerColor = headerColor,
            genreKey = genreKey,
            accent = accent,
            onPlayAll = onPlayAll,
            onPlayTrack = onPlayTrack,
            onRequestTrackArtwork = onRequestTrackArtwork,
            onOpenChart = onOpenChart,
            discovery = discovery,
            discoveryActions = discoveryActions
        )
    }
}

@Composable
private fun ExploreCollectionLoading(contentPadding: PaddingValues) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(contentPadding),
        contentAlignment = Alignment.Center
    ) {
        CircularProgressIndicator(color = LevyraCyan, strokeWidth = 3.dp)
    }
}

@Composable
private fun ExploreCollectionEmpty(
    contentPadding: PaddingValues,
    message: String
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(contentPadding)
            .padding(horizontal = 28.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = message,
            color = LevyraMuted,
            fontSize = 15.sp,
            lineHeight = 21.sp,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
private fun ExploreCollectionList(
    title: String,
    subtitle: String?,
    tracks: List<Track>,
    editorial: ExploreGenreEditorial,
    currentTrackId: String?,
    isPlaying: Boolean,
    strings: LevyraStrings,
    contentPadding: PaddingValues,
    listState: LazyListState,
    headerColor: Color,
    genreKey: String,
    accent: Color,
    onPlayAll: () -> Unit,
    onPlayTrack: (Track) -> Unit,
    onRequestTrackArtwork: (Track) -> Unit,
    onOpenChart: () -> Unit,
    discovery: ExploreGenreDiscoveryState,
    discoveryActions: GenreDiscoveryActions?
) {
    val chartCopy = remember(strings.code) { genreChartCopy(strings.code) }
    val discoveryCopy = remember(strings.code) { genreDiscoveryCopy(strings.code) }
    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = ExploreCollectionGutter,
            end = ExploreCollectionGutter,
            bottom = contentPadding.calculateBottomPadding()
        ),
        verticalArrangement = Arrangement.spacedBy(ExploreSegmentGap)
    ) {
        exploreCollectionHeroItem(
            title = title,
            subtitle = subtitle,
            headerColor = headerColor,
            topInset = contentPadding.calculateTopPadding(),
            track = tracks.firstOrNull() ?: editorial.chart.firstOrNull(),
            strings = strings,
            onPlayAll = onPlayAll,
            onRequestTrackArtwork = onRequestTrackArtwork
        )
        exploreChartItems(
            chart = editorial.chart,
            loading = editorial.chartLoading,
            genreKey = genreKey,
            genreTitle = title,
            accent = accent,
            copy = chartCopy,
            strings = strings,
            currentTrackId = currentTrackId,
            isPlaying = isPlaying,
            onOpenChart = onOpenChart,
            onPlayTrack = onPlayTrack,
            onRequestTrackArtwork = onRequestTrackArtwork
        )
        exploreFeaturedItems(
            tracks = editorial.featured,
            currentTrackId = currentTrackId,
            strings = strings,
            onPlayTrack = onPlayTrack,
            onRequestTrackArtwork = onRequestTrackArtwork
        )
        genreArtistRowItems(
            entries = genreArtistEntries(editorial, discovery),
            title = strings.artists,
            skin = ExploreDefaultDiscoverySkin,
            onPlayTrack = onPlayTrack,
            onRequestTrackArtwork = onRequestTrackArtwork,
            onOpenArtist = { name -> discoveryActions?.openArtist?.invoke(name) }
        )
        genreAlbumRowItems(
            entries = genreAlbumEntries(editorial, discovery),
            title = strings.albumsPlain,
            skin = ExploreDefaultDiscoverySkin,
            onPlayTrack = onPlayTrack,
            onRequestTrackArtwork = onRequestTrackArtwork,
            onOpenAlbum = { album -> discoveryActions?.openAlbum?.invoke(album) }
        )
        if (discoveryActions != null) {
            genreDiscoveryItems(discovery, discoveryCopy, ExploreDefaultDiscoverySkin, discoveryActions)
        }
        exploreEssentialItems(
            tracks = editorial.essentials,
            currentTrackId = currentTrackId,
            isPlaying = isPlaying,
            strings = strings,
            onPlayTrack = onPlayTrack,
            onRequestTrackArtwork = onRequestTrackArtwork
        )
    }
}

private fun LazyListScope.exploreCollectionHeroItem(
    title: String,
    subtitle: String?,
    headerColor: Color,
    topInset: Dp,
    track: Track?,
    strings: LevyraStrings,
    onPlayAll: () -> Unit,
    onRequestTrackArtwork: (Track) -> Unit
) {
    item(key = "explore-collection-hero") {
        if (track != null) {
            LaunchedEffect(track.id) {
                onRequestTrackArtwork(track)
            }
        }
        ExploreCollectionHero(
            title = title,
            subtitle = subtitle,
            headerColor = headerColor,
            topInset = topInset,
            artworkUrl = track?.let { it.largeThumbnailUrl.ifBlank { it.thumbnailUrl } }.orEmpty(),
            strings = strings,
            onPlayAll = onPlayAll
        )
    }
}

private fun LazyListScope.exploreFeaturedItems(
    tracks: List<Track>,
    currentTrackId: String?,
    strings: LevyraStrings,
    onPlayTrack: (Track) -> Unit,
    onRequestTrackArtwork: (Track) -> Unit
) {
    if (tracks.isEmpty()) return
    item(key = "explore-genre-popular-header") {
        ExploreGenreSectionHeader(strings.popularTracks)
    }
    item(key = "explore-genre-popular") {
        val featuredState = rememberLazyListState()
        val featuredDepth = carouselDepthEnabled()
        LazyRow(
            state = featuredState,
            modifier = Modifier.exploreFullBleed(ExploreCollectionGutter),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(horizontal = ExploreCollectionGutter)
        ) {
            items(
                items = tracks,
                key = { track -> "explore-featured-${track.id}" },
                contentType = { "ExploreDestinationScreens-tracks" }
            ) { track ->
                LaunchedEffect(track.id) {
                    onRequestTrackArtwork(track)
                }
                Box(
                    modifier = Modifier.levyraCarouselDepth(
                        featuredState,
                        "explore-featured-${track.id}",
                        featuredDepth
                    )
                ) {
                    ExploreGenreTrackCard(
                        track = track,
                        isCurrent = track.id == currentTrackId,
                        onClick = { onPlayTrack(track) }
                    )
                }
            }
        }
    }
}

private fun LazyListScope.exploreEssentialItems(
    tracks: List<Track>,
    currentTrackId: String?,
    isPlaying: Boolean,
    strings: LevyraStrings,
    onPlayTrack: (Track) -> Unit,
    onRequestTrackArtwork: (Track) -> Unit
) {
    if (tracks.isEmpty()) return
    item(key = "explore-genre-songs-header") {
        ExploreGenreSectionHeader(strings.songsPlain)
    }
    itemsIndexed(
        items = tracks,
        key = { _, track -> "explore-destination-track-${track.id}" },
        contentType = { _, _ -> "ExploreDestinationScreens-tracks" }
    ) { index, track ->
        LaunchedEffect(track.id) {
            onRequestTrackArtwork(track)
        }
        ExploreDestinationTrackRow(
            track = track,
            shape = exploreSegmentShape(index = index, count = tracks.size),
            isCurrent = track.id == currentTrackId,
            isPlaying = isPlaying && track.id == currentTrackId,
            onClick = { onPlayTrack(track) }
        )
    }
}

private fun LazyListScope.exploreChartItems(
    chart: List<Track>,
    loading: Boolean,
    genreKey: String,
    genreTitle: String,
    accent: Color,
    copy: GenreChartCopy,
    strings: LevyraStrings,
    currentTrackId: String?,
    isPlaying: Boolean,
    onOpenChart: () -> Unit,
    onPlayTrack: (Track) -> Unit,
    onRequestTrackArtwork: (Track) -> Unit
) {
    if (chart.isEmpty() && !loading) return
    item(key = "explore-chart-header") {
        ExploreGenreSectionHeader(copy.title)
    }
    if (chart.isEmpty()) {
        item(key = "explore-chart-loading") {
            ExploreGenreChartLoading(text = copy.loading, accent = accent)
        }
        return
    }
    item(key = "explore-chart-intro") {
        val lead = chart.first()
        ExploreGenreChartIntro(
            genreKey = genreKey,
            genreTitle = genreTitle,
            accent = accent,
            artworkUrl = lead.largeThumbnailUrl.ifBlank { lead.thumbnailUrl },
            copy = copy,
            playLabel = strings.playAll,
            onOpen = onOpenChart,
            onPlay = { onPlayTrack(lead) }
        )
    }
    val visible = chart.take(ExploreChartCollapsedCount)
    itemsIndexed(
        items = visible,
        key = { _, track -> "explore-chart-${track.id}" },
        contentType = { _, _ -> "ExploreDestinationScreens-visible" }
    ) { index, track ->
        LaunchedEffect(track.id) {
            onRequestTrackArtwork(track)
        }
        ExploreGenreChartRow(
            rank = index + 1,
            track = track,
            accent = accent,
            shape = exploreSegmentShape(index = index, count = visible.size),
            isCurrent = track.id == currentTrackId,
            isPlaying = isPlaying && track.id == currentTrackId,
            onClick = { onPlayTrack(track) }
        )
    }
    if (chart.size > ExploreChartCollapsedCount) {
        item(key = "explore-chart-toggle") {
            ExploreGenreChartToggle(label = copy.showAll, onClick = onOpenChart)
        }
    }
    item(key = "explore-chart-credit") {
        Text(
            text = copy.credit,
            color = LevyraMuted,
            fontSize = 11.5.sp,
            lineHeight = LevyraTypeRhythm.lineHeight(11.5.sp),
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 4.dp, top = 6.dp, end = 4.dp)
        )
    }
}

@Composable
private fun ExploreGenreChartIntro(
    genreKey: String,
    genreTitle: String,
    accent: Color,
    artworkUrl: String,
    copy: GenreChartCopy,
    playLabel: String,
    onOpen: () -> Unit,
    onPlay: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        GenreChartCover(
            genreKey = genreKey,
            genreTitle = genreTitle,
            accent = accent,
            artworkUrl = artworkUrl,
            kicker = copy.title,
            modifier = Modifier
                .width(144.dp)
                .levyraPressable(
                    onClick = onOpen,
                    pressedScale = LevyraPressScale.Tile,
                    role = Role.Button,
                    onClickLabel = copy.showAll
                )
        )
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(onClick = onOpen, onClickLabel = copy.showAll, role = Role.Button)
                    .padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = copy.subtitle,
                    color = LevyraText.copy(alpha = 0.86f),
                    fontSize = 14.sp,
                    lineHeight = LevyraTypeRhythm.lineHeight(14.sp),
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 4,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                    contentDescription = null,
                    tint = lerp(accent, Color.White, 0.42f),
                    modifier = Modifier.size(18.dp)
                )
            }
            LevyraPlayAllIconButton(
                onClick = onPlay,
                size = 48.dp,
                contentDescription = "$playLabel, ${copy.title}"
            )
        }
    }
}

@Composable
internal fun ExploreGenreChartRow(
    rank: Int,
    track: Track,
    accent: Color,
    shape: Shape,
    isCurrent: Boolean,
    isPlaying: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val rankColor = when {
        isCurrent -> LevyraCyan
        rank <= 3 -> lerp(accent, Color.White, 0.42f)
        else -> LevyraText.copy(alpha = 0.46f)
    }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 68.dp)
            .clip(shape)
            .background(if (isCurrent) LevyraCyan.copy(alpha = 0.16f) else LevyraPanel.copy(alpha = 0.78f))
            .clickable(onClick = onClick, onClickLabel = track.title, role = Role.Button)
            .padding(start = 4.dp, end = 12.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = rank.toString(),
            color = rankColor,
            fontSize = 24.sp,
            lineHeight = 26.sp,
            fontWeight = FontWeight.Black,
            letterSpacing = (-0.5).sp,
            textAlign = TextAlign.Center,
            maxLines = 1,
            style = TextStyle(fontFeatureSettings = "tnum"),
            modifier = Modifier.width(44.dp)
        )
        AsyncImage(
            model = track.thumbnailUrl.ifBlank { track.largeThumbnailUrl },
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(52.dp)
                .clip(if (isCurrent) MaterialShapes.Cookie9Sided.toShape() else RoundedCornerShape(12.dp))
                .background(LevyraPanelSoft)
        )
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            LevyraMediaTitle(
                text = track.title, explicit = track.explicit,
                color = if (isCurrent) LevyraCyan else LevyraText,
                fontSize = 14.5.sp,
                lineHeight = LevyraTypeRhythm.lineHeight(14.5.sp),
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = track.artist,
                color = LevyraMuted,
                fontSize = 12.5.sp,
                lineHeight = LevyraTypeRhythm.lineHeight(12.5.sp),
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (isCurrent) {
            Icon(
                imageVector = if (isPlaying) Icons.Rounded.GraphicEq else Icons.Rounded.PlayArrow,
                contentDescription = null,
                tint = LevyraCyan,
                modifier = Modifier.size(22.dp)
            )
        }
    }
}

@Composable
private fun ExploreGenreChartToggle(
    label: String,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            modifier = Modifier
                .levyraPressable(onClick = onClick, role = Role.Button)
                .heightIn(min = 48.dp)
                .clip(CircleShape)
                .background(LevyraPanelSoft)
                .padding(horizontal = 20.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = label,
                color = LevyraText,
                fontSize = 14.sp,
                lineHeight = LevyraTypeRhythm.lineHeight(14.sp),
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                contentDescription = null,
                tint = LevyraText,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
internal fun ExploreGenreChartLoading(text: String, accent: Color) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .clip(RoundedCornerShape(ExploreSegmentOuterRadius))
            .background(LevyraPanel.copy(alpha = 0.78f))
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        LevyraLoadingIndicator(
            color = lerp(accent, Color.White, 0.42f),
            modifier = Modifier.size(36.dp)
        )
        Text(
            text = text,
            color = LevyraText.copy(alpha = 0.86f),
            fontSize = 14.sp,
            lineHeight = LevyraTypeRhythm.lineHeight(14.sp),
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier
                .weight(1f)
                .semantics { liveRegion = LiveRegionMode.Polite }
        )
    }
}

private const val ExploreChartCollapsedCount = 5

@Composable
internal fun ExploreGenreSectionHeader(title: String) {
    LevyraSectionHeader(title = title, modifier = Modifier.padding(top = 18.dp, bottom = 8.dp))
}

@Composable
private fun ExploreGenreTrackCard(
    track: Track,
    isCurrent: Boolean,
    onClick: () -> Unit
) {
    val artwork = track.largeThumbnailUrl.ifBlank { track.thumbnailUrl }
    val artworkShape = if (isCurrent) MaterialShapes.Cookie9Sided.toShape() else RoundedCornerShape(28.dp)
    Column(
        modifier = Modifier
            .width(148.dp)
            .levyraPressable(
                onClick = onClick,
                pressedScale = LevyraPressScale.Tile,
                role = Role.Button,
                onClickLabel = track.title
            ),
        verticalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        Box(
            modifier = Modifier
                .size(148.dp)
                .clip(artworkShape)
                .background(LevyraPanel)
        ) {
            AsyncImage(
                model = artwork,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(10.dp)
                    .size(38.dp)
                    .background(
                        if (isCurrent) LevyraCyan else LevyraBlack.copy(alpha = 0.78f),
                        if (isCurrent) MaterialShapes.Cookie4Sided.toShape() else CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.PlayArrow,
                    contentDescription = null,
                    tint = if (isCurrent) LevyraBlack else Color.White,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
        LevyraMediaTitle(
            text = track.title, explicit = track.explicit,
            color = LevyraText,
            fontSize = 13.5.sp,
            lineHeight = LevyraTypeRhythm.lineHeight(13.5.sp),
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = track.artist,
            color = LevyraMuted,
            fontSize = 11.5.sp,
            lineHeight = LevyraTypeRhythm.lineHeight(11.5.sp),
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun ExploreGenreArtistCard(
    name: String,
    artworkUrl: String,
    shape: Shape,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .width(116.dp)
            .levyraPressable(
                onClick = onClick,
                pressedScale = LevyraPressScale.Tile,
                role = Role.Button,
                onClickLabel = name
            ),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        AsyncImage(
            model = artworkUrl,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(112.dp)
                .clip(shape)
                .background(LevyraPanel)
        )
        Text(
            text = name,
            color = LevyraText,
            fontSize = 12.5.sp,
            lineHeight = LevyraTypeRhythm.lineHeight(12.5.sp),
            fontWeight = FontWeight.Bold,
            minLines = 2,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun ExploreGenreAlbumCard(
    title: String,
    artist: String,
    artworkUrl: String,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .width(140.dp)
            .levyraPressable(
                onClick = onClick,
                pressedScale = LevyraPressScale.Tile,
                role = Role.Button,
                onClickLabel = title
            ),
        verticalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        AsyncImage(
            model = artworkUrl,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(140.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(LevyraPanel)
        )
        Text(
            text = title,
            color = LevyraText,
            fontSize = 13.sp,
            lineHeight = LevyraTypeRhythm.lineHeight(13.sp),
            fontWeight = FontWeight.Bold,
            minLines = 2,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        run {
            Text(
                text = artist,
                color = LevyraMuted,
                fontSize = 11.5.sp,
                lineHeight = LevyraTypeRhythm.lineHeight(11.5.sp),
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun ExploreCollectionHero(
    title: String,
    subtitle: String?,
    headerColor: Color,
    topInset: Dp,
    artworkUrl: String,
    strings: LevyraStrings,
    onPlayAll: () -> Unit
) {
    Box(
        modifier = Modifier
            .exploreFullBleed(ExploreCollectionGutter)
            .height(topInset + ExploreCollectionHeroHeight)
            .background(Brush.verticalGradient(listOf(headerColor, LevyraBlack)))
    ) {
        if (artworkUrl.isNotBlank()) {
            AsyncImage(
                model = artworkUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.matchParentSize()
            )
        }
        Box(
            modifier = Modifier
                .matchParentSize()
                .background(
                    Brush.verticalGradient(
                        0f to headerColor.copy(alpha = 0.55f),
                        0.35f to headerColor.copy(alpha = 0f),
                        0.35f to LevyraBlack.copy(alpha = 0f),
                        0.68f to LevyraBlack.copy(alpha = 0.62f),
                        1f to LevyraBlack
                    )
                )
        )
        ExploreExpressiveShape(
            shape = MaterialShapes.SoftBurst.toShape(),
            color = lerp(headerColor, Color.White, 0.18f).copy(alpha = 0.42f),
            size = 196.dp,
            rotation = 14f,
            modifier = Modifier.align(Alignment.BottomStart).offset(x = (-58).dp, y = 34.dp)
        )
        ExploreExpressiveShape(
            shape = MaterialShapes.Cookie4Sided.toShape(),
            color = lerp(headerColor, Color.White, 0.30f).copy(alpha = 0.34f),
            size = 54.dp,
            rotation = -10f,
            modifier = Modifier.align(Alignment.BottomEnd).offset(x = (-96).dp, y = (-118).dp)
        )
        ExploreCollectionHeroText(
            title = title,
            subtitle = subtitle,
            strings = strings,
            onPlayAll = onPlayAll,
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(start = ExploreCollectionGutter, end = ExploreCollectionGutter, bottom = 12.dp)
        )
    }
}

@Composable
private fun ExploreCollectionHeroText(
    title: String,
    subtitle: String?,
    strings: LevyraStrings,
    onPlayAll: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = title,
            color = LevyraText,
            fontSize = 40.sp,
            lineHeight = LevyraTypeRhythm.lineHeight(40.sp),
            fontWeight = FontWeight.Black,
            letterSpacing = (-1).sp,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.semantics { heading() }
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                text = subtitle.orEmpty(),
                color = LevyraText.copy(alpha = 0.78f),
                fontSize = 14.sp,
                lineHeight = LevyraTypeRhythm.lineHeight(14.sp),
                fontWeight = FontWeight.SemiBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            ExploreCollectionPlayAllButton(
                strings = strings,
                onPlayAll = onPlayAll,
                size = 56.dp
            )
        }
    }
}

internal fun Modifier.exploreFullBleed(gutter: Dp): Modifier = layout { measurable, constraints ->
    val gutterPx = gutter.roundToPx()
    val width = constraints.maxWidth + gutterPx * 2
    val placeable = measurable.measure(constraints.copy(minWidth = width, maxWidth = width))
    layout(constraints.maxWidth, placeable.height) {
        placeable.place(-gutterPx, 0)
    }
}

@Composable
internal fun exploreSegmentShape(index: Int, count: Int): Shape {
    val outer = ExploreSegmentOuterRadius
    val inner = ExploreSegmentInnerRadius
    val top = if (index == 0) outer else inner
    val bottom = if (index == count - 1) outer else inner
    return remember(top, bottom) {
        RoundedCornerShape(topStart = top, topEnd = top, bottomStart = bottom, bottomEnd = bottom)
    }
}

@Composable
private fun exploreArtistShape(index: Int): Shape {
    val shapes = remember {
        listOf(
            MaterialShapes.Cookie9Sided,
            MaterialShapes.Clover4Leaf,
            MaterialShapes.Cookie12Sided,
            MaterialShapes.Sunny,
            MaterialShapes.Cookie6Sided,
            MaterialShapes.Puffy
        )
    }
    return shapes[index % shapes.size].toShape()
}

private val ExploreSegmentGap = 3.dp
private val ExploreSegmentOuterRadius = 26.dp
private val ExploreSegmentInnerRadius = 6.dp
private val ExploreCollectionGutter = 18.dp
private val ExploreCollectionHeroHeight = 260.dp
private const val ExploreCollectionHeaderShade = 0.32f

@Composable
internal fun ExploreNewReleasesDestinationScreen(
    releases: List<AlbumHit>,
    isLoading: Boolean,
    strings: LevyraStrings,
    backEnabled: Boolean,
    onBack: () -> Unit,
    onOpenRelease: (AlbumHit) -> Unit,
    bottomInset: Dp = ExploreDestinationBottomInset
) {
    BackHandler(enabled = backEnabled, onBack = onBack)
    if (com.luc4n3x.levyra.ui.theme.LevyraIsTorque) {
        TorqueNewReleasesDestination(releases, isLoading, strings, bottomInset, onBack, onOpenRelease)
        return
    }
    if (com.luc4n3x.levyra.ui.theme.LevyraIsAtelier) {
        AtelierNewReleasesDestination(releases, isLoading, strings, bottomInset, onBack, onOpenRelease)
        return
    }
    val releaseLook = rememberReleaseLook()
    if (releaseLook != null) {
        SkinNewReleasesDestination(releaseLook, releases, isLoading, strings, bottomInset, onBack, onOpenRelease)
        return
    }
    ExploreDestinationSurface(
        title = strings.exploreNewReleases,
        subtitle = null,
        strings = strings,
        onBack = onBack,
        bottomInset = bottomInset
    ) { contentPadding ->
        when {
            isLoading && releases.isEmpty() -> Box(
                modifier = Modifier.fillMaxSize().padding(contentPadding),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(color = LevyraCyan, strokeWidth = 3.dp)
            }
            releases.isEmpty() -> Box(
                modifier = Modifier.fillMaxSize().padding(contentPadding).padding(horizontal = 28.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = strings.exploreEmpty,
                    color = LevyraMuted,
                    fontSize = 15.sp,
                    lineHeight = 21.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
            else -> LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = 18.dp,
                    end = 18.dp,
                    top = contentPadding.calculateTopPadding() + 10.dp,
                    bottom = contentPadding.calculateBottomPadding()
                ),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(
                    items = releases,
                    key = { release -> "ytm-release-${release.browseId.ifBlank { release.title + release.artist }}" },
                    contentType = { "ExploreDestinationScreens-releases" }
                ) { release ->
                    ExploreDestinationReleaseRow(
                        release = release,
                        onClick = { onOpenRelease(release) }
                    )
                }
            }
        }
    }
}

@Composable
private fun ExploreDestinationReleaseRow(
    release: AlbumHit,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(12.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 78.dp)
            .clip(shape)
            .background(LevyraPanel.copy(alpha = 0.72f))
            .border(BorderStroke(1.dp, Color.White.copy(alpha = 0.08f)), shape)
            .clickable(onClick = onClick)
            .padding(8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        AsyncImage(
            model = release.thumbnailUrl,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.size(62.dp).clip(RoundedCornerShape(9.dp))
        )
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = release.title,
                color = LevyraText,
                fontSize = 15.sp,
                lineHeight = LevyraTypeRhythm.lineHeight(15.sp),
                fontWeight = FontWeight.Bold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = listOf(release.artist, release.year)
                    .filter(String::isNotBlank)
                    .joinToString(" • "),
                color = LevyraMuted,
                fontSize = 12.5.sp,
                lineHeight = LevyraTypeRhythm.lineHeight(12.5.sp),
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Icon(
            imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
            contentDescription = null,
            tint = LevyraText,
            modifier = Modifier.size(20.dp)
        )
    }
}

@Suppress("ComplexMethod", "CognitiveComplexMethod")
@Composable
internal fun ExploreMoodsDestinationScreen(
    zones: List<ExploreZone>,
    categories: List<ExploreCategory>,
    categoryArtwork: Map<String, String>,
    isLoading: Boolean,
    strings: LevyraStrings,
    backEnabled: Boolean,
    onBack: () -> Unit,
    onOpenZone: (ExploreZone) -> Unit,
    onOpenCategory: (ExploreCategory) -> Unit,
    onRequestCategoryArtwork: (String, Boolean) -> Unit,
    bottomInset: Dp = ExploreDestinationBottomInset
) {
    BackHandler(enabled = backEnabled, onBack = onBack)
    val browseCategories = rememberCategoriesWithDecades(categories, strings.code)
    val sections = remember(browseCategories) { buildExploreCategorySections(browseCategories) }
    if (com.luc4n3x.levyra.ui.theme.LevyraIsYouTubeMusic) {
        YouTubeMusicMoodsPage(sections, destinationCuratedExploreZones(zones), isLoading, strings, bottomInset, onBack, onOpenCategory, onOpenZone)
        return
    }
    val fallbackGenres = remember(zones) {
        destinationCuratedExploreZones(zones)
    }
    val listState = rememberLazyListState()
    val heroScrolledAway by remember(listState) {
        derivedStateOf { listState.firstVisibleItemIndex > 0 }
    }

    ExploreDestinationSurface(
        title = strings.exploreMoods,
        subtitle = strings.exploreSubtitle,
        strings = strings,
        onBack = onBack,
        headerColor = LevyraBlack,
        titleVisible = heroScrolledAway,
        bottomInset = bottomInset
    ) { contentPadding ->
        ExploreMoodsList(
            contentPadding = contentPadding,
            listState = listState,
            sections = sections,
            fallbackGenres = fallbackGenres,
            categoryArtwork = categoryArtwork,
            isLoading = isLoading,
            strings = strings,
            onOpenZone = onOpenZone,
            onOpenCategory = onOpenCategory,
            onRequestCategoryArtwork = onRequestCategoryArtwork
        )
    }
}

internal fun destinationCuratedExploreZones(zones: List<ExploreZone>): List<ExploreZone> =
    zones.distinctBy { zone -> zone.id }

@Composable
private fun ExploreMoodsList(
    contentPadding: PaddingValues,
    listState: LazyListState,
    sections: List<ExploreCategorySection>,
    fallbackGenres: List<ExploreZone>,
    categoryArtwork: Map<String, String>,
    isLoading: Boolean,
    strings: LevyraStrings,
    onOpenZone: (ExploreZone) -> Unit,
    onOpenCategory: (ExploreCategory) -> Unit,
    onRequestCategoryArtwork: (String, Boolean) -> Unit
) {
    val bridgeZone = remember(sections, fallbackGenres) {
        exploreCuratedBridgeZone(sections, fallbackGenres)
    }
    val remainingFallbackGenres = remember(fallbackGenres, bridgeZone) {
        if (bridgeZone == null) fallbackGenres else fallbackGenres.drop(1)
    }

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = contentPadding.calculateTopPadding(),
            bottom = contentPadding.calculateBottomPadding()
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "moods-and-genres-hero") {
            ExploreMoodsHero(title = strings.exploreMoods, subtitle = strings.exploreSubtitle)
        }
        exploreMoodLoadingItems(isLoading, sections, strings)
        exploreProviderCategoryItems(
            sections = sections,
            categoryArtwork = categoryArtwork,
            strings = strings,
            bridgeZone = bridgeZone,
            onOpenZone = onOpenZone,
            onOpenCategory = onOpenCategory,
            onRequestCategoryArtwork = onRequestCategoryArtwork
        )
        exploreFallbackGenreItems(
            fallbackGenres = remainingFallbackGenres,
            onOpenZone = onOpenZone
        )
        exploreMoodEmptyItem(
            isLoading = isLoading,
            sections = sections,
            fallbackGenres = fallbackGenres,
            strings = strings
        )
    }
}

@Composable
private fun ExploreMoodsHero(title: String, subtitle: String) {
    val colors = MaterialTheme.colorScheme
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(ExploreMoodsHeroHeight)
    ) {
        ExploreExpressiveShape(
            shape = MaterialShapes.Sunny.toShape(),
            color = colors.primaryContainer.copy(alpha = 0.62f),
            size = 112.dp,
            rotation = 18f,
            modifier = Modifier.align(Alignment.TopEnd).offset(x = 26.dp, y = (-8).dp)
        )
        ExploreExpressiveShape(
            shape = MaterialShapes.Cookie9Sided.toShape(),
            color = colors.tertiaryContainer.copy(alpha = 0.78f),
            size = 54.dp,
            rotation = -12f,
            modifier = Modifier.align(Alignment.TopEnd).offset(x = (-104).dp, y = 10.dp)
        )
        ExploreExpressiveShape(
            shape = MaterialShapes.Clover4Leaf.toShape(),
            color = colors.secondaryContainer.copy(alpha = 0.86f),
            size = 34.dp,
            rotation = 24f,
            modifier = Modifier.align(Alignment.TopEnd).offset(x = (-14).dp, y = 96.dp)
        )
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .padding(bottom = 10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = title,
                color = colors.onBackground,
                style = MaterialTheme.typography.displaySmall,
                fontWeight = FontWeight.Black,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .fillMaxWidth(0.82f)
                    .semantics { heading() }
            )
            Text(
                text = subtitle,
                color = colors.onSurfaceVariant,
                style = MaterialTheme.typography.bodyLarge,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun ExploreExpressiveShape(
    shape: Shape,
    color: Color,
    size: Dp,
    rotation: Float,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .size(size)
            .rotate(rotation)
            .background(color, shape)
            .clearAndSetSemantics { }
    )
}

private fun LazyListScope.exploreMoodLoadingItems(
    isLoading: Boolean,
    sections: List<ExploreCategorySection>,
    strings: LevyraStrings
) {
    if (!isLoading || sections.isNotEmpty()) return
    item(key = "provider-moods-loading-title") {
        ExploreCategorySectionHeader(strings.exploreMoodSection)
    }
    items(
        count = 2,
        key = { index -> "provider-mood-loading-row-$index" },
        contentType = { "ExploreDestinationScreens-count" }
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().height(108.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            ExploreDiscoveryCategoryPlaceholder(Modifier.weight(1f).fillMaxHeight())
            ExploreDiscoveryCategoryPlaceholder(Modifier.weight(1f).fillMaxHeight())
        }
    }
}

internal fun exploreCuratedBridgeZone(
    sections: List<ExploreCategorySection>,
    fallbackGenres: List<ExploreZone>
): ExploreZone? = fallbackGenres.firstOrNull()?.takeIf {
    sections.lastOrNull()?.categories?.size?.rem(2) == 1
}

private fun LazyListScope.exploreProviderCategoryItems(
    sections: List<ExploreCategorySection>,
    categoryArtwork: Map<String, String>,
    strings: LevyraStrings,
    bridgeZone: ExploreZone?,
    onOpenZone: (ExploreZone) -> Unit,
    onOpenCategory: (ExploreCategory) -> Unit,
    onRequestCategoryArtwork: (String, Boolean) -> Unit
) {
    sections.forEachIndexed { index, section ->
        exploreProviderCategorySection(
            section = section,
            categoryArtwork = categoryArtwork,
            strings = strings,
            trailingZone = bridgeZone.takeIf { index == sections.lastIndex },
            onOpenZone = onOpenZone,
            onOpenCategory = onOpenCategory,
            onRequestCategoryArtwork = onRequestCategoryArtwork
        )
    }
}

private fun LazyListScope.exploreProviderCategorySection(
    section: ExploreCategorySection,
    categoryArtwork: Map<String, String>,
    strings: LevyraStrings,
    trailingZone: ExploreZone?,
    onOpenZone: (ExploreZone) -> Unit,
    onOpenCategory: (ExploreCategory) -> Unit,
    onRequestCategoryArtwork: (String, Boolean) -> Unit
) {
    val title = exploreProviderSectionTitle(section, strings)
    val prominent = section.presentation == ExploreCategoryPresentation.Atmospheric
    item(key = "${section.key}-header") {
        ExploreCategorySectionHeader(title)
    }
    val pairs = section.categories.chunked(2)
    items(
        count = pairs.size,
        key = { index -> "${section.key}-pair-$index" },
        contentType = { "ExploreDestinationScreens-count" }
    ) { index ->
        val pair = pairs[index]
        ExploreProviderCategoryRow(
            pair = pair,
            prominent = prominent,
            categoryArtwork = categoryArtwork,
            trailingZone = trailingZone.takeIf { index == pairs.lastIndex && pair.size == 1 },
            onOpenZone = onOpenZone,
            onOpenCategory = onOpenCategory,
            onRequestCategoryArtwork = onRequestCategoryArtwork
        )
    }
}

private fun exploreProviderSectionTitle(
    section: ExploreCategorySection,
    strings: LevyraStrings
): String = section.providerTitle.ifBlank {
    when (section.presentation) {
        ExploreCategoryPresentation.Atmospheric -> strings.exploreMoodSection
        ExploreCategoryPresentation.Structured -> strings.genres
        ExploreCategoryPresentation.Mixed -> strings.exploreMoods
    }
}

@Composable
private fun ExploreProviderCategoryRow(
    pair: List<ExploreCategory>,
    prominent: Boolean,
    categoryArtwork: Map<String, String>,
    trailingZone: ExploreZone?,
    onOpenZone: (ExploreZone) -> Unit,
    onOpenCategory: (ExploreCategory) -> Unit,
    onRequestCategoryArtwork: (String, Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(if (prominent) 112.dp else 102.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        pair.forEach { category ->
            LaunchedEffect(category.params) {
                onRequestCategoryArtwork(category.params, prominent)
            }
            ExploreDiscoveryCategoryCard(
                title = category.title,
                identity = category.params,
                artworkUrl = categoryArtwork[category.params].orEmpty(),
                prominent = prominent,
                modifier = Modifier.weight(1f).fillMaxHeight(),
                onClick = { onOpenCategory(category) }
            )
        }
        if (pair.size == 1) {
            if (trailingZone != null) {
                val artworkUrl = rememberExploreMoodArtworkUrl(trailingZone)
                ExploreDiscoveryCategoryCard(
                    title = trailingZone.label,
                    identity = trailingZone.id,
                    artworkUrl = artworkUrl,
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                    onClick = { onOpenZone(trailingZone) }
                )
            } else {
                ExploreDiscoveryCategoryPlaceholder(
                    modifier = Modifier.weight(1f).fillMaxHeight()
                )
            }
        }
    }
}

private fun LazyListScope.exploreFallbackGenreItems(
    fallbackGenres: List<ExploreZone>,
    onOpenZone: (ExploreZone) -> Unit
) {
    if (fallbackGenres.isEmpty()) return
    items(
        items = fallbackGenres.chunked(2),
        key = { pair -> "editorial-genres-${pair.joinToString("|") { it.id }}" },
        contentType = { "ExploreDestinationScreens-chunked" }
    ) { pair ->
        ExploreFallbackGenreRow(pair = pair, onOpenZone = onOpenZone)
    }
}

@Composable
private fun ExploreFallbackGenreRow(
    pair: List<ExploreZone>,
    onOpenZone: (ExploreZone) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth().height(102.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        pair.forEach { zone ->
            val artworkUrl = rememberExploreMoodArtworkUrl(zone)
            ExploreDiscoveryCategoryCard(
                title = zone.label,
                identity = zone.id,
                artworkUrl = artworkUrl,
                modifier = Modifier.weight(1f).fillMaxHeight(),
                onClick = { onOpenZone(zone) }
            )
        }
        if (pair.size == 1) Spacer(modifier = Modifier.weight(1f))
    }
}

private fun LazyListScope.exploreMoodEmptyItem(
    isLoading: Boolean,
    sections: List<ExploreCategorySection>,
    fallbackGenres: List<ExploreZone>,
    strings: LevyraStrings
) {
    if (isLoading || sections.isNotEmpty() || fallbackGenres.isNotEmpty()) return
    item(key = "moods-and-genres-empty") {
        Text(
            text = strings.exploreEmpty,
            color = LevyraMuted,
            fontSize = 15.sp,
            lineHeight = 21.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 42.dp),
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun ExploreCategorySectionHeader(title: String) {
    LevyraSectionHeader(title = title)
}

private data class ExploreCategoryCardMetrics(
    val artworkSize: androidx.compose.ui.unit.Dp,
    val emojiSize: androidx.compose.ui.unit.TextUnit,
    val placeholderSize: androidx.compose.ui.unit.Dp,
    val titleSize: androidx.compose.ui.unit.TextUnit,
    val titleWidthFraction: Float
)

private fun exploreCategoryCardMetrics(prominent: Boolean): ExploreCategoryCardMetrics =
    if (prominent) {
        ExploreCategoryCardMetrics(
            artworkSize = 86.dp,
            emojiSize = 30.sp,
            placeholderSize = 38.dp,
            titleSize = 17.sp,
            titleWidthFraction = 0.74f
        )
    } else {
        ExploreCategoryCardMetrics(
            artworkSize = 78.dp,
            emojiSize = 26.sp,
            placeholderSize = 34.dp,
            titleSize = 16.sp,
            titleWidthFraction = 0.76f
        )
    }

@Composable
internal fun ExploreDiscoveryCategoryCard(
    title: String,
    identity: String,
    artworkUrl: String = "",
    modifier: Modifier = Modifier,
    prominent: Boolean = false,
    emoji: String = "",
    accentColors: Pair<Color, Color>? = null,
    onLongClick: (() -> Unit)? = null,
    onClick: () -> Unit
) {
    if (com.luc4n3x.levyra.ui.theme.LevyraIsYouTubeMusic) {
        YouTubeMusicMoodTile(title, (accentColors ?: exploreCategoryPalette(identity)).first, onClick, modifier, onLongClick)
        return
    }
    if (com.luc4n3x.levyra.ui.theme.LevyraIsAppleMusic) {
        AppleMusicCategoryTile(
            label = title, portrait = artworkUrl, active = false, onClick = onClick, onLongClick = onLongClick,
            longClickLabel = title, onPortraitError = {}, modifier = modifier, tint = accentColors?.first
        )
        return
    }
    if (com.luc4n3x.levyra.ui.theme.LevyraIsPrism) {
        SkinCategoryCard(title, artworkUrl, modifier, onLongClick, onClick)
        return
    }
    val (accentStart, accentEnd) = accentColors ?: exploreCategoryPalette(identity)
    val shape = RoundedCornerShape(if (com.luc4n3x.levyra.ui.theme.LevyraIsDefaultSkin) 24.dp else 16.dp)
    val metrics = exploreCategoryCardMetrics(prominent)
    val longTitle = title.length >= 14
    val titleSize = if (longTitle) metrics.titleSize * 0.92f else metrics.titleSize
    Box(
        modifier = modifier
            .shadow(
                elevation = 4.dp,
                shape = shape,
                clip = false,
                ambientColor = accentStart.copy(alpha = 0.20f),
                spotColor = accentEnd.copy(alpha = 0.25f)
            )
            .clip(shape)
            .background(
                Brush.linearGradient(
                    listOf(
                        accentStart,
                        accentEnd,
                        accentEnd.copy(alpha = 0.88f)
                    )
                )
            )
            .border(BorderStroke(1.dp, Color.White.copy(alpha = 0.12f)), shape)
            .semantics { role = Role.Button }
            .levyraPressable(
                onClick = onClick,
                onLongClick = onLongClick,
                pressedScale = LevyraPressScale.Tile,
                role = Role.Button,
                onClickLabel = title
            )
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.horizontalGradient(
                        listOf(
                            LevyraBlack.copy(alpha = 0.18f),
                            LevyraBlack.copy(alpha = 0.02f),
                            LevyraBlack.copy(alpha = 0.10f)
                        )
                    )
                )
        )
        ExploreDiscoveryCategoryArtwork(
            artworkUrl = artworkUrl,
            emoji = emoji,
            metrics = metrics
        )
        Text(
            text = title,
            color = Color.White,
            fontSize = titleSize,
            lineHeight = LevyraTypeRhythm.lineHeight(titleSize),
            fontWeight = FontWeight.Black,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            style = TextStyle(
                shadow = Shadow(color = LevyraBlack.copy(alpha = 0.42f), offset = Offset(0f, 2f), blurRadius = 8f)
            ),
            modifier = Modifier
                .align(Alignment.TopStart)
                .fillMaxWidth(metrics.titleWidthFraction)
                .padding(start = 14.dp, top = 13.dp, end = 4.dp)
        )
    }
}

@Composable
private fun BoxScope.ExploreDiscoveryCategoryArtwork(
    artworkUrl: String,
    emoji: String,
    metrics: ExploreCategoryCardMetrics
) {
    val artworkModifier = Modifier
        .align(Alignment.BottomEnd)
        .offset(x = 14.dp, y = 12.dp)
        .size(metrics.artworkSize)
        .rotate(13f)
        .clip(RoundedCornerShape(9.dp))
    var artworkFailed by remember(artworkUrl) { mutableStateOf(false) }
    if (artworkUrl.isNotBlank() && !artworkFailed) {
        AsyncImage(
            model = artworkUrl,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            onError = { artworkFailed = true },
            modifier = artworkModifier
        )
        return
    }
    Box(
        modifier = artworkModifier.background(Color.White.copy(alpha = 0.12f)),
        contentAlignment = Alignment.Center
    ) {
        ExploreDiscoveryCategoryArtworkFallback(emoji, metrics)
    }
}

@Composable
private fun ExploreDiscoveryCategoryArtworkFallback(
    emoji: String,
    metrics: ExploreCategoryCardMetrics
) {
    if (emoji.isNotBlank()) {
        Text(
            text = emoji,
            fontSize = metrics.emojiSize,
            maxLines = 1
        )
        return
    }
    Box(
        modifier = Modifier
            .size(metrics.placeholderSize)
            .background(Color.White.copy(alpha = 0.12f), CircleShape)
    )
}

@Composable
private fun ExploreDiscoveryCategoryPlaceholder(modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(14.dp)
    Box(
        modifier = modifier
            .clip(shape)
            .background(
                Brush.linearGradient(
                    listOf(
                        LevyraPanelSoft,
                        LevyraPanel,
                        LevyraPanel.copy(alpha = 0.92f)
                    )
                )
            )
            .border(BorderStroke(1.dp, Color.White.copy(alpha = 0.06f)), shape)
    ) {
        Box(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .offset(x = 14.dp, y = 12.dp)
                .size(78.dp)
                .rotate(13f)
                .clip(RoundedCornerShape(9.dp))
                .background(Color.White.copy(alpha = 0.06f))
        )
    }
}

@Composable
internal fun exploreCategoryPalette(identity: String): Pair<Color, Color> =
    ExploreCategoryPalettes[exploreCategoryPaletteIndex(identity)]

internal fun exploreCategoryPaletteIndex(identity: String): Int = (identity.hashCode() and Int.MAX_VALUE) % ExploreCategoryPalettes.size

internal val ExploreCategoryPalettes: List<Pair<Color, Color>> by lazy {
    listOf(
        Color(0xFF7C3AED) to Color(0xFF4C1D95),
        Color(0xFFD81B60) to Color(0xFF7A1538),
        Color(0xFF0F8A78) to Color(0xFF075E54),
        Color(0xFF246BCE) to Color(0xFF173F7A),
        Color(0xFFB96A16) to Color(0xFF70400F),
        Color(0xFF238636) to Color(0xFF145325),
        Color(0xFFB335B5) to Color(0xFF64236C),
        Color(0xFFD9571C) to Color(0xFF7B3215)
    )
}

@Composable
internal fun ExploreDestinationSurface(
    title: String,
    subtitle: String?,
    strings: LevyraStrings,
    onBack: () -> Unit,
    headerColor: Color = LevyraBlack,
    titleVisible: Boolean = true,
    trailing: (@Composable () -> Unit)? = null,
    bottomInset: Dp = ExploreDestinationBottomInset,
    content: @Composable (PaddingValues) -> Unit
) {
    val titleAlpha by animateFloatAsState(
        targetValue = if (titleVisible) 1f else 0f,
        label = "explore-destination-title"
    )
    val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(LevyraBlack)
            .zIndex(24f)
    ) {
        content(PaddingValues(top = statusBarTop + ExploreDestinationHeaderHeight, bottom = bottomInset))
        Row(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .zIndex(1f)
                .background(headerColor.copy(alpha = headerColor.alpha * titleAlpha))
                .statusBarsPadding()
                .padding(horizontal = 12.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            LevyraBackButton(onClick = onBack, contentDescription = strings.back)
            Column(
                modifier = Modifier
                    .weight(1f)
                    .graphicsLayer { alpha = titleAlpha }
                    .then(if (titleVisible) Modifier else Modifier.clearAndSetSemantics { })
            ) {
                Text(
                    text = title,
                    color = LevyraText,
                    fontSize = 21.sp,
                    lineHeight = LevyraTypeRhythm.lineHeight(21.sp),
                    fontWeight = FontWeight.Black,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                subtitle?.takeIf(String::isNotBlank)?.let { detail ->
                    Text(
                        text = detail,
                        color = LevyraMuted,
                        fontSize = 12.5.sp,
                        lineHeight = LevyraTypeRhythm.lineHeight(12.5.sp),
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            trailing?.invoke()
        }
    }
}

@Composable
private fun ExploreDestinationTrackRow(
    track: Track,
    isCurrent: Boolean,
    isPlaying: Boolean,
    onClick: () -> Unit,
    shape: Shape = RoundedCornerShape(12.dp)
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 72.dp)
            .clip(shape)
            .background(if (isCurrent) LevyraCyan.copy(alpha = 0.16f) else LevyraPanel.copy(alpha = 0.78f))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        AsyncImage(
            model = track.thumbnailUrl.ifBlank { track.largeThumbnailUrl },
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(56.dp)
                .clip(if (isCurrent) MaterialShapes.Cookie9Sided.toShape() else RoundedCornerShape(14.dp))
        )
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            LevyraMediaTitle(
                text = track.title, explicit = track.explicit,
                color = LevyraText,
                fontSize = 14.5.sp,
                lineHeight = LevyraTypeRhythm.lineHeight(14.5.sp),
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = track.artist,
                color = LevyraMuted,
                fontSize = 12.5.sp,
                lineHeight = LevyraTypeRhythm.lineHeight(12.5.sp),
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Box(
            modifier = Modifier.size(40.dp).background(
                if (isCurrent) LevyraCyan else Color.White.copy(alpha = 0.08f),
                if (isCurrent) MaterialShapes.Cookie4Sided.toShape() else CircleShape
            ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.PlayArrow,
                contentDescription = null,
                tint = if (isCurrent) LevyraBlack else LevyraText,
                modifier = Modifier.size(if (isPlaying) 20.dp else 21.dp)
            )
        }
    }
}

private val ExploreDefaultDiscoverySkin = GenreDiscoverySkin(
    keyPrefix = "explore",
    rowModifier = Modifier.exploreFullBleed(ExploreCollectionGutter),
    rowPadding = PaddingValues(horizontal = ExploreCollectionGutter),
    itemGap = 12.dp,
    header = { title -> ExploreGenreSectionHeader(title) },
    cover = { tile -> ExploreGenreAlbumCard(tile.title, tile.subtitle, tile.artworkUrl, tile.onClick) },
    wide = { tile ->
        GenreDiscoveryCoverCard(
            tile, 264.dp, RoundedCornerShape(28.dp), LevyraPanel, LevyraText, LevyraMuted, aspectRatio = 16f / 9f
        )
    },
    artist = { tile -> ExploreGenreArtistCard(tile.title, tile.artworkUrl, exploreArtistShape(tile.index), tile.onClick) },
    about = { text, copy ->
        GenreDiscoveryAboutText(
            text, copy, LevyraText, LevyraMuted, LevyraCyan,
            Modifier.clip(RoundedCornerShape(28.dp)).background(LevyraPanel).padding(horizontal = 18.dp, vertical = 16.dp)
        )
    },
    credit = { text -> GenreDiscoveryCredit(text, LevyraMuted, Modifier.padding(start = 4.dp, top = 10.dp, end = 4.dp)) },
    carouselDepth = true
)
