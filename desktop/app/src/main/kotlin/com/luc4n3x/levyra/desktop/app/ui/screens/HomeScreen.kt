package com.luc4n3x.levyra.desktop.app.ui.screens

import androidx.compose.animation.togetherWith
import androidx.compose.ui.graphics.luminance
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import coil3.compose.AsyncImage
import com.luc4n3x.levyra.desktop.app.state.DiscoverUiState
import com.luc4n3x.levyra.desktop.app.state.SoundtrackUiState
import com.luc4n3x.levyra.desktop.app.state.soundtrackPrimaryArtist
import com.luc4n3x.levyra.desktop.app.ui.components.CookieShape
import com.luc4n3x.levyra.desktop.app.ui.components.levyraMarquee
import com.luc4n3x.levyra.desktop.app.ui.components.SunnyShape
import com.luc4n3x.levyra.desktop.app.ui.components.CollectionCard
import com.luc4n3x.levyra.desktop.app.ui.components.Artwork
import com.luc4n3x.levyra.desktop.app.ui.components.collectIsHoveredOrFocusedAsState
import com.luc4n3x.levyra.desktop.app.ui.components.hoverLift
import com.luc4n3x.levyra.desktop.app.ui.components.animateHoverLift
import com.luc4n3x.levyra.desktop.app.ui.components.ExpressiveSectionHeader
import com.luc4n3x.levyra.desktop.app.ui.components.ScrollableColumn
import com.luc4n3x.levyra.desktop.app.ui.components.SectionPlayButton
import com.luc4n3x.levyra.desktop.app.ui.components.SectionShowAll
import com.luc4n3x.levyra.desktop.app.ui.components.SectionTints
import com.luc4n3x.levyra.desktop.app.ui.components.ShelfRow
import com.luc4n3x.levyra.desktop.app.ui.components.TrackActions
import com.luc4n3x.levyra.desktop.app.ui.components.TrackRow
import com.luc4n3x.levyra.desktop.app.ui.components.horizontalShelfBleed
import com.luc4n3x.levyra.desktop.app.ui.components.levyraLogoPainter
import androidx.compose.foundation.lazy.LazyListScope
import com.luc4n3x.levyra.ui.i18n.HomeSectionSubtitles
import com.luc4n3x.levyra.desktop.app.ui.components.rememberArtworkRequest
import com.luc4n3x.levyra.desktop.app.state.DailyPick
import com.luc4n3x.levyra.desktop.app.ui.i18n.LocalStrings
import com.luc4n3x.levyra.desktop.app.ui.icons.LevyraIcons
import com.luc4n3x.levyra.desktop.app.ui.theme.ArtworkPalette
import com.luc4n3x.levyra.desktop.app.ui.theme.LevyraBrand
import com.luc4n3x.levyra.desktop.core.catalog.artistCreditMatches
import com.luc4n3x.levyra.desktop.core.model.Track
import com.luc4n3x.levyra.desktop.core.storage.LibraryData
import com.luc4n3x.levyra.ui.i18n.LevyraMonoHomeStrings
import com.luc4n3x.levyra.ui.i18n.LevyraYouTubeMusicSkinStrings
import com.luc4n3x.levyra.ui.i18n.discoveryCopy
import com.luc4n3x.levyra.ui.i18n.exploreLocalizationEntries
import com.luc4n3x.levyra.ui.i18n.genreChartCopy
import com.luc4n3x.levyra.ui.i18n.homeSectionSubtitles
import com.luc4n3x.levyra.ui.i18n.homeTrendingVideoShelfTitle
import java.time.LocalDate
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.random.Random
import kotlinx.coroutines.delay
import com.luc4n3x.levyra.ui.i18n.speedDialCopy
import com.luc4n3x.levyra.ui.i18n.LevyraStrings as SharedStrings

@Composable
fun HomeScreen(
    library: LibraryData,
    discover: DiscoverUiState,
    soundtrack: SoundtrackUiState,
    artistPortraits: Map<String, String>,
    artistListeners: Map<String, Long>,
    onRequestListeners: (List<String>) -> Unit,
    feed: com.luc4n3x.levyra.desktop.app.state.HomeFeedState,
    currentTrack: Track?,
    isPlaying: Boolean,
    displayName: String,
    actions: TrackActions,
    onTogglePlayback: () -> Unit,
    onRequestPortraits: (List<String>) -> Unit,
    onOpenArtist: (String) -> Unit,
    onOpenDiscover: () -> Unit,
    onOpenMoods: () -> Unit,
    onOpenCuratedAll: () -> Unit,
    onOpenPodcast: () -> Unit,
    onOpenNewReleases: () -> Unit,
    discoveryDeck: com.luc4n3x.levyra.desktop.app.state.DiscoveryDeckState,
    onOpenForYou: () -> Unit,
    onOpenCollection: (com.luc4n3x.levyra.desktop.core.model.CollectionRef) -> Unit,
    onOpenTracks: (com.luc4n3x.levyra.desktop.core.model.CollectionRef, List<Track>) -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalStrings.current
    val code = strings.languageCode
    val shared = remember(code) { SharedStrings.forCode(code) }
    val subtitles = remember(code) { homeSectionSubtitles(code) }

    val historyTracks = remember(library.history) {
        library.history.sortedByDescending { it.playedAt }.map { it.track }.distinctBy(::trackIdentity)
    }
    val excluded = library.excludedArtists.values
    val suggestedTracks = remember(discover.tracks, library.excludedArtists) {
        discover.tracks.filterNot { track -> excluded.any { artistCreditMatches(track.artist, it) } }
    }
    val knownIds = remember(library.history, library.favorites) {
        (library.history.map { it.track.id } + library.favorites.map { it.id }).toHashSet()
    }
    val orbitTracks = remember(currentTrack, historyTracks, library.favorites, suggestedTracks) {
        (listOfNotNull(currentTrack) + historyTracks + library.favorites + suggestedTracks)
            .filter { it.title.isNotBlank() && it.artist.isNotBlank() }
            .distinctBy(::trackIdentity)
            .take(ORBIT_LIMIT)
    }
    val quickPicks = remember(library.favorites, historyTracks, suggestedTracks, orbitTracks) {
        (orbitTracks + library.favorites + historyTracks + suggestedTracks.take(20)).distinctBy(::trackIdentity).take(QUICK_PICKS_LIMIT)
    }
    val dailyFallback = remember(discover.genres, knownIds, library.excludedArtists) {
        discover.genres.flatMap { it.tracks }
            .filterNot { track -> track.id in knownIds || excluded.any { artistCreditMatches(track.artist, it) } }
            .distinctBy(::trackIdentity)
            .shuffled(Random(LocalDate.now().toEpochDay()))
            .take(DAILY_LIMIT)
    }
    val dailyPicks = remember(feed.daily, dailyFallback, library.excludedArtists) {
        feed.daily.filterNot { pick -> excluded.any { artistCreditMatches(pick.track.artist, it) || artistCreditMatches(pick.seed.artist, it) } }.ifEmpty { dailyFallback.map { DailyPick(it, it) } }
    }
    val dailyTracks = remember(dailyPicks) { dailyPicks.map { it.track } }
    val trendingArtists = remember(suggestedTracks) {
        suggestedTracks.map { soundtrackPrimaryArtist(it.artist) }
            .filter(String::isNotBlank)
            .distinctBy { it.lowercase() }
            .take(ARTIST_LIMIT)
    }
    LaunchedEffect(trendingArtists) {
        if (trendingArtists.isNotEmpty()) {
            onRequestPortraits(trendingArtists)
            onRequestListeners(trendingArtists)
        }
    }

    ScrollableColumn(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(start = Gutter, end = Gutter, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(28.dp)
    ) {
        item(key = "soundtrack") {
            HomeSoundtrack(
                soundtrack, quickPicks, library.excludedArtists, currentTrack, isPlaying, displayName,
                actions, onTogglePlayback, onOpenMoods, onOpenPodcast
            )
        }

        if (library.pinnedArtists.isNotEmpty()) {
            item(key = "home-pinned-artists") {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    ExpressiveSectionHeader(LevyraIcons.Disc, SectionTints.Lavender, shared.speedDialCopy().title)
                    ShelfRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        items(library.pinnedArtists, key = { it.id }) { artist ->
                            CollectionCard(artist, onClick = { onOpenCollection(artist) }, modifier = Modifier.width(152.dp))
                        }
                    }
                }
            }
        }

        if (orbitTracks.isNotEmpty()) {
            item(key = "orbit") {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    ExpressiveSectionHeader(LevyraIcons.Disc, SectionTints.Lavender, shared.personalOrbitTitle, subtitles.orbit)
                    OrbitGrid(orbitTracks, onPlay = { index -> actions.onPlay(orbitTracks, index) })
                }
            }
        }

        item(key = "discovery") {
            val copy = remember(code) { discoveryCopy(code) }
            val music = remember(code) { com.luc4n3x.levyra.ui.i18n.smartMusicCopy(code) }
            DiscoveryCard(
                copy = copy,
                music = music,
                cards = discoveryDeck.teaser,
                loading = discoveryDeck.status == com.luc4n3x.levyra.desktop.app.state.DiscoveryFeedStatus.Loading ||
                    discoveryDeck.status == com.luc4n3x.levyra.desktop.app.state.DiscoveryFeedStatus.Idle,
                onStart = onOpenForYou
            )
        }

        if (feed.curatedShelves.isEmpty()) {
            item(key = "curated-empty-shelf") {
                val copy = remember(code) { LevyraMonoHomeStrings.forCode(code) }
                ExpressiveSectionHeader(
                    LevyraIcons.Playlist,
                    SectionTints.Lavender,
                    copy.mixedForYou,
                    copy.rotationOverline
                ) { SectionShowAll(shared.showAll, onOpenCuratedAll) }
            }
        }
        feed.curatedShelves.forEachIndexed { index, shelf ->
            item(key = "curated-$index-${shelf.title}") {
                val copy = remember(code) { LevyraMonoHomeStrings.forCode(code) }
                val curatedTitle = if (index == 0) copy.mixedForYou else shelf.title
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    ExpressiveSectionHeader(
                        LevyraIcons.Playlist,
                        SectionTints.Lavender,
                        curatedTitle,
                        if (index == 0) copy.rotationOverline else shelf.subtitle.ifBlank { subtitles.curatedPlaylists }
                    ) { if (index == 0) SectionShowAll(shared.showAll, onOpenCuratedAll) }
                    BoxWithConstraints(Modifier.fillMaxWidth()) {
                        val gap = 14.dp
                        val cardWidth = ((maxWidth - gap * 6) / 7).coerceIn(136.dp, CuratedSize)
                        ShelfRow(
                            modifier = Modifier.horizontalShelfBleed(Gutter),
                            contentPadding = PaddingValues(horizontal = Gutter),
                            horizontalArrangement = Arrangement.spacedBy(gap)
                        ) {
                            items(shelf.playlists, key = { "curated-${it.id}" }) { playlist ->
                                CuratedCard(playlist.title, playlist.subtitle, playlist.artworkUrl, Modifier.width(cardWidth)) {
                                    onOpenCollection(playlist.toCollectionRef())
                                }
                            }
                        }
                    }
                }
            }
        }

        dailyDiscovery(dailyPicks, dailyTracks, subtitles.dailyDiscover, actions)

        if (quickPicks.isNotEmpty()) {
            item(key = "quick") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    ExpressiveSectionHeader(LevyraIcons.Shuffle, SectionTints.Amber, shared.quickPicks, subtitles.quickPicks) {
                        SectionPlayButton(strings.playAll) { actions.onPlay(quickPicks, 0) }
                    }
                    TrackColumns(quickPicks, actions, ranked = false)
                }
            }
        }

        homeCatalogSections(discover, feed, actions, artistPortraits, artistListeners, trendingArtists, code, strings, shared, subtitles, onOpenArtist, onOpenDiscover, onOpenNewReleases, onOpenTracks)
    }
}

@Composable
private fun HomeSoundtrack(
    soundtrack: SoundtrackUiState,
    quickPicks: List<Track>,
    excludedArtists: Map<String, String>,
    currentTrack: Track?,
    isPlaying: Boolean,
    displayName: String,
    actions: TrackActions,
    onTogglePlayback: () -> Unit,
    onOpenMoods: () -> Unit,
    onOpenPodcast: () -> Unit
) {
    val strings = LocalStrings.current
    val code = strings.languageCode
    val shared = remember(code) { SharedStrings.forCode(code) }
    val excluded = excludedArtists.values
    val soundtrackTracks = remember(soundtrack.tracks, excludedArtists) {
        soundtrack.tracks.filterNot { track -> excluded.any { artistCreditMatches(track.artist, it) } }
    }
    val soundtrackQueue = remember(soundtrackTracks, quickPicks, excludedArtists) {
        soundtrackTracks.ifEmpty {
            quickPicks.filterNot { track -> excluded.any { artistCreditMatches(track.artist, it) } }
        }.distinctBy(::trackIdentity)
    }
    val leadArtists = remember(soundtrackQueue) {
        soundtrackQueue.map { soundtrackPrimaryArtist(it.artist) }
            .filter(String::isNotBlank)
            .distinctBy { it.lowercase() }
            .take(3)
    }
    val companions = remember(soundtrackQueue) {
        soundtrackQueue.map { it.artworkUrl }.filter(String::isNotBlank).distinct().take(3)
    }
    val heroPlaying = isPlaying && currentTrack != null && soundtrackQueue.any { it.id == currentTrack.id }
    Box(Modifier.horizontalShelfBleed(Gutter)) {
        SoundtrackHero(
            overline = strings.homeGreeting,
            overlineHighlight = displayName,
            title = shared.homeSoundtrackTodayTitle,
            lead = remember(leadArtists, shared) { shared.homeSoundtrackLead(leadArtists) },
            portraitUrl = soundtrack.portraitUrl.takeIf { soundtrackTracks.isNotEmpty() }.orEmpty(),
            bannerUrl = soundtrack.bannerUrl.takeIf { soundtrackTracks.isNotEmpty() }.orEmpty(),
            bannerPending = soundtrackTracks.isNotEmpty() && !soundtrack.bannerResolved,
            fallbackArtworkUrl = soundtrackQueue.firstOrNull { it.artworkUrl.isNotBlank() }?.artworkUrl.orEmpty(),
            companionArtworkUrls = companions,
            playing = heroPlaying,
            loading = soundtrack.loading && soundtrackQueue.isEmpty(),
            playLabel = strings.playAll,
            enabled = soundtrackQueue.isNotEmpty(),
            onPlay = { if (heroPlaying) onTogglePlayback() else actions.onPlay(soundtrackQueue, 0) }
        )
        HomeTopBar(
            moodLabel = remember(code) { exploreLocalizationEntries(code).values.firstOrNull().orEmpty() },
            podcastLabel = remember(code) { com.luc4n3x.levyra.ui.i18n.podcastCopy(code).title },
            onOpenMoods = onOpenMoods,
            onOpenPodcast = onOpenPodcast,
            modifier = Modifier.padding(start = Gutter, top = 22.dp)
        )
    }
}

private fun LazyListScope.dailyDiscovery(
    dailyPicks: List<DailyPick>,
    dailyTracks: List<Track>,
    subtitle: String,
    actions: TrackActions
) {
    if (dailyTracks.isNotEmpty()) {
        item(key = "daily") {
            val strings = LocalStrings.current
            val code = strings.languageCode
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                ExpressiveSectionHeader(
                    LevyraIcons.Radio,
                    SectionTints.Sky,
                    remember(code) { LevyraYouTubeMusicSkinStrings.forCode(code).dailyDiscovery },
                    subtitle
                ) { SectionPlayButton(strings.playAll) { actions.onPlay(dailyTracks, 0) } }
                ShelfRow(
                    modifier = Modifier.horizontalShelfBleed(Gutter),
                    contentPadding = PaddingValues(horizontal = Gutter),
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    items(dailyPicks, key = { "daily-${it.track.id}" }) { pick ->
                        val copy = remember(code) { discoveryCopy(code) }
                        DiscoverCard(
                            pick.track,
                            reason = when {
                                pick.seed.id != pick.track.id && pick.seed.artist.isNotBlank() ->
                                    copy.reasonSimilarTo(pick.seed.title, soundtrackPrimaryArtist(pick.seed.artist))
                                pick.track.artist.isNotBlank() ->
                                    copy.reasonForFansOf(soundtrackPrimaryArtist(pick.track.artist))
                                else -> null
                            },
                            onClick = { actions.onPlay(dailyTracks, dailyTracks.indexOf(pick.track).coerceAtLeast(0)) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HomeTopBar(moodLabel: String, podcastLabel: String, onOpenMoods: () -> Unit, onOpenPodcast: () -> Unit, modifier: Modifier = Modifier) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Box(
            Modifier
                .size(52.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                .border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Image(levyraLogoPainter(), contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize().graphicsLayer {
                scaleX = 1.18f
                scaleY = 1.18f
            })
        }
        HomeChip(LevyraIcons.Radio, podcastLabel, onOpenPodcast)
        HomeChip(LevyraIcons.Chart, moodLabel, onOpenMoods)
    }
}

@Composable
private fun HomeChip(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, onClick: () -> Unit) {
    run {
        if (label.isNotBlank()) {
            Row(
                Modifier
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.28f))
                    .border(1.dp, Color.White.copy(alpha = 0.16f), CircleShape)
                    .clickable(role = Role.Button, onClick = onClick)
                    .padding(horizontal = 18.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(icon, contentDescription = null, tint = LevyraBrand.soft, modifier = Modifier.size(18.dp))
                Text(label, style = MaterialTheme.typography.titleSmall, color = Color.White)
            }
        }
    }
}

@Composable
private fun OrbitGrid(tracks: List<Track>, onPlay: (Int) -> Unit) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val columns = (maxWidth / 190.dp).toInt().coerceIn(3, 6)
        val visible = tracks.take(columns * 2)
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            visible.chunked(columns).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    row.forEach { track ->
                        OverlayTile(track, Modifier.weight(1f)) { onPlay(tracks.indexOf(track)) }
                    }
                    repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
}

@Composable
private fun OverlayTile(track: Track, modifier: Modifier, onClick: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val lift by animateHoverLift(hovered)
    Box(
        modifier
            .aspectRatio(1f)
            .hoverLift({ lift }, TileShape)
            .clip(TileShape)
            .hoverable(interaction)
            .clickable(role = Role.Button, onClick = onClick)
    ) {
        Artwork(track.artworkUrl, Modifier.fillMaxSize().graphicsLayer {
            val scale = 1f + 0.07f * lift
            scaleX = scale
            scaleY = scale
        }, cornerRadius = 0.dp)
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0.5f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.78f))))
        Text(
            track.title,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            color = Color.White,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.align(Alignment.BottomStart).padding(14.dp)
        )
    }
}

@Composable
internal fun DiscoveryCard(
    copy: com.luc4n3x.levyra.ui.i18n.DiscoveryCopy,
    music: com.luc4n3x.levyra.ui.i18n.SmartMusicCopy,
    cards: List<com.luc4n3x.levyra.feature.discovery.DiscoveryCard>,
    loading: Boolean,
    onStart: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val lead = cards.firstOrNull()
    val leadUrl = lead?.let(::discoveryArtworkUrl).orEmpty()
    val accent by produceState(colors.primary, leadUrl) {
        value = leadUrl.takeIf(String::isNotBlank)?.let { ArtworkPalette.accentFor(it) } ?: colors.primary
    }
    val action = discoveryAction(accent)
    val shape = RoundedCornerShape(32.dp)
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val lift by animateHoverLift(hovered)
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        BoxWithConstraints(
            Modifier.widthIn(max = 1080.dp).fillMaxWidth()
                .clip(shape)
                .background(Brush.verticalGradient(listOf(lerp(colors.surfaceContainer, accent, 0.24f), colors.surfaceContainer)))
                .border(1.dp, colors.outlineVariant.copy(alpha = 0.35f), shape)
                .hoverable(interaction)
                .clickable(onClickLabel = copy.start, role = Role.Button, onClick = onStart)
        ) {
            val compact = maxWidth < 680.dp
            Row(
                Modifier.fillMaxWidth().padding(horizontal = if (compact) 22.dp else 40.dp, vertical = 22.dp),
                horizontalArrangement = Arrangement.spacedBy(if (compact) 16.dp else 36.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                DiscoveryCardIntro(copy, compact, loading && lead == null, action, Modifier.weight(1f))
                Box(Modifier.width(if (compact) 230.dp else 440.dp)) {
                    if (cards.isEmpty()) { if (loading) DiscoveryLoadingStrip(colors.onSurfaceVariant) }
                    else DiscoveryTeaserDeck(cards, accent, action, copy, music, compact) { lift }
                }
            }
        }
    }
}

@Composable
private fun DiscoveryCardIntro(
    copy: com.luc4n3x.levyra.ui.i18n.DiscoveryCopy,
    compact: Boolean,
    waiting: Boolean,
    action: Pair<Color, Color>,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            copy.title,
            style = (if (compact) MaterialTheme.typography.headlineSmall else MaterialTheme.typography.headlineLarge).copy(fontWeight = FontWeight.Black),
            color = colors.onSurface,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            if (waiting) copy.loading else copy.lead,
            style = MaterialTheme.typography.bodyLarge,
            color = colors.onSurfaceVariant,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        Row(
            Modifier.padding(top = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(Modifier.size(56.dp).clip(CookieShape).background(action.first), contentAlignment = Alignment.Center) {
                if (waiting) {
                    androidx.compose.material3.CircularProgressIndicator(Modifier.size(24.dp), strokeWidth = 2.5.dp, color = action.second)
                } else {
                    Icon(LevyraIcons.Play, contentDescription = null, tint = action.second, modifier = Modifier.size(26.dp))
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(copy.start, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = colors.onSurface, maxLines = 1)
                Text(copy.swipeHint, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
private fun discoveryAction(accent: Color): Pair<Color, Color> {
    val dark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    return if (dark) lerp(accent, Color.White, 0.45f) to Color(0xFF111318) else lerp(accent, Color.Black, 0.25f) to Color.White
}

@Composable
private fun DiscoveryLoadingStrip(tone: Color) {
    Row(Modifier.fillMaxWidth().height(180.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
        repeat(3) {
            Box(Modifier.weight(1f).aspectRatio(1f).clip(RoundedCornerShape(22.dp)).background(tone.copy(alpha = 0.14f)))
        }
    }
}

@Composable
private fun DiscoveryTeaserDeck(
    cards: List<com.luc4n3x.levyra.feature.discovery.DiscoveryCard>,
    accent: Color,
    action: Pair<Color, Color>,
    copy: com.luc4n3x.levyra.ui.i18n.DiscoveryCopy,
    music: com.luc4n3x.levyra.ui.i18n.SmartMusicCopy,
    compact: Boolean,
    lift: () -> Float
) {
    val deckSize = cards.size.coerceAtMost(TeaserMaxCards)
    val turning = deckSize >= TeaserMinCards
    val turn = remember { Animatable(0f) }
    LaunchedEffect(turning, deckSize) {
        turn.snapTo(0f)
        if (!turning) return@LaunchedEffect
        repeat(deckSize * 2) {
            delay(2_800L)
            turn.animateTo(turn.value.roundToInt() + 1f, tween(850, easing = androidx.compose.animation.core.CubicBezierEasing(0.2f, 0f, 0f, 1f)))
        }
    }
    val base by remember { derivedStateOf { kotlin.math.floor(turn.value).toInt() } }
    val front by remember { derivedStateOf { turn.value.roundToInt() } }
    fun cardAt(index: Int): com.luc4n3x.levyra.feature.discovery.DiscoveryCard? =
        if (turning) cards[index.mod(deckSize)] else cards.getOrNull(index)
    val scale = if (compact) 0.62f else 1f
    val cover = TeaserCoverSize * scale
    val edge = MaterialTheme.colorScheme.surfaceContainer
    Box(Modifier.fillMaxWidth().height(TeaserHeight * scale), contentAlignment = Alignment.Center) {
        Box(
            Modifier.size(cover * 1.45f).graphicsLayer { rotationZ = 18f + 30f * turn.value + lift() * 8f }
                .clip(SunnyShape).background(accent.copy(alpha = 0.22f))
        )
        val indices = if (turning) ((base - 1)..(base + 2)).toList() else cards.indices.take(3)
        for (index in indices) {
            val card = cardAt(index) ?: continue
            val position = if (turning) null else listOf(0f, -1f, 1f)[index]
            androidx.compose.runtime.key(index) {
                Artwork(
                    discoveryArtworkUrl(card),
                    Modifier.zIndex(10f - abs(index - front)).size(cover).graphicsLayer {
                        val at = position ?: (index - turn.value)
                        translationX = (teaserSlot(at) { it.x } * scale).dp.toPx()
                        translationY = (teaserSlot(at) { it.y } * scale - lift() * 4f).dp.toPx()
                        rotationZ = teaserSlot(at) { it.rotation }
                        val slotScale = teaserSlot(at) { it.scale }
                        scaleX = slotScale
                        scaleY = slotScale
                        alpha = teaserSlot(at) { it.alpha }
                    }.border(3.dp, edge, RoundedCornerShape(26.dp)),
                    cornerRadius = 26.dp
                )
            }
        }
        val frontCard = cardAt(if (turning) front else 0)
        if (frontCard != null) {
            Row(
                Modifier.align(Alignment.BottomCenter).zIndex(12f).clip(CircleShape).background(action.first)
                    .padding(start = 10.dp, end = 14.dp, top = 5.dp, bottom = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(LevyraIcons.Sparkle, contentDescription = null, tint = action.second, modifier = Modifier.size(14.dp))
                androidx.compose.animation.AnimatedContent(
                    targetState = discoveryReasonLabel(frontCard, copy, music),
                    transitionSpec = {
                        androidx.compose.animation.fadeIn(tween(220, delayMillis = 60)) +
                            androidx.compose.animation.slideInVertically(tween(220, delayMillis = 60)) { it / 3 } togetherWith
                            androidx.compose.animation.fadeOut(tween(140))
                    },
                    label = "discovery-reason"
                ) { label ->
                    Text(label, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = action.second, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

private class TeaserSlot(val x: Float, val y: Float, val rotation: Float, val scale: Float, val alpha: Float)

private val TeaserSlots = listOf(
    TeaserSlot(-60f, 22f, -6f, 0.58f, 0f),
    TeaserSlot(-118f, 16f, -12f, 0.75f, 1f),
    TeaserSlot(0f, 0f, 0f, 1f, 1f),
    TeaserSlot(118f, 16f, 12f, 0.75f, 1f),
    TeaserSlot(60f, 22f, 6f, 0.58f, 0f)
)

private inline fun teaserSlot(position: Float, pick: (TeaserSlot) -> Float): Float {
    val offset = position.coerceIn(-2f, 2f) + 2f
    val lower = kotlin.math.floor(offset).toInt().coerceAtMost(TeaserSlots.lastIndex - 1)
    val fraction = offset - lower
    val start = pick(TeaserSlots[lower])
    return start + (pick(TeaserSlots[lower + 1]) - start) * fraction
}

private val TeaserCoverSize = 184.dp
private val TeaserHeight = 236.dp
private const val TeaserMaxCards = 6
private const val TeaserMinCards = 3

@Composable
private fun DiscoverCard(track: Track, reason: String?, onClick: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredOrFocusedAsState()
    val lift by animateHoverLift(hovered)
    val tone by produceState(Color(0xFF26262B), track.artworkUrl) {
        value = ArtworkPalette.accentFor(track.artworkUrl) ?: value
    }
    val accent by animateColorAsState(tone, tween(400))
    val shape = RoundedCornerShape(22.dp)
    Column(
        Modifier
            .width(DiscoverCardWidth)
            .graphicsLayer {
                translationY = -6.dp.toPx() * lift
                shadowElevation = 22.dp.toPx() * lift
                this.shape = shape
                clip = false
                ambientShadowColor = accent
                spotShadowColor = accent
            }
            .clip(shape)
            .background(
                Brush.verticalGradient(
                    0f to lerp(accent, Color.Black, 0.35f),
                    0.62f to lerp(accent, Color.Black, 0.72f),
                    1f to Color(0xFF0B0B0C)
                )
            )
            .border(1.dp, Color.White.copy(alpha = 0.06f + 0.10f * lift), shape)
            .hoverable(interaction)
            .clickable(interaction, indication = null, role = Role.Button, onClick = onClick)
            .padding(10.dp)
    ) {
        Box(Modifier.fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(14.dp))) {
            Artwork(track.artworkUrl, Modifier.fillMaxSize().graphicsLayer {
                val scale = 1f + 0.06f * lift
                scaleX = scale
                scaleY = scale
            }, cornerRadius = 0.dp)
            Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0.6f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.35f * lift))))
            Box(
                Modifier
                    .align(Alignment.BottomEnd)
                    .padding(10.dp)
                    .size(44.dp)
                    .graphicsLayer {
                        val scale = 0.6f + 0.4f * lift
                        scaleX = scale
                        scaleY = scale
                        alpha = lift
                    }
                    .clip(CircleShape)
                    .background(Color.White),
                contentAlignment = Alignment.Center
            ) {
                Icon(LevyraIcons.Play, contentDescription = null, tint = Color(0xFF111114), modifier = Modifier.size(18.dp))
            }
        }
        Spacer(Modifier.height(12.dp))
        Text(
            track.title,
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
            color = Color.White,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 4.dp).hoverMarquee(hovered)
        )
        Text(
            track.artist,
            style = MaterialTheme.typography.bodySmall,
            color = Color.White.copy(alpha = 0.72f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 4.dp).hoverMarquee(hovered)
        )
        Row(
            Modifier.padding(start = 4.dp, end = 4.dp, top = 10.dp, bottom = 4.dp).height(32.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (reason != null) {
                Icon(LevyraIcons.Radio, contentDescription = null, tint = lerp(accent, Color.White, 0.55f), modifier = Modifier.padding(top = 1.dp).size(13.dp))
                Text(
                    reason,
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.62f),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun PosterCard(track: Track, rank: Int? = null, reason: String? = null, onClick: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val lift by animateHoverLift(hovered)
    Box(
        Modifier
            .width(212.dp)
            .height(288.dp)
            .hoverLift({ lift }, PosterShape)
            .clip(PosterShape)
            .hoverable(interaction)
            .clickable(role = Role.Button, onClick = onClick)
    ) {
        Artwork(track.artworkUrl, Modifier.fillMaxSize().graphicsLayer {
            val scale = 1f + 0.07f * lift
            scaleX = scale
            scaleY = scale
        }, cornerRadius = 0.dp)
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0.45f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.85f))))
        if (reason != null) {
            Row(
                modifier = Modifier.padding(12.dp).clip(RoundedCornerShape(12.dp))
                    .background(Color.Black.copy(alpha = 0.70f)).padding(horizontal = 10.dp, vertical = 7.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(LevyraIcons.Radio, contentDescription = null, tint = LevyraBrand.soft, modifier = Modifier.size(14.dp))
                Text(
                    reason,
                    style = MaterialTheme.typography.labelMedium,
                    color = Color.White,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        if (rank != null) {
            Text(
                "#$rank",
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                color = LevyraBrand.onSoft,
                modifier = Modifier.padding(12.dp).clip(CircleShape).background(LevyraBrand.soft).padding(horizontal = 10.dp, vertical = 4.dp)
            )
        }
        Row(
            Modifier.align(Alignment.BottomStart).fillMaxWidth().padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Column(Modifier.weight(1f)) {
                Text(track.title, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.hoverMarquee(hovered))
                Text(track.artist, style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.78f), maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.hoverMarquee(hovered))
            }
            Box(Modifier.size(40.dp).clip(CircleShape).background(Color.White.copy(alpha = if (hovered) 0.95f else 0.82f)), contentAlignment = Alignment.Center) {
                Icon(LevyraIcons.Play, contentDescription = null, tint = Color(0xFF111114), modifier = Modifier.size(16.dp))
            }
        }
    }
}

@Composable
internal fun CuratedCard(title: String, subtitle: String, artworkUrl: String, modifier: Modifier = Modifier.width(CuratedSize), onClick: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val lift by animateHoverLift(hovered)
    Column(
        modifier.hoverable(interaction).clickable(interaction, indication = null, role = Role.Button, onClick = onClick),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        val stack by produceState(MaterialTheme.colorScheme.surfaceContainerHighest, artworkUrl) {
            value = ArtworkPalette.accentFor(artworkUrl)?.copy(alpha = 0.55f) ?: value
        }
        Box(Modifier.fillMaxWidth().padding(top = CuratedPeek).aspectRatio(1f)) {
            Box(
                Modifier.matchParentSize().offset(y = -CuratedPeek).padding(horizontal = 12.dp)
                    .clip(RoundedCornerShape(28.dp)).background(stack)
            )
            Artwork(
                artworkUrl,
                Modifier.fillMaxSize().graphicsLayer {
                    val scale = 1f + 0.05f * lift
                    translationY = -5.dp.toPx() * lift
                    scaleX = scale
                    scaleY = scale
                },
                cornerRadius = 28.dp
            )
        }
        Spacer(Modifier.height(4.dp))
        Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis,
            color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.hoverMarquee(hovered))
        if (subtitle.isNotBlank()) {
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
internal fun VideoCard(
    track: Track,
    code: String,
    playsLabel: String,
    menu: (@Composable () -> Unit)? = null,
    onClick: () -> Unit
) {
    val meta = remember(track.artist, track.viewCount, code, playsLabel) {
        val plays = formatViewCount(track.viewCount, code).takeIf(String::isNotBlank)?.let { "$it $playsLabel" }.orEmpty()
        listOf(track.artist.trim(), plays).filter(String::isNotBlank).joinToString(" • ")
    }
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val lift by animateHoverLift(hovered)
    Column(
        Modifier.width(VideoWidth).hoverable(interaction).clickable(role = Role.Button, onClick = onClick),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(Modifier.width(VideoWidth).aspectRatio(16f / 9f).hoverLift({ lift }, RoundedCornerShape(22.dp)).clip(RoundedCornerShape(22.dp))) {
            Artwork(track.artworkUrl, Modifier.fillMaxSize().graphicsLayer {
                val scale = 1f + 0.06f * lift
                scaleX = scale
                scaleY = scale
            }, cornerRadius = 0.dp)
            Box(
                Modifier.align(Alignment.Center).size(52.dp).clip(CircleShape).background(Color.Black.copy(alpha = if (hovered) 0.6f else 0.42f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(LevyraIcons.Play, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
            }
            if (menu != null) Box(Modifier.align(Alignment.TopEnd).padding(6.dp)) { menu() }
        }
        Text(track.title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis, color = MaterialTheme.colorScheme.onSurface)
        Text(meta, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun AlbumCard(track: Track, onClick: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val lift by animateHoverLift(hovered)
    Column(
        Modifier
            .width(AlbumSize)
            .hoverable(interaction)
            .clickable(role = Role.Button, onClick = onClick),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Artwork(
            track.artworkUrl,
            Modifier.size(AlbumSize).graphicsLayer {
                val scale = 1f + 0.05f * lift
                translationY = -5.dp.toPx() * lift
                scaleX = scale
                scaleY = scale
            },
            cornerRadius = 20.dp
        )
        Text(track.title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis, color = MaterialTheme.colorScheme.onSurface)
        Text(track.artist, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
internal fun ArtistBubble(name: String, portraitUrl: String, onClick: () -> Unit, subtitle: String? = null) {
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredOrFocusedAsState()
    val lift by animateHoverLift(hovered)
    Column(
        Modifier.width(150.dp).hoverable(interaction).clickable(interaction, indication = null, role = Role.Button, onClick = onClick).padding(vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(Modifier.size(132.dp).hoverLift({ lift }, CircleShape).clip(CircleShape)) {
            Artwork(portraitUrl, Modifier.fillMaxSize().graphicsLayer {
                val scale = 1f + 0.08f * lift
                scaleX = scale
                scaleY = scale
            }, cornerRadius = 66.dp, iconSize = 32.dp)
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis, color = MaterialTheme.colorScheme.onSurface)
            if (subtitle != null) {
                Text(subtitle, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun GenreCard(title: String, badge: String, artists: String, artworkUrl: String, onClick: () -> Unit) {
    val request = rememberArtworkRequest(artworkUrl)
    Column(Modifier.width(280.dp).clickable(role = Role.Button, onClick = onClick), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(Modifier.fillMaxWidth().height(180.dp).clip(RoundedCornerShape(24.dp)).background(MaterialTheme.colorScheme.surfaceContainerHigh)) {
            if (request != null) {
                AsyncImage(
                    model = request,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    colorFilter = ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) }),
                    modifier = Modifier.fillMaxSize()
                )
            }
            Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0.35f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.75f))))
            Column(Modifier.align(Alignment.BottomCenter).padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(title, style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold), color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(badge, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = LevyraBrand.soft)
            }
        }
        Text(artists, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun TrackColumns(tracks: List<Track>, actions: TrackActions, ranked: Boolean, startIndex: Int = 0) {
    val pages = remember(tracks, startIndex) { tracks.drop(startIndex).chunked(ROWS_PER_COLUMN) }
    ShelfRow(
        modifier = Modifier.horizontalShelfBleed(Gutter),
        contentPadding = PaddingValues(horizontal = Gutter),
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        items(pages.size, key = { "page-$startIndex-$it" }) { page ->
            Column(Modifier.width(ColumnWidth), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                pages[page].forEachIndexed { offset, track ->
                    val index = startIndex + page * ROWS_PER_COLUMN + offset
                    TrackRow(
                        track = track,
                        isCurrent = track.id == actions.currentTrackId,
                        isFavorite = actions.isFavorite(track),
                        onPlay = { actions.onPlay(tracks, index) },
                        onPlayNext = { actions.onPlayNext(track) },
                        onEnqueue = { actions.onEnqueue(track) },
                        onToggleFavorite = { actions.onToggleFavorite(track) },
                        onAddToPlaylist = { actions.onAddToPlaylist(track) },
                        position = if (ranked) index + 1 else null,
                        modifier = Modifier
                            .clip(RoundedCornerShape(18.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainer)
                    )
                }
            }
        }
    }
}

private fun Modifier.hoverMarquee(active: Boolean): Modifier =
    if (active) this.then(Modifier.levyraMarquee(iterations = Int.MAX_VALUE)) else this

internal fun formatViewCount(views: Long, languageCode: String): String {
    if (views <= 0L) return ""
    val locale = java.util.Locale.forLanguageTag(languageCode.replace('_', '-'))
    val italian = locale.language == "it"
    val (divisor, suffix) = when {
        views >= 1_000_000_000L -> 1_000_000_000.0 to if (italian) "Mld" else "B"
        views >= 1_000_000L -> 1_000_000.0 to if (italian) "Mln" else "M"
        views >= 1_000L -> 1_000.0 to if (italian) "mila" else "K"
        else -> 1.0 to ""
    }
    val scaled = views / divisor
    val pattern = if (divisor > 1.0 && scaled < 10.0 && kotlin.math.abs(scaled - scaled.toLong()) > 0.05) "%.1f" else "%.0f"
    val number = String.format(locale, pattern, scaled)
    return if (suffix.isBlank()) number else "$number $suffix"
}

private fun trackIdentity(track: Track): String = buildString {
    append(track.title.trim().lowercase())
    append('|')
    append(track.artist.trim().lowercase())
}

private val Gutter: Dp = 32.dp
private val TileShape = RoundedCornerShape(18.dp)
private val PosterShape = RoundedCornerShape(26.dp)
private val DiscoverCardWidth = 220.dp
private val AlbumSize = 196.dp
private val VideoWidth = 340.dp
private val CuratedSize = 196.dp
private val CuratedPeek = 12.dp
private val ColumnWidth = 400.dp
private const val ORBIT_LIMIT = 12
private const val QUICK_PICKS_LIMIT = 20
private const val DAILY_LIMIT = 14
private const val ARTIST_LIMIT = 14
private const val RANKED_CARDS = 10
private const val ROWS_PER_COLUMN = 4


private fun LazyListScope.homeCatalogSections(
    discover: DiscoverUiState,
    feed: com.luc4n3x.levyra.desktop.app.state.HomeFeedState,
    actions: TrackActions,
    artistPortraits: Map<String, String>,
    artistListeners: Map<String, Long>,
    trendingArtists: List<String>,
    code: String,
    strings: com.luc4n3x.levyra.desktop.app.ui.i18n.LevyraStrings,
    shared: SharedStrings,
    subtitles: HomeSectionSubtitles,
    onOpenArtist: (String) -> Unit,
    onOpenDiscover: () -> Unit,
    onOpenNewReleases: () -> Unit,
    onOpenTracks: (com.luc4n3x.levyra.desktop.core.model.CollectionRef, List<Track>) -> Unit
) {
    if (discover.freshCurrents.isNotEmpty()) {
        item(key = "albums") {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                ExpressiveSectionHeader(
                    LevyraIcons.Disc,
                    SectionTints.Periwinkle,
                    remember(code) { LevyraMonoHomeStrings.forCode(code).newAlbums },
                    subtitles.newAlbums
                ) { SectionShowAll(shared.showAll, onOpenNewReleases) }
                ShelfRow(
                    modifier = Modifier.horizontalShelfBleed(Gutter),
                    contentPadding = PaddingValues(horizontal = Gutter),
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    items(discover.freshCurrents, key = { "album-${it.id}" }) { track ->
                        AlbumCard(track, onClick = {
                            actions.onPlay(discover.freshCurrents, discover.freshCurrents.indexOf(track).coerceAtLeast(0))
                        })
                    }
                }
            }
        }
    }

    if (trendingArtists.isNotEmpty()) {
        item(key = "artists") {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                ExpressiveSectionHeader(LevyraIcons.Artist, SectionTints.Rose, shared.trendingArtists, subtitles.trendingArtists)
                ShelfRow(
                    modifier = Modifier.horizontalShelfBleed(Gutter),
                    contentPadding = PaddingValues(horizontal = Gutter),
                    horizontalArrangement = Arrangement.spacedBy(20.dp)
                ) {
                    items(trendingArtists, key = { "artist-$it" }) { name ->
                        ArtistBubble(
                            name = name,
                            portraitUrl = artistPortraits[name.lowercase()].orEmpty(),
                            onClick = { onOpenArtist(name) },
                            subtitle = artistListeners[name.lowercase()]?.let { "${formatViewCount(it, code)} ${shared.monthlyListeners}" }
                        )
                    }
                }
            }
        }
    }

    if (discover.genres.isNotEmpty()) {
        item(key = "genres") {
            val copy = remember(code) { genreChartCopy(code) }
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                ExpressiveSectionHeader(LevyraIcons.Chart, SectionTints.Periwinkle, copy.shelfTitle, copy.shelfSubtitle)
                ShelfRow(
                    modifier = Modifier.horizontalShelfBleed(Gutter),
                    contentPadding = PaddingValues(horizontal = Gutter),
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    items(discover.genres, key = { "genre-${it.id}" }) { shelf ->
                        val artworkUrl = shelf.tracks.firstOrNull { it.hasArtwork }?.artworkUrl.orEmpty()
                        GenreCard(
                            title = shelf.title,
                            badge = copy.title,
                            artists = shelf.tracks.map { soundtrackPrimaryArtist(it.artist) }.distinct().take(4).joinToString(", "),
                            artworkUrl = artworkUrl,
                            onClick = {
                                if (shelf.tracks.isNotEmpty()) {
                                    onOpenTracks(
                                        com.luc4n3x.levyra.desktop.core.model.CollectionRef(
                                            id = "genre-${shelf.id}",
                                            title = "${shelf.title} ${copy.title}",
                                            artworkUrl = artworkUrl,
                                            url = "",
                                            kind = com.luc4n3x.levyra.desktop.core.model.CollectionKind.PLAYLIST,
                                            itemCount = shelf.tracks.size.toLong()
                                        ),
                                        shelf.tracks
                                    )
                                }
                            }
                        )
                    }
                }
            }
        }
    }

    if (feed.videos.isNotEmpty()) {
        item(key = "videos") {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                ExpressiveSectionHeader(LevyraIcons.Play, SectionTints.Sky, shared.homeTrendingVideoShelfTitle, subtitles.trendingVideos) {
                    SectionPlayButton(strings.playAll) { actions.onPlay(feed.videos, 0) }
                }
                ShelfRow(
                    modifier = Modifier.horizontalShelfBleed(Gutter),
                    contentPadding = PaddingValues(horizontal = Gutter),
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    items(feed.videos, key = { "video-${it.id}" }) { video ->
                        VideoCard(video, code, shared.pulsePlays, onClick = { actions.onPlay(feed.videos, feed.videos.indexOf(video).coerceAtLeast(0)) })
                    }
                }
            }
        }
    }

    if (discover.tracks.isNotEmpty()) {
        item(key = "top") {
            val country = remember(discover.country, code) {
                Locale("", discover.country).getDisplayCountry(Locale.forLanguageTag(code)).ifBlank { discover.country }
            }
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                ExpressiveSectionHeader(
                    LevyraIcons.Chart,
                    SectionTints.Amber,
                    shared.chartMarketTitle(discover.tracks.size.coerceAtMost(50), country),
                    subtitles.chartMarket
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        SectionShowAll(shared.showAll, onOpenDiscover)
                        SectionPlayButton(strings.playAll) { actions.onPlay(discover.tracks, 0) }
                    }
                }
                ShelfRow(
                    modifier = Modifier.horizontalShelfBleed(Gutter),
                    contentPadding = PaddingValues(horizontal = Gutter),
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    items(discover.tracks.take(RANKED_CARDS), key = { "rank-${it.id}" }) { track ->
                        val index = discover.tracks.indexOf(track)
                        PosterCard(track, rank = index + 1, onClick = { actions.onPlay(discover.tracks, index.coerceAtLeast(0)) })
                    }
                }
                if (discover.tracks.size > RANKED_CARDS) {
                    TrackColumns(discover.tracks, actions, ranked = true, startIndex = RANKED_CARDS)
                }
            }
        }
    }
}
