package com.luc4n3x.levyra.ui.homestudio

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.luc4n3x.levyra.domain.HiddenHomePlaylist
import com.luc4n3x.levyra.ui.LocalAnimationsEnabled
import com.luc4n3x.levyra.ui.theme.LevyraMuted
import com.luc4n3x.levyra.ui.theme.LevyraText

internal fun LazyListScope.hiddenHomePlaylistItems(
    playlists: List<HiddenHomePlaylist>,
    title: String,
    showLabel: String,
    tokens: HomeStudioSkinTokens,
    onShow: (String) -> Unit
) {
    if (playlists.isEmpty()) return
    item(key = "hidden-home-playlists", contentType = "composer-zone") { HomeEditorZoneHeader(title) }
    items(playlists, key = { "hidden-home-playlist-${it.id}" }, contentType = { "hidden-home-playlist" }) { playlist ->
        HiddenHomePlaylistRow(
            playlist = playlist,
            showLabel = showLabel,
            tokens = tokens,
            modifier = if (LocalAnimationsEnabled.current) Modifier.animateItem() else Modifier,
            onShow = { onShow(playlist.id) }
        )
    }
}

@Composable
private fun HiddenHomePlaylistRow(
    playlist: HiddenHomePlaylist,
    showLabel: String,
    tokens: HomeStudioSkinTokens,
    modifier: Modifier,
    onShow: () -> Unit
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(tokens.cardShape)
            .background(tokens.card)
            .heightIn(min = 72.dp)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Box(
            modifier = Modifier.size(52.dp).clip(tokens.thumbShape).background(tokens.cardLifted),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.AutoMirrored.Rounded.QueueMusic, contentDescription = null, tint = LevyraMuted)
            if (playlist.artworkUrl.isNotBlank()) {
                AsyncImage(playlist.artworkUrl, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
            }
        }
        Text(
            text = playlist.title,
            color = LevyraText,
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        FilledTonalIconButton(
            onClick = onShow,
            shape = tokens.controlShape,
            colors = IconButtonDefaults.filledTonalIconButtonColors(containerColor = tokens.accent.copy(alpha = 0.16f), contentColor = tokens.accent),
            modifier = Modifier.size(48.dp).semantics { contentDescription = "$showLabel: ${playlist.title}" }
        ) {
            Icon(Icons.Rounded.Visibility, contentDescription = null)
        }
    }
}
