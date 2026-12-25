package com.luc4n3x.levyra.desktop.app

import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.request.ImageRequest
import coil3.toBitmap
import com.luc4n3x.levyra.desktop.app.MacRuntime.classNamed
import com.luc4n3x.levyra.desktop.app.MacRuntime.number
import com.luc4n3x.levyra.desktop.app.MacRuntime.send
import com.luc4n3x.levyra.desktop.app.MacRuntime.text
import com.luc4n3x.levyra.desktop.app.state.PlaybackController
import com.luc4n3x.levyra.desktop.app.state.PlaybackUiState
import com.sun.jna.Callback
import com.sun.jna.Memory
import com.sun.jna.NativeLibrary
import com.sun.jna.Pointer
import com.sun.jna.Structure
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.swing.Swing
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.Image

internal class MacNowPlaying(
    private val controller: PlaybackController,
    private val playback: StateFlow<PlaybackUiState>
) : AutoCloseable {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val commands = mapOf(
        "togglePlayPauseCommand" to command { controller.togglePlayPause() },
        "playCommand" to command { controller.play() },
        "pauseCommand" to command { controller.pause() },
        "stopCommand" to command { controller.stopFromSystem() },
        "nextTrackCommand" to command { controller.next(automatic = false) },
        "previousTrackCommand" to command { controller.previous() },
        "changePlaybackPositionCommand" to command({ event ->
            (MacRuntime.sendForDouble(event, "positionTime") * MILLIS_PER_SECOND).toLong()
        }) { positionMs -> controller.seekTo(positionMs) }
    )

    fun start() {
        MacRuntime.onMainThread {
            commands.forEach { (name, handler) ->
                val command = send(commandCenter(), name)
                send(command, "addTargetWithHandler:", handler)
                send(command, "setEnabled:", 1.toByte())
            }
        }
        scope.launch {
            playback.map { it.current?.artworkUrl.orEmpty() }.distinctUntilChanged().collectLatest { url ->
                val png = url.takeIf(String::isNotBlank)?.let { loadArtwork(it) }
                MacRuntime.onMainThread { if (scope.isActive) MacArtwork.show(url, png) }
                publish(playback.value)
            }
        }
        scope.launch {
            merge(
                controller.seekEvents.map { },
                playback.map { it.copy(positionMs = it.positionMs / POSITION_REFRESH_MS, sleepRemainingMs = 0L) }.distinctUntilChanged().map { }
            ).collect { publish(playback.value) }
        }
    }

    override fun close() {
        scope.cancel()
        MacRuntime.onMainThread {
            commands.keys.forEach { name -> send(send(commandCenter(), name), "removeTarget:", null) }
            send(infoCenter(), "setNowPlayingInfo:", null)
            send(infoCenter(), "setPlaybackState:", STOPPED)
            MacArtwork.show("", null)
        }
    }

    private fun publish(state: PlaybackUiState) = MacRuntime.onMainThread {
        if (!scope.isActive) return@onMainThread
        val track = state.current
        if (track == null) {
            send(infoCenter(), "setNowPlayingInfo:", null)
            send(infoCenter(), "setPlaybackState:", STOPPED)
            return@onMainThread
        }
        val info = send(classNamed("NSMutableDictionary"), "dictionary")
        mapOf(
            "MPMediaItemPropertyTitle" to text(track.title),
            "MPMediaItemPropertyArtist" to text(track.artist),
            "MPMediaItemPropertyAlbumTitle" to text(track.album),
            "MPMediaItemPropertyPlaybackDuration" to number(state.durationMs / MILLIS_PER_SECOND),
            "MPNowPlayingInfoPropertyElapsedPlaybackTime" to number(state.positionMs / MILLIS_PER_SECOND),
            "MPNowPlayingInfoPropertyPlaybackRate" to number(if (state.isPlaying) state.speed.toDouble() else 0.0),
            "MPMediaItemPropertyArtwork" to MacArtwork.forUrl(track.artworkUrl)
        ).forEach { (key, value) ->
            if (value != null) send(info, "setObject:forKey:", value, mediaPlayer.getGlobalVariableAddress(key).getPointer(0L))
        }
        send(infoCenter(), "setNowPlayingInfo:", info)
        send(infoCenter(), "setPlaybackState:", if (state.playbackRequested) PLAYING else PAUSED)
    }

    private fun command(argument: (Pointer?) -> Long = { 0L }, action: (Long) -> Unit): Memory = MacRuntime.block(object : CommandHandler {
        override fun invoke(block: Pointer?, event: Pointer?): Long {
            val value = argument(event)
            scope.launch(Dispatchers.Swing) { action(value) }
            return SUCCESS
        }
    })

    private suspend fun loadArtwork(url: String): ByteArray? {
        val request = ImageRequest.Builder(PlatformContext.INSTANCE).data(url).size(ARTWORK_PIXELS).build()
        val bitmap = SingletonImageLoader.get(PlatformContext.INSTANCE).execute(request).image?.toBitmap() ?: return null
        return Image.makeFromBitmap(bitmap).encodeToData(EncodedImageFormat.PNG)?.bytes
    }

    private interface CommandHandler : Callback {
        fun invoke(block: Pointer?, event: Pointer?): Long
    }

    private companion object {
        const val MILLIS_PER_SECOND = 1_000.0
        const val ARTWORK_PIXELS = 600
        const val POSITION_REFRESH_MS = 5_000L
        const val SUCCESS = 0L
        const val PLAYING = 1L
        const val PAUSED = 2L
        const val STOPPED = 3L
        val mediaPlayer: NativeLibrary by lazy {
            NativeLibrary.getInstance("/System/Library/Frameworks/MediaPlayer.framework/MediaPlayer")
        }

        fun commandCenter(): Pointer? {
            mediaPlayer
            return send(classNamed("MPRemoteCommandCenter"), "sharedCommandCenter")
        }

        fun infoCenter(): Pointer? {
            mediaPlayer
            return send(classNamed("MPNowPlayingInfoCenter"), "defaultCenter")
        }
    }
}

private object MacArtwork {
    @Volatile
    private var image: Pointer? = null
    private var previous: Pointer? = null
    private val provideImage = MacRuntime.block(object : ImageProvider {
        override fun invoke(block: Pointer?): Pointer? = image
    })
    private var current: Pointer? = null
    private var currentUrl = ""

    fun forUrl(url: String): Pointer? = current.takeIf { url == currentUrl }

    fun show(url: String, png: ByteArray?) {
        currentUrl = url
        send(previous, "release")
        previous = image
        send(current, "release")
        image = png?.let { bytes ->
            val data = send(classNamed("NSData"), "dataWithBytes:length:", bytes, bytes.size.toLong())
            send(send(classNamed("NSImage"), "alloc"), "initWithData:", data)
        }
        current = image?.let {
            send(send(classNamed("MPMediaItemArtwork"), "alloc"), "initWithBoundsSize:requestHandler:", BOUNDS, provideImage)
        }
    }

    private val BOUNDS = Size.ByValue()

    private interface ImageProvider : Callback {
        fun invoke(block: Pointer?): Pointer?
    }
}

@Structure.FieldOrder("width", "height")
internal open class Size : Structure() {
    @JvmField var width: Double = 600.0
    @JvmField var height: Double = 600.0

    class ByValue : Size(), Structure.ByValue
}
