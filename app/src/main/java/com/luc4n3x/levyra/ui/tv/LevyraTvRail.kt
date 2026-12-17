package com.luc4n3x.levyra.ui.tv

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.luc4n3x.levyra.domain.LevyraTab
import com.luc4n3x.levyra.domain.Track
import com.luc4n3x.levyra.ui.CoverImage
import com.luc4n3x.levyra.ui.LocalAnimationsEnabled
import com.luc4n3x.levyra.ui.i18n.LocalLevyraStrings
import com.luc4n3x.levyra.ui.rememberLevyraBarEntries
import com.luc4n3x.levyra.ui.theme.LevyraBlack
import com.luc4n3x.levyra.ui.theme.LevyraCyan
import com.luc4n3x.levyra.ui.theme.LevyraMuted
import com.luc4n3x.levyra.ui.theme.LevyraText

internal val LevyraTvContentBottomInset = 32.dp
private val RailCollapsedWidth = 76.dp
private val RailExpandedWidth = 232.dp
private val RailItemHeight = 52.dp
private val RailItemInset = 10.dp
private val RailIconSlot = 56.dp
private val RailVerticalInset = 28.dp
private val RailItemShape = RoundedCornerShape(16.dp)
private val RailArtworkShape = RoundedCornerShape(8.dp)
private const val RailExpandMs = 180

internal class LevyraTvShell(val layer: LevyraTvFocusLayer) {
    val selectedTab = FocusRequester()
}

@Composable
internal fun rememberLevyraTvShell(): LevyraTvShell? {
    val layer = rememberLevyraTvBaseLayer() ?: return null
    return remember(layer) { LevyraTvShell(layer) }
}

@Composable
internal fun Modifier.levyraTvTabContent(shell: LevyraTvShell?): Modifier =
    if (shell == null) this
    else padding(start = RailCollapsedWidth).levyraTvBaseContent(shell.layer, shell.selectedTab)

@Composable
internal fun LevyraTvRail(
    shell: LevyraTvShell,
    order: List<LevyraTab>,
    selected: LevyraTab,
    nowPlaying: Track?,
    onTab: (LevyraTab) -> Unit,
    onSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalLevyraStrings.current
    val entries = rememberLevyraBarEntries(order)
    val landingTab = entries.firstOrNull { it.tab == selected }?.tab ?: entries.firstOrNull()?.tab
    val width by animateDpAsState(
        targetValue = if (shell.layer.railFocused) RailExpandedWidth else RailCollapsedWidth,
        animationSpec = if (LocalAnimationsEnabled.current) tween(RailExpandMs) else snap(),
        label = "tv-rail-width"
    )
    Column(
        modifier = modifier
            .fillMaxHeight()
            .width(width)
            .clipToBounds()
            .background(MaterialTheme.colorScheme.background)
            .levyraTvBaseRail(shell.layer, shell.selectedTab)
            .verticalScroll(rememberScrollState())
            .padding(vertical = RailVerticalInset)
            .selectableGroup(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        if (nowPlaying != null) {
            LevyraTvRailItem(
                layer = shell.layer,
                label = nowPlaying.title,
                description = "${strings.openPlayer}: ${nowPlaying.title}",
                selected = false,
                onClick = { onTab(LevyraTab.Player) }
            ) {
                CoverImage(nowPlaying, Modifier.size(36.dp).clip(RailArtworkShape))
            }
            Spacer(Modifier.height(10.dp))
        }
        entries.forEach { entry ->
            val active = entry.tab == selected
            LevyraTvRailItem(
                layer = shell.layer,
                label = entry.label,
                selected = active,
                onClick = { onTab(entry.tab) },
                modifier = if (entry.tab == landingTab) Modifier.focusRequester(shell.selectedTab) else Modifier
            ) { tint ->
                Icon(if (active) entry.selectedIcon else entry.unselectedIcon, null, tint = tint)
            }
        }
        Spacer(Modifier.height(10.dp))
        LevyraTvRailItem(layer = shell.layer, label = strings.settings, selected = false, onClick = onSettings) { tint ->
            Icon(Icons.Rounded.Settings, null, tint = tint)
        }
    }
}

@Composable
private fun LevyraTvRailItem(
    layer: LevyraTvFocusLayer,
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    description: String = label,
    icon: @Composable (Color) -> Unit
) {
    val requester = remember { FocusRequester() }
    var focused by remember { mutableStateOf(false) }
    val tint = when {
        focused -> LevyraBlack
        selected -> LevyraCyan
        else -> LevyraMuted
    }
    Row(
        modifier = modifier
            .padding(horizontal = RailItemInset)
            .fillMaxWidth()
            .height(RailItemHeight)
            .clip(RailItemShape)
            .background(if (focused) LevyraText else Color.Transparent)
            .focusRequester(requester)
            .onFocusChanged {
                focused = it.isFocused
                if (it.isFocused) layer.railItem = requester
            }
            .selectable(
                selected = selected,
                interactionSource = null,
                indication = null,
                role = Role.Tab,
                onClick = onClick
            )
            .semantics { contentDescription = description },
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.width(RailIconSlot), contentAlignment = Alignment.Center) { icon(tint) }
        LevyraTvRailLabel(label, if (focused) LevyraBlack else LevyraText)
    }
}

@Composable
private fun LevyraTvRailLabel(label: String, color: Color, width: Dp = RailExpandedWidth - RailItemInset * 2 - RailIconSlot) {
    Text(
        text = label,
        color = color,
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.SemiBold,
        maxLines = 1,
        softWrap = false,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.width(width).padding(end = 12.dp)
    )
}
