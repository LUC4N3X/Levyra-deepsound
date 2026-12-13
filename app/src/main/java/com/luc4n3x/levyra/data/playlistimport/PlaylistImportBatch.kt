package com.luc4n3x.levyra.data.playlistimport

import com.luc4n3x.levyra.domain.Track
import com.luc4n3x.levyra.nexus.playlistimport.*
import com.luc4n3x.levyra.nexus.spotify.SpotifyDataExport
import java.io.InputStream
import com.luc4n3x.levyra.domain.PlaylistImportFailureKind
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class LibrarySelection(val playlist: ParsedPlaylist, val liked: Boolean, val key: String) {
    val name get() = playlist.descriptor.title

    fun destination(favorites: Boolean) = playlistImportInputHash(key + (liked && favorites))
}

data class LibraryImportState(
    val query: String = "",
    val selected: Set<String> = emptySet(),
    val choices: List<LibrarySelection> = emptyList(),
    val busy: Boolean = false,
    val current: String = "",
    val done: Int = 0,
    val total: Int = 0,
    val imported: Int = 0,
    val missing: List<String> = emptyList(),
    val errors: Int = 0,
    val skipped: Int = 0,
    val paused: Boolean = false,
    val failure: PlaylistImportFailureKind? = null
)

class PlaylistImportBatch(
    private val scope: CoroutineScope,
    private val catalog: PlaylistCandidateProvider,
    private val store: PlaylistImportSessionStore,
    private val save: suspend (id: String, name: String, favorites: Boolean, tracks: List<Track>) -> Int
) {
    private val mutable = MutableStateFlow(LibraryImportState())
    val state = mutable.asStateFlow()
    private var job: Job? = null
    private val completed = mutableSetOf<String>()
    private var retryAction: (() -> Unit)? = null

    fun filter(query: String) = mutable.update { it.copy(query = query) }

    fun select(keys: Set<String>) = mutable.update { it.copy(selected = keys) }

    fun retry() {
        if (!mutable.value.busy) retryAction?.invoke()
    }

    fun load(open: () -> InputStream) {
        if (mutable.value.busy) return
        completed.clear()
        retryAction = null
        mutable.value = LibraryImportState(busy = true)
        run {
            val context = currentCoroutineContext()
            try {
                store.pruneBatchSessions()
            } catch (error: java.io.IOException) {
                mutable.update { it.copy(failure = PlaylistImportFailureKind.STORAGE) }
                return@run
            }
            val data = open().use { SpotifyDataExport.read(it) { context.ensureActive() } }
            val choices = (listOfNotNull(data.liked) + data.playlists).map { playlist ->
                context.ensureActive()
                val liked = playlist === data.liked
                val key = playlistImportInputHash(buildString {
                    append(if (liked) "liked" else "playlist")
                    val source = playlist.descriptor.sourceId.takeUnless { it.startsWith("export-") } ?: playlist.descriptor.title
                    append(source.length).append(':').append(source)
                    for (track in playlist.tracks) {
                        val identity = PlaylistMatchEngine.sourceKey(track)
                        append(identity.length).append(':').append(identity)
                    }
                })
                LibrarySelection(playlist, liked, key)
            }.distinctBy { it.key }
            mutable.value = LibraryImportState(choices = choices, busy = true)
        }
    }

    fun start(keys: Set<String>, favorites: Boolean, likedName: String) {
        val previous = mutable.value
        if (previous.busy) return
        val selected = previous.choices.filter { it.key in keys && it.destination(favorites) !in completed }
        if (selected.isEmpty()) return
        retryAction = { start(keys, favorites, likedName) }
        mutable.value = LibraryImportState(choices = previous.choices, busy = true, total = selected.sumOf { it.playlist.tracks.size })
        run {
            catalog.refreshLocal()
            for (choice in selected) {
                currentCoroutineContext().ensureActive()
                importChoice(choice, choice.liked && favorites, if (choice.liked) likedName else choice.name)
            }
        }
    }

    fun cancel() = job?.cancel()

    fun clear() {
        if (!mutable.value.busy) {
            completed.clear()
            retryAction = null
            mutable.value = LibraryImportState()
        }
    }

    private fun run(action: suspend () -> Unit) {
        job = scope.launch(Dispatchers.IO) {
            try {
                action()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: PlaylistParseException) {
                val kind = when (error.failure) {
                    PlaylistParseFailure.TOO_LARGE -> PlaylistImportFailureKind.TOO_LARGE
                    PlaylistParseFailure.NO_TRACKS -> PlaylistImportFailureKind.NO_USABLE_TRACKS
                    else -> PlaylistImportFailureKind.FILE_MALFORMED
                }
                mutable.update { it.copy(failure = kind) }
            } catch (error: Exception) {
                mutable.update { it.copy(failure = if (it.total > 0) PlaylistImportFailureKind.STORAGE else PlaylistImportFailureKind.FILE_MALFORMED) }
            }
            if (mutable.value.let { it.total > 0 && it.missing.isEmpty() && it.failure == null }) {
                mutable.update { it.copy(choices = emptyList()) }
                retryAction = null
                completed.clear()
            }
        }.also { task ->
            task.invokeOnCompletion { cause ->
                mutable.update { it.copy(busy = false, paused = cause is CancellationException && it.total > 0) }
            }
        }
    }

    private suspend fun importChoice(choice: LibrarySelection, favorites: Boolean, name: String) {
        val playlist = choice.playlist
        val id = choice.destination(favorites)
        val start = mutable.value.done
        mutable.update { it.copy(current = name) }
        val saved = store.load(id)?.takeIf { it.inputHash == id && it.entries.size == playlist.tracks.size }
        val now = System.currentTimeMillis()
        val entries = playlist.tracks.mapIndexed { i, track ->
            saved?.entries?.get(i)?.takeIf { it.status == ImportEntryStatus.MATCHED && it.selected?.candidate?.id in saved.tracks } ?: ImportEntry(track)
        }.toMutableList()
        val tracks = saved?.tracks?.toMutableMap() ?: hashMapOf()
        val session = PlaylistImportSession(id, saved?.createdAt ?: now, now, id, name, playlist.descriptor,
            playlist.completeness, PlaylistImportPhase.MATCHING, ResolutionPreference.SMART, name, emptyList(), emptyMap())
        suspend fun checkpoint(snapshot: List<ImportEntry> = entries) {
            store.save(session.copy(updatedAt = System.currentTimeMillis(), entries = snapshot.toList(),
                tracks = synchronized(tracks) { tracks.toMap() }))
            store.pruneBatchSessions()
        }
        val pending = entries.indices.filter { !entries[it].resolved }.groupBy { PlaylistMatchEngine.sourceKey(entries[it].identity) }
        var done = entries.size - pending.values.sumOf { it.size }
        val resolver = PlaylistImportResolver(catalog, tracks, Dispatchers.IO, 4) { _, _ ->
            mutable.update { it.copy(errors = it.errors + 1) }
        }
        val groups = pending.values.associateBy { it.first() }
        var lastSaved = done
        try {
            resolver.resolve(entries, groups.keys.toList(), false, session.preference) { index, result ->
                val group = groups.getValue(index)
                val compact = result.copy(alternatives = emptyList())
                group.forEach { entries[it] = compact.copy(identity = entries[it].identity) }
                done += group.size
                mutable.update { it.copy(done = start + done) }
                if (done - lastSaved >= 500) {
                    checkpoint()
                    lastSaved = done
                }
            }
        } catch (cancelled: CancellationException) {
            withContext(NonCancellable) { checkpoint() }
            throw cancelled
        }
        val reviewed = PlaylistImportHealer.heal(entries).entries
        val accepted = PlaylistImportReview.commitSelection(reviewed).distinctBy { it.id }.map { tracks.getValue(it.id) }
        val missing = reviewed.filter { it.status != ImportEntryStatus.MATCHED }.map { name + " · " + it.identity.label }
        currentCoroutineContext().ensureActive()
        if (missing.isNotEmpty()) checkpoint(reviewed)
        currentCoroutineContext().ensureActive()
        val added = withContext(NonCancellable) {
            val count = if (accepted.isEmpty()) 0 else save("spotify-$id", name, favorites, accepted)
            if (missing.isEmpty()) {
                completed += id
                store.delete(id)
            }
            count
        }
        mutable.update { it.copy(done = start + entries.size, imported = it.imported + added,
            missing = it.missing + missing, skipped = it.skipped + playlist.skippedRows + entries.size - missing.size - added) }
    }
}
