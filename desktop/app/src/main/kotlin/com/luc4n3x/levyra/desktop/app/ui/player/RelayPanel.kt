package com.luc4n3x.levyra.desktop.app.ui.player

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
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
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import com.luc4n3x.levyra.desktop.app.state.RelayController
import com.luc4n3x.levyra.desktop.app.ui.components.Artwork
import com.luc4n3x.levyra.desktop.app.ui.components.LevyraChip
import com.luc4n3x.levyra.desktop.app.ui.components.tracksTextInputFocus
import com.luc4n3x.levyra.desktop.app.ui.icons.LevyraIcons
import com.luc4n3x.levyra.desktop.app.ui.theme.LocalAccentColor
import com.luc4n3x.levyra.feature.relay.RelayCommand
import com.luc4n3x.levyra.feature.relay.RelayDevice
import com.luc4n3x.levyra.feature.relay.RelayLibraryPage
import com.luc4n3x.levyra.feature.relay.RelayLinkStatus
import com.luc4n3x.levyra.feature.relay.RelayNotice
import com.luc4n3x.levyra.feature.relay.RelayNoticeKind
import com.luc4n3x.levyra.feature.relay.RelayPlatform
import com.luc4n3x.levyra.feature.relay.RelayState
import com.luc4n3x.levyra.feature.relay.RelayTrack
import com.luc4n3x.levyra.ui.i18n.LevyraStrings
import com.luc4n3x.levyra.ui.i18n.relayConnected
import com.luc4n3x.levyra.ui.i18n.relayConnecting
import com.luc4n3x.levyra.ui.i18n.relayControl
import com.luc4n3x.levyra.ui.i18n.relayControllers
import com.luc4n3x.levyra.ui.i18n.relayDisconnect
import com.luc4n3x.levyra.ui.i18n.relayLibrary
import com.luc4n3x.levyra.ui.i18n.relayLibraryEmpty
import com.luc4n3x.levyra.ui.i18n.relayLibrarySearch
import com.luc4n3x.levyra.ui.i18n.relayLoadMore
import com.luc4n3x.levyra.ui.i18n.relayNearby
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
import com.luc4n3x.levyra.ui.i18n.relayPlayingHere
import com.luc4n3x.levyra.ui.i18n.relayQueue
import com.luc4n3x.levyra.ui.i18n.relayReconnecting
import com.luc4n3x.levyra.ui.i18n.relaySearching
import com.luc4n3x.levyra.ui.i18n.relaySubtitle
import com.luc4n3x.levyra.ui.i18n.relayTakeHere
import com.luc4n3x.levyra.ui.i18n.relayText
import com.luc4n3x.levyra.ui.i18n.relayThisDevice
import com.luc4n3x.levyra.ui.i18n.relayTitle
import com.luc4n3x.levyra.ui.i18n.relayTransfer
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jetbrains.skia.Image as SkiaImage
import org.jetbrains.skia.Rect
import org.jetbrains.skia.SamplingMode
import org.jetbrains.skia.Surface

@Composable
internal fun RelayButton(
    controller: RelayController,
    strings: LevyraStrings,
    localHasQueue: Boolean
) {
    val relay by controller.state.collectAsState()
    var open by remember { mutableStateOf(false) }
    val accent = LocalAccentColor.current
    val active = relay.activeDeviceId != null
    val tint by animateColorAsState(
        if (active || open) accent else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.82f),
        tween(180)
    )
    val connecting = relay.link == RelayLinkStatus.Connecting || relay.link is RelayLinkStatus.Pairing || relay.link is RelayLinkStatus.Lost
    Box {
        androidx.compose.material3.IconButton(
            onClick = { open = !open },
            modifier = Modifier.size(36.dp)
        ) {
            val icon = relay.activeDevice?.platform?.icon() ?: LevyraIcons.Devices
            if (connecting) {
                PulsingIcon(icon, strings.relayTitle, tint)
            } else {
                Icon(icon, strings.relayTitle, tint = tint, modifier = Modifier.size(18.dp))
            }
        }
        if (open) {
            RelayPanel(
                controller = controller,
                relay = relay,
                strings = strings,
                localHasQueue = localHasQueue,
                onDismiss = { open = false }
            )
        }
    }
}

@Composable
private fun PulsingIcon(icon: ImageVector, description: String, tint: androidx.compose.ui.graphics.Color) {
    val pulse = rememberInfiniteTransition()
    val alpha by pulse.animateFloat(
        initialValue = 1f,
        targetValue = 0.4f,
        animationSpec = infiniteRepeatable(tween(700), RepeatMode.Reverse)
    )
    Icon(icon, description, tint = tint, modifier = Modifier.size(18.dp).graphicsLayer { this.alpha = alpha })
}

@Composable
private fun RelayPanel(
    controller: RelayController,
    relay: RelayState,
    strings: LevyraStrings,
    localHasQueue: Boolean,
    onDismiss: () -> Unit
) {
    DisposableEffect(controller) {
        controller.activate()
        controller.setBrowsing(true)
        onDispose { controller.setBrowsing(false) }
    }
    Popup(
        popupPositionProvider = AboveAnchor,
        onDismissRequest = onDismiss,
        properties = PopupProperties(focusable = true)
    ) {
        Surface(
            shape = MaterialTheme.shapes.extraLarge,
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            shadowElevation = 16.dp,
            modifier = Modifier.width(420.dp)
        ) {
            Column(
                modifier = Modifier
                    .heightIn(max = 560.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp)
                    .animateContentSize(spring(stiffness = 500f)),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(strings.relayTitle, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                    Text(strings.relaySubtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                val activeDevice = relay.activeDevice
                AnimatedContent(
                    targetState = activeDevice?.id,
                    transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(160)) }
                ) { activeId ->
                    if (activeId == null || activeDevice == null) {
                        DeviceRow(
                            icon = RelayPlatform.current().icon(),
                            name = relay.selfName,
                            status = strings.relayThisDevice + " · " + strings.relayPlayingHere,
                            highlighted = true
                        )
                    } else {
                        ActiveDeviceCard(controller, relay, activeDevice, strings)
                    }
                }
                if (relay.controllingRemote) {
                    RemoteBrowser(controller, relay, strings)
                }
                if (relay.controllers.isNotEmpty()) {
                    Text(
                        strings.relayControllers + ": " + relay.controllers.joinToString { it.name },
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                SectionLabel(strings.relayNearby)
                val others = relay.devices.filter { it.id != relay.activeDeviceId }
                if (others.isEmpty()) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = LocalAccentColor.current)
                        Column {
                            Text(strings.relaySearching, style = MaterialTheme.typography.bodyMedium)
                            Text(strings.relayNoDevices, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        others.forEach { device ->
                            NearbyDeviceRow(
                                device = device,
                                strings = strings,
                                busy = relay.transferring,
                                canTransfer = localHasQueue && relay.activeDeviceId == null,
                                onControl = { controller.connect(device.id) },
                                onTransfer = { controller.transferTo(device.id) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ActiveDeviceCard(controller: RelayController, relay: RelayState, device: RelayDevice, strings: LevyraStrings) {
    val link = relay.link
    val status = when (link) {
        RelayLinkStatus.Connecting, RelayLinkStatus.Idle -> strings.relayConnecting
        is RelayLinkStatus.Pairing -> relayText(strings.relayPairingWaiting, device = device.name)
        RelayLinkStatus.Connected -> strings.relayConnected
        is RelayLinkStatus.Lost -> strings.relayReconnecting
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(LocalAccentColor.current.copy(alpha = 0.12f))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        DeviceRow(icon = device.platform.icon(), name = device.name, status = status, highlighted = true)
        AnimatedVisibility(link is RelayLinkStatus.Pairing, enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) {
            val code = (link as? RelayLinkStatus.Pairing)?.code.orEmpty()
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(strings.relayPairingCode, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(
                    code.chunked(3).joinToString(" "),
                    style = MaterialTheme.typography.displaySmall,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.semantics { contentDescription = code.toList().joinToString(" ") }
                )
                Text(
                    relayText(strings.relayPairingWaitingBody, device = device.name),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        val remote = relay.remote?.state
        if (link == RelayLinkStatus.Connected) {
            val track = remote?.track
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                RelayArtwork(controller, track, Modifier.size(44.dp))
                Column(Modifier.weight(1f)) {
                    Text(track?.title ?: strings.relayNothingPlaying, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (track != null) {
                        Text(track.artist, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilledTonalButton(
                onClick = controller::takeHere,
                enabled = link == RelayLinkStatus.Connected && !relay.transferring && remote?.track != null
            ) {
                if (relay.transferring) {
                    CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
                    Spacer(Modifier.width(8.dp))
                }
                Text(strings.relayTakeHere)
            }
            TextButton(onClick = controller::disconnect) { Text(strings.relayDisconnect) }
        }
    }
}

@Composable
private fun RemoteBrowser(controller: RelayController, relay: RelayState, strings: LevyraStrings) {
    var tab by remember { mutableStateOf(0) }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            LevyraChip(strings.relayQueue, tab == 0, { tab = 0 })
            LevyraChip(strings.relayLibrary, tab == 1, { tab = 1 })
        }
        AnimatedContent(targetState = tab, transitionSpec = { fadeIn(tween(200)) togetherWith fadeOut(tween(140)) }) { selected ->
            if (selected == 0) {
                RemoteQueue(controller, relay, strings)
            } else {
                RemoteLibrary(controller, relay.activeDeviceId.orEmpty(), strings)
            }
        }
    }
}

@Composable
private fun RemoteQueue(controller: RelayController, relay: RelayState, strings: LevyraStrings) {
    val remote = relay.remote?.state
    val queue = remote?.queue.orEmpty()
    if (queue.isEmpty()) {
        Text(strings.relayNothingPlaying, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        return
    }
    val listState = rememberLazyListState()
    LaunchedEffect(remote?.queueIndex) {
        val index = remote?.queueIndex ?: return@LaunchedEffect
        if (index in queue.indices) listState.animateScrollToItem(index)
    }
    LazyColumn(state = listState, modifier = Modifier.fillMaxWidth().heightIn(max = 240.dp)) {
        itemsIndexed(queue, key = { index, track -> "$index:${track.id}" }) { index, track ->
            TrackLine(
                controller = controller,
                track = track,
                current = index == remote?.queueIndex,
                onClick = { controller.command(RelayCommand.Jump(index)) }
            )
        }
    }
}

@Composable
private fun RemoteLibrary(controller: RelayController, deviceId: String, strings: LevyraStrings) {
    var query by remember(deviceId) { mutableStateOf("") }
    val tracks = remember(deviceId) { mutableStateListOf<RelayTrack>() }
    var total by remember(deviceId) { mutableStateOf(0) }
    var loading by remember(deviceId) { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    suspend fun load(offset: Int) {
        val requested = query
        loading = true
        val page = controller.library(requested.trim(), offset, RelayLibraryPage.MAX_PAGE)
        if (requested != query) return
        if (offset == 0) tracks.clear()
        if (page != null) {
            tracks.addAll(page.tracks)
            total = page.total
        }
        loading = false
    }
    LaunchedEffect(deviceId, query) {
        delay(if (query.isEmpty()) 0 else 300)
        load(0)
    }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
            value = query,
            onValueChange = { query = it.take(80) },
            placeholder = { Text(strings.relayLibrarySearch) },
            leadingIcon = { Icon(LevyraIcons.Search, null, modifier = Modifier.size(18.dp)) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().tracksTextInputFocus()
        )
        when {
            tracks.isEmpty() && loading -> CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
            tracks.isEmpty() -> Text(strings.relayLibraryEmpty, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            else -> LazyColumn(modifier = Modifier.fillMaxWidth().heightIn(max = 240.dp)) {
                itemsIndexed(tracks, key = { index, track -> "$index:${track.id}" }) { index, track ->
                    TrackLine(
                        controller = controller,
                        track = track,
                        current = false,
                        onClick = {
                            val window = tracks.toList()
                            val start = (index - LIBRARY_WINDOW / 2).coerceIn(0, (window.size - LIBRARY_WINDOW).coerceAtLeast(0))
                            val slice = window.subList(start, minOf(window.size, start + LIBRARY_WINDOW))
                            controller.command(RelayCommand.PlayLibrary(slice.map { it.id }, index - start))
                        }
                    )
                }
                if (tracks.size < total) {
                    item {
                        TextButton(onClick = { scope.launch { load(tracks.size) } }, enabled = !loading) {
                            Text(strings.relayLoadMore)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TrackLine(controller: RelayController, track: RelayTrack, current: Boolean, onClick: () -> Unit) {
    val accent = LocalAccentColor.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .background(if (current) accent.copy(alpha = 0.12f) else androidx.compose.ui.graphics.Color.Transparent)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        RelayArtwork(controller, track, Modifier.size(36.dp))
        Column(Modifier.weight(1f)) {
            Text(
                track.title,
                style = MaterialTheme.typography.bodyMedium,
                color = if (current) accent else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(track.artist, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun RelayArtwork(controller: RelayController, track: RelayTrack?, modifier: Modifier) {
    if (track == null || track.artworkUrl.isNotBlank() || !track.isLocalOnly) {
        Artwork(url = track?.artworkUrl.orEmpty(), modifier = modifier, cornerRadius = 8.dp, iconSize = 16.dp)
        return
    }
    val bitmap by produceState<ImageBitmap?>(null, track.id) {
        val bytes = controller.artwork(track.id) ?: return@produceState
        value = withContext(Dispatchers.Default) { decodeThumbnail(bytes) }
    }
    val image = bitmap
    if (image == null) {
        Artwork(url = "", modifier = modifier, cornerRadius = 8.dp, iconSize = 16.dp)
    } else {
        Image(image, null, contentScale = ContentScale.Crop, modifier = modifier.clip(RoundedCornerShape(8.dp)))
    }
}

@Composable
private fun NearbyDeviceRow(
    device: RelayDevice,
    strings: LevyraStrings,
    busy: Boolean,
    canTransfer: Boolean,
    onControl: () -> Unit,
    onTransfer: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(enabled = device.online && !busy, role = Role.Button, onClick = onControl)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        DeviceRow(
            icon = device.platform.icon(),
            name = device.name,
            status = if (device.online) "" else strings.relayOffline,
            highlighted = false,
            modifier = Modifier.weight(1f)
        )
        if (device.online) {
            if (canTransfer) {
                TextButton(onClick = onTransfer, enabled = !busy) { Text(strings.relayTransfer) }
            }
            TextButton(onClick = onControl, enabled = !busy) { Text(strings.relayControl) }
        }
    }
}

@Composable
private fun DeviceRow(
    icon: ImageVector,
    name: String,
    status: String,
    highlighted: Boolean,
    modifier: Modifier = Modifier
) {
    val accent = LocalAccentColor.current
    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(if (highlighted) accent.copy(alpha = 0.2f) else MaterialTheme.colorScheme.surfaceContainerHighest),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, null, tint = if (highlighted) accent else MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
        }
        Column(Modifier.weight(1f, fill = false)) {
            Text(name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (status.isNotEmpty()) {
                Text(
                    status,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (highlighted) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(text, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

internal fun RelayPlatform.icon(): ImageVector = when (this) {
    RelayPlatform.Android -> LevyraIcons.Phone
    RelayPlatform.Windows, RelayPlatform.MacOs -> LevyraIcons.Monitor
    RelayPlatform.Linux -> LevyraIcons.Terminal
    RelayPlatform.Other -> LevyraIcons.Devices
}

internal fun relayNoticeText(notice: RelayNotice, strings: LevyraStrings): String {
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

private fun decodeThumbnail(bytes: ByteArray): ImageBitmap? = runCatching {
    val source = SkiaImage.makeFromEncoded(bytes)
    val scale = THUMBNAIL_PX.toFloat() / maxOf(source.width, source.height)
    if (scale >= 1f) return@runCatching source.toComposeImageBitmap()
    val width = (source.width * scale).roundToInt().coerceAtLeast(1)
    val height = (source.height * scale).roundToInt().coerceAtLeast(1)
    val surface = Surface.makeRasterN32Premul(width, height)
    surface.canvas.drawImageRect(
        source,
        Rect.makeWH(source.width.toFloat(), source.height.toFloat()),
        Rect.makeWH(width.toFloat(), height.toFloat()),
        SamplingMode.LINEAR,
        null,
        true
    )
    surface.makeImageSnapshot().toComposeImageBitmap()
}.getOrNull()

private const val THUMBNAIL_PX = 128
private const val LIBRARY_WINDOW = 100
