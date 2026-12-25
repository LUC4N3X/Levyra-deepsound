package com.luc4n3x.levyra.ui.player

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import com.luc4n3x.levyra.domain.ArtistHit
import com.luc4n3x.levyra.domain.Track
import com.luc4n3x.levyra.feature.radio.isLiveRadio
import com.luc4n3x.levyra.ui.components.LevyraFocusIndication
import com.luc4n3x.levyra.viewmodel.artistReferenceOf
import com.luc4n3x.levyra.viewmodel.hasPotentialMultipleArtists

@Stable
internal class PlayerArtistPickerState {
    var visible by mutableStateOf(false)
    var closing by mutableStateOf(false)
    var openAfterActions by mutableStateOf(false)
}

@Stable
internal class PlayerArtistHits {
    var list by mutableStateOf(emptyList<ArtistHit>())
    var resolved by mutableStateOf(false)
}

internal enum class PlayerArtistTapAction {
    None,
    OpenSingle,
    OpenPicker
}

internal fun resolvePlayerArtistTapAction(
    track: Track,
    resolvedHits: List<ArtistHit>,
    hitsResolved: Boolean,
    localModeEnabled: Boolean
): PlayerArtistTapAction {
    if (localModeEnabled || track.isLiveRadio()) return PlayerArtistTapAction.None
    if (resolvedHits.size > 1) return PlayerArtistTapAction.OpenPicker
    if (!hitsResolved && hasPotentialMultipleArtists(track)) return PlayerArtistTapAction.OpenPicker
    if (resolvedHits.size == 1 || artistReferenceOf(track) != null) return PlayerArtistTapAction.OpenSingle
    return PlayerArtistTapAction.None
}

internal fun isPlayerArtistNavigable(track: Track): Boolean =
    artistReferenceOf(track) != null || hasPotentialMultipleArtists(track)

@Composable
internal fun PlayerArtistText(
    track: Track,
    color: Color,
    style: TextStyle,
    onClickLabel: String,
    onArtistClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    val interactive = remember(enabled, track.id, track.artist, track.artistBrowseIds, track.source) {
        enabled && isPlayerArtistNavigable(track)
    }
    val interactionSource = remember { MutableInteractionSource() }

    Text(
        text = track.artist,
        color = color,
        style = style,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier.clickable(
            interactionSource = interactionSource,
            indication = LevyraFocusIndication,
            enabled = interactive,
            role = Role.Button,
            onClickLabel = onClickLabel,
            onClick = onArtistClick
        )
    )
}
