package com.luc4n3x.levyra.feature.relay

import java.net.URI
import java.util.Base64
import java.util.Locale
import org.json.JSONArray
import org.json.JSONObject

sealed interface RelayMessage {
    data class Hello(
        val version: Int,
        val ephemeralKey: ByteArray,
        val nonce: ByteArray,
        val identityKey: ByteArray,
        val name: String,
        val platform: RelayPlatform,
        val signature: ByteArray = ByteArray(0)
    ) : RelayMessage

    data class Auth(val signature: ByteArray) : RelayMessage
    data class Welcome(val trusted: Boolean) : RelayMessage
    data class Paired(val approved: Boolean) : RelayMessage
    data class State(val state: RelayPlayerState, val includesQueue: Boolean) : RelayMessage
    data class Command(val command: RelayCommand) : RelayMessage
    data class LibraryRequest(val requestId: Long, val query: String, val offset: Int, val limit: Int) : RelayMessage
    data class LibraryResponse(val requestId: Long, val page: RelayLibraryPage) : RelayMessage
    data class ArtworkRequest(val requestId: Long, val trackId: String) : RelayMessage
    data class ArtworkResponse(val requestId: Long, val data: ByteArray?) : RelayMessage
    data class Adopt(val requestId: Long, val session: RelaySession) : RelayMessage
    data class AdoptResponse(val requestId: Long, val result: RelayAdoptResult) : RelayMessage
    data class Release(val requestId: Long, val maxQueue: Int = RelayPlayerState.MAX_QUEUE) : RelayMessage
    data class ReleaseResponse(val requestId: Long, val session: RelaySession?) : RelayMessage
    data object Ping : RelayMessage
    data object Pong : RelayMessage
    data class Bye(val reason: String) : RelayMessage
}

object RelayProtocol {
    const val VERSION = 1
    const val MAX_FRAME_BYTES = 1024 * 1024
    const val MAX_ARTWORK_BYTES = 512 * 1024
    const val MAX_NAME_LENGTH = 48
    private const val MAX_TEXT_LENGTH = 300
    private const val COMPACT_TEXT_LENGTH = 80
    private const val MAX_ID_LENGTH = 160
    private const val MAX_URL_LENGTH = 2048
    private const val MAX_QUERY_LENGTH = 120
    private const val MAX_BINARY_FIELD = 512
    private val artworkHosts = setOf(
        "i.ytimg.com", "lh3.googleusercontent.com", "yt3.googleusercontent.com", "yt3.ggpht.com", "yt4.ggpht.com",
        "c.saavncdn.com", "i.scdn.co", "p.scdn.co", "is1-ssl.mzstatic.com", "is4-ssl.mzstatic.com",
        "resources.tidal.com", "static.qobuz.com"
    )

    fun encode(message: RelayMessage): ByteArray {
        val root = toJson(message)
        val frame = root.toString().toByteArray(Charsets.UTF_8)
        if (frame.size <= MAX_FRAME_BYTES) return frame
        compactTracks(root)
        return root.toString().toByteArray(Charsets.UTF_8)
    }

    private fun compactTracks(root: JSONObject) {
        val tracks = (root.optJSONObject("session") ?: root).let { it.optJSONArray("queue") ?: it.optJSONArray("tracks") } ?: return
        for (index in 0 until tracks.length()) {
            val track = tracks.getJSONObject(index)
            track.remove("art")
            track.remove("album")
            val length = if (track.getString("id").startsWith(RelayTrack.LOCAL_ID_PREFIX)) MAX_TEXT_LENGTH else COMPACT_TEXT_LENGTH
            for (field in listOf("title", "artist")) track.put(field, track.getString(field).take(length))
        }
    }

    fun decode(bytes: ByteArray): RelayMessage? {
        if (bytes.isEmpty() || bytes.size > MAX_FRAME_BYTES) return null
        val root = runCatching { JSONObject(String(bytes, Charsets.UTF_8)) }.getOrNull() ?: return null
        return runCatching { fromJson(root) }.getOrNull()
    }

    fun sanitizeName(value: String): String =
        value.filterNot { it.isISOControl() }.trim().take(MAX_NAME_LENGTH)

    private fun toJson(message: RelayMessage): JSONObject = when (message) {
        is RelayMessage.Hello -> typed("hello").apply {
            put("v", message.version)
            put("eph", message.ephemeralKey.b64())
            put("nonce", message.nonce.b64())
            put("id", message.identityKey.b64())
            put("name", sanitizeName(message.name))
            put("platform", message.platform.id)
            if (message.signature.isNotEmpty()) put("sig", message.signature.b64())
        }
        is RelayMessage.Auth -> typed("auth").put("sig", message.signature.b64())
        is RelayMessage.Welcome -> typed("welcome").put("trusted", message.trusted)
        is RelayMessage.Paired -> typed("paired").put("approved", message.approved)
        is RelayMessage.State -> typed("state").apply {
            val state = message.state
            put("rev", state.revision)
            state.track?.let { put("track", trackJson(it)) }
            put("playing", state.playing)
            put("buffering", state.buffering)
            put("pos", state.positionMs)
            put("dur", state.durationMs)
            put("shuffle", state.shuffle)
            put("repeat", state.repeat.ordinal)
            put("vol", state.volume)
            put("index", state.queueIndex)
            put("max", state.maxQueue)
            if (message.includesQueue) put("queue", tracksJson(state.queue.take(RelayPlayerState.MAX_QUEUE)))
        }
        is RelayMessage.Command -> typed("cmd").apply { commandJson(this, message.command) }
        is RelayMessage.LibraryRequest -> typed("lib").apply {
            put("req", message.requestId)
            put("q", message.query.take(MAX_QUERY_LENGTH))
            put("off", message.offset)
            put("lim", message.limit)
        }
        is RelayMessage.LibraryResponse -> typed("libres").apply {
            put("req", message.requestId)
            put("total", message.page.total)
            put("off", message.page.offset)
            put("tracks", tracksJson(message.page.tracks.take(RelayLibraryPage.MAX_PAGE)))
        }
        is RelayMessage.ArtworkRequest -> typed("art").put("req", message.requestId).put("id", message.trackId)
        is RelayMessage.ArtworkResponse -> typed("artres").apply {
            put("req", message.requestId)
            message.data?.takeIf { it.size <= MAX_ARTWORK_BYTES }?.let { put("data", it.b64()) }
        }
        is RelayMessage.Adopt -> typed("adopt").put("req", message.requestId).put("session", sessionJson(message.session))
        is RelayMessage.AdoptResponse -> typed("adoptres").apply {
            put("req", message.requestId)
            put("ok", message.result.accepted)
            put("skipped", message.result.skipped)
        }
        is RelayMessage.Release -> typed("release").put("req", message.requestId).put("max", message.maxQueue)
        is RelayMessage.ReleaseResponse -> typed("releaseres").apply {
            put("req", message.requestId)
            message.session?.let { put("session", sessionJson(it)) }
        }
        RelayMessage.Ping -> typed("ping")
        RelayMessage.Pong -> typed("pong")
        is RelayMessage.Bye -> typed("bye").put("reason", message.reason.take(MAX_TEXT_LENGTH))
    }

    private fun fromJson(root: JSONObject): RelayMessage? = when (root.optString("t")) {
        "hello" -> RelayMessage.Hello(
            version = root.optInt("v", -1),
            ephemeralKey = root.binary("eph") ?: return null,
            nonce = root.binary("nonce")?.takeIf { it.size == RelayCrypto.NONCE_SIZE } ?: return null,
            identityKey = root.binary("id") ?: return null,
            name = sanitizeName(root.optString("name")),
            platform = RelayPlatform.fromId(root.optString("platform")),
            signature = root.binary("sig") ?: ByteArray(0)
        )
        "auth" -> RelayMessage.Auth(root.binary("sig") ?: return null)
        "welcome" -> RelayMessage.Welcome(root.optBoolean("trusted"))
        "paired" -> RelayMessage.Paired(root.optBoolean("approved"))
        "state" -> {
            val queue = root.optJSONArray("queue")
            RelayMessage.State(
                state = RelayPlayerState(
                    revision = root.optLong("rev"),
                    track = root.optJSONObject("track")?.let(::parseTrack),
                    playing = root.optBoolean("playing"),
                    buffering = root.optBoolean("buffering"),
                    positionMs = root.optLong("pos").coerceAtLeast(0L),
                    durationMs = root.optLong("dur").coerceAtLeast(0L),
                    shuffle = root.optBoolean("shuffle"),
                    repeat = RelayRepeat.fromOrdinal(root.optInt("repeat")),
                    volume = root.optInt("vol").coerceIn(0, 100),
                    queue = queue?.let { parseTracks(it, RelayPlayerState.MAX_QUEUE) }.orEmpty(),
                    queueIndex = root.optInt("index", -1),
                    maxQueue = root.maxQueue()
                ),
                includesQueue = queue != null
            )
        }
        "cmd" -> parseCommand(root)?.let(RelayMessage::Command)
        "lib" -> RelayMessage.LibraryRequest(
            requestId = root.optLong("req"),
            query = root.optString("q").take(MAX_QUERY_LENGTH),
            offset = root.optInt("off").coerceAtLeast(0),
            limit = root.optInt("lim").coerceIn(1, RelayLibraryPage.MAX_PAGE)
        )
        "libres" -> RelayMessage.LibraryResponse(
            requestId = root.optLong("req"),
            page = RelayLibraryPage(
                total = root.optInt("total").coerceAtLeast(0),
                offset = root.optInt("off").coerceAtLeast(0),
                tracks = root.optJSONArray("tracks")?.let { parseTracks(it, RelayLibraryPage.MAX_PAGE) }.orEmpty()
            )
        )
        "art" -> RelayMessage.ArtworkRequest(root.optLong("req"), root.text("id", MAX_ID_LENGTH))
        "artres" -> RelayMessage.ArtworkResponse(
            requestId = root.optLong("req"),
            data = root.optString("data").takeIf { it.isNotEmpty() }?.let { encoded ->
                runCatching { Base64.getDecoder().decode(encoded) }.getOrNull()?.takeIf { it.size <= MAX_ARTWORK_BYTES }
            }
        )
        "adopt" -> RelayMessage.Adopt(root.optLong("req"), parseSession(root.optJSONObject("session")) ?: return null)
        "adoptres" -> RelayMessage.AdoptResponse(
            root.optLong("req"),
            RelayAdoptResult(root.optBoolean("ok"), root.optInt("skipped").coerceAtLeast(0))
        )
        "release" -> RelayMessage.Release(root.optLong("req"), root.maxQueue())
        "releaseres" -> RelayMessage.ReleaseResponse(root.optLong("req"), parseSession(root.optJSONObject("session")))
        "ping" -> RelayMessage.Ping
        "pong" -> RelayMessage.Pong
        "bye" -> RelayMessage.Bye(root.text("reason", MAX_TEXT_LENGTH))
        else -> null
    }

    private fun commandJson(target: JSONObject, command: RelayCommand) {
        when (command) {
            RelayCommand.Play -> target.put("op", "play")
            RelayCommand.Pause -> target.put("op", "pause")
            RelayCommand.Next -> target.put("op", "next")
            RelayCommand.Previous -> target.put("op", "prev")
            RelayCommand.ClearQueue -> target.put("op", "clearQueue")
            is RelayCommand.Seek -> target.put("op", "seek").put("ms", command.positionMs)
            is RelayCommand.Volume -> target.put("op", "vol").put("value", command.percent)
            is RelayCommand.Shuffle -> target.put("op", "shuffle").put("on", command.enabled)
            is RelayCommand.Repeat -> target.put("op", "repeat").put("mode", command.mode.ordinal)
            is RelayCommand.Jump -> target.put("op", "jump").put("index", command.index)
            is RelayCommand.Remove -> target.put("op", "remove").put("index", command.index)
            is RelayCommand.PlayTracks -> target.put("op", "playTracks")
                .put("tracks", tracksJson(command.tracks.take(RelayPlayerState.MAX_QUEUE)))
                .put("index", command.index)
            is RelayCommand.Enqueue -> target.put("op", "enqueue")
                .put("tracks", tracksJson(command.tracks.take(RelayPlayerState.MAX_QUEUE)))
                .put("next", command.next)
                .put("continues", JSONArray(command.continues.take(RelayPlayerState.MAX_QUEUE)))
                .put("mix", command.mix)
            is RelayCommand.PlayLibrary -> target.put("op", "playLibrary")
                .put("ids", JSONArray(command.trackIds.take(RelayPlayerState.MAX_QUEUE)))
                .put("index", command.index)
        }
    }

    private fun parseCommand(root: JSONObject): RelayCommand? = when (root.optString("op")) {
        "play" -> RelayCommand.Play
        "pause" -> RelayCommand.Pause
        "next" -> RelayCommand.Next
        "prev" -> RelayCommand.Previous
        "clearQueue" -> RelayCommand.ClearQueue
        "seek" -> RelayCommand.Seek(root.optLong("ms").coerceAtLeast(0L))
        "vol" -> RelayCommand.Volume(root.optInt("value").coerceIn(0, 100))
        "shuffle" -> RelayCommand.Shuffle(root.optBoolean("on"))
        "repeat" -> RelayCommand.Repeat(RelayRepeat.fromOrdinal(root.optInt("mode")))
        "jump" -> RelayCommand.Jump(root.optInt("index", -1).takeIf { it >= 0 } ?: return null)
        "remove" -> RelayCommand.Remove(root.optInt("index", -1).takeIf { it >= 0 } ?: return null)
        "playTracks" -> {
            val tracks = root.optJSONArray("tracks")?.let { parseTracks(it, RelayPlayerState.MAX_QUEUE) }.orEmpty()
            if (tracks.isEmpty()) null else RelayCommand.PlayTracks(tracks, root.optInt("index").coerceIn(0, tracks.lastIndex))
        }
        "enqueue" -> {
            val tracks = root.optJSONArray("tracks")?.let { parseTracks(it, RelayPlayerState.MAX_QUEUE) }.orEmpty()
            if (tracks.isEmpty()) null else RelayCommand.Enqueue(tracks, root.optBoolean("next"), trackIds(root.optJSONArray("continues")), root.optBoolean("mix"))
        }
        "playLibrary" -> {
            val ids = trackIds(root.optJSONArray("ids"))
            if (ids.isEmpty()) null else RelayCommand.PlayLibrary(ids, root.optInt("index").coerceIn(0, ids.lastIndex))
        }
        else -> null
    }

    private fun trackIds(array: JSONArray?): List<String> =
        (0 until minOf(array?.length() ?: 0, RelayPlayerState.MAX_QUEUE))
            .mapNotNull { array?.optString(it)?.take(MAX_ID_LENGTH)?.takeIf(String::isNotBlank) }

    private fun sessionJson(session: RelaySession): JSONObject = JSONObject().apply {
        put("tracks", tracksJson(session.tracks.take(RelayPlayerState.MAX_QUEUE)))
        put("index", session.index)
        put("pos", session.positionMs)
        put("playing", session.playing)
        put("shuffle", session.shuffle)
        put("repeat", session.repeat.ordinal)
    }

    private fun parseSession(root: JSONObject?): RelaySession? {
        root ?: return null
        val tracks = root.optJSONArray("tracks")?.let { parseTracks(it, RelayPlayerState.MAX_QUEUE) }.orEmpty()
        if (tracks.isEmpty()) return null
        return RelaySession(
            tracks = tracks,
            index = root.optInt("index").coerceIn(0, tracks.lastIndex),
            positionMs = root.optLong("pos").coerceAtLeast(0L),
            playing = root.optBoolean("playing"),
            shuffle = root.optBoolean("shuffle"),
            repeat = RelayRepeat.fromOrdinal(root.optInt("repeat"))
        )
    }

    private fun tracksJson(tracks: List<RelayTrack>): JSONArray = JSONArray().apply { tracks.forEach { put(trackJson(it)) } }

    private fun trackJson(track: RelayTrack): JSONObject = JSONObject().apply {
        put("id", track.id)
        put("title", track.title)
        put("artist", track.artist)
        if (track.album.isNotEmpty()) put("album", track.album)
        put("dur", track.durationMs)
        if (track.artworkUrl.isNotEmpty()) put("art", track.artworkUrl)
        if (track.isrc.isNotEmpty()) put("isrc", track.isrc)
        if (track.explicit) put("explicit", true)
    }

    private fun parseTracks(array: JSONArray, limit: Int): List<RelayTrack> =
        (0 until minOf(array.length(), limit)).mapNotNull { array.optJSONObject(it)?.let(::parseTrack) }

    private fun parseTrack(json: JSONObject): RelayTrack? {
        val id = json.text("id", MAX_ID_LENGTH)
        val title = json.text("title", MAX_TEXT_LENGTH)
        if (id.isBlank() || title.isBlank()) return null
        return RelayTrack(
            id = id,
            title = title,
            artist = json.text("artist", MAX_TEXT_LENGTH),
            album = json.text("album", MAX_TEXT_LENGTH),
            durationMs = json.optLong("dur").coerceAtLeast(0L),
            artworkUrl = json.text("art", MAX_URL_LENGTH).takeIf(::isSafeArtworkUrl).orEmpty(),
            isrc = json.text("isrc", 32),
            explicit = json.optBoolean("explicit")
        )
    }

    fun isSafeArtworkUrl(value: String): Boolean {
        if (value.isBlank() || value.length > MAX_URL_LENGTH) return false
        val uri = runCatching { URI(value) }.getOrNull() ?: return false
        return uri.scheme == "https" && uri.host?.lowercase(Locale.ROOT) in artworkHosts &&
            uri.port == -1 && uri.rawUserInfo == null && uri.rawQuery == null && uri.rawFragment == null
    }

    private fun typed(type: String): JSONObject = JSONObject().put("t", type)

    private fun JSONObject.maxQueue(): Int =
        optInt("max", RelayPlayerState.UNDECLARED_MAX_QUEUE).coerceIn(1, RelayPlayerState.MAX_QUEUE)

    private fun JSONObject.text(name: String, max: Int): String =
        optString(name).filterNot { it.isISOControl() }.trim().take(max)

    private fun JSONObject.binary(name: String): ByteArray? {
        val raw = optString(name)
        if (raw.isEmpty() || raw.length > MAX_BINARY_FIELD) return null
        return runCatching { Base64.getDecoder().decode(raw) }.getOrNull()
    }

    private fun ByteArray.b64(): String = Base64.getEncoder().encodeToString(this)
}
