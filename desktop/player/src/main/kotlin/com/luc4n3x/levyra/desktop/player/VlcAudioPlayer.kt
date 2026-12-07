package com.luc4n3x.levyra.desktop.player

import com.luc4n3x.levyra.desktop.core.extractor.ExtractorHttp
import com.luc4n3x.levyra.desktop.core.localmusic.matchesMediaUrl
import com.luc4n3x.levyra.desktop.core.localmusic.resolveLocalFile
import com.luc4n3x.levyra.desktop.core.model.DesktopSettings
import com.luc4n3x.levyra.desktop.core.stream.YoutubeStreamIdentity
import java.net.URI
import java.nio.file.Path
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong
import kotlin.math.abs
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import org.schabi.newpipe.extractor.services.youtube.YoutubeParsingHelper
import uk.co.caprica.vlcj.factory.MediaPlayerFactory
import uk.co.caprica.vlcj.player.base.MediaPlayer
import uk.co.caprica.vlcj.player.base.MediaPlayerEventAdapter

internal data class YoutubePlaybackHttpOptions(
    val userAgent: String,
    val referrer: String?
)

internal fun youtubePlaybackHttpOptions(url: String): YoutubePlaybackHttpOptions? {
    val identity = YoutubeStreamIdentity.forUrl(url) ?: return null
    return YoutubePlaybackHttpOptions(identity.userAgent, identity.referrer)
}

private val youtubeRequestNumber = AtomicLong(1L)

internal fun youtubePlaybackUrl(url: String): String {
    val uri = runCatching { URI(url) }.getOrNull() ?: return url
    val host = uri.host.orEmpty().lowercase(Locale.ROOT)
    val path = uri.path.orEmpty().lowercase(Locale.ROOT)
    if (!host.endsWith("googlevideo.com") || !path.contains("videoplayback")) return url
    if (path.endsWith(".m3u8") || path.endsWith(".mpd")) return url
    if (Regex("(?:^|[?&])sq=", RegexOption.IGNORE_CASE).containsMatchIn(url)) return url
    if (Regex("(?:^|[?&])rn=", RegexOption.IGNORE_CASE).containsMatchIn(url)) return url

    val fragmentIndex = url.indexOf('#')
    val base = if (fragmentIndex >= 0) url.substring(0, fragmentIndex) else url
    val fragment = if (fragmentIndex >= 0) url.substring(fragmentIndex) else ""
    val separator = if ('?' in base) '&' else '?'
    return "$base${separator}rn=${youtubeRequestNumber.getAndIncrement()}$fragment"
}

internal fun shouldBridgeYoutubePlayback(url: String): Boolean {
    val uri = runCatching { URI(url) }.getOrNull() ?: return false
    val host = uri.host.orEmpty().lowercase(Locale.ROOT)
    val googleVideo = host == "googlevideo.com" || host.endsWith(".googlevideo.com")
    return uri.scheme.equals("https", ignoreCase = true) &&
        uri.userInfo == null &&
        (uri.port == -1 || uri.port == 443) &&
        googleVideo
}

internal class MediaReplacementGuard {
    private val replacing = AtomicBoolean(false)

    fun begin() {
        replacing.set(true)
    }

    fun opened() {
        replacing.set(false)
    }

    fun shouldSuppressTerminalEvent(): Boolean = replacing.get()
}

class VlcAudioPlayer private constructor(
    private val sharedFactory: SharedMediaPlayerFactory,
    val nativePath: String,
    private val openPcmOutput: (String) -> PcmOutput = JavaSoundPcmOutput::open
) : AudioPlayer {

    @Volatile
    private var mediaPlayer: MediaPlayer = sharedFactory.factory.mediaPlayers().newMediaPlayer()
    private val released = AtomicBoolean(false)
    private val replacementGuard = MediaReplacementGuard()
    private val bridgeLock = Any()
    private val eventFlow = MutableSharedFlow<PlayerEvent>(
        replay = 0,
        extraBufferCapacity = 128
    )

    private var lastPublishedTimeMs: Long = Long.MIN_VALUE
    private var lastTimePublishNanos: Long = 0L

    @Volatile
    private var loadedUrl: String = ""

    @Volatile
    private var requestedPaused: Boolean = false

    @Volatile
    private var playbackStarted: Boolean = false

    @Volatile
    private var activeBridgeUrl: String = ""

    @Volatile
    private var streamBridge: YoutubeLocalStreamBridge? = null

    @Volatile
    private var selectedOutputDeviceId: String = AudioOutputDevice.SYSTEM_DEFAULT_ID

    @Volatile
    private var appliedOutputDeviceId: String? = null

    @Volatile
    private var headphoneSpatializationEnabled = false

    @Volatile
    private var headphoneOutput: HeadphonePcmCallback? = null

    @Volatile
    private var outputGeneration = 0L

    private var transportGeneration = 0L
    private var seekGeneration = 0L

    @Volatile private var selectedVolume = 100
    @Volatile private var selectedMuted = false
    @Volatile private var selectedSpeed = DesktopSettings.DEFAULT_SPEED
    private var selectedEqualizer = com.luc4n3x.levyra.desktop.core.model.EqualizerSettings()

    override val events: SharedFlow<PlayerEvent> = eventFlow.asSharedFlow()

    private val playerEventListener = object : MediaPlayerEventAdapter() {
        override fun opening(mediaPlayer: MediaPlayer) {
            if (mediaPlayer !== this@VlcAudioPlayer.mediaPlayer) return
            if (
                replacementGuard.shouldSuppressTerminalEvent() &&
                !eventTargetsLoadedMedia(mediaPlayer, allowUnknownMrl = false)
            ) return
            replacementGuard.opened()
            emit(PlayerEvent.Opening)
        }

        override fun buffering(mediaPlayer: MediaPlayer, newCache: Float) {
            if (shouldIgnoreReplacementEvent(mediaPlayer)) return
            emit(PlayerEvent.Buffering(newCache))
        }

        override fun playing(mediaPlayer: MediaPlayer) {
            if (shouldIgnoreReplacementEvent(mediaPlayer)) return
            replacementGuard.opened()
            playbackStarted = true
            mediaPlayer.submit {
                if (!released.get() && mediaPlayer === this@VlcAudioPlayer.mediaPlayer) {
                    if (headphoneOutput == null) {
                        mediaPlayer.audio().setVolume(selectedVolume)
                        mediaPlayer.audio().setMute(selectedMuted)
                    }
                    mediaPlayer.controls().setRate(selectedSpeed)
                }
            }
            emit(PlayerEvent.Playing)
        }

        override fun paused(mediaPlayer: MediaPlayer) {
            if (shouldIgnoreReplacementEvent(mediaPlayer)) return
            emit(PlayerEvent.Paused)
        }

        override fun stopped(mediaPlayer: MediaPlayer) {
            if (mediaPlayer !== this@VlcAudioPlayer.mediaPlayer) return
            if (replacementGuard.shouldSuppressTerminalEvent()) return
            emit(PlayerEvent.Stopped)
        }

        override fun finished(mediaPlayer: MediaPlayer) {
            if (shouldIgnoreTerminalEvent(mediaPlayer)) return
            val finishedUrl = loadedUrl
            val failure = streamBridge?.failureReason(finishedUrl)
            loadedUrl = ""
            requestedPaused = false
            playbackStarted = false
            closeBridgeSession(finishedUrl)
            emit(if (failure == null) PlayerEvent.Finished else PlayerEvent.Failed(failure))
        }

        override fun error(mediaPlayer: MediaPlayer) {
            if (shouldIgnoreTerminalEvent(mediaPlayer)) return
            val failedUrl = loadedUrl
            val reason = streamBridge?.failureReason(failedUrl)
                ?: if (playbackStarted || streamBridge?.didOpenUpstream(failedUrl) == true) {
                    "VLC_DEMUX_FAILED"
                } else {
                    "VLC_OPEN_FAILED"
                }
            loadedUrl = ""
            requestedPaused = false
            playbackStarted = false
            closeBridgeSession(failedUrl)
            emit(PlayerEvent.Failed(reason))
        }

        override fun timeChanged(mediaPlayer: MediaPlayer, newTime: Long) {
            if (shouldIgnoreReplacementEvent(mediaPlayer)) return
            publishTimeChanged(newTime.coerceAtLeast(0L))
        }

        override fun lengthChanged(mediaPlayer: MediaPlayer, newLength: Long) {
            if (shouldIgnoreReplacementEvent(mediaPlayer)) return
            emit(PlayerEvent.LengthChanged(newLength.coerceAtLeast(0L)))
        }
    }

    private fun bindPlayerEvents() {
        mediaPlayer.events().addMediaPlayerEventListener(playerEventListener)
    }

    init {
        bindPlayerEvents()
    }

    @Synchronized
    override fun play(url: String, startAtMs: Long) {
        if (released.get()) return
        transportGeneration++
        beginMediaReplacement()
        recoverFailedHeadphoneOutput()
        val playbackUrl = playbackLocation(url) ?: return
        loadedUrl = playbackUrl
        requestedPaused = false
        playbackStarted = false
        headphoneOutput?.resumeOutput()
        resetTimeThrottle(startAtMs)
        pushOutputDevice()
        val started = runCatching {
            mediaPlayer.media().play(playbackUrl, *mediaOptions(playbackUrl, startAtMs))
        }.getOrDefault(false)
        if (!started) {
            loadedUrl = ""
            closeBridgeSession(playbackUrl)
            emit(PlayerEvent.Failed("VLC_OPEN_FAILED"))
        }
    }

    @Synchronized
    override fun prepare(url: String, startAtMs: Long): Boolean {
        if (released.get()) return false
        val generation = ++transportGeneration
        beginMediaReplacement()
        recoverFailedHeadphoneOutput()
        val playbackUrl = playbackLocation(url) ?: return false
        loadedUrl = playbackUrl
        requestedPaused = true
        playbackStarted = false
        headphoneOutput?.pauseOutput()
        resetTimeThrottle(startAtMs)
        pushOutputDevice()
        val started = runCatching { startPausedSettled(playbackUrl, startAtMs) }.getOrDefault(false)
        if (started && generation != transportGeneration) return false
        if (!started) {
            loadedUrl = ""
            requestedPaused = false
            closeBridgeSession(playbackUrl)
        }
        return started
    }

    @Synchronized
    override fun startPrepared(): Boolean {
        if (released.get() || loadedUrl.isBlank()) return false
        val generation = ++transportGeneration
        awaitPausedStart()
        if (released.get() || loadedUrl.isBlank() || generation != transportGeneration) return false
        headphoneOutput?.resumeOutput()
        val started = runCatching {
            mediaPlayer.controls().start()
        }.getOrDefault(false)
        if (started) {
            requestedPaused = false
        } else {
            val failedUrl = loadedUrl
            loadedUrl = ""
            requestedPaused = false
            playbackStarted = false
            closeBridgeSession(failedUrl)
        }
        return started
    }

    @Synchronized
    override fun createCompanion(): AudioPlayer? {
        if (released.get()) return null
        val retained = sharedFactory.retain() ?: return null
        return runCatching {
            VlcAudioPlayer(retained, nativePath, openPcmOutput).also { companion ->
                companion.applyOutputDevice(selectedOutputDeviceId)
                companion.applyHeadphoneSpatialization(headphoneSpatializationEnabled)
            }
        }.getOrElse {
            retained.release()
            null
        }
    }

    private fun mediaOptions(url: String, startAtMs: Long): Array<String> = buildList {
        if (url.startsWith("http://", ignoreCase = true) || url.startsWith("https://", ignoreCase = true)) {
            val youtube = youtubePlaybackHttpOptions(url)
            add(":http-user-agent=${youtube?.userAgent ?: ExtractorHttp.DESKTOP_USER_AGENT}")
            youtube?.referrer?.let { add(":http-referrer=$it") }
            if (youtube != null || url == activeBridgeUrl) {
                add(":http-reconnect")
            }
        }
        add(":no-video")
        if (startAtMs > 0L) {
            add(":start-time=%.3f".format(Locale.ROOT, startAtMs / 1000.0))
        }
    }.toTypedArray()

    @Synchronized
    override fun resume() {
        if (released.get()) return
        transportGeneration++
        requestedPaused = false
        headphoneOutput?.resumeOutput()
        mediaPlayer.controls().setPause(false)
    }

    @Synchronized
    override fun pause() {
        if (released.get()) return
        transportGeneration++
        requestedPaused = true
        headphoneOutput?.pauseOutput()
        mediaPlayer.controls().setPause(true)
    }

    @Synchronized
    override fun stop() {
        if (released.get()) return
        transportGeneration++
        val stoppedUrl = loadedUrl
        loadedUrl = ""
        requestedPaused = false
        playbackStarted = false
        headphoneOutput?.flushOutput()
        mediaPlayer.controls().stop()
        closeBridgeSession(stoppedUrl)
    }

    @Synchronized
    override fun seekTo(positionMs: Long) {
        if (released.get()) return
        transportGeneration++
        seekGeneration++
        if (!mediaPlayer.status().isSeekable) return
        resetTimeThrottle(positionMs)
        headphoneOutput?.flushOutput()
        mediaPlayer.controls().setTime(positionMs.coerceAtLeast(0L))
    }

    @Synchronized
    override fun setVolume(volume: Int) {
        if (released.get()) return
        selectedVolume = volume.coerceIn(0, 100)
        val callback = headphoneOutput
        if (callback == null) mediaPlayer.audio().setVolume(selectedVolume)
        else callback.applyVolume(selectedVolume, selectedMuted)
    }

    @Synchronized
    override fun setMuted(muted: Boolean) {
        if (released.get()) return
        selectedMuted = muted
        val callback = headphoneOutput
        if (callback == null) mediaPlayer.audio().setMute(muted)
        else callback.applyVolume(selectedVolume, selectedMuted)
    }

    @Synchronized
    override fun applyEqualizer(enabled: Boolean, preamp: Float, amps: List<Float>) {
        if (released.get()) return
        selectedEqualizer = com.luc4n3x.levyra.desktop.core.model.EqualizerSettings(
            enabled = enabled, preamp = preamp, amps = amps.toList()
        )
        if (!enabled) {
            runCatching { mediaPlayer.audio().setEqualizer(null) }
            return
        }
        runCatching {
            val equalizer = sharedFactory.factory.equalizer().newEqualizer()
            equalizer.setPreamp(preamp)
            val bandCount = equalizer.bandCount()
            for (band in 0 until bandCount) {
                equalizer.setAmp(band, amps.getOrElse(band) { 0f })
            }
            mediaPlayer.audio().setEqualizer(equalizer)
        }
    }

    @Synchronized
    override fun outputDevices(): List<AudioOutputDevice> {
        if (released.get()) return emptyList()
        if (headphoneSpatializationEnabled) return JavaSoundPcmOutput.devices()
        val devices = runCatching {
            sharedFactory.factory.audio().audioOutputs().flatMap { output ->
                output.devices.map { device ->
                    AudioOutputDevice.create(
                        outputName = output.name.orEmpty(),
                        deviceId = device.deviceId.orEmpty(),
                        label = device.longName.orEmpty().ifBlank { output.description.orEmpty() }
                    )
                }
            }
        }.getOrDefault(emptyList())
        return AudioOutputDevice.sanitize(devices)
    }

    @Synchronized
    override fun applyOutputDevice(deviceId: String) {
        if (released.get()) return
        val target = deviceId.trim()
        if (selectedOutputDeviceId == target && appliedOutputDeviceId == target) return
        selectedOutputDeviceId = target
        if (loadedUrl.isBlank()) {
            configureHeadphoneOutput()
            pushOutputDevice()
            return
        }
        restartLoadedMediaForOutputChange()
    }

    @Synchronized
    override fun applyHeadphoneSpatialization(enabled: Boolean) {
        if (released.get() || headphoneSpatializationEnabled == enabled) return
        headphoneSpatializationEnabled = enabled
        if (loadedUrl.isBlank()) {
            configureHeadphoneOutput()
            pushOutputDevice()
        } else {
            restartLoadedMediaForOutputChange()
        }
    }

    @Synchronized
    override fun setSpeed(speed: Float): Boolean {
        if (released.get()) return false
        selectedSpeed = DesktopSettings.normalizeSpeed(speed)
        return runCatching {
            mediaPlayer.controls().setRate(selectedSpeed)
        }.getOrDefault(false)
    }

    @Synchronized
    override fun positionMs(): Long = if (released.get()) 0L else mediaPlayer.status().time().coerceAtLeast(0L)

    @Synchronized
    override fun durationMs(): Long = if (released.get()) 0L else mediaPlayer.status().length().coerceAtLeast(0L)

    @Synchronized
    override fun isPlaying(): Boolean = !released.get() && mediaPlayer.status().isPlaying

    @Synchronized
    override fun close() {
        if (!released.compareAndSet(false, true)) return
        replacementGuard.begin()
        val closingUrl = loadedUrl
        loadedUrl = ""
        closeBridgeSession(closingUrl)
        outputGeneration++
        headphoneOutput?.close()
        headphoneOutput = null
        runCatching { mediaPlayer.release() }
        val closingBridge = synchronized(bridgeLock) {
            streamBridge.also { streamBridge = null }
        }
        runCatching { closingBridge?.close() }
        sharedFactory.release()
    }

    private fun restartLoadedMediaForOutputChange() {
        val url = loadedUrl
        if (url.isBlank() || released.get()) {
            pushOutputDevice()
            return
        }
        val resumeAtMs = positionMs()
        val resumePaused = requestedPaused
        transportGeneration++
        val seeks = seekGeneration
        replacementGuard.begin()
        playbackStarted = false
        headphoneOutput?.flushOutput()
        runCatching { mediaPlayer.controls().stop() }
        configureHeadphoneOutput()
        pushOutputDevice()
        resetTimeThrottle(resumeAtMs)
        val restarted = runCatching {
            if (resumePaused) {
                startPausedSettled(url, resumeAtMs)
            } else {
                mediaPlayer.media().play(url, *mediaOptions(url, resumeAtMs))
            }
        }.getOrDefault(false)
        if (restarted) {
            if (released.get() || loadedUrl != url) return
            if (resumePaused && resumeAtMs > 0 && seeks == seekGeneration) mediaPlayer.controls().setTime(resumeAtMs)
            setVolume(selectedVolume)
            setMuted(selectedMuted)
            mediaPlayer.controls().setRate(selectedSpeed)
        }
        if (!restarted) {
            loadedUrl = ""
            requestedPaused = false
            playbackStarted = false
            closeBridgeSession(url)
            emit(PlayerEvent.Failed("Impossibile riaprire l'uscita audio selezionata"))
        }
    }

    private fun startPausedSettled(url: String, startAtMs: Long): Boolean {
        if (!mediaPlayer.media().startPaused(url, *mediaOptions(url, startAtMs))) return false
        awaitPausedStart()
        return true
    }

    @Suppress("PLATFORM_CLASS_MAPPED_TO_KOTLIN")
    private fun awaitPausedStart() {
        val deadline = System.nanoTime() + START_PAUSED_SETTLE_MS * NANOS_PER_MILLISECOND
        while (requestedPaused && !released.get() && mediaPlayer.status().isPlaying && System.nanoTime() < deadline) {
            (this as Object).wait(5)
        }
    }

    private fun publishTimeChanged(positionMs: Long) {
        val now = System.nanoTime()
        val elapsedMs = if (lastTimePublishNanos == 0L) {
            Long.MAX_VALUE
        } else {
            (now - lastTimePublishNanos) / NANOS_PER_MILLISECOND
        }
        val jumped = lastPublishedTimeMs == Long.MIN_VALUE ||
            abs(positionMs - lastPublishedTimeMs) >= FORCE_TIME_EVENT_DELTA_MS

        if (!jumped && elapsedMs < TIME_EVENT_INTERVAL_MS) return

        lastPublishedTimeMs = positionMs
        lastTimePublishNanos = now
        emit(PlayerEvent.TimeChanged(positionMs))
    }

    private fun pushOutputDevice() {
        if (released.get()) return
        if (headphoneSpatializationEnabled) {
            appliedOutputDeviceId = selectedOutputDeviceId
            return
        }
        val selection = AudioOutputDevice.fromPersistedId(selectedOutputDeviceId)
        runCatching {
            mediaPlayer.audio().setOutputDevice(
                selection.outputName.ifEmpty { null },
                selection.deviceId.ifEmpty { null }
            )
            appliedOutputDeviceId = selectedOutputDeviceId
        }
    }

    private fun resetTimeThrottle(positionMs: Long) {
        lastPublishedTimeMs = positionMs.coerceAtLeast(0L)
        lastTimePublishNanos = 0L
    }

    private fun emit(event: PlayerEvent) {
        eventFlow.tryEmit(event)
    }

    private fun playbackLocation(url: String): String? {
        if (!shouldBridgeYoutubePlayback(url)) {
            val localFile = resolveLocalFile(url)
            if (localFile != null) {
                return localFile.toUri().toASCIIString()
            }
            return youtubePlaybackUrl(url)
        }
        return runCatching {
            bridge().openSession(url).also { activeBridgeUrl = it }
        }.getOrElse {
            emit(PlayerEvent.Failed("BRIDGE_UPSTREAM_FAILED"))
            null
        }
    }

    private fun beginMediaReplacement() {
        val previousUrl = loadedUrl
        val previousBridgeUrl = activeBridgeUrl
        headphoneOutput?.flushOutput()
        if (previousUrl.isNotBlank()) {
            replacementGuard.begin()
            loadedUrl = ""
            requestedPaused = false
            playbackStarted = false
            runCatching { mediaPlayer.controls().stop() }
            runCatching { mediaPlayer.media().reset() }
            closeBridgeSession(previousUrl)
        }
        if (previousBridgeUrl != previousUrl) closeBridgeSession(previousBridgeUrl)
    }

    private fun recoverFailedHeadphoneOutput() {
        if (headphoneSpatializationEnabled && headphoneOutput?.isClosed == true) configureHeadphoneOutput()
    }

    private fun configureHeadphoneOutput() {
        outputGeneration++
        val generation = outputGeneration
        if (headphoneOutput != null) {
            replacementGuard.begin()
            headphoneOutput?.close()
            headphoneOutput = null
            val previousPlayer = mediaPlayer
            mediaPlayer = sharedFactory.factory.mediaPlayers().newMediaPlayer()
            previousPlayer.release()
            bindPlayerEvents()
            val equalizer = selectedEqualizer
            applyEqualizer(equalizer.enabled, equalizer.preamp, equalizer.amps)
            appliedOutputDeviceId = null
        }
        if (headphoneSpatializationEnabled) {
            val deviceId = selectedOutputDeviceId
            val callback = HeadphonePcmCallback(
                openOutput = { openPcmOutput(deviceId) },
                onFailure = {
                    if (!released.get() && outputGeneration == generation && loadedUrl.isNotBlank()) {
                        emit(PlayerEvent.Failed("HEADPHONE_OUTPUT_FAILED"))
                    }
                }
            )
            if (requestedPaused) callback.pauseOutput()
            headphoneOutput = callback
            callback.applyVolume(selectedVolume, selectedMuted)
            mediaPlayer.audio().callback("S16N", HeadphonePcmCallback.SAMPLE_RATE, 2, callback, true)
        }
    }

    private fun shouldIgnoreTerminalEvent(eventPlayer: MediaPlayer): Boolean {
        if (eventPlayer !== mediaPlayer) return true
        if (released.get() || loadedUrl.isBlank()) return true
        if (eventTargetsLoadedMedia(eventPlayer)) return false
        return replacementGuard.shouldSuppressTerminalEvent()
    }

    private fun shouldIgnoreReplacementEvent(eventPlayer: MediaPlayer): Boolean =
        eventPlayer !== mediaPlayer || loadedUrl.isBlank() || replacementGuard.shouldSuppressTerminalEvent() &&
            !eventTargetsLoadedMedia(eventPlayer, allowUnknownMrl = false)

    private fun eventTargetsLoadedMedia(
        eventPlayer: MediaPlayer,
        allowUnknownMrl: Boolean = true
    ): Boolean {
        val expectedUrl = loadedUrl
        if (expectedUrl.isBlank()) return false
        val currentUrl = runCatching { eventPlayer.media().info().mrl().orEmpty() }.getOrDefault("")
        if (currentUrl.isBlank()) return allowUnknownMrl
        if (currentUrl == expectedUrl) return true
        return matchesMediaUrl(currentUrl, expectedUrl)
    }

    private fun bridge(): YoutubeLocalStreamBridge = synchronized(bridgeLock) {
        check(!released.get()) { "Player already closed" }
        streamBridge ?: YoutubeLocalStreamBridge(onStreamFailure = { localUrl, reason ->
            if (!released.get() && loadedUrl == localUrl) {
                loadedUrl = ""
                playbackStarted = false
                emit(PlayerEvent.Failed(reason))
            }
        }).also { streamBridge = it }
    }

    private fun closeBridgeSession(localUrl: String) {
        if (localUrl.isBlank()) return
        synchronized(bridgeLock) {
            streamBridge?.closeSession(localUrl)
            if (activeBridgeUrl == localUrl) activeBridgeUrl = ""
        }
    }

    private class SharedMediaPlayerFactory private constructor(
        val factory: MediaPlayerFactory
    ) {
        private val references = AtomicInteger(1)
        private val factoryReleased = AtomicBoolean(false)

        fun retain(): SharedMediaPlayerFactory? {
            while (true) {
                val current = references.get()
                if (current <= 0) return null
                if (references.compareAndSet(current, current + 1)) return this
            }
        }

        fun release() {
            val remaining = references.decrementAndGet()
            if (remaining == 0 && factoryReleased.compareAndSet(false, true)) {
                runCatching { factory.release() }
            }
        }

        companion object {
            fun create(factory: MediaPlayerFactory): SharedMediaPlayerFactory = SharedMediaPlayerFactory(factory)
        }
    }

    companion object {
        private const val TIME_EVENT_INTERVAL_MS = 200L
        private const val FORCE_TIME_EVENT_DELTA_MS = 1_000L
        private const val NANOS_PER_MILLISECOND = 1_000_000L
        private const val START_PAUSED_SETTLE_MS = 2_000L

        private val FACTORY_ARGUMENTS = arrayOf(
            "--intf=dummy",
            "--no-video",
            "--no-metadata-network-access",
            "--no-sub-autodetect-file",
            "--network-caching=3000",
            "--quiet"
        )

        fun create(preferredDirectory: String = "", bundledDirectory: Path? = null): VlcAudioPlayer =
            createPlayer(preferredDirectory, bundledDirectory, JavaSoundPcmOutput::open)

        internal fun createWithPcmOutput(openPcmOutput: (String) -> PcmOutput): VlcAudioPlayer =
            createPlayer("", null, openPcmOutput)

        private fun createPlayer(
            preferredDirectory: String,
            bundledDirectory: Path?,
            openPcmOutput: (String) -> PcmOutput
        ): VlcAudioPlayer {
            val discovery = VlcNativeLocator.discover(preferredDirectory, bundledDirectory)
            if (!discovery.available) {
                throw AudioPlayerUnavailableException(
                    buildString {
                        append("Runtime VLC non trovato. Installa VLC a 64 bit oppure indica la cartella in Impostazioni.")
                        if (discovery.searchedDirectories.isNotEmpty()) {
                            append(" Percorsi verificati: ")
                            append(discovery.searchedDirectories.joinToString(", "))
                        }
                    }
                )
            }
            val factory = try {
                MediaPlayerFactory(*FACTORY_ARGUMENTS)
            } catch (error: Throwable) {
                throw AudioPlayerUnavailableException(
                    "Impossibile inizializzare libvlc da ${discovery.path}: ${error.message.orEmpty()}",
                    error
                )
            }
            val sharedFactory = SharedMediaPlayerFactory.create(factory)
            return try {
                VlcAudioPlayer(sharedFactory, discovery.path, openPcmOutput)
            } catch (error: Throwable) {
                sharedFactory.release()
                throw AudioPlayerUnavailableException(
                    "Impossibile creare il player libvlc da ${discovery.path}: ${error.message.orEmpty()}",
                    error
                )
            }
        }
    }
}
