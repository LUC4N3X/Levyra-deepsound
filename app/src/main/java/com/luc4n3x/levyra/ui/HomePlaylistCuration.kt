package com.luc4n3x.levyra.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.luc4n3x.levyra.domain.LevyraMusicRegion
import com.luc4n3x.levyra.domain.PlaylistHit
import com.luc4n3x.levyra.domain.YoutubeMusicHomeItem
import com.luc4n3x.levyra.domain.catalogId
import com.luc4n3x.levyra.ui.components.LevyraUndoPill
import com.luc4n3x.levyra.ui.components.undoPillTimeoutMs
import com.luc4n3x.levyra.ui.i18n.LocalLevyraStrings
import com.luc4n3x.levyra.ui.i18n.homePlaylistCopy
import com.luc4n3x.levyra.ui.i18n.trackDislikeCopy
import com.luc4n3x.levyra.ui.selection.LocalTrackSelectionChromeHeight
import com.luc4n3x.levyra.ui.theme.LevyraMotion
import kotlinx.coroutines.delay

internal val LocalHiddenHomePlaylistIds = compositionLocalOf<Set<String>> { emptySet() }

internal val LocalMusicRegionId = compositionLocalOf { LevyraMusicRegion.AUTO }

@Composable
internal fun homePlaylistLongClick(item: YoutubeMusicHomeItem): (() -> Unit)? {
    val quickActions = LocalCollectionQuickActions.current ?: return null
    return item.playlist?.let(quickActions::homePlaylist)
}

@Composable
internal fun LazyItemScope.homePlaylistItemMotion(): Modifier =
    if (LocalAnimationsEnabled.current) Modifier.animateItem() else Modifier

@Composable
internal fun HiddenHomePlaylistNotice(
    playlist: PlaylistHit?,
    onUndo: (String) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalLevyraStrings.current
    val animated = LocalAnimationsEnabled.current
    val currentOnDismiss by rememberUpdatedState(onDismiss)
    var shown by remember { mutableStateOf(playlist) }
    if (playlist != null) shown = playlist
    val timeoutMs = undoPillTimeoutMs()
    LaunchedEffect(playlist) {
        if (playlist != null) {
            delay(timeoutMs)
            currentOnDismiss()
        }
    }
    val dockHeight = with(LocalDensity.current) { (LocalTrackSelectionChromeHeight.current?.value ?: 0).toDp() }
    AnimatedVisibility(
        visible = playlist != null,
        modifier = modifier
            .then(if (dockHeight > 0.dp) Modifier.padding(bottom = dockHeight) else Modifier.navigationBarsPadding())
            .padding(horizontal = 16.dp, vertical = 8.dp),
        enter = LevyraMotion.sheetEnter(animated),
        exit = LevyraMotion.sheetExit(animated),
        label = "hidden-home-playlist"
    ) {
        shown?.let { hidden ->
            LevyraUndoPill(
                icon = Icons.Rounded.VisibilityOff,
                message = "${homePlaylistCopy(strings.code).hidden} · ${hidden.title}",
                undoLabel = trackDislikeCopy(strings.code).undo,
                onUndo = {
                    onUndo(hidden.catalogId)
                    onDismiss()
                }
            )
        }
    }
}
