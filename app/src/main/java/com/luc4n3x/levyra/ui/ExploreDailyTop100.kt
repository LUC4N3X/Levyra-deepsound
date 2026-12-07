package com.luc4n3x.levyra.ui

import androidx.compose.material.icons.rounded.Equalizer
import com.luc4n3x.levyra.ui.components.LevyraMediaTitle
import android.text.format.DateFormat
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.luc4n3x.levyra.data.apple.AppleCityChart
import com.luc4n3x.levyra.domain.Track
import com.luc4n3x.levyra.ui.components.LevyraPressScale
import com.luc4n3x.levyra.ui.components.LevyraSectionHeader
import com.luc4n3x.levyra.ui.components.levyraPressable
import com.luc4n3x.levyra.ui.i18n.DailyTop100Copy
import com.luc4n3x.levyra.ui.i18n.LocalLevyraStrings
import com.luc4n3x.levyra.ui.i18n.cityChartsCopy
import com.luc4n3x.levyra.ui.i18n.dailyTop100Copy
import com.luc4n3x.levyra.ui.i18n.dailyTop100Mark
import com.luc4n3x.levyra.ui.theme.LevyraHomeDesign
import com.luc4n3x.levyra.viewmodel.DailyChartRef
import com.luc4n3x.levyra.viewmodel.DailyTop100ChartUiState
import com.luc4n3x.levyra.viewmodel.DailyTop100ViewModel
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

internal val Top100CoverSize = 164.dp
internal val Top100CoverCorner = 24.dp
private val Top100HeroSkylineHeight = 196.dp
private const val HUE_SLOTS = 12

@Immutable
internal data class Top100Palette(val canvas: Color, val ink: Color, val accent: Color, val glyph: Color)

internal fun dailyTop100HueSlots(ids: List<String>): List<Int> {
    val taken = HashSet<Int>()
    return ids.map { id ->
        var slot = Math.floorMod(id.hashCode(), HUE_SLOTS)
        if (taken.size < HUE_SLOTS) while (!taken.add(slot)) slot = (slot + 1) % HUE_SLOTS
        slot
    }
}

@Suppress("ComplexMethod", "CognitiveComplexMethod")
@Composable
internal fun ExploreDailyTop100(
    storefront: String,
    onPlay: (List<Track>, Track) -> Unit,
    onTrackActions: (Track) -> Unit,
    modifier: Modifier = Modifier
) {
    val viewModel = viewModel<DailyTop100ViewModel>()
    val state by viewModel.state.collectAsStateWithLifecycle()
    val strings = LocalLevyraStrings.current
    val copy = remember(strings.code) { dailyTop100Copy(strings.code) }
    val mark = remember(strings.code) { dailyTop100Mark(strings.code) }
    LaunchedEffect(storefront, strings.code) {
        viewModel.load(storefront, strings.code)
    }
    val date = rememberTop100Date(strings.code)
    val charts = state.charts
    val slots = remember(charts) { dailyTop100HueSlots(charts.map { it.playlistId }) }
    if (charts.isNotEmpty() && com.luc4n3x.levyra.ui.theme.LevyraIsAtelier) {
        AtelierTop100Shelf(charts, slots, copy, date) { chart -> viewModel.open(DailyChartRef.Country(chart)) }
    } else if (charts.isNotEmpty() && com.luc4n3x.levyra.ui.theme.LevyraIsYouTubeMusic) {
        YouTubeMusicTop100Shelf(charts, slots, copy, date, modifier) { chart -> viewModel.open(DailyChartRef.Country(chart)) }
    } else if (charts.isNotEmpty()) {
        Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(exploreHeaderGap())) {
            if (com.luc4n3x.levyra.ui.theme.LevyraIsMono) {
                MonoSectionHeader(copy.title, overline = com.luc4n3x.levyra.ui.i18n.LevyraMonoHomeStrings.forCode(strings.code).chartsOverline)
            } else if (com.luc4n3x.levyra.ui.theme.LevyraIsTorque) {
                SkinSectionTitle(copy.title, TorqueGutter)
            } else {
                LevyraSectionHeader(
                    title = copy.title,
                    subtitle = exploreOverline(com.luc4n3x.levyra.ui.i18n.HomeSubtitle.ChartMarket, copy.subtitle),
                    modifier = Modifier.padding(horizontal = LevyraHomeDesign.HorizontalInset),
                    leadingIcon = exploreHeaderIcon(androidx.compose.material.icons.Icons.Rounded.Equalizer),
                    leadingSeed = com.luc4n3x.levyra.ui.components.LevyraPastelAmber
                )
            }
            val chartRow = rememberLazyListState()
            val roll = LocalAnimationsEnabled.current
            LazyRow(
                state = chartRow,
                contentPadding = PaddingValues(horizontal = LevyraHomeDesign.HorizontalInset),
                horizontalArrangement = Arrangement.spacedBy(if (com.luc4n3x.levyra.ui.components.levyraCalmHome) LevyraHomeDesign.ShelfItemGap else 12.dp)
            ) {
                itemsIndexed(charts, key = { _, chart -> chart.playlistId }, contentType = { _, _ -> "daily-top-100" }) { index, chart ->
                    val label = chartLabel(DailyChartRef.Country(chart), copy)
                    if (com.luc4n3x.levyra.ui.theme.LevyraIsMono) {
                        MonoTop100Cover(
                            label, date, slots[index], chart.global, Top100CoverSize,
                            Modifier.semantics(mergeDescendants = true) { contentDescription = "${copy.title}, $label" }
                                .levyraPressable(onClick = { viewModel.open(DailyChartRef.Country(chart)) }, role = Role.Button, pressedScale = LevyraPressScale.Tile)
                        )
                        return@itemsIndexed
                    }
                    if (com.luc4n3x.levyra.ui.theme.LevyraIsIvory) {
                        IvoryTop100Card(
                            label, date, chart.global,
                            Modifier.size(TorqueTop100Size)
                                .semantics(mergeDescendants = true) { contentDescription = "${copy.title}, $label" }
                                .levyraPressable(onClick = { viewModel.open(DailyChartRef.Country(chart)) }, role = Role.Button, pressedScale = LevyraPressScale.Tile)
                        )
                        return@itemsIndexed
                    }
                    if (com.luc4n3x.levyra.ui.theme.LevyraIsTorque) {
                        TorqueTop100Card(
                            label, date, chart.global,
                            Modifier.size(TorqueTop100Size)
                                .semantics(mergeDescendants = true) { contentDescription = "${copy.title}, $label" }
                                .levyraPressable(onClick = { viewModel.open(DailyChartRef.Country(chart)) }, role = Role.Button, pressedScale = LevyraPressScale.Tile)
                        )
                        return@itemsIndexed
                    }
                    if (LevyraIsPrismOnly) {
                        PrismTop100Card(
                            label, date, slots[index], chart.global,
                            Modifier.size(Top100CoverSize)
                                .semantics(mergeDescendants = true) { contentDescription = "${copy.title}, $label" }
                                .levyraPressable(onClick = { viewModel.open(DailyChartRef.Country(chart)) }, role = Role.Button, pressedScale = LevyraPressScale.Tile)
                        )
                        return@itemsIndexed
                    }
                    if (com.luc4n3x.levyra.ui.theme.LevyraIsSpotify) {
                        SpotifyTop100Card(label, copy.title, copy.subtitle, slots[index], chart.global) { viewModel.open(DailyChartRef.Country(chart)) }
                        return@itemsIndexed
                    }
                    if (com.luc4n3x.levyra.ui.theme.LevyraIsDefaultSkin) {
                        DefaultTop100Card(
                            label, date, mark, chart.global, slots[index],
                            Modifier.size(DefaultTop100Width, Top100CoverSize)
                                .semantics(mergeDescendants = true) { contentDescription = "${copy.title}, $label" }
                                .levyraPressable(onClick = { viewModel.open(DailyChartRef.Country(chart)) }, role = Role.Button, pressedScale = LevyraPressScale.Tile),
                            travel = if (roll) {{ chartRow.itemTravel(index) }} else NoChartTravel
                        )
                        return@itemsIndexed
                    }
                    Top100Cover(
                        label = label,
                        date = date,
                        palette = rememberTop100Palette(chart.global, slots[index]),
                        glyph = coverShapes()[slots[index] % 4],
                        rotation = slots[index] * 15f,
                        modifier = Modifier
                            .size(Top100CoverSize)
                            .semantics(mergeDescendants = true) { contentDescription = "${copy.title}, $label" }
                            .levyraPressable(onClick = { viewModel.open(DailyChartRef.Country(chart)) }, role = Role.Button, pressedScale = LevyraPressScale.Tile)
                    )
                }
            }
        }
    }
    DailyChartDialog(cities = false, onPlay = onPlay, onTrackActions = onTrackActions)
}

@Composable
internal fun DailyChartDialog(
    cities: Boolean,
    onPlay: (List<Track>, Track) -> Unit,
    onTrackActions: (Track) -> Unit
) {
    val viewModel = viewModel<DailyTop100ViewModel>()
    val state by viewModel.state.collectAsStateWithLifecycle()
    val open = state.open?.takeIf { it.chart is DailyChartRef.City == cities } ?: return
    val strings = LocalLevyraStrings.current
    val copy = remember(strings.code) { dailyTop100Copy(strings.code) }
    val date = rememberTop100Date(strings.code)
    val ids = remember(state.charts, state.cities, cities) {
        if (cities) state.cities.map { it.playlistId } else state.charts.map { it.playlistId }
    }
    val slot = remember(ids, open.chart.playlistId) {
        dailyTop100HueSlots(ids).getOrNull(ids.indexOf(open.chart.playlistId)) ?: dailyTop100HueSlots(listOf(open.chart.playlistId)).first()
    }
    val label = chartLabel(open.chart, copy)
    val chartTrackActions: (Track) -> Unit = { track ->
        viewModel.close()
        onTrackActions(track)
    }
    Dialog(
        onDismissRequest = viewModel::close,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        val city = (open.chart as? DailyChartRef.City)?.chart
        val screenCopy = if (city != null) copy.copy(title = remember(strings.code) { cityChartsCopy(strings.code) }.title) else copy
        DailyChartScreen(
            open, label, date, slot, city, copy, screenCopy,
            viewModel::close, viewModel::retry, onPlay, chartTrackActions
        )
    }
}

@Composable
private fun DailyChartScreen(
    open: DailyTop100ChartUiState,
    label: String,
    date: String,
    slot: Int,
    city: AppleCityChart?,
    copy: DailyTop100Copy,
    screenCopy: DailyTop100Copy,
    onBack: () -> Unit,
    onRetry: () -> Unit,
    onPlay: (List<Track>, Track) -> Unit,
    onTrackActions: (Track) -> Unit
) {
    val numeral = city?.numeral ?: "100"
    when {
        com.luc4n3x.levyra.ui.theme.LevyraIsQobuz ->
            QobuzChartScreen(open, label, numeral, screenCopy, onBack, onRetry, onPlay, onTrackActions)
        com.luc4n3x.levyra.ui.theme.LevyraIsMono ->
            MonoTop100ChartScreen(open, label, date, slot, numeral, copy.failed, copy.retry, onBack, onRetry, onPlay, onTrackActions)
        com.luc4n3x.levyra.ui.theme.LevyraIsTorque ->
            TorqueTop100ChartScreen(open, label, date, numeral, screenCopy, onBack, onRetry, onPlay, onTrackActions)
        LevyraIsPrismOnly ->
            PrismTop100ChartScreen(open, label, date, slot, numeral, screenCopy, onBack, onRetry, onPlay, onTrackActions)
        com.luc4n3x.levyra.ui.theme.LevyraIsYouTubeMusic ->
            YouTubeMusicTop100ChartScreen(open, label, date, slot, screenCopy, onBack, onRetry, onPlay, onTrackActions, city?.badge)
        com.luc4n3x.levyra.ui.theme.LevyraIsAtelier ->
            AtelierTop100ChartScreen(open, label, date, slot, screenCopy, onBack, onRetry, onPlay, onTrackActions, city?.badge)
        else -> Top100ChartScreen(
            open = open,
            city = city,
            label = label,
            date = date,
            numeral = numeral,
            copy = screenCopy,
            palette = rememberTop100Palette(open.chart.global, slot),
            glyph = coverShapes()[slot % 4],
            rotation = slot * 15f,
            onBack = onBack,
            onRetry = onRetry,
            onPlay = onPlay,
            onTrackActions = onTrackActions
        )
    }
}

@Composable
internal fun rememberTop100Date(code: String): String = remember(code) {
    val locale = Locale.forLanguageTag(code)
    LocalDate.now().format(DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(locale, "dMMM"), locale)).uppercase(locale)
}

private fun chartLabel(chart: DailyChartRef, copy: DailyTop100Copy): String = when (chart) {
    is DailyChartRef.Country -> if (chart.global) copy.global else chart.chart.label
    is DailyChartRef.City -> chart.chart.name
}

@Composable
internal fun rememberTop100Palette(global: Boolean, slot: Int): Top100Palette {
    val scheme = MaterialTheme.colorScheme
    val dark = scheme.surface.luminance() < 0.5f
    return remember(global, slot, scheme.primary, scheme.inverseSurface, scheme.inverseOnSurface, scheme.inversePrimary, dark) {
        if (global) {
            Top100Palette(scheme.inverseSurface, scheme.inverseOnSurface, scheme.inversePrimary, scheme.inverseOnSurface.copy(alpha = 0.08f))
        } else {
            val shift = slot * (360.0 / HUE_SLOTS)
            Top100Palette(
                canvas = shiftedTone(scheme.primary, shift, if (dark) 30.0 else 38.0),
                ink = shiftedTone(scheme.primary, shift, 97.0),
                accent = shiftedTone(scheme.primary, shift, 84.0),
                glyph = shiftedTone(scheme.primary, shift, if (dark) 38.0 else 46.0)
            )
        }
    }
}

@Composable
internal fun fixedSp(value: Float): TextUnit = (value / LocalDensity.current.fontScale).sp

@Composable
private fun Top100Numeral(numeral: String, palette: Top100Palette, size: TextUnit) {
    Text(
        numeral,
        color = palette.ink,
        fontSize = size,
        lineHeight = size,
        fontWeight = FontWeight.Black,
        letterSpacing = (-0.04f * size.value).sp,
        style = MaterialTheme.typography.displayLarge.copy(fontFeatureSettings = "tnum"),
        maxLines = 1
    )
}

@Composable
internal fun Top100Glyph(glyph: Shape, rotation: Float, color: Color, size: Dp, modifier: Modifier) {
    Box(modifier.size(size).rotate(rotation).clip(glyph).background(color))
}

@Composable
private fun Top100Cover(
    label: String,
    date: String,
    palette: Top100Palette,
    glyph: Shape,
    rotation: Float,
    modifier: Modifier = Modifier
) {
    val largeText = LocalDensity.current.fontScale > 1.3f
    Box(modifier.clip(RoundedCornerShape(Top100CoverCorner)).background(palette.canvas)) {
        Top100Glyph(glyph, rotation, palette.glyph, 132.dp, Modifier.align(Alignment.TopEnd).offset(x = 44.dp, y = (-40).dp))
        Text(
            date,
            color = palette.accent,
            fontSize = fixedSp(11f),
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.2.sp,
            maxLines = 1,
            modifier = Modifier.align(Alignment.TopStart).padding(start = 14.dp, top = 14.dp)
        )
        Column(Modifier.align(Alignment.BottomStart).padding(start = 12.dp, end = 12.dp, bottom = 12.dp)) {
            Top100Numeral("100", palette, fixedSp(60f))
            Text(
                label,
                color = palette.ink,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                maxLines = if (largeText) 1 else 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(start = 2.dp)
            )
        }
    }
}

@Composable
private fun Top100ChartScreen(
    open: DailyTop100ChartUiState,
    city: AppleCityChart?,
    label: String,
    date: String,
    numeral: String,
    copy: DailyTop100Copy,
    palette: Top100Palette,
    glyph: Shape,
    rotation: Float,
    onBack: () -> Unit,
    onRetry: () -> Unit,
    onPlay: (List<Track>, Track) -> Unit,
    onTrackActions: (Track) -> Unit
) {
    BackHandler(onBack = onBack)
    val strings = LocalLevyraStrings.current
    val scheme = MaterialTheme.colorScheme
    val view = LocalView.current
    val lightStatus = palette.canvas.luminance() > 0.5f
    val lightNavigation = scheme.background.luminance() > 0.5f
    SideEffect {
        val window = (view.parent as? DialogWindowProvider)?.window ?: return@SideEffect
        WindowCompat.getInsetsController(window, view).apply {
            isAppearanceLightStatusBars = lightStatus
            isAppearanceLightNavigationBars = lightNavigation
        }
    }
    val tracks = open.tracks
    val bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    Box(Modifier.fillMaxSize().background(scheme.background)) {
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = bottom + 24.dp)) {
            item(key = "top100-hero", contentType = "top100-hero") {
                Top100Hero(label, date, numeral, copy.title, palette, glyph, rotation, city?.name?.hashCode(), tracks.isNotEmpty(), onBack,
                    onPlayAll = { onPlay(tracks, tracks.first()) },
                    onShuffle = {
                        val shuffled = tracks.shuffled()
                        onPlay(shuffled, shuffled.first())
                    }
                )
            }
            when {
                tracks.isNotEmpty() -> itemsIndexed(tracks, key = { _, track -> track.id }, contentType = { _, _ -> "top100-row" }) { index, track ->
                    Top100Row(index + 1, track, strings.options, onClick = { onPlay(tracks, track) }, onActions = { onTrackActions(track) })
                }
                open.loading -> item(key = "top100-loading", contentType = "top100-status") {
                    Box(Modifier.fillMaxWidth().padding(vertical = 48.dp), contentAlignment = Alignment.Center) {
                        DiscoveryLoadingIndicator(Modifier.size(40.dp))
                    }
                }
                else -> item(key = "top100-failed", contentType = "top100-status") {
                    Column(
                        Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 40.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(copy.failed, style = MaterialTheme.typography.bodyLarge, color = scheme.onSurfaceVariant, textAlign = TextAlign.Center)
                        TextButton(onClick = onRetry, modifier = Modifier.heightIn(min = 48.dp)) { Text(copy.retry) }
                    }
                }
            }
        }
        Box(Modifier.fillMaxWidth().windowInsetsTopHeight(WindowInsets.statusBars).background(palette.canvas))
    }
}

@Composable
private fun Top100Hero(
    label: String,
    date: String,
    numeral: String,
    overline: String,
    palette: Top100Palette,
    glyph: Shape,
    rotation: Float,
    skylineSeed: Int?,
    canPlay: Boolean,
    onBack: () -> Unit,
    onPlayAll: () -> Unit,
    onShuffle: () -> Unit
) {
    val strings = LocalLevyraStrings.current
    Box(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(bottomStart = 32.dp, bottomEnd = 32.dp))
            .background(palette.canvas)
    ) {
        if (skylineSeed != null) {
            Spacer(Modifier.align(Alignment.TopCenter).statusBarsPadding().fillMaxWidth().then(Modifier.size(width = Dp.Unspecified, height = Top100HeroSkylineHeight)).cityArt(label, skylineSeed, palette, glyph))
        } else {
            Top100Glyph(glyph, rotation, palette.glyph, 260.dp, Modifier.align(Alignment.TopEnd).offset(x = 72.dp, y = 8.dp))
        }
        Column(Modifier.statusBarsPadding().padding(start = 8.dp, end = 20.dp, bottom = 20.dp)) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = strings.back, tint = palette.ink)
            }
            if (skylineSeed != null) Spacer(Modifier.size(Top100HeroSkylineHeight - 48.dp))
            Column(Modifier.padding(start = 12.dp, top = 12.dp)) {
                Text(
                    overline.uppercase(Locale.forLanguageTag(strings.code)),
                    color = palette.accent,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 1.6.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Top100Numeral(numeral, palette, fixedSp(128f))
                Text(
                    label,
                    color = palette.ink,
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    date,
                    color = palette.accent,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.2.sp,
                    modifier = Modifier.padding(top = 4.dp)
                )
                Spacer(Modifier.size(20.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Button(
                        onClick = onPlayAll,
                        enabled = canPlay,
                        colors = ButtonDefaults.buttonColors(containerColor = palette.ink, contentColor = palette.canvas),
                        modifier = Modifier.weight(1f).heightIn(min = 52.dp)
                    ) {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(strings.playAll, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    FilledTonalButton(
                        onClick = onShuffle,
                        enabled = canPlay,
                        colors = ButtonDefaults.filledTonalButtonColors(containerColor = palette.ink.copy(alpha = 0.16f), contentColor = palette.ink),
                        modifier = Modifier.weight(1f).heightIn(min = 52.dp)
                    ) {
                        Icon(Icons.Rounded.Shuffle, contentDescription = null, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(strings.shuffle, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }
}

@Composable
private fun Top100Row(rank: Int, track: Track, optionsLabel: String, onClick: () -> Unit, onActions: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 68.dp)
            .levyraPressable(onClick = onClick, role = Role.Button, pressedScale = LevyraPressScale.Row, onLongClick = onActions, onLongClickLabel = optionsLabel)
            .padding(start = 8.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            rank.toString(),
            color = if (rank <= 3) scheme.primary else scheme.onSurfaceVariant,
            style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
            fontWeight = FontWeight.Black,
            textAlign = TextAlign.Center,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.widthIn(min = 44.dp)
        )
        StableRemoteArtwork(
            url = track.thumbnailUrl,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.size(52.dp).clip(RoundedCornerShape(12.dp)).background(scheme.surfaceContainerHigh)
        )
        Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
            LevyraMediaTitle(track.title, explicit = track.explicit,  style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold, color = scheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(track.artist, style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        IconButton(onClick = onActions) {
            Icon(Icons.Rounded.MoreVert, contentDescription = optionsLabel, tint = scheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun SpotifyTop100Card(label: String, title: String, subtitle: String, slot: Int, global: Boolean, onOpen: () -> Unit) {
    val colors = SpotifyTop100Gradients[(if (global) 0 else slot + 1) % SpotifyTop100Gradients.size]
    val badge = title.substringBefore('·').substringBefore(" - ").trim()
    Column(
        Modifier.width(SpotifyTop100Size)
            .semantics(mergeDescendants = true) { contentDescription = "$title, $label" }
            .levyraPressable(onClick = onOpen, role = Role.Button, pressedScale = LevyraPressScale.Tile)
    ) {
        Box(
            Modifier.size(SpotifyTop100Size).clip(RoundedCornerShape(4.dp))
                .background(androidx.compose.ui.graphics.Brush.verticalGradient(colors.map(::Color)))
        ) {
            Box(Modifier.padding(8.dp).size(10.dp).clip(androidx.compose.foundation.shape.CircleShape).background(Color.White.copy(alpha = 0.7f)))
            Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    badge, color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false,
                    overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(horizontal = 10.dp)
                )
                Box(Modifier.padding(vertical = 10.dp).width(84.dp).size(width = 84.dp, height = 1.dp).background(Color.White.copy(alpha = 0.45f)))
                Text(
                    label.uppercase(), color = Color.White, fontSize = 9.sp, fontWeight = FontWeight.Bold,
                    letterSpacing = 1.6.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(horizontal = 10.dp)
                )
            }
        }
        Text(
            "$badge $label", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold, maxLines = 1,
            overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 8.dp)
        )
        Text("$label: $subtitle", color = com.luc4n3x.levyra.ui.theme.SpotifyDesign.subdued, fontSize = 13.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
internal fun SpotifyCityCard(chart: AppleCityChart, slot: Int, modifier: Modifier = Modifier) {
    val colors = SpotifyTop100Gradients[(slot + 1) % SpotifyTop100Gradients.size]
    Column(modifier.width(SpotifyTop100Size)) {
        Box(
            Modifier.size(SpotifyTop100Size).clip(RoundedCornerShape(4.dp))
                .background(androidx.compose.ui.graphics.Brush.verticalGradient(colors.map(::Color)))
        ) {
            Text(
                chart.badge, color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false,
                overflow = TextOverflow.Ellipsis, modifier = Modifier.align(Alignment.Center).padding(horizontal = 10.dp)
            )
        }
        Text(
            chart.name, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold, maxLines = 1,
            overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 8.dp)
        )
    }
}

private val SpotifyTop100Size = 150.dp
private val SpotifyTop100Gradients = listOf(
    listOf(0xFF0E7C7B, 0xFF1A2F5C),
    listOf(0xFF1E5A8A, 0xFF1C2A55),
    listOf(0xFF8C1932, 0xFF3A0C1A),
    listOf(0xFF148A08, 0xFF0B3D10),
    listOf(0xFF7358FF, 0xFF2A1F66),
    listOf(0xFFBA5D07, 0xFF4A2504)
)
