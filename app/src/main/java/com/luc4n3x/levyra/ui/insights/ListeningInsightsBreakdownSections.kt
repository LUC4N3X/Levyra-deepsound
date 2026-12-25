package com.luc4n3x.levyra.ui.insights

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.luc4n3x.levyra.domain.ListeningGenreBreakdown
import com.luc4n3x.levyra.domain.ListeningInsightsGenre
import com.luc4n3x.levyra.domain.ListeningInsightsPeriod
import com.luc4n3x.levyra.domain.ListeningSessionSummary
import com.luc4n3x.levyra.domain.formatListeningShare
import com.luc4n3x.levyra.ui.LocalAnimationsEnabled
import com.luc4n3x.levyra.ui.i18n.LevyraStrings
import com.luc4n3x.levyra.ui.theme.LevyraGlassBorder
import com.luc4n3x.levyra.ui.theme.LevyraMuted
import com.luc4n3x.levyra.ui.theme.LevyraPink
import com.luc4n3x.levyra.ui.theme.LevyraText
import com.luc4n3x.levyra.ui.theme.LevyraViolet
import java.text.NumberFormat
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

@Composable
internal fun InsightsSessionsHeader(strings: LevyraStrings, accent: Color) {
    InsightsSectionTitle(strings.insightsSessions, Icons.Rounded.Schedule, accent)
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun InsightsSessionsCard(
    sessions: ListeningSessionSummary,
    strings: LevyraStrings,
    locale: Locale,
    accent: Color
) {
    val stacked = LocalDensity.current.fontScale >= 1.35f
    val number = remember(locale) { NumberFormat.getIntegerInstance(locale) }
    val longestDate = remember(sessions.longestSessionDayEpochMs, locale) {
        if (sessions.longestSessionDayEpochMs > 0L) {
            Instant.ofEpochMilli(sessions.longestSessionDayEpochMs)
                .atZone(ZoneId.systemDefault())
                .toLocalDate()
                .format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(locale))
        } else {
            ""
        }
    }
    val averageText = "${strings.insightsSessionAverage} · ${formatBreakdownDuration(sessions.averageSessionMs, number, strings)}"
    val longestText = formatBreakdownDuration(sessions.longestSessionMs, number, strings)

    if (stacked) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            SessionCountTile(
                countText = number.format(sessions.sessionCount),
                trendPercent = sessions.trendPercent,
                label = strings.insightsSessionsShort,
                detail = averageText,
                accent = accent,
                number = number,
                shape = RoundedCornerShape(28.dp),
                modifier = Modifier.fillMaxWidth()
            )
            LongestSessionTile(
                durationText = longestText,
                label = strings.insightsLongestSession,
                dateText = longestDate,
                shape = RoundedCornerShape(28.dp),
                modifier = Modifier.fillMaxWidth()
            )
        }
    } else {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min)
                .padding(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            SessionCountTile(
                countText = number.format(sessions.sessionCount),
                trendPercent = sessions.trendPercent,
                label = strings.insightsSessionsShort,
                detail = averageText,
                accent = accent,
                number = number,
                shape = RoundedCornerShape(topStart = 28.dp, bottomStart = 28.dp, topEnd = 8.dp, bottomEnd = 8.dp),
                modifier = Modifier.weight(1f).fillMaxHeight()
            )
            LongestSessionTile(
                durationText = longestText,
                label = strings.insightsLongestSession,
                dateText = longestDate,
                shape = RoundedCornerShape(topStart = 8.dp, bottomStart = 8.dp, topEnd = 28.dp, bottomEnd = 28.dp),
                modifier = Modifier.weight(1.1f).fillMaxHeight()
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun SessionCountTile(
    countText: String,
    trendPercent: Int?,
    label: String,
    detail: String,
    accent: Color,
    number: NumberFormat,
    shape: Shape,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    Column(
        modifier = modifier
            .heightIn(min = 132.dp)
            .clip(shape)
            .background(Brush.linearGradient(listOf(accent.copy(alpha = 0.16f), scheme.surfaceContainer)))
            .semantics(mergeDescendants = true) {}
            .padding(horizontal = 18.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(MaterialShapes.Clover4Leaf.toShape())
                    .background(accent.copy(alpha = 0.18f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.GraphicEq, contentDescription = null, tint = accent, modifier = Modifier.size(19.dp))
            }
            if (trendPercent != null) {
                val color = trendColor(trendPercent)
                Surface(color = color.copy(alpha = 0.16f), shape = CircleShape) {
                    Row(
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            if (trendPercent >= 0) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
                            contentDescription = null,
                            tint = color,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            (if (trendPercent >= 0) "+" else "") + number.format(trendPercent) + "%",
                            color = color,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Black,
                            maxLines = 1
                        )
                    }
                }
            }
        }
        Column(
            modifier = Modifier.padding(top = 12.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                countText,
                color = LevyraText,
                fontSize = 34.sp,
                lineHeight = 36.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = (-1.4).sp,
                maxLines = 1,
                autoSize = TextAutoSize.StepBased(minFontSize = 14.sp, maxFontSize = 34.sp),
                overflow = TextOverflow.Clip
            )
            Text(
                label,
                color = LevyraMuted,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                detail,
                color = accent,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 2.dp)
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun LongestSessionTile(
    durationText: String,
    label: String,
    dateText: String,
    shape: Shape,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    Column(
        modifier = modifier
            .heightIn(min = 132.dp)
            .clip(shape)
            .background(Brush.linearGradient(listOf(LevyraViolet.copy(alpha = 0.2f), scheme.surfaceContainer)))
            .semantics(mergeDescendants = true) {}
            .padding(horizontal = 18.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(MaterialShapes.Sunny.toShape())
                .background(LevyraViolet.copy(alpha = 0.22f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = LevyraViolet, modifier = Modifier.size(19.dp))
        }
        Column(
            modifier = Modifier.padding(top = 12.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                durationText,
                color = LevyraText,
                fontSize = 34.sp,
                lineHeight = 36.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = (-1.4).sp,
                maxLines = 1,
                autoSize = TextAutoSize.StepBased(minFontSize = 14.sp, maxFontSize = 34.sp),
                overflow = TextOverflow.Clip
            )
            Text(
                label,
                color = LevyraMuted,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (dateText.isNotBlank()) {
                Text(
                    dateText,
                    color = LevyraViolet,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 2.dp)
                )
            }
        }
    }
}

@Composable
internal fun InsightsGenresHeader(strings: LevyraStrings) {
    InsightsSectionTitle(strings.insightsTopGenres, Icons.Rounded.LibraryMusic, LevyraPink)
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun InsightsGenresCard(
    breakdown: ListeningGenreBreakdown,
    period: ListeningInsightsPeriod,
    strings: LevyraStrings,
    locale: Locale,
    accent: Color
) {
    val genres = breakdown.genres
    if (genres.isEmpty()) return
    val animations = LocalAnimationsEnabled.current
    var target by remember(period) { mutableFloatStateOf(0f) }
    LaunchedEffect(period) { target = 1f }
    val reveal by animateFloatAsState(
        targetValue = target,
        animationSpec = if (animations) tween(560, easing = FastOutSlowInEasing) else snap(),
        label = "insights-genres-reveal"
    )
    val number = remember(locale) { NumberFormat.getIntegerInstance(locale) }
    val percent = remember(locale) { NumberFormat.getPercentInstance(locale) }
    val scheme = MaterialTheme.colorScheme
    val maxMs = remember(genres) { genres.maxOfOrNull { it.listenedMs }?.coerceAtLeast(1L) ?: 1L }
    val top = genres.first()

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .clip(RoundedCornerShape(28.dp))
            .background(Brush.linearGradient(listOf(LevyraPink.copy(alpha = 0.14f), scheme.surfaceContainer)))
            .padding(horizontal = 18.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().semantics(mergeDescendants = true) {},
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(MaterialShapes.Cookie7Sided.toShape())
                    .background(Brush.linearGradient(listOf(accent, LevyraViolet))),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    "#1",
                    color = Color(0xFF07080C),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Black
                )
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    top.name,
                    color = LevyraText,
                    fontSize = 19.sp,
                    fontWeight = FontWeight.Black,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    "${formatBreakdownDuration(top.listenedMs, number, strings)} · ${number.format(top.plays)} ${strings.statPlays}",
                    color = LevyraMuted,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Surface(
                color = accent.copy(alpha = 0.16f),
                shape = CircleShape
            ) {
                Text(
                    formatListeningShare(top.sharePercent, top.listenedMs, percent),
                    color = accent,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Black,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                )
            }
        }

        GenreBar(top.listenedMs, maxMs, reveal, Brush.horizontalGradient(listOf(accent, LevyraViolet)))

        if (genres.size > 1) {
            Column(verticalArrangement = Arrangement.spacedBy(11.dp)) {
                genres.drop(1).forEachIndexed { index, genre ->
                    val color = when (index) {
                        0 -> LevyraViolet
                        1 -> LevyraPink
                        else -> accent.copy(alpha = 0.52f)
                    }
                    GenreBarRow(genre, maxMs, reveal, strings, number, percent, SolidColor(color))
                }
            }
        }

        Box(Modifier.fillMaxWidth().height(1.dp).background(LevyraGlassBorder))

        Text(
            strings.insightsGenreCoverage.format(formatListeningShare(breakdown.coveragePercent, breakdown.coveredMs, percent)),
            color = LevyraMuted,
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium
        )
    }
}

@Composable
private fun GenreBarRow(
    genre: ListeningInsightsGenre,
    maxMs: Long,
    reveal: Float,
    strings: LevyraStrings,
    number: NumberFormat,
    percent: NumberFormat,
    fill: Brush
) {
    val duration = formatBreakdownDuration(genre.listenedMs, number, strings)
    Column(
        modifier = Modifier.fillMaxWidth().semantics(mergeDescendants = true) {},
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                genre.name,
                color = LevyraText.copy(alpha = 0.9f),
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Text(
                "$duration · ${formatListeningShare(genre.sharePercent, genre.listenedMs, percent)}",
                color = LevyraMuted,
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1
            )
        }
        GenreBar(genre.listenedMs, maxMs, reveal, fill)
    }
}

@Composable
private fun GenreBar(listenedMs: Long, maxMs: Long, reveal: Float, fill: Brush) {
    val fraction = ((listenedMs.toFloat() / maxMs.toFloat()).coerceIn(0.05f, 1f) * reveal).coerceIn(0.02f, 1f)
    Box(
        Modifier
            .fillMaxWidth()
            .height(8.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surfaceContainerHighest)
    ) {
        Box(Modifier.fillMaxWidth(fraction).height(8.dp).clip(CircleShape).background(fill))
    }
}

internal fun formatBreakdownDuration(value: Long, number: NumberFormat, strings: LevyraStrings): String =
    if (value in 1L until 60_000L) {
        "<${number.format(1)}${strings.recapUnitMinutes}"
    } else {
        formatInsightsDuration(value, number, strings)
    }
