package com.luc4n3x.levyra.ui.settings

import android.content.ClipData
import android.content.ClipboardManager
import android.media.AudioDeviceInfo
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.luc4n3x.levyra.player.PlaybackService
import com.luc4n3x.levyra.player.puredirect.NativeBitPerfect
import com.luc4n3x.levyra.player.puredirect.NativeDirectDeclared
import com.luc4n3x.levyra.player.puredirect.NativeObtainedPath
import com.luc4n3x.levyra.player.puredirect.NativeResampling
import com.luc4n3x.levyra.player.puredirect.NativeStreamReport
import com.luc4n3x.levyra.player.puredirect.PureDirectDac
import com.luc4n3x.levyra.player.puredirect.PureDirectDeviceInfo
import com.luc4n3x.levyra.player.puredirect.PureDirectFallback
import com.luc4n3x.levyra.player.puredirect.PureDirectMetrics
import com.luc4n3x.levyra.player.puredirect.PureDirectPath
import com.luc4n3x.levyra.player.puredirect.PureDirectState
import com.luc4n3x.levyra.player.puredirect.PureDirectStatus
import com.luc4n3x.levyra.player.puredirect.nativeEncodingName
import com.luc4n3x.levyra.ui.i18n.LocalLevyraStrings
import com.luc4n3x.levyra.ui.i18n.PureDirectActions
import com.luc4n3x.levyra.ui.i18n.PureDirectCopy
import com.luc4n3x.levyra.ui.i18n.PureDirectNativeCopy
import com.luc4n3x.levyra.ui.i18n.pureDirectActionStrings
import com.luc4n3x.levyra.ui.i18n.pureDirectNativeString
import com.luc4n3x.levyra.ui.i18n.pureDirectString
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val GitHubReportUrl =
    "https://github.com/LUC4N3X/Levyra-deepsound/issues/new?template=puredirect_usb_dac.yml"

private const val GitHubNativeReportUrl =
    "https://github.com/LUC4N3X/Levyra-deepsound/issues/new?template=puredirect_native_dac.yml"

@Composable
internal fun PureDirectSection() {
    val state by PlaybackService.pureDirectState.collectAsStateWithLifecycle()
    if (!state.available) return
    LaunchedEffect(Unit) { PlaybackService.refreshPureDirect() }
    PureDirectControls(state)
}

@Composable
private fun PureDirectControls(state: PureDirectState) {
    val actions = pureDirectActionStrings[LocalLevyraStrings.current.code] ?: pureDirectActionStrings.getValue("en")
    var chosen by remember { mutableStateOf<String?>(null) }
    var confirmTone by remember { mutableStateOf<PureDirectDac?>(null) }
    var reportStatus by remember { mutableStateOf<PureDirectCopy?>(null) }
    val exportReport = rememberPureDirectReportExport { reportStatus = it }
    val selected = state.devices.firstOrNull { it.id == chosen }
        ?: state.devices.firstOrNull { it.id == state.selected?.id }
        ?: state.devices.firstOrNull()
    val requested = state.status == PureDirectStatus.REQUESTED
    val busy = state.status in setOf(PureDirectStatus.PERMISSION, PureDirectStatus.PROBING, PureDirectStatus.DIAGNOSTICS)

    Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
        HorizontalDivider()
        Text(
            text = pureDirectString(PureDirectCopy.TITLE),
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.semantics { heading() }
        )
        Text(
            text = when {
                state.directActive -> pureDirectString(PureDirectCopy.DIRECT)
                state.nativeActive -> pureDirectNativeString(PureDirectNativeCopy.PATH_NATIVE)
                else -> pureDirectString(state.status.label)
            },
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        PureDirectDevicePicker(state, selected, enabled = !requested && !busy) { chosen = it }
        PureDirectDetails(state, selected)
        if (busy) {
            TextButton(onClick = { PlaybackService.disablePureDirect() }) {
                Text(pureDirectString(PureDirectCopy.CANCEL))
            }
        }
        if (requested) {
            PureDirectActiveControls(state, actions)
        } else {
            PureDirectIdleControls(selected, busy, actions) { confirmTone = it }
        }
        PureDirectResults(state)
        if (state.selected != null) PureDirectReportActions(state, exportReport) { reportStatus = it }
        reportStatus?.let { Text(pureDirectString(it), style = MaterialTheme.typography.bodySmall) }
    }

    confirmTone?.let { device -> PureDirectToneDialog(device) { confirmTone = null } }
}

@Composable
private fun PureDirectDevicePicker(
    state: PureDirectState,
    selected: PureDirectDac?,
    enabled: Boolean,
    onChoose: (String) -> Unit
) {
    if (selected == null) {
        val empty = if (state.usbAvailable) PureDirectNativeCopy.NO_OUTPUT else PureDirectNativeCopy.NO_WIRED
        Text(pureDirectNativeString(empty), style = MaterialTheme.typography.bodyMedium)
        return
    }
    if (state.devices.size <= 1 || !enabled) return
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        state.devices.forEach { device ->
            FilterChip(
                selected = selected.id == device.id,
                onClick = { onChoose(device.id) },
                modifier = Modifier.heightIn(min = 48.dp),
                label = { Text(outputLabel(device)) }
            )
        }
    }
}

@Composable
private fun PureDirectDetails(state: PureDirectState, selected: PureDirectDac?) {
    if (state.selected != null) {
        PureDirectRows(state).forEach { (label, value) ->
            Column {
                Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(value, style = MaterialTheme.typography.bodyMedium)
            }
        }
    } else if (selected?.path == PureDirectPath.NATIVE) {
        Text(outputLabel(selected))
    } else if (selected != null) {
        Text(pureDirectString(PureDirectCopy.JOIN, selected.name, selected.manufacturer).trimEnd(' ', '·'))
    }
    if (selected?.path == PureDirectPath.NATIVE) {
        Text(
            pureDirectNativeString(PureDirectNativeCopy.NATIVE_NOTE),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun outputLabel(device: PureDirectDac): String {
    if (device.path != PureDirectPath.NATIVE) return device.name
    val kind = if (device.type == AudioDeviceInfo.TYPE_WIRED_HEADPHONES || device.type == AudioDeviceInfo.TYPE_WIRED_HEADSET) {
        PureDirectNativeCopy.OUTPUT_WIRED
    } else PureDirectNativeCopy.OUTPUT_LINE
    return pureDirectNativeString(PureDirectNativeCopy.PATH_NATIVE) + " · " + pureDirectNativeString(kind)
}

@Composable
private fun PureDirectActiveControls(state: PureDirectState, actions: PureDirectActions) {
    FilledTonalButton(onClick = { PlaybackService.disablePureDirect() }) {
        Text(actions.disable)
    }
    if (state.metrics?.hardwareVolume != true) return
    val volume = state.volume
    if (volume == null) {
        TextButton(onClick = { PlaybackService.pureDirectVolume() }) {
            Text(pureDirectString(PureDirectCopy.READ_VOLUME))
        }
        return
    }
    val down = volume.current - volume.step
    val up = volume.current + volume.step
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        TextButton(onClick = { PlaybackService.pureDirectVolume(down) }, enabled = down >= volume.minimum) {
            Text(pureDirectString(PureDirectCopy.DECREASE))
        }
        TextButton(onClick = { PlaybackService.pureDirectVolume(up) }, enabled = up <= volume.maximum) {
            Text(pureDirectString(PureDirectCopy.INCREASE))
        }
    }
}

@Composable
private fun PureDirectIdleControls(
    selected: PureDirectDac?,
    busy: Boolean,
    actions: PureDirectActions,
    onTone: (PureDirectDac) -> Unit
) {
    if (selected != null) {
        FilledTonalButton(onClick = { PlaybackService.enablePureDirect(selected.id) }, enabled = !busy) {
            Text(actions.enable)
        }
        if (selected.path == PureDirectPath.USB) {
            TextButton(onClick = { PlaybackService.testPureDirectRates(selected.id) }, enabled = !busy) {
                Text(pureDirectString(PureDirectCopy.TEST_RATES))
            }
            TextButton(onClick = { onTone(selected) }, enabled = !busy) {
                Text(pureDirectString(PureDirectCopy.TONE))
            }
        }
    }
    TextButton(onClick = { PlaybackService.refreshPureDirect() }, enabled = !busy) {
        Text(pureDirectString(PureDirectCopy.REFRESH))
    }
}

@Composable
private fun PureDirectResults(state: PureDirectState) {
    state.rateTests.forEach { test ->
        val summary = if (test.result == 0) pureDirectString(PureDirectCopy.RATE_PASS, test.rate)
            else pureDirectString(PureDirectCopy.RATE_FAILED, test.rate, test.result)
        Text(summary, style = MaterialTheme.typography.bodySmall)
    }
    state.toneCompleted?.let {
        Text(pureDirectString(if (it) PureDirectCopy.TONE_PASS else PureDirectCopy.TONE_FAILED))
    }
}

@Composable
private fun rememberPureDirectReportExport(onStatus: (PureDirectCopy) -> Unit): (String) -> Unit {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var reportToExport by rememberSaveable { mutableStateOf<String?>(null) }
    val export = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        val report = reportToExport
        reportToExport = null
        if (uri != null && report != null) {
            scope.launch {
                val written = withContext(Dispatchers.IO) {
                    try {
                        context.contentResolver.openOutputStream(uri)?.use { it.write(report.toByteArray(Charsets.UTF_8)) } != null
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (_: Exception) {
                        false
                    }
                }
                onStatus(if (written) PureDirectCopy.REPORT_EXPORTED else PureDirectCopy.REPORT_FAILED)
            }
        }
    }
    return { report ->
        reportToExport = report
        export.launch("levyra-puredirect.json")
    }
}

@Composable
private fun PureDirectReportActions(
    state: PureDirectState,
    exportReport: (String) -> Unit,
    onStatus: (PureDirectCopy) -> Unit
) {
    val context = LocalContext.current
    val uriHandler = LocalUriHandler.current
    TextButton(onClick = { exportReport(state.report()) }) {
        Text(pureDirectString(PureDirectCopy.REPORT))
    }
    TextButton(onClick = {
        context.getSystemService(ClipboardManager::class.java)
            ?.setPrimaryClip(ClipData.newPlainText("PureDirect", state.report()))
        onStatus(PureDirectCopy.REPORT_CLIPBOARD)
        try {
            uriHandler.openUri(if (state.path == PureDirectPath.NATIVE) GitHubNativeReportUrl else GitHubReportUrl)
        } catch (_: IllegalArgumentException) {
            onStatus(PureDirectCopy.GITHUB_UNAVAILABLE)
        }
    }) {
        Text(pureDirectString(PureDirectCopy.GITHUB))
    }
}

@Composable
private fun PureDirectToneDialog(device: PureDirectDac, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(pureDirectString(PureDirectCopy.TONE)) },
        text = { Text(pureDirectString(PureDirectCopy.TONE_CONFIRM)) },
        confirmButton = {
            TextButton(onClick = {
                onDismiss()
                PlaybackService.playPureDirectSignal(device.id)
            }) { Text(pureDirectString(PureDirectCopy.TONE)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(pureDirectString(PureDirectCopy.CANCEL)) }
        }
    )
}

@Composable
internal fun PureDirectRows(state: PureDirectState): List<Pair<String, String>> {
    val unverified = pureDirectString(PureDirectCopy.UNVERIFIED)
    val device = state.selected ?: return emptyList()
    if (device.path == PureDirectPath.NATIVE) return nativeRows(state, device, unverified)
    return buildList {
        add(pureDirectString(PureDirectCopy.CONNECTED) to
            listOf(device.name, device.manufacturer).filter(String::isNotBlank).joinToString(" · "))
        addAll(profileRows(state))
        add(pureDirectString(PureDirectCopy.DRIVER) to pureDirectString(state.status.label))
        add(pureDirectString(PureDirectCopy.OUTPUT) to pureDirectString(state.outputCopy))
        addAll(pcmRows(state))
        state.metrics?.let { addAll(metricRows(it)) }
        add(pureDirectString(PureDirectCopy.PCM) to if (state.pcmVerified) {
            pureDirectString(PureDirectCopy.VERIFIED)
        } else unverified)
        add(pureDirectString(PureDirectCopy.HARDWARE) to unverified)
        if (state.status == PureDirectStatus.REQUESTED) {
            add(pureDirectString(PureDirectCopy.VOLUME) to (state.volume?.let {
                pureDirectString(PureDirectCopy.VOLUME_VALUE, it.current / 256.0)
            } ?: pureDirectString(PureDirectCopy.NOT_AVAILABLE)))
        }
        state.error?.let { error ->
            add(pureDirectString(PureDirectCopy.ERROR, error) to pureDirectString(state.status.label))
        }
    }
}

@Composable
private fun nativeRows(state: PureDirectState, device: PureDirectDac, unverified: String): List<Pair<String, String>> {
    val system = remember { PureDirectDeviceInfo.current() }
    val stream = state.nativeStream.takeIf { state.status == PureDirectStatus.REQUESTED }
    return buildList {
        add(pureDirectNativeString(PureDirectNativeCopy.OUTPUT_DEVICE) to
            listOf(outputLabel(device), device.name).filter(String::isNotBlank).joinToString(" · "))
        add(pureDirectNativeString(PureDirectNativeCopy.REQUESTED_PATH) to pathLabel(state.pathRequested))
        add(pureDirectNativeString(PureDirectNativeCopy.OBTAINED_PATH) to when {
            state.status != PureDirectStatus.REQUESTED -> pathLabel(PureDirectPath.RELAY)
            stream == null -> pureDirectString(PureDirectCopy.PENDING_FORMAT)
            else -> pureDirectNativeString(stream.obtained.copy)
        })
        state.sourceMimeType?.let { mime ->
            val source = listOf(mime, pcmLabel(state.sourceRate, state.sourceBits)).filter(String::isNotBlank)
            add(pureDirectString(PureDirectCopy.SOURCE) to source.joinToString(" · "))
        }
        if (state.pcmRate > 0) {
            add(pureDirectString(PureDirectCopy.DECODED) to if (state.pcmFloat) {
                listOf(pureDirectString(PureDirectCopy.HZ, state.pcmRate), pureDirectNativeString(PureDirectNativeCopy.FLOAT))
                    .joinToString(" · ")
            } else pcmLabel(state.pcmRate, state.pcmBits))
        }
        stream?.let { addNativeStreamRows(it) }
        if (state.status == PureDirectStatus.REQUESTED) {
            add(pureDirectNativeString(PureDirectNativeCopy.DSP) to pureDirectNativeString(PureDirectNativeCopy.DSP_BYPASSED))
        }
        state.fallback?.let { add(pureDirectNativeString(PureDirectNativeCopy.FALLBACK) to pureDirectNativeString(it.copy)) }
        state.nativeCapabilities?.let { capabilities ->
            val declared = listOf(
                capabilities.sampleRates.map { pureDirectString(PureDirectCopy.HZ, it) }.joinToString(", "),
                capabilities.encodings.joinToString(", ", transform = ::nativeEncodingName)
            ).filter(String::isNotBlank)
            add(pureDirectNativeString(PureDirectNativeCopy.DECLARED_CAPS) to declared.joinToString(" · ")
                .ifBlank { pureDirectNativeString(PureDirectNativeCopy.NOT_REPORTED) })
        }
        add(pureDirectNativeString(PureDirectNativeCopy.SYSTEM) to listOf(
            listOf(system.manufacturer, system.model).filter(String::isNotBlank).joinToString(" "),
            "Android ${system.release}",
            system.soc,
            system.rom
        ).filter(String::isNotBlank).joinToString(" · "))
        add(pureDirectNativeString(PureDirectNativeCopy.HAL) to pureDirectNativeString(PureDirectNativeCopy.HAL_HIDDEN))
        add(pureDirectString(PureDirectCopy.HARDWARE) to unverified)
    }
}

@Composable
private fun MutableList<Pair<String, String>>.addNativeStreamRows(stream: NativeStreamReport) {
    add(pureDirectNativeString(PureDirectNativeCopy.PATH_NATIVE) to listOf(
        pcmLabel(stream.spec.rate, stream.spec.bits),
        nativeEncodingName(stream.spec.encoding)
    ).filter(String::isNotBlank).joinToString(" · "))
    add(pureDirectNativeString(PureDirectNativeCopy.DIRECT_PROFILE) to pureDirectNativeString(when (stream.directDeclared) {
        NativeDirectDeclared.DECLARED -> PureDirectNativeCopy.DECLARED
        NativeDirectDeclared.NOT_DECLARED -> PureDirectNativeCopy.NOT_DECLARED
        NativeDirectDeclared.UNKNOWN -> PureDirectNativeCopy.UNKNOWN
    }))
    add(pureDirectNativeString(PureDirectNativeCopy.BIT_PERFECT) to pureDirectNativeString(when (stream.bitPerfect) {
        NativeBitPerfect.APPLIED -> PureDirectNativeCopy.BIT_PERFECT_APPLIED
        NativeBitPerfect.NOT_OFFERED -> PureDirectNativeCopy.BIT_PERFECT_NOT_OFFERED
        NativeBitPerfect.REJECTED -> PureDirectNativeCopy.BIT_PERFECT_REJECTED
        NativeBitPerfect.UNSUPPORTED_ANDROID -> PureDirectNativeCopy.BIT_PERFECT_REQUIRES
    }))
    add(pureDirectNativeString(PureDirectNativeCopy.RESAMPLING) to when (stream.resampling) {
        NativeResampling.NONE_VERIFIED -> pureDirectNativeString(PureDirectNativeCopy.RESAMPLING_NONE)
        NativeResampling.LIKELY -> pureDirectNativeString(PureDirectNativeCopy.RESAMPLING_LIKELY, stream.mixerRate)
        NativeResampling.RATE_MATCHES_MIXER -> pureDirectNativeString(PureDirectNativeCopy.RESAMPLING_MATCH, stream.mixerRate)
        NativeResampling.UNKNOWN -> pureDirectNativeString(PureDirectNativeCopy.OBTAINED_UNKNOWN)
    })
    stream.routed?.let { routed ->
        add(pureDirectNativeString(PureDirectNativeCopy.ROUTED) to if (stream.routedMatches == false) {
            listOf(routed.name, pureDirectNativeString(PureDirectNativeCopy.ROUTED_OTHER)).filter(String::isNotBlank)
                .joinToString(" · ")
        } else routed.name.ifBlank { pureDirectNativeString(PureDirectNativeCopy.NOT_REPORTED) })
    }
}

@Composable
private fun pathLabel(path: PureDirectPath): String = pureDirectNativeString(when (path) {
    PureDirectPath.USB -> PureDirectNativeCopy.PATH_USB
    PureDirectPath.NATIVE -> PureDirectNativeCopy.PATH_NATIVE
    PureDirectPath.RELAY -> PureDirectNativeCopy.PATH_RELAY
})

private val NativeObtainedPath.copy: PureDirectNativeCopy
    get() = when (this) {
        NativeObtainedPath.BIT_PERFECT -> PureDirectNativeCopy.OBTAINED_BIT_PERFECT
        NativeObtainedPath.DIRECT_EXPECTED -> PureDirectNativeCopy.OBTAINED_DIRECT
        NativeObtainedPath.MIXER_EXPECTED -> PureDirectNativeCopy.OBTAINED_MIXER
        NativeObtainedPath.UNKNOWN -> PureDirectNativeCopy.OBTAINED_UNKNOWN
    }

private val PureDirectFallback.copy: PureDirectNativeCopy
    get() = when (this) {
        PureDirectFallback.UNSUPPORTED_FORMAT -> PureDirectNativeCopy.FALLBACK_FORMAT
        PureDirectFallback.OUTPUT_ERROR -> PureDirectNativeCopy.FALLBACK_ERROR
        PureDirectFallback.BLOCKED -> PureDirectNativeCopy.FALLBACK_BLOCKED
        PureDirectFallback.DISCONNECTED -> PureDirectNativeCopy.FALLBACK_DISCONNECTED
    }

private val PureDirectState.outputCopy: PureDirectCopy
    get() = when {
        directActive -> PureDirectCopy.DIRECT
        status == PureDirectStatus.REQUESTED -> PureDirectCopy.PENDING_FORMAT
        else -> PureDirectCopy.STANDARD
    }

@Composable
private fun profileRows(state: PureDirectState): List<Pair<String, String>> = buildList {
    if (state.profiles.isEmpty()) return@buildList
    val classes = state.profiles.map { "${it.audioClass}.0" }.distinct().sorted().joinToString(" / ")
    add(pureDirectString(PureDirectCopy.VERSION) to classes)
    val ranges = state.profiles.flatMap { profile ->
        profile.rates.mapNotNull { range ->
            val max = minOf(range.maximum, profile.maximumRate)
            if (max < range.minimum) null else range.minimum to max
        }
    }.distinct().sortedBy { it.first }.map { (minimum, maximum) ->
        if (minimum == maximum) pureDirectString(PureDirectCopy.HZ, minimum)
        else pureDirectString(PureDirectCopy.RANGE, minimum, maximum)
    }
    if (ranges.isNotEmpty()) add(pureDirectString(PureDirectCopy.RATES) to ranges.joinToString(", "))
}

@Composable
private fun pcmRows(state: PureDirectState): List<Pair<String, String>> = buildList {
    val pending = pureDirectString(PureDirectCopy.PENDING_FORMAT)
    state.sourceMimeType?.let { mime ->
        val source = listOf(mime, pcmLabel(state.sourceRate, state.sourceBits)).filter(String::isNotBlank)
        add(pureDirectString(PureDirectCopy.SOURCE) to source.joinToString(" · "))
    }
    if (state.pcmRate <= 0) return@buildList
    add(pureDirectString(PureDirectCopy.DECODED) to pcmLabel(state.pcmRate, state.pcmBits))
    add(pureDirectString(PureDirectCopy.EFFECTIVE) to
        if (state.metrics?.configured == true) pcmLabel(state.pcmRate, state.outputBits) else pending)
}

@Composable
private fun metricRows(metrics: PureDirectMetrics): List<Pair<String, String>> = buildList {
    if (metrics.configured) {
        val clock = when {
            !metrics.feedbackRequired -> PureDirectCopy.NOMINAL
            metrics.feedbackLocked -> PureDirectCopy.FEEDBACK_LOCKED
            else -> PureDirectCopy.FEEDBACK_PENDING
        }
        add(pureDirectString(PureDirectCopy.CLOCK) to pureDirectString(clock))
    }
    add(pureDirectString(PureDirectCopy.BUFFER) to pureDirectString(
        PureDirectCopy.FRAMES, metrics.bufferedFrames, metrics.targetFrames
    ))
    add(pureDirectString(PureDirectCopy.PACKETS) to metrics.packets.toString())
    add(pureDirectString(PureDirectCopy.UNDERRUNS) to metrics.underruns.toString())
    add(pureDirectString(PureDirectCopy.TIMEOUTS) to metrics.timeouts.toString())
    add(pureDirectString(PureDirectCopy.FEEDBACK_REJECTED) to metrics.rejectedFeedback.toString())
}

@Composable
private fun pcmLabel(rate: Int, bits: Int): String =
    listOfNotNull(
        rate.takeIf { it > 0 }?.let { pureDirectString(PureDirectCopy.HZ, it) },
        bits.takeIf { it > 0 }?.let { pureDirectString(PureDirectCopy.BITS, it) }
    ).joinToString(" · ")

private val PureDirectStatus.label: PureDirectCopy
    get() = when (this) {
        PureDirectStatus.STANDARD -> PureDirectCopy.STANDARD
        PureDirectStatus.PERMISSION -> PureDirectCopy.PERMISSION
        PureDirectStatus.PROBING -> PureDirectCopy.PROBING
        PureDirectStatus.REQUESTED -> PureDirectCopy.REQUESTED
        PureDirectStatus.DENIED -> PureDirectCopy.DENIED
        PureDirectStatus.DISCONNECTED -> PureDirectCopy.DISCONNECTED
        PureDirectStatus.INCOMPATIBLE -> PureDirectCopy.INCOMPATIBLE
        PureDirectStatus.FAILED -> PureDirectCopy.FAILED
        PureDirectStatus.DIAGNOSTICS -> PureDirectCopy.DIAGNOSTICS
    }
