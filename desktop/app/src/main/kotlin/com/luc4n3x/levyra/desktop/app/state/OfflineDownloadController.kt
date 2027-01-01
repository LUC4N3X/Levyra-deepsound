package com.luc4n3x.levyra.desktop.app.state

import com.luc4n3x.levyra.desktop.app.DesktopDiagnostics
import com.luc4n3x.levyra.desktop.core.catalog.CatalogRepository
import com.luc4n3x.levyra.desktop.core.extractor.ExtractorHttp
import com.luc4n3x.levyra.desktop.core.lyrics.savedLyricsPath
import com.luc4n3x.levyra.desktop.core.model.Track
import com.luc4n3x.levyra.desktop.core.sponsorblock.SponsorBlockRepository
import com.luc4n3x.levyra.desktop.core.sponsorblock.SponsorSegment
import com.luc4n3x.levyra.desktop.core.storage.AppPaths
import com.luc4n3x.levyra.desktop.core.storage.AudioVersionStore
import com.luc4n3x.levyra.desktop.core.storage.DownloadData
import com.luc4n3x.levyra.desktop.core.storage.DownloadRecord
import com.luc4n3x.levyra.desktop.core.storage.DownloadStatus
import com.luc4n3x.levyra.desktop.core.storage.DownloadStore
import com.luc4n3x.levyra.desktop.core.storage.MP3_DOWNLOAD_LABEL
import com.luc4n3x.levyra.desktop.core.storage.PROVIDER_IDENTITY_PREFIX
import com.luc4n3x.levyra.desktop.core.storage.downloadId
import com.luc4n3x.levyra.desktop.core.storage.SettingsStore
import com.luc4n3x.levyra.desktop.core.stream.ResolvedAudio
import com.luc4n3x.levyra.desktop.core.stream.StreamResolver
import com.luc4n3x.levyra.desktop.core.stream.StreamSourceExpiredException as ExpiredDownloadSource
import com.luc4n3x.levyra.desktop.core.stream.YoutubeStreamNetworkPolicy
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.net.URI
import java.net.URLDecoder
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption
import java.nio.file.StandardOpenOption
import java.security.MessageDigest
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelChildren
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import okhttp3.Call
import okhttp3.Callback
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response

class OfflineDownloadController(
    private val scope: CoroutineScope,
    private val paths: AppPaths,
    private val resolver: StreamResolver,
    private val catalog: CatalogRepository,
    private val settingsStore: SettingsStore,
    private val store: DownloadStore,
    private val transcodeToMp3: suspend (source: Path, target: Path) -> Unit,
    baseClient: OkHttpClient = ExtractorHttp.client,
    private val sponsorBlock: SponsorBlockRepository = SponsorBlockRepository(),
    private val saveLyrics: suspend (Track) -> Unit = {},
    private val audioVersions: AudioVersionStore? = null
) {
    private val client = baseClient.newBuilder()
        .dns(PublicAddressDns(baseClient.dns))
        .addNetworkInterceptor(PublicDownloadUrlInterceptor)
        .callTimeout(0L, TimeUnit.MILLISECONDS)
        .readTimeout(60L, TimeUnit.SECONDS)
        .build()
    private val parallelDownloader = DesktopParallelDownloader(baseClient)
    private val jobs = ConcurrentHashMap<String, Job>()
    private val batches = SupervisorJob(scope.coroutineContext[Job])
    private val permits = Semaphore(MAX_CONCURRENT_DOWNLOADS)
    private val partialCleanup: Job

    val downloads: StateFlow<DownloadData> = store.downloads

    init {
        store.reconcile(paths.downloadsDirectory)
        partialCleanup = scope.launch(Dispatchers.IO) { if (store.listsEveryDownload) deleteAbandonedPartials() }
        store.current.records
            .filter { it.status == DownloadStatus.QUEUED }
            .forEach { start(it.id) }
    }

    fun recordFor(track: Track): DownloadRecord? = store.record(downloadId(track))

    fun completedTrack(track: Track): Track? = store.completedTrack(track)

    fun playbackTrack(track: Track): Track {
        val settings = settingsStore.current
        val streamsFirst = settings.preferOnlineAudio || settings.highestQualityAudio ||
            audioVersions?.outdates(track, recordFor(track)?.updatedAt ?: 0L) == true
        return if (streamsFirst) track else completedTrack(track) ?: track
    }

    @Synchronized
    fun enqueue(track: Track) {
        if (track.isLocalFile) return
        val id = downloadId(track)
        if (jobs[id]?.isActive == true) return
        val existing = store.record(id)
        if (existing?.isPlayable == true && Files.isRegularFile(Path.of(existing.filePath))) return
        val now = System.currentTimeMillis()
        val record = if (existing == null) {
            DownloadRecord(
                id = id,
                track = track.asLibraryEntry(),
                status = DownloadStatus.QUEUED,
                createdAt = now,
                updatedAt = now
            )
        } else {
            existing.copy(
                track = track.asLibraryEntry(),
                status = DownloadStatus.QUEUED,
                error = "",
                updatedAt = now
            )
        }
        store.upsert(record)
        start(id)
    }

    @Synchronized
    fun cancel(id: String) {
        store.update(id) { record ->
            record.copy(status = DownloadStatus.CANCELLED, error = "")
        }
        jobs[id]?.cancel()
    }

    fun enqueueAll(tracks: List<Track>, remaining: suspend () -> List<Track> = { emptyList() }) {
        scope.launch(batches) {
            enqueueWhileActive(tracks)
            enqueueWhileActive(remaining())
        }
    }

    private fun CoroutineScope.enqueueWhileActive(tracks: List<Track>) = tracks.forEach { track ->
        synchronized(this@OfflineDownloadController) {
            ensureActive()
            enqueue(track)
        }
    }

    @Synchronized
    fun cancelAll() {
        batches.cancelChildren()
        store.cancelActive()
        jobs.values.forEach(Job::cancel)
    }

    @Synchronized
    fun retry(id: String) {
        val record = store.record(id) ?: return
        resolver.refresh(record.track)
        store.upsert(record.copy(status = DownloadStatus.QUEUED, error = ""))
        start(id)
    }

    @Synchronized
    fun retryCancelled() {
        val cancelled = cancelledRecords().asReversed()
        cancelled.forEach { resolver.refresh(it.track) }
        store.requeue(cancelled.mapTo(hashSetOf()) { it.id })
        cancelled.forEach { start(it.id) }
    }

    @Synchronized
    fun deleteCancelled() {
        val cancelled = cancelledRecords()
        cancelled.forEach(::discard)
        store.removeAll(cancelled.mapTo(hashSetOf()) { it.id })
    }

    private fun cancelledRecords(): List<DownloadRecord> =
        store.current.records.filter { it.status == DownloadStatus.CANCELLED }

    @Synchronized
    fun delete(id: String) {
        discard(store.record(id) ?: return)
        store.remove(id)
    }

    private fun discard(record: DownloadRecord) {
        val running = jobs[record.id] ?: return deleteFiles(record)
        running.cancel()
        running.invokeOnCompletion { deleteFiles(record) }
    }

    private fun deleteFiles(record: DownloadRecord) {
        record.filePath.takeIf { it.isNotBlank() }?.let(Path::of)?.let { audio ->
            runCatching { Files.deleteIfExists(audio) }
            runCatching { Files.deleteIfExists(savedLyricsPath(audio)) }
        }
        record.temporaryPath.takeIf { it.isNotBlank() }?.let { rawPath ->
            val temporary = Path.of(rawPath)
            runCatching { Files.deleteIfExists(temporary) }
            cleanupAuxiliaryPartials(temporary)
        }
    }

    private fun deleteAbandonedPartials() {
        runCatching {
            val claimed = store.current.records.filter { it.temporaryPath.isNotBlank() }.flatMap {
                val recordedName = Path.of(it.temporaryPath).fileName.toString().dropLast(PART_SUFFIX_LENGTH).substringBeforeLast('.')
                listOf("$recordedName.", "[${OfflineFileName.stableSuffix(it.track)}].")
            }
            val abandoned = Files.newDirectoryStream(paths.downloadsDirectory, "*.part").use { files ->
                files.filter { file -> claimed.none(file.fileName.toString()::contains) }
            }
            abandoned.forEach { runCatching { Files.deleteIfExists(it) } }
        }.onFailure { DesktopDiagnostics.background("abandoned download cleanup", it) }
    }

    fun shutdown() {
        jobs.values.forEach(Job::cancel)
        jobs.clear()
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    private fun start(id: String) {
        val previous = jobs[id]
        if (previous?.isActive == true) return
        jobs[id] = scope.launch(start = CoroutineStart.ATOMIC) {
            withContext(NonCancellable) { previous?.join() }
            ensureActive()
            permits.withPermit {
                download(id)
            }
            store.record(id)?.takeIf { it.isPlayable }?.let { scope.launch { saveLyrics(it.playableTrack()) } }
        }.also { job ->
            job.invokeOnCompletion { jobs.remove(id, job) }
        }
    }

    private suspend fun download(id: String, refreshExpired: Boolean = true) {
        val original = store.record(id) ?: return
        try {
            store.update(id) { it.copy(status = DownloadStatus.RESOLVING, error = "") }
            val playable = resolvePlayable(original.track)
            val settings = settingsStore.current
            val resolved = resolver.resolve(playable, settings.audioQuality, settings.preferredCodec)
            val enriched = playable.copy(
                title = resolved.title.ifBlank { playable.title },
                artist = resolved.artist.ifBlank { playable.artist },
                artworkUrl = resolved.artworkUrl.ifBlank { playable.artworkUrl },
                durationMs = if (resolved.durationMs > 0L) resolved.durationMs else playable.durationMs
            )
            partialCleanup.join()
            withContext(Dispatchers.IO) {
                writeResolvedDownload(id, enriched, resolved)
                noteDownloadedVersion(enriched, resolved)
            }
        } catch (cancellation: CancellationException) {
            val current = jobs[id]
            if (current == null || current === currentCoroutineContext()[Job]) {
                store.update(id) { if (it.isActive) it.copy(status = DownloadStatus.CANCELLED) else it }
            }
            throw cancellation
        } catch (error: ExpiredDownloadSource) {
            if (refreshExpired) {
                resolver.refresh(original.track)
                download(id, refreshExpired = false)
            } else {
                whileActive { store.update(id) { it.copy(status = DownloadStatus.FAILED, error = error.message.orEmpty()) } }
            }
        } catch (error: Throwable) {
            whileActive {
                store.update(id) { record ->
                    record.copy(
                        status = DownloadStatus.FAILED,
                        error = error.message.orEmpty().ifBlank { error::class.simpleName.orEmpty() }
                    )
                }
            }
        }
    }

    private fun noteDownloadedVersion(track: Track, resolved: ResolvedAudio) {
        try {
            audioVersions?.noteDownloaded(track, resolved.chosenVideoId)
        } catch (error: IOException) {
            DesktopDiagnostics.background("downloaded audio version", error)
        }
    }

    private suspend fun resolvePlayable(track: Track): Track {
        if (track.videoUrl.isNotBlank()) return track
        val located = catalog.findPlayable(track)
            ?: throw IllegalStateException("Nessuna versione riproducibile trovata")
        return track.copy(videoUrl = located.videoUrl,
            durationMs = track.durationMs.takeIf { it > 0L } ?: located.durationMs)
    }

    private suspend fun writeResolvedDownload(
        id: String,
        track: Track,
        resolved: ResolvedAudio
    ) {
        if (resolved.deliveryMethod == com.luc4n3x.levyra.domain.PlaybackDeliveryMethod.DASH) {
            writeDashDownload(id, track, resolved)
            return
        }
        if (com.luc4n3x.levyra.desktop.core.stream.DesktopJumoStream.isJumoUrl(resolved.url)) {
            writeJumoDownload(id, track, resolved)
            return
        }
        check(resolved.offlineAllowed) { "Questa sorgente non consente il download" }
        val preserveSource = resolved.codec.isNotBlank()
        val sourceExtension = when {
            resolved.codec.equals("flac", true) -> "flac"
            resolved.container.equals("mp3", true) -> "mp3"
            else -> extensionFor(resolved.label)
        }
        val baseName = OfflineFileName.baseName(track)
        val target = paths.downloadsDirectory.resolve("$baseName.${if (preserveSource) sourceExtension else "mp3"}")
        val sourceTemporary = paths.downloadsDirectory.resolve("$baseName.$sourceExtension.part")
        val parallelTemporary = paths.downloadsDirectory.resolve("$baseName.$sourceExtension.ranges.part")
        val mp3Temporary = paths.downloadsDirectory.resolve("$baseName.mp3.part")
        val currentStreamIdentity = OfflineStreamIdentity.from(track, resolved)
        Files.createDirectories(paths.downloadsDirectory)

        val existingRecord = store.record(id) ?: return
        var resumedBytes = OfflinePartialFileMigration.prepare(
            downloadsDirectory = paths.downloadsDirectory,
            recordedPath = existingRecord.temporaryPath,
            targetPath = sourceTemporary,
            recordedIdentity = existingRecord.streamIdentity,
            currentIdentity = currentStreamIdentity
        )
        val hintedLength = resolved.contentLength.takeIf { it > 0L } ?: desktopAudioContentLength(resolved.url)
        val expectedLength = hintedLength.takeIf { it > 0L }
            ?: existingRecord.totalBytes.takeIf { resumedBytes > 0L && it >= resumedBytes }
            ?: -1L
        if (expectedLength > 0L && resumedBytes > expectedLength) {
            Files.deleteIfExists(sourceTemporary)
            resumedBytes = 0L
        }

        store.update(id) { record ->
            record.copy(
                track = track,
                status = DownloadStatus.DOWNLOADING,
                temporaryPath = sourceTemporary.toString(),
                filePath = "",
                bytesDownloaded = resumedBytes,
                totalBytes = expectedLength.coerceAtLeast(0L),
                mediaLabel = resolved.label,
                streamIdentity = currentStreamIdentity,
                error = ""
            )
        }

        val sourceAlreadyComplete = expectedLength > 0L && resumedBytes == expectedLength
        if (!sourceAlreadyComplete) {
            val ranges = if (resumedBytes == 0L) {
                planDesktopDownloadRanges(
                    contentLength = expectedLength,
                    chunkSize = desktopDownloadChunkSize(expectedLength)
                )
            } else {
                emptyList()
            }
            val downloadedInParallel = if (ranges.isNotEmpty()) {
                try {
                    parallelDownloader.download(
                        url = resolved.url,
                        output = parallelTemporary,
                        totalBytes = expectedLength,
                        ranges = ranges,
                        onProgress = { completed ->
                            store.update(id) { record ->
                                record.copy(
                                    status = DownloadStatus.DOWNLOADING,
                                    bytesDownloaded = completed.coerceAtMost(expectedLength),
                                    totalBytes = expectedLength
                                )
                            }
                        }
                    )
                    moveAtomically(parallelTemporary, sourceTemporary)
                    true
                } catch (cancellation: CancellationException) {
                    throw cancellation
                } catch (_: IOException) {
                    Files.deleteIfExists(parallelTemporary)
                    store.update(id) { record ->
                        record.copy(bytesDownloaded = 0L, totalBytes = expectedLength.coerceAtLeast(0L))
                    }
                    false
                }
            } else {
                false
            }
            if (!downloadedInParallel) {
                downloadSerial(
                    id = id,
                    url = resolved.url,
                    output = sourceTemporary,
                    resumedBytes = resumedBytes
                )
            }
        }

        val sourceSize = Files.size(sourceTemporary)
        if (sourceSize <= 0L) throw IOException("Il file audio scaricato è vuoto")
        if (expectedLength > 0L && sourceSize != expectedLength) {
            throw IOException("Download incompleto: $sourceSize/$expectedLength byte")
        }

        val sponsorSegments = offlineSponsorSegments(track, resolved)
        if (preserveSource) {
            if (sourceExtension == "flac") {
                com.luc4n3x.levyra.desktop.core.stream.DownloadedAudioValidation.requireFlac(sourceTemporary, track.durationMs)
            }
        } else {
            Files.deleteIfExists(mp3Temporary)
            transcodeToMp3(sourceTemporary, mp3Temporary)
            if (!Files.isRegularFile(mp3Temporary) || Files.size(mp3Temporary) <= 0L) {
                throw IOException("La conversione MP3 non ha prodotto un file valido")
            }
        }
        finish(id, if (preserveSource) sourceTemporary else mp3Temporary, target) { record, completedSize ->
            record.copy(
                track = track,
                status = DownloadStatus.COMPLETED,
                filePath = target.toString(),
                temporaryPath = "",
                bytesDownloaded = completedSize,
                totalBytes = completedSize,
                mediaLabel = if (preserveSource) resolved.label else MP3_DOWNLOAD_LABEL,
                streamIdentity = currentStreamIdentity,
                sponsorSegments = sponsorSegments,
                chosenVideoId = resolved.chosenVideoId,
                error = ""
            )
        }
        runCatching { Files.deleteIfExists(sourceTemporary) }
        runCatching { Files.deleteIfExists(parallelTemporary) }
    }

    private suspend fun offlineSponsorSegments(track: Track, resolved: ResolvedAudio): List<SponsorSegment> {
        val url = resolved.url.toHttpUrlOrNull() ?: return emptyList()
        if (!settingsStore.current.sponsorBlock || !YoutubeStreamNetworkPolicy.isAllowedUrl(url)) return emptyList()
        val videoId = resolved.chosenVideoId.ifBlank { Track.videoIdOf(track.videoUrl) }
        if (videoId.isBlank()) return emptyList()
        return try {
            sponsorBlock.segmentsFor(videoId, timeoutMillis = 2_500L).take(128)
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (error: Exception) {
            DesktopDiagnostics.background("offline sponsor segments", error)
            emptyList()
        }
    }

    private suspend fun finish(id: String, partial: Path, target: Path, completed: (DownloadRecord, Long) -> DownloadRecord) = whileActive {
        moveAtomically(partial, target)
        val size = Files.size(target)
        store.update(id) { completed(it, size) }
    }

    private suspend fun whileActive(action: () -> Unit) {
        val context = currentCoroutineContext()
        synchronized(this) {
            context.ensureActive()
            action()
        }
    }

    private suspend fun writeDashDownload(id: String, track: Track, resolved: ResolvedAudio) {
        check(resolved.offlineAllowed && resolved.codec.equals("flac", true))
        val manifest = com.luc4n3x.levyra.desktop.core.localmusic.resolveLocalFile(resolved.url)
            ?: throw IOException("FLAC manifest unavailable")
        val baseName = OfflineFileName.baseName(track)
        val partial = paths.downloadsDirectory.resolve("$baseName.flac.part")
        val target = paths.downloadsDirectory.resolve("$baseName.flac")
        store.update(id) { it.copy(track = track, status = DownloadStatus.DOWNLOADING,
            temporaryPath = partial.toString(), bytesDownloaded = 0, totalBytes = 0, mediaLabel = resolved.label) }
        com.luc4n3x.levyra.desktop.core.stream.DashFlacDownload.write(manifest, partial) { written ->
            store.update(id) { it.copy(bytesDownloaded = written) }
        }
        finish(id, partial, target) { record, size -> record.copy(status = DownloadStatus.COMPLETED, temporaryPath = "", filePath = target.toString(),
            bytesDownloaded = size, totalBytes = size, mediaLabel = resolved.label,
            sponsorSegments = emptyList(), error = "") }
    }

    private suspend fun writeJumoDownload(id: String, track: Track, resolved: ResolvedAudio) {
        check(resolved.offlineAllowed) { "Questa sorgente non consente il download" }
        val extension = if (resolved.codec.equals("flac", true)) "flac" else "mp3"
        val baseName = OfflineFileName.baseName(track)
        val partial = paths.downloadsDirectory.resolve("$baseName.$extension.part")
        val target = paths.downloadsDirectory.resolve("$baseName.$extension")
        Files.createDirectories(paths.downloadsDirectory)
        store.update(id) { it.copy(track = track, status = DownloadStatus.DOWNLOADING,
            temporaryPath = partial.toString(), bytesDownloaded = 0, totalBytes = resolved.contentLength, mediaLabel = resolved.label) }
        com.luc4n3x.levyra.desktop.core.stream.DesktopJumoStream.shared.download(resolved.url, partial) { written, total ->
            store.update(id) { it.copy(bytesDownloaded = written, totalBytes = total) }
        }
        finish(id, partial, target) { record, size -> record.copy(status = DownloadStatus.COMPLETED, temporaryPath = "", filePath = target.toString(),
            bytesDownloaded = size, totalBytes = size, mediaLabel = resolved.label,
            sponsorSegments = emptyList(), error = "") }
    }

    private suspend fun downloadSerial(
        id: String,
        url: String,
        output: Path,
        resumedBytes: Long
    ) {
        var resumeOffset = resumedBytes
        val safeUrl = requirePublicDownloadUrl(stripDesktopAudioRangeParameter(url))
        val requestBuilder = Request.Builder()
            .url(safeUrl)
            .header("User-Agent", ExtractorHttp.DESKTOP_USER_AGENT)
            .header("Accept", "audio/*,*/*;q=0.8")
            .header("Accept-Encoding", "identity")
            .header("Connection", "keep-alive")
        if (resumeOffset > 0L) {
            requestBuilder.header("Range", "bytes=$resumeOffset-")
        }

        client.newCall(requestBuilder.build()).awaitResponse().use { response ->
            if (response.code == 403 || response.code == 410) throw ExpiredDownloadSource()
            if (!response.isSuccessful) {
                throw IOException("Download non disponibile: HTTP ${response.code}")
            }
            val body = response.body
            val validatedLength = serialDownloadLength(
                response.code, response.header("Content-Range"), body.contentLength(), resumeOffset
            )
            val append = resumeOffset > 0L && response.code == 206
            if (!append) {
                resumeOffset = 0L
                Files.deleteIfExists(output)
            }
            val totalBytes = validatedLength
            val options = if (append) {
                arrayOf(StandardOpenOption.CREATE, StandardOpenOption.WRITE, StandardOpenOption.APPEND)
            } else {
                arrayOf(StandardOpenOption.CREATE, StandardOpenOption.WRITE, StandardOpenOption.TRUNCATE_EXISTING)
            }
            BufferedInputStream(body.byteStream(), BUFFER_SIZE).use { input ->
                BufferedOutputStream(Files.newOutputStream(output, *options), BUFFER_SIZE).use { target ->
                    copySerialBody(id, input, target, resumeOffset, totalBytes)
                }
            }
        }
    }

    private suspend fun copySerialBody(
        id: String,
        input: InputStream,
        target: OutputStream,
        resumeOffset: Long,
        totalBytes: Long
    ) {
        val buffer = ByteArray(BUFFER_SIZE)
        var downloaded = resumeOffset
        var lastPersistedBytes = downloaded
        var lastPersistedAt = System.nanoTime()
        while (true) {
            currentCoroutineContext().ensureActive()
            val read = input.read(buffer)
            if (read < 0) break
            target.write(buffer, 0, read)
            downloaded += read
            val now = System.nanoTime()
            if (
                downloaded - lastPersistedBytes >= PROGRESS_BYTES_INTERVAL ||
                now - lastPersistedAt >= PROGRESS_TIME_INTERVAL_NANOS
            ) {
                store.update(id) { record ->
                    record.copy(
                        status = DownloadStatus.DOWNLOADING,
                        bytesDownloaded = downloaded,
                        totalBytes = totalBytes
                    )
                }
                lastPersistedBytes = downloaded
                lastPersistedAt = now
            }
        }
        target.flush()
        if (totalBytes > 0L && downloaded != totalBytes) {
            throw IOException("Download incompleto: $downloaded/$totalBytes byte")
        }
        store.update(id) { record ->
            record.copy(
                status = DownloadStatus.DOWNLOADING,
                bytesDownloaded = downloaded,
                totalBytes = if (totalBytes > 0L) totalBytes else downloaded
            )
        }
    }

    private fun cleanupAuxiliaryPartials(sourceTemporary: Path) {
        val name = sourceTemporary.fileName.toString()
        if (!name.endsWith(".part", ignoreCase = true)) return
        val sourceName = name.dropLast(PART_SUFFIX_LENGTH)
        runCatching {
            Files.deleteIfExists(sourceTemporary.resolveSibling("$sourceName.ranges.part"))
        }
        val baseName = sourceName.substringBeforeLast('.', sourceName)
        runCatching {
            Files.deleteIfExists(sourceTemporary.resolveSibling("$baseName.mp3.part"))
        }
    }

    private fun extensionFor(label: String): String {
        val normalized = label.lowercase(Locale.ROOT)
        return when {
            "opus" in normalized || "webm" in normalized -> "webm"
            "aac" in normalized || "m4a" in normalized || "mp4" in normalized -> "m4a"
            else -> "m4a"
        }
    }

    companion object {
        private const val MAX_CONCURRENT_DOWNLOADS = 2
        private const val BUFFER_SIZE = 64 * 1024
        private const val PROGRESS_BYTES_INTERVAL = 512 * 1024L
        private const val PROGRESS_TIME_INTERVAL_NANOS = 250_000_000L
        private const val PART_SUFFIX_LENGTH = 5
    }
}


internal object OfflinePartialFileMigration {
    fun prepare(
        downloadsDirectory: Path,
        recordedPath: String,
        targetPath: Path,
        recordedIdentity: String,
        currentIdentity: String
    ): Long {
        val root = downloadsDirectory.toAbsolutePath().normalize()
        val target = targetPath.toAbsolutePath().normalize()
        require(target.startsWith(root)) { "Il file temporaneo deve restare nella cartella download" }
        Files.createDirectories(target.parent)

        val source = recordedPath
            .takeIf { it.isNotBlank() }
            ?.let { raw ->
                runCatching {
                    val parsed = Path.of(raw)
                    (if (parsed.isAbsolute) parsed else root.resolve(parsed)).toAbsolutePath().normalize()
                }.getOrNull()
            }

        val identitiesMatch = recordedIdentity.isNotBlank() &&
            currentIdentity.isNotBlank() &&
            recordedIdentity == currentIdentity
        if (!identitiesMatch) {
            source
                ?.takeIf { it.startsWith(root) }
                ?.let { Files.deleteIfExists(it) }
            Files.deleteIfExists(target)
            return 0L
        }

        if (
            source != null &&
            source != target &&
            source.startsWith(root) &&
            !Files.isSymbolicLink(source) &&
            Files.isRegularFile(source)
        ) {
            if (partialExtension(source) == partialExtension(target) && partialExtension(target).isNotBlank()) {
                migrateCompatiblePartial(source, target)
            } else {
                Files.deleteIfExists(source)
                Files.deleteIfExists(target)
            }
        }

        return target
            .takeIf { !Files.isSymbolicLink(it) && Files.isRegularFile(it) }
            ?.let(Files::size)
            ?: 0L
    }

    private fun migrateCompatiblePartial(source: Path, target: Path) {
        if (Files.isRegularFile(target) && !Files.isSymbolicLink(target)) {
            if (Files.size(source) > Files.size(target)) {
                moveAtomically(source, target)
            } else {
                Files.deleteIfExists(source)
            }
        } else {
            Files.deleteIfExists(target)
            moveAtomically(source, target)
        }
    }

    private fun partialExtension(path: Path): String {
        val name = path.fileName.toString()
        if (!name.endsWith(".part", ignoreCase = true)) return ""
        return name.dropLast(PART_SUFFIX_LENGTH)
            .substringAfterLast('.', "")
            .lowercase(Locale.ROOT)
    }

    private const val PART_SUFFIX_LENGTH = 5
}

internal object OfflineStreamIdentity {
    private val stableQueryKeys = listOf("itag", "clen", "dur", "lmt", "mime", "id")
    private const val HASH_BYTES = 16

    fun from(track: Track, resolved: ResolvedAudio): String {
        if (resolved.sourceIdentity.isNotBlank() && resolved.contentLength > 0L) {
            return "$PROVIDER_IDENTITY_PREFIX${resolved.sourceIdentity}:${resolved.contentLength}:${resolved.codec}"
        }
        val query = runCatching { URI(resolved.url).rawQuery }.getOrNull().orEmpty()
        val parameters = query
            .split('&')
            .asSequence()
            .filter { it.isNotBlank() }
            .mapNotNull { entry ->
                val key = decode(entry.substringBefore('=', "")).lowercase(Locale.ROOT)
                val value = decode(entry.substringAfter('=', ""))
                key.takeIf { it.isNotBlank() && value.isNotBlank() }?.let { it to value }
            }
            .toMap()
        val itag = parameters["itag"].orEmpty()
        val validator = parameters["clen"].orEmpty()
            .ifBlank { parameters["lmt"].orEmpty() }
            .ifBlank { parameters["id"].orEmpty() }
        if (itag.isBlank() || validator.isBlank()) return ""

        val stableQuery = stableQueryKeys.joinToString("&") { key ->
            "$key=${parameters[key].orEmpty()}"
        }
        val payload = buildString {
            append(track.id.ifBlank { track.videoUrl })
            append('|')
            append(resolved.label.trim().lowercase(Locale.ROOT))
            append('|')
            append(stableQuery)
        }
        return MessageDigest.getInstance("SHA-256")
            .digest(payload.toByteArray(StandardCharsets.UTF_8))
            .take(HASH_BYTES)
            .joinToString("") { byte ->
                (byte.toInt() and 0xff).toString(16).padStart(2, '0')
            }
    }

    private fun decode(value: String): String = runCatching {
        URLDecoder.decode(value, StandardCharsets.UTF_8)
    }.getOrDefault(value)
}

internal object OfflineFileName {
    private const val MAX_FILE_NAME_LENGTH = 180
    private const val HASH_BYTES = 8
    private val invalidFileNameChars = Regex("""[\\/:*?"<>|\p{Cntrl}]""")

    fun baseName(track: Track): String {
        val artist = safeComponent(track.artist.ifBlank { "Levyra" })
        val title = safeComponent(track.title.ifBlank { track.id })
        val suffixBlock = " [${stableSuffix(track)}]"
        val availableDescriptionLength =
            (MAX_FILE_NAME_LENGTH - suffixBlock.length).coerceAtLeast(1)
        val description = "$artist - $title"
            .take(availableDescriptionLength)
            .trimEnd(' ', '.', '-')
            .ifBlank { "track" }
        return description + suffixBlock
    }

    fun stableSuffix(track: Track): String {
        val identity = track.id.ifBlank {
            buildString {
                append(track.title.trim().lowercase(Locale.ROOT))
                append('|')
                append(track.artist.trim().lowercase(Locale.ROOT))
                append('|')
                append(track.videoUrl.trim())
            }
        }
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(identity.toByteArray(Charsets.UTF_8))
        return digest
            .take(HASH_BYTES)
            .joinToString("") { byte ->
                (byte.toInt() and 0xff).toString(16).padStart(2, '0')
            }
    }

    private fun safeComponent(value: String): String = value
        .replace(invalidFileNameChars, " ")
        .replace(Regex("\\s+"), " ")
        .trim()
        .trimEnd('.')
        .ifBlank { "track" }
}

internal suspend fun Call.awaitResponse(): Response = suspendCancellableCoroutine { continuation ->
    continuation.invokeOnCancellation { cancel() }
    enqueue(object : Callback {
        override fun onFailure(call: Call, e: IOException) {
            continuation.resumeWith(Result.failure(e))
        }

        override fun onResponse(call: Call, response: Response) {
            continuation.resume(response) { _, value, _ -> value.close() }
        }
    })
}

private fun moveAtomically(source: Path, target: Path) {
    runCatching {
        Files.move(
            source,
            target,
            StandardCopyOption.REPLACE_EXISTING,
            StandardCopyOption.ATOMIC_MOVE
        )
    }.getOrElse {
        Files.move(source, target, StandardCopyOption.REPLACE_EXISTING)
    }
}
