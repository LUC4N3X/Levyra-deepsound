package com.luc4n3x.levyra.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.luc4n3x.levyra.data.news.MusicNewsStory
import com.luc4n3x.levyra.ui.components.LevyraCardCaption
import com.luc4n3x.levyra.ui.components.LevyraFilterPill
import com.luc4n3x.levyra.ui.components.LevyraPressScale
import com.luc4n3x.levyra.ui.components.LevyraSectionHeader
import com.luc4n3x.levyra.ui.components.levyraExpressiveCorner
import com.luc4n3x.levyra.ui.components.levyraPressable
import com.luc4n3x.levyra.ui.i18n.ExploreEditorialCopy
import com.luc4n3x.levyra.ui.i18n.HomeSubtitle
import com.luc4n3x.levyra.ui.i18n.LocalLevyraStrings
import com.luc4n3x.levyra.ui.theme.LevyraCardDesign
import com.luc4n3x.levyra.ui.theme.LevyraHomeDesign
import com.luc4n3x.levyra.ui.theme.LevyraMuted
import com.luc4n3x.levyra.ui.theme.LevyraText
import com.luc4n3x.levyra.ui.theme.LevyraType

private const val DefaultNewsCoverAspect = 5f / 4f
private const val DefaultNewsCardAspect = 4f / 3f
private const val DefaultNewsCardTitleLines = 3
private val DefaultNewsMaxWidth = 680.dp
private val DefaultNewsCoverInset = 18.dp
private val DefaultNewsCoverScrimLead = 56.dp
private val DefaultNewsCoverLineGap = 6.dp
private val DefaultNewsRowPadding = 8.dp
private val DefaultNewsPillGap = 8.dp
private val DefaultNewsCardPressedCorner = 6.dp
private val DefaultNewsCoverScrim = Brush.verticalGradient(
    0f to Color.Transparent,
    0.3f to Color.Black.copy(alpha = 0.42f),
    1f to Color.Black.copy(alpha = 0.86f)
)

private fun defaultNewsByline(story: MusicNewsStory, copy: ExploreEditorialCopy, nowMs: Long): String =
    listOfNotNull(story.source.trim().takeIf(String::isNotEmpty), exploreNewsAgeLabel(copy, nowMs, story.publishedAtMs))
        .joinToString(" · ")

@Composable
internal fun DefaultExploreNewsFront(stories: List<MusicNewsStory>, onOpen: (MusicNewsStory) -> Unit) {
    val front = remember(stories) { exploreNewsFront(stories) } ?: return
    val copy = rememberEditorialCopy()
    val nowMs = remember(stories) { System.currentTimeMillis() }
    Column(
        modifier = Modifier
            .widthIn(max = DefaultNewsMaxWidth)
            .fillMaxWidth()
            .padding(horizontal = LevyraHomeDesign.HorizontalInset)
            .padding(top = exploreSectionLead()),
        verticalArrangement = Arrangement.spacedBy(LevyraHomeDesign.SectionGap)
    ) {
        LevyraSectionHeader(title = copy.newsTitle, subtitle = exploreOverline(HomeSubtitle.TrendingVideos))
        DefaultNewsCover(
            story = front.lead,
            byline = defaultNewsByline(front.lead, copy, nowMs),
            actionLabel = copy.readStory,
            onClick = { onOpen(front.lead) }
        )
        if (front.secondary.isNotEmpty()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(LevyraHomeDesign.ShelfItemGap)
            ) {
                front.secondary.forEach { story ->
                    key(story.url) {
                        DefaultNewsCard(
                            story = story,
                            byline = defaultNewsByline(story, copy, nowMs),
                            actionLabel = copy.readStory,
                            modifier = Modifier.weight(1f),
                            onClick = { onOpen(story) }
                        )
                    }
                }
                if (front.secondary.size < ExploreNewsSecondaryCount) Spacer(Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun DefaultNewsCover(story: MusicNewsStory, byline: String, actionLabel: String, onClick: () -> Unit) {
    val locale = LocalConfiguration.current.locales[0]
    val interaction = remember { MutableInteractionSource() }
    val corner = levyraExpressiveCorner(
        interactionSource = interaction,
        rest = LevyraCardDesign.EditorialCorner,
        pressed = LevyraCardDesign.ArtworkCorner,
        label = "news-cover-corner"
    )
    Box(
        Modifier
            .fillMaxWidth()
            .aspectRatio(DefaultNewsCoverAspect)
            .clip(RoundedCornerShape(corner))
            .levyraPressable(
                onClick = onClick,
                onClickLabel = actionLabel,
                role = Role.Button,
                pressedScale = LevyraPressScale.Tile,
                interactionSource = interaction
            )
            .semantics(mergeDescendants = true) { }
    ) {
        ExploreStoryArtwork(
            story = story,
            shape = RectangleShape,
            glyphStyle = MaterialTheme.typography.displayLarge,
            modifier = Modifier.fillMaxSize()
        )
        Column(
            Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .background(DefaultNewsCoverScrim)
                .padding(
                    start = DefaultNewsCoverInset,
                    end = DefaultNewsCoverInset,
                    top = DefaultNewsCoverScrimLead,
                    bottom = DefaultNewsCoverInset
                ),
            verticalArrangement = Arrangement.spacedBy(DefaultNewsCoverLineGap)
        ) {
            if (byline.isNotEmpty()) {
                Text(
                    text = remember(byline, locale) { byline.uppercase(locale) },
                    style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.sp),
                    color = Color.White.copy(alpha = 0.8f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = story.title,
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                color = Color.White,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun DefaultNewsCard(
    story: MusicNewsStory,
    byline: String,
    actionLabel: String,
    modifier: Modifier,
    onClick: () -> Unit
) {
    val interaction = remember { MutableInteractionSource() }
    val corner = levyraExpressiveCorner(
        interactionSource = interaction,
        rest = LevyraCardDesign.ArtworkCorner,
        pressed = DefaultNewsCardPressedCorner,
        label = "news-card-corner"
    )
    Column(
        modifier
            .levyraPressable(
                onClick = onClick,
                onClickLabel = actionLabel,
                role = Role.Button,
                pressedScale = LevyraPressScale.Tile,
                interactionSource = interaction
            )
            .semantics(mergeDescendants = true) { }
    ) {
        ExploreStoryArtwork(
            story = story,
            shape = RoundedCornerShape(corner),
            glyphStyle = MaterialTheme.typography.headlineLarge,
            modifier = Modifier.fillMaxWidth().aspectRatio(DefaultNewsCardAspect)
        )
        LevyraCardCaption(
            title = story.title,
            subtitle = byline,
            modifier = Modifier.padding(top = LevyraCardDesign.CaptionTopGap),
            titleLines = DefaultNewsCardTitleLines,
            marqueeTitle = false
        )
    }
}

@Composable
internal fun DefaultExploreNewsDesk(stories: List<MusicNewsStory>, onOpen: (MusicNewsStory) -> Unit) {
    val copy = rememberEditorialCopy()
    val strings = LocalLevyraStrings.current
    val sources = remember(stories) { exploreNewsSources(stories) }
    var selectedSource by rememberSaveable { mutableStateOf("") }
    val source = selectedSource.takeIf { it in sources }
    val desk = remember(stories, source) { exploreNewsDesk(stories, source) }
    if (desk.isEmpty()) return
    val nowMs = remember(stories) { System.currentTimeMillis() }
    Column(
        modifier = Modifier.widthIn(max = DefaultNewsMaxWidth).fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(LevyraHomeDesign.SectionGap)
    ) {
        ExploreEditorialHeader(title = copy.newsMore, overline = exploreOverline(HomeSubtitle.MoreMusic))
        if (sources.size > 1) {
            LazyRow(
                contentPadding = PaddingValues(horizontal = LevyraHomeDesign.HorizontalInset),
                horizontalArrangement = Arrangement.spacedBy(DefaultNewsPillGap)
            ) {
                item(key = "explore-news-source-all") {
                    LevyraFilterPill(label = strings.all, selected = source == null, onClick = { selectedSource = "" })
                }
                items(sources, key = { name -> "explore-news-source-$name" }, contentType = { "DefaultExploreNews-sources" }) { name ->
                    LevyraFilterPill(label = name, selected = name == source, onClick = { selectedSource = name })
                }
            }
        }
        Column {
            desk.forEach { story ->
                key(story.url) {
                    DefaultNewsRow(
                        story = story,
                        byline = defaultNewsByline(story, copy, nowMs),
                        actionLabel = copy.readStory,
                        onClick = { onOpen(story) }
                    )
                }
            }
        }
    }
}

@Composable
private fun DefaultNewsRow(story: MusicNewsStory, byline: String, actionLabel: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .levyraPressable(onClick = onClick, onClickLabel = actionLabel, role = Role.Button, pressedScale = LevyraPressScale.Row)
            .semantics(mergeDescendants = true) { }
            .padding(horizontal = LevyraHomeDesign.HorizontalInset, vertical = DefaultNewsRowPadding),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(LevyraCardDesign.RowTextGap)
    ) {
        ExploreStoryArtwork(
            story = story,
            shape = LevyraCardDesign.ThumbShape,
            glyphStyle = MaterialTheme.typography.titleLarge,
            modifier = Modifier.size(LevyraCardDesign.RowThumb)
        )
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(LevyraCardDesign.RowLineGap)) {
            Text(
                text = story.title,
                style = LevyraType.cardTitle.copy(fontSize = LevyraCardDesign.RowTitleSize),
                color = LevyraText,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            if (byline.isNotEmpty()) {
                Text(
                    text = byline,
                    style = LevyraType.caption.copy(fontSize = LevyraCardDesign.RowSubtitleSize),
                    color = LevyraMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
