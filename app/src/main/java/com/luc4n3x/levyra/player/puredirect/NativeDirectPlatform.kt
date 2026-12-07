package com.luc4n3x.levyra.player.puredirect

import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.AudioDeviceInfo
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioMixerAttributes
import android.media.AudioRouting
import android.media.AudioTrack
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.media3.common.util.Util
import java.nio.ByteBuffer

internal val nativeDirectOutputTypes = setOf(
    AudioDeviceInfo.TYPE_WIRED_HEADPHONES,
    AudioDeviceInfo.TYPE_WIRED_HEADSET,
    AudioDeviceInfo.TYPE_LINE_ANALOG,
    AudioDeviceInfo.TYPE_LINE_DIGITAL,
    AudioDeviceInfo.TYPE_AUX_LINE
)

private val competingMediaOutputTypes = setOf(
    AudioDeviceInfo.TYPE_USB_DEVICE,
    AudioDeviceInfo.TYPE_USB_HEADSET,
    AudioDeviceInfo.TYPE_USB_ACCESSORY,
    AudioDeviceInfo.TYPE_BLUETOOTH_A2DP,
    AudioDeviceInfo.TYPE_HDMI,
    AudioDeviceInfo.TYPE_HEARING_AID,
    AudioDeviceInfo.TYPE_BLE_HEADSET,
    AudioDeviceInfo.TYPE_BLE_SPEAKER,
    AudioDeviceInfo.TYPE_BLE_BROADCAST
)

internal fun AudioManager.mediaRouteIsWired(): Boolean =
    getDevices(AudioManager.GET_DEVICES_OUTPUTS).none { it.isSink && it.type in competingMediaOutputTypes }

internal data class NativeProfile(val encoding: Int, val rates: List<Int>, val channelCounts: List<Int>)

internal data class NativeCapabilities(
    val sampleRates: List<Int>,
    val encodings: List<Int>,
    val channelCounts: List<Int>,
    val directProfiles: List<NativeProfile>?,
    val mediaRouteIsWired: Boolean,
    val mixerOptions: List<NativeMixerOption>?,
    val mixerRate: Int,
    val mixerFrames: Int,
    val proAudio: Boolean,
    val lowLatency: Boolean
)

internal data class PureDirectDeviceInfo(
    val manufacturer: String,
    val model: String,
    val device: String,
    val hardware: String,
    val board: String,
    val soc: String,
    val rom: String,
    val release: String,
    val sdk: Int,
    val securityPatch: String
) {
    companion object {
        fun current(): PureDirectDeviceInfo = PureDirectDeviceInfo(
            manufacturer = safeModel(Build.MANUFACTURER.orEmpty()),
            model = safeModel(Build.MODEL.orEmpty()),
            device = safeModel(Build.DEVICE.orEmpty()),
            hardware = safeModel(Build.HARDWARE.orEmpty()),
            board = safeModel(Build.BOARD.orEmpty()),
            soc = if (Build.VERSION.SDK_INT >= 31) {
                safeModel(listOf(Build.SOC_MANUFACTURER, Build.SOC_MODEL).filter { !it.isNullOrBlank() }.joinToString(" "))
            } else "",
            rom = safeModel(Build.DISPLAY.orEmpty()),
            release = safeModel(Build.VERSION.RELEASE.orEmpty()),
            sdk = Build.VERSION.SDK_INT,
            securityPatch = safeModel(Build.VERSION.SECURITY_PATCH.orEmpty())
        )
    }
}

internal val nativeMediaAttributes: AudioAttributes by lazy {
    AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_MEDIA)
        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
        .build()
}

internal fun AudioManager.nativeDirectOutputs(): List<AudioDeviceInfo> =
    getDevices(AudioManager.GET_DEVICES_OUTPUTS).filter { it.isSink && it.type in nativeDirectOutputTypes }
        .sortedBy(AudioDeviceInfo::getId)

internal fun AudioDeviceInfo.toNativeDac() = PureDirectDac(
    id = NATIVE_ID_PREFIX + id,
    name = safeModel(productName?.toString().orEmpty()),
    manufacturer = "",
    path = PureDirectPath.NATIVE,
    type = type
)

internal fun nativeDeviceId(id: String): Int? = id.removePrefix(NATIVE_ID_PREFIX).takeIf { id.startsWith(NATIVE_ID_PREFIX) }?.toIntOrNull()

internal const val NATIVE_ID_PREFIX = "native:"

internal fun nativeCapabilities(context: Context, audioManager: AudioManager, device: AudioDeviceInfo): NativeCapabilities {
    val wiredRoute = audioManager.mediaRouteIsWired()
    return NativeCapabilities(
        sampleRates = device.sampleRates.toList().sorted(),
        encodings = device.encodings.toList().sorted(),
        channelCounts = device.channelCounts.toList().sorted(),
        directProfiles = if (Build.VERSION.SDK_INT >= 33 && wiredRoute) directProfiles(audioManager) else null,
        mediaRouteIsWired = wiredRoute,
        mixerOptions = if (Build.VERSION.SDK_INT >= 34) mixerOptions(audioManager, device).map { it.first } else null,
        mixerRate = audioManager.getProperty(AudioManager.PROPERTY_OUTPUT_SAMPLE_RATE)?.toIntOrNull() ?: 0,
        mixerFrames = audioManager.getProperty(AudioManager.PROPERTY_OUTPUT_FRAMES_PER_BUFFER)?.toIntOrNull() ?: 0,
        proAudio = context.packageManager.hasSystemFeature(PackageManager.FEATURE_AUDIO_PRO),
        lowLatency = context.packageManager.hasSystemFeature(PackageManager.FEATURE_AUDIO_LOW_LATENCY)
    )
}

@RequiresApi(33)
private fun directProfiles(audioManager: AudioManager): List<NativeProfile> = try {
    audioManager.getDirectProfilesForAttributes(nativeMediaAttributes).map { profile ->
        NativeProfile(
            encoding = profile.format,
            rates = profile.sampleRates.toList().sorted(),
            channelCounts = profile.channelMasks.map(Integer::bitCount).distinct().sorted()
        )
    }.distinct()
} catch (_: RuntimeException) {
    emptyList()
}

@RequiresApi(34)
private fun mixerOptions(audioManager: AudioManager, device: AudioDeviceInfo): List<Pair<NativeMixerOption, AudioMixerAttributes>> = try {
    audioManager.getSupportedMixerAttributes(device).map { attributes ->
        NativeMixerOption(
            bitPerfect = attributes.mixerBehavior == AudioMixerAttributes.MIXER_BEHAVIOR_BIT_PERFECT,
            rate = attributes.format.sampleRate,
            encoding = attributes.format.encoding,
            channels = attributes.format.channelCount
        ) to attributes
    }
} catch (_: RuntimeException) {
    emptyList()
}

internal class AndroidNativeOutputPlatform(
    private val audioManager: AudioManager,
    private val device: AudioDeviceInfo
) : NativeOutputPlatform {
    override val sdk: Int = Build.VERSION.SDK_INT
    override val deviceId: Int = device.id
    override val deviceType: Int = device.type
    private var bitPerfectApplied = false

    override fun openTrack(spec: NativeTrackSpec, onRouted: (NativeRoutedDevice?) -> Unit): NativePcmTrack {
        val channelMask = Util.getAudioTrackChannelConfig(spec.channels)
        require(channelMask != AudioFormat.CHANNEL_INVALID)
        val format = AudioFormat.Builder()
            .setSampleRate(spec.rate)
            .setEncoding(spec.encoding)
            .setChannelMask(channelMask)
            .build()
        val minimum = AudioTrack.getMinBufferSize(spec.rate, channelMask, spec.encoding)
        require(minimum > 0)
        val target = (spec.rate.toLong() * spec.frameBytes * TRACK_BUFFER_MS / 1000).toInt()
        val track = AudioTrack.Builder()
            .setAudioAttributes(nativeMediaAttributes)
            .setAudioFormat(format)
            .setTransferMode(AudioTrack.MODE_STREAM)
            .setBufferSizeInBytes(maxOf(minimum * 2, target))
            .build()
        if (track.state != AudioTrack.STATE_INITIALIZED) {
            track.release()
            throw UnsupportedOperationException()
        }
        track.setPreferredDevice(device)
        return AndroidNativeTrack(track, onRouted)
    }

    override fun applyBitPerfect(spec: NativeTrackSpec): NativeBitPerfect =
        if (Build.VERSION.SDK_INT >= 34) applyBitPerfect34(spec) else NativeBitPerfect.UNSUPPORTED_ANDROID

    @RequiresApi(34)
    private fun applyBitPerfect34(spec: NativeTrackSpec): NativeBitPerfect {
        val options = mixerOptions(audioManager, device)
        val index = selectBitPerfect(options.map { it.first }, spec)
        if (index < 0) {
            clearBitPerfect()
            return NativeBitPerfect.NOT_OFFERED
        }
        val applied = try {
            audioManager.setPreferredMixerAttributes(nativeMediaAttributes, device, options[index].second)
        } catch (_: RuntimeException) {
            false
        }
        if (!applied) {
            clearBitPerfect()
            return NativeBitPerfect.REJECTED
        }
        bitPerfectApplied = true
        val readBack = try {
            audioManager.getPreferredMixerAttributes(nativeMediaAttributes, device)
        } catch (_: RuntimeException) {
            null
        }
        val confirmed = readBack?.mixerBehavior == AudioMixerAttributes.MIXER_BEHAVIOR_BIT_PERFECT &&
            readBack.format.sampleRate == spec.rate && readBack.format.encoding == spec.encoding
        return if (confirmed) NativeBitPerfect.APPLIED else NativeBitPerfect.REJECTED
    }

    override fun clearBitPerfect() {
        if (!bitPerfectApplied || Build.VERSION.SDK_INT < 34) return
        bitPerfectApplied = false
        clearBitPerfect34()
    }

    @RequiresApi(34)
    private fun clearBitPerfect34() {
        try {
            audioManager.clearPreferredMixerAttributes(nativeMediaAttributes, device)
        } catch (_: RuntimeException) {
        }
    }

    @Suppress("DEPRECATION")
    override fun directDeclared(spec: NativeTrackSpec): NativeDirectDeclared {
        if (!audioManager.mediaRouteIsWired()) return NativeDirectDeclared.UNKNOWN
        val channelMask = Util.getAudioTrackChannelConfig(spec.channels)
        val format = AudioFormat.Builder().setSampleRate(spec.rate).setEncoding(spec.encoding)
            .setChannelMask(channelMask).build()
        return try {
            when {
                Build.VERSION.SDK_INT >= 33 -> declared(
                    AudioManager.getDirectPlaybackSupport(format, nativeMediaAttributes) !=
                        AudioManager.DIRECT_PLAYBACK_NOT_SUPPORTED
                )
                Build.VERSION.SDK_INT >= 29 -> declared(AudioTrack.isDirectPlaybackSupported(format, nativeMediaAttributes))
                else -> NativeDirectDeclared.UNKNOWN
            }
        } catch (_: RuntimeException) {
            NativeDirectDeclared.UNKNOWN
        }
    }

    override fun mixerRate(): Int =
        audioManager.getProperty(AudioManager.PROPERTY_OUTPUT_SAMPLE_RATE)?.toIntOrNull() ?: 0

    private fun declared(value: Boolean) =
        if (value) NativeDirectDeclared.DECLARED else NativeDirectDeclared.NOT_DECLARED

    private companion object {
        const val TRACK_BUFFER_MS = 300L
    }
}

private class AndroidNativeTrack(
    private val track: AudioTrack,
    private val onRouted: (NativeRoutedDevice?) -> Unit
) : NativePcmTrack {
    private val routingListener = AudioRouting.OnRoutingChangedListener { router ->
        onRouted(router.routedDevice?.toRouted())
    }

    init {
        track.addOnRoutingChangedListener(routingListener, null)
    }

    override val bufferFrames: Int get() = track.bufferSizeInFrames

    override fun write(buffer: ByteBuffer, size: Int): Int = track.write(buffer, size, AudioTrack.WRITE_NON_BLOCKING)

    override fun play() = track.play()

    override fun pause() = track.pause()

    override fun flush() = track.flush()

    override fun stop() = track.stop()

    override fun headPosition(): Int = track.playbackHeadPosition

    override fun underruns(): Int = track.underrunCount

    override fun setVolume(volume: Float) {
        track.setVolume(volume)
    }

    override fun routedDevice(): NativeRoutedDevice? = track.routedDevice?.toRouted()

    override fun release() {
        track.removeOnRoutingChangedListener(routingListener)
        track.release()
    }
}

private fun AudioDeviceInfo.toRouted() = NativeRoutedDevice(id, type, safeModel(productName?.toString().orEmpty()))
