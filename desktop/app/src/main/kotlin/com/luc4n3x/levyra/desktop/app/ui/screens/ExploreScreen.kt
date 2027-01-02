package com.luc4n3x.levyra.desktop.app.ui.screens

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.luc4n3x.levyra.desktop.app.state.ExploreUiState
import com.luc4n3x.levyra.desktop.app.state.OpenChart
import com.luc4n3x.levyra.desktop.app.ui.components.Artwork
import com.luc4n3x.levyra.desktop.app.ui.components.ExpressiveSectionHeader
import com.luc4n3x.levyra.desktop.app.ui.components.LocalExploreSectionHeader
import com.luc4n3x.levyra.desktop.app.ui.components.LocalHomeSectionHeader
import com.luc4n3x.levyra.desktop.app.ui.components.ScrollableColumn
import com.luc4n3x.levyra.desktop.app.ui.components.SectionTints
import com.luc4n3x.levyra.desktop.app.ui.components.ShelfRow
import com.luc4n3x.levyra.desktop.app.ui.components.TrackActions
import com.luc4n3x.levyra.desktop.app.ui.components.horizontalShelfBleed
import com.luc4n3x.levyra.desktop.app.ui.i18n.LocalStrings
import com.luc4n3x.levyra.desktop.app.ui.icons.LevyraIcons
import com.luc4n3x.levyra.desktop.core.model.Track
import com.luc4n3x.levyra.desktop.core.news.NewsStory
import com.luc4n3x.levyra.ui.i18n.LevyraStrings as SharedStrings
import com.luc4n3x.levyra.ui.i18n.cityChartsCopy
import com.luc4n3x.levyra.ui.i18n.dailyTop100Copy
import com.luc4n3x.levyra.ui.i18n.dailyTop100Mark
import com.luc4n3x.levyra.ui.i18n.exploreEditorialCopy
import com.luc4n3x.levyra.ui.i18n.homeSectionSubtitles
import com.luc4n3x.levyra.ui.itemTravel
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

@Composable
fun ExploreScreen(
    state: ExploreUiState,
    contentCountry: String,
    onLoad: (String, String) -> Unit,
    onPlay: (List<Track>, Int) -> Unit,
    onOpenStory: (String) -> Unit,
    actions: TrackActions,
    onOpenChart: (OpenChart, String) -> Unit,
    onCloseChart: () -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalStrings.current
    val code = strings.languageCode
    val locale = remember(code) { Locale.forLanguageTag(code) }
    val editorial = remember(code) { exploreEditorialCopy(code) }
    val top100 = remember(code) { dailyTop100Copy(code) }
    val top100Mark = remember(code) { dailyTop100Mark(code) }
    val allLabel = remember(code) { SharedStrings.forCode(code).all }
    LaunchedEffect(contentCountry, code) { onLoad(contentCountry, code) }
    var worldReleases by remember { mutableStateOf(false) }
    var source by remember { mutableStateOf("") }
    val releases = if (worldReleases) state.worldReleases else state.localReleases
    val sources = remember(state.news) { state.news.map { it.source }.distinct() }
    val stories = remember(state.news, source) { state.news.filter { source.isBlank() || it.source == source } }
    val today = remember(locale) { LocalDate.now().format(DateTimeFormatter.ofLocalizedDate(FormatStyle.FULL).withLocale(locale)) }
    val cityCopy = remember(code) { cityChartsCopy(code) }
    val subtitles = remember(code) { homeSectionSubtitles(code) }
    val shared = remember(code) { SharedStrings.forCode(code) }
    val chartDay = remember(locale) { chartDate(locale) }
    val dailySlots = remember(state.daily) { chartHueSlots(state.daily.map { it.playlistId }) }
    val citySlots = remember(state.cities) { chartHueSlots(state.cities.map { it.playlistId }) }
    val open = state.open
    if (open != null) {
        val storefront = if (open.city) state.cities.firstOrNull { it.playlistId == open.playlistId }?.storefront.orEmpty() else ""
        ChartDetailPage(
            chart = open,
            date = chartDay,
            playLabel = strings.playAll,
            errorLabel = top100.failed,
            retryLabel = top100.retry,
            backLabel = shared.back,
            actions = actions,
            onBack = onCloseChart,
            onRetry = { onOpenChart(open, storefront) },
            modifier = modifier
        )
        return
    }

    CompositionLocalProvider(LocalHomeSectionHeader provides true, LocalExploreSectionHeader provides true) {
    ScrollableColumn(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 32.dp, vertical = 28.dp),
        verticalArrangement = Arrangement.spacedBy(HomeSectionStride)
    ) {
        item {
            Column {
                Text(strings.navDiscover, style = MaterialTheme.typography.displaySmall.copy(fontWeight = FontWeight.Bold))
                Text(today.replaceFirstChar { it.titlecase(locale) }, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        if (state.localReleases.isNotEmpty() || state.worldReleases.isNotEmpty()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(HomeHeaderGap)) {
                    ExpressiveSectionHeader(LevyraIcons.Disc, SectionTints.Lavender, editorial.releasesTitle, subtitles.newAlbums)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ToggleChip(countryName(state.country, locale), !worldReleases) { worldReleases = false }
                        ToggleChip(top100.global, worldReleases) { worldReleases = true }
                    }
                    ShelfRow(
                        modifier = Modifier.horizontalShelfBleed(32.dp),
                        contentPadding = PaddingValues(horizontal = 32.dp),
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        items(releases, key = { "rel-${it.id}" }) { track ->
                            Column(
                                Modifier.width(ReleaseTileSize).clip(ReleaseTileShape).clickable(role = Role.Button) {
                                    onPlay(releases, releases.indexOf(track).coerceAtLeast(0))
                                }
                            ) {
                                Artwork(track.artworkUrl, Modifier.size(ReleaseTileSize), cornerRadius = 20.dp)
                                Text(
                                    track.title,
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(top = 10.dp)
                                )
                                Text(track.artist, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            }
        }
        if (state.daily.isNotEmpty()) {
            item(key = "top100") {
                Column(verticalArrangement = Arrangement.spacedBy(HomeHeaderGap)) {
                    ExpressiveSectionHeader(LevyraIcons.Chart, SectionTints.Amber, top100.title, subtitles.chartMarket)
                    val chartRow = rememberLazyListState()
                    ShelfRow(
                        modifier = Modifier.horizontalShelfBleed(32.dp),
                        contentPadding = PaddingValues(horizontal = 32.dp),
                        state = chartRow,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        items(state.daily.size, key = { "top100-${state.daily[it].playlistId}" }) { index ->
                            val chart = state.daily[index]
                            val label = if (chart.global) top100.global else chart.label
                            Top100VinylCard(label, chartDay, top100Mark, chart.global, dailySlots[index], onClick = {
                                onOpenChart(OpenChart(chart.playlistId, label, "Top 100", chart.global, city = false, slot = dailySlots[index]), "")
                            }, travel = { chartRow.itemTravel(index) })
                        }
                    }
                }
            }
        }
        if (state.cities.isNotEmpty()) {
            item(key = "cities") {
                Column(verticalArrangement = Arrangement.spacedBy(HomeHeaderGap)) {
                    ExpressiveSectionHeader(LevyraIcons.Radio, SectionTints.Sky, cityCopy.title, subtitles.trendingArtists)
                    val cityRow = rememberLazyListState()
                    ShelfRow(
                        modifier = Modifier.horizontalShelfBleed(32.dp),
                        contentPadding = PaddingValues(horizontal = 32.dp),
                        state = cityRow,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        items(state.cities.size, key = { "city-${state.cities[it].playlistId}" }) { index ->
                            val city = state.cities[index]
                            CityChartCard(city.badge, city.name, citySlots[index], onClick = {
                                onOpenChart(OpenChart(city.playlistId, city.name, city.badge, global = false, city = true, slot = citySlots[index]), city.storefront)
                            }, travel = { cityRow.itemTravel(index) })
                        }
                    }
                }
            }
        }
        if (state.news.isNotEmpty()) {
            item {
                val lead = stories.firstOrNull()
                Column(verticalArrangement = Arrangement.spacedBy(HomeHeaderGap)) {
                    ExpressiveSectionHeader(LevyraIcons.Menu, SectionTints.Sky, editorial.newsTitle, subtitles.trendingVideos)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ToggleChip(allLabel, source.isBlank()) { source = "" }
                        sources.forEach { name -> ToggleChip(name, source == name) { source = name } }
                    }
                    if (lead != null) LeadStory(lead, editorial.minutesAgo, editorial.hoursAgo, editorial.daysAgo, editorial.justNow, locale) { onOpenStory(lead.url) }
                    BoxWithConstraints(Modifier.fillMaxWidth()) {
                        val columns = when {
                            maxWidth > 1300.dp -> 4
                            maxWidth > 980.dp -> 3
                            maxWidth > 640.dp -> 2
                            else -> 1
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(StoryGridRowGap)) {
                            stories.drop(1).chunked(columns).forEach { chunk ->
                                Row(horizontalArrangement = Arrangement.spacedBy(StoryGridColumnGap)) {
                                    chunk.forEach { story ->
                                        StoryRow(story, ago(story.publishedAtMs, editorial.minutesAgo, editorial.hoursAgo, editorial.daysAgo, editorial.justNow), locale,
                                            Modifier.weight(1f)) { onOpenStory(story.url) }
                                    }
                                    repeat(columns - chunk.size) { Spacer(Modifier.weight(1f)) }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
    }
}

private val ReleaseTileSize = 200.dp
private val ReleaseTileShape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp, bottomStart = 6.dp, bottomEnd = 6.dp)

@Composable
private fun ToggleChip(label: String, selected: Boolean, onClick: () -> Unit) {
    val corner by animateDpAsState(if (selected) ToggleChipSelectedCorner else ToggleChipCorner, label = "toggle-chip-corner")
    Text(
        label,
        style = MaterialTheme.typography.labelLarge,
        color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier
            .clip(RoundedCornerShape(corner))
            .background(if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHigh)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 9.dp)
    )
}

@Composable
private fun LeadStory(story: NewsStory, minutes: String, hours: String, days: String, now: String, locale: Locale, onClick: () -> Unit) {
    val ago = ago(story.publishedAtMs, minutes, hours, days, now)
    val interaction = remember { MutableInteractionSource() }
    val corner = expressiveCorner(interaction, LeadStoryCorner, LeadStoryActiveCorner)
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(corner))
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .hoverable(interaction)
            .clickable(interactionSource = interaction, indication = LocalIndication.current, role = Role.Button, onClick = onClick)
            .padding(StoryInset)
    ) {
        Box(
            Modifier.fillMaxWidth().height(LeadStoryHeight).clip(RoundedCornerShape(corner - StoryInset))
                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
        ) {
            if (story.imageUrl.isNotBlank()) {
                Artwork(story.imageUrl, Modifier.fillMaxSize(), cornerRadius = 0.dp)
            } else {
                Icon(LevyraIcons.Menu, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.align(Alignment.Center).size(40.dp))
            }
        }
        Column(
            Modifier.padding(start = 18.dp, end = 18.dp, top = 18.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                val name = story.source.trim()
                if (name.isNotEmpty()) {
                    Text(
                        name,
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = StorySourceInk,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.clip(CircleShape).background(storySourceTint(name)).padding(horizontal = 12.dp, vertical = 5.dp)
                    )
                }
                if (ago.isNotEmpty()) {
                    Text(ago, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                }
            }
            Text(
                story.title,
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.widthIn(max = LeadStoryTextWidth)
            )
        }
    }
}

@Composable
private fun StoryRow(story: NewsStory, ago: String, locale: Locale, modifier: Modifier, onClick: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val corner = expressiveCorner(interaction, StoryCardCorner, StoryCardActiveCorner)
    Row(
        modifier.clip(RoundedCornerShape(corner))
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .hoverable(interaction)
            .clickable(interactionSource = interaction, indication = LocalIndication.current, role = Role.Button, onClick = onClick)
            .padding(StoryRowPadding),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Box(
            Modifier.size(StoryThumb).clip(RoundedCornerShape(StoryThumbCorner))
                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
        ) {
            if (story.imageUrl.isNotBlank()) {
                Artwork(story.imageUrl, Modifier.fillMaxSize(), cornerRadius = 0.dp)
            } else {
                Icon(LevyraIcons.Menu, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.align(Alignment.Center).size(24.dp))
            }
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            val name = story.source.trim()
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (name.isNotEmpty()) Box(Modifier.size(8.dp).clip(CircleShape).background(storySourceTint(name)))
                Text(
                    storyByline(story, ago),
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                story.title,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                minLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

private fun storyByline(story: NewsStory, ago: String): String =
    listOf(story.source.trim(), ago).filter(String::isNotBlank).joinToString(" · ")

private val StorySourceTints = listOf(SectionTints.Lavender, SectionTints.Rose, SectionTints.Periwinkle, SectionTints.Amber, SectionTints.Sky)

private fun storySourceTint(source: String): Color =
    StorySourceTints[Math.floorMod(source.trim().lowercase().hashCode(), StorySourceTints.size)]

private val StorySourceInk = Color(0xFF1B1530)
private val LeadStoryHeight = 360.dp
private val LeadStoryCorner = 28.dp
private val LeadStoryActiveCorner = 18.dp
private val LeadStoryTextWidth = 760.dp
private val StoryInset = 6.dp
private val StoryCardCorner = 20.dp
private val StoryCardActiveCorner = 12.dp
private val StoryRowPadding = 10.dp
private val StoryThumb = 72.dp
private val StoryThumbCorner = 12.dp
private val ToggleChipCorner = 20.dp
private val ToggleChipSelectedCorner = 12.dp
private val StoryGridColumnGap = 8.dp
private val StoryGridRowGap = 8.dp

private fun ago(epochMs: Long, minutes: String, hours: String, days: String, now: String): String {
    if (epochMs <= 0L) return ""
    val elapsed = (System.currentTimeMillis() - epochMs).coerceAtLeast(0L) / 60_000L
    return when {
        elapsed < 1 -> now
        elapsed < 60 -> minutes.replace("{count}", "$elapsed")
        elapsed < 60 * 24 -> hours.replace("{count}", "${elapsed / 60}")
        else -> days.replace("{count}", "${elapsed / (60 * 24)}")
    }
}

private fun countryName(code: String, locale: Locale): String =
    Locale("", code).getDisplayCountry(locale).ifBlank { code }
