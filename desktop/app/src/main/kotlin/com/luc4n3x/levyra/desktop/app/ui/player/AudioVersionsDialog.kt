package com.luc4n3x.levyra.desktop.app.ui.player

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.luc4n3x.levyra.desktop.app.state.AudioVersionController
import com.luc4n3x.levyra.desktop.app.ui.i18n.LocalStrings
import com.luc4n3x.levyra.desktop.app.ui.icons.LevyraIcons
import com.luc4n3x.levyra.desktop.core.model.Track
import com.luc4n3x.levyra.ui.i18n.AudioVersionCopy
import com.luc4n3x.levyra.ui.i18n.audioVersionCopy
import com.luc4n3x.levyra.ui.player.AudioVersionsList

@Composable
internal fun AudioVersionsButton(controller: AudioVersionController, track: Track) {
    if (!controller.offers(track)) return
    val copy = audioVersionCopy(LocalStrings.current.languageCode)
    var open by remember(track.id) { mutableStateOf(false) }
    TextButton(onClick = { open = true }) {
        Icon(LevyraIcons.Disc, contentDescription = null, modifier = Modifier.size(18.dp))
        Text(copy.title)
    }
    if (open) AudioVersionsDialog(controller, track, copy) { open = false }
}

@Composable
private fun AudioVersionsDialog(controller: AudioVersionController, track: Track, copy: AudioVersionCopy, onClose: () -> Unit) {
    val state by controller.state.collectAsState()
    LaunchedEffect(controller, track.id) { controller.load(track) }
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(shape = RoundedCornerShape(28.dp), color = MaterialTheme.colorScheme.surfaceContainerLow, shadowElevation = 24.dp) {
            AudioVersionsList(
                state = state,
                copy = copy,
                onSelect = { videoId ->
                    onClose()
                    controller.choose(track, videoId)
                },
                contentPadding = PaddingValues(24.dp),
                modifier = Modifier.width(560.dp).heightIn(max = 680.dp)
            )
        }
    }
}
