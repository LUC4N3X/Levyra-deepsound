package com.luc4n3x.levyra.feature.relay

enum class RelayPlatform(val id: String) {
    Android("android"),
    Windows("windows"),
    Linux("linux"),
    Other("other");

    companion object {
        fun fromId(value: String?): RelayPlatform =
            entries.firstOrNull { it.id.equals(value?.trim(), ignoreCase = true) } ?: Other

        fun current(osName: String = System.getProperty("os.name").orEmpty()): RelayPlatform {
            val vendor = System.getProperty("java.vendor").orEmpty()
            return when {
                vendor.contains("Android", ignoreCase = true) -> Android
                osName.startsWith("Windows", ignoreCase = true) -> Windows
                osName.contains("Linux", ignoreCase = true) -> Linux
                else -> Other
            }
        }
    }
}

enum class RelayRepeat {
    Off,
    All,
    One;

    companion object {
        fun fromOrdinal(value: Int): RelayRepeat = entries.getOrElse(value) { Off }
    }
}

data class RelayTrack(
    val id: String,
    val title: String,
    val artist: String,
    val album: String = "",
    val durationMs: Long = 0L,
    val artworkUrl: String = "",
    val isrc: String = "",
    val explicit: Boolean = false
) {
    val isLocalOnly: Boolean get() = id.startsWith(LOCAL_ID_PREFIX)

    companion object {
        const val LOCAL_ID_PREFIX = "local:"
    }
}

data class RelayPlayerState(
    val revision: Long = 0L,
    val track: RelayTrack? = null,
    val playing: Boolean = false,
    val buffering: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val shuffle: Boolean = false,
    val repeat: RelayRepeat = RelayRepeat.Off,
    val volume: Int = 0,
    val queue: List<RelayTrack> = emptyList(),
    val queueIndex: Int = -1,
    val maxQueue: Int = MAX_QUEUE
) {
    val checksContinuations: Boolean get() = maxQueue > UNDECLARED_MAX_QUEUE

    companion object {
        const val MAX_QUEUE = 500
        const val UNDECLARED_MAX_QUEUE = 300
    }
}

data class RelaySession(
    val tracks: List<RelayTrack>,
    val index: Int,
    val positionMs: Long,
    val playing: Boolean,
    val shuffle: Boolean,
    val repeat: RelayRepeat
) {
    val isEmpty: Boolean get() = tracks.isEmpty()
}

data class RelayAdoptResult(val accepted: Boolean, val skipped: Int = 0)

data class RelayLibraryPage(
    val total: Int,
    val offset: Int,
    val tracks: List<RelayTrack>
) {
    companion object {
        const val MAX_PAGE = 100
        val Empty = RelayLibraryPage(0, 0, emptyList())
    }
}

fun List<RelayTrack>.holdsMostOf(trackIds: Collection<String>): Boolean {
    val queued = mapTo(hashSetOf()) { it.id }
    return trackIds.count { it in queued } * 2 > trackIds.size
}

fun List<RelayTrack>.fittingIn(queue: List<RelayTrack>, maxQueue: Int = RelayPlayerState.MAX_QUEUE): List<RelayTrack> {
    val queued = queue.mapTo(hashSetOf()) { it.id }
    return filter { queued.add(it.id) }.take((maxQueue - queue.size).coerceAtLeast(0))
}

sealed interface RelayCommand {
    data object ClearQueue : RelayCommand
    data object Play : RelayCommand
    data object Pause : RelayCommand
    data object Next : RelayCommand
    data object Previous : RelayCommand
    data class Seek(val positionMs: Long) : RelayCommand
    data class Volume(val percent: Int) : RelayCommand
    data class Shuffle(val enabled: Boolean) : RelayCommand
    data class Repeat(val mode: RelayRepeat) : RelayCommand
    data class Jump(val index: Int) : RelayCommand
    data class Remove(val index: Int) : RelayCommand
    data class PlayTracks(val tracks: List<RelayTrack>, val index: Int) : RelayCommand
    data class Enqueue(val tracks: List<RelayTrack>, val next: Boolean, val continues: List<String> = emptyList(), val mix: Boolean = false) : RelayCommand {
        fun tracksFor(queue: List<RelayTrack>): List<RelayTrack> = when {
            continues.isEmpty() -> tracks
            queue.holdsMostOf(continues) -> tracks.fittingIn(queue)
            else -> emptyList()
        }
    }
    data class PlayLibrary(val trackIds: List<String>, val index: Int) : RelayCommand
}

interface RelayPlaybackPort {
    fun state(): RelayPlayerState

    suspend fun execute(command: RelayCommand)

    suspend fun adopt(session: RelaySession): RelayAdoptResult

    suspend fun release(maxQueue: Int): RelaySession?

    suspend fun resume()

    suspend fun library(query: String, offset: Int, limit: Int): RelayLibraryPage = RelayLibraryPage.Empty

    suspend fun artwork(trackId: String): ByteArray? = null
}

data class RelayEndpoint(
    val deviceId: String,
    val name: String,
    val platform: RelayPlatform,
    val host: String,
    val port: Int
)

data class RelayAdvert(
    val deviceId: String,
    val name: String,
    val platform: RelayPlatform,
    val port: Int
)

object RelayTransferPolicy {
    fun adoptable(
        session: RelaySession,
        resolveLocal: (RelayTrack) -> RelayTrack?
    ): Pair<RelaySession, Int> {
        if (session.isEmpty) return session to 0
        val kept = ArrayList<RelayTrack>(session.tracks.size)
        var currentIndex = -1
        var keptBeforeCurrent = 0
        session.tracks.forEachIndexed { index, track ->
            val resolved = if (track.isLocalOnly) resolveLocal(track) else track
            if (index == session.index) keptBeforeCurrent = kept.size
            if (resolved != null) {
                if (index == session.index) currentIndex = kept.size
                kept += resolved
            }
        }
        val skipped = session.tracks.size - kept.size
        if (kept.isEmpty()) return session.copy(tracks = emptyList(), index = -1) to skipped
        val index = when {
            currentIndex >= 0 -> currentIndex
            keptBeforeCurrent < kept.size -> keptBeforeCurrent
            else -> 0
        }
        val position = if (currentIndex >= 0) session.positionMs.coerceAtLeast(0L) else 0L
        return session.copy(tracks = kept, index = index, positionMs = position) to skipped
    }

    fun matchKey(title: String, artist: String): String =
        normalize(title) + "\u0000" + normalize(artist)

    private fun normalize(value: String): String = buildString(value.length) {
        value.lowercase().forEach { character -> if (character.isLetterOrDigit()) append(character) }
    }
}
