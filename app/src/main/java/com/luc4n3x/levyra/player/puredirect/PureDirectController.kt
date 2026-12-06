package com.luc4n3x.levyra.player.puredirect

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.usb.UsbConstants
import android.hardware.usb.UsbDevice
import android.hardware.usb.UsbManager
import android.os.Build
import androidx.core.content.ContextCompat
import androidx.media3.common.Format
import com.luc4n3x.levyra.BuildConfig
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.sin
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONArray
import org.json.JSONObject

internal enum class PureDirectStatus {
    STANDARD, PERMISSION, PROBING, REQUESTED, DENIED, DISCONNECTED, INCOMPATIBLE, FAILED, DIAGNOSTICS
}

internal data class PureDirectDac(val id: String, val name: String, val manufacturer: String)
internal data class PureDirectRateTest(val rate: Int, val channels: Int, val bits: Int, val result: Int)

internal data class PureDirectState(
    val available: Boolean = false,
    val devices: List<PureDirectDac> = emptyList(),
    val selected: PureDirectDac? = null,
    val status: PureDirectStatus = PureDirectStatus.STANDARD,
    val profiles: List<PureDirectProfile> = emptyList(),
    val sourceMimeType: String? = null,
    val sourceRate: Int = 0,
    val sourceBits: Int = 0,
    val pcmRate: Int = 0,
    val pcmBits: Int = 0,
    val outputBits: Int = 0,
    val metrics: PureDirectMetrics? = null,
    val volume: PureDirectVolume? = null,
    val rateTests: List<PureDirectRateTest> = emptyList(),
    val toneCompleted: Boolean? = null,
    val error: Int? = null
) {
    val directActive: Boolean get() = status == PureDirectStatus.REQUESTED && metrics?.configured == true &&
        metrics.packets > 0 && metrics.error == 0
    val pcmVerified: Boolean get() = metrics?.pcmVerified == true

    fun report(): String = JSONObject().apply {
        put("schema", 1)
        put("levyra", BuildConfig.VERSION_NAME)
        put("androidApi", Build.VERSION.SDK_INT)
        put("smartphone", safeModel(Build.MODEL))
        selected?.let {
            put("dac", safeModel(it.name))
            put("manufacturer", safeModel(it.manufacturer))
        }
        put("status", status.name)
        put("directActive", directActive)
        put("internalPcmVerification", pcmVerified)
        put("hardwareVerification", "not_performed_by_app")
        error?.let { put("usbError", it) }
        if (pcmRate != 0) put("pcmRateHz", pcmRate)
        if (pcmBits != 0) put("pcmBits", pcmBits)
        if (outputBits != 0) put("usbBits", outputBits)
        put("profiles", JSONArray(profiles.map { profile ->
            JSONObject().apply {
                put("uac", profile.audioClass)
                put("channels", profile.channels)
                put("bits", profile.bits)
                put("subslotBits", profile.subslotBits)
                put("endpointRateCeilingHz", profile.maximumRate)
                put("rates", JSONArray(profile.rates.map { range ->
                    JSONArray(listOf(range.minimum, range.maximum, range.resolution))
                }))
            }
        }))
        put("configurationTests", JSONArray(rateTests.map { JSONArray(listOf(it.rate, it.channels, it.bits, it.result)) }))
        toneCompleted?.let { put("referenceSignalCompleted", it) }
        metrics?.let {
            put("usbPackets", it.packets)
            put("pcmFrames", it.frames)
            put("underruns", it.underruns)
            put("timeouts", it.timeouts)
            put("rejectedFeedback", it.rejectedFeedback)
            put("bufferedFrames", it.bufferedFrames)
            put("targetFrames", it.targetFrames)
            put("feedbackRequired", it.feedbackRequired)
            put("feedbackLocked", it.feedbackLocked)
        }
    }.toString(2)
}

private fun safeModel(value: String): String = value.filterNot(Char::isISOControl).trim().take(80)

internal class PureDirectController(
    private val context: Context,
    private val scope: CoroutineScope,
    private val state: MutableStateFlow<PureDirectState>,
    private val switchOutput: (PureDirectConnection?, Boolean) -> Boolean,
    private val pausePlayback: () -> Boolean,
    private val resumePlayback: () -> Unit = {},
    private val holdUsbAudio: (Boolean) -> Unit = {}
) {
    private enum class Operation { ACTIVATE, TEST_RATES, SIGNAL }

    private val manager = context.getSystemService(UsbManager::class.java)
    private val permissionAction = "${context.packageName}.puredirect.USB_PERMISSION"
    private var registered = false
    private var pendingIntent: PendingIntent? = null
    private var permissionRequest: Pair<UsbDevice, Operation>? = null
    private var operation: Job? = null
    private var operationId = 0
    private var activeUsbOperation: Int? = null
    private var resumeAfterProbe = false
    private var retiring: PureDirectConnection? = null
    @Volatile private var current: PureDirectConnection? = null
    private var selectedDevice: UsbDevice? = null
    private var requestCode = 0
    private var usbAudioHeld = false
    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            when (intent.action) {
                permissionAction -> onPermission(intent.getIntExtra(EXTRA_USB_REQUEST, 0))
                UsbManager.ACTION_USB_DEVICE_ATTACHED, UsbManager.ACTION_USB_DEVICE_DETACHED -> refresh()
            }
        }
    }

    val requested: Boolean get() = current != null
    val blocksPlayback: Boolean get() = activeUsbOperation != null

    fun initialize() {
        if (manager == null || !context.packageManager.hasSystemFeature("android.hardware.usb.host")) return
        val filter = IntentFilter(permissionAction).apply {
            addAction(UsbManager.ACTION_USB_DEVICE_ATTACHED)
            addAction(UsbManager.ACTION_USB_DEVICE_DETACHED)
        }
        ContextCompat.registerReceiver(context, receiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
        registered = true
        state.update { it.copy(available = true) }
        refresh()
    }

    fun recordPlayIntent(playing: Boolean) {
        if (blocksPlayback) resumeAfterProbe = playing
    }

    fun cancelProbe() {
        if (blocksPlayback || permissionRequest != null) disable(resume = false)
    }

    fun refresh() {
        if (!registered) return
        val devices = candidates()
        state.update { it.copy(devices = devices.map(UsbDevice::toDac)) }
        val selected = selectedDevice ?: return
        if (devices.none { it == selected }) {
            disconnect(PureDirectStatus.DISCONNECTED, PureDirectConnection.DEVICE_GONE)
        }
    }

    fun enable(id: String) = request(id, Operation.ACTIVATE)
    fun testRates(id: String) = request(id, Operation.TEST_RATES)
    fun playSignal(id: String) = request(id, Operation.SIGNAL)

    fun disable(resume: Boolean = true) {
        cancelOperation()
        val previous = current
        current = null
        selectedDevice = null
        if (previous != null) {
            val wasPlaying = pausePlayback()
            retire(previous, resume && wasPlaying)
        }
        state.update {
            it.copy(status = PureDirectStatus.STANDARD, metrics = null, volume = null, pcmRate = 0,
                pcmBits = 0, outputBits = 0, error = null)
        }
    }

    fun updateSource(format: Format) {
        state.update {
            it.copy(sourceMimeType = format.sampleMimeType, sourceRate = format.sampleRate.coerceAtLeast(0),
                sourceBits = format.pureDirectBits())
        }
    }

    fun update(connection: PureDirectPcmRoute, format: Format?, bits: Int, metrics: PureDirectMetrics?) {
        if (current !== connection) return
        state.update {
            if (current !== connection) it else it.copy(
                pcmRate = format?.sampleRate ?: 0, pcmBits = format?.pureDirectBits() ?: 0,
                outputBits = bits, metrics = metrics,
                volume = if (metrics?.hardwareVolume == true) it.volume else null
            )
        }
    }

    fun failed(connection: PureDirectPcmRoute, error: Int) {
        (connection as? PureDirectConnection)?.revoke()
        scope.launch {
            if (current === connection) disconnect(
                if (error == PureDirectConnection.DEVICE_GONE) PureDirectStatus.DISCONNECTED else PureDirectStatus.FAILED,
                error
            )
        }
    }

    fun readVolume(value: Int? = null) {
        val connection = current ?: return
        if (volumeJob?.isActive == true || state.value.metrics?.hardwareVolume != true) return
        volumeJob = scope.launch {
            val (error, info) = withContext(Dispatchers.IO) {
                connection.call<Pair<Int?, IntArray?>>(null to null) { handle ->
                    val result = value?.let { PureDirectNative.setVolume(handle, it) }
                    result to PureDirectNative.volume(handle)
                }
            }
            if (current === connection) state.update {
                it.copy(volume = info?.let { values ->
                    PureDirectVolume(values[0], values[1], values[2], values[3])
                }, error = error?.takeIf { code -> code < 0 } ?: it.error)
            }
        }
    }

    private var volumeJob: Job? = null

    fun close() {
        cancelOperation()
        current?.revoke()
        current = null
        activeUsbOperation = null
        retiring = null
        syncUsbAudioHold()
        if (registered) context.unregisterReceiver(receiver)
        registered = false
        selectedDevice = null
        state.value = PureDirectState()
    }

    private fun candidates(): List<UsbDevice> = manager?.deviceList?.values.orEmpty().filter { device ->
        (0 until device.interfaceCount).any { index ->
            val interfaceInfo = device.getInterface(index)
            interfaceInfo.interfaceClass == UsbConstants.USB_CLASS_AUDIO && interfaceInfo.interfaceSubclass == 2 &&
                interfaceInfo.endpointCount > 0 && (0 until interfaceInfo.endpointCount).any { endpointIndex ->
                    val endpoint = interfaceInfo.getEndpoint(endpointIndex)
                    endpoint.type == UsbConstants.USB_ENDPOINT_XFER_ISOC && endpoint.direction == UsbConstants.USB_DIR_OUT
                }
        }
    }.sortedBy(UsbDevice::getDeviceId)

    private fun request(id: String, action: Operation) {
        if (!registered || current != null || operation?.isActive == true || permissionRequest != null || retiring != null || blocksPlayback) return
        val usb = manager ?: return
        val device = candidates().firstOrNull { it.deviceName == id } ?: return
        selectedDevice = device
        state.update {
            it.copy(selected = device.toDac(), profiles = emptyList(), metrics = null,
                rateTests = emptyList(), toneCompleted = null, error = null, volume = null)
        }
        if (usb.hasPermission(device)) {
            start(device, action)
        } else {
            permissionRequest = device to action
            state.update { it.copy(status = PureDirectStatus.PERMISSION) }
            val sequence = ++requestCode
            val request = PendingIntent.getBroadcast(
                context, sequence, Intent(permissionAction).setPackage(context.packageName)
                    .putExtra(EXTRA_USB_REQUEST, sequence),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_ONE_SHOT
            )
            pendingIntent = request
            try {
                usb.requestPermission(device, request)
            } catch (_: SecurityException) {
                cancelOperation()
                state.update { it.copy(status = PureDirectStatus.DENIED) }
            }
        }
    }

    private fun onPermission(sequence: Int) {
        if (sequence != requestCode) return
        val (device, action) = permissionRequest ?: return
        permissionRequest = null
        pendingIntent = null
        if (candidates().none { it == device }) {
            disconnect(PureDirectStatus.DISCONNECTED, PureDirectConnection.DEVICE_GONE)
        } else if (manager?.hasPermission(device) == true) {
            start(device, action)
        } else {
            state.update { it.copy(status = PureDirectStatus.DENIED) }
        }
    }

    private fun start(device: UsbDevice, action: Operation) {
        val usb = manager ?: return
        val generation = ++operationId
        activeUsbOperation = generation
        syncUsbAudioHold()
        resumeAfterProbe = pausePlayback()
        state.update { it.copy(status = PureDirectStatus.PROBING) }
        operation = scope.launch(start = CoroutineStart.UNDISPATCHED) {
            var opened: PureDirectConnection? = null
            var transferred = false
            try {
                withContext(Dispatchers.IO) {
                    val result = openConnection(usb, device)
                    val connection = result.getOrNull()
                    opened = connection
                    val accepted = withContext(Dispatchers.Main) acceptance@{
                        if (generation != operationId || selectedDevice != device) return@acceptance false
                        if (connection == null) {
                            reportOpenFailure(result)
                            return@acceptance false
                        }
                        val status = when {
                            action != Operation.ACTIVATE -> PureDirectStatus.DIAGNOSTICS
                            activate(connection, generation) -> PureDirectStatus.REQUESTED.also { transferred = true }
                            else -> PureDirectStatus.FAILED
                        }
                        state.update { it.copy(status = status, profiles = connection.profiles) }
                        true
                    }
                    if (connection != null && accepted && action != Operation.ACTIVATE) {
                        runDiagnostics(connection, device, action, generation)
                    }
                }
            } finally {
                if (!transferred) releaseProbe(opened, generation)
            }
        }
    }

    private fun openConnection(usb: UsbManager, device: UsbDevice): Result<PureDirectConnection> =
        if (PureDirectNative.loaded) PureDirectConnection.open(usb, device) else {
            Result.failure(PureDirectUsbException(PureDirectConnection.UNSUPPORTED))
        }

    private fun reportOpenFailure(result: Result<PureDirectConnection>) {
        val code = (result.exceptionOrNull() as? PureDirectUsbException)?.errno
        val status = if (code == PureDirectConnection.UNSUPPORTED) PureDirectStatus.INCOMPATIBLE else PureDirectStatus.FAILED
        state.update { it.copy(error = code, status = status) }
    }

    private fun activate(connection: PureDirectConnection, generation: Int): Boolean {
        activeUsbOperation = null
        current = connection
        if (switchOutput(connection, resumeAfterProbe)) return true
        current = null
        activeUsbOperation = generation
        return false
    }

    private suspend fun runDiagnostics(connection: PureDirectConnection, device: UsbDevice, action: Operation, generation: Int) {
        val results = if (action == Operation.TEST_RATES) checkRates(connection, generation) else emptyList()
        val tone = if (action == Operation.SIGNAL) playReferenceSignal(connection, generation) else null
        withContext(Dispatchers.Main) {
            if (generation == operationId && selectedDevice == device) state.update {
                it.copy(status = PureDirectStatus.STANDARD, rateTests = results, toneCompleted = tone)
            }
        }
    }

    private suspend fun releaseProbe(opened: PureDirectConnection?, generation: Int) {
        opened?.close()
        withContext(NonCancellable) {
            opened?.awaitClosed()
            val owned = activeUsbOperation == generation
            if (owned) activeUsbOperation = null
            syncUsbAudioHold()
            if (owned && generation == operationId && resumeAfterProbe) {
                resumeAfterProbe = false
                resumePlayback()
            }
        }
    }

    private suspend fun checkRates(connection: PureDirectConnection, generation: Int): List<PureDirectRateTest> {
        val profiles = connection.profiles.sortedBy { it.bits }
        val allRates = (listOf(44100, 48000, 88200, 96000, 176400, 192000, 352800, 384000, 705600, 768000) +
            profiles.flatMap { profile -> profile.rates.flatMap { listOf(it.minimum, it.maximum) } })
            .distinct().sorted().take(48)
        val results = mutableListOf<PureDirectRateTest>()
        for (rate in allRates) {
            delay(1)
            val profile = profiles.firstOrNull { it.supports(rate, it.channels, it.bits) } ?: continue
            val code = connection.call(PureDirectConnection.DEVICE_GONE) {
                PureDirectNative.testRate(it, rate, profile.channels, profile.bits)
            }
            results += PureDirectRateTest(rate, profile.channels, profile.bits, code)
            withContext(Dispatchers.Main) {
                if (generation == operationId) state.update { it.copy(rateTests = results.toList()) }
            }
        }
        return results
    }

    private suspend fun playReferenceSignal(connection: PureDirectConnection, generation: Int): Boolean {
        val rates = listOf(48000, 44100, 96000)
        val rate = rates.firstOrNull { rate -> connection.profiles.any { it.supports(rate, 2, 16) } }
            ?: return false
        val bits = connection.start(rate, 2, 16)
        if (bits <= 0) {
            withContext(Dispatchers.Main) {
                if (generation == operationId) state.update { it.copy(error = bits) }
            }
            return false
        }
        val metrics = LongArray(14)
        val result = streamReferenceSignal(connection, rate, metrics)
        if (result == null && metrics[7] == 0L) {
            metrics[3]++
            metrics[7] = -110
        }
        withContext(Dispatchers.Main) {
            if (generation == operationId) state.update {
                it.copy(pcmRate = rate, pcmBits = 16, outputBits = bits,
                    metrics = metrics.pureDirectMetrics(), error = metrics[7].toInt().takeIf { code -> code != 0 })
            }
        }
        return result == true
    }

    private suspend fun streamReferenceSignal(connection: PureDirectConnection, rate: Int, metrics: LongArray): Boolean? {
        val frames = rate * 2
        val buffer = ByteBuffer.allocateDirect(2048 * 4).order(ByteOrder.LITTLE_ENDIAN)
        var generated = 0
        var position = 0
        var drained = false
        return withTimeoutOrNull(7_000L) {
            connection.play(true)
            while (true) {
                if (!buffer.hasRemaining() || generated == 0) {
                    generated = fillReferenceSignal(buffer, generated, frames, rate)
                }
                if (buffer.hasRemaining()) {
                    val write = connection.write(buffer, buffer.position(), buffer.remaining())
                    if (write < 0) {
                        connection.stats(metrics)
                        metrics[7] = write.toLong()
                        return@withTimeoutOrNull false
                    }
                    buffer.position(buffer.position() + write)
                    position += write / 4
                }
                if (position == frames && !drained) {
                    drained = true
                    connection.drain()
                }
                connection.stats(metrics)
                if (metrics[7] != 0L || metrics[11] != 0L) {
                    return@withTimeoutOrNull metrics[7] == 0L && metrics[0] == frames.toLong() && metrics[10] != 0L
                }
                delay(4L)
            }
            @Suppress("UNREACHABLE_CODE")
            false
        }
    }

    private fun fillReferenceSignal(buffer: ByteBuffer, start: Int, frames: Int, rate: Int): Int {
        var generated = start
        buffer.clear()
        repeat(minOf(2048, frames - generated)) {
            val envelope = minOf(generated, frames - 1 - generated, rate / 20) / (rate / 20.0)
            val sample = (sin(2.0 * PI * 997 * generated / rate) * 519 * envelope).toInt().toShort()
            buffer.putShort(sample).putShort(sample)
            generated++
        }
        buffer.flip()
        return generated
    }

    private fun disconnect(status: PureDirectStatus, error: Int?) {
        selectedDevice = null
        cancelOperation()
        val previous = current
        current = null
        if (previous != null) {
            previous.revoke()
            pausePlayback()
            retire(previous, resume = false)
        }
        state.update { it.copy(status = status, volume = null, error = error) }
    }

    private fun retire(previous: PureDirectConnection, resume: Boolean) {
        retiring = previous
        if (!switchOutput(null, resume)) previous.close()
        scope.launch {
            previous.awaitClosed()
            if (retiring === previous) retiring = null
            syncUsbAudioHold()
        }
    }

    private fun syncUsbAudioHold() {
        val held = current != null || activeUsbOperation != null || retiring != null
        if (held == usbAudioHeld) return
        usbAudioHeld = held
        holdUsbAudio(held)
    }

    private fun cancelOperation() {
        operationId++
        pendingIntent?.cancel()
        pendingIntent = null
        permissionRequest = null
        operation?.cancel()
        operation = null
    }
}

private fun UsbDevice.toDac() = PureDirectDac(
    id = deviceName,
    name = safeModel(productName.orEmpty()).ifBlank { "%04x:%04x".format(vendorId, productId) },
    manufacturer = safeModel(manufacturerName.orEmpty())
)

private const val EXTRA_USB_REQUEST = "puredirect.usb.request"
