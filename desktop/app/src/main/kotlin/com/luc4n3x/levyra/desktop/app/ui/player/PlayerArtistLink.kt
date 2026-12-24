package com.luc4n3x.levyra.desktop.app.ui.player

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.luc4n3x.levyra.desktop.app.ui.components.Artwork
import com.luc4n3x.levyra.desktop.app.ui.components.LevyraFocusIndication
import com.luc4n3x.levyra.desktop.app.ui.components.collectIsHoveredOrFocusedAsState
import com.luc4n3x.levyra.desktop.app.ui.i18n.LocalStrings
import com.luc4n3x.levyra.desktop.core.catalog.unresolvedArtist
import com.luc4n3x.levyra.desktop.core.model.CollectionRef
import com.luc4n3x.levyra.desktop.core.model.Track
import com.luc4n3x.levyra.domain.creditedArtistCandidates
import com.luc4n3x.levyra.domain.isNavigableArtistName

@Composable
internal fun PlayerArtistSubtitle(
    track: Track?,
    style: TextStyle,
    onOpenArtist: (CollectionRef) -> Unit,
    resolveArtists: suspend (String) -> List<CollectionRef>,
    modifier: Modifier = Modifier,
    centered: Boolean = false
) {
    if (track == null) return
    if (track.live || !isNavigableArtistName(track.artist)) {
        StaticPlayerSubtitle(track.displaySubtitle, style, centered, modifier)
        return
    }
    InteractivePlayerArtistSubtitle(track, style, onOpenArtist, resolveArtists, centered, modifier)
}

@Composable
private fun StaticPlayerSubtitle(
    text: String,
    style: TextStyle,
    centered: Boolean,
    modifier: Modifier = Modifier
) {
    if (text.isBlank()) return
    Text(
        text = text,
        style = style,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = if (centered) TextAlign.Center else TextAlign.Start,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier
    )
}

@Composable
private fun InteractivePlayerArtistSubtitle(
    track: Track,
    style: TextStyle,
    onOpenArtist: (CollectionRef) -> Unit,
    resolveArtists: suspend (String) -> List<CollectionRef>,
    centered: Boolean,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = if (centered) Arrangement.Center else Arrangement.Start
    ) {
        PlayerArtistButton(track, style, centered, onOpenArtist, resolveArtists)
        if (track.album.isNotBlank()) {
            Text(
                text = " · ${track.album}",
                style = style,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false)
            )
        }
    }
}

@Composable
private fun PlayerArtistButton(
    track: Track,
    style: TextStyle,
    centered: Boolean,
    onOpenArtist: (CollectionRef) -> Unit,
    resolveArtists: suspend (String) -> List<CollectionRef>
) {
    val strings = LocalStrings.current
    val severalArtists = remember(track.artist) { creditedArtistCandidates(track.artist).size > 1 }
    var menuExpanded by remember(track.id, track.artist) { mutableStateOf(false) }
    var artists by remember(track.id, track.artist) { mutableStateOf(emptyList<CollectionRef>()) }
    val interaction = remember(track.id) { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredOrFocusedAsState()
    val colors = MaterialTheme.colorScheme

    ResolvePlayerArtistsEffect(
        track = track,
        expanded = menuExpanded,
        loaded = artists.isNotEmpty(),
        resolveArtists = resolveArtists,
        onResolved = { artists = it },
        onSingle = { single ->
            if (menuExpanded) {
                menuExpanded = false
                single?.let(onOpenArtist)
            }
        }
    )

    Box {
        Text(
            text = track.artist,
            style = style,
            color = if (hovered) colors.onSurface else colors.onSurfaceVariant,
            textDecoration = if (hovered) TextDecoration.Underline else TextDecoration.None,
            textAlign = if (centered) TextAlign.Center else TextAlign.Start,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .hoverable(interaction)
                .clickable(
                    interactionSource = interaction,
                    indication = LevyraFocusIndication,
                    role = Role.Button,
                    onClickLabel = strings.openArtist,
                    onClick = {
                        if (severalArtists) menuExpanded = true else onOpenArtist(unresolvedArtist(track.artist))
                    }
                )
        )
        PlayerArtistMenu(
            expanded = menuExpanded,
            title = strings.openArtist,
            artists = artists,
            onDismiss = { menuExpanded = false },
            onSelect = { artist ->
                menuExpanded = false
                onOpenArtist(artist)
            }
        )
    }
}

@Composable
private fun PlayerArtistMenu(
    expanded: Boolean,
    title: String,
    artists: List<CollectionRef>,
    onDismiss: () -> Unit,
    onSelect: (CollectionRef) -> Unit
) {
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismiss,
        modifier = Modifier
            .width(280.dp)
            .heightIn(max = 420.dp)
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
    ) {
        PlayerArtistMenuItems(title, artists, onSelect)
    }
}

@Composable
private fun ResolvePlayerArtistsEffect(
    track: Track,
    expanded: Boolean,
    loaded: Boolean,
    resolveArtists: suspend (String) -> List<CollectionRef>,
    onResolved: (List<CollectionRef>) -> Unit,
    onSingle: (CollectionRef?) -> Unit
) {
    val currentOnResolved by rememberUpdatedState(onResolved)
    val currentOnSingle by rememberUpdatedState(onSingle)
    LaunchedEffect(track.id, track.artist, expanded) {
        if (!expanded || loaded) return@LaunchedEffect
        val resolved = resolveArtists(track.artist)
        if (resolved.size > 1) {
            currentOnResolved(resolved)
        } else {
            currentOnSingle(resolved.firstOrNull())
        }
    }
}

@Composable
private fun PlayerArtistMenuItems(
    title: String,
    artists: List<CollectionRef>,
    onSelect: (CollectionRef) -> Unit
) {
    Text(
        text = title,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 6.dp)
    )
    if (artists.isEmpty()) {
        Box(Modifier.fillMaxWidth().padding(vertical = 24.dp), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
        }
    }
    artists.forEach { artist ->
        DropdownMenuItem(
            text = {
                Text(
                    text = artist.title,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(start = 4.dp)
                )
            },
            leadingIcon = {
                Artwork(url = artist.artworkUrl, modifier = Modifier.size(40.dp), cornerRadius = 20.dp, iconSize = 18.dp)
            },
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            onClick = { onSelect(artist) }
        )
    }
}
