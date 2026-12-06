package com.luc4n3x.levyra.ui.settings

import android.content.ClipData
import android.content.ClipboardManager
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
import com.luc4n3x.levyra.player.puredirect.PureDirectDac
import com.luc4n3x.levyra.player.puredirect.PureDirectMetrics
import com.luc4n3x.levyra.player.puredirect.PureDirectState
import com.luc4n3x.levyra.player.puredirect.PureDirectStatus
import com.luc4n3x.levyra.ui.i18n.LocalLevyraStrings
import com.luc4n3x.levyra.ui.i18n.PureDirectActions
import com.luc4n3x.levyra.ui.i18n.PureDirectCopy
import com.luc4n3x.levyra.ui.i18n.pureDirectActionStrings
import com.luc4n3x.levyra.ui.i18n.pureDirectString
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val GitHubReportUrl =
    "https://github.com/LUC4N3X/Levyra-deepsound/issues/new?template=puredirect_usb_dac.yml"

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
            text = pureDirectString(if (state.directActive) PureDirectCopy.DIRECT else state.status.label),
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
        Text(pureDirectString(PureDirectCopy.NO_DAC), style = MaterialTheme.typography.bodyMedium)
        return
    }
    if (state.devices.size <= 1 || !enabled) return
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        state.devices.forEach { device ->
            FilterChip(
                selected = selected.id == device.id,
                onClick = { onChoose(device.id) },
                modifier = Modifier.heightIn(min = 48.dp),
                label = { Text(device.name) }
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
    } else if (selected != null) {
        Text(pureDirectString(PureDirectCopy.JOIN, selected.name, selected.manufacturer).trimEnd(' ', '·'))
    }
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
        TextButton(onClick = { PlaybackService.testPureDirectRates(selected.id) }, enabled = !busy) {
            Text(pureDirectString(PureDirectCopy.TEST_RATES))
        }
        TextButton(onClick = { onTone(selected) }, enabled = !busy) {
            Text(pureDirectString(PureDirectCopy.TONE))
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
            uriHandler.openUri(GitHubReportUrl)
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
    return buildList {
        add(pureDirectString(PureDirectCopy.CONNECTED) to
            listOf(device.name, device.manufacturer).filter(String::isNotBlank).joinToString(" · "))
        addProfileRows(state)
        add(pureDirectString(PureDirectCopy.DRIVER) to pureDirectString(state.status.label))
        add(pureDirectString(PureDirectCopy.OUTPUT) to pureDirectString(state.outputCopy))
        addPcmRows(state)
        state.metrics?.let { addMetricRows(it) }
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

private val PureDirectState.outputCopy: PureDirectCopy
    get() = when {
        directActive -> PureDirectCopy.DIRECT
        status == PureDirectStatus.REQUESTED -> PureDirectCopy.PENDING_FORMAT
        else -> PureDirectCopy.STANDARD
    }

@Composable
private fun MutableList<Pair<String, String>>.addProfileRows(state: PureDirectState) {
    if (state.profiles.isEmpty()) return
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
private fun MutableList<Pair<String, String>>.addPcmRows(state: PureDirectState) {
    val pending = pureDirectString(PureDirectCopy.PENDING_FORMAT)
    state.sourceMimeType?.let { mime ->
        val source = listOf(mime, pcmLabel(state.sourceRate, state.sourceBits)).filter(String::isNotBlank)
        add(pureDirectString(PureDirectCopy.SOURCE) to source.joinToString(" · "))
    }
    if (state.pcmRate <= 0) return
    add(pureDirectString(PureDirectCopy.DECODED) to pcmLabel(state.pcmRate, state.pcmBits))
    add(pureDirectString(PureDirectCopy.EFFECTIVE) to
        if (state.metrics?.configured == true) pcmLabel(state.pcmRate, state.outputBits) else pending)
}

@Composable
private fun MutableList<Pair<String, String>>.addMetricRows(metrics: PureDirectMetrics) {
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
