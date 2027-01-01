package com.luc4n3x.levyra.ui.player

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.luc4n3x.levyra.domain.Track
import com.luc4n3x.levyra.ui.i18n.LocalLevyraStrings
import com.luc4n3x.levyra.ui.i18n.audioVersionCopy
import com.luc4n3x.levyra.viewmodel.PlayerViewModel
import com.luc4n3x.levyra.viewmodel.offersAudioVersions

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AudioVersionsSheet(viewModel: PlayerViewModel, onDismiss: () -> Unit) {
    val state by viewModel.audioVersions.collectAsStateWithLifecycle()
    LaunchedEffect(viewModel) { viewModel.loadAudioVersions() }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        AudioVersionsList(
            state = state,
            copy = audioVersionCopy(LocalLevyraStrings.current.code),
            onSelect = { videoId ->
                onDismiss()
                viewModel.selectAudioVersion(videoId)
            },
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 28.dp)
        )
    }
}

internal fun audioVersionsAction(track: Track, isVideoMode: Boolean, languageCode: String, onClick: () -> Unit): PlayerSheetAction? =
    PlayerSheetAction(
        key = "audio-versions",
        icon = Icons.Rounded.LibraryMusic,
        label = audioVersionCopy(languageCode).title,
        onClick = onClick
    ).takeIf { !isVideoMode && offersAudioVersions(track) }
