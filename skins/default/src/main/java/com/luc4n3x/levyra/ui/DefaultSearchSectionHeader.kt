package com.luc4n3x.levyra.ui

import androidx.compose.foundation.layout.heightIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.SmartDisplay
import androidx.compose.material.icons.rounded.Search
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.luc4n3x.levyra.domain.SearchFilter
import com.luc4n3x.levyra.ui.components.LevyraPastelAmber
import com.luc4n3x.levyra.ui.components.LevyraPastelLavender
import com.luc4n3x.levyra.ui.components.LevyraPastelPeriwinkle
import com.luc4n3x.levyra.ui.components.LevyraPastelRose
import com.luc4n3x.levyra.ui.components.LevyraSectionHeader
import com.luc4n3x.levyra.ui.components.LevyraSectionShowAll
import com.luc4n3x.levyra.ui.components.LevyraUtilitySeed

@Composable
internal fun DefaultSearchSectionHeader(
    title: String,
    section: SearchFilter,
    showAll: Boolean,
    onShowAll: () -> Unit
) {
    val (icon, seed) = when (section) {
        SearchFilter.Artists -> Icons.Rounded.Person to LevyraPastelRose
        SearchFilter.Albums -> Icons.Rounded.Album to LevyraPastelLavender
        SearchFilter.Playlists -> Icons.AutoMirrored.Rounded.QueueMusic to LevyraPastelPeriwinkle
        SearchFilter.Songs -> Icons.Rounded.MusicNote to LevyraPastelAmber
        SearchFilter.Videos -> Icons.Rounded.SmartDisplay to LevyraUtilitySeed
        SearchFilter.All -> Icons.Rounded.Search to LevyraUtilitySeed
    }
    LevyraSectionHeader(
        title = title,
        leadingIcon = icon,
        leadingSeed = seed,
        modifier = Modifier.heightIn(min = 48.dp),
        actions = { if (showAll) LevyraSectionShowAll(onClick = onShowAll) }
    )
}
