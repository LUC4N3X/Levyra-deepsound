package com.luc4n3x.levyra.data.locallibrary

import android.content.Context
import android.database.ContentObserver
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import androidx.room.withTransaction
import com.luc4n3x.levyra.data.local.DownloadEntity
import com.luc4n3x.levyra.data.local.LevyraDatabase
import com.luc4n3x.levyra.data.local.LocalMediaEntity
import com.luc4n3x.levyra.data.reconcileDownloadedTracks
import java.io.File
import java.util.Locale
import kotlin.coroutines.coroutineContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.shareIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import timber.log.Timber

enum class LocalScanMode { Quick, Full, RebuildLevyra }

data class LocalScanResult(
    val mode: LocalScanMode,
    val added: Int = 0,
    val updated: Int = 0,
    val missing: Int = 0,
    val removed: Int = 0,
    val moved: Int = 0,
    val restoredDownloads: Int = 0,
    val skippedUnchanged: Boolean = false,
    val permissionDenied: Boolean = false,
    val failed: Boolean = false,
    val finishedAt: Long = 0L,
    val excludedFolders: Set<String> = emptySet()
)

data class LocalLibraryStatus(
    val permissionGranted: Boolean = false,
    val scanning: Boolean = false,
    val runningMode: LocalScanMode? = null,
    val lastResult: LocalScanResult? = null,
    val lastScanAt: Long = 0L,
    val excludedFolders: Set<String> = emptySet(),
    val enriching: Boolean = false
)

class LocalLibraryRepository internal constructor(
    context: Context,
    private val database: LevyraDatabase = LevyraDatabase.get(context.applicationContext),
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
) {
    private val appContext = context.applicationContext
    private val dao = database.localMediaDao()
    private val scanner = LocalMediaStoreScanner(appContext)
    private val tagEditor = LocalAudioTagEditor(appContext)
    private val preferences = appContext.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)
    private val scanMutex = Mutex()
    private val requestLock = Any()
    private var activeJob: Job? = null
    private var pendingMode: LocalScanMode? = null
    private var loopRunning: Boolean = false
    private var mediaStoreObserver: ContentObserver? = null
    private var mediaChangeDebounceJob: Job? = null
    private val _status = MutableStateFlow(
        LocalLibraryStatus(
            permissionGranted = scanner.hasPermission(),
            lastScanAt = preferences.getLong(KEY_LAST_SCAN_AT, 0L),
            excludedFolders = preferences.getStringSet(KEY_EXCLUDED_FOLDERS, emptySet()).orEmpty().toSet()
        )
    )

    val status: StateFlow<LocalLibraryStatus> = _status.asStateFlow()

    val availableMedia: Flow<List<LocalMediaEntity>> = dao.observeAvailable()
        .conflate()
        .shareIn(scope, SharingStarted.WhileSubscribed(replayExpirationMillis = 0), replay = 1)

    suspend fun readAvailableMedia(): List<LocalMediaEntity> = dao.observeAvailable().first()

    suspend fun readAvailableTrackIds(): Set<String> = dao.availableTrackIds(LOCAL_MEDIA_TRACK_ID_PREFIX).toHashSet()

    fun refreshPermission(): Boolean {
        val granted = scanner.hasPermission()
        _status.update { it.copy(permissionGranted = granted) }
        return granted
    }

    fun startMediaStoreObserver() {
        synchronized(requestLock) {
            if (mediaStoreObserver != null) return
            val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
                override fun onChange(selfChange: Boolean) {
                    onChange(selfChange, null)
                }

                override fun onChange(selfChange: Boolean, uri: Uri?) {
                    scheduleMediaChangeScan()
                }
            }
            val registered = runCatching {
                appContext.contentResolver.registerContentObserver(
                    MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                    true,
                    observer
                )
                true
            }.onFailure { Timber.w(it, "Failed to register local audio MediaStore observer") }.getOrDefault(false)
            if (registered) {
                mediaStoreObserver = observer
            }
        }
    }

    fun stopMediaStoreObserver() {
        synchronized(requestLock) {
            mediaChangeDebounceJob?.cancel()
            mediaChangeDebounceJob = null
            val observer = mediaStoreObserver ?: return
            mediaStoreObserver = null
            runCatching { appContext.contentResolver.unregisterContentObserver(observer) }
                .onFailure { Timber.w(it, "Failed to unregister local audio MediaStore observer") }
        }
    }

    private fun scheduleMediaChangeScan() {
        synchronized(requestLock) {
            mediaChangeDebounceJob?.cancel()
            mediaChangeDebounceJob = scope.launch {
                delay(MEDIA_STORE_CHANGE_DEBOUNCE_MS)
                if (refreshPermission()) {
                    requestScan(LocalScanMode.Quick, force = true)
                }
            }
        }
    }

    fun requestScan(mode: LocalScanMode, force: Boolean = false): Job = synchronized(requestLock) {
        val running = activeJob
        if (running != null && running.isActive && loopRunning) {
            pendingMode = strongerLocalScanMode(pendingMode, mode)
            return running
        }
        pendingMode = null
        loopRunning = true
        scope.launch { runScanLoop(mode, force) }.also { activeJob = it }
    }

    fun setFolderExcluded(folderKey: String, excluded: Boolean) {
        val key = folderKey.trim().lowercase(Locale.ROOT)
        if (key.isEmpty()) return
        val current = _status.value.excludedFolders
        val next = if (excluded) current + key else current - key
        if (next == current) return
        preferences.edit().putStringSet(KEY_EXCLUDED_FOLDERS, next).remove(KEY_CHANGE_TOKEN).apply()
        _status.update { it.copy(excludedFolders = next) }
        requestScan(LocalScanMode.Quick, force = true)
    }

    suspend fun unavailableContentUris(uris: Collection<String>): Set<String> {
        val candidates = uris.filter { it.startsWith("content://", ignoreCase = true) }.distinct()
        if (candidates.isEmpty()) return emptySet()
        return candidates.chunked(SQL_CHUNK).flatMapTo(hashSetOf()) { dao.unavailableAmong(it) }
    }

    suspend fun saveTags(identityKey: String, edits: LocalTagEdits): LocalTagWriteResult = scanMutex.withLock {
        val row = dao.byIdentityKey(identityKey) ?: return@withLock LocalTagWriteResult.FileUnavailable
        val result = tagEditor.write(row, edits)
        if (result is LocalTagWriteResult.Success) {
            dao.updateAll(listOf(result.media))
            preferences.edit().remove(KEY_CHANGE_TOKEN).apply()
        }
        result
    }

    suspend fun embeddedLyrics(identityKey: String): String {
        val row = dao.byIdentityKey(identityKey) ?: return ""
        return tagEditor.readEmbeddedLyrics(row)
    }

    private suspend fun runScanLoop(initialMode: LocalScanMode, initialForce: Boolean) {
        var mode = initialMode
        var force = initialForce
        while (true) {
            runScan(mode, force)
            mode = synchronized(requestLock) {
                val next = pendingMode
                pendingMode = null
                if (next == null) loopRunning = false
                next
            } ?: return
            force = true
        }
    }

    private suspend fun runScan(mode: LocalScanMode, force: Boolean) = scanMutex.withLock {
        _status.update { it.copy(scanning = true, enriching = false, runningMode = mode) }
        var result: LocalScanResult? = null
        try {
            result = performScan(mode, force)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            Timber.w(error, "Local library scan failed")
            result = LocalScanResult(mode = mode, failed = true, finishedAt = System.currentTimeMillis())
        } finally {
            val completed = result
            _status.update { current ->
                current.copy(
                    scanning = false,
                    enriching = false,
                    runningMode = null,
                    lastResult = completed,
                    lastScanAt = if (completed == null || completed.failed || completed.permissionDenied) {
                        current.lastScanAt
                    } else {
                        completed.finishedAt
                    }
                )
            }
        }
    }

    private suspend fun performScan(mode: LocalScanMode, force: Boolean): LocalScanResult {
        val now = System.currentTimeMillis()
        if (!refreshPermission()) {
            return LocalScanResult(mode = mode, permissionDenied = true, finishedAt = now)
        }
        tagEditor.recoverInterruptedWrites()
        val volumes = scanner.mountedVolumes()
        val changeVersion = scanner.changeToken(volumes)
        val excluded = _status.value.excludedFolders
        val tokenKey = changeVersion?.let { "$it|${excluded.sorted().joinToString(",")}" }
        if (mode == LocalScanMode.Quick && !force && quickScanUnchanged(tokenKey)) {
            return LocalScanResult(mode = mode, skippedUnchanged = true, finishedAt = now, excludedFolders = excluded)
        }
        val scanned = scanner.scan(volumes)
            ?: return LocalScanResult(
                mode = mode,
                permissionDenied = !refreshPermission(),
                failed = true,
                finishedAt = now
            )
        val downloadTrackIds = database.downloadedTracksDao().all()
            .mapNotNull { download ->
                val identityKey = mediaStoreIdentityFromUri(download.uri) ?: return@mapNotNull null
                download.trackId.takeIf { it.isNotBlank() }?.let { identityKey to it }
            }
            .toMap()
        val existing = dao.all()
        val existingByIdentity = existing.associateBy { it.identityKey }
        val (visible, hidden) = scanned
            .map { audio ->
                audio.toLocalMediaEntity(
                    downloadTrackIds[localIdentityKey(audio.volumeName, audio.mediaStoreId)].orEmpty(),
                    now
                )
            }
            .partition { localFolderAllowed(it.folderKey, excluded) }
        val candidates = visible.mapIndexed { index, row ->
            if (index % DEEP_TAG_CANCELLATION_INTERVAL == 0) coroutineContext.ensureActive()
            val previous = existingByIdentity[row.identityKey]
            val unchanged = previous != null &&
                previous.sizeBytes == row.sizeBytes &&
                previous.dateModifiedMs == row.dateModifiedMs
            if (unchanged) {
                row.withDeepTagsFrom(previous)
            } else {
                row
            }
        }
        val plan = planLocalLibraryReconcile(
            existing = existing,
            scanned = candidates,
            mountedVolumes = volumes,
            fullScan = mode != LocalScanMode.Quick,
            now = now,
            hiddenIdentityKeys = hidden.mapTo(HashSet()) { it.identityKey }
        )
        if (!publishScanRows(mode, now, excluded, plan, candidates)) {
            return LocalScanResult(mode = mode, failed = true, finishedAt = now)
        }
        val restored = if (mode == LocalScanMode.RebuildLevyra) rebuildLevyraDownloads() else 0
        preferences.edit()
            .putString(KEY_CHANGE_TOKEN, tokenKey.takeIf { _status.value.excludedFolders == excluded })
            .putLong(KEY_LAST_SCAN_AT, now)
            .putInt(KEY_DEEP_TAG_INDEX_VERSION, DEEP_TAG_INDEX_VERSION)
            .apply()
        return LocalScanResult(
            mode = mode,
            added = plan.inserts.size,
            updated = plan.updates.size - plan.movedCount,
            missing = plan.missingIds.size,
            removed = plan.deleteIds.size,
            moved = plan.movedCount,
            restoredDownloads = restored,
            finishedAt = System.currentTimeMillis(),
            excludedFolders = excluded
        )
    }

    private suspend fun quickScanUnchanged(tokenKey: String?): Boolean =
        tokenKey != null &&
            tokenKey == preferences.getString(KEY_CHANGE_TOKEN, null) &&
            preferences.getInt(KEY_DEEP_TAG_INDEX_VERSION, 0) >= DEEP_TAG_INDEX_VERSION &&
            dao.pendingDeepTagCount(LOCAL_DEEP_TAG_VERSION) == 0 &&
            dao.count() > 0

    private suspend fun publishScanRows(
        mode: LocalScanMode,
        now: Long,
        excluded: Set<String>,
        plan: LocalLibraryPlan,
        candidates: List<LocalMediaEntity>
    ): Boolean {
        val candidatesByIdentity = candidates.associateBy { it.identityKey }
        val enrichmentSeeds = HashMap<String, LocalMediaEntity>()
        var essentialPublished = false
        publishAndEnrichLocalRows(
            publishEssential = {
                if (_status.value.excludedFolders != excluded) return@publishAndEnrichLocalRows emptyList()
                if (!plan.isEmpty) dao.apply(plan.inserts, plan.updates, plan.missingIds, plan.deleteIds, now)
                essentialPublished = true
                dao.all().filter { row ->
                    row.available && row.identityKey in candidatesByIdentity &&
                        (mode != LocalScanMode.Quick || row.deepTagVersion < LOCAL_DEEP_TAG_VERSION)
                }.also { rows ->
                    rows.forEach { enrichmentSeeds[it.identityKey] = it }
                    _status.update { it.copy(enriching = rows.isNotEmpty()) }
                }
            },
            enrich = { row ->
                val fileWasReadable = row.filePath.takeIf { it.isNotBlank() }?.let(::File)
                    ?.let { it.isFile && it.canRead() } == true
                val tags = LocalDeepTagReader.readForIndex(appContext, row)
                when {
                    !localFileStillMatches(row, fileWasReadable) -> row
                    tags == null -> row.copy(deepTagVersion = LOCAL_DEEP_TAG_FAILED_VERSION)
                    else -> row.withDeepTags(tags)
                }
            },
            publishEnriched = { rows ->
                database.withTransaction {
                    val currentExcluded = _status.value.excludedFolders
                    val updates = rows.filter { row ->
                        canPublishLocalEnrichment(
                            enrichmentSeeds[row.identityKey], dao.byIdentityKey(row.identityKey), row, currentExcluded
                        )
                    }
                    if (updates.isNotEmpty()) dao.updateAll(updates)
                }
            }
        )
        return essentialPublished
    }

    private suspend fun rebuildLevyraDownloads(): Int {
        val levyraRows = dao.all().filter { it.available && it.isLevyraDownload }
        val identified = levyraRows.map { row ->
            if (row.levyraTrackId.isNotEmpty() || !isMp4Family(row)) {
                row
            } else {
                readLevyraTrackId(row)?.let { trackId -> row.copy(levyraTrackId = trackId) } ?: row
            }
        }
        val newlyIdentified = identified.filterIndexed { index, row ->
            row.levyraTrackId != levyraRows[index].levyraTrackId
        }
        val downloadsDao = database.downloadedTracksDao()
        val current = downloadsDao.all()
        val merged = reconcileDownloadedTracks(
            current,
            identified.filter { it.levyraTrackId.isNotBlank() }.map(::toDownloadEntity),
            ::contentReadable
        )
        val changed = merged.map(::downloadSignature).toSet() != current.map(::downloadSignature).toSet()
        if (newlyIdentified.isEmpty() && !changed) return 0
        database.withTransaction {
            newlyIdentified.chunked(SQL_CHUNK).forEach { dao.updateAll(it) }
            if (changed) {
                downloadsDao.replaceAll(keepDownloadsChangedDuringScan(merged, current, downloadsDao.all()))
            }
        }
        val previousUris = current.mapTo(hashSetOf()) { it.uri }
        return merged.count { it.uri !in previousUris }
    }

    private fun readLevyraTrackId(row: LocalMediaEntity): String? = runCatching {
        appContext.contentResolver.openAssetFileDescriptor(Uri.parse(row.contentUri), "r")?.use { descriptor ->
            descriptor.createInputStream().buffered(TAG_READ_BUFFER).use { input ->
                LevyraTagIdentityReader.readTrackId(input, descriptor.length)
            }
        }
    }.onFailure { Timber.d(it, "Levyra tag identity unavailable") }.getOrNull()

    private fun localFileStillMatches(row: LocalMediaEntity, fileWasReadable: Boolean): Boolean {
        val file = row.filePath.takeIf { it.isNotBlank() }?.let(::File)
        if (fileWasReadable && (file == null || !file.isFile || !file.canRead())) return false
        if (file?.isFile == true) {
            return file.length() == row.sizeBytes && file.lastModified() / 1_000L == row.dateModifiedMs / 1_000L
        }
        return scanner.fileVersionMatches(row)
    }

    internal fun contentReadable(rawUri: String): Boolean {
        if (rawUri.isBlank()) return false
        return runCatching {
            val uri = Uri.parse(rawUri)
            when (uri.scheme?.lowercase(Locale.ROOT)) {
                "content" -> appContext.contentResolver.openAssetFileDescriptor(uri, "r")?.use { it.length != 0L } ?: false
                "file" -> uri.path?.let(::File)?.let { it.isFile && it.length() > 0L } == true
                else -> File(rawUri).let { it.isFile && it.length() > 0L }
            }
        }.getOrDefault(false)
    }

    companion object {
        private const val PREFERENCES_NAME = "levyra_local_library"
        private const val KEY_CHANGE_TOKEN = "change_token"
        private const val KEY_LAST_SCAN_AT = "last_scan_at"
        private const val KEY_EXCLUDED_FOLDERS = "excluded_folders"
        private const val SQL_CHUNK = 400
        private const val TAG_READ_BUFFER = 64 * 1024
        private const val DEEP_TAG_CANCELLATION_INTERVAL = 32
        private const val MEDIA_STORE_CHANGE_DEBOUNCE_MS = 1_500L
        private const val KEY_DEEP_TAG_INDEX_VERSION = "deep_tag_index_version"
        private const val DEEP_TAG_INDEX_VERSION = 1

        @Volatile
        private var instance: LocalLibraryRepository? = null

        fun get(context: Context): LocalLibraryRepository = instance ?: synchronized(this) {
            instance ?: LocalLibraryRepository(context.applicationContext).also { instance = it }
        }
    }
}

internal fun strongerLocalScanMode(current: LocalScanMode?, requested: LocalScanMode): LocalScanMode =
    if (current == null || requested.ordinal > current.ordinal) requested else current

internal fun localFolderAllowed(folderKey: String, excludedFolders: Set<String>): Boolean =
    excludedFolders.none { excluded ->
        if (excluded.endsWith(':')) folderKey == excluded else folderKey.startsWith(excluded)
    }

private fun isMp4Family(row: LocalMediaEntity): Boolean {
    val mime = row.mimeType.lowercase(Locale.ROOT)
    val name = row.displayName.lowercase(Locale.ROOT)
    return mime.contains("mp4") || mime.contains("m4a") || name.endsWith(".m4a") || name.endsWith(".mp4")
}

private fun toDownloadEntity(row: LocalMediaEntity) = DownloadEntity(
    trackId = row.levyraTrackId,
    title = row.title,
    artist = row.artist,
    album = row.album,
    durationMs = row.durationMs,
    fileName = row.displayName,
    uri = row.contentUri,
    mimeType = row.mimeType,
    embeddedMetadata = row.levyraTrackId.isNotEmpty(),
    downloadPreset = "",
    downloadQuality = "",
    savedAt = row.dateAddedMs
)

private fun downloadSignature(entity: DownloadEntity): String =
    "${entity.uri}|${entity.trackId}|${entity.title}|${entity.artist}|${entity.album}"

internal fun keepDownloadsChangedDuringScan(
    merged: List<DownloadEntity>,
    scanned: List<DownloadEntity>,
    fresh: List<DownloadEntity>
): List<DownloadEntity> {
    val scannedByUri = scanned.associateBy { it.uri }
    val freshUris = fresh.mapTo(hashSetOf()) { it.uri }
    val changedDuringScan = fresh.filter { it != scannedByUri[it.uri] }
    val stillPresent = merged.filter { it.uri !in scannedByUri || it.uri in freshUris }
    return (changedDuringScan + stillPresent).distinctBy { it.uri }
}
