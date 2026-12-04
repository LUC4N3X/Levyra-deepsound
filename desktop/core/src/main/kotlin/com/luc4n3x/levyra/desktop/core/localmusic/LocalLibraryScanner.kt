package com.luc4n3x.levyra.desktop.core.localmusic

import java.nio.file.Files
import java.nio.file.Path
import java.util.Locale
import kotlin.coroutines.coroutineContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ensureActive

data class LocalScanProgress(
    val processed: Int = 0,
    val total: Int = 0,
    val currentDirectory: String = "",
    val enriching: Boolean = false
)

data class LocalScanResult(
    val tracks: List<LocalTrack>,
    val added: Int,
    val updated: Int,
    val reused: Int,
    val missing: Int,
    val failed: Int
)

class LocalLibraryScanner(
    private val artwork: LocalArtworkCache,
    private val readTags: (Path) -> AudioTags? = AudioTagReader::readForIndex,
    private val nowMillis: () -> Long = System::currentTimeMillis
) {

    suspend fun scan(
        folders: List<LocalFolder>,
        existing: List<LocalTrack>,
        deep: Boolean = false,
        onProgress: (LocalScanProgress) -> Unit = {},
        onEssential: suspend (List<LocalTrack>) -> Unit = {}
    ): LocalScanResult {
        artwork.clearDirectoryCache()
        val previous = existing.associateBy { LocalMusicIdentity.normalizePathKey(it.path) }
        val files = ArrayList<Pair<LocalFolder, Path>>()
        val seenPaths = HashSet<String>()
        val incompleteFolderIds = HashSet<String>()
        folders.forEach { folder ->
            coroutineContext.ensureActive()
            if (!collectFiles(folder, files, seenPaths)) incompleteFolderIds += folder.id
        }
        onProgress(LocalScanProgress(processed = 0, total = files.size))

        val scanned = LinkedHashMap<String, LocalTrack>(files.size.coerceAtLeast(16))
        val pending = ArrayList<Pair<LocalFolder, Path>>()
        var added = 0
        var updated = 0
        var reused = 0
        var failed = 0
        files.forEachIndexed { index, (folder, file) ->
            coroutineContext.ensureActive()
            val key = LocalMusicIdentity.normalizePathKey(file.toString())
            val attributes = runCatching {
                Files.size(file) to Files.getLastModifiedTime(file).toMillis()
            }.getOrNull()
            if (attributes == null) {
                failed += 1
            } else {
                val (size, modified) = attributes
                val known = previous[key]
                val unchanged = !deep &&
                    known != null &&
                    known.fileSize == size &&
                    known.modifiedAtMs == modified &&
                    known.metadataIndexed
                if (unchanged) {
                    scanned[key] = known.copy(available = true, folderId = folder.id)
                    reused += 1
                } else {
                    val matchingFile = known?.takeIf { it.fileSize == size && it.modifiedAtMs == modified }
                    val fallback = AudioTagReader.fromFileName(file.fileName.toString())
                    scanned[key] = (matchingFile ?: LocalTrack(
                        id = known?.id ?: LocalMusicIdentity.hashOf(file.toString()),
                        path = file.toString(),
                        title = fallback.title,
                        artist = fallback.artist,
                        addedAtMs = known?.addedAtMs?.takeIf { it > 0L } ?: nowMillis()
                    )).copy(
                        folderId = folder.id, fileSize = size, modifiedAtMs = modified,
                        available = true, metadataIndexed = false
                    )
                    pending += folder to file
                    if (known == null) added += 1 else updated += 1
                }
            }
            if (index % PROGRESS_STEP == 0 || index == files.lastIndex) {
                onProgress(
                    LocalScanProgress(
                        processed = index + 1,
                        total = files.size,
                        currentDirectory = file.parent?.fileName?.toString().orEmpty()
                    )
                )
            }
        }

        val visible = LinkedHashMap(previous).apply { putAll(scanned) }
        onEssential(visible.values.toList())
        if (pending.isNotEmpty()) onProgress(LocalScanProgress(total = pending.size, enriching = true))
        var lastPublication = System.nanoTime()
        pending.forEachIndexed { index, (folder, file) ->
            coroutineContext.ensureActive()
            val key = LocalMusicIdentity.normalizePathKey(file.toString())
            val seed = scanned.getValue(key)
            val entry = try {
                read(folder, file, seed.fileSize, seed.modifiedAtMs, seed)?.takeIf {
                    Files.size(file) == seed.fileSize &&
                        Files.getLastModifiedTime(file).toMillis() == seed.modifiedAtMs
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                null
            }
            coroutineContext.ensureActive()
            if (entry != null) {
                scanned[key] = entry
                visible[key] = entry
            } else {
                failed++
            }
            if ((index + 1) % 128 == 0 && System.nanoTime() - lastPublication >= 250_000_000L) {
                onEssential(visible.values.toList())
                lastPublication = System.nanoTime()
            }
            if (index % PROGRESS_STEP == 0 || index == pending.lastIndex) {
                onProgress(
                    LocalScanProgress(
                        processed = index + 1,
                        total = pending.size,
                        currentDirectory = file.parent?.fileName?.toString().orEmpty(),
                        enriching = true
                    )
                )
            }
        }

        var missing = 0
        previous.forEach { (key, track) ->
            if (scanned.containsKey(key)) return@forEach
            val owner = folders.firstOrNull { folder -> LocalMusicIdentity.isWithin(track.path, folder.path) }
            val conclusivelyAbsent = owner != null && owner.id !in incompleteFolderIds && key !in seenPaths &&
                runCatching { Files.notExists(Path.of(track.path)) }.getOrDefault(false)
            if (owner == null || owner.id in incompleteFolderIds || key in seenPaths || !conclusivelyAbsent) {
                scanned[key] = track
                return@forEach
            }
            missing += 1
            scanned[key] = track.copy(available = false)
        }

        return LocalScanResult(
            tracks = scanned.values.sortedWith(TRACK_ORDER),
            added = added,
            updated = updated,
            reused = reused,
            missing = missing,
            failed = failed
        )
    }

    private fun read(
        folder: LocalFolder,
        file: Path,
        size: Long,
        modified: Long,
        known: LocalTrack?
    ): LocalTrack? {
        val tags = readTags(file) ?: return null
        val artworkPath = tags.artwork?.let(artwork::store).orEmpty().ifBlank {
            file.parent?.let(artwork::folderCover).orEmpty()
        }
        return LocalTrack(
            id = known?.id ?: LocalMusicIdentity.hashOf(file.toString()),
            path = file.toString(),
            folderId = folder.id,
            fileSize = size,
            modifiedAtMs = modified,
            title = tags.title,
            artist = tags.artist,
            albumArtist = tags.albumArtist,
            album = tags.album,
            genre = tags.genre,
            year = tags.year,
            trackNumber = tags.trackNumber,
            discNumber = tags.discNumber,
            durationMs = tags.durationMs,
            bitrateKbps = tags.bitrateKbps,
            sampleRateHz = tags.sampleRateHz,
            bitDepth = tags.bitDepth,
            channels = tags.channels,
            codec = tags.codec,
            artworkPath = artworkPath,
            available = true,
            addedAtMs = known?.addedAtMs?.takeIf { it > 0L } ?: nowMillis(),
            sourceVideoId = tags.sourceVideoId,
            metadataIndexed = true
        )
    }

    private suspend fun collectFiles(
        folder: LocalFolder,
        target: MutableList<Pair<LocalFolder, Path>>,
        seenPaths: MutableSet<String>
    ): Boolean {
        if (target.size >= MAX_FILES) return false
        val root = runCatching { Path.of(folder.path) }.getOrNull() ?: return false
        if (!Files.isDirectory(root)) return false
        val remaining = (MAX_FILES - target.size).toLong()
        val scanContext = coroutineContext
        var reachedDepthLimit = false
        return try {
            Files.walk(root, MAX_DEPTH).use { stream ->
                stream.filter {
                    scanContext.ensureActive()
                    if (root.relativize(it).nameCount >= MAX_DEPTH && Files.isDirectory(it)) {
                        reachedDepthLimit = true
                    }
                    Files.isRegularFile(it)
                }
                    .filter(AudioTagReader::isSupported)
                    .filter { file -> seenPaths.add(LocalMusicIdentity.normalizePathKey(file.toString())) }
                    .limit(remaining + 1L)
                    .forEach { file -> target.add(folder to file) }
            }
            val reachedLimit = target.size > MAX_FILES
            if (reachedLimit) target.removeAt(target.lastIndex)
            !reachedLimit && !reachedDepthLimit
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (_: Exception) {
            false
        }
    }

    companion object {
        private const val MAX_DEPTH = 12
        private const val MAX_FILES = 200_000
        private const val PROGRESS_STEP = 25

        private val TRACK_ORDER = compareBy<LocalTrack>(
            { LocalMusicIdentity.normalizeKey(it.effectiveAlbumArtist) },
            { LocalMusicIdentity.normalizeKey(it.album) },
            { it.discNumber },
            { it.trackNumber },
            { it.title.lowercase(Locale.ROOT) }
        )
    }
}
