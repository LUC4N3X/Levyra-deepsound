package com.luc4n3x.levyra.ui.player

import android.graphics.BitmapFactory
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Computer
import androidx.compose.material.icons.rounded.Devices
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Smartphone
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.luc4n3x.levyra.feature.relay.RelayCommand
import com.luc4n3x.levyra.feature.relay.RelayDevice
import com.luc4n3x.levyra.feature.relay.RelayLibraryPage
import com.luc4n3x.levyra.feature.relay.RelayLinkStatus
import com.luc4n3x.levyra.feature.relay.RelayNotice
import com.luc4n3x.levyra.feature.relay.RelayNoticeKind
import com.luc4n3x.levyra.feature.relay.RelayPlatform
import com.luc4n3x.levyra.feature.relay.RelayRemoteSnapshot
import com.luc4n3x.levyra.feature.relay.RelayRepeat
import com.luc4n3x.levyra.feature.relay.RelayState
import com.luc4n3x.levyra.feature.relay.RelayTrack
import com.luc4n3x.levyra.ui.i18n.LevyraStrings
import com.luc4n3x.levyra.ui.i18n.relayAllow
import com.luc4n3x.levyra.ui.i18n.relayConnected
import com.luc4n3x.levyra.ui.i18n.relayDeny
import com.luc4n3x.levyra.ui.i18n.relayPairingBody
import com.luc4n3x.levyra.ui.i18n.relayPairingTitle
import com.luc4n3x.levyra.ui.i18n.relayConnecting
import com.luc4n3x.levyra.ui.i18n.relayControl
import com.luc4n3x.levyra.ui.i18n.relayControllers
import com.luc4n3x.levyra.ui.i18n.relayDisconnect
import com.luc4n3x.levyra.ui.i18n.relayLibrary
import com.luc4n3x.levyra.ui.i18n.relayLibraryEmpty
import com.luc4n3x.levyra.ui.i18n.relayLibrarySearch
import com.luc4n3x.levyra.ui.i18n.relayLoadMore
import com.luc4n3x.levyra.ui.i18n.relayNearby
import com.luc4n3x.levyra.ui.i18n.relayNoTrusted
import com.luc4n3x.levyra.ui.i18n.relayRevoke
import com.luc4n3x.levyra.ui.i18n.relayTrusted
import com.luc4n3x.levyra.ui.i18n.relayVisible
import com.luc4n3x.levyra.ui.i18n.relayVisibleBody
import com.luc4n3x.levyra.ui.i18n.relayNoDevices
import com.luc4n3x.levyra.ui.i18n.relayNoticeBusy
import com.luc4n3x.levyra.ui.i18n.relayNoticeDenied
import com.luc4n3x.levyra.ui.i18n.relayNoticeIdentity
import com.luc4n3x.levyra.ui.i18n.relayNoticeLost
import com.luc4n3x.levyra.ui.i18n.relayNoticeNothing
import com.luc4n3x.levyra.ui.i18n.relayNoticeRevoked
import com.luc4n3x.levyra.ui.i18n.relayNoticeSkipped
import com.luc4n3x.levyra.ui.i18n.relayNoticeTransferFailed
import com.luc4n3x.levyra.ui.i18n.relayNothingPlaying
import com.luc4n3x.levyra.ui.i18n.relayOffline
import com.luc4n3x.levyra.ui.i18n.relayPairingCode
import com.luc4n3x.levyra.ui.i18n.relayPairingWaiting
import com.luc4n3x.levyra.ui.i18n.relayPairingWaitingBody
import com.luc4n3x.levyra.ui.i18n.relayPermissionAction
import com.luc4n3x.levyra.ui.i18n.relayPermissionBody
import com.luc4n3x.levyra.ui.i18n.relayPlayingHere
import com.luc4n3x.levyra.ui.i18n.relayPlayingOn
import com.luc4n3x.levyra.ui.i18n.relayQueue
import com.luc4n3x.levyra.ui.i18n.relayReconnecting
import com.luc4n3x.levyra.ui.i18n.relaySearching
import com.luc4n3x.levyra.ui.i18n.relaySubtitle
import com.luc4n3x.levyra.ui.i18n.relayTakeHere
import com.luc4n3x.levyra.ui.i18n.relayText
import com.luc4n3x.levyra.ui.i18n.relayThisDevice
import com.luc4n3x.levyra.ui.i18n.relayTitle
import com.luc4n3x.levyra.ui.i18n.relayTransfer
import com.luc4n3x.levyra.ui.i18n.relayVolume
import com.luc4n3x.levyra.ui.library.rememberLocalNetworkAccess
import com.luc4n3x.levyra.ui.theme.LevyraPlayerDesign
import com.luc4n3x.levyra.viewmodel.LevyraViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
internal fun RelayRouteChip(
    relay: RelayState,
    strings: LevyraStrings,
    contentColor: Color,
    containerColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val remote = relay.activeDevice?.takeIf { relay.controllingRemote }
    val label = remote?.let { relayText(strings.relayPlayingOn, device = it.name) } ?: strings.relayTitle
    Box(
        modifier = modifier
            .heightIn(min = 48.dp)
            .clickable(role = Role.Button, onClickLabel = strings.relayTitle, onClick = onClick)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center
    ) {
        Row(
            modifier = Modifier
                .height(40.dp)
                .clip(CircleShape)
                .background(containerColor)
                .padding(horizontal = 16.dp)
                .clearAndSetSemantics { },
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = relay.activeDevice?.platform?.relayIcon() ?: Icons.Rounded.Devices,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(8.dp))
            Text(label, color = contentColor, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
internal fun RelaySheet(
    viewModel: LevyraViewModel,
    relay: RelayState,
    strings: LevyraStrings,
    surfaces: PlayerSurfaceTokens,
    animated: Boolean,
    localHasQueue: Boolean,
    onDismiss: () -> Unit
) {
    val localNetwork = rememberLocalNetworkAccess()
    var granted by remember { mutableStateOf(localNetwork.granted) }
    LaunchedEffect(Unit) {
        localNetwork.ensure { result -> granted = result }
    }
    if (localNetwork.granted && !granted) granted = true
    DisposableEffect(granted) {
        if (granted) {
            viewModel.activateRelay()
            viewModel.setRelayBrowsing(true)
        }
        onDispose { if (granted) viewModel.setRelayBrowsing(false) }
    }
    PlayerSheetFrame(surfaces = surfaces, animated = animated, onDismiss = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 680.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = LevyraPlayerDesign.Gutter)
                .padding(bottom = LevyraPlayerDesign.SpaceXl)
                .animateContentSize(),
            verticalArrangement = Arrangement.spacedBy(LevyraPlayerDesign.SpaceLg)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    strings.relayTitle,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = surfaces.content,
                    modifier = Modifier.semantics { heading() }
                )
                Text(strings.relaySubtitle, style = MaterialTheme.typography.bodyMedium, color = surfaces.contentMuted)
            }
            if (!granted) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(strings.relayPermissionBody, style = MaterialTheme.typography.bodyMedium, color = surfaces.content)
                    FilledTonalButton(onClick = { localNetwork.ensure { result -> granted = result } }) {
                        Text(strings.relayPermissionAction)
                    }
                }
                return@Column
            }
            val activeDevice = relay.activeDevice
            AnimatedContent(
                targetState = activeDevice?.id,
                transitionSpec = { fadeIn() togetherWith fadeOut() },
                label = "relay-active"
            ) { activeId ->
                if (activeId == null || activeDevice == null) {
                    RelayDeviceRow(
                        icon = RelayPlatform.Android.relayIcon(),
                        name = relay.selfName,
                        status = strings.relayThisDevice + " · " + strings.relayPlayingHere,
                        highlighted = true,
                        surfaces = surfaces
                    )
                } else {
                    RelayActiveCard(viewModel, relay, activeDevice, strings, surfaces)
                }
            }
            if (relay.controllingRemote) {
                RelayRemoteBrowser(viewModel, relay, strings, surfaces)
            }
            if (relay.controllers.isNotEmpty()) {
                Text(
                    strings.relayControllers + ": " + relay.controllers.joinToString { it.name },
                    style = MaterialTheme.typography.labelLarge,
                    color = surfaces.contentMuted
                )
            }
            Text(
                strings.relayNearby,
                style = MaterialTheme.typography.titleSmall,
                color = surfaces.contentMuted,
                modifier = Modifier.semantics { heading() }
            )
            val others = relay.devices.filter { it.id != relay.activeDeviceId }
            if (others.isEmpty()) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp, color = surfaces.active)
                    Column {
                        Text(strings.relaySearching, style = MaterialTheme.typography.bodyMedium, color = surfaces.content)
                        Text(strings.relayNoDevices, style = MaterialTheme.typography.bodySmall, color = surfaces.contentMuted)
                    }
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    others.forEach { device ->
                        RelayNearbyRow(
                            device = device,
                            strings = strings,
                            surfaces = surfaces,
                            busy = relay.transferring,
                            canTransfer = localHasQueue && relay.activeDeviceId == null,
                            onControl = { viewModel.connectRelay(device.id) },
                            onTransfer = { viewModel.transferPlaybackTo(device.id) }
                        )
                    }
                }
            }
            RelayPrivacySection(viewModel, relay, strings, surfaces)
        }
    }
}

@Composable
private fun RelayPrivacySection(viewModel: LevyraViewModel, relay: RelayState, strings: LevyraStrings, surfaces: PlayerSurfaceTokens) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.weight(1f)) {
            Text(strings.relayVisible, style = MaterialTheme.typography.titleSmall, color = surfaces.content)
            Text(strings.relayVisibleBody, style = MaterialTheme.typography.bodySmall, color = surfaces.contentMuted)
        }
        androidx.compose.material3.Switch(checked = relay.visible, onCheckedChange = viewModel::setRelayVisible)
    }
    Text(
        strings.relayTrusted,
        style = MaterialTheme.typography.titleSmall,
        color = surfaces.contentMuted,
        modifier = Modifier.semantics { heading() }
    )
    if (relay.trusted.isEmpty()) {
        Text(strings.relayNoTrusted, style = MaterialTheme.typography.bodySmall, color = surfaces.contentMuted)
    }
    relay.trusted.forEach { device ->
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Box(Modifier.weight(1f)) {
                RelayDeviceRow(device.platform.relayIcon(), device.name, "", highlighted = false, surfaces = surfaces)
            }
            TextButton(onClick = { viewModel.revokeRelayDevice(device.deviceId) }) {
                Text(strings.relayRevoke, color = surfaces.content)
            }
        }
    }
}

@Composable
private fun RelayActiveCard(
    viewModel: LevyraViewModel,
    relay: RelayState,
    device: RelayDevice,
    strings: LevyraStrings,
    surfaces: PlayerSurfaceTokens
) {
    val link = relay.link
    val status = when (link) {
        RelayLinkStatus.Idle, RelayLinkStatus.Connecting -> strings.relayConnecting
        is RelayLinkStatus.Pairing -> relayText(strings.relayPairingWaiting, device = device.name)
        RelayLinkStatus.Connected -> strings.relayConnected
        is RelayLinkStatus.Lost -> strings.relayReconnecting
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(28.dp))
            .background(surfaces.tonal)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        RelayDeviceRow(device.platform.relayIcon(), device.name, status, highlighted = true, surfaces = surfaces)
        AnimatedVisibility(link is RelayLinkStatus.Pairing, enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) {
            val code = (link as? RelayLinkStatus.Pairing)?.code.orEmpty()
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(strings.relayPairingCode, style = MaterialTheme.typography.labelLarge, color = surfaces.contentMuted)
                Text(
                    code.chunked(3).joinToString(" "),
                    style = MaterialTheme.typography.displaySmall,
                    fontWeight = FontWeight.SemiBold,
                    color = surfaces.content,
                    modifier = Modifier.semantics { contentDescription = code.toList().joinToString(" ") }
                )
                Text(relayText(strings.relayPairingWaitingBody, device = device.name), style = MaterialTheme.typography.bodySmall, color = surfaces.contentMuted)
            }
        }
        val snapshot = relay.remote
        if (link == RelayLinkStatus.Connected && snapshot != null) {
            RelayRemotePlayer(viewModel, snapshot, strings, surfaces)
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            FilledTonalButton(
                onClick = viewModel::takeRelayPlaybackHere,
                enabled = link == RelayLinkStatus.Connected && !relay.transferring && snapshot?.state?.track != null
            ) {
                if (relay.transferring) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                    Spacer(Modifier.width(8.dp))
                }
                Text(strings.relayTakeHere)
            }
            TextButton(onClick = viewModel::disconnectRelay) { Text(strings.relayDisconnect, color = surfaces.content) }
        }
    }
}

@Composable
private fun RelayRemotePlayer(
    viewModel: LevyraViewModel,
    snapshot: RelayRemoteSnapshot,
    strings: LevyraStrings,
    surfaces: PlayerSurfaceTokens
) {
    val state = snapshot.state
    val track = state.track
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        RelayArtwork(viewModel, track, Modifier.size(64.dp), surfaces)
        Column(Modifier.weight(1f)) {
            Text(
                track?.title ?: strings.relayNothingPlaying,
                style = MaterialTheme.typography.titleMedium,
                color = surfaces.content,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (track != null) {
                Text(track.artist, style = MaterialTheme.typography.bodyMedium, color = surfaces.contentMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
    if (track == null) return
    RelaySeekBar(viewModel, snapshot, surfaces)
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        RelayControl(Icons.Rounded.Shuffle, strings.shuffle, state.shuffle, surfaces) {
            viewModel.sendRelayCommand(RelayCommand.Shuffle(!state.shuffle))
        }
        RelayControl(Icons.Rounded.SkipPrevious, strings.previous, false, surfaces) {
            viewModel.sendRelayCommand(RelayCommand.Previous)
        }
        FilledIconButton(
            onClick = { viewModel.sendRelayCommand(if (state.playing) RelayCommand.Pause else RelayCommand.Play) },
            modifier = Modifier.size(64.dp),
            colors = IconButtonDefaults.filledIconButtonColors(containerColor = surfaces.active, contentColor = surfaces.activeContent)
        ) {
            if (state.buffering) {
                CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.dp, color = surfaces.activeContent)
            } else {
                Icon(
                    if (state.playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = if (state.playing) strings.pause else strings.play,
                    modifier = Modifier.size(32.dp)
                )
            }
        }
        RelayControl(Icons.Rounded.SkipNext, strings.next, false, surfaces) {
            viewModel.sendRelayCommand(RelayCommand.Next)
        }
        RelayControl(
            if (state.repeat == RelayRepeat.One) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat,
            strings.repeat,
            state.repeat != RelayRepeat.Off,
            surfaces
        ) {
            val next = when (state.repeat) {
                RelayRepeat.Off -> RelayRepeat.All
                RelayRepeat.All -> RelayRepeat.One
                RelayRepeat.One -> RelayRepeat.Off
            }
            viewModel.sendRelayCommand(RelayCommand.Repeat(next))
        }
    }
    var volume by remember { mutableFloatStateOf(state.volume / 100f) }
    var adjusting by remember { mutableStateOf(false) }
    if (!adjusting) volume = state.volume / 100f
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Icon(Icons.Rounded.VolumeUp, contentDescription = null, tint = surfaces.contentMuted, modifier = Modifier.size(20.dp))
        Slider(
            value = volume,
            onValueChange = { adjusting = true; volume = it },
            onValueChangeFinished = {
                viewModel.sendRelayCommand(RelayCommand.Volume((volume * 100).toInt()))
                adjusting = false
            },
            modifier = Modifier.weight(1f).semantics { contentDescription = strings.relayVolume },
            colors = SliderDefaults.colors(thumbColor = surfaces.content, activeTrackColor = surfaces.content, inactiveTrackColor = surfaces.controlQuiet)
        )
    }
}

@Composable
private fun RelaySeekBar(viewModel: LevyraViewModel, snapshot: RelayRemoteSnapshot, surfaces: PlayerSurfaceTokens) {
    val state = snapshot.state
    val position by produceState(snapshot.positionAt(System.currentTimeMillis()), snapshot) {
        while (true) {
            value = snapshot.positionAt(System.currentTimeMillis())
            if (!state.playing) break
            delay(500)
        }
    }
    var scrubbing by remember(state.track?.id) { mutableStateOf<Float?>(null) }
    val duration = state.durationMs.coerceAtLeast(1L)
    Column {
        Slider(
            value = scrubbing ?: (position.toFloat() / duration).coerceIn(0f, 1f),
            onValueChange = { scrubbing = it },
            onValueChangeFinished = {
                scrubbing?.let { viewModel.sendRelayCommand(RelayCommand.Seek((it * duration).toLong())) }
                scrubbing = null
            },
            enabled = state.durationMs > 0,
            colors = SliderDefaults.colors(thumbColor = surfaces.active, activeTrackColor = surfaces.active, inactiveTrackColor = surfaces.controlQuiet)
        )
        Row(Modifier.fillMaxWidth()) {
            Text(relayTime(scrubbing?.let { (it * duration).toLong() } ?: position), style = MaterialTheme.typography.labelSmall, color = surfaces.contentMuted)
            Spacer(Modifier.weight(1f))
            Text(relayTime(state.durationMs), style = MaterialTheme.typography.labelSmall, color = surfaces.contentMuted)
        }
    }
}

@Composable
private fun RelayControl(icon: ImageVector, description: String, active: Boolean, surfaces: PlayerSurfaceTokens, onClick: () -> Unit) {
    IconButton(onClick = onClick, modifier = Modifier.size(48.dp)) {
        Icon(icon, contentDescription = description, tint = if (active) surfaces.active else surfaces.content, modifier = Modifier.size(26.dp))
    }
}

@Composable
private fun RelayRemoteBrowser(viewModel: LevyraViewModel, relay: RelayState, strings: LevyraStrings, surfaces: PlayerSurfaceTokens) {
    var tab by remember { mutableIntStateOf(0) }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(selected = tab == 0, onClick = { tab = 0 }, label = { Text(strings.relayQueue) })
            FilterChip(selected = tab == 1, onClick = { tab = 1 }, label = { Text(strings.relayLibrary) })
        }
        if (tab == 0) {
            RelayRemoteQueue(viewModel, relay, strings, surfaces)
        } else {
            RelayRemoteLibrary(viewModel, relay.activeDeviceId.orEmpty(), strings, surfaces)
        }
    }
}

@Composable
private fun RelayRemoteQueue(viewModel: LevyraViewModel, relay: RelayState, strings: LevyraStrings, surfaces: PlayerSurfaceTokens) {
    val state = relay.remote?.state
    val queue = state?.queue.orEmpty()
    if (queue.isEmpty()) {
        Text(strings.relayNothingPlaying, style = MaterialTheme.typography.bodySmall, color = surfaces.contentMuted)
        return
    }
    val listState = rememberLazyListState()
    LaunchedEffect(state?.queueIndex) {
        val index = state?.queueIndex ?: return@LaunchedEffect
        if (index in queue.indices) listState.animateScrollToItem(index)
    }
    LazyColumn(state = listState, modifier = Modifier.fillMaxWidth().heightIn(max = 320.dp)) {
        itemsIndexed(queue, key = { index, track -> "$index:${track.id}" }) { index, track ->
            RelayTrackRow(viewModel, track, current = index == state?.queueIndex, surfaces = surfaces) {
                viewModel.sendRelayCommand(RelayCommand.Jump(index))
            }
        }
    }
}

@Composable
private fun RelayRemoteLibrary(viewModel: LevyraViewModel, deviceId: String, strings: LevyraStrings, surfaces: PlayerSurfaceTokens) {
    var query by remember(deviceId) { mutableStateOf("") }
    val tracks = remember(deviceId) { mutableStateListOf<RelayTrack>() }
    var total by remember(deviceId) { mutableIntStateOf(0) }
    var loading by remember(deviceId) { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    suspend fun load(offset: Int) {
        loading = true
        val page = viewModel.relayLibrary(query.trim(), offset, RelayLibraryPage.MAX_PAGE)
        if (offset == 0) tracks.clear()
        if (page != null) {
            tracks.addAll(page.tracks)
            total = page.total
        }
        loading = false
    }
    LaunchedEffect(deviceId, query) {
        if (query.isNotEmpty()) delay(300)
        load(0)
    }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
            value = query,
            onValueChange = { query = it.take(80) },
            placeholder = { Text(strings.relayLibrarySearch) },
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        when {
            tracks.isEmpty() && loading -> CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp, color = surfaces.active)
            tracks.isEmpty() -> Text(strings.relayLibraryEmpty, style = MaterialTheme.typography.bodySmall, color = surfaces.contentMuted)
            else -> LazyColumn(modifier = Modifier.fillMaxWidth().heightIn(max = 320.dp)) {
                itemsIndexed(tracks, key = { index, track -> "$index:${track.id}" }) { index, track ->
                    RelayTrackRow(viewModel, track, current = false, surfaces = surfaces) {
                        val window = tracks.toList()
                        val start = (index - RELAY_LIBRARY_WINDOW / 2).coerceIn(0, (window.size - RELAY_LIBRARY_WINDOW).coerceAtLeast(0))
                        val slice = window.subList(start, minOf(window.size, start + RELAY_LIBRARY_WINDOW))
                        viewModel.sendRelayCommand(RelayCommand.PlayLibrary(slice.map { it.id }, index - start))
                    }
                }
                if (tracks.size < total) {
                    item(key = "relay-load-more") {
                        TextButton(onClick = { scope.launch { load(tracks.size) } }, enabled = !loading) {
                            Text(strings.relayLoadMore, color = surfaces.content)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RelayTrackRow(
    viewModel: LevyraViewModel,
    track: RelayTrack,
    current: Boolean,
    surfaces: PlayerSurfaceTokens,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(if (current) surfaces.controlQuiet else Color.Transparent)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        RelayArtwork(viewModel, track, Modifier.size(44.dp), surfaces)
        Column(Modifier.weight(1f)) {
            Text(
                track.title,
                style = MaterialTheme.typography.bodyLarge,
                color = if (current) surfaces.active else surfaces.content,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(track.artist, style = MaterialTheme.typography.bodySmall, color = surfaces.contentMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun RelayArtwork(viewModel: LevyraViewModel, track: RelayTrack?, modifier: Modifier, surfaces: PlayerSurfaceTokens) {
    val shape = RoundedCornerShape(12.dp)
    val base = modifier.clip(shape).background(surfaces.controlQuiet)
    if (track != null && track.artworkUrl.isNotBlank()) {
        AsyncImage(model = track.artworkUrl, contentDescription = null, contentScale = ContentScale.Crop, modifier = base)
        return
    }
    val bitmap by produceState<ImageBitmap?>(null, track?.id) {
        val id = track?.id
        value = if (id != null && track.isLocalOnly) {
            viewModel.relayArtwork(id)?.let { bytes ->
                kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
                    runCatching { BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap() }.getOrNull()
                }
            }
        } else {
            null
        }
    }
    val image = bitmap
    if (image != null) {
        Image(image, contentDescription = null, contentScale = ContentScale.Crop, modifier = base)
    } else {
        Box(base, contentAlignment = Alignment.Center) {
            Icon(Icons.Rounded.MusicNote, contentDescription = null, tint = surfaces.contentFaint, modifier = Modifier.size(20.dp))
        }
    }
}

@Composable
private fun RelayNearbyRow(
    device: RelayDevice,
    strings: LevyraStrings,
    surfaces: PlayerSurfaceTokens,
    busy: Boolean,
    canTransfer: Boolean,
    onControl: () -> Unit,
    onTransfer: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .clickable(enabled = device.online && !busy, role = Role.Button, onClick = onControl)
            .padding(horizontal = 8.dp, vertical = 8.dp)
    ) {
        RelayDeviceRow(
            icon = device.platform.relayIcon(),
            name = device.name,
            status = if (device.online) "" else strings.relayOffline,
            highlighted = false,
            surfaces = surfaces
        )
        if (device.online) {
            FlowRow(
                modifier = Modifier.padding(start = 56.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (canTransfer) {
                    FilledTonalButton(onClick = onTransfer, enabled = !busy) { Text(strings.relayTransfer) }
                }
                TextButton(onClick = onControl, enabled = !busy) { Text(strings.relayControl, color = surfaces.content) }
            }
        }
    }
}

@Composable
private fun RelayDeviceRow(
    icon: ImageVector,
    name: String,
    status: String,
    highlighted: Boolean,
    surfaces: PlayerSurfaceTokens
) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(CircleShape)
                .background(if (highlighted) surfaces.active else surfaces.controlQuiet),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = if (highlighted) surfaces.activeContent else surfaces.content, modifier = Modifier.size(22.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(name, style = MaterialTheme.typography.titleMedium, color = surfaces.content, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (status.isNotEmpty()) {
                Text(status, style = MaterialTheme.typography.bodySmall, color = if (highlighted) surfaces.active else surfaces.contentMuted, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

internal fun RelayPlatform.relayIcon(): ImageVector = when (this) {
    RelayPlatform.Android -> Icons.Rounded.Smartphone
    RelayPlatform.Windows -> Icons.Rounded.Computer
    RelayPlatform.Linux -> Icons.Rounded.Terminal
    RelayPlatform.Other -> Icons.Rounded.Devices
}

internal fun relayNoticeMessage(notice: RelayNotice, strings: LevyraStrings): String {
    val template = when (notice.kind) {
        RelayNoticeKind.TransferFailed -> strings.relayNoticeTransferFailed
        RelayNoticeKind.TracksSkipped -> strings.relayNoticeSkipped
        RelayNoticeKind.NothingToTransfer -> strings.relayNoticeNothing
        RelayNoticeKind.PairingDenied -> strings.relayNoticeDenied
        RelayNoticeKind.Busy -> strings.relayNoticeBusy
        RelayNoticeKind.IdentityChanged -> strings.relayNoticeIdentity
        RelayNoticeKind.Revoked -> strings.relayNoticeRevoked
        RelayNoticeKind.ConnectionLost -> strings.relayNoticeLost
    }
    return relayText(template, device = notice.deviceName, count = notice.count)
}

private fun relayTime(ms: Long): String {
    val totalSeconds = (ms / 1000).coerceAtLeast(0)
    return "%d:%02d".format(totalSeconds / 60, totalSeconds % 60)
}

private const val RELAY_LIBRARY_WINDOW = 100

@Composable
internal fun RelayGlobalHost(viewModel: LevyraViewModel, strings: LevyraStrings) {
    val relay by viewModel.relayState.collectAsStateWithLifecycle()
    val context = androidx.compose.ui.platform.LocalContext.current
    val notice = relay.notice
    LaunchedEffect(notice?.id) {
        if (notice != null) {
            viewModel.dismissRelayNotice(notice.id)
            android.widget.Toast.makeText(context, relayNoticeMessage(notice, strings), android.widget.Toast.LENGTH_LONG).show()
        }
    }
    val pairing = relay.incomingPairing ?: return
    androidx.compose.material3.AlertDialog(
        onDismissRequest = {},
        icon = { Icon(pairing.peer.platform.relayIcon(), contentDescription = null) },
        title = { Text(relayText(strings.relayPairingTitle, device = pairing.peer.name)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(relayText(strings.relayPairingBody, device = pairing.peer.name))
                Text(strings.relayPairingCode, style = MaterialTheme.typography.labelLarge)
                Text(
                    pairing.code.chunked(3).joinToString(" "),
                    style = MaterialTheme.typography.displaySmall,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.semantics { contentDescription = pairing.code.toList().joinToString(" ") }
                )
            }
        },
        confirmButton = {
            androidx.compose.material3.Button(onClick = { viewModel.decideRelayPairing(pairing.requestId, approved = true) }) {
                Text(strings.relayAllow)
            }
        },
        dismissButton = {
            TextButton(onClick = { viewModel.decideRelayPairing(pairing.requestId, approved = false) }) {
                Text(strings.relayDeny)
            }
        }
    )
}
