package com.luc4n3x.levyra.ui.localmode

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.luc4n3x.levyra.data.local.LocalMediaEntity
import com.luc4n3x.levyra.data.locallibrary.LocalAlbumGroup
import com.luc4n3x.levyra.data.locallibrary.LocalArtistGroup
import com.luc4n3x.levyra.data.locallibrary.LocalFolderGroup
import com.luc4n3x.levyra.data.locallibrary.LocalFolderNode
import com.luc4n3x.levyra.data.locallibrary.LocalFolderTree
import com.luc4n3x.levyra.data.locallibrary.LocalTagEdits
import com.luc4n3x.levyra.data.locallibrary.LocalTagWriteResult
import com.luc4n3x.levyra.data.locallibrary.isSafeTagEditorFormat
import com.luc4n3x.levyra.data.locallibrary.localArtworkModel
import com.luc4n3x.levyra.domain.LibrarySort
import com.luc4n3x.levyra.domain.LibrarySortDirection
import com.luc4n3x.levyra.domain.Track
import com.luc4n3x.levyra.ui.components.LevyraPlayAllIconButton
import com.luc4n3x.levyra.ui.i18n.LevyraStrings
import com.luc4n3x.levyra.ui.i18n.LocalLevyraStrings
import com.luc4n3x.levyra.ui.i18n.LocalModeCopy
import com.luc4n3x.levyra.ui.i18n.formatLibraryDuration
import com.luc4n3x.levyra.ui.i18n.localLibraryRecentFilterLabel
import com.luc4n3x.levyra.ui.i18n.localModeCopy
import com.luc4n3x.levyra.ui.library.LibraryArtwork
import com.luc4n3x.levyra.ui.library.LibraryTrackRow
import com.luc4n3x.levyra.ui.library.LocalFolderHideButton
import com.luc4n3x.levyra.ui.library.LocalLibraryQualityFilter
import com.luc4n3x.levyra.ui.library.LocalTagEditorSheet
import com.luc4n3x.levyra.ui.library.directionLabel
import com.luc4n3x.levyra.ui.library.libraryLabel
import com.luc4n3x.levyra.ui.library.localAudioSummary
import com.luc4n3x.levyra.ui.theme.AppleMusicDesign
import com.luc4n3x.levyra.ui.theme.LevyraCyan
import com.luc4n3x.levyra.ui.theme.LevyraIsAppleMusic
import com.luc4n3x.levyra.ui.theme.LevyraIsSpotify
import com.luc4n3x.levyra.ui.theme.LevyraMuted
import com.luc4n3x.levyra.ui.theme.LevyraText
import com.luc4n3x.levyra.ui.theme.PrismDesign
import com.luc4n3x.levyra.ui.theme.SpotifyDesign
import com.luc4n3x.levyra.viewmodel.LibraryViewModel

internal sealed interface LocalModeDetailTarget {
    val key: String
    val typeName: String

    data class Album(override val key: String) : LocalModeDetailTarget {
        override val typeName: String get() = "album"
    }

    data class Artist(override val key: String) : LocalModeDetailTarget {
        override val typeName: String get() = "artist"
    }

    data class Folder(override val key: String) : LocalModeDetailTarget {
        override val typeName: String get() = "folder"
    }

    companion object {
        fun of(typeName: String?, key: String?): LocalModeDetailTarget? = when {
            key == null -> null
            typeName == "album" -> Album(key)
            typeName == "artist" -> Artist(key)
            typeName == "folder" -> Folder(key)
            else -> null
        }
    }
}

internal fun localModeHorizontalGutter(): Dp = when {
    LevyraIsSpotify -> SpotifyDesign.gutter
    LevyraIsAppleMusic -> AppleMusicDesign.gutter
    else -> 18.dp
}

internal fun Modifier.localModeBleedHorizontal(gutter: Dp): Modifier = layout { measurable, constraints ->
    val extraPx = (gutter * 2).roundToPx()
    val looseWidth = if (constraints.maxWidth == androidx.compose.ui.unit.Constraints.Infinity) {
        constraints.maxWidth
    } else {
        constraints.maxWidth + extraPx
    }
    val placeable = measurable.measure(constraints.copy(minWidth = 0, maxWidth = looseWidth))
    layout(placeable.width - extraPx.coerceAtMost(placeable.width), placeable.height) {
        placeable.placeRelative(-gutter.roundToPx(), 0)
    }
}

internal fun openAppStorageSettings(context: Context) {
    val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
        data = Uri.fromParts("package", context.packageName, null)
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    runCatching { context.startActivity(intent) }
}

@Composable
internal fun LocalModeTopHeader(
    title: String,
    subtitle: String,
    scanning: Boolean,
    onOpenSort: (() -> Unit)? = null,
    onQuickScan: (() -> Unit)? = null,
    onFullScan: (() -> Unit)? = null,
    onRebuildDownloads: (() -> Unit)? = null,
    onOpenSettings: (() -> Unit)? = null,
    trailingExtra: (@Composable () -> Unit)? = null
) {
    val strings = LocalLevyraStrings.current
    var scanMenuOpen by remember { mutableStateOf(false) }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 10.dp, bottom = 6.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = title,
                    color = LevyraText,
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Black,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.semantics { heading() }
                )
                if (subtitle.isNotBlank()) {
                    Text(
                        text = subtitle,
                        color = LevyraMuted,
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            if (trailingExtra != null) {
                trailingExtra()
            }
            if (onOpenSort != null) {
                IconButton(onClick = onOpenSort, modifier = Modifier.size(48.dp)) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Sort,
                        contentDescription = localModeCopy(strings.code).sortTitle,
                        tint = LevyraText
                    )
                }
            }
            if (onQuickScan != null) {
                Box {
                    if (scanning) {
                        Box(modifier = Modifier.size(48.dp), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(
                                color = LevyraCyan,
                                strokeWidth = 2.2.dp,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    } else {
                        IconButton(
                            onClick = {
                                if (onFullScan != null) scanMenuOpen = true else onQuickScan()
                            },
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = strings.localScanQuick,
                                tint = LevyraText
                            )
                        }
                        DropdownMenu(expanded = scanMenuOpen, onDismissRequest = { scanMenuOpen = false }) {
                            DropdownMenuItem(
                                text = { Text(strings.localScanQuick) },
                                onClick = {
                                    scanMenuOpen = false
                                    onQuickScan()
                                }
                            )
                            if (onFullScan != null) {
                                DropdownMenuItem(
                                    text = { Text(strings.localScanFull) },
                                    onClick = {
                                        scanMenuOpen = false
                                        onFullScan()
                                    }
                                )
                            }
                            if (onRebuildDownloads != null) {
                                DropdownMenuItem(
                                    text = { Text(strings.localRebuildLevyra) },
                                    onClick = {
                                        scanMenuOpen = false
                                        onRebuildDownloads()
                                    }
                                )
                            }
                        }
                    }
                }
            }
            if (onOpenSettings != null) {
                IconButton(onClick = onOpenSettings, modifier = Modifier.size(48.dp)) {
                    Icon(
                        imageVector = Icons.Rounded.Settings,
                        contentDescription = strings.settings,
                        tint = LevyraText
                    )
                }
            }
        }
        if (scanning) {
            LinearProgressIndicator(
                color = LevyraCyan,
                trackColor = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.6f),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.5.dp)
                    .clip(CircleShape)
            )
        }
    }
}

@Composable
internal fun LocalModePlayShuffleBar(
    enabled: Boolean,
    onPlayAll: () -> Unit,
    onShuffle: () -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalLevyraStrings.current
    val shape = RoundedCornerShape(PrismDesign.controlCorner)
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Button(
            onClick = onPlayAll,
            enabled = enabled,
            shape = shape,
            colors = ButtonDefaults.buttonColors(
                containerColor = scheme.primary,
                contentColor = scheme.onPrimary
            ),
            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 12.dp),
            modifier = Modifier
                .weight(1f)
                .heightIn(min = 48.dp)
        ) {
            Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(6.dp))
            Text(
                text = strings.play,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        FilledTonalButton(
            onClick = onShuffle,
            enabled = enabled,
            shape = shape,
            colors = ButtonDefaults.filledTonalButtonColors(
                containerColor = scheme.secondaryContainer,
                contentColor = scheme.onSecondaryContainer
            ),
            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 12.dp),
            modifier = Modifier
                .weight(1f)
                .heightIn(min = 48.dp)
        ) {
            Icon(Icons.Rounded.Shuffle, contentDescription = null, modifier = Modifier.size(19.dp))
            Spacer(Modifier.width(6.dp))
            Text(
                text = localModeCopy(strings.code).shuffle,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
internal fun <T> LocalModeFilterStrip(
    items: List<T>,
    selected: T,
    labelOf: (T) -> String,
    keyOf: (T) -> String,
    gutter: Dp,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(PrismDesign.controlCorner)
    LazyRow(
        modifier = modifier
            .fillMaxWidth()
            .localModeBleedHorizontal(gutter),
        contentPadding = PaddingValues(horizontal = gutter),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items(items, key = keyOf, contentType = { "local-mode-chip" }) { item ->
            val isSelected = item == selected
            FilterChip(
                selected = isSelected,
                onClick = { onSelect(item) },
                shape = shape,
                label = {
                    Text(
                        text = labelOf(item),
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                colors = FilterChipDefaults.filterChipColors(
                    containerColor = scheme.surfaceContainerHigh.copy(alpha = 0.72f),
                    labelColor = LevyraText,
                    selectedContainerColor = scheme.primaryContainer,
                    selectedLabelColor = scheme.onPrimaryContainer
                ),
                border = FilterChipDefaults.filterChipBorder(
                    enabled = true,
                    selected = isSelected,
                    borderColor = scheme.outlineVariant.copy(alpha = 0.35f),
                    selectedBorderColor = Color.Transparent
                )
            )
        }
    }
}

@Composable
internal fun LocalModeQualityChipRow(
    filters: List<LocalLibraryQualityFilter>,
    selected: LocalLibraryQualityFilter,
    gutter: Dp,
    onSelect: (LocalLibraryQualityFilter) -> Unit
) {
    val strings = LocalLevyraStrings.current
    val copy = remember(strings.code) { localModeCopy(strings.code) }
    LocalModeFilterStrip(
        items = filters,
        selected = selected,
        labelOf = { filter ->
            when (filter) {
                LocalLibraryQualityFilter.All -> copy.allResults
                LocalLibraryQualityFilter.Lossless -> "Lossless"
                LocalLibraryQualityFilter.HighBitrate -> "320 kbps+"
                LocalLibraryQualityFilter.Recent -> strings.localLibraryRecentFilterLabel()
            }
        },
        keyOf = { "quality-${it.name}" },
        gutter = gutter,
        onSelect = onSelect
    )
}

@Composable
internal fun LocalModePermissionPrompt(
    showSettingsFallback: Boolean,
    onRequestPermission: () -> Unit,
    onOpenAppSettings: () -> Unit,
    onExitLocalMode: () -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalLevyraStrings.current
    val copy = remember(strings.code) { localModeCopy(strings.code) }
    val scheme = MaterialTheme.colorScheme
    Surface(
        color = scheme.surfaceContainerHigh.copy(alpha = 0.76f),
        border = BorderStroke(1.dp, scheme.outlineVariant.copy(alpha = 0.25f)),
        shape = RoundedCornerShape(PrismDesign.surfaceCorner),
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 20.dp)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 24.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                color = scheme.primaryContainer,
                shape = RoundedCornerShape(PrismDesign.tileCorner),
                modifier = Modifier.size(60.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Lock,
                    contentDescription = null,
                    tint = scheme.onPrimaryContainer,
                    modifier = Modifier.padding(16.dp)
                )
            }
            Text(
                text = copy.permissionTitle,
                color = LevyraText,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )
            Text(
                text = copy.permissionBody,
                color = LevyraMuted,
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(4.dp))
            Button(
                onClick = if (showSettingsFallback) onOpenAppSettings else onRequestPermission,
                shape = RoundedCornerShape(PrismDesign.controlCorner),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
            ) {
                Text(
                    text = if (showSettingsFallback) copy.openAppSettings else strings.localGrantPermission,
                    fontWeight = FontWeight.Bold
                )
            }
            if (showSettingsFallback) {
                OutlinedButton(
                    onClick = onRequestPermission,
                    shape = RoundedCornerShape(PrismDesign.controlCorner),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                ) {
                    Text(strings.localGrantPermission)
                }
            }
            TextButton(
                onClick = onExitLocalMode,
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text(copy.exitAction, color = LevyraMuted)
            }
        }
    }
}

@Composable
internal fun LocalModeEmptyLibraryCard(
    scanning: Boolean,
    onRescan: () -> Unit,
    onExitLocalMode: () -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalLevyraStrings.current
    val copy = remember(strings.code) { localModeCopy(strings.code) }
    val scheme = MaterialTheme.colorScheme
    Surface(
        color = scheme.surfaceContainerHigh.copy(alpha = 0.72f),
        border = BorderStroke(1.dp, scheme.outlineVariant.copy(alpha = 0.22f)),
        shape = RoundedCornerShape(PrismDesign.surfaceCorner),
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 20.dp)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 24.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                color = scheme.secondaryContainer,
                shape = RoundedCornerShape(PrismDesign.tileCorner),
                modifier = Modifier.size(60.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.LibraryMusic,
                    contentDescription = null,
                    tint = scheme.onSecondaryContainer,
                    modifier = Modifier.padding(16.dp)
                )
            }
            Text(
                text = if (scanning) strings.localScanning else copy.emptyTitle,
                color = LevyraText,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )
            Text(
                text = copy.emptyBody,
                color = LevyraMuted,
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center
            )
            if (!scanning) {
                Spacer(Modifier.height(4.dp))
                Button(
                    onClick = onRescan,
                    shape = RoundedCornerShape(PrismDesign.controlCorner),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                ) {
                    Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(strings.localScanFull, fontWeight = FontWeight.Bold)
                }
                TextButton(
                    onClick = onExitLocalMode,
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text(copy.exitAction, color = LevyraMuted)
                }
            }
        }
    }
}

@Composable
internal fun LocalModeAlbumTile(
    album: LocalAlbumGroup,
    onClick: () -> Unit,
    onPlay: () -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalLevyraStrings.current
    val copy = remember(strings.code) { localModeCopy(strings.code) }
    val corner = PrismDesign.tileCorner
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(corner))
            .clickable(onClick = onClick)
            .padding(bottom = 4.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(RoundedCornerShape(corner))
                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
        ) {
            if (album.artworkModel.isNotBlank()) {
                LibraryArtwork(
                    url = album.artworkModel,
                    title = album.title,
                    modifier = Modifier.fillMaxSize(),
                    shape = RoundedCornerShape(corner),
                    selected = false
                )
            } else {
                Icon(
                    imageVector = Icons.Rounded.Album,
                    contentDescription = null,
                    tint = LevyraMuted,
                    modifier = Modifier
                        .align(Alignment.Center)
                        .size(44.dp)
                )
            }
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(8.dp)
            ) {
                LevyraPlayAllIconButton(onClick = onPlay, size = 34.dp)
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = album.title.ifBlank { strings.localUnknownAlbum },
                color = LevyraText,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = listOf(
                    album.artist.ifBlank { strings.localUnknownArtist },
                    copy.formatTrackCount(album.tracks.size)
                ).joinToString(" · "),
                color = LevyraMuted,
                style = MaterialTheme.typography.bodySmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
internal fun LocalModeArtistItemRow(
    artist: LocalArtistGroup,
    onClick: () -> Unit,
    onPlay: () -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalLevyraStrings.current
    val copy = remember(strings.code) { localModeCopy(strings.code) }
    Surface(
        color = Color.Transparent,
        shape = RoundedCornerShape(PrismDesign.tileCorner),
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(PrismDesign.tileCorner))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (artist.artworkModel.isNotBlank()) {
                LibraryArtwork(
                    url = artist.artworkModel,
                    title = artist.name,
                    modifier = Modifier.size(54.dp),
                    shape = CircleShape,
                    selected = false
                )
            } else {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    shape = CircleShape,
                    modifier = Modifier.size(54.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Person,
                        contentDescription = null,
                        tint = LevyraMuted,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = artist.name.ifBlank { strings.localUnknownArtist },
                    color = LevyraText,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${copy.formatAlbumCount(artist.albumCount)} · ${copy.formatTrackCount(artist.tracks.size)}",
                    color = LevyraMuted,
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            LevyraPlayAllIconButton(onClick = onPlay, size = 34.dp)
        }
    }
}

@Composable
internal fun LocalModeFolderItemRow(
    folder: LocalFolderGroup,
    node: LocalFolderNode?,
    onClick: () -> Unit,
    onPlay: () -> Unit,
    onHide: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalLevyraStrings.current
    val copy = remember(strings.code) { localModeCopy(strings.code) }
    val corner = PrismDesign.tileCorner
    Surface(
        color = Color.Transparent,
        shape = RoundedCornerShape(corner),
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(corner))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                shape = RoundedCornerShape(corner),
                modifier = Modifier.size(50.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Folder,
                    contentDescription = null,
                    tint = LevyraCyan,
                    modifier = Modifier.padding(13.dp)
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = folder.name.ifBlank { folder.volumeName },
                    color = LevyraText,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = listOf(
                        folder.path,
                        copy.formatTrackCount(folder.tracks.size)
                    ).filter(String::isNotBlank).joinToString(" · "),
                    color = LevyraMuted,
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            LocalFolderHideButton(node, onHide, modifier = Modifier.size(44.dp), iconSize = 19.dp)
            LevyraPlayAllIconButton(onClick = onPlay, size = 34.dp)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun LocalModeSortSheet(
    sort: LibrarySort,
    direction: LibrarySortDirection,
    onSelectSort: (LibrarySort, LibrarySortDirection) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            LocalModeSortSheetHeader(sort, direction, onSelectSort)
            LibrarySort.entries.forEach { option ->
                val selected = option == sort
                LocalModeSortOption(option = option, selected = selected) {
                    onSelectSort(option, localModeNextSortDirection(option, selected, direction))
                    onDismiss()
                }
            }
        }
    }
}

private fun LibrarySortDirection.flipped(): LibrarySortDirection =
    if (this == LibrarySortDirection.Ascending) LibrarySortDirection.Descending else LibrarySortDirection.Ascending

private fun localModeNextSortDirection(
    option: LibrarySort,
    selected: Boolean,
    direction: LibrarySortDirection
): LibrarySortDirection = when {
    selected -> direction.flipped()
    option == LibrarySort.Recent -> LibrarySortDirection.Descending
    else -> LibrarySortDirection.Ascending
}

@Composable
private fun LocalModeSortSheetHeader(
    sort: LibrarySort,
    direction: LibrarySortDirection,
    onSelectSort: (LibrarySort, LibrarySortDirection) -> Unit
) {
    val strings = LocalLevyraStrings.current
    val copy = remember(strings.code) { localModeCopy(strings.code) }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = copy.sortTitle,
            color = LevyraText,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold
        )
        FilledTonalButton(
            onClick = { onSelectSort(sort, direction.flipped()) },
            shape = RoundedCornerShape(PrismDesign.controlCorner),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
        ) {
            Icon(
                imageVector = if (direction == LibrarySortDirection.Ascending) {
                    Icons.Rounded.ArrowUpward
                } else {
                    Icons.Rounded.ArrowDownward
                },
                contentDescription = null,
                modifier = Modifier.size(16.dp)
            )
            Spacer(Modifier.width(6.dp))
            Text(sort.directionLabel(direction, strings), fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun LocalModeSortOption(option: LibrarySort, selected: Boolean, onClick: () -> Unit) {
    val strings = LocalLevyraStrings.current
    Surface(
        color = if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f) else Color.Transparent,
        shape = RoundedCornerShape(PrismDesign.controlCorner),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(PrismDesign.controlCorner))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = option.libraryLabel(strings),
                color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else LevyraText,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
            )
            if (selected) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

private class LocalModeDetailContent(
    val title: String,
    val subtitle: String,
    val artwork: String,
    val fallbackIcon: ImageVector,
    val circularArtwork: Boolean,
    val tracks: List<Track>,
    val artistAlbums: List<LocalAlbumGroup>,
    val artistJumpKey: String?,
    val folderKey: String?,
    val subfolders: List<LocalFolderGroup> = emptyList(),
    val listedTracks: List<Track> = tracks,
    val parentFolderKey: String? = null
)

private fun localModeAlbumDetail(
    album: LocalAlbumGroup,
    artists: List<LocalArtistGroup>,
    strings: LevyraStrings,
    copy: LocalModeCopy
) = LocalModeDetailContent(
    title = album.title.ifBlank { strings.localUnknownAlbum },
    subtitle = listOf(
        album.artist.ifBlank { strings.localUnknownArtist },
        album.year,
        copy.formatTrackCount(album.tracks.size),
        strings.formatLibraryDuration(album.durationMs)
    ).filter(String::isNotBlank).joinToString(" · "),
    artwork = album.artworkModel,
    fallbackIcon = Icons.Rounded.Album,
    circularArtwork = false,
    tracks = album.tracks,
    artistAlbums = emptyList(),
    artistJumpKey = artists.firstOrNull { it.name.equals(album.artist, ignoreCase = true) }?.key,
    folderKey = null
)

private fun localModeArtistDetail(
    artist: LocalArtistGroup,
    albums: List<LocalAlbumGroup>,
    strings: LevyraStrings,
    copy: LocalModeCopy
): LocalModeDetailContent {
    val artistTrackUris = artist.tracks.mapTo(HashSet()) { it.streamUrl }
    return LocalModeDetailContent(
        title = artist.name.ifBlank { strings.localUnknownArtist },
        subtitle = "${copy.formatAlbumCount(artist.albumCount)} · ${copy.formatTrackCount(artist.tracks.size)}",
        artwork = artist.artworkModel,
        fallbackIcon = Icons.Rounded.Person,
        circularArtwork = true,
        tracks = artist.tracks,
        artistAlbums = albums.filter { candidate -> candidate.tracks.any { it.streamUrl in artistTrackUris } },
        artistJumpKey = null,
        folderKey = null
    )
}

private fun localModeFolderDetail(
    node: LocalFolderNode,
    tree: LocalFolderTree,
    strings: LevyraStrings,
    copy: LocalModeCopy
): LocalModeDetailContent {
    val folder = node.group
    return LocalModeDetailContent(
        title = folder.name.ifBlank { folder.volumeName },
        subtitle = listOf(
            folder.path,
            copy.formatTrackCount(folder.tracks.size),
            strings.formatLibraryDuration(folder.durationMs)
        ).filter(String::isNotBlank).joinToString(" · "),
        artwork = folder.tracks.firstOrNull()?.thumbnailUrl.orEmpty(),
        fallbackIcon = Icons.Rounded.Folder,
        circularArtwork = false,
        tracks = folder.tracks,
        artistAlbums = emptyList(),
        artistJumpKey = null,
        folderKey = folder.key,
        subfolders = tree.children(folder.key),
        listedTracks = node.ownTracks,
        parentFolderKey = node.parentKey
    )
}

private fun localModeDetailContent(
    target: LocalModeDetailTarget,
    albums: List<LocalAlbumGroup>,
    artists: List<LocalArtistGroup>,
    folderTree: LocalFolderTree,
    strings: LevyraStrings,
    copy: LocalModeCopy
): LocalModeDetailContent? = when (target) {
    is LocalModeDetailTarget.Album ->
        albums.firstOrNull { it.key == target.key }?.let { localModeAlbumDetail(it, artists, strings, copy) }
    is LocalModeDetailTarget.Artist ->
        artists.firstOrNull { it.key == target.key }?.let { localModeArtistDetail(it, albums, strings, copy) }
    is LocalModeDetailTarget.Folder ->
        folderTree.nodes[target.key]?.let { localModeFolderDetail(it, folderTree, strings, copy) }
}

@Composable
internal fun LocalModeDetailScreen(
    target: LocalModeDetailTarget,
    albums: List<LocalAlbumGroup>,
    artists: List<LocalArtistGroup>,
    folderTree: LocalFolderTree,
    libraryFolderTree: LocalFolderTree,
    mediaByUri: Map<String, LocalMediaEntity>,
    currentTrack: Track?,
    isPlaying: Boolean,
    favoriteIds: Set<String>,
    unavailableUris: Set<String>,
    bottomPadding: Dp,
    onBack: () -> Unit,
    onOpenAlbum: (String) -> Unit,
    onOpenArtist: (String) -> Unit,
    onPlayTracks: (List<Track>, Track) -> Unit,
    onShuffleTracks: (List<Track>) -> Unit,
    onAddToQueue: (Track) -> Unit,
    onToggleFavorite: (Track) -> Unit,
    onAddToPlaylist: (Track) -> Unit,
    onEditTags: (Track) -> Unit,
    onTrackActions: (Track) -> Unit,
    onHideFolder: (String) -> Unit,
    onOpenFolder: (String) -> Unit
) {
    val strings = LocalLevyraStrings.current
    val copy = remember(strings.code) { localModeCopy(strings.code) }
    val gutter = localModeHorizontalGutter()
    val content = remember(target, albums, artists, folderTree, strings, copy) {
        localModeDetailContent(target, albums, artists, folderTree, strings, copy)
    }
    val scrollStates = rememberSaveableStateHolder()
    val stateKey = "${target.typeName}:${target.key}"
    val parentFolderKey = content?.parentFolderKey
    val back = {
        if (parentFolderKey != null) {
            scrollStates.removeState(stateKey)
            onOpenFolder(parentFolderKey)
        } else {
            onBack()
        }
    }
    BackHandler(onBack = back)
    if (content == null) {
        LaunchedEffect(target) { onBack() }
        return
    }
    val tracks = content.listedTracks

    scrollStates.SaveableStateProvider(stateKey) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding(),
            contentPadding = PaddingValues(start = gutter, end = gutter, top = 8.dp, bottom = bottomPadding),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item(key = "detail-nav", contentType = "detail-nav") {
                LocalModeDetailNav(content.folderKey?.let(libraryFolderTree.nodes::get), back, onHideFolder)
            }
            item(key = "detail-hero", contentType = "detail-hero") {
                LocalModeDetailHero(content, onOpenArtist, onPlayTracks, onShuffleTracks)
            }
            if (content.artistAlbums.isNotEmpty()) {
                localModeDetailArtistAlbums(content.artistAlbums, gutter, strings, onOpenAlbum, onPlayTracks)
            }
            items(content.subfolders, key = { "detail-folder-${it.key}" }, contentType = { "local-folder" }) { folder ->
                LocalModeFolderItemRow(
                    folder = folder,
                    node = libraryFolderTree.nodes[folder.key],
                    onClick = { onOpenFolder(folder.key) },
                    onPlay = { folder.tracks.firstOrNull()?.let { onPlayTracks(folder.tracks, it) } },
                    onHide = onHideFolder
                )
            }
            items(tracks, key = { "detail-track-${it.streamUrl}" }, contentType = { "local-track" }) { track ->
                val media = mediaByUri[track.streamUrl]
                LibraryTrackRow(
                    track = track,
                    selected = false,
                    selectionActive = false,
                    isCurrent = currentTrack?.streamUrl == track.streamUrl,
                    isPlaying = isPlaying && currentTrack?.streamUrl == track.streamUrl,
                    isFavorite = track.id in favoriteIds,
                    isDownloaded = true,
                    downloadProgress = null,
                    metadata = if (track.streamUrl in unavailableUris) {
                        strings.localFileUnavailable
                    } else {
                        media?.localAudioSummary()
                    },
                    onClick = { onPlayTracks(tracks, track) },
                    onLongClick = { onTrackActions(track) },
                    onFavorite = { onToggleFavorite(track) },
                    onDownload = {},
                    onQueue = { onAddToQueue(track) },
                    onAddToPlaylist = { onAddToPlaylist(track) },
                    onEditTags = media?.takeIf { it.isSafeTagEditorFormat() }?.let { { onEditTags(track) } }
                )
            }
        }
    }
}

@Composable
private fun LocalModeDetailNav(folder: LocalFolderNode?, onBack: () -> Unit, onHideFolder: (String) -> Unit) {
    val strings = LocalLevyraStrings.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        IconButton(onClick = onBack, modifier = Modifier.size(48.dp)) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = strings.back,
                tint = LevyraText
            )
        }
        LocalFolderHideButton(
            node = folder,
            onHide = { folderKey ->
                onHideFolder(folderKey)
                onBack()
            },
            modifier = Modifier.size(48.dp)
        )
    }
}

@Composable
private fun LocalModeDetailHero(
    content: LocalModeDetailContent,
    onOpenArtist: (String) -> Unit,
    onPlayTracks: (List<Track>, Track) -> Unit,
    onShuffleTracks: (List<Track>) -> Unit
) {
    val tracks = content.tracks
    val artistJumpKey = content.artistJumpKey
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        LocalModeDetailArtwork(content)
        Text(
            text = content.title,
            color = LevyraText,
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Black,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.semantics { heading() }
        )
        Text(
            text = content.subtitle,
            color = if (artistJumpKey != null) LevyraCyan else LevyraMuted,
            style = MaterialTheme.typography.bodyMedium,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = if (artistJumpKey != null) {
                Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable { onOpenArtist(artistJumpKey) }
                    .padding(horizontal = 8.dp, vertical = 2.dp)
            } else {
                Modifier
            }
        )
        LocalModePlayShuffleBar(
            enabled = tracks.isNotEmpty(),
            onPlayAll = { tracks.firstOrNull()?.let { onPlayTracks(tracks, it) } },
            onShuffle = { onShuffleTracks(tracks) }
        )
    }
}

@Composable
private fun LocalModeDetailArtwork(content: LocalModeDetailContent) {
    val circular = content.circularArtwork
    val artSize = if (circular) 136.dp else 192.dp
    val artShape = if (circular) CircleShape else RoundedCornerShape(PrismDesign.artworkCorner)
    if (content.artwork.isNotBlank()) {
        LibraryArtwork(
            url = content.artwork,
            title = content.title,
            modifier = Modifier.size(artSize),
            shape = artShape,
            selected = false
        )
    } else {
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            shape = artShape,
            modifier = Modifier.size(artSize)
        ) {
            Icon(
                imageVector = content.fallbackIcon,
                contentDescription = null,
                tint = LevyraMuted,
                modifier = Modifier.padding(if (circular) 36.dp else 52.dp)
            )
        }
    }
}

@Composable
private fun LocalModeDetailSectionLabel(text: String, top: Dp) {
    Text(
        text = text,
        color = LevyraText,
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold,
        modifier = Modifier
            .padding(top = top, bottom = 2.dp)
            .semantics { heading() }
    )
}

private fun LazyListScope.localModeDetailArtistAlbums(
    artistAlbums: List<LocalAlbumGroup>,
    gutter: Dp,
    strings: LevyraStrings,
    onOpenAlbum: (String) -> Unit,
    onPlayTracks: (List<Track>, Track) -> Unit
) {
    item(key = "artist-albums-label", contentType = "section-label") {
        LocalModeDetailSectionLabel(strings.albumsPlain, top = 8.dp)
    }
    item(key = "artist-albums-row", contentType = "artist-albums-row") {
        LazyRow(
            modifier = Modifier
                .fillMaxWidth()
                .localModeBleedHorizontal(gutter),
            contentPadding = PaddingValues(horizontal = gutter),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(artistAlbums, key = { "artist-album-${it.key}" }, contentType = { "album-card" }) { itemAlbum ->
                LocalModeAlbumTile(
                    album = itemAlbum,
                    onClick = { onOpenAlbum(itemAlbum.key) },
                    onPlay = { itemAlbum.tracks.firstOrNull()?.let { onPlayTracks(itemAlbum.tracks, it) } },
                    modifier = Modifier.width(148.dp)
                )
            }
        }
    }
    item(key = "artist-songs-label", contentType = "section-label") {
        LocalModeDetailSectionLabel(strings.songsPlain, top = 12.dp)
    }
}

@Composable
internal fun LocalModeTagEditorHost(
    viewModel: LibraryViewModel,
    target: LocalMediaEntity?,
    onDismiss: () -> Unit
) {
    if (target == null) return
    val strings = LocalLevyraStrings.current
    var saving by remember(target.identityKey) { mutableStateOf(false) }
    var error by remember(target.identityKey) { mutableStateOf<String?>(null) }
    var embeddedLyrics by remember(target.identityKey) { mutableStateOf<String?>(null) }
    var pendingWrite by remember(target.identityKey) { mutableStateOf<Pair<LocalMediaEntity, LocalTagEdits>?>(null) }

    androidx.compose.runtime.LaunchedEffect(target.identityKey) {
        viewModel.loadLocalEmbeddedLyrics(target.identityKey) { loaded ->
            embeddedLyrics = loaded
        }
    }

    fun handleResult(
        media: LocalMediaEntity,
        edits: LocalTagEdits,
        result: LocalTagWriteResult,
        allowPermission: Boolean,
        launchPermission: ((IntentSenderRequest) -> Unit)?
    ) {
        when (result) {
            is LocalTagWriteResult.Success -> {
                saving = false
                error = null
                onDismiss()
            }
            is LocalTagWriteResult.PermissionRequired -> {
                if (allowPermission && launchPermission != null) {
                    pendingWrite = media to edits
                    launchPermission(IntentSenderRequest.Builder(result.intentSender).build())
                } else {
                    saving = false
                    error = strings.localTagPermissionDenied
                }
            }
            LocalTagWriteResult.UnsupportedFormat -> {
                saving = false
                error = strings.localTagUnsupported
            }
            LocalTagWriteResult.FileTooLarge -> {
                saving = false
                error = strings.localTagTooLarge
            }
            LocalTagWriteResult.FileUnavailable -> {
                saving = false
                error = strings.localTagFileMissing
            }
            LocalTagWriteResult.WriteDenied -> {
                saving = false
                error = strings.localTagPermissionDenied
            }
            LocalTagWriteResult.InsufficientSpace -> {
                saving = false
                error = strings.localTagNoSpace
            }
            LocalTagWriteResult.InvalidArtwork -> {
                saving = false
                error = strings.localTagArtworkInvalid
            }
            LocalTagWriteResult.Failed -> {
                saving = false
                error = strings.localTagWriteFailed
            }
        }
    }

    val writePermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult()
    ) { activityResult ->
        val pending = pendingWrite
        pendingWrite = null
        if (activityResult.resultCode == Activity.RESULT_OK && pending != null) {
            val (media, edits) = pending
            saving = true
            error = null
            viewModel.saveLocalAudioTags(media.identityKey, edits) { retry ->
                handleResult(media, edits, retry, allowPermission = false, launchPermission = null)
            }
        } else if (pending != null) {
            saving = false
            error = strings.localTagPermissionDenied
        }
    }

    LocalTagEditorSheet(
        media = target,
        artworkModel = localArtworkModel(target.contentUri, target.albumId, target.dateModifiedMs),
        embeddedLyrics = embeddedLyrics,
        saving = saving,
        error = error,
        onDismiss = { if (!saving) onDismiss() },
        onSave = { edits ->
            saving = true
            error = null
            viewModel.saveLocalAudioTags(target.identityKey, edits) { result ->
                handleResult(
                    media = target,
                    edits = edits,
                    result = result,
                    allowPermission = true,
                    launchPermission = writePermissionLauncher::launch
                )
            }
        }
    )
}
