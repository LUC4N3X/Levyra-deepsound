package com.luc4n3x.levyra.ui.library

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.collapse
import androidx.compose.ui.semantics.expand
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.graphics.shapes.Morph
import com.luc4n3x.levyra.domain.Playlist
import com.luc4n3x.levyra.domain.PlaylistCoverMode
import com.luc4n3x.levyra.domain.Track
import com.luc4n3x.levyra.domain.containsTracks
import com.luc4n3x.levyra.domain.orderedLike
import com.luc4n3x.levyra.domain.playableTrackCount
import com.luc4n3x.levyra.ui.components.LevyraMediaTitle
import com.luc4n3x.levyra.ui.components.LevyraMorphShape
import com.luc4n3x.levyra.ui.components.LevyraUtilitySeed
import com.luc4n3x.levyra.ui.components.levyraGroupedListShape
import com.luc4n3x.levyra.ui.components.levyraUtilityColors
import com.luc4n3x.levyra.ui.homestudio.HomeStudioSkinTokens
import com.luc4n3x.levyra.ui.homestudio.rememberHomeStudioLocale
import com.luc4n3x.levyra.ui.i18n.LocalLevyraStrings
import com.luc4n3x.levyra.ui.theme.LevyraHapticAction
import com.luc4n3x.levyra.ui.theme.LevyraMuted
import com.luc4n3x.levyra.ui.theme.LevyraPanel
import com.luc4n3x.levyra.ui.theme.LevyraText
import com.luc4n3x.levyra.ui.theme.LocalLevyraHaptics
import com.luc4n3x.levyra.ui.theme.SkinChrome
import kotlinx.coroutines.launch

private class PickerLook(
    val tokens: HomeStudioSkinTokens,
    val sheet: Color,
    val sheetCorner: Dp,
    val row: Color,
    val button: Color,
    val create: Color,
    val onCreate: Color,
    val accent: Color,
    val onAccent: Color
)

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
private val PresenceMorph: Morph by lazy {
    Morph(MaterialShapes.Circle.normalized(), MaterialShapes.Cookie9Sided.normalized())
}

@Composable
private fun pickerLook(): PickerLook {
    val tokens = HomeStudioSkinTokens.current()
    if (!tokens.expressive) {
        return PickerLook(
            tokens = tokens,
            sheet = LevyraPanel,
            sheetCorner = SkinChrome.outerCorner,
            row = Color.Transparent,
            button = tokens.cardLifted,
            create = tokens.cardLifted,
            onCreate = LevyraText,
            accent = tokens.accent,
            onAccent = tokens.onAccent
        )
    }
    val scheme = MaterialTheme.colorScheme
    val tone = levyraUtilityColors(LevyraUtilitySeed)
    return PickerLook(
        tokens = tokens,
        sheet = scheme.surfaceContainerLow,
        sheetCorner = 36.dp,
        row = tokens.card,
        button = scheme.surfaceContainerHighest,
        create = tone.container,
        onCreate = tone.onContainer,
        accent = tone.accent,
        onAccent = tone.onAccent
    )
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun AddTracksToPlaylistDialog(
    tracks: List<Track>,
    playlists: List<Playlist>,
    onDismiss: () -> Unit,
    onAdd: (String) -> Unit,
    onCreate: (String) -> Unit,
    title: String? = null,
    presentLabel: String? = null,
    isPresent: (Playlist) -> Boolean = { it.containsTracks(tracks) }
) {
    val haptics = LocalLevyraHaptics.current
    val scope = rememberCoroutineScope()
    val look = pickerLook()
    val sheetState = rememberBottomSheetState(
        initialValue = SheetValue.Hidden,
        enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded)
    )
    val openingOrder = remember { playlists.map { it.id } }
    val orderedPlaylists = remember(playlists) { playlists.orderedLike(openingOrder) }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = look.sheetCorner, topEnd = look.sheetCorner),
        containerColor = look.sheet,
        contentColor = LevyraText
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxWidth().weight(1f, fill = false),
            contentPadding = PaddingValues(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            item(key = "picker-header", contentType = "picker-header") { PickerHeader(tracks, title, look) }
            item(key = "picker-create", contentType = "picker-create") {
                CreatePlaylistCard(look, startOpen = openingOrder.isEmpty()) { name ->
                    haptics.perform(LevyraHapticAction.Confirm)
                    onCreate(name)
                }
            }
            itemsIndexed(orderedPlaylists, key = { _, playlist -> playlist.id }, contentType = { _, _ -> "picker-playlist" }) { index, playlist ->
                val present = remember(playlist, tracks) { isPresent(playlist) }
                PlaylistPickerRow(
                    playlist = playlist,
                    present = present,
                    detail = presentLabel.takeIf { present }
                        ?: LocalLevyraStrings.current.formatTrackCount(playlist.playableTrackCount),
                    shape = if (look.tokens.expressive) levyraGroupedListShape(index, orderedPlaylists.size) else look.tokens.cardShape,
                    look = look,
                    onAdd = {
                        haptics.perform(LevyraHapticAction.Confirm)
                        onAdd(playlist.id)
                    },
                    modifier = Modifier.animateItem(
                        fadeInSpec = MaterialTheme.motionScheme.defaultEffectsSpec(),
                        placementSpec = MaterialTheme.motionScheme.defaultSpatialSpec()
                    )
                )
            }
        }
        if (!WindowInsets.isImeVisible) {
            PickerButton(
                label = LocalLevyraStrings.current.close,
                look = look,
                container = look.button,
                content = LevyraText,
                modifier = Modifier.padding(16.dp),
                onClick = { scope.launch { sheetState.hide() }.invokeOnCompletion { onDismiss() } }
            )
        }
    }
}

@Composable
private fun PickerHeader(tracks: List<Track>, albumTitle: String?, look: PickerLook) {
    val strings = LocalLevyraStrings.current
    val count = strings.formatTrackCount(tracks.size)
    val single = tracks.singleOrNull().takeIf { albumTitle == null }
    val album = tracks.firstOrNull()?.album.orEmpty().takeIf { albumTitle != null && it.isNotBlank() }
    val covers = remember(tracks) { tracks.distinctBy { it.thumbnailUrl } }
    Row(
        modifier = Modifier.fillMaxWidth().padding(start = 4.dp, end = 4.dp, bottom = 18.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        PlaylistCoverArt(
            coverMode = PlaylistCoverMode.AUTO,
            coverUrl = "",
            tracks = covers,
            contentDescription = null,
            modifier = Modifier.size(72.dp).clip(look.tokens.thumbShape)
        )
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = look.tokens.title(albumTitle ?: strings.addToPlaylist, rememberHomeStudioLocale()),
                color = look.accent,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.semantics { heading() }
            )
            LevyraMediaTitle(
                text = single?.title ?: album ?: count,
                explicit = single?.explicit == true,
                color = LevyraText,
                style = MaterialTheme.typography.headlineSmall.merge(look.tokens.display)
            )
            val detail = single?.artist ?: count.takeIf { album != null }
            if (!detail.isNullOrBlank()) {
                Text(
                    text = detail,
                    color = LevyraMuted,
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun CreatePlaylistCard(look: PickerLook, startOpen: Boolean, onCreate: (String) -> Unit) {
    val motion = MaterialTheme.motionScheme
    var open by rememberSaveable { mutableStateOf(startOpen) }
    val turn by animateFloatAsState(if (open) 45f else 0f, motion.defaultSpatialSpec(), label = "picker-create-turn")
    Surface(
        color = look.create,
        contentColor = look.onCreate,
        shape = if (look.tokens.expressive) levyraGroupedListShape(0, 1) else look.tokens.cardShape,
        modifier = Modifier.fillMaxWidth().padding(bottom = 14.dp)
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .semantics {
                        if (open) collapse { open = false; true } else expand { open = true; true }
                    }
                    .clickable(role = Role.Button) { open = !open }
                    .heightIn(min = 72.dp)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Box(
                    modifier = Modifier.size(52.dp).background(
                        look.accent,
                        if (look.tokens.expressive) MaterialShapes.Cookie9Sided.toShape() else look.tokens.thumbShape
                    ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Rounded.Add,
                        contentDescription = null,
                        tint = look.onAccent,
                        modifier = Modifier.size(26.dp).graphicsLayer { rotationZ = turn }
                    )
                }
                Text(
                    LocalLevyraStrings.current.createNewPlaylist,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
            }
            AnimatedVisibility(
                visible = open,
                enter = expandVertically(motion.defaultSpatialSpec()) + fadeIn(motion.defaultEffectsSpec()),
                exit = shrinkVertically(motion.defaultSpatialSpec()) + fadeOut(motion.fastEffectsSpec())
            ) {
                CreatePlaylistForm(look) { name ->
                    if (open) {
                        open = false
                        onCreate(name)
                    }
                }
            }
        }
    }
}

@Composable
private fun CreatePlaylistForm(look: PickerLook, onCreate: (String) -> Unit) {
    val strings = LocalLevyraStrings.current
    val focus = remember { FocusRequester() }
    var name by rememberSaveable { mutableStateOf("") }
    var focusRequested by rememberSaveable { mutableStateOf(false) }
    val create = { if (name.isNotBlank()) onCreate(name.trim()) }
    LaunchedEffect(Unit) {
        if (!focusRequested) {
            focus.requestFocus()
            focusRequested = true
        }
    }
    Column(
        modifier = Modifier.padding(start = 12.dp, end = 12.dp, bottom = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        OutlinedTextField(
            value = name,
            onValueChange = { name = it },
            singleLine = true,
            label = { Text(strings.newPlaylistName) },
            shape = look.tokens.thumbShape,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { create() }),
            colors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = look.onCreate,
                unfocusedTextColor = look.onCreate,
                cursorColor = look.accent,
                focusedBorderColor = look.accent,
                unfocusedBorderColor = look.onCreate.copy(alpha = 0.4f),
                focusedLabelColor = look.accent,
                unfocusedLabelColor = look.onCreate.copy(alpha = 0.8f)
            ),
            modifier = Modifier.fillMaxWidth().focusRequester(focus)
        )
        PickerButton(
            label = strings.createAndAdd,
            look = look,
            container = look.accent,
            content = look.onAccent,
            enabled = name.isNotBlank(),
            onClick = create
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun PlaylistPickerRow(
    playlist: Playlist,
    present: Boolean,
    detail: String,
    shape: Shape,
    look: PickerLook,
    onAdd: () -> Unit,
    modifier: Modifier = Modifier
) {
    val presence by animateFloatAsState(if (present) 1f else 0f, MaterialTheme.motionScheme.defaultSpatialSpec(), label = "picker-presence")
    Surface(
        selected = present,
        onClick = onAdd,
        enabled = !present,
        shape = shape,
        color = look.accent.copy(alpha = 0.12f * presence.coerceIn(0f, 1f)).compositeOver(look.row),
        contentColor = LevyraText,
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.heightIn(min = 72.dp).padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            LibraryArtwork(playlist.coverUrl, playlist.name, Modifier.size(52.dp), look.tokens.thumbShape, selected = false)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    playlist.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(detail, color = LevyraMuted, style = MaterialTheme.typography.bodySmall)
            }
            PresenceMark(presence, look)
        }
    }
}

@Composable
private fun PresenceMark(presence: Float, look: PickerLook) {
    val progress = presence.coerceIn(0f, 1f)
    Box(
        modifier = Modifier.size(36.dp).background(
            lerp(look.accent.copy(alpha = 0.16f), look.accent, progress),
            if (look.tokens.expressive) LevyraMorphShape(PresenceMorph, progress) else look.tokens.chipShape
        ),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            Icons.Rounded.Add,
            contentDescription = null,
            tint = look.accent,
            modifier = Modifier.size(20.dp).graphicsLayer {
                compositingStrategy = CompositingStrategy.ModulateAlpha
                alpha = 1f - progress
                rotationZ = 90f * progress
            }
        )
        Icon(
            Icons.Rounded.Check,
            contentDescription = null,
            tint = look.onAccent,
            modifier = Modifier.size(20.dp).graphicsLayer {
                compositingStrategy = CompositingStrategy.ModulateAlpha
                alpha = progress
                scaleX = presence
                scaleY = presence
            }
        )
    }
}

@Composable
private fun PickerButton(
    label: String,
    look: PickerLook,
    container: Color,
    content: Color,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        shape = look.tokens.controlShape,
        colors = ButtonDefaults.buttonColors(containerColor = container, contentColor = content),
        modifier = modifier.fillMaxWidth().heightIn(min = 56.dp)
    ) {
        Text(
            look.tokens.title(label, rememberHomeStudioLocale()),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center
        )
    }
}
