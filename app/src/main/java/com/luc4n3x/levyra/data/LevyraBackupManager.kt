package com.luc4n3x.levyra.data

import com.luc4n3x.levyra.automix.plan.MixIntensity
import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.DocumentsContract
import android.provider.MediaStore
import androidx.room.withTransaction
import com.luc4n3x.levyra.BuildConfig
import com.luc4n3x.levyra.data.local.DEFAULT_QUEUE_SPACE_ID
import com.luc4n3x.levyra.data.local.DownloadEntity
import com.luc4n3x.levyra.domain.LevyraTvMode
import com.luc4n3x.levyra.player.offline.isOfflineAudioStoreUri
import com.luc4n3x.levyra.data.local.LEVYRA_DATABASE_VERSION
import com.luc4n3x.levyra.data.local.LevyraDatabase
import com.luc4n3x.levyra.data.local.ListenEventEntity
import com.luc4n3x.levyra.data.local.PlaybackQueueItemEntity
import com.luc4n3x.levyra.data.local.PlaybackQueueStateEntity
import com.luc4n3x.levyra.data.local.PlaylistAlbumEntity
import com.luc4n3x.levyra.data.local.PlaylistEntity
import com.luc4n3x.levyra.data.local.decodePlaylistAlbumTracks
import com.luc4n3x.levyra.data.local.layoutSlots
import com.luc4n3x.levyra.data.local.toAlbumHit
import com.luc4n3x.levyra.data.local.toPlaylistAlbumEntity
import com.luc4n3x.levyra.data.local.QueueSpaceEntity
import com.luc4n3x.levyra.data.local.toFavoriteTrackEntity
import com.luc4n3x.levyra.data.local.toPlaylistTrackEntity
import com.luc4n3x.levyra.data.local.toTrack
import com.luc4n3x.levyra.data.local.PlaylistTagEntity
import com.luc4n3x.levyra.data.local.PlaylistTagLinkEntity
import com.luc4n3x.levyra.domain.ADVANCED_QUEUE_PREFETCH_OFF
import com.luc4n3x.levyra.domain.ExcludedArtist
import com.luc4n3x.levyra.domain.FollowedArtist
import com.luc4n3x.levyra.domain.HiddenHomePlaylist
import com.luc4n3x.levyra.domain.HiddenHomePlaylists
import com.luc4n3x.levyra.domain.HighQualityAudioMode
import com.luc4n3x.levyra.domain.LevyraAmbientMode
import com.luc4n3x.levyra.domain.LevyraAmbientSettings
import com.luc4n3x.levyra.domain.LevyraAudioQuality
import com.luc4n3x.levyra.domain.PLAYLIST_TAG_MAX_PER_PLAYLIST
import com.luc4n3x.levyra.domain.PlaylistTag
import com.luc4n3x.levyra.domain.PlaylistCoverMode
import com.luc4n3x.levyra.domain.isExcludableArtist
import com.luc4n3x.levyra.domain.normalizePlaylistTagName
import com.luc4n3x.levyra.domain.LevyraAudioSettings
import com.luc4n3x.levyra.domain.OrbitLayout
import com.luc4n3x.levyra.domain.AudioOffloadPreference
import com.luc4n3x.levyra.domain.DEFAULT_GENTLE_WAKE_DAYS
import com.luc4n3x.levyra.domain.GentleWakeSettings
import com.luc4n3x.levyra.domain.GentleWakeSourceType
import com.luc4n3x.levyra.domain.MotionControlSettings
import com.luc4n3x.levyra.domain.MotionShakeSensitivity
import com.luc4n3x.levyra.domain.ReplayGainMode
import com.luc4n3x.levyra.domain.SleepWithMusicSettings
import com.luc4n3x.levyra.domain.PlaybackBufferMode
import com.luc4n3x.levyra.domain.PlaybackBufferSettings
import com.luc4n3x.levyra.domain.LevyraBackupFrequency
import com.luc4n3x.levyra.domain.FreshDiscoverySettings
import com.luc4n3x.levyra.domain.FreshDiscoveryWindow
import com.luc4n3x.levyra.domain.LevyraAutomationSettings
import com.luc4n3x.levyra.domain.LevyraBackupSettings
import com.luc4n3x.levyra.domain.LevyraBedtimeSchedule
import com.luc4n3x.levyra.domain.LevyraCanvasQuality
import com.luc4n3x.levyra.domain.LevyraVisualPerformance
import com.luc4n3x.levyra.domain.ArtworkCropMode
import com.luc4n3x.levyra.domain.LevyraCanvasSource
import com.luc4n3x.levyra.domain.LevyraDownloadSettings
import com.luc4n3x.levyra.domain.LevyraSmartOfflineSettings
import com.luc4n3x.levyra.domain.DownloadOwnership
import com.luc4n3x.levyra.domain.LevyraFontPreset
import com.luc4n3x.levyra.domain.DockScrollEffect
import com.luc4n3x.levyra.domain.LevyraInterfaceSettings
import com.luc4n3x.levyra.domain.LevyraCustomThemes
import com.luc4n3x.levyra.domain.LevyraHomeStudioSettings
import com.luc4n3x.levyra.domain.LevyraMiniPlayerStudioSettings
import com.luc4n3x.levyra.domain.LevyraNavigationStudioSettings
import com.luc4n3x.levyra.domain.LevyraLyricsStudioSettings
import com.luc4n3x.levyra.domain.LyricsFontFormat
import com.luc4n3x.levyra.domain.LyricsProviderOrdering
import com.luc4n3x.levyra.domain.PlayerBackgroundMode
import com.luc4n3x.levyra.domain.ReactiveAuraPreset
import com.luc4n3x.levyra.domain.PlayerColorMode
import com.luc4n3x.levyra.domain.PlayerDoubleTapAction
import com.luc4n3x.levyra.domain.PlayerLongPressAction
import com.luc4n3x.levyra.domain.PlayerVerticalSwipeAction
import com.luc4n3x.levyra.domain.PlayerVisualMode
import com.luc4n3x.levyra.domain.Track
import com.luc4n3x.levyra.domain.VideoQualityTarget
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileNotFoundException
import java.io.IOException
import java.io.OutputStream
import java.io.OutputStreamWriter
import java.nio.file.Files
import java.security.DigestOutputStream
import java.security.MessageDigest
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import timber.log.Timber

internal val LevyraVaultOperationMutex: Mutex = Mutex()

internal fun restorableDownloadDestinationTreeUri(
    value: String,
    canWrite: (String) -> Boolean
): String {
    val normalized = value.trim()
    return normalized.takeIf { it.isNotBlank() && canWrite(it) }.orEmpty()
}

internal fun syncFileShouldWrite(linked: Boolean, writesEnabled: Boolean, hasPermission: Boolean): Boolean =
    linked && writesEnabled && hasPermission

internal fun <T : Any> openTruncatingOrOverwriting(open: (String) -> T?): T? =
    try {
        open("wt")
    } catch (unsupported: Exception) {
        if (unsupported is FileNotFoundException || unsupported is IllegalArgumentException || unsupported is UnsupportedOperationException) {
            open("rwt")
        } else {
            throw unsupported
        }
    }

class LevyraBackupManager(private val context: Context) {
    private val appContext = context.applicationContext
    private val database = LevyraDatabase.get(appContext)
    private val preferences = LevyraPreferences(appContext)
    private val followedArtistsStore = FollowedArtistsStore(appContext)
    private val savedPlaylistsStore = SavedPlaylistsStore(database.savedPlaylistsDao())
    private val excludedArtistsStore = ExcludedArtistsStore(appContext)
    private val playlistCoverStore = PlaylistCoverStore(appContext)
    private val lyricsFontLibrary = LyricsFontLibrary.get(appContext)
    private val tagsDao get() = database.playlistTagsDao()

    suspend fun exportTo(uri: Uri): LevyraBackupResult = withContext(Dispatchers.IO) {
        LevyraVaultOperationMutex.withLock {
            val output = appContext.contentResolver.openOutputStream(uri, "w")
                ?: throw IOException("Impossibile aprire il file di backup")
            val result = output.use { writeArchive(it) }
            preferences.setLastBackupAt(System.currentTimeMillis())
            result
        }
    }

    suspend fun exportAutomatic(retentionCount: Int): LevyraBackupResult = withContext(Dispatchers.IO) {
        LevyraVaultOperationMutex.withLock {
            val treeUri = preferences.backupTreeUri()
                .takeIf { it.isNotBlank() }
                ?.let { raw -> try { Uri.parse(raw) } catch (_: Throwable) { null } }
            if (treeUri != null && hasPersistedAccess(treeUri)) {
                try {
                    exportAutomaticToTree(treeUri, retentionCount)
                } catch (cancelled: kotlinx.coroutines.CancellationException) {
                    throw cancelled
                } catch (error: Throwable) {
                    Timber.w(error, "SAF backup location unavailable, falling back to internal storage")
                    exportAutomaticToInternal(retentionCount)
                        .copy(message = "Backup salvato nella memoria interna")
                }
            } else {
                val result = exportAutomaticToInternal(retentionCount)
                if (treeUri != null) {
                    result.copy(message = "Backup salvato nella memoria interna")
                } else {
                    result
                }
            }
        }
    }

    suspend fun exportToSyncFile(): Boolean = withContext(Dispatchers.IO) {
        LevyraVaultOperationMutex.withLock {
            val uri = preferences.vaultSyncFileUri().takeIf { it.isNotBlank() }?.let(Uri::parse)
            val shouldWrite = syncFileShouldWrite(
                linked = uri != null,
                writesEnabled = preferences.vaultSyncFileWritesEnabled(),
                hasPermission = uri != null && hasPersistedAccess(uri)
            )
            if (!shouldWrite || uri == null) return@withLock false
            val staging = File.createTempFile("levyra-sync", VAULT_EXTENSION, appContext.cacheDir)
            try {
                staging.outputStream().buffered().use { writeArchive(it) }
                withContext(NonCancellable) {
                    val output = openTruncatingOrOverwriting { mode -> appContext.contentResolver.openOutputStream(uri, mode) }
                        ?: throw IOException("Unable to open the sync file")
                    output.use { target -> staging.inputStream().use { source -> source.copyTo(target) } }
                }
            } finally {
                staging.delete()
            }
            preferences.setVaultSyncFileLastWriteAt(System.currentTimeMillis())
            true
        }
    }

    private suspend fun exportAutomaticToInternal(retentionCount: Int): LevyraBackupResult {
        val directory = File(appContext.filesDir, AUTOMATIC_BACKUP_DIRECTORY)
        if ((!directory.exists() && !directory.mkdirs()) || !directory.isDirectory) {
            throw IOException("Impossibile creare la cartella dei backup automatici")
        }
        val canonicalDirectory = directory.canonicalFile
        val timestamp = System.currentTimeMillis()
        val target = File(canonicalDirectory, "$AUTOMATIC_BACKUP_PREFIX$timestamp$VAULT_EXTENSION")
        val temporary = File(canonicalDirectory, ".$AUTOMATIC_BACKUP_PREFIX$timestamp.tmp")
        checkBackupChild(canonicalDirectory, target)
        checkBackupChild(canonicalDirectory, temporary)
        val result = try {
            val archiveResult = temporary.outputStream().buffered().use { writeArchive(it) }
            if (!temporary.renameTo(target)) throw IOException("Impossibile finalizzare il backup automatico")
            archiveResult
        } finally {
            if (temporary.exists()) temporary.delete()
        }
        runCatching {
            pruneAutomaticBackups(canonicalDirectory, retentionCount.coerceIn(1, MAX_AUTOMATIC_BACKUPS))
        }.onFailure { error ->
            Timber.w(error, "Automatic backup retention cleanup failed")
        }
        preferences.setLastBackupAt(System.currentTimeMillis())
        return result
    }

    fun hasPersistedAccess(uri: Uri): Boolean =
        appContext.contentResolver.persistedUriPermissions.any {
            it.uri == uri && it.isReadPermission && it.isWritePermission
        }

    private suspend fun exportAutomaticToTree(treeUri: Uri, retentionCount: Int): LevyraBackupResult {
        val resolver = appContext.contentResolver
        val name = "$AUTOMATIC_BACKUP_PREFIX${System.currentTimeMillis()}$VAULT_EXTENSION"
        val parentUri = DocumentsContract.buildDocumentUriUsingTree(
            treeUri,
            DocumentsContract.getTreeDocumentId(treeUri)
        )
        val documentUri = DocumentsContract.createDocument(resolver, parentUri, "application/zip", name)
            ?: throw IOException("Impossibile creare il backup nella cartella selezionata")
        val result = try {
            resolver.openOutputStream(documentUri, "w")?.use { writeArchive(it) }
                ?: throw IOException("Impossibile scrivere il backup nella cartella selezionata")
        } catch (error: Throwable) {
            runCatching { DocumentsContract.deleteDocument(resolver, documentUri) }
            throw error
        }
        runCatching {
            pruneSafBackups(treeUri, retentionCount.coerceIn(1, MAX_AUTOMATIC_BACKUPS))
        }.onFailure { error ->
            Timber.w(error, "SAF backup retention cleanup failed")
        }
        preferences.setLastBackupAt(System.currentTimeMillis())
        return result
    }

    private fun pruneSafBackups(treeUri: Uri, retentionCount: Int) {
        val resolver = appContext.contentResolver
        val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(
            treeUri,
            DocumentsContract.getTreeDocumentId(treeUri)
        )
        val candidates = mutableListOf<Pair<String, String>>()
        resolver.query(
            childrenUri,
            arrayOf(DocumentsContract.Document.COLUMN_DOCUMENT_ID, DocumentsContract.Document.COLUMN_DISPLAY_NAME),
            null,
            null,
            null
        )?.use { cursor ->
            val idColumn = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
            val nameColumn = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
            while (cursor.moveToNext()) {
                val displayName = cursor.getString(nameColumn)
                if (isAutomaticBackupName(displayName)) {
                    candidates.add(cursor.getString(idColumn) to displayName)
                }
            }
        }
        candidates
            .sortedByDescending { it.second }
            .drop(retentionCount)
            .forEach { (documentId, _) ->
                val documentUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, documentId)
                runCatching { DocumentsContract.deleteDocument(resolver, documentUri) }
                    .onFailure { error -> Timber.w(error, "Unable to delete SAF backup $documentId") }
            }
    }

    suspend fun inspect(uri: Uri): VaultPreview = withContext(Dispatchers.IO) {
        LevyraVaultOperationMutex.withLock {
            val input = appContext.contentResolver.openInputStream(uri)
                ?: throw IOException("Impossibile leggere il backup")
            input.use { stream ->
                ZipInputStream(stream.buffered()).use { zip ->
                    var totalBytes = 0L
                    var entryCount = 0
                    var manifestBytes: ByteArray? = null
                    var hasLegacyPayload = false
                    val sectionNames = mutableListOf<String>()
                    val seenEntries = mutableSetOf<String>()
                    while (true) {
                        val entry = zip.nextEntry ?: break
                        entryCount += 1
                        if (entryCount > MAX_ZIP_ENTRIES) throw IOException("Backup non valido: troppe voci ZIP")
                        if (entry.isDirectory) throw IOException("Backup non valido: voce ZIP directory")
                        if (!vaultEntryAllowed(entry.name)) throw IOException("Backup non valido: voce ZIP inattesa ${entry.name}")
                        if (!seenEntries.add(entry.name)) throw IOException("Backup non valido: voce duplicata ${entry.name}")
                        when {
                            entry.name == MANIFEST_ENTRY -> manifestBytes = readZipEntry(zip, vaultEntryLimit(entry.name))
                            entry.name == LEGACY_PAYLOAD_ENTRY -> hasLegacyPayload = true
                            else -> sectionNames.add(entry.name)
                        }
                        totalBytes += if (entry.name == MANIFEST_ENTRY) {
                            (manifestBytes?.size ?: 0).toLong()
                        } else {
                            countZipEntry(zip, vaultEntryLimit(entry.name))
                        }
                        if (totalBytes > MAX_TOTAL_BYTES) throw IOException("Backup troppo grande")
                        zip.closeEntry()
                    }
                    val manifest = manifestBytes?.let { bytes ->
                        runCatching { JSONObject(bytes.toString(Charsets.UTF_8)) }.getOrNull()
                    }
                    val vaultCompatible = manifest != null &&
                        manifest.optInt("formatVersion", 0) == FORMAT_VERSION &&
                        manifest.optString("platform", "").equals(PLATFORM, ignoreCase = true) &&
                        manifest.optInt("databaseVersion", 0) <= LEVYRA_DATABASE_VERSION &&
                        vaultStructureCompatible(sectionNames)
                    val legacyCompatible = hasLegacyPayload &&
                        manifest?.optInt("schemaVersion", 0) == LEGACY_SCHEMA_VERSION
                    VaultPreview(
                        createdAt = manifest?.optLong("createdAt", 0L) ?: 0L,
                        appVersion = manifest?.optString("appVersion", "").orEmpty(),
                        databaseVersion = manifest?.optInt("databaseVersion", 0) ?: 0,
                        formatVersion = manifest?.optInt("formatVersion", 0) ?: 0,
                        platform = manifest?.optString("platform", "").orEmpty(),
                        sizeBytes = totalBytes,
                        sections = if (legacyCompatible) listOf(LEGACY_PAYLOAD_ENTRY) else sectionNames,
                        compatible = vaultCompatible || legacyCompatible
                    )
                }
            }
        }
    }

    suspend fun restoreFrom(uri: Uri): LevyraBackupResult = withContext(Dispatchers.IO) {
        LevyraVaultOperationMutex.withLock {
            val entries = readArchiveEntries(uri)
            val target = if (entries.containsKey(LEGACY_PAYLOAD_ENTRY)) {
                legacySnapshot(entries)
            } else {
                vaultSnapshot(entries)
            }
            val stagedFonts = target.lyricsFonts?.let { lyricsFontLibrary.stageRestore(it) }
            try {
                val rollback = currentSnapshot()
                val retainedOfflineAudio = database.downloadedTracksDao().all().filter { isOfflineAudioStoreUri(it.uri) }
                val downloads = reconcileDownloadedTracks(target.downloads, scanLevyraDownloads() + retainedOfflineAudio, ::downloadUriReadable)
                try {
                    applySnapshot(target, downloads)
                    stagedFonts?.let { lyricsFontLibrary.commitRestore(it) }
                } catch (restoreError: Throwable) {
                    withContext(NonCancellable) {
                        try {
                            applySnapshot(rollback, rollback.downloads)
                        } catch (rollbackError: Throwable) {
                            restoreError.addSuppressed(rollbackError)
                        }
                    }
                    throw restoreError
                }
            } finally {
                stagedFonts?.let(lyricsFontLibrary::discardRestore)
            }
            LevyraBackupResult("Ripristino completato", "")
        }
    }

    private suspend fun writeArchive(output: OutputStream): LevyraBackupResult {
        val sections = linkedMapOf<String, SectionInfo>()
        ZipOutputStream(output.buffered()).use { zip ->
            val playlistSyncs = database.playlistSyncDao().all()
            val playlistEntities = database.playlistDao().allPlaylists()
            val customCoverPlaylists = playlistEntities.filter { it.coverMode == PlaylistCoverMode.CUSTOM.name }
            if (customCoverPlaylists.size > MAX_PLAYLIST_COVER_ENTRIES) {
                throw IOException("Playlist cover backup is too large")
            }
            val coverEntries = linkedMapOf<String, String>()
            var coverBytesTotal = 0L
            customCoverPlaylists.forEach { playlist ->
                val bytes = playlistCoverStore.readBackup(playlist.coverUrl)
                    ?: throw IOException("Custom playlist cover is missing or unreadable: ${playlist.id}")
                coverBytesTotal += bytes.size.toLong()
                if (coverBytesTotal > MAX_PLAYLIST_COVER_TOTAL_BYTES) {
                    throw IOException("Playlist cover backup is too large")
                }
                val name = playlistCoverBackupEntry(playlist.id)
                sections[name] = writeBinarySection(zip, name, bytes)
                coverEntries[playlist.id] = name
            }
            val fontItems = lyricsFontLibrary.backupItems(MAX_TOTAL_BYTES - coverBytesTotal - DATA_SECTIONS_RESERVE_BYTES)
            fontItems.forEach { item ->
                val name = lyricsFontBackupEntry(item.entry.id, item.entry.format)
                sections[name] = writeBinarySection(zip, name, item.bytes)
            }
            sections[LYRICS_FONTS_ENTRY] = writeJsonSection(zip, LYRICS_FONTS_ENTRY) { writer ->
                writeJsonArray(writer, fontItems) { lyricsFontEntryToJson(it.entry).toString() }
            }
            sections[FAVORITES_ENTRY] = writeJsonSection(zip, FAVORITES_ENTRY) { writer ->
                val favorites = database.favoriteTracksDao().all().map { it.toTrack() }
                writeJsonArray(writer, favorites) { TrackJson.toJson(it).toString() }
            }
            sections[FOLLOWED_ARTISTS_ENTRY] = writeJsonSection(zip, FOLLOWED_ARTISTS_ENTRY) { writer ->
                writeJsonArray(writer, followedArtistsStore.load()) { followedArtistToJson(it).toString() }
            }
            sections[SAVED_PLAYLISTS_ENTRY] = writeJsonSection(zip, SAVED_PLAYLISTS_ENTRY) { writer ->
                writeJsonArray(writer, savedPlaylistsStore.load()) { savedPlaylistToJson(it).toString() }
            }
            sections[PLAYLIST_SYNC_ENTRY] = writeJsonSection(zip, PLAYLIST_SYNC_ENTRY) { writer ->
                writeJsonArray(writer, playlistSyncs) { playlistSyncToJson(it).toString() }
            }
            sections[PLAYLISTS_ENTRY] = writeJsonSection(zip, PLAYLISTS_ENTRY) { writer ->
                writer.write("[")
                playlistEntities.forEachIndexed { index, playlist ->
                    if (index > 0) writer.write(",")
                    val tracks = database.playlistDao().tracksOf(playlist.id)
                    val customCover = coverEntries[playlist.id]
                    val coverMode = if (customCover != null) PlaylistCoverMode.CUSTOM else PlaylistCoverMode.AUTO
                    val coverUrl = if (coverMode == PlaylistCoverMode.AUTO && playlist.coverMode == PlaylistCoverMode.CUSTOM.name) {
                        tracks.firstNotNullOfOrNull { track ->
                            track.largeThumbnailUrl.ifBlank { track.thumbnailUrl }.takeIf(String::isNotBlank)
                        }.orEmpty()
                    } else {
                        playlist.coverUrl
                    }
                    val json = JSONObject()
                        .put("id", playlist.id)
                        .put("name", playlist.name)
                        .put("coverUrl", coverUrl)
                        .put("coverMode", coverMode.name)
                        .put("coverEntry", customCover.orEmpty())
                        .put("createdAt", playlist.createdAt)
                        .put("updatedAt", playlist.updatedAt)
                        .put("hidden", playlist.hidden)
                        .put("tagIds", JSONArray(tagsDao.tagIdsOf(playlist.id)))
                        .put("tracks", JSONArray().apply { tracks.forEach { put(TrackJson.toJson(it.toTrack())) } })
                        .put(
                            "albums",
                            JSONArray().apply {
                                playlistAlbumBackups(tracks, database.playlistDao().albumsOf(playlist.id))
                                    .forEach { put(PlaylistAlbumBackupJson.toJson(it)) }
                            }
                        )
                        .toString()
                    writer.write(json)
                }
                writer.write("]")
            }
            sections[ORGANIZATION_ENTRY] = writeJsonSection(zip, ORGANIZATION_ENTRY) { writer ->
                writer.write(organizationToJson(tagsDao.allTags(), excludedArtistsStore.load()).toString())
            }
            sections[HISTORY_ENTRY] = writeJsonSection(zip, HISTORY_ENTRY) { writer ->
                writeJsonArray(writer, database.listenEventsDao().all()) { listenEventToJson(it).toString() }
            }
            sections[DOWNLOADS_ENTRY] = writeJsonSection(zip, DOWNLOADS_ENTRY) { writer ->
                writeJsonArray(writer, database.downloadedTracksDao().all()) { downloadToJson(it).toString() }
            }
            sections[SETTINGS_ENTRY] = writeJsonSection(zip, SETTINGS_ENTRY) { writer ->
                writer.write(settingsToJson(preferences.snapshot()).toString())
            }
            sections[QUEUE_ENTRY] = writeJsonSection(zip, QUEUE_ENTRY) { writer ->
                val queue = currentQueueBackup()
                val activeId = queue.spaces.firstOrNull { it.isActive }?.id
                val itemsBySpace = queue.items.groupBy { it.spaceId }
                val statesBySpace = queue.states.associateBy { it.spaceId }
                writer.write("{\"items\":")
                writeJsonArray(writer, itemsBySpace[activeId].orEmpty()) { queueItemToJson(it).toString() }
                writer.write(",\"state\":")
                writer.write(activeId?.let(statesBySpace::get)?.let(::queueStateToJson)?.toString() ?: "null")
                writer.write(",\"spaces\":")
                writeJsonArray(writer, queue.spaces) { space ->
                    queueSpaceToJson(space)
                        .put("items", JSONArray(itemsBySpace[space.id].orEmpty().map(::queueItemToJson)))
                        .put("state", statesBySpace[space.id]?.let(::queueStateToJson) ?: JSONObject.NULL)
                        .toString()
                }
                writer.write("}")
            }
            val manifest = JSONObject()
                .put("formatVersion", FORMAT_VERSION)
                .put("appVersion", BuildConfig.VERSION_NAME)
                .put("platform", PLATFORM)
                .put("databaseVersion", LEVYRA_DATABASE_VERSION)
                .put("createdAt", System.currentTimeMillis())
                .put("sections", JSONObject().apply {
                    sections.forEach { (name, info) ->
                        put(name, JSONObject().put("sha256", info.sha256).put("bytes", info.bytes))
                    }
                })
            sections[MANIFEST_ENTRY] = writeJsonSection(zip, MANIFEST_ENTRY) { writer ->
                writer.write(manifest.toString())
            }
        }
        return writeArchiveResult(combinedChecksum(sections))
    }

    private fun writeArchiveResult(checksum: String): LevyraBackupResult =
        LevyraBackupResult("Backup completato", checksum)

    private suspend fun writeJsonSection(
        zip: ZipOutputStream,
        name: String,
        write: suspend (OutputStreamWriter) -> Unit
    ): SectionInfo {
        zip.putNextEntry(ZipEntry(name))
        val digest = MessageDigest.getInstance("SHA-256")
        val counter = ByteCounterOutputStream(zip)
        val digestStream = DigestOutputStream(counter, digest)
        val writer = OutputStreamWriter(digestStream, Charsets.UTF_8)
        write(writer)
        writer.flush()
        zip.closeEntry()
        return SectionInfo(sha256Hex(digest.digest()), counter.count)
    }

    private fun writeBinarySection(zip: ZipOutputStream, name: String, bytes: ByteArray): SectionInfo {
        zip.putNextEntry(ZipEntry(name))
        val digest = MessageDigest.getInstance("SHA-256")
        val counter = ByteCounterOutputStream(zip)
        val output = DigestOutputStream(counter, digest)
        output.write(bytes)
        output.flush()
        zip.closeEntry()
        return SectionInfo(sha256Hex(digest.digest()), counter.count)
    }

    private fun <T> writeJsonArray(writer: OutputStreamWriter, items: List<T>, encode: (T) -> String) {
        writer.write("[")
        items.forEachIndexed { index, item ->
            if (index > 0) writer.write(",")
            writer.write(encode(item))
        }
        writer.write("]")
    }

    private fun readArchiveEntries(uri: Uri): Map<String, ByteArray> {
        val input = appContext.contentResolver.openInputStream(uri)
            ?: throw IOException("Impossibile leggere il backup")
        val entries = mutableMapOf<String, ByteArray>()
        input.use { stream ->
            ZipInputStream(stream.buffered()).use { zip ->
                var totalBytes = 0L
                var entryCount = 0
                var coverEntryCount = 0
                var coverBytesTotal = 0L
                while (true) {
                    val entry = zip.nextEntry ?: break
                    entryCount += 1
                    if (entryCount > MAX_ZIP_ENTRIES) throw IOException("Backup non valido: troppe voci ZIP")
                    if (entry.isDirectory) throw IOException("Backup non valido: voce ZIP directory")
                    if (!vaultEntryAllowed(entry.name)) throw IOException("Backup non valido: voce ZIP inattesa ${entry.name}")
                    if (entries.containsKey(entry.name)) throw IOException("Backup non valido: voce duplicata ${entry.name}")
                    val isPlaylistCover = playlistCoverBackupEntryAllowed(entry.name)
                    if (isPlaylistCover) {
                        coverEntryCount += 1
                        if (coverEntryCount > MAX_PLAYLIST_COVER_ENTRIES) throw IOException("Backup non valido: troppe cover playlist")
                    }
                    val entryLimit = vaultEntryLimit(entry.name)
                    if (entry.size > entryLimit) throw IOException("Backup troppo grande")
                    val bytes = readZipEntry(zip, entryLimit)
                    if (isPlaylistCover) {
                        coverBytesTotal += bytes.size.toLong()
                        if (coverBytesTotal > MAX_PLAYLIST_COVER_TOTAL_BYTES) throw IOException("Backup non valido: cover playlist troppo grandi")
                    }
                    totalBytes += bytes.size
                    if (totalBytes > MAX_TOTAL_BYTES) throw IOException("Backup troppo grande")
                    entries[entry.name] = bytes
                    zip.closeEntry()
                }
            }
        }
        return entries
    }

    private suspend fun vaultSnapshot(entries: Map<String, ByteArray>): VaultSnapshot {
        val manifestBytes = entries[MANIFEST_ENTRY] ?: throw IOException("Manifest del backup mancante")
        val manifest = JSONObject(manifestBytes.toString(Charsets.UTF_8))
        val format = manifest.optInt("formatVersion", 0)
        if (format != FORMAT_VERSION) throw IOException("Versione Vault non supportata: $format")
        if (!manifest.optString("platform", "").equals(PLATFORM, ignoreCase = true)) {
            throw IOException("Backup creato per un'altra piattaforma")
        }
        val databaseVersion = manifest.optInt("databaseVersion", 0)
        if (databaseVersion > LEVYRA_DATABASE_VERSION) {
            throw IOException("Backup creato da una versione più recente dell'app")
        }
        val missing = missingRequiredVaultSections(entries.keys)
        if (missing.isNotEmpty()) {
            throw IOException("Backup non valido: sezioni mancanti ${missing.sorted().joinToString(", ")}")
        }
        validateSectionChecksums(entries, manifest)
        val settingsBytes = entries[SETTINGS_ENTRY] ?: throw IOException("Dati impostazioni del backup mancanti")
        val settingsJson = JSONObject(settingsBytes.toString(Charsets.UTF_8))
        val queueJson = entries[QUEUE_ENTRY].toJsonObject()
        return VaultSnapshot(
            settings = parseSettings(settingsJson),
            favorites = entries[FAVORITES_ENTRY].toJsonArray().toTrackList(),
            followedArtists = parseFollowedArtists(entries[FOLLOWED_ARTISTS_ENTRY].toJsonArray()),
            savedPlaylists = entries[SAVED_PLAYLISTS_ENTRY]?.let { parseSavedPlaylists(it.toJsonArray()) },
            playlistSyncs = entries[PLAYLIST_SYNC_ENTRY]?.toJsonArray(),
            excludedArtists = parseExcludedArtists(entries[ORGANIZATION_ENTRY].toJsonObject()),
            playlistTags = parsePlaylistTags(entries[ORGANIZATION_ENTRY].toJsonObject()),
            playlists = parsePlaylists(entries[PLAYLISTS_ENTRY].toJsonArray(), entries),
            history = parseHistory(entries[HISTORY_ENTRY].toJsonArray()),
            downloads = parseDownloads(entries[DOWNLOADS_ENTRY].toJsonArray()),
            queue = parseQueueBackup(queueJson),
            lyricsFonts = entries[LYRICS_FONTS_ENTRY]?.toJsonArray()?.let { parseLyricsFontBackup(it, entries) }
        )
    }

    private suspend fun legacySnapshot(entries: Map<String, ByteArray>): VaultSnapshot {
        val manifestBytes = entries[MANIFEST_ENTRY] ?: throw IOException("Manifest del backup mancante")
        val payloadBytes = entries[LEGACY_PAYLOAD_ENTRY] ?: throw IOException("Dati del backup mancanti")
        val manifest = JSONObject(manifestBytes.toString(Charsets.UTF_8))
        val schema = manifest.optInt("schemaVersion", 0)
        if (schema != LEGACY_SCHEMA_VERSION) throw IOException("Versione backup non supportata: $schema")
        val expected = manifest.optString("payloadSha256")
        val actual = sha256Hex(MessageDigest.getInstance("SHA-256").digest(payloadBytes))
        if (expected.isBlank() || !expected.equals(actual, ignoreCase = true)) {
            throw IOException("Backup danneggiato: checksum non valido")
        }
        val root = JSONObject(payloadBytes.toString(Charsets.UTF_8))
        val queue = root.optJSONObject("queue")
        return VaultSnapshot(
            settings = parseSettings(root.optJSONObject("settings") ?: JSONObject()),
            favorites = root.optJSONArray("favorites").toTrackList(),
            followedArtists = parseFollowedArtists(root.optJSONArray("followedArtists")),
            savedPlaylists = null,
            excludedArtists = emptyList(),
            playlistTags = emptyList(),
            playlists = parsePlaylists(root.optJSONArray("playlists") ?: JSONArray()),
            history = parseHistory(root.optJSONArray("history")),
            downloads = emptyList(),
            queue = parseQueueBackup(queue)
        )
    }

    private fun validateSectionChecksums(entries: Map<String, ByteArray>, manifest: JSONObject) {
        val sections = manifest.optJSONObject("sections") ?: throw IOException("Backup non valido: sezioni mancanti")
        for ((name, bytes) in entries) {
            if (name == MANIFEST_ENTRY) continue
            val section = sections.optJSONObject(name) ?: throw IOException("Backup non valido: sezione sconosciuta $name")
            val expected = section.optString("sha256")
            val declaredBytes = section.optLong("bytes", -1L)
            if (declaredBytes >= 0L && declaredBytes != bytes.size.toLong()) {
                throw IOException("Backup non valido: dimensione errata per $name")
            }
            val actual = sha256Hex(MessageDigest.getInstance("SHA-256").digest(bytes))
            if (expected.isBlank() || !expected.equals(actual, ignoreCase = true)) {
                throw IOException("Backup danneggiato: checksum non valido per $name")
            }
        }
    }

    private suspend fun currentSnapshot(): VaultSnapshot {
        val snapshot = preferences.snapshot()
        val playlistSyncs = database.playlistSyncDao().all()
        val playlists = database.playlistDao().allPlaylists().map { playlist ->
            val trackRows = database.playlistDao().tracksOf(playlist.id)
            val tracks = trackRows.map { it.toTrack() }
            val requestedMode = PlaylistCoverMode.from(playlist.coverMode)
            val coverBytes = if (requestedMode == PlaylistCoverMode.CUSTOM) {
                playlistCoverStore.readBackup(playlist.coverUrl)
            } else {
                null
            }
            val mode = if (coverBytes != null) PlaylistCoverMode.CUSTOM else PlaylistCoverMode.AUTO
            val coverUrl = if (mode == PlaylistCoverMode.AUTO && requestedMode == PlaylistCoverMode.CUSTOM) {
                tracks.firstNotNullOfOrNull { track ->
                    track.largeThumbnailUrl.ifBlank { track.thumbnailUrl }.takeIf(String::isNotBlank)
                }.orEmpty()
            } else {
                playlist.coverUrl
            }
            PlaylistBackup(
                id = playlist.id,
                name = playlist.name,
                coverUrl = coverUrl,
                coverMode = mode,
                coverBytes = coverBytes,
                createdAt = playlist.createdAt,
                updatedAt = playlist.updatedAt,
                hidden = playlist.hidden,
                tagIds = tagsDao.tagIdsOf(playlist.id),
                tracks = tracks,
                albums = playlistAlbumBackups(trackRows, database.playlistDao().albumsOf(playlist.id))
            )
        }
        return VaultSnapshot(
            settings = snapshot,
            favorites = database.favoriteTracksDao().all().map { it.toTrack() },
            followedArtists = followedArtistsStore.load(),
            savedPlaylists = savedPlaylistsStore.load(),
            playlistSyncs = JSONArray().also { array -> playlistSyncs.forEach { array.put(playlistSyncToJson(it)) } },
            excludedArtists = excludedArtistsStore.load(),
            playlistTags = tagsDao.allTags().map(::toPlaylistTag),
            playlists = playlists,
            history = database.listenEventsDao().all(),
            downloads = database.downloadedTracksDao().all(),
            queue = currentQueueBackup()
        )
    }

    private suspend fun applySnapshot(payload: VaultSnapshot, downloads: List<DownloadEntity>) {
        val restoredSettings = payload.settings.copy(
            downloadSettings = payload.settings.downloadSettings.copy(
                destinationTreeUri = restorableDownloadDestinationTreeUri(
                    payload.settings.downloadSettings.destinationTreeUri
                ) { rawUri -> DownloadFolderAccess.canWrite(appContext, rawUri) }
            )
        )
        preferences.restoreSnapshot(restoredSettings)
        followedArtistsStore.saveDurable(payload.followedArtists)
        payload.savedPlaylists?.let { savedPlaylistsStore.replaceAll(it) }
        excludedArtistsStore.replaceAll(payload.excludedArtists)
        val now = System.currentTimeMillis()
        val restoredCoverReferences = hashSetOf<String>()
        favoritesStoreMutationMutex.withLock {
            database.withTransaction {
                database.favoriteTracksDao().replaceAll(payload.favorites.mapIndexed { index, track -> track.toFavoriteTrackEntity(now - index) })
                restorePlaylists(payload.playlists, restoredCoverReferences)
                restorePlaylistTags(payload.playlistTags, payload.playlists)
                payload.playlistSyncs?.let { links ->
                    database.playlistSyncDao().replaceAll(parsePlaylistSyncs(links, payload.playlists.mapTo(hashSetOf()) { it.id }))
                }
                database.listenEventsDao().replaceAll(payload.history)
                database.downloadedTracksDao().replaceAll(downloads)
                restoreQueue(payload.queue)
            }
            invalidateFavoriteTimestampSnapshots()
        }
        playlistCoverStore.prune(restoredCoverReferences)
        AutomaticBackupScheduler.schedule(appContext, restoredSettings.backupSettings)
        SmartOfflineScheduler.schedule(appContext, restoredSettings.smartOfflineSettings)
        com.luc4n3x.levyra.player.GentleWakeScheduler.apply(appContext, restoredSettings.gentleWakeSettings)
    }

    private fun scanLevyraDownloads(): List<DownloadEntity> {
        val resolver = appContext.contentResolver
        val scoped = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q
        val collection = if (scoped) {
            MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        } else {
            MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
        }
        val projection = arrayOf(
            MediaStore.Audio.Media._ID,
            MediaStore.MediaColumns.DISPLAY_NAME,
            MediaStore.MediaColumns.MIME_TYPE,
            MediaStore.Audio.Media.TITLE,
            MediaStore.Audio.Media.ARTIST,
            MediaStore.Audio.Media.ALBUM,
            MediaStore.Audio.Media.DURATION,
            MediaStore.MediaColumns.DATE_ADDED
        )
        val selection = if (scoped) {
            "${MediaStore.MediaColumns.RELATIVE_PATH} LIKE ? AND ${MediaStore.MediaColumns.SIZE} > 0 AND ${MediaStore.MediaColumns.IS_PENDING} = 0"
        } else {
            "${MediaStore.MediaColumns.DATA} LIKE ? AND ${MediaStore.MediaColumns.SIZE} > 0"
        }
        val path = if (scoped) {
            "${Environment.DIRECTORY_MUSIC}/Levyra/%"
        } else {
            "%${File.separator}${Environment.DIRECTORY_MUSIC}${File.separator}Levyra${File.separator}%"
        }
        return runCatching {
            resolver.query(collection, projection, selection, arrayOf(path), null)?.use { cursor ->
                val id = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
                val fileName = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.DISPLAY_NAME)
                val mimeType = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.MIME_TYPE)
                val title = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
                val artist = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
                val album = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
                val duration = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
                val savedAt = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.DATE_ADDED)
                buildList {
                    while (cursor.moveToNext()) {
                        val name = cursor.getString(fileName).orEmpty()
                        val mediaTitle = cursor.getString(title)?.takeUnless { it.isBlank() || it == MediaStore.UNKNOWN_STRING }
                            ?: name.substringBeforeLast('.').ifBlank { "Levyra Track" }
                        add(
                            DownloadEntity(
                                trackId = "",
                                title = mediaTitle,
                                artist = cursor.getString(artist).orEmpty().takeUnless { it == MediaStore.UNKNOWN_STRING }.orEmpty(),
                                album = cursor.getString(album).orEmpty().takeUnless { it == MediaStore.UNKNOWN_STRING }.orEmpty(),
                                durationMs = cursor.getLong(duration).coerceAtLeast(0L),
                                fileName = name,
                                uri = ContentUris.withAppendedId(collection, cursor.getLong(id)).toString(),
                                mimeType = cursor.getString(mimeType).orEmpty(),
                                embeddedMetadata = false,
                                downloadPreset = "",
                                downloadQuality = "",
                                savedAt = (cursor.getLong(savedAt) * 1_000L).coerceAtLeast(0L)
                            )
                        )
                    }
                }
            }.orEmpty()
        }.onFailure { error ->
            Timber.w(error, "Offline MediaStore reconciliation failed")
        }.getOrDefault(emptyList())
    }

    private fun downloadUriReadable(rawUri: String): Boolean {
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

    private suspend fun restorePlaylists(playlists: List<PlaylistBackup>, restoredCoverReferences: MutableSet<String>) {
        val dao = database.playlistDao()
        dao.clearAll()
        playlists.forEach { playlist ->
            if (playlist.id.isBlank()) return@forEach
            val coverReference = if (playlist.coverMode == PlaylistCoverMode.CUSTOM) {
                val bytes = playlist.coverBytes ?: throw IOException("Backup cover missing for playlist ${playlist.id}")
                playlistCoverStore.restore(playlist.id, bytes).also(restoredCoverReferences::add)
            } else {
                playlist.coverUrl
            }
            dao.upsertPlaylist(
                PlaylistEntity(
                    playlist.id,
                    playlist.name.ifBlank { "Playlist" },
                    coverReference,
                    playlist.createdAt,
                    playlist.updatedAt,
                    playlist.hidden,
                    playlist.coverMode.name
                )
            )
            val layout = restoredPlaylistLayout(playlist.tracks.size, playlist.albums.map { it.slot })
            if (playlist.tracks.isNotEmpty()) {
                dao.insertTracks(
                    playlist.tracks.mapIndexed { index, track ->
                        track.toPlaylistTrackEntity(playlist.id, layout.trackPositions[index], playlist.createdAt + index)
                    }
                )
            }
            if (playlist.albums.isNotEmpty()) {
                dao.insertAlbums(
                    playlist.albums.mapIndexed { index, entry ->
                        entry.album.toPlaylistAlbumEntity(
                            playlistId = playlist.id,
                            entryId = entry.entryId,
                            position = layout.albumPositions[index],
                            tracks = entry.tracks,
                            addedAt = entry.addedAt
                        )
                    }
                )
            }
        }
    }

    private fun playlistAlbumBackups(
        tracks: List<com.luc4n3x.levyra.data.local.PlaylistTrackEntity>,
        albums: List<PlaylistAlbumEntity>
    ): List<PlaylistAlbumBackup> {
        if (albums.isEmpty()) return emptyList()
        val slots = layoutSlots(tracks, albums)
        val slotByEntry = slots.withIndex().filter { it.value.isAlbum }.associate { it.value.entryId to it.index }
        return albums.mapNotNull { album ->
            val albumTracks = decodePlaylistAlbumTracks(album.tracksJson)
            if (albumTracks.isEmpty()) return@mapNotNull null
            PlaylistAlbumBackup(
                entryId = album.entryId,
                slot = slotByEntry[album.entryId] ?: slots.size,
                album = album.toAlbumHit(),
                tracks = albumTracks,
                addedAt = album.addedAt
            )
        }
    }

    private suspend fun restorePlaylistTags(tags: List<PlaylistTag>, playlists: List<PlaylistBackup>) {
        val now = System.currentTimeMillis()
        val tagRows = tags
            .filter { it.id.isNotBlank() && it.normalizedName.isNotBlank() }
            .distinctBy { it.normalizedName }
            .map {
                PlaylistTagEntity(
                    id = it.id,
                    name = it.name.ifBlank { it.normalizedName },
                    normalizedName = it.normalizedName,
                    createdAt = if (it.createdAt > 0L) it.createdAt else now
                )
            }
        val knownTagIds = tagRows.mapTo(hashSetOf()) { it.id }
        val linkRows = playlists.flatMap { playlist ->
            playlist.tagIds.distinct()
                .filter { it in knownTagIds }
                .take(PLAYLIST_TAG_MAX_PER_PLAYLIST)
                .map { PlaylistTagLinkEntity(playlistId = playlist.id, tagId = it, assignedAt = now) }
        }
        tagsDao.replaceAll(tagRows, linkRows)
    }

    private fun toPlaylistTag(entity: PlaylistTagEntity): PlaylistTag = PlaylistTag(
        id = entity.id,
        name = entity.name,
        normalizedName = entity.normalizedName,
        createdAt = entity.createdAt
    )

    private fun organizationToJson(
        tags: List<PlaylistTagEntity>,
        excluded: List<ExcludedArtist>
    ): JSONObject = JSONObject()
        .put(
            "tags",
            JSONArray().apply {
                tags.forEach { tag ->
                    put(
                        JSONObject()
                            .put("id", tag.id)
                            .put("name", tag.name)
                            .put("normalizedName", tag.normalizedName)
                            .put("createdAt", tag.createdAt)
                    )
                }
            }
        )
        .put(
            "excludedArtists",
            JSONArray().apply {
                excluded.forEach { artist ->
                    put(
                        JSONObject()
                            .put("browseId", artist.browseId)
                            .put("name", artist.name)
                            .put("excludedAt", artist.excludedAt)
                    )
                }
            }
        )

    private fun parsePlaylistTags(json: JSONObject?): List<PlaylistTag> {
        val array = json?.optJSONArray("tags") ?: return emptyList()
        return buildList {
            for (index in 0 until array.length()) {
                val item = array.optJSONObject(index) ?: continue
                val id = item.optString("id").trim()
                val name = item.optString("name").trim()
                val normalized = item.optString("normalizedName").trim()
                    .ifBlank { normalizePlaylistTagName(name) }
                if (id.isBlank() || normalized.isBlank()) continue
                add(
                    PlaylistTag(
                        id = id,
                        name = name.ifBlank { normalized },
                        normalizedName = normalized,
                        createdAt = item.optLong("createdAt", 0L)
                    )
                )
            }
        }
    }

    private fun parseExcludedArtists(json: JSONObject?): List<ExcludedArtist> {
        val array = json?.optJSONArray("excludedArtists") ?: return emptyList()
        return buildList {
            for (index in 0 until array.length()) {
                val item = array.optJSONObject(index) ?: continue
                val name = item.optString("name").trim()
                val browseId = item.optString("browseId").trim()
                if (!isExcludableArtist(browseId, name)) continue
                add(ExcludedArtist(browseId, name, item.optLong("excludedAt", 0L)))
            }
        }
    }

    private fun JSONArray?.toStringList(): List<String> {
        if (this == null) return emptyList()
        return buildList {
            for (index in 0 until length()) {
                val value = optString(index).trim()
                if (value.isNotEmpty()) add(value)
            }
        }
    }

    private suspend fun currentQueueBackup(): QueueBackup {
        val dao = database.playbackQueueDao()
        return QueueBackup(spaces = dao.spaces(), items = dao.allItems(), states = dao.allStates())
    }

    private suspend fun restoreQueue(queue: QueueBackup) {
        database.playbackQueueDao().replaceAllSpaces(queue.spaces, queue.items, queue.states)
    }

    private fun queueItemToJson(item: PlaybackQueueItemEntity): JSONObject = JSONObject()
        .put("position", item.position)
        .put("payload", item.payload)
        .put("identity", item.identity)

    private fun queueSpaceToJson(space: QueueSpaceEntity): JSONObject = JSONObject()
        .put("id", space.id)
        .put("name", space.name)
        .put("createdAt", space.createdAt)
        .put("updatedAt", space.updatedAt)
        .put("lastActiveAt", space.lastActiveAt)
        .put("isActive", space.isActive)
        .put("trackCount", space.trackCount)
        .put("durationMs", space.durationMs)
        .put("artworkUrls", space.artworkUrls)

    private fun parseQueueBackup(json: JSONObject?): QueueBackup {
        if (json == null) return QueueBackup.EMPTY
        val spacesArray = json.optJSONArray("spaces")
        if (spacesArray == null) {
            val state = parseQueueState(json.optJSONObject("state"), DEFAULT_QUEUE_SPACE_ID) ?: return QueueBackup.EMPTY
            val items = parseQueueItems(json.optJSONArray("items"), DEFAULT_QUEUE_SPACE_ID)
            val now = System.currentTimeMillis()
            val space = QueueSpaceEntity(
                id = DEFAULT_QUEUE_SPACE_ID,
                name = "",
                createdAt = now,
                updatedAt = state.updatedAt.takeIf { it > 0L } ?: now,
                lastActiveAt = now,
                isActive = true,
                trackCount = items.size,
                durationMs = 0L,
                artworkUrls = ""
            )
            return QueueBackup(listOf(space), items, listOf(state))
        }
        val spaces = ArrayList<QueueSpaceEntity>()
        val items = ArrayList<PlaybackQueueItemEntity>()
        val states = ArrayList<PlaybackQueueStateEntity>()
        for (index in 0 until spacesArray.length()) {
            val spaceJson = spacesArray.optJSONObject(index) ?: continue
            val id = spaceJson.optString("id").trim()
            if (id.isEmpty() || spaces.any { it.id == id }) continue
            val spaceItems = parseQueueItems(spaceJson.optJSONArray("items"), id)
            spaces += QueueSpaceEntity(
                id = id,
                name = spaceJson.optString("name"),
                createdAt = spaceJson.optLong("createdAt"),
                updatedAt = spaceJson.optLong("updatedAt"),
                lastActiveAt = spaceJson.optLong("lastActiveAt"),
                isActive = spaceJson.optBoolean("isActive"),
                trackCount = spaceItems.size,
                durationMs = spaceJson.optLong("durationMs").coerceAtLeast(0L),
                artworkUrls = spaceJson.optString("artworkUrls")
            )
            items += spaceItems
            parseQueueState(spaceJson.optJSONObject("state"), id)?.let(states::add)
        }
        return QueueBackup(normalizeRestoredQueueSpaces(spaces), items, states)
    }

    private fun parseQueueItems(itemsArray: JSONArray?, spaceId: String): List<PlaybackQueueItemEntity> {
        if (itemsArray == null) return emptyList()
        return buildList {
            for (index in 0 until itemsArray.length()) {
                val item = itemsArray.optJSONObject(index) ?: continue
                add(
                    PlaybackQueueItemEntity(
                        spaceId = spaceId,
                        position = item.optInt("position"),
                        payload = item.optString("payload"),
                        identity = item.optString("identity")
                    )
                )
            }
        }.distinctBy { it.position }
    }

    private fun parseQueueState(stateJson: JSONObject?, spaceId: String): PlaybackQueueStateEntity? {
        if (stateJson == null) return null
        return PlaybackQueueStateEntity(
            spaceId = spaceId,
            currentIndex = stateJson.optInt("currentIndex", -1),
            positionMs = stateJson.optLong("positionMs"),
            shuffleEnabled = stateJson.optBoolean("shuffleEnabled"),
            shuffleOrder = stateJson.optString("shuffleOrder"),
            shuffleCursor = stateJson.optInt("shuffleCursor", -1),
            history = stateJson.optString("history"),
            repeatMode = stateJson.optString("repeatMode", "Off"),
            radioEnabled = stateJson.optBoolean("radioEnabled", true),
            generation = stateJson.optLong("generation"),
            updatedAt = stateJson.optLong("updatedAt")
        )
    }

    private fun parsePlaylists(
        array: JSONArray?,
        archiveEntries: Map<String, ByteArray> = emptyMap()
    ): List<PlaylistBackup> {
        if (array == null) return emptyList()
        return buildList {
            for (index in 0 until array.length()) {
                val json = array.optJSONObject(index) ?: continue
                val id = json.optString("id").trim()
                if (id.isBlank()) continue
                val createdAt = json.optLong("createdAt", System.currentTimeMillis())
                val updatedAt = json.optLong("updatedAt", createdAt)
                val coverMode = PlaylistCoverMode.from(json.optString("coverMode"))
                val coverEntry = json.optString("coverEntry")
                val coverBytes = if (coverMode == PlaylistCoverMode.CUSTOM) {
                    if (!playlistCoverBackupEntryAllowed(coverEntry)) throw IOException("Invalid playlist cover entry")
                    archiveEntries[coverEntry]?.takeIf(::playlistCoverPayloadAccepted)
                        ?: throw IOException("Invalid playlist cover payload")
                } else {
                    null
                }
                add(
                    PlaylistBackup(
                        id = id,
                        name = json.optString("name", "Playlist"),
                        coverUrl = json.optString("coverUrl"),
                        coverMode = coverMode,
                        coverBytes = coverBytes,
                        createdAt = createdAt,
                        updatedAt = updatedAt,
                        hidden = json.optBoolean("hidden", false),
                        tagIds = json.optJSONArray("tagIds").toStringList(),
                        tracks = json.optJSONArray("tracks").toTrackList(),
                        albums = PlaylistAlbumBackupJson.parseArray(json.optJSONArray("albums"), createdAt)
                    )
                )
            }
        }
    }

    private fun settingsToJson(snapshot: LevyraPreferencesSnapshot): JSONObject {
        return JSONObject()
            .put("onboarded", snapshot.onboarded)
            .put("tastes", JSONArray(snapshot.tastes.toList()))
            .put("userName", snapshot.userName)
            .put("languageCode", snapshot.languageCode)
            .put("musicRegionId", snapshot.musicRegionId)
            .put("animationsEnabled", snapshot.animationsEnabled)
            .put("motionArtworkEnabled", snapshot.motionArtworkEnabled)
            .put("dynamicColor", snapshot.dynamicColor)
            .put("sponsorBlock", snapshot.sponsorBlock)
            .put("skipSilence", snapshot.skipSilence)
            .put("preferLocalAudio", snapshot.preferLocalAudio)
            .put("floatingPlayerEnabled", snapshot.floatingPlayerEnabled)
            .put("preferOnlineAudio", snapshot.preferOnlineAudio)
            .put("highestQualityAudio", snapshot.highestQualityAudio)
            .put("localModeEnabled", snapshot.localModeEnabled)
            .put("audioQuality", snapshot.audioQuality)
            .put("highQualityAudioMode", snapshot.highQualityAudioMode.storageValue)
            .put("qobuzEnabled", snapshot.qobuzEnabled)
            .put("audioNormalization", snapshot.audioNormalization)
            .put("lyricsTranslationEnabled", snapshot.lyricsTranslationEnabled)
            .put("lyricsLatencyProfiles", JSONObject(snapshot.lyricsLatencyProfiles.encode()))
            .put("lyricsStudioSettings", JSONObject(snapshot.lyricsStudioSettings.encode()))
            .put("homeStudioSettings", JSONObject(snapshot.homeStudioSettings.encode()))
            .put("homeCompositionSettings", JSONObject(snapshot.homeCompositionSettings.encode()))
            .put(HIDDEN_HOME_PLAYLISTS, HiddenHomePlaylists.toJson(snapshot.hiddenHomePlaylists))
            .put("audioLanguageChoice", snapshot.preferredAudioLanguage)
            .put("miniPlayerStudioSettings", JSONObject(snapshot.miniPlayerStudioSettings.encode()))
            .put("navigationStudioSettings", JSONObject(snapshot.navigationStudioSettings.encode()))
            .put("customThemes", JSONObject(LevyraCustomThemes.encode(snapshot.customThemes)))
            .put("videoQualityTarget", snapshot.videoQualityTarget.storageValue)
            .put("lyricsProviderOrdering", JSONArray(snapshot.lyricsProviderOrdering.encode()))
            .put("themePreset", snapshot.themePreset)
            .putBackupThemeAccent(snapshot.themeAccent)
            .put("ambientSettings", backupAmbientSettingsToJson(snapshot.ambientSettings))
            .put("audioSettings", audioSettingsToJson(snapshot.audioSettings))
            .put("interfaceSettings", interfaceSettingsToJson(snapshot.interfaceSettings))
            .put("downloadSettings", downloadSettingsToJson(snapshot.downloadSettings))
            .put("smartOfflineSettings", smartOfflineSettingsToJson(snapshot.smartOfflineSettings))
            .put("backupSettings", backupSettingsToJson(snapshot.backupSettings))
            .put("automationSettings", automationSettingsToJson(snapshot.automationSettings))
            .put("motionControlSettings", motionControlSettingsToJson(snapshot.motionControlSettings))
            .put("gentleWakeSettings", gentleWakeSettingsToJson(snapshot.gentleWakeSettings))
            .put("sleepWithMusicSettings", sleepWithMusicSettingsToJson(snapshot.sleepWithMusicSettings))
            .put("jamDisplayName", snapshot.jamDisplayName)
            .put("recentSearches", JSONArray().apply { snapshot.recentSearches.forEach { put(TrackJson.toJson(it)) } })
            .put("personalOrbitTracks", JSONArray().apply { snapshot.personalOrbitTracks.forEach { put(TrackJson.toJson(it)) } })
            .put("lastTrack", snapshot.lastTrack?.let(TrackJson::toJson) ?: JSONObject.NULL)
            .put("lastPositionMs", snapshot.lastPositionMs)
    }

    private fun parseSettings(json: JSONObject): LevyraPreferencesSnapshot {
        val legacyVisualMode = if (json.has("playerVisualMode")) {
            PlayerVisualMode.from(json.optString("playerVisualMode"))
        } else if (json.optBoolean("motionArtworkEnabled", true)) {
            PlayerVisualMode.Cinema
        } else {
            PlayerVisualMode.Artwork
        }
        return LevyraPreferencesSnapshot(
            onboarded = json.optBoolean("onboarded", false),
            tastes = json.optJSONArray("tastes").toStringSet(),
            userName = json.optString("userName"),
            languageCode = json.optString("languageCode"),
            musicRegionId = backupMusicRegionId(json),
            animationsEnabled = json.optBoolean("animationsEnabled", true),
            motionArtworkEnabled = json.optBoolean("motionArtworkEnabled", true),
            dynamicColor = json.optBoolean("dynamicColor", true),
            sponsorBlock = json.optBoolean("sponsorBlock", true),
            skipSilence = json.optBoolean("skipSilence", false),
            preferLocalAudio = json.optBoolean("preferLocalAudio", false),
            floatingPlayerEnabled = json.optBoolean("floatingPlayerEnabled", false),
            preferOnlineAudio = json.optBoolean("preferOnlineAudio", false),
            highestQualityAudio = json.optBoolean("highestQualityAudio", false),
            localModeEnabled = json.optBoolean("localModeEnabled", false),
            audioQuality = backupAudioQualityFromJson(json),
            highQualityAudioMode = HighQualityAudioMode.fromStorage(
                json.optString("highQualityAudioMode", HighQualityAudioMode.DEFAULT.storageValue)
            ),
            qobuzEnabled = json.optBoolean("qobuzEnabled", true),
            dismissedUpdateVersion = preferences.dismissedUpdateVersion(),
            lastTrack = json.optJSONObject("lastTrack")?.let(TrackJson::fromJson),
            lastPositionMs = json.optLong("lastPositionMs").coerceAtLeast(0L),
            recentSearches = json.optJSONArray("recentSearches").toTrackList(),
            personalOrbitTracks = json.optJSONArray("personalOrbitTracks").toTrackList(),
            audioNormalization = json.optBoolean("audioNormalization", false),
            lyricsTranslationEnabled = json.optBoolean("lyricsTranslationEnabled", false),
            lyricsLatencyProfiles = json.optJSONObject("lyricsLatencyProfiles")
                ?.toString()
                ?.let { raw -> LyricsLatencyProfiles.decode(raw) }
                ?: LyricsLatencyProfiles(),
            lyricsStudioSettings = json.optJSONObject("lyricsStudioSettings")
                ?.toString()
                ?.let(LevyraLyricsStudioSettings::decode)
                ?: preferences.lyricsStudioSettings(),
            homeCompositionSettings = json.optJSONObject("homeCompositionSettings")
                ?.toString()
                ?.let(com.luc4n3x.levyra.domain.LevyraHomeCompositionSettings::decode)
                ?: preferences.homeCompositionSettings(),
            hiddenHomePlaylists = backupHiddenHomePlaylists(json, preferences::hiddenHomePlaylists),
            preferredAudioLanguage = if (json.has("audioLanguageChoice")) {
                com.luc4n3x.levyra.data.AudioLanguageIntelligence.normalizeLanguage(json.optString("audioLanguageChoice"))
            } else {
                preferences.preferredAudioLanguage()
            },
            homeStudioSettings = json.optJSONObject("homeStudioSettings")
                ?.toString()
                ?.let(LevyraHomeStudioSettings::decode)
                ?: preferences.homeStudioSettings(),
            miniPlayerStudioSettings = json.optJSONObject("miniPlayerStudioSettings")
                ?.toString()
                ?.let(LevyraMiniPlayerStudioSettings::decode)
                ?: preferences.miniPlayerStudioSettings(),
            navigationStudioSettings = json.optJSONObject("navigationStudioSettings")
                ?.toString()
                ?.let(LevyraNavigationStudioSettings::decode)
                ?: preferences.navigationStudioSettings(),
            customThemes = json.optJSONObject("customThemes")
                ?.toString()
                ?.let(LevyraCustomThemes::decode)
                ?: preferences.customThemes(),
            themePreset = json.optString("themePreset"),
            themeAccent = backupThemeAccentFromJson(json),
            ambientSettings = json.optJSONObject("ambientSettings")
                ?.let(::backupAmbientSettingsFromJson)
                ?: preferences.ambientSettings(),
            audioSettings = parseAudioSettings(json.optJSONObject("audioSettings")),
            interfaceSettings = parseInterfaceSettings(json.optJSONObject("interfaceSettings"), legacyVisualMode),
            downloadSettings = parseDownloadSettings(json.optJSONObject("downloadSettings")),
            smartOfflineSettings = parseSmartOfflineSettings(json.optJSONObject("smartOfflineSettings")),
            backupSettings = parseBackupSettings(json.optJSONObject("backupSettings")),
            automationSettings = parseAutomationSettings(json.optJSONObject("automationSettings")),
            motionControlSettings = parseMotionControlSettings(json.optJSONObject("motionControlSettings")),
            gentleWakeSettings = parseGentleWakeSettings(json.optJSONObject("gentleWakeSettings")),
            sleepWithMusicSettings = parseSleepWithMusicSettings(json.optJSONObject("sleepWithMusicSettings")),
            jamDisplayName = json.optString("jamDisplayName"),
            videoQualityTarget = VideoQualityTarget.fromStorage(json.optString("videoQualityTarget")),
            lyricsProviderOrdering = json.optJSONArray("lyricsProviderOrdering")
                ?.toString()
                ?.let(LyricsProviderOrdering::decode)
                ?: LyricsProviderOrdering()
        )
    }

    private fun automationSettingsToJson(value: LevyraAutomationSettings): JSONObject {
        val normalized = value.normalized()
        return JSONObject()
            .put("resumeOnBluetoothReconnect", normalized.resumeOnBluetoothReconnect)
            .put("pauseOnMute", normalized.pauseOnMute)
            .put("autoDownloadFavorites", normalized.autoDownloadFavorites)
            .put("skipUnrecoverableErrors", normalized.skipUnrecoverableErrors)
            .put("sleepFadeOutEnabled", normalized.sleepFadeOutEnabled)
            .put("sleepFadeOutSeconds", normalized.sleepFadeOutSeconds)
            .put("bedtimeEnabled", normalized.bedtime.enabled)
            .put("bedtimeStartMinuteOfDay", normalized.bedtime.startMinuteOfDay)
            .put("bedtimeDurationMinutes", normalized.bedtime.durationMinutes)
            .put("bedtimeDays", JSONArray().apply { normalized.bedtime.days.forEach { put(it.name) } })
            .put("freshDiscoveryEnabled", normalized.freshDiscovery.enabled)
            .put("freshDiscoveryWindow", normalized.freshDiscovery.window.id)
            .put("freshDiscoveryAllowFavorites", normalized.freshDiscovery.allowFavorites)
    }

    private fun parseAutomationSettings(json: JSONObject?): LevyraAutomationSettings {
        if (json == null) return LevyraAutomationSettings()
        val defaults = LevyraAutomationSettings()
        val storedDays = json.optJSONArray("bedtimeDays")
        val days = if (storedDays == null) {
            defaults.bedtime.days
        } else {
            (0 until storedDays.length())
                .mapNotNull { index ->
                    runCatching { java.time.DayOfWeek.valueOf(storedDays.optString(index)) }.getOrNull()
                }
                .toSet()
        }
        return LevyraAutomationSettings(
            resumeOnBluetoothReconnect = json.optBoolean("resumeOnBluetoothReconnect", defaults.resumeOnBluetoothReconnect),
            pauseOnMute = json.optBoolean("pauseOnMute", defaults.pauseOnMute),
            autoDownloadFavorites = json.optBoolean("autoDownloadFavorites", defaults.autoDownloadFavorites),
            skipUnrecoverableErrors = json.optBoolean("skipUnrecoverableErrors", defaults.skipUnrecoverableErrors),
            sleepFadeOutEnabled = json.optBoolean("sleepFadeOutEnabled", defaults.sleepFadeOutEnabled),
            sleepFadeOutSeconds = json.optInt("sleepFadeOutSeconds", defaults.sleepFadeOutSeconds),
            bedtime = LevyraBedtimeSchedule(
                enabled = json.optBoolean("bedtimeEnabled", defaults.bedtime.enabled),
                startMinuteOfDay = json.optInt("bedtimeStartMinuteOfDay", defaults.bedtime.startMinuteOfDay),
                durationMinutes = json.optInt("bedtimeDurationMinutes", defaults.bedtime.durationMinutes),
                days = days
            ),
            freshDiscovery = FreshDiscoverySettings(
                enabled = json.optBoolean("freshDiscoveryEnabled", defaults.freshDiscovery.enabled),
                window = FreshDiscoveryWindow.from(json.optString("freshDiscoveryWindow", defaults.freshDiscovery.window.id)),
                allowFavorites = json.optBoolean("freshDiscoveryAllowFavorites", defaults.freshDiscovery.allowFavorites)
            )
        ).normalized()
    }

    private fun motionControlSettingsToJson(value: MotionControlSettings): JSONObject {
        val normalized = value.normalized()
        return JSONObject()
            .put("enabled", normalized.enabled)
            .put("flipToPauseEnabled", normalized.flipToPauseEnabled)
            .put("shakeToSkipEnabled", normalized.shakeToSkipEnabled)
            .put("shakeSensitivity", normalized.shakeSensitivity.id)
            .put("allowScreenOffWhenSupported", normalized.allowScreenOffWhenSupported)
            .put("flipConfirmationDelayMs", normalized.flipConfirmationDelayMs)
    }

    private fun parseMotionControlSettings(json: JSONObject?): MotionControlSettings {
        if (json == null) return preferences.motionControlSettings()
        val defaults = MotionControlSettings()
        return MotionControlSettings(
            enabled = json.optBoolean("enabled", defaults.enabled),
            flipToPauseEnabled = json.optBoolean("flipToPauseEnabled", defaults.flipToPauseEnabled),
            shakeToSkipEnabled = json.optBoolean("shakeToSkipEnabled", defaults.shakeToSkipEnabled),
            shakeSensitivity = MotionShakeSensitivity.from(json.optString("shakeSensitivity", defaults.shakeSensitivity.id)),
            allowScreenOffWhenSupported = json.optBoolean("allowScreenOffWhenSupported", defaults.allowScreenOffWhenSupported),
            flipConfirmationDelayMs = json.optLong("flipConfirmationDelayMs", defaults.flipConfirmationDelayMs)
        ).normalized()
    }

    private fun gentleWakeSettingsToJson(value: GentleWakeSettings): JSONObject {
        val normalized = value.normalized()
        return JSONObject()
            .put("enabled", normalized.enabled)
            .put("hour", normalized.hour)
            .put("minute", normalized.minute)
            .put("days", JSONArray().apply { normalized.days.forEach { put(it.name) } })
            .put("sourceType", normalized.sourceType.id)
            .put("sourceId", normalized.sourceId)
            .put("sourceTitle", normalized.sourceTitle)
            .put("sourceSubtitle", normalized.sourceSubtitle)
            .put("sourceArtworkUrl", normalized.sourceArtworkUrl)
            .put("sourcePayloadJson", normalized.sourcePayloadJson)
            .put("crescendoMinutes", normalized.crescendoMinutes)
            .put("maxVolumeFraction", normalized.maxVolumeFraction.toDouble())
            .put("snoozeMinutes", normalized.snoozeMinutes)
            .put("dismissedDateIso", normalized.dismissedDateIso)
    }

    private fun parseGentleWakeSettings(json: JSONObject?): GentleWakeSettings {
        if (json == null) return preferences.gentleWakeSettings()
        val defaults = GentleWakeSettings()
        val storedDays = json.optJSONArray("days")
        val days = if (storedDays == null) {
            DEFAULT_GENTLE_WAKE_DAYS
        } else {
            (0 until storedDays.length())
                .mapNotNull { index ->
                    runCatching { java.time.DayOfWeek.valueOf(storedDays.optString(index)) }.getOrNull()
                }
                .toSet()
        }
        return GentleWakeSettings(
            enabled = json.optBoolean("enabled", defaults.enabled),
            hour = json.optInt("hour", defaults.hour),
            minute = json.optInt("minute", defaults.minute),
            days = days,
            sourceType = GentleWakeSourceType.from(json.optString("sourceType", defaults.sourceType.id)),
            sourceId = json.optString("sourceId", defaults.sourceId),
            sourceTitle = json.optString("sourceTitle", defaults.sourceTitle),
            sourceSubtitle = json.optString("sourceSubtitle", defaults.sourceSubtitle),
            sourceArtworkUrl = json.optString("sourceArtworkUrl", defaults.sourceArtworkUrl),
            sourcePayloadJson = json.optString("sourcePayloadJson", defaults.sourcePayloadJson),
            crescendoMinutes = json.optInt("crescendoMinutes", defaults.crescendoMinutes),
            maxVolumeFraction = json.optDouble("maxVolumeFraction", defaults.maxVolumeFraction.toDouble()).toFloat(),
            snoozeMinutes = json.optInt("snoozeMinutes", defaults.snoozeMinutes),
            dismissedDateIso = json.optString("dismissedDateIso", defaults.dismissedDateIso)
        ).normalized()
    }

    private fun sleepWithMusicSettingsToJson(value: SleepWithMusicSettings): JSONObject {
        val normalized = value.normalized()
        return JSONObject()
            .put("preferSmartSleepMode", normalized.preferSmartSleepMode)
            .put("defaultDurationMinutes", normalized.defaultDurationMinutes)
            .put("timbreSofteningEnabled", normalized.timbreSofteningEnabled)
            .put("morningResumeEnabled", normalized.morningResumeEnabled)
            .put("morningPromptHour", normalized.morningPromptHour)
            .put("morningPromptMinute", normalized.morningPromptMinute)
            .put("linkMorningPromptToGentleWake", normalized.linkMorningPromptToGentleWake)
    }

    private fun parseSleepWithMusicSettings(json: JSONObject?): SleepWithMusicSettings {
        if (json == null) return preferences.sleepWithMusicSettings()
        val defaults = SleepWithMusicSettings()
        return SleepWithMusicSettings(
            preferSmartSleepMode = json.optBoolean("preferSmartSleepMode", defaults.preferSmartSleepMode),
            defaultDurationMinutes = json.optInt("defaultDurationMinutes", defaults.defaultDurationMinutes),
            timbreSofteningEnabled = json.optBoolean("timbreSofteningEnabled", defaults.timbreSofteningEnabled),
            morningResumeEnabled = json.optBoolean("morningResumeEnabled", defaults.morningResumeEnabled),
            morningPromptHour = json.optInt("morningPromptHour", defaults.morningPromptHour),
            morningPromptMinute = json.optInt("morningPromptMinute", defaults.morningPromptMinute),
            linkMorningPromptToGentleWake = json.optBoolean("linkMorningPromptToGentleWake", defaults.linkMorningPromptToGentleWake)
        ).normalized()
    }

    private fun audioSettingsToJson(value: LevyraAudioSettings): JSONObject =
        backupAudioSettingsToJson(value)

    private fun parseAudioSettings(json: JSONObject?): LevyraAudioSettings =
        backupAudioSettingsFromJson(json)

    private fun interfaceSettingsToJson(value: LevyraInterfaceSettings): JSONObject =
        backupInterfaceSettingsToJson(value)

    private fun parseInterfaceSettings(
        json: JSONObject?,
        legacyVisualMode: PlayerVisualMode = PlayerVisualMode.Cinema
    ): LevyraInterfaceSettings =
        backupInterfaceSettingsFromJson(json, legacyVisualMode)

    private fun downloadSettingsToJson(value: LevyraDownloadSettings): JSONObject = JSONObject()
        .put("wifiOnly", value.wifiOnly)
        .put("chargingOnly", value.chargingOnly)
        .put("resumable", value.resumable)
        .put("maxConcurrentDownloads", value.maxConcurrentDownloads)
        .put("destination", value.destination.name)
        .put("destinationTreeUri", value.destinationTreeUri)

    private fun parseDownloadSettings(json: JSONObject?): LevyraDownloadSettings {
        if (json == null) return LevyraDownloadSettings()
        return LevyraDownloadSettings(
            wifiOnly = json.optBoolean("wifiOnly"),
            chargingOnly = json.optBoolean("chargingOnly"),
            resumable = json.optBoolean("resumable", true),
            maxConcurrentDownloads = json.optInt("maxConcurrentDownloads", 2),
            destination = com.luc4n3x.levyra.domain.LevyraDownloadDestination.from(
                json.optString("destination"),
                json.optString("destinationTreeUri")
            ),
            destinationTreeUri = json.optString("destinationTreeUri")
        ).normalized()
    }

    private fun smartOfflineSettingsToJson(value: LevyraSmartOfflineSettings): JSONObject = JSONObject()
        .put("enabled", value.enabled)
        .put("storageLimitBytes", value.storageLimitBytes)
        .put("wifiOnly", value.wifiOnly)
        .put("chargingOnly", value.chargingOnly)
        .put("preferFavorites", value.preferFavorites)
        .put("excludedArtists", JSONArray(value.excludedArtists.toList()))
        .put("excludedPlaylists", JSONArray(value.excludedPlaylists.toList()))
        .put("lastRefreshAt", value.lastRefreshAt)

    private fun parseSmartOfflineSettings(json: JSONObject?): LevyraSmartOfflineSettings {
        if (json == null) return LevyraSmartOfflineSettings()
        val defaults = LevyraSmartOfflineSettings()
        return LevyraSmartOfflineSettings(
            enabled = json.optBoolean("enabled", defaults.enabled),
            storageLimitBytes = json.optLong("storageLimitBytes", defaults.storageLimitBytes),
            wifiOnly = json.optBoolean("wifiOnly", defaults.wifiOnly),
            chargingOnly = json.optBoolean("chargingOnly", defaults.chargingOnly),
            preferFavorites = json.optBoolean("preferFavorites", defaults.preferFavorites),
            excludedArtists = json.optJSONArray("excludedArtists").toStringSet(),
            excludedPlaylists = json.optJSONArray("excludedPlaylists").toStringSet(),
            lastRefreshAt = json.optLong("lastRefreshAt", defaults.lastRefreshAt)
        ).normalized()
    }

    private fun backupSettingsToJson(value: LevyraBackupSettings): JSONObject = JSONObject()
        .put("enabled", value.enabled)
        .put("frequency", value.frequency.name)
        .put("retentionCount", value.retentionCount)
        .put("chargingOnly", value.chargingOnly)
        .put("preUpdate", value.preUpdate)

    private fun parseBackupSettings(json: JSONObject?): LevyraBackupSettings {
        if (json == null) return LevyraBackupSettings()
        return LevyraBackupSettings(
            enabled = json.optBoolean("enabled"),
            frequency = LevyraBackupFrequency.from(json.optString("frequency")),
            retentionCount = json.optInt("retentionCount", 5),
            chargingOnly = json.optBoolean("chargingOnly", true),
            preUpdate = json.optBoolean("preUpdate", true)
        ).normalized()
    }

    private fun followedArtistToJson(value: FollowedArtist): JSONObject = JSONObject()
        .put("browseId", value.browseId)
        .put("name", value.name)
        .put("thumbnailUrl", value.thumbnailUrl)
        .put("followedAt", value.followedAt)

    private fun parseFollowedArtists(array: JSONArray?): List<FollowedArtist> {
        if (array == null) return emptyList()
        return buildList {
            for (index in 0 until array.length()) {
                val json = array.optJSONObject(index) ?: continue
                val name = json.optString("name").trim()
                if (name.isBlank()) continue
                add(FollowedArtist(json.optString("browseId"), name, json.optString("thumbnailUrl"), json.optLong("followedAt")))
            }
        }
    }

    private fun savedPlaylistToJson(value: com.luc4n3x.levyra.domain.SavedPlaylist): JSONObject = JSONObject()
        .put("playlistId", value.hit.playlistId)
        .put("browseId", value.hit.browseId)
        .put("appleStorefront", value.appleStorefront)
        .put("title", value.hit.title)
        .put("author", value.hit.author)
        .put("thumbnailUrl", value.hit.thumbnailUrl)
        .put("trackCountLabel", value.hit.trackCountLabel)
        .put("savedAt", value.savedAt)

    private fun listenEventToJson(value: ListenEventEntity): JSONObject = JSONObject()
        .put("trackId", value.trackId)
        .put("title", value.title)
        .put("artist", value.artist)
        .put("album", value.album)
        .put("durationMs", value.durationMs)
        .put("videoUrl", value.videoUrl)
        .put("thumbnailUrl", value.thumbnailUrl)
        .put("largeThumbnailUrl", value.largeThumbnailUrl)
        .put("source", value.source)
        .put("artistBrowseIds", value.artistBrowseIds)
        .put("genre", value.genre)
        .put("listenedMs", value.listenedMs)
        .put("completed", value.completed)
        .put("startedAt", value.startedAt)

    private fun parseHistory(array: JSONArray?): List<ListenEventEntity> {
        if (array == null) return emptyList()
        return buildList {
            for (index in 0 until array.length()) {
                val json = array.optJSONObject(index) ?: continue
                val trackId = json.optString("trackId")
                if (trackId.isBlank()) continue
                add(
                    ListenEventEntity(
                        trackId = trackId,
                        title = json.optString("title"),
                        artist = json.optString("artist"),
                        album = json.optString("album"),
                        durationMs = json.optLong("durationMs"),
                        videoUrl = json.optString("videoUrl"),
                        thumbnailUrl = json.optString("thumbnailUrl"),
                        largeThumbnailUrl = json.optString("largeThumbnailUrl"),
                        source = json.optString("source"),
                        artistBrowseIds = json.optString("artistBrowseIds"),
                        genre = json.optString("genre"),
                        listenedMs = json.optLong("listenedMs"),
                        completed = json.optBoolean("completed"),
                        startedAt = json.optLong("startedAt")
                    )
                )
            }
        }
    }

    private fun queueStateToJson(value: PlaybackQueueStateEntity): JSONObject = JSONObject()
        .put("currentIndex", value.currentIndex)
        .put("positionMs", value.positionMs)
        .put("shuffleEnabled", value.shuffleEnabled)
        .put("shuffleOrder", value.shuffleOrder)
        .put("shuffleCursor", value.shuffleCursor)
        .put("history", value.history)
        .put("repeatMode", value.repeatMode)
        .put("radioEnabled", value.radioEnabled)
        .put("generation", value.generation)
        .put("updatedAt", value.updatedAt)

    private fun JSONArray?.toTrackList(): List<Track> {
        if (this == null) return emptyList()
        return buildList {
            for (index in 0 until length()) optJSONObject(index)?.let(TrackJson::fromJson)?.let(::add)
        }
    }

    private fun ByteArray?.toJsonArray(): JSONArray? {
        if (this == null) return null
        return try {
            JSONArray(toString(Charsets.UTF_8))
        } catch (error: org.json.JSONException) {
            throw IOException("Backup non valido: sezione JSON danneggiata", error)
        }
    }

    private fun ByteArray?.toJsonObject(): JSONObject? {
        if (this == null) return null
        return try {
            JSONObject(toString(Charsets.UTF_8))
        } catch (error: org.json.JSONException) {
            throw IOException("Backup non valido: sezione JSON danneggiata", error)
        }
    }

    private fun JSONArray?.toStringSet(): Set<String> {
        if (this == null) return emptySet()
        return buildSet { for (index in 0 until length()) optString(index).takeIf { it.isNotBlank() }?.let(::add) }
    }

    private fun readZipEntry(zip: ZipInputStream, limit: Long): ByteArray {
        val buffer = ByteArrayOutputStream()
        val chunk = ByteArray(DEFAULT_BUFFER_SIZE)
        var total = 0L
        while (true) {
            val read = zip.read(chunk)
            if (read < 0) break
            total += read
            if (total > limit) throw IOException("Backup troppo grande")
            buffer.write(chunk, 0, read)
        }
        return buffer.toByteArray()
    }

    private fun countZipEntry(zip: ZipInputStream, limit: Long): Long {
        val chunk = ByteArray(DEFAULT_BUFFER_SIZE)
        var total = 0L
        while (true) {
            val read = zip.read(chunk)
            if (read < 0) break
            total += read
            if (total > limit) throw IOException("Backup troppo grande")
        }
        return total
    }

    private fun sha256Hex(digest: ByteArray): String = digest.joinToString("") { "%02x".format(it) }

    private fun combinedChecksum(sections: Map<String, SectionInfo>): String {
        val digest = MessageDigest.getInstance("SHA-256")
        sections.toSortedMap().forEach { (name, info) ->
            digest.update(name.toByteArray(Charsets.UTF_8))
            digest.update(info.sha256.toByteArray(Charsets.UTF_8))
        }
        return sha256Hex(digest.digest())
    }

    private fun pruneAutomaticBackups(directory: File, retentionCount: Int) {
        val candidates = directory.listFiles().orEmpty().filter { file ->
            isAutomaticBackupName(file.name) &&
                file.canonicalFile.parentFile == directory &&
                Files.isRegularFile(file.toPath()) &&
                !Files.isSymbolicLink(file.toPath())
        }
        automaticBackupFilesToDelete(candidates.map { it.name }, retentionCount).forEach { name ->
            val target = File(directory, name)
            checkBackupChild(directory, target)
            if (target.exists() && !target.delete()) throw IOException("Impossibile applicare la conservazione dei backup")
        }
    }

    private fun checkBackupChild(directory: File, file: File) {
        if (file.canonicalFile.parentFile != directory.canonicalFile) throw IOException("Percorso backup non valido")
    }

    private data class SectionInfo(val sha256: String, val bytes: Long)

    private data class PlaylistBackup(
        val id: String,
        val name: String,
        val coverUrl: String,
        val coverMode: PlaylistCoverMode,
        val coverBytes: ByteArray?,
        val createdAt: Long,
        val updatedAt: Long,
        val hidden: Boolean,
        val tagIds: List<String>,
        val tracks: List<Track>,
        val albums: List<PlaylistAlbumBackup> = emptyList()
    )

    private data class VaultSnapshot(
        val settings: LevyraPreferencesSnapshot,
        val favorites: List<Track>,
        val followedArtists: List<FollowedArtist>,
        val savedPlaylists: List<com.luc4n3x.levyra.domain.SavedPlaylist>?,
        val excludedArtists: List<ExcludedArtist>,
        val playlistSyncs: JSONArray? = null,
        val playlistTags: List<PlaylistTag>,
        val playlists: List<PlaylistBackup>,
        val history: List<ListenEventEntity>,
        val downloads: List<DownloadEntity>,
        val queue: QueueBackup,
        val lyricsFonts: List<LyricsFontBackupItem>? = null
    )

    private data class QueueBackup(
        val spaces: List<QueueSpaceEntity>,
        val items: List<PlaybackQueueItemEntity>,
        val states: List<PlaybackQueueStateEntity>
    ) {
        companion object {
            val EMPTY = QueueBackup(emptyList(), emptyList(), emptyList())
        }
    }

    private class ByteCounterOutputStream(private val delegate: OutputStream) : OutputStream() {
        var count: Long = 0L
            private set

        override fun write(value: Int) {
            delegate.write(value)
            count++
        }

        override fun write(buffer: ByteArray, offset: Int, length: Int) {
            delegate.write(buffer, offset, length)
            count += length
        }

        override fun flush() = delegate.flush()

        override fun close() = delegate.close()
    }

    internal companion object {
        const val FORMAT_VERSION = 1
        const val PLATFORM = "android"
        const val LEGACY_SCHEMA_VERSION = 1
        const val MANIFEST_ENTRY = "manifest.json"
        const val LEGACY_PAYLOAD_ENTRY = "payload.json"
        const val SETTINGS_ENTRY = "data/settings.json"
        const val FAVORITES_ENTRY = "data/favorites.json"
        const val FOLLOWED_ARTISTS_ENTRY = "data/followed_artists.json"
        const val SAVED_PLAYLISTS_ENTRY = "data/saved_playlists.json"
        const val PLAYLIST_SYNC_ENTRY = "data/playlist_sync.json"
        const val PLAYLISTS_ENTRY = "data/playlists.json"
        const val HISTORY_ENTRY = "data/history.json"
        const val DOWNLOADS_ENTRY = "data/downloads.json"
        const val QUEUE_ENTRY = "data/queue.json"
        const val ORGANIZATION_ENTRY = "data/library_organization.json"
        const val LYRICS_FONTS_ENTRY = "data/lyrics_fonts.json"
        const val MAX_ZIP_ENTRIES = 544
        const val MAX_ENTRY_BYTES = 64L * 1024L * 1024L
        const val MAX_TOTAL_BYTES = 96L * 1024L * 1024L
        const val DATA_SECTIONS_RESERVE_BYTES = 16L * 1024L * 1024L
        const val MAX_PLAYLIST_COVER_ENTRIES = 512
        const val MAX_PLAYLIST_COVER_TOTAL_BYTES = 64L * 1024L * 1024L
        const val MAX_AUTOMATIC_BACKUPS = 12
        const val AUTOMATIC_BACKUP_DIRECTORY = "backups"
        const val AUTOMATIC_BACKUP_PREFIX = "levyra-auto-backup-"
        const val VAULT_EXTENSION = ".levyra"
        val ALLOWED_VAULT_ENTRIES = setOf(
            MANIFEST_ENTRY,
            SETTINGS_ENTRY,
            FAVORITES_ENTRY,
            FOLLOWED_ARTISTS_ENTRY,
            SAVED_PLAYLISTS_ENTRY,
            PLAYLIST_SYNC_ENTRY,
            PLAYLISTS_ENTRY,
            ORGANIZATION_ENTRY,
            HISTORY_ENTRY,
            DOWNLOADS_ENTRY,
            QUEUE_ENTRY,
            LYRICS_FONTS_ENTRY,
            LEGACY_PAYLOAD_ENTRY
        )
    }
}

data class LevyraBackupResult(val message: String, val checksum: String)

data class VaultPreview(
    val createdAt: Long,
    val appVersion: String,
    val databaseVersion: Int,
    val formatVersion: Int,
    val platform: String,
    val sizeBytes: Long,
    val sections: List<String>,
    val compatible: Boolean
)

internal fun vaultEntryAllowed(name: String): Boolean {
    if (name.isEmpty() || name.startsWith("/") || name.contains("..") || name.contains('\\')) return false
    return name in LevyraBackupManager.ALLOWED_VAULT_ENTRIES || playlistCoverBackupEntryAllowed(name) || lyricsFontBackupEntryAllowed(name)
}

private fun vaultEntryLimit(name: String): Long =
    if (playlistCoverBackupEntryAllowed(name)) MAX_PLAYLIST_COVER_BACKUP_BYTES.toLong()
    else if (lyricsFontBackupEntryAllowed(name)) LyricsFontLibrary.MAX_FONT_BYTES
    else LevyraBackupManager.MAX_ENTRY_BYTES

internal val REQUIRED_VAULT_ENTRIES = setOf(
    LevyraBackupManager.SETTINGS_ENTRY,
    LevyraBackupManager.FAVORITES_ENTRY,
    LevyraBackupManager.FOLLOWED_ARTISTS_ENTRY,
    LevyraBackupManager.PLAYLISTS_ENTRY,
    LevyraBackupManager.HISTORY_ENTRY,
    LevyraBackupManager.QUEUE_ENTRY
)

internal fun missingRequiredVaultSections(entryNames: Collection<String>): Set<String> =
    REQUIRED_VAULT_ENTRIES - entryNames

internal fun vaultStructureCompatible(entryNames: Collection<String>): Boolean =
    missingRequiredVaultSections(entryNames).isEmpty()

internal fun isAutomaticBackupName(name: String): Boolean {
    if (!name.startsWith("levyra-auto-backup-")) return false
    val body = name.removePrefix("levyra-auto-backup-")
    val suffixes = listOf(".levyra.zip", ".levyra", ".zip")
    val suffix = suffixes.firstOrNull { body.endsWith(it) } ?: return false
    val timestamp = body.removeSuffix(suffix)
    return timestamp.isNotEmpty() && timestamp.all(Char::isDigit)
}

internal fun levyraVaultFileName(timestamp: Long): String {
    val date = java.text.SimpleDateFormat("yyyy-MM-dd_HHmm", java.util.Locale.US).format(java.util.Date(timestamp))
    return "Levyra_${date}.levyra"
}

internal fun automaticBackupFilesToDelete(fileNames: List<String>, retentionCount: Int): List<String> = fileNames
    .filter(::isAutomaticBackupName)
    .sortedDescending()
    .drop(retentionCount.coerceIn(1, 12))

internal fun downloadToJson(value: DownloadEntity): JSONObject = JSONObject()
    .put("trackId", value.trackId)
    .put("title", value.title)
    .put("artist", value.artist)
    .put("album", value.album)
    .put("durationMs", value.durationMs)
    .put("fileName", value.fileName)
    .put("uri", value.uri)
    .put("mimeType", value.mimeType)
    .put("embeddedMetadata", value.embeddedMetadata)
    .put("downloadPreset", value.downloadPreset)
    .put("downloadQuality", value.downloadQuality)
    .put("savedAt", value.savedAt)
    .put("ownership", value.ownership)
    .put("artworkUrl", value.artworkUrl)
    .put("sponsorSegmentsJson", value.sponsorSegmentsJson)

internal fun parseDownloads(array: JSONArray?): List<DownloadEntity> {
    if (array == null) return emptyList()
    return buildList {
        for (index in 0 until array.length()) {
            val json = array.optJSONObject(index) ?: continue
            val uri = json.optString("uri").trim()
            if (uri.isBlank()) continue
            add(
                DownloadEntity(
                    trackId = json.optString("trackId"),
                    title = json.optString("title"),
                    artist = json.optString("artist"),
                    album = json.optString("album"),
                    durationMs = json.optLong("durationMs").coerceAtLeast(0L),
                    fileName = json.optString("fileName"),
                    uri = uri,
                    mimeType = json.optString("mimeType"),
                    embeddedMetadata = json.optBoolean("embeddedMetadata"),
                    downloadPreset = json.optString("downloadPreset"),
                    downloadQuality = json.optString("downloadQuality"),
                    savedAt = json.optLong("savedAt").coerceAtLeast(0L),
                    ownership = DownloadOwnership.fromStorage(json.optString("ownership")).name,
                    artworkUrl = json.optString("artworkUrl").takeIf { it.startsWith("https://", ignoreCase = true) }.orEmpty(),
                    sponsorSegmentsJson = encodeOfflineSponsorSegments(
                        decodeOfflineSponsorSegments(json.optString("sponsorSegmentsJson"))
                    )
                )
            )
        }
    }
}

internal fun normalizeRestoredQueueSpaces(spaces: List<QueueSpaceEntity>): List<QueueSpaceEntity> {
    if (spaces.isEmpty()) return spaces
    val activeId = spaces.firstOrNull { it.isActive }?.id ?: spaces.maxBy { it.lastActiveAt }.id
    return spaces.map { it.copy(isActive = it.id == activeId) }
}

internal fun reconcileDownloadedTracks(
    backedUp: List<DownloadEntity>,
    discovered: List<DownloadEntity>,
    isReadable: (String) -> Boolean
): List<DownloadEntity> {
    val unmatched = backedUp.sortedByDescending(DownloadEntity::savedAt).toMutableList()
    val restored = buildList {
        discovered.forEach { available ->
            val exactIndex = unmatched.indexOfFirst { it.uri == available.uri }
            val metadataIndex = if (exactIndex >= 0) exactIndex else unmatched.indexOfFirst {
                !isOfflineAudioStoreUri(available.uri) &&
                    !isOfflineAudioStoreUri(it.uri) &&
                    it.fileName.restoreKey() == available.fileName.restoreKey() &&
                    it.title.restoreKey() == available.title.restoreKey() &&
                    it.artist.restoreKey() == available.artist.restoreKey() &&
                    it.album.restoreKey() == available.album.restoreKey()
            }
            val backup = metadataIndex.takeIf { it >= 0 }?.let(unmatched::removeAt)
            val candidate = backup?.copy(
                id = 0L,
                trackId = backup.trackId.ifBlank { available.trackId },
                title = backup.title.ifBlank { available.title },
                artist = backup.artist.ifBlank { available.artist },
                album = backup.album.ifBlank { available.album },
                durationMs = backup.durationMs.takeIf { it > 0L } ?: available.durationMs,
                fileName = available.fileName.ifBlank { backup.fileName },
                uri = available.uri,
                mimeType = backup.mimeType.ifBlank { available.mimeType },
                savedAt = backup.savedAt.takeIf { it > 0L } ?: available.savedAt,
                ownership = if (exactIndex >= 0) backup.ownership else DownloadOwnership.MANUAL.name,
                sponsorSegmentsJson = backup.sponsorSegmentsJson
                    .takeIf { it.isNotBlank() && (exactIndex >= 0 || backup.matchesRestoredRecording(available)) }
                    ?: available.sponsorSegmentsJson
            ) ?: available.copy(id = 0L)
            if (isReadable(candidate.uri)) add(candidate)
        }
        unmatched.forEach { backup ->
            if (isReadable(backup.uri)) add(backup.copy(id = 0L))
        }
    }
    return restored.distinctBy(DownloadEntity::uri).sortedByDescending(DownloadEntity::savedAt)
}

private fun DownloadEntity.matchesRestoredRecording(available: DownloadEntity): Boolean =
    (available.trackId.isBlank() || available.trackId == trackId) &&
        durationMs > 0L && available.durationMs > 0L &&
        kotlin.math.abs(durationMs - available.durationMs) <= 2_000L

private fun String.restoreKey(): String = trim().lowercase(Locale.ROOT)

internal fun JSONObject.putBackupThemeAccent(value: Int): JSONObject =
    put("themeAccent", value)

internal fun backupThemeAccentFromJson(json: JSONObject): Int =
    json.optInt("themeAccent", 0)

internal fun backupAmbientSettingsToJson(value: LevyraAmbientSettings): JSONObject = JSONObject()
    .put("brightness", value.brightness.toDouble())
    .put("autoDim", value.autoDim)
    .put("autoDimAfterSeconds", value.autoDimAfterSeconds)
    .put("pixelShift", value.pixelShift)
    .put("proximityBlackout", value.proximityBlackout)
    .put("showLyrics", value.showLyrics)
    .put("showCanvas", value.showCanvas)
    .put("mode", value.mode.id)
    .put("showClock", value.showClock)
    .put("showTitle", value.showTitle)
    .put("showProgress", value.showProgress)
    .put("amoledBlack", value.amoledBlack)

internal fun backupAmbientSettingsFromJson(json: JSONObject?): LevyraAmbientSettings {
    if (json == null) return LevyraAmbientSettings()
    val defaults = LevyraAmbientSettings()
    return LevyraAmbientSettings(
        brightness = json.optDouble("brightness", defaults.brightness.toDouble())
            .toFloat()
            .takeIf { it.isFinite() }
            ?: defaults.brightness,
        autoDim = json.optBoolean("autoDim", defaults.autoDim),
        autoDimAfterSeconds = json.optInt("autoDimAfterSeconds", defaults.autoDimAfterSeconds),
        pixelShift = json.optBoolean("pixelShift", defaults.pixelShift),
        proximityBlackout = json.optBoolean("proximityBlackout", defaults.proximityBlackout),
        showLyrics = json.optBoolean("showLyrics", defaults.showLyrics),
        showCanvas = json.optBoolean("showCanvas", defaults.showCanvas),
        mode = LevyraAmbientMode.from(json.optString("mode", defaults.mode.id)),
        showClock = json.optBoolean("showClock", defaults.showClock),
        showTitle = json.optBoolean("showTitle", defaults.showTitle),
        showProgress = json.optBoolean("showProgress", defaults.showProgress),
        amoledBlack = json.optBoolean("amoledBlack", defaults.amoledBlack)
    ).normalized()
}

internal fun backupAudioSettingsToJson(value: LevyraAudioSettings): JSONObject = JSONObject()
    .put("equalizerEnabled", value.equalizerEnabled)
    .put("presetId", value.presetId)
    .put("bandLevels", JSONArray(value.bandLevels))
    .put("bassBoost", value.bassBoost)
    .put("virtualizer", value.virtualizer)
    .put("headphoneSpatializationEnabled", value.headphoneSpatializationEnabled)
    .put("preampDb", value.preampDb.toDouble())
    .put("limiterEnabled", value.limiterEnabled)
    .put("crossfadeSeconds", value.crossfadeSeconds)
    .put("djSoftMode", value.djSoftMode)
    .put("autoMixEnabled", value.autoMixEnabled)
    .put("autoMixAutomatic", value.autoMixAutomatic)
    .put("autoMixIntensity", value.autoMixIntensity.name)
    .put("autoMixSmartLoop", value.autoMixSmartLoop)
    .put("autoMixHarmonic", value.autoMixHarmonic)
    .put("replayGainEnabled", value.replayGainActive)
    .put("replayGainMode", value.effectiveReplayGainMode.storageValue)
    .put("replayGainPreampDb", value.replayGainPreampDb.toDouble())
    .put("replayGainPreventClipping", value.replayGainPreventClipping)
    .put("playbackSpeed", value.playbackSpeed.toDouble())
    .put("pitch", value.pitch.toDouble())
    .put("gaplessEnabled", value.gaplessEnabled)
    .put("preloadNextTrack", value.preloadNextTrack)
    .put("advancedQueuePrefetchTracks", value.advancedQueuePrefetchTracks)
    .put("advancedQueuePrefetchOnMobileData", value.advancedQueuePrefetchOnMobileData)
    .put("aaudioOutputEnabled", value.aaudioOutputEnabled)
    .put("customPresets", JSONArray().apply { value.customPresets.forEach { put(customPresetToJson(it)) } })
    .put("parametricEqualizerEnabled", value.parametricEqualizerEnabled)
    .put("activeParametricProfile", value.activeParametricProfile?.let(::parametricProfileToJson))
    .put("customParametricProfiles", JSONArray().apply {
        value.customParametricProfiles.forEach { put(parametricProfileToJson(it)) }
    })
    .put("orbitLayout", value.orbitLayout?.encoded())
    .put("enhancedAudioEnabled", value.enhancedAudioEnabled)
    .put("audioOffloadPreference", value.audioOffloadPreference.storageValue)
    .put("spectrumVisualizerStyle", value.spectrumVisualizerStyle.storageValue)
    .put("nightListeningEnabled", value.nightListeningEnabled)
    .put("nightListeningPreset", value.nightListeningPreset.storageValue)
    .put("nightListeningTrimDb", value.nightListeningTrimDb.toDouble())
    .put("smartAudioProfilesEnabled", value.smartAudioProfilesEnabled)
    .put("smartAudioProfiles", JSONArray().apply { value.smartAudioProfiles.forEach { put(smartAudioProfileToJson(it)) } })
    .put("smartResumeEnabled", value.smartResumeEnabled)
    .put("smartResumeProfile", value.smartResumeProfile.storageValue)
    .put("smartResumeMinPauseSeconds", value.smartResumeMinPauseSeconds)
    .put("adaptiveListeningSensitivity", value.adaptiveListeningSensitivity.storageValue)
    .put("adaptiveListeningMaxBoostDb", value.adaptiveListeningMaxBoostDb.toDouble())
    .put("playbackBuffer", JSONObject()
        .put("mode", value.playbackBuffer.mode.storageValue)
        .put("minSeconds", value.playbackBuffer.minBufferSeconds.toDouble())
        .put("maxSeconds", value.playbackBuffer.maxBufferSeconds.toDouble())
        .put("playbackSeconds", value.playbackBuffer.playbackBufferSeconds.toDouble())
        .put("rebufferSeconds", value.playbackBuffer.rebufferSeconds.toDouble()))

internal fun backupAudioQualityFromJson(settings: JSONObject): String =
    LevyraAudioQuality.normalize(settings.optString("audioQuality"))

internal fun backupMusicRegionId(json: JSONObject): String =
    if (json.has("musicRegionId")) {
        com.luc4n3x.levyra.domain.LevyraMusicRegion.normalize(json.optString("musicRegionId"))
    } else {
        com.luc4n3x.levyra.domain.LevyraMusicRegion.selectedId
    }

internal const val HIDDEN_HOME_PLAYLISTS = "hiddenHomePlaylists"

internal fun backupHiddenHomePlaylists(json: JSONObject, current: () -> List<HiddenHomePlaylist>): List<HiddenHomePlaylist> =
    json.optJSONArray(HIDDEN_HOME_PLAYLISTS)?.let(HiddenHomePlaylists::fromJson) ?: current()

internal fun backupAudioSettingsFromJson(json: JSONObject?): LevyraAudioSettings {
    if (json == null) return LevyraAudioSettings()
    val levelsArray = json.optJSONArray("bandLevels") ?: JSONArray()
    val levels = buildList { for (index in 0 until levelsArray.length()) add(levelsArray.optInt(index)) }
    val customPresetsArray = json.optJSONArray("customPresets")
    val customPresets = if (customPresetsArray == null) {
        emptyList()
    } else {
        buildList {
            for (index in 0 until customPresetsArray.length()) {
                customPresetsArray.optJSONObject(index)?.let(::customPresetFromJson)?.let(::add)
            }
        }
    }
    val legacyReplayGain = json.optBoolean("replayGainEnabled")
    val replayGainMode = ReplayGainMode.fromStorage(json.optString("replayGainMode"), legacyReplayGain)
    val bufferJson = json.optJSONObject("playbackBuffer")
    val playbackBuffer = if (bufferJson == null) {
        PlaybackBufferSettings()
    } else {
        PlaybackBufferSettings(
            mode = PlaybackBufferMode.fromStorage(bufferJson.optString("mode")),
            minBufferSeconds = bufferJson.optDouble("minSeconds", PlaybackBufferSettings.BALANCED_MIN_SECONDS.toDouble()).toFloat(),
            maxBufferSeconds = bufferJson.optDouble("maxSeconds", PlaybackBufferSettings.BALANCED_MAX_SECONDS.toDouble()).toFloat(),
            playbackBufferSeconds = bufferJson.optDouble("playbackSeconds", PlaybackBufferSettings.BALANCED_PLAYBACK_SECONDS.toDouble()).toFloat(),
            rebufferSeconds = bufferJson.optDouble("rebufferSeconds", PlaybackBufferSettings.BALANCED_REBUFFER_SECONDS.toDouble()).toFloat()
        )
    }
    val customParametricArray = json.optJSONArray("customParametricProfiles")
    val customParametricProfiles = if (customParametricArray == null) {
        emptyList()
    } else {
        buildList {
            for (index in 0 until customParametricArray.length()) {
                customParametricArray.optJSONObject(index)?.let(::parametricProfileFromJson)?.let(::add)
            }
        }
    }
    return LevyraAudioSettings(
        equalizerEnabled = json.optBoolean("equalizerEnabled"),
        presetId = json.optString("presetId"),
        bandLevels = levels,
        bassBoost = json.optInt("bassBoost"),
        virtualizer = json.optInt("virtualizer"),
        headphoneSpatializationEnabled = json.optBoolean("headphoneSpatializationEnabled", false),
        preampDb = json.optDouble("preampDb", 0.0).toFloat(),
        limiterEnabled = json.optBoolean("limiterEnabled", true),
        crossfadeSeconds = json.optInt("crossfadeSeconds"),
        djSoftMode = json.optBoolean("djSoftMode"),
        autoMixEnabled = json.optBoolean("autoMixEnabled", false),
        autoMixAutomatic = json.optBoolean("autoMixAutomatic", true),
        autoMixIntensity = MixIntensity.entries.firstOrNull { it.name == json.optString("autoMixIntensity") } ?: MixIntensity.BALANCED,
        autoMixSmartLoop = json.optBoolean("autoMixSmartLoop", true),
        autoMixHarmonic = json.optBoolean("autoMixHarmonic", true),
        replayGainEnabled = replayGainMode != ReplayGainMode.OFF,
        replayGainMode = replayGainMode,
        replayGainPreampDb = json.optDouble("replayGainPreampDb", 0.0).toFloat(),
        replayGainPreventClipping = json.optBoolean("replayGainPreventClipping", true),
        playbackSpeed = json.optDouble("playbackSpeed", 1.0).toFloat(),
        pitch = json.optDouble("pitch", 1.0).toFloat(),
        gaplessEnabled = json.optBoolean("gaplessEnabled", true),
        preloadNextTrack = json.optBoolean("preloadNextTrack", true),
        advancedQueuePrefetchTracks = json.optInt("advancedQueuePrefetchTracks", ADVANCED_QUEUE_PREFETCH_OFF),
        advancedQueuePrefetchOnMobileData = json.optBoolean("advancedQueuePrefetchOnMobileData", false),
        aaudioOutputEnabled = json.optBoolean("aaudioOutputEnabled", false),
        customPresets = customPresets,
        parametricEqualizerEnabled = json.optBoolean("parametricEqualizerEnabled", false),
        activeParametricProfile = json.optJSONObject("activeParametricProfile")?.let(::parametricProfileFromJson),
        customParametricProfiles = customParametricProfiles,
        orbitLayout = OrbitLayout.decode(json.optString("orbitLayout")),
        enhancedAudioEnabled = json.optBoolean("enhancedAudioEnabled", true),
        audioOffloadPreference = AudioOffloadPreference.fromStorage(json.optString("audioOffloadPreference")),
        spectrumVisualizerStyle = com.luc4n3x.levyra.domain.SpectrumVisualizerStyle.fromStorage(json.optString("spectrumVisualizerStyle")),
        nightListeningEnabled = json.optBoolean("nightListeningEnabled", false),
        nightListeningPreset = com.luc4n3x.levyra.domain.NightListeningPreset.fromStorage(json.optString("nightListeningPreset")),
        nightListeningTrimDb = json.optDouble("nightListeningTrimDb", 0.0).toFloat(),
        smartAudioProfilesEnabled = json.optBoolean("smartAudioProfilesEnabled", false),
        smartAudioProfiles = smartAudioProfilesFromJson(json.optJSONArray("smartAudioProfiles")?.toString().orEmpty()),
        smartResumeEnabled = json.optBoolean("smartResumeEnabled", false),
        smartResumeProfile = com.luc4n3x.levyra.domain.SmartResumeProfile.fromStorage(json.optString("smartResumeProfile")),
        smartResumeMinPauseSeconds = json.optInt("smartResumeMinPauseSeconds", com.luc4n3x.levyra.domain.SmartResumeCurve.DEFAULT_PAUSE_SECONDS),
        adaptiveListeningEnabled = false,
        adaptiveListeningSensitivity = com.luc4n3x.levyra.domain.AdaptiveSensitivity.fromStorage(json.optString("adaptiveListeningSensitivity")),
        adaptiveListeningMaxBoostDb = json.optDouble("adaptiveListeningMaxBoostDb", com.luc4n3x.levyra.domain.AdaptiveListeningLimits.DEFAULT_BOOST_DB.toDouble()).toFloat(),
        playbackBuffer = playbackBuffer
    ).normalized()
}

internal fun backupInterfaceSettingsToJson(value: LevyraInterfaceSettings): JSONObject = JSONObject()
    .put("compactHome", value.compactHome)
    .put("showPersonalOrbit", value.showPersonalOrbit)
    .put("showResonance", value.showResonance)
    .put("showNewReleases", value.showNewReleases)
    .put("releaseNotificationsEnabled", value.releaseNotificationsEnabled)
    .put("showAlbumsForYou", value.showAlbumsForYou)
    .put("showTrendingArtists", value.showTrendingArtists)
    .put("showCharts", value.showCharts)
    .put("fontPreset", value.fontPreset.name)
    .put("playerGesturesEnabled", value.playerGesturesEnabled)
    .put("swipeTrackChangeEnabled", value.swipeTrackChangeEnabled)
    .put("dockScrollEffect", value.dockScrollEffect.storageId)
    .put("doubleTapAction", value.doubleTapAction.name)
    .put("doubleTapSeekSeconds", value.doubleTapSeekSeconds)
    .put("longPressAction", value.longPressAction.name)
    .put("longPressSpeed", value.longPressSpeed.toDouble())
    .put("verticalSwipeAction", value.verticalSwipeAction.name)
    .put("canvasQuality", value.canvasQuality.name)
    .put("canvasSource", value.canvasSource.name)
    .put("visualPerformance", value.visualPerformance.name)
    .put("artworkCrop", value.artworkCrop.storageId)
    .put("liquidGlassEnabled", value.liquidGlassEnabled)
    .put("glassBlur", value.glassBlur)
    .put("glassTransparency", value.glassTransparency)
    .put("glassTint", value.glassTint)
    .put("glassLook", value.glassLook)
    .put("glassRefraction", value.glassRefraction)
    .put("motionArtworkWifiOnly", value.motionArtworkWifiOnly)
    .put("enhanceVideoMetadata", value.enhanceVideoMetadata)
    .put("keepScreenOnWhilePlaying", value.keepScreenOnWhilePlaying)
    .put("pureBlack", value.pureBlack)
    .put("startupAnimation", value.startupAnimation)
    .put("animationSpeed", value.animationSpeed.toDouble())
    .put("listEntrance", value.listEntrance.storageValue)
    .put("listEntranceOnlyFirst", value.listEntranceOnlyFirst)
    .put("tvMode", value.tvMode.storageId)
    .put("skin", value.skin.name)
    .put("prismAppearance", value.prism.appearance.name)
    .put("prismPlayerLayout", value.prism.playerLayout.name)
    .put("prismTranslucency", value.prism.translucency.name)
    .put("torqueAccent", value.torque.accent.name)
    .put("ivoryAppearance", value.ivory.appearance.name)
    .put("hapticFeedback", value.hapticFeedback)
    .put("immersiveHideStatusBar", value.immersive.hideStatusBar)
    .put("immersiveHideNavigationBar", value.immersive.hideNavigationBar)
    .put("immersiveFull", value.immersive.fullImmersive)
    .put("immersiveEverywhere", value.immersive.everywhere)
    .put("musicVideoPreference", value.musicVideoPreference.storageValue)
    .put("lastMusicVideoMode", value.lastMusicVideoMode)
    .put("playerFocusEnabled", value.playerFocusEnabled)
    .put("floatingNavEnabled", value.floatingNav.enabled)
    .put("floatingNavSide", value.floatingNav.side.storageId)
    .put("floatingNavAnchor", value.floatingNav.normalized().anchor.toDouble())
    .put("floatingNavHideBottomBar", value.floatingNav.hideBottomBar)
    .put("playerVisualMode", value.playerVisualMode.name)
    .put("playerBackground", value.playerBackground.name)
    .put("reactiveAuraPreset", value.reactiveAuraPreset.name)
    .put("reactiveAuraIntensity", value.reactiveAuraIntensity)
    .put("playerVolumeBar", value.playerVolumeBar)
    .put("playerComments", value.playerComments)
    .put("playerColorMode", value.playerColorMode.name)
    .put("playerColorAccent", value.playerColorAccent)

internal fun backupInterfaceSettingsFromJson(
    json: JSONObject?,
    legacyVisualMode: PlayerVisualMode = PlayerVisualMode.Cinema
): LevyraInterfaceSettings {
    if (json == null) return LevyraInterfaceSettings(playerVisualMode = legacyVisualMode).normalized()
    val visualMode = if (json.has("playerVisualMode")) {
        PlayerVisualMode.from(json.optString("playerVisualMode"))
    } else {
        legacyVisualMode
    }
    val backgroundMode = if (json.has("playerBackground")) {
        PlayerBackgroundMode.from(json.optString("playerBackground"))
    } else if (json.optBoolean("pureBlack", false)) {
        PlayerBackgroundMode.PureBlack
    } else {
        PlayerBackgroundMode.Dynamic
    }
    return LevyraInterfaceSettings(
        compactHome = json.optBoolean("compactHome"),
        showPersonalOrbit = json.optBoolean("showPersonalOrbit", true),
        showResonance = json.optBoolean("showResonance", true),
        showNewReleases = json.optBoolean("showNewReleases", true),
        releaseNotificationsEnabled = json.optBoolean("releaseNotificationsEnabled", false),
        showAlbumsForYou = json.optBoolean("showAlbumsForYou", true),
        showTrendingArtists = json.optBoolean("showTrendingArtists", true),
        showCharts = json.optBoolean("showCharts", true),
        fontPreset = LevyraFontPreset.from(json.optString("fontPreset")),
        playerGesturesEnabled = json.optBoolean("playerGesturesEnabled", true),
        swipeTrackChangeEnabled = json.optBoolean("swipeTrackChangeEnabled", true),
        dockScrollEffect = DockScrollEffect.from(json.optString("dockScrollEffect")),
        doubleTapAction = PlayerDoubleTapAction.from(json.optString("doubleTapAction")),
        doubleTapSeekSeconds = json.optInt("doubleTapSeekSeconds", 10),
        longPressAction = PlayerLongPressAction.from(json.optString("longPressAction")),
        longPressSpeed = json.optDouble("longPressSpeed", 2.0).toFloat(),
        verticalSwipeAction = PlayerVerticalSwipeAction.from(json.optString("verticalSwipeAction")),
        canvasQuality = LevyraCanvasQuality.from(json.optString("canvasQuality")),
        canvasSource = LevyraCanvasSource.from(json.optString("canvasSource")),
        visualPerformance = LevyraVisualPerformance.from(json.optString("visualPerformance")),
        artworkCrop = ArtworkCropMode.from(json.optString("artworkCrop")),
        liquidGlassEnabled = json.optBoolean("liquidGlassEnabled", true),
        glassBlur = json.optInt("glassBlur", LevyraInterfaceSettings.DEFAULT_GLASS_LEVEL),
        glassTransparency = json.optInt("glassTransparency", LevyraInterfaceSettings.DEFAULT_GLASS_LEVEL),
        glassTint = json.optInt("glassTint", LevyraInterfaceSettings.DEFAULT_GLASS_LEVEL),
        glassLook = json.optInt("glassLook", LevyraInterfaceSettings.DEFAULT_GLASS_LEVEL),
        glassRefraction = json.optBoolean("glassRefraction", true),
        motionArtworkWifiOnly = json.optBoolean("motionArtworkWifiOnly", false),
        enhanceVideoMetadata = json.optBoolean("enhanceVideoMetadata", false),
        keepScreenOnWhilePlaying = json.optBoolean("keepScreenOnWhilePlaying", false),
        pureBlack = json.optBoolean("pureBlack", false),
        startupAnimation = json.optBoolean("startupAnimation", true),
        animationSpeed = com.luc4n3x.levyra.domain.normalizeAnimationSpeed(
            json.optDouble("animationSpeed", com.luc4n3x.levyra.domain.DEFAULT_ANIMATION_SPEED.toDouble()).toFloat()
        ),
        listEntrance = com.luc4n3x.levyra.domain.ListEntranceStyle.fromStorage(json.optString("listEntrance")),
        listEntranceOnlyFirst = json.optBoolean("listEntranceOnlyFirst", false),
        tvMode = LevyraTvMode.from(json.optString("tvMode")),
        skin = com.luc4n3x.levyra.domain.LevyraSkin.from(json.optString("skin")),
        prism = com.luc4n3x.levyra.domain.PrismSettings.from(
            json.optString("prismAppearance"),
            json.optString("prismPlayerLayout"),
            json.optString("prismTranslucency")
        ),
        torque = com.luc4n3x.levyra.domain.TorqueSettings.from(json.optString("torqueAccent")),
        ivory = com.luc4n3x.levyra.domain.IvorySettings.from(json.optString("ivoryAppearance")),
        hapticFeedback = json.optBoolean("hapticFeedback", true),
        immersive = com.luc4n3x.levyra.domain.LevyraImmersiveSettings(
            hideStatusBar = json.optBoolean("immersiveHideStatusBar", false),
            hideNavigationBar = json.optBoolean("immersiveHideNavigationBar", false),
            fullImmersive = json.optBoolean("immersiveFull", false),
            everywhere = json.optBoolean("immersiveEverywhere", false)
        ),
        musicVideoPreference = com.luc4n3x.levyra.domain.MusicVideoPlaybackPreference.fromStorage(
            json.optString("musicVideoPreference")
        ),
        lastMusicVideoMode = json.optBoolean("lastMusicVideoMode", false),
        playerFocusEnabled = json.optBoolean("playerFocusEnabled", false),
        floatingNav = com.luc4n3x.levyra.domain.LevyraFloatingNavSettings(
            enabled = json.optBoolean("floatingNavEnabled", false),
            side = com.luc4n3x.levyra.domain.FloatingNavSide.from(json.optString("floatingNavSide")),
            anchor = json.optDouble(
                "floatingNavAnchor",
                com.luc4n3x.levyra.domain.LevyraFloatingNavSettings.DEFAULT_ANCHOR.toDouble()
            ).toFloat(),
            hideBottomBar = json.optBoolean("floatingNavHideBottomBar", false)
        ),
        playerVisualMode = visualMode,
        playerBackground = backgroundMode,
        reactiveAuraPreset = ReactiveAuraPreset.from(json.optString("reactiveAuraPreset")),
        reactiveAuraIntensity = json.optInt(
            "reactiveAuraIntensity",
            LevyraInterfaceSettings.DEFAULT_REACTIVE_AURA_INTENSITY
        ),
        playerVolumeBar = json.optBoolean("playerVolumeBar", true),
        playerComments = json.optBoolean("playerComments", true),
        playerColorMode = PlayerColorMode.from(json.optString("playerColorMode")),
        playerColorAccent = json.optInt("playerColorAccent", PlayerColorMode.DEFAULT_ACCENT)
    ).normalized()
}

private val LYRICS_FONT_BACKUP_ENTRY = Regex("fonts/lyrics/[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}\\.(ttf|otf)")

internal fun lyricsFontBackupEntry(id: String, format: LyricsFontFormat): String = "fonts/lyrics/$id.${format.extension}"

internal fun lyricsFontBackupEntryAllowed(name: String): Boolean = LYRICS_FONT_BACKUP_ENTRY.matches(name)

internal fun parseLyricsFontBackup(json: JSONArray, entries: Map<String, ByteArray>): List<LyricsFontBackupItem> =
    (0 until json.length()).mapNotNull { index ->
        val entry = json.optJSONObject(index)?.let(::lyricsFontEntryFromJson) ?: return@mapNotNull null
        val bytes = entries[lyricsFontBackupEntry(entry.id, entry.format)] ?: return@mapNotNull null
        LyricsFontBackupItem(entry, bytes)
    }
