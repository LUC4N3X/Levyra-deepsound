package com.luc4n3x.levyra.ui.insights

import com.luc4n3x.levyra.ui.components.LevyraMediaTitle
import com.luc4n3x.levyra.ui.overlayScreenBottomPadding
import com.luc4n3x.levyra.ui.components.LevyraBackButton
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Receipt
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.compose.ui.draw.drawBehind
import com.luc4n3x.levyra.ui.glassBackdropSource
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import com.luc4n3x.levyra.data.LevyraArtworkCache
import com.luc4n3x.levyra.domain.ListeningInsightsActivityPoint
import com.luc4n3x.levyra.domain.ListeningInsightsArtist
import com.luc4n3x.levyra.domain.ListeningInsightsHistoryItem
import com.luc4n3x.levyra.domain.ListeningInsightsPeriod
import com.luc4n3x.levyra.domain.ListeningInsightsSnapshot
import com.luc4n3x.levyra.domain.ListeningInsightsTrack
import com.luc4n3x.levyra.ui.LocalAnimationsEnabled
import com.luc4n3x.levyra.ui.components.LevyraPressScale
import com.luc4n3x.levyra.ui.components.levyraPressable
import com.luc4n3x.levyra.ui.i18n.LevyraStrings
import com.luc4n3x.levyra.ui.i18n.LocalLevyraStrings
import com.luc4n3x.levyra.ui.theme.LevyraBlack
import com.luc4n3x.levyra.ui.theme.LevyraCyan
import com.luc4n3x.levyra.ui.theme.LevyraGlassBorder
import com.luc4n3x.levyra.ui.theme.LevyraInk
import com.luc4n3x.levyra.ui.theme.LevyraMuted
import com.luc4n3x.levyra.ui.theme.LevyraOnAccent
import com.luc4n3x.levyra.ui.theme.LevyraPanel
import com.luc4n3x.levyra.ui.theme.LevyraPanelSoft
import com.luc4n3x.levyra.ui.theme.LevyraPink
import com.luc4n3x.levyra.ui.theme.LevyraText
import com.luc4n3x.levyra.ui.theme.LevyraTypeRhythm
import com.luc4n3x.levyra.ui.theme.LevyraViolet
import java.text.NumberFormat
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale
import kotlin.math.max
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.layout.RowScope
import androidx.compose.material3.MaterialTheme
import com.luc4n3x.levyra.ui.components.levyraExpressiveToggleCorner
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.toShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.foundation.layout.IntrinsicSize
import com.luc4n3x.levyra.ui.components.levyraGroupedGridShape

private val InsightsPeriods = ListeningInsightsPeriod.entries

@Composable
internal fun ListeningInsightsScreen(
    accent: Color,
    onPlayTrack: (ListeningInsightsTrack) -> Unit,
    onOpenArtist: (ListeningInsightsArtist) -> Unit,
    onOpenRecap: () -> Unit,
    onClose: () -> Unit,
    viewModel: ListeningInsightsViewModel = viewModel()
) {
    @Suppress("NAME_SHADOWING") val accent = LevyraCyan
    val state by viewModel.state.collectAsStateWithLifecycle()
    val strings = LocalLevyraStrings.current
    val locale = remember(strings.code) { Locale.forLanguageTag(strings.code) }
    val listState = rememberLazyListState()
    val keyboard = LocalSoftwareKeyboardController.current
    val animationsEnabled = LocalAnimationsEnabled.current
    val historyGroups = remember(state.history, locale) { groupHistory(state.history, locale, strings) }
    var receiptVisible by rememberSaveable { mutableStateOf(false) }
    var wrappedVisible by rememberSaveable { mutableStateOf(false) }
    val wrappedYear = remember { LocalDate.now().year }

    LaunchedEffect(viewModel) { viewModel.refresh() }

    BackHandler(enabled = state.searchVisible) {
        keyboard?.hide()
        viewModel.setSearchVisible(false)
    }

    val frost = com.luc4n3x.levyra.ui.theme.LevyraIsDefaultSkin
    val glass = com.luc4n3x.levyra.ui.rememberGlassBackdropState(frost && com.luc4n3x.levyra.ui.rememberGlassBlurAllowed())
    val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(LevyraInk, LevyraBlack)))
    ) {
        LazyColumn(
            state = listState,
            modifier = if (frost) Modifier.fillMaxSize().glassBackdropSource(glass) else Modifier.fillMaxSize().statusBarsPadding(),
            contentPadding = PaddingValues(top = if (frost) statusTop else 0.dp, bottom = overlayScreenBottomPadding())
        ) {
            item(key = "insights-header", contentType = "header") {
                InsightsHeader(
                    strings = strings,
                    accent = accent,
                    onOpenRecap = onOpenRecap,
                    onClose = onClose
                )
            }
            item(key = "insights-periods", contentType = "periods") {
                InsightsPeriodSelector(
                    selected = state.period,
                    strings = strings,
                    accent = accent,
                    onSelect = viewModel::selectPeriod
                )
            }
            if (!state.snapshot.hasSignal) {
                insightsStateItems(state, strings, accent, onRetry = viewModel::refresh)
            } else {
                insightsSignalContent(
                    snapshot = state.snapshot,
                    strings = strings,
                    locale = locale,
                    accent = accent,
                    animationsEnabled = animationsEnabled,
                    onPlayTrack = onPlayTrack,
                    onOpenArtist = onOpenArtist,
                    wrappedYear = wrappedYear,
                    onOpenReceipt = { receiptVisible = true },
                    onOpenWrapped = {
                        wrappedVisible = true
                    }
                )
                insightsHistoryItems(
                    state = state,
                    historyGroups = historyGroups,
                    strings = strings,
                    locale = locale,
                    accent = accent,
                    animationsEnabled = animationsEnabled,
                    onOpenSearch = { viewModel.setSearchVisible(true) },
                    onCloseSearch = {
                        keyboard?.hide()
                        viewModel.setSearchVisible(false)
                    },
                    onQueryChange = viewModel::setQuery,
                    onPlayTrack = onPlayTrack,
                    onLoadMore = viewModel::loadMoreHistory
                )
            }
        }
        if (frost) com.luc4n3x.levyra.ui.components.LevyraScrolledTopBar(glass, listState)
        if (receiptVisible) {
            ListeningReceiptSheet(
                state = state,
                accent = accent,
                onSelectPeriod = viewModel::selectPeriod,
                onDismiss = { receiptVisible = false }
            )
        }
        if (wrappedVisible) {
            com.luc4n3x.levyra.ui.rewind.RewindScreen(
                onClose = { wrappedVisible = false }
            )
        }
    }
}

private fun LazyListScope.insightsStateItems(
    state: ListeningInsightsUiState,
    strings: LevyraStrings,
    accent: Color,
    onRetry: () -> Unit
) {
    if (state.failed && !state.snapshot.hasSignal) {
        item(key = "insights-error", contentType = "state") {
            InsightsMessage(strings.insightsError, onRetry = onRetry)
        }
    } else if (state.loading && !state.snapshot.hasSignal) {
        item(key = "insights-loading", contentType = "state") {
            Box(Modifier.fillMaxWidth().height(280.dp), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = accent, strokeWidth = 2.dp, modifier = Modifier.size(30.dp))
            }
        }
    } else if (!state.snapshot.hasSignal) {
        item(key = "insights-empty", contentType = "state") {
            InsightsEmpty(strings.insightsEmpty, accent)
        }
    }
}

private fun LazyListScope.insightsSignalContent(
    snapshot: ListeningInsightsSnapshot,
    strings: LevyraStrings,
    locale: Locale,
    accent: Color,
    animationsEnabled: Boolean,
    onPlayTrack: (ListeningInsightsTrack) -> Unit,
    onOpenArtist: (ListeningInsightsArtist) -> Unit,
    wrappedYear: Int,
    onOpenReceipt: () -> Unit,
    onOpenWrapped: () -> Unit
) {
    item(key = "insights-hero", contentType = "hero") {
        AnimatedContent(
            targetState = snapshot,
            transitionSpec = {
                if (animationsEnabled) {
                    fadeIn(tween(260)) togetherWith fadeOut(tween(160))
                } else {
                    fadeIn(snap()) togetherWith fadeOut(snap())
                }
            },
            label = "insights-period-content"
        ) { currentSnapshot ->
            InsightsHero(currentSnapshot, strings, locale, accent)
        }
    }
    item(key = "insights-receipt", contentType = "receipt") {
        ListeningShareEntries(strings, accent, wrappedYear, onOpenWrapped, onOpenReceipt)
    }
    item(key = "insights-metrics", contentType = "metrics") {
        InsightsMetricRibbon(snapshot, strings, locale, accent)
    }
    item(key = "insights-activity-title", contentType = "section-title") {
        InsightsSectionTitle(strings.insightsActivity, Icons.Rounded.BarChart, accent)
    }
    item(key = "insights-activity", contentType = "chart") {
        InsightsActivityChart(snapshot, strings, locale, accent)
    }
    item(key = "insights-rhythm-title", contentType = "section-title") {
        InsightsSectionTitle(strings.insightsRhythm, Icons.Rounded.Equalizer, LevyraViolet)
    }
    item(key = "insights-rhythm", contentType = "rhythm") {
        InsightsRhythm(snapshot, strings, locale, accent)
    }
    if (snapshot.sessions.hasSignal) {
        item(key = "insights-sessions-title", contentType = "section-title") {
            InsightsSessionsHeader(strings, accent)
        }
        item(key = "insights-sessions", contentType = "sessions") {
            InsightsSessionsCard(snapshot.sessions, strings, locale, accent)
        }
    }
    if (snapshot.topArtists.isNotEmpty()) {
        item(key = "insights-artists-title", contentType = "section-title") {
            InsightsSectionTitle(strings.topArtistsTitle, Icons.Rounded.AutoAwesome, LevyraPink)
        }
        item(key = "insights-artists", contentType = "artists") {
            TopArtistsRail(snapshot.topArtists, strings, locale, accent, onOpenArtist)
        }
    }
    if (snapshot.genres.hasSignal) {
        item(key = "insights-genres-title", contentType = "section-title") {
            InsightsGenresHeader(strings)
        }
        item(key = "insights-genres", contentType = "genres") {
            InsightsGenresCard(snapshot.genres, snapshot.period, strings, locale, accent)
        }
    }
    item(key = "insights-discovery", contentType = "discovery") {
        DiscoveryStory(snapshot, strings, locale, accent)
    }
    if (snapshot.topTracks.isNotEmpty()) {
        item(key = "insights-tracks-title", contentType = "section-title") {
            InsightsSectionTitle(strings.topTracksTitle, Icons.Rounded.ArrowUpward, accent)
        }
        itemsIndexed(
            items = snapshot.topTracks,
            key = { _, track -> "top-${track.trackId.ifBlank { "${track.title}|${track.artist}" }}" },
            contentType = { _, _ -> "top-track" }
        ) { index, track ->
            TopTrackRow(index, track, strings, locale, accent, onPlayTrack)
        }
    }
}

private fun LazyListScope.insightsHistoryItems(
    state: ListeningInsightsUiState,
    historyGroups: List<HistoryGroup>,
    strings: LevyraStrings,
    locale: Locale,
    accent: Color,
    animationsEnabled: Boolean,
    onOpenSearch: () -> Unit,
    onCloseSearch: () -> Unit,
    onQueryChange: (String) -> Unit,
    onPlayTrack: (ListeningInsightsTrack) -> Unit,
    onLoadMore: () -> Unit
) {
    item(key = "insights-history-title", contentType = "section-title") {
        HistoryHeading(
            strings = strings,
            searchVisible = state.searchVisible,
            onSearch = onOpenSearch
        )
    }
    item(key = "insights-history-search", contentType = "search") {
        AnimatedVisibility(
            visible = state.searchVisible,
            enter = fadeIn(if (animationsEnabled) tween() else snap()),
            exit = fadeOut(if (animationsEnabled) tween() else snap())
        ) {
            HistorySearch(
                value = state.query,
                hint = strings.insightsSearchHistory,
                closeLabel = strings.close,
                onValueChange = onQueryChange,
                onClose = onCloseSearch
            )
        }
    }
    historyGroups.forEach { group ->
        item(key = "history-group-${group.key}", contentType = "history-group") {
            Text(
                text = group.label,
                color = LevyraMuted,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(start = 22.dp, end = 22.dp, top = 18.dp, bottom = 8.dp)
            )
        }
        itemsIndexed(
            items = group.items,
            key = { _, item -> "history-${item.id}" },
            contentType = { _, _ -> "history-track" }
        ) { index, item ->
            HistoryTrackRow(
                item = item,
                locale = locale,
                strings = strings,
                accent = accent,
                drawDivider = index < group.items.lastIndex,
                onClick = { onPlayTrack(item.track) }
            )
        }
    }
    if (state.historyLoading) {
        item(key = "history-loading", contentType = "history-loading") {
            Box(Modifier.fillMaxWidth().height(64.dp), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = accent, strokeWidth = 2.dp, modifier = Modifier.size(24.dp))
            }
        }
    } else if (state.hasMoreHistory) {
        item(key = "history-more", contentType = "history-more") {
            LaunchedEffect(state.history.size) { onLoadMore() }
            Text(
                text = strings.insightsLoadMore,
                color = accent,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onLoadMore() }
                    .padding(22.dp)
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun InsightsHeader(
    strings: LevyraStrings,
    accent: Color,
    onOpenRecap: () -> Unit,
    onClose: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val titleText = strings.listeningInsights.trim()
    val firstLine = titleText.substringBefore(' ')
    val restLine = titleText.substringAfter(' ', "").trim()
    val titleStyle = MaterialTheme.typography.displaySmall.copy(
        fontWeight = FontWeight.Black,
        letterSpacing = (-1).sp,
        lineHeight = 40.sp
    )
    val glass = IconButtonDefaults.filledTonalIconButtonColors(
        containerColor = scheme.surfaceContainerHigh.copy(alpha = 0.7f),
        contentColor = scheme.onSurface
    )
    Row(
        modifier = Modifier.fillMaxWidth().padding(start = 20.dp, end = 16.dp, top = 10.dp, bottom = 6.dp),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Column(Modifier.weight(1f).padding(top = 2.dp).semantics(mergeDescendants = true) { heading() }) {
            Text(firstLine, style = titleStyle, color = LevyraText, maxLines = 2, autoSize = TextAutoSize.StepBased(minFontSize = 20.sp, maxFontSize = 38.sp), overflow = TextOverflow.Ellipsis)
            if (restLine.isNotEmpty()) {
                Text(restLine, style = titleStyle, color = accent, maxLines = 2, autoSize = TextAutoSize.StepBased(minFontSize = 20.sp, maxFontSize = 38.sp), overflow = TextOverflow.Ellipsis)
            }
            Text(
                strings.listeningInsightsSubtitle,
                color = LevyraMuted,
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 6.dp)
            )
        }
        Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(8.dp)) {
            FilledTonalIconButton(
                onClick = onClose,
                shapes = IconButtonDefaults.shapes(),
                colors = IconButtonDefaults.filledTonalIconButtonColors(
                    containerColor = accent.copy(alpha = 0.18f),
                    contentColor = accent
                ),
                modifier = Modifier.size(48.dp)
            ) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = strings.back) }
            FilledTonalIconButton(
                onClick = onOpenRecap,
                shapes = IconButtonDefaults.shapes(),
                colors = glass,
                modifier = Modifier.size(48.dp)
            ) { Icon(Icons.Rounded.History, contentDescription = strings.openRecap) }
        }
    }
}

@Composable
internal fun InsightsPeriodSelector(
    selected: ListeningInsightsPeriod,
    strings: LevyraStrings,
    accent: Color,
    onSelect: (ListeningInsightsPeriod) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        InsightsPeriods.forEach { period ->
            InsightsPeriodSegment(
                label = periodLongLabel(period, strings),
                active = period == selected,
                accent = accent,
                onClick = { onSelect(period) }
            )
        }
    }
}

@Composable
private fun RowScope.InsightsPeriodSegment(
    label: String,
    active: Boolean,
    accent: Color,
    onClick: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(InsightsSegmentHeight / 2)
    val container by animateColorAsState(
        targetValue = if (active) accent else scheme.surfaceContainerHigh.copy(alpha = 0.6f),
        label = "insights-period-container"
    )
    Box(
        modifier = Modifier
            .weight(1f)
            .height(InsightsSegmentHeight)
            .clip(shape)
            .background(container)
            .levyraPressable(
                onClick = onClick,
                pressedScale = LevyraPressScale.Control,
                role = Role.Tab,
                onClickLabel = label
            )
            .semantics { this.selected = active },
        contentAlignment = Alignment.Center
    ) {
        Text(
            label,
            color = if (active) Color(0xFF07080C) else scheme.onSurfaceVariant,
            fontSize = 12.sp,
            fontWeight = if (active) FontWeight.Black else FontWeight.SemiBold,
            letterSpacing = 0.4.sp,
            maxLines = 1
        )
    }
}

private val InsightsSegmentHeight = 46.dp

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun InsightsHero(
    snapshot: ListeningInsightsSnapshot,
    strings: LevyraStrings,
    locale: Locale,
    accent: Color
) {
    val context = LocalContext.current
    val number = remember(locale) { NumberFormat.getIntegerInstance(locale) }
    val artwork = snapshot.topTracks.map { it.artworkUrl }.filter(String::isNotBlank).distinct().take(3)
    val fontScale = LocalDensity.current.fontScale
    val heroHeight = (244f + ((fontScale - 1f).coerceAtLeast(0f) * 72f)).dp
    val isAllTime = snapshot.period == ListeningInsightsPeriod.AllTime

    val animate = LocalAnimationsEnabled.current
    val heroUrl = artwork.firstOrNull()
    val ink = remember { Color(0xFF07080C) }
    val baseTop = remember(accent) { lerp(LevyraViolet, ink, 0.78f) }
    val baseBottom = remember(accent) { lerp(accent, ink, 0.86f) }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 14.dp)
            .height(heroHeight)
            .clip(RoundedCornerShape(32.dp))
            .background(Brush.linearGradient(listOf(baseTop, baseBottom)))
    ) {
        val waveValues = remember(snapshot.activity) {
            val raw = snapshot.activity.map { it.listenedMs.toFloat() }
            val max = raw.maxOrNull() ?: 0f
            when {
                raw.size >= 2 && max > 0f -> raw.map { 0.12f + 0.88f * (it / max) }
                else -> listOf(0.35f, 0.6f, 0.45f, 0.85f, 0.55f, 0.7f, 0.4f)
            }
        }
        Box(
            Modifier.align(Alignment.BottomStart).fillMaxWidth().height(70.dp)
                .drawBehind { drawListeningWave(waveValues, accent) }
        )
        if (heroUrl != null) {
            val heroArtworkRequest = remember(context, heroUrl) {
                ImageRequest.Builder(context).data(LevyraArtworkCache.large(heroUrl)).crossfade(animate).build()
            }
            AsyncImage(
                model = heroArtworkRequest,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(22.dp)
                    .size(74.dp)
                    .clip(CircleShape)
                    .border(2.dp, accent.copy(alpha = 0.75f), CircleShape)
            )
        }
        Column(
            modifier = Modifier.fillMaxSize().padding(start = 24.dp, end = 24.dp, top = 22.dp, bottom = 78.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    periodLongLabel(snapshot.period, strings).uppercase(locale),
                    color = accent,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 1.3.sp
                )
                if (isAllTime) {
                    Surface(
                        color = accent.copy(alpha = 0.14f),
                        shape = CircleShape,
                        border = BorderStroke(1.dp, accent.copy(alpha = 0.28f))
                    ) {
                        Text(
                            text = strings.insightsLifetime,
                            color = accent,
                            fontSize = 8.5.sp,
                            fontWeight = FontWeight.Black,
                            letterSpacing = 0.8.sp,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                        )
                    }
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    formatInsightsDuration(snapshot.metrics.listenedMs, number, strings),
                    color = Color.White,
                    fontSize = 60.sp,
                    lineHeight = 62.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = (-2.4).sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    strings.insightsListened,
                    color = Color.White.copy(alpha = 0.7f),
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.4.sp
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                snapshot.metrics.trendPercent?.let { trend ->
                    Surface(color = trendColor(trend).copy(alpha = 0.16f), shape = CircleShape) {
                        Row(
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                if (trend >= 0) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
                                contentDescription = null,
                                tint = trendColor(trend),
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                (if (trend >= 0) "+" else "") + number.format(trend) + "%",
                                color = trendColor(trend),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Black
                            )
                        }
                    }
                    Text(strings.insightsPrevious, color = Color.White.copy(alpha = 0.7f), fontSize = 10.5.sp, fontWeight = FontWeight.Medium)
                }
            }
        }
    }
}

private fun DrawScope.drawListeningWave(values: List<Float>, accent: Color) {
    if (values.isEmpty()) return
    val w = size.width
    val h = size.height
    val baseY = h
    val amp = h * 0.82f
    val n = values.size
    fun pointAt(i: Int): Offset {
        val x = if (n == 1) w / 2f else w * i / (n - 1)
        return Offset(x, baseY - values[i].coerceIn(0f, 1f) * amp)
    }
    val line = Path().apply {
        moveTo(0f, pointAt(0).y)
        for (i in 0 until n - 1) {
            val p0 = pointAt(i)
            val p1 = pointAt(i + 1)
            val midX = (p0.x + p1.x) / 2f
            cubicTo(midX, p0.y, midX, p1.y, p1.x, p1.y)
        }
    }
    val fill = Path().apply {
        addPath(line)
        lineTo(w, baseY)
        lineTo(0f, baseY)
        close()
    }
    drawPath(fill, Brush.verticalGradient(listOf(accent.copy(alpha = 0.5f), accent.copy(alpha = 0.02f))))
    drawPath(line, accent.copy(alpha = 0.9f), style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round))
    for (i in 0 until n) {
        drawCircle(accent, radius = 3.5.dp.toPx(), center = pointAt(i))
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ListeningShareEntries(
    strings: LevyraStrings,
    accent: Color,
    year: Int,
    onOpenWrapped: () -> Unit,
    onOpenReceipt: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val wrappedTitle = "Levyra Rewind"
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min)
            .padding(horizontal = 20.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Column(
            modifier = Modifier
                .weight(1.15f)
                .fillMaxHeight()
                .clip(RoundedCornerShape(topStart = 28.dp, bottomStart = 28.dp, topEnd = 8.dp, bottomEnd = 8.dp))
                .background(Brush.linearGradient(listOf(Color(0xFF0B0C12), accent.copy(alpha = 0.55f).compositeOverDark())))
                .levyraPressable(onClick = onOpenWrapped, role = Role.Button, onClickLabel = wrappedTitle)
                .padding(horizontal = 18.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                year.toString(),
                color = Color.White,
                fontSize = 34.sp,
                lineHeight = 36.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = (-1.2).sp
            )
            Text(
                wrappedTitle,
                color = Color.White,
                fontSize = 11.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = 1.2.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                strings.wrappedTapToBegin,
                color = Color.White.copy(alpha = 0.72f),
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .clip(RoundedCornerShape(topStart = 8.dp, bottomStart = 8.dp, topEnd = 28.dp, bottomEnd = 28.dp))
                .background(scheme.surfaceContainerHigh)
                .levyraPressable(onClick = onOpenReceipt, role = Role.Button, onClickLabel = strings.receiptEntryTitle)
                .padding(horizontal = 16.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(MaterialShapes.Cookie7Sided.toShape())
                    .background(accent),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.Receipt, contentDescription = null, tint = Color(0xFF07080C), modifier = Modifier.size(20.dp))
            }
            Text(
                strings.receiptEntryTitle,
                color = LevyraText,
                fontSize = 14.sp,
                fontWeight = FontWeight.Black,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

private fun Color.compositeOverDark(): Color = compositeOver(Color(0xFF0B0C12))

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun InsightsMetricRibbon(
    snapshot: ListeningInsightsSnapshot,
    strings: LevyraStrings,
    locale: Locale,
    accent: Color
) {
    val number = remember(locale) { NumberFormat.getIntegerInstance(locale) }
    val scheme = MaterialTheme.colorScheme
    val tiles = listOf(
        InsightsTile(number.format(snapshot.metrics.countedPlays), strings.statPlays, scheme.primaryContainer, scheme.onPrimaryContainer, Icons.Rounded.PlayArrow, MaterialShapes.Cookie9Sided),
        InsightsTile(number.format(snapshot.metrics.distinctTracks), strings.songs, scheme.secondaryContainer, scheme.onSecondaryContainer, Icons.Rounded.MusicNote, MaterialShapes.Clover4Leaf),
        InsightsTile(number.format(snapshot.metrics.distinctArtists), strings.artists, scheme.tertiaryContainer, scheme.onTertiaryContainer, Icons.Rounded.Person, MaterialShapes.Sunny),
        InsightsTile("${number.format(snapshot.metrics.completionRate)}%", strings.pulseCompletion, scheme.surfaceContainerHighest, accent, Icons.Rounded.CheckCircle, MaterialShapes.Cookie7Sided)
    )
    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        tiles.chunked(2).forEach { pair ->
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                pair.forEach { tile ->
                    InsightsMetricTile(tile = tile, modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

private data class InsightsTile(
    val value: String,
    val label: String,
    val container: Color,
    val content: Color,
    val icon: androidx.compose.ui.graphics.vector.ImageVector,
    val badge: androidx.graphics.shapes.RoundedPolygon
)

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun InsightsMetricTile(tile: InsightsTile, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .heightIn(min = 118.dp)
            .clip(RoundedCornerShape(26.dp))
            .background(tile.container)
    ) {
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(14.dp)
                .size(36.dp)
                .clip(tile.badge.toShape())
                .background(tile.content.copy(alpha = 0.18f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(tile.icon, contentDescription = null, tint = tile.content, modifier = Modifier.size(20.dp))
        }
        Column(
            modifier = Modifier.align(Alignment.BottomStart).padding(horizontal = 18.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(1.dp)
        ) {
            Text(
                tile.value,
                color = tile.content,
                fontSize = 34.sp,
                lineHeight = 36.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = (-1.4).sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                tile.label,
                color = tile.content.copy(alpha = 0.78f),
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun insightsHeroArtworkShape(index: Int): Shape = when (index) {
    0 -> MaterialShapes.Cookie9Sided
    1 -> MaterialShapes.Clover4Leaf
    else -> MaterialShapes.Sunny
}.toShape()

@Composable
internal fun InsightsSectionTitle(title: String, icon: androidx.compose.ui.graphics.vector.ImageVector, accent: Color) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(start = 22.dp, end = 22.dp, top = 32.dp, bottom = 12.dp).semantics { heading() },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(9.dp)
    ) {
        Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(17.dp))
        Text(title, color = LevyraText, fontSize = 17.sp, fontWeight = FontWeight.Black)
    }
}

@Composable
private fun InsightsActivityChart(
    snapshot: ListeningInsightsSnapshot,
    strings: LevyraStrings,
    locale: Locale,
    accent: Color
) {
    val points = snapshot.activity
    val animations = LocalAnimationsEnabled.current
    var target by remember(snapshot.period) { mutableFloatStateOf(0f) }
    LaunchedEffect(snapshot.period) { target = 1f }
    val reveal by animateFloatAsState(
        targetValue = target,
        animationSpec = if (animations) tween(600, easing = FastOutSlowInEasing) else snap(),
        label = "insights-activity-reveal"
    )
    val maxValue = remember(points) { points.maxOfOrNull { it.listenedMs }?.coerceAtLeast(1L) ?: 1L }
    val isDay = snapshot.period == ListeningInsightsPeriod.Day

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .clip(RoundedCornerShape(28.dp))
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .padding(horizontal = 16.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        ActivityChartHeader(snapshot, strings, locale, accent)
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(144.dp)
                .semantics {
                    contentDescription = strings.insightsActivity
                }
        ) {
            if (points.isEmpty()) return@Canvas
            if (isDay) {
                drawHourlyBars(points, maxValue, reveal, accent)
            } else {
                drawTrendLine(points, maxValue, reveal, accent)
            }
        }
        ActivityLabels(snapshot.period, points, locale)
    }
}

@Composable
private fun ActivityChartHeader(
    snapshot: ListeningInsightsSnapshot,
    strings: LevyraStrings,
    locale: Locale,
    accent: Color
) {
    val isAllTime = snapshot.period == ListeningInsightsPeriod.AllTime
    val isDay = snapshot.period == ListeningInsightsPeriod.Day

    if (isAllTime && snapshot.detailedFromMs > 0L) {
        val detailedFrom = remember(snapshot.detailedFromMs, locale) {
            Instant.ofEpochMilli(snapshot.detailedFromMs).atZone(ZoneId.systemDefault()).toLocalDate()
                .format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(locale))
        }
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                strings.insightsDetailAvailable.format(detailedFrom),
                color = LevyraMuted,
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold
            )
            Surface(
                color = LevyraViolet.copy(alpha = 0.12f),
                shape = CircleShape,
                border = BorderStroke(1.dp, LevyraViolet.copy(alpha = 0.25f))
            ) {
                Text(
                    text = strings.insightsDetailedTimeline,
                    color = LevyraViolet,
                    fontSize = 8.5.sp,
                    fontWeight = FontWeight.Black,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                )
            }
        }
    } else if (snapshot.metrics.peakDayEpochMs > 0L) {
        val peakDate = remember(snapshot.metrics.peakDayEpochMs, locale, isDay) {
            if (isDay) {
                val time = Instant.ofEpochMilli(snapshot.metrics.peakDayEpochMs).atZone(ZoneId.systemDefault()).toLocalTime()
                time.format(DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT).withLocale(locale))
            } else {
                Instant.ofEpochMilli(snapshot.metrics.peakDayEpochMs).atZone(ZoneId.systemDefault()).toLocalDate()
                    .format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(locale))
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(strings.pulseProPeak, color = LevyraMuted, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
            Text(peakDate, color = accent, fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
        }
    }
}

private fun DrawScope.drawHourlyBars(
    points: List<ListeningInsightsActivityPoint>,
    maxValue: Long,
    reveal: Float,
    accent: Color
) {
    val slot = size.width / points.size
    val barWidth = (slot * 0.48f).coerceAtLeast(3f)
    points.forEachIndexed { index, point ->
        val fraction = (point.listenedMs.toFloat() / maxValue.toFloat()).coerceIn(0f, 1f)
        val hasActivity = fraction > 0f
        val minHeight = 3.dp.toPx()
        val barHeight = if (hasActivity) {
            max(barWidth * 1.1f, size.height * fraction) * reveal
        } else {
            minHeight * reveal
        }
        val barX = index * slot + (slot - barWidth) / 2f
        val barY = size.height - barHeight
        if (hasActivity) {
            drawRoundRect(
                brush = Brush.verticalGradient(
                    listOf(accent, LevyraViolet.copy(alpha = 0.55f)),
                    startY = barY,
                    endY = size.height
                ),
                topLeft = Offset(barX, barY),
                size = Size(barWidth, barHeight),
                cornerRadius = CornerRadius(barWidth / 2f)
            )
        } else {
            drawRoundRect(
                color = LevyraViolet.copy(alpha = 0.16f),
                topLeft = Offset(barX, barY),
                size = Size(barWidth, barHeight),
                cornerRadius = CornerRadius(barWidth / 2f)
            )
        }
    }
}

private fun DrawScope.drawTrendLine(
    points: List<ListeningInsightsActivityPoint>,
    maxValue: Long,
    reveal: Float,
    accent: Color
) {
    val step = if (points.size <= 1) size.width else size.width / (points.size - 1)
    val line = Path()
    val area = Path()
    points.forEachIndexed { index, point ->
        val x = index * step
        val fraction = point.listenedMs.toFloat() / maxValue.toFloat()
        val y = size.height - fraction * size.height * 0.86f * reveal
        if (index == 0) {
            line.moveTo(x, y)
            area.moveTo(x, size.height)
            area.lineTo(x, y)
        } else {
            line.lineTo(x, y)
            area.lineTo(x, y)
        }
    }
    area.lineTo(size.width, size.height)
    area.close()
    drawPath(area, Brush.verticalGradient(listOf(accent.copy(alpha = 0.28f), Color.Transparent)))
    drawPath(line, color = accent, style = Stroke(width = 3.2f, cap = StrokeCap.Round))
}

@Composable
private fun ActivityLabels(period: ListeningInsightsPeriod, points: List<ListeningInsightsActivityPoint>, locale: Locale) {
    if (points.isEmpty()) return
    val positions = listOf(0, points.lastIndex / 4, points.lastIndex / 2, points.lastIndex * 3 / 4, points.lastIndex).distinct()
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        positions.forEach { index ->
            val label = if (period == ListeningInsightsPeriod.Day) {
                val hour = Instant.ofEpochMilli(points[index].epochMs).atZone(ZoneId.systemDefault()).hour
                LocalTime.of(hour, 0)
                    .format(DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT).withLocale(locale))
            } else {
                val date = Instant.ofEpochMilli(points[index].epochMs).atZone(ZoneId.systemDefault()).toLocalDate()
                date.format(DateTimeFormatter.ofPattern(if (period == ListeningInsightsPeriod.AllTime) "MMM yy" else "d MMM", locale))
            }
            Text(label, color = LevyraMuted, fontSize = 9.5.sp, fontWeight = FontWeight.Medium)
        }
    }
}

@Composable
private fun InsightsRhythm(snapshot: ListeningInsightsSnapshot, strings: LevyraStrings, locale: Locale, accent: Color) {
    val peak = snapshot.metrics.peakHour
    val time = if (peak in 0..23) {
        LocalTime.of(peak, 0).format(DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT).withLocale(locale))
    } else {
        "--"
    }
    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp).clip(RoundedCornerShape(28.dp))
            .background(Brush.linearGradient(listOf(LevyraViolet.copy(alpha = 0.16f), MaterialTheme.colorScheme.surfaceContainer)))
            .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(15.dp)
    ) {
        Text(
            strings.insightsActiveAround.format(time),
            color = LevyraText,
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold
        )
        RhythmCanvas(snapshot.hourBuckets, peak, accent, snapshot.period)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            listOf(0, 6, 12, 18, 23).forEach { hour ->
                Text(hour.toString().padStart(2, '0'), color = if (hour == peak) accent else LevyraMuted, fontSize = 9.sp)
            }
        }
    }
}

@Composable
private fun RhythmCanvas(values: List<Long>, peakHour: Int, accent: Color, period: ListeningInsightsPeriod) {
    val animations = LocalAnimationsEnabled.current
    var target by remember(period) { mutableFloatStateOf(0f) }
    LaunchedEffect(period) { target = 1f }
    val reveal by animateFloatAsState(
        targetValue = target,
        animationSpec = if (animations) tween(600, easing = FastOutSlowInEasing) else snap(),
        label = "insights-rhythm-reveal"
    )
    val maxVal = remember(values) { values.maxOrNull()?.coerceAtLeast(1L) ?: 1L }
    Canvas(modifier = Modifier.fillMaxWidth().height(68.dp)) {
        if (values.isEmpty()) return@Canvas
        val slot = size.width / values.size
        val barWidth = slot * 0.44f
        values.forEachIndexed { hour, value ->
            val fraction = value.toFloat() / maxVal.toFloat()
            val height = max(3f, size.height * fraction) * reveal
            val isPeak = hour == peakHour
            drawRoundRect(
                color = if (isPeak) accent else LevyraViolet.copy(alpha = if (fraction > 0f) 0.52f else 0.16f),
                topLeft = Offset(hour * slot + (slot - barWidth) / 2f, size.height - height),
                size = Size(barWidth, height),
                cornerRadius = CornerRadius(barWidth / 2f)
            )
        }
    }
}

private fun artistInitials(name: String): String {
    val clean = name.trim()
    if (clean.isBlank()) return "♪"
    val words = clean.split("\\s+".toRegex()).filter { it.isNotBlank() }
    return when {
        words.size >= 2 -> "${words[0].first()}${words[1].first()}".uppercase(Locale.ROOT)
        clean.length >= 2 -> clean.take(2).uppercase(Locale.ROOT)
        else -> clean.uppercase(Locale.ROOT)
    }
}

@Composable
private fun ArtistAvatar(
    artist: ListeningInsightsArtist,
    size: Dp,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val shape = CircleShape
    val imageRequest = remember(context, artist.artworkUrl) {
        if (artist.artworkUrl.isNotBlank()) {
            ImageRequest.Builder(context)
                .data(LevyraArtworkCache.large(artist.artworkUrl))
                .crossfade(true)
                .build()
        } else null
    }

    Box(
        modifier = modifier
            .size(size)
            .clip(shape)
            .background(LevyraPanelSoft)
            .border(BorderStroke(1.5.dp, Color.White.copy(alpha = 0.12f)), shape),
        contentAlignment = Alignment.Center
    ) {
        if (imageRequest != null) {
            AsyncImage(
                model = imageRequest,
                contentDescription = artist.name,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            val palette = remember(artist.name) {
                val gradientPairs = listOf(
                    listOf(LevyraViolet, LevyraCyan),
                    listOf(LevyraPink, LevyraViolet),
                    listOf(LevyraCyan, LevyraPink),
                    listOf(Color(0xFF7928CA), Color(0xFFFF0080)),
                    listOf(Color(0xFF0070F3), Color(0xFF00DFD8)),
                    listOf(Color(0xFFFF416C), Color(0xFFFF4B2B))
                )
                gradientPairs[Math.floorMod(artist.name.hashCode(), gradientPairs.size)]
            }
            val initials = remember(artist.name) { artistInitials(artist.name) }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Brush.linearGradient(palette.map { it.copy(alpha = 0.45f) })),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = initials,
                    color = Color.White,
                    fontSize = (size.value * 0.32f).sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = (-0.5).sp
                )
            }
        }
    }
}

@Composable
private fun TopArtistsRail(
    artists: List<ListeningInsightsArtist>,
    strings: LevyraStrings,
    locale: Locale,
    accent: Color,
    onOpenArtist: (ListeningInsightsArtist) -> Unit
) {
    val number = remember(locale) { NumberFormat.getIntegerInstance(locale) }
    LazyRow(
        contentPadding = PaddingValues(horizontal = 20.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        itemsIndexed(artists, key = { _, artist -> "artist-${artist.identityKey}" }, contentType = { _, _ -> "ListeningInsightsScreen-artists" }) { index, artist ->
            Column(
                modifier = Modifier
                    .width(if (index == 0) 124.dp else 108.dp)
                    .levyraPressable(
                        onClick = { onOpenArtist(artist) },
                        pressedScale = LevyraPressScale.Tile,
                        role = Role.Button,
                        onClickLabel = artist.name
                    ),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(contentAlignment = Alignment.BottomEnd) {
                    ArtistAvatar(
                        artist = artist,
                        size = if (index == 0) 120.dp else 104.dp
                    )
                    Surface(
                        color = if (index < 3) accent else LevyraPanel,
                        shape = CircleShape,
                        border = BorderStroke(1.dp, LevyraGlassBorder),
                        modifier = Modifier.offset(x = 4.dp, y = 4.dp)
                    ) {
                        Text(
                            text = "${index + 1}",
                            color = if (index < 3) LevyraOnAccent else LevyraText,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Black,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                        )
                    }
                }
                Text(
                    artist.name,
                    color = LevyraText,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    "${number.format(artist.plays)} ${strings.statPlays}",
                    color = LevyraMuted,
                    fontSize = 10.sp,
                    maxLines = 1,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

@Composable
private fun DiscoveryStory(snapshot: ListeningInsightsSnapshot, strings: LevyraStrings, locale: Locale, accent: Color) {
    val number = remember(locale) { NumberFormat.getIntegerInstance(locale) }
    val count = snapshot.metrics.discoveryCount
    val discoveryDetail = strings.insightsNewTracks.format(number.format(count)) +
        if (snapshot.period == ListeningInsightsPeriod.AllTime) " - ${strings.recapActivityLast30Days}" else ""
    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 32.dp).clip(RoundedCornerShape(32.dp))
            .background(Brush.linearGradient(listOf(LevyraPink.copy(alpha = 0.18f), accent.copy(alpha = 0.11f), MaterialTheme.colorScheme.surfaceContainer)))
            .padding(horizontal = 21.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(strings.insightsDiscovery.uppercase(locale), color = LevyraPink, fontSize = 10.sp, fontWeight = FontWeight.Black, letterSpacing = 1.3.sp)
        Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("${number.format(snapshot.metrics.discoveryRate)}%", color = LevyraText, fontSize = 38.sp, fontWeight = FontWeight.Black, letterSpacing = (-1).sp)
            Text(strings.dnaDiscovery, color = LevyraMuted, fontSize = 11.sp, modifier = Modifier.padding(bottom = 7.dp))
        }
        Text(discoveryDetail, color = LevyraText, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun TopTrackRow(
    index: Int,
    track: ListeningInsightsTrack,
    strings: LevyraStrings,
    locale: Locale,
    accent: Color,
    onClick: (ListeningInsightsTrack) -> Unit
) {
    val number = remember(locale) { NumberFormat.getIntegerInstance(locale) }
    val context = LocalContext.current
    val imageRequest = remember(context, track.artworkUrl) {
        if (track.artworkUrl.isNotBlank()) {
            ImageRequest.Builder(context)
                .data(LevyraArtworkCache.small(track.artworkUrl))
                .crossfade(true)
                .build()
        } else null
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 3.dp)
            .clip(RoundedCornerShape(16.dp))
            .levyraPressable(
                onClick = { onClick(track) },
                pressedScale = LevyraPressScale.Row,
                role = Role.Button,
                onClickLabel = track.title
            )
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            number.format(index + 1),
            color = if (index < 3) accent else LevyraMuted,
            fontSize = 17.sp,
            fontWeight = FontWeight.Black,
            textAlign = TextAlign.Center,
            modifier = Modifier.width(28.dp)
        )
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(LevyraPanelSoft),
            contentAlignment = Alignment.Center
        ) {
            if (imageRequest != null) {
                AsyncImage(
                    model = imageRequest,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Icon(
                    imageVector = Icons.Rounded.Equalizer,
                    contentDescription = null,
                    tint = LevyraMuted,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(start = 12.dp, end = 8.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            LevyraMediaTitle(
                track.title,
                color = LevyraText,
                fontSize = 13.5.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                track.artist,
                color = LevyraMuted,
                fontSize = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Column(horizontalAlignment = Alignment.End) {
            Text(
                formatInsightsDuration(track.listenedMs, number, strings),
                color = LevyraText,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold
            )
            Text(
                "${number.format(track.plays)} ${strings.statPlays}",
                color = LevyraMuted,
                fontSize = 9.sp
            )
        }
    }
}

@Composable
private fun HistoryHeading(strings: LevyraStrings, searchVisible: Boolean, onSearch: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(start = 22.dp, end = 12.dp, top = 32.dp, bottom = 8.dp).semantics { heading() },
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(strings.insightsHistory, color = LevyraText, fontSize = 22.sp, fontWeight = FontWeight.Black, modifier = Modifier.weight(1f))
        if (!searchVisible) {
            IconButton(onClick = onSearch) {
                Icon(Icons.Rounded.Search, contentDescription = strings.insightsSearchHistory, tint = LevyraMuted)
            }
        }
    }
}

@Composable
private fun HistorySearch(
    value: String,
    hint: String,
    closeLabel: String,
    onValueChange: (String) -> Unit,
    onClose: () -> Unit
) {
    val focus = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    LaunchedEffect(Unit) { focus.requestFocus() }
    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        singleLine = true,
        textStyle = TextStyle(color = LevyraText, fontSize = 14.sp, fontWeight = FontWeight.Medium),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { keyboard?.hide() }),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 8.dp)
            .height(50.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(LevyraPanel.copy(alpha = 0.78f))
            .border(BorderStroke(1.dp, LevyraCyan.copy(alpha = 0.32f)), RoundedCornerShape(16.dp))
            .focusRequester(focus),
        decorationBox = { inner ->
            Row(Modifier.fillMaxSize().padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Search, contentDescription = null, tint = LevyraMuted, modifier = Modifier.size(18.dp))
                Box(Modifier.weight(1f).padding(horizontal = 10.dp)) {
                    if (value.isEmpty()) Text(hint, color = LevyraMuted, fontSize = 13.5.sp)
                    inner()
                }
                IconButton(onClick = onClose, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.Rounded.Close, contentDescription = closeLabel, tint = LevyraMuted, modifier = Modifier.size(18.dp))
                }
            }
        }
    )
}

@Composable
private fun HistoryTrackRow(
    item: ListeningInsightsHistoryItem,
    locale: Locale,
    strings: LevyraStrings,
    accent: Color,
    drawDivider: Boolean,
    onClick: () -> Unit
) {
    val context = LocalContext.current
    val time = remember(item.startedAt, locale) {
        Instant.ofEpochMilli(item.startedAt).atZone(ZoneId.systemDefault()).toLocalTime()
            .format(DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT).withLocale(locale))
    }
    val number = remember(locale) { NumberFormat.getIntegerInstance(locale) }
    val imageRequest = remember(context, item.track.artworkUrl) {
        if (item.track.artworkUrl.isNotBlank()) {
            ImageRequest.Builder(context)
                .data(LevyraArtworkCache.small(item.track.artworkUrl))
                .crossfade(true)
                .build()
        } else null
    }

    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .levyraPressable(
                    onClick = onClick,
                    pressedScale = LevyraPressScale.Row,
                    role = Role.Button,
                    onClickLabel = item.track.title
                )
                .padding(vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(LevyraPanelSoft),
                contentAlignment = Alignment.Center
            ) {
                if (imageRequest != null) {
                    AsyncImage(
                        model = imageRequest,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Icon(
                        imageVector = Icons.Rounded.Equalizer,
                        contentDescription = null,
                        tint = LevyraMuted,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(start = 12.dp, end = 8.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                LevyraMediaTitle(
                    item.track.title,
                    color = LevyraText,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    item.track.artist,
                    color = LevyraMuted,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(time, color = LevyraMuted, fontSize = 10.sp, fontWeight = FontWeight.Medium)
                Text(
                    formatInsightsDuration(item.listenedMs, number, strings),
                    color = if (item.completed) accent else LevyraMuted,
                    fontSize = 9.5.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
        if (drawDivider) Box(Modifier.fillMaxWidth().padding(start = 58.dp).height(1.dp).background(LevyraGlassBorder))
    }
}

@Composable
private fun InsightsMessage(message: String, onRetry: () -> Unit) {
    Text(
        text = message,
        color = LevyraMuted,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth().padding(48.dp).levyraPressable(onClick = onRetry, role = Role.Button)
    )
}

@Composable
private fun InsightsEmpty(message: String, accent: Color) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 40.dp, vertical = 72.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        Box(Modifier.size(86.dp).clip(CircleShape).background(accent.copy(alpha = 0.12f)), contentAlignment = Alignment.Center) {
            Icon(Icons.Rounded.Equalizer, contentDescription = null, tint = accent, modifier = Modifier.size(34.dp))
        }
        Text(
            message,
            color = LevyraText,
            fontSize = 19.sp,
            lineHeight = LevyraTypeRhythm.lineHeight(19.sp),
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center
        )
    }
}

private data class HistoryGroup(val key: String, val label: String, val items: List<ListeningInsightsHistoryItem>)

private fun groupHistory(items: List<ListeningInsightsHistoryItem>, locale: Locale, strings: LevyraStrings): List<HistoryGroup> {
    val zone = ZoneId.systemDefault()
    val today = LocalDate.now(zone)
    val byDay = items.groupBy { Instant.ofEpochMilli(it.startedAt).atZone(zone).toLocalDate() }
    val longDate = DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(locale)
    val weekday = DateTimeFormatter.ofPattern("EEEE", locale)
    return byDay.map { (date, entries) ->
        val label = when (date) {
            today -> strings.insightsToday
            today.minusDays(1) -> strings.insightsYesterday
            else -> if (date >= today.minusDays(6)) date.format(weekday).replaceFirstChar { it.titlecase(locale) } else date.format(longDate)
        }
        HistoryGroup(date.toString(), label, entries)
    }
}

internal fun periodLongLabel(period: ListeningInsightsPeriod, strings: LevyraStrings): String = when (period) {
    ListeningInsightsPeriod.Day -> strings.insightsPeriod24h
    ListeningInsightsPeriod.Week -> strings.insightsPeriod7d
    ListeningInsightsPeriod.Month -> strings.insightsPeriod30d
    ListeningInsightsPeriod.HalfYear -> strings.insightsPeriod6m
    ListeningInsightsPeriod.AllTime -> strings.insightsPeriodAll
}

internal fun formatInsightsDuration(value: Long, number: NumberFormat, strings: LevyraStrings): String {
    val totalMinutes = value.coerceAtLeast(0L) / 60_000L
    val hours = totalMinutes / 60L
    val minutes = totalMinutes % 60L
    return if (hours > 0L) {
        "${number.format(hours)}${strings.recapUnitHours} ${number.format(minutes)}${strings.recapUnitMinutes}"
    } else {
        "${number.format(minutes)}${strings.recapUnitMinutes}"
    }
}

internal fun trendColor(trend: Int): Color = if (trend >= 0) LevyraCyan else Color(0xFFFF6B7A)
