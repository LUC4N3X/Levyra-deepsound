package com.luc4n3x.levyra.player

import android.content.Context
import android.os.Bundle
import android.provider.MediaStore
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.session.MediaConstants
import androidx.media3.session.SessionError
import com.luc4n3x.levyra.R
import com.luc4n3x.levyra.data.ChartsRepository
import com.luc4n3x.levyra.data.locallibrary.LOCAL_MEDIA_SOURCE
import com.luc4n3x.levyra.data.locallibrary.PreferredLocalAudio
import com.luc4n3x.levyra.data.locallibrary.LocalAlbumGroup
import com.luc4n3x.levyra.data.locallibrary.LocalArtistGroup
import com.luc4n3x.levyra.data.locallibrary.LocalLibraryCatalog
import com.luc4n3x.levyra.data.locallibrary.LocalLibraryRepository
import com.luc4n3x.levyra.data.locallibrary.LocalScanMode
import com.luc4n3x.levyra.data.locallibrary.buildLocalLibraryCatalog
import com.luc4n3x.levyra.data.locallibrary.mediaSessionArtworkUri
import com.luc4n3x.levyra.data.locallibrary.withoutPreferredLocalStream
import com.luc4n3x.levyra.data.FavoritesStore
import com.luc4n3x.levyra.data.LevyraPreferences
import com.luc4n3x.levyra.data.LevyraSmartMusicProfileStore
import com.luc4n3x.levyra.data.PlaybackResolver
import com.luc4n3x.levyra.data.collections.isPersonalCollectionTrack
import com.luc4n3x.levyra.data.PlaylistStore
import com.luc4n3x.levyra.data.TrackPayloadCodec
import com.luc4n3x.levyra.data.YoutubeMusicRepository
import com.luc4n3x.levyra.data.local.DownloadEntity
import com.luc4n3x.levyra.data.local.LevyraDatabase
import com.luc4n3x.levyra.data.local.LocalMediaEntity
import com.luc4n3x.levyra.domain.LevyraContentLocales
import com.luc4n3x.levyra.domain.AlbumHit
import com.luc4n3x.levyra.domain.LibrarySort
import com.luc4n3x.levyra.domain.LibrarySortDirection
import com.luc4n3x.levyra.domain.Playlist
import com.luc4n3x.levyra.domain.items
import com.luc4n3x.levyra.domain.SmartMusicProfile
import com.luc4n3x.levyra.domain.Track
import com.luc4n3x.levyra.feature.radio.RadioStation
import com.luc4n3x.levyra.feature.radio.RadioStore
import com.luc4n3x.levyra.feature.radio.adjacentLiveRadioStation
import com.luc4n3x.levyra.feature.radio.isLiveRadio
import com.luc4n3x.levyra.feature.search.searchQueryKey
import com.luc4n3x.levyra.feature.search.searchQueryTokens
import com.luc4n3x.levyra.player.queue.PersistentQueueEngine
import com.luc4n3x.levyra.player.queue.playbackQueueIdentity
import com.luc4n3x.levyra.ui.i18n.LevyraLiveRadioCatalog
import com.luc4n3x.levyra.ui.i18n.LevyraStrings
import com.luc4n3x.levyra.ui.i18n.radioLibraryCopy
import com.luc4n3x.levyra.ui.localizedRadioFavoriteGroups
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import timber.log.Timber
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.util.LinkedHashMap
import java.util.Locale

private fun <T> autoCatalog(maxEntries: Int): MutableMap<String, T> =
    java.util.Collections.synchronizedMap(object : LinkedHashMap<String, T>(64, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, T>?): Boolean = size > maxEntries
    })

internal data class AndroidAutoPageWindow(val offset: Int, val limit: Int) {
    companion object {
        fun of(page: Int, pageSize: Int, maxItems: Int = Int.MAX_VALUE): AndroidAutoPageWindow {
            val effectivePageSize = if (pageSize <= 0) maxItems else pageSize.coerceAtMost(maxItems)
            if (effectivePageSize <= 0) return AndroidAutoPageWindow(0, 0)
            val offset = page.coerceAtLeast(0).toLong() * effectivePageSize.toLong()
            if (offset > Int.MAX_VALUE) return AndroidAutoPageWindow(Int.MAX_VALUE, 0)
            return AndroidAutoPageWindow(offset.toInt(), effectivePageSize)
        }

        fun limited(limit: Int): AndroidAutoPageWindow = AndroidAutoPageWindow(0, limit.coerceAtLeast(0))
    }
}

internal fun <T> List<T>.androidAutoWindow(window: AndroidAutoPageWindow): List<T> {
    if (window.limit <= 0 || window.offset >= size) return emptyList()
    val end = (window.offset.toLong() + window.limit.toLong()).coerceAtMost(size.toLong()).toInt()
    return subList(window.offset, end).toList()
}

internal class AndroidAutoBrowseException(val code: Int, message: String) : Exception(message)

class AndroidAutoLibrary(
    context: Context,
    private val hasNetwork: () -> Boolean = { true },
    private val onChildrenChanged: (String) -> Unit = {}
) {
    private val appContext = context.applicationContext
    private val radioStore = RadioStore(appContext)
    private val localLibrary = LocalLibraryRepository.get(appContext)
    private val observerScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val radioFavoritesObserver by lazy {
        observerScope.launch {
            radioStore.observeFavorites()
                .combine(radioStore.observeFavoriteSort()) { favorites, sort -> favorites to sort }
                .combine(radioStore.observeFavoriteOrder()) { favoritesAndSort, order -> favoritesAndSort to order }
                .drop(1)
                .collect { onChildrenChanged(ID_RADIO_FAVORITES) }
        }
    }
    private val localRows: StateFlow<List<LocalMediaEntity>?> by lazy {
        localLibrary.availableMedia.stateIn(observerScope, SharingStarted.Eagerly, null).also { rows ->
            observerScope.launch {
                rows.filterNotNull().drop(1).collectLatest {
                    delay(LOCAL_CHANGE_SETTLE_MS)
                    LOCAL_LIST_IDS.forEach(onChildrenChanged)
                    localCatalogCache?.let { shown ->
                        shown.albumsById.keys.forEach(onChildrenChanged)
                        shown.artistsById.keys.forEach(onChildrenChanged)
                        shown.sectionIds.forEach(onChildrenChanged)
                    }
                }
            }
        }
    }
    @Volatile
    private var localCatalogCache: AutoLocalCatalog? = null
    private val favoritesStore = FavoritesStore(appContext)
    private val playlistStore = PlaylistStore(appContext)
    private val preferences = LevyraPreferences(appContext)
    private val smartProfileStore = LevyraSmartMusicProfileStore(appContext)
    private val database = LevyraDatabase.get(appContext)
    private val chartsRepository = ChartsRepository(appContext)
    private val musicRepository = YoutubeMusicRepository(appContext)
    private val resolver = PlaybackResolver.getInstance(appContext)
    private val queueEngine = PersistentQueueEngine.get(appContext)
    private val catalog = autoCatalog<Track>(1_024)
    private val folders = autoCatalog<MediaItem>(2_048)
    @Volatile
    private var foldersLocale: String? = null
    private val albumFolders = autoCatalog<Pair<String, String>>(1_024)
    private val artistFolders = autoCatalog<String>(1_024)
    private val searchAlbums = autoCatalog<AlbumHit>(512)
    private val searchCacheLock = Any()
    private val searchCache = object : LinkedHashMap<String, TimedItems>(
        MAX_SEARCH_CACHE_ENTRIES,
        0.75f,
        true
    ) {
        override fun removeEldestEntry(
            eldest: MutableMap.MutableEntry<String, TimedItems>?
        ): Boolean = size > MAX_SEARCH_CACHE_ENTRIES
    }

    fun root(): MediaItem = folder(
        ID_ROOT,
        appContext.getString(R.string.car_root_title),
        appContext.getString(R.string.car_root_subtitle)
    )

    suspend fun children(parentId: String, page: Int = 0, pageSize: Int = 0): List<MediaItem> = withContext(Dispatchers.IO) {
        val window = AndroidAutoPageWindow.of(page, pageSize, MAX_PAGE_ITEMS)
        when (parentId) {
            ID_ROOT -> rootChildren().androidAutoWindow(window)
            ID_HOME -> homeChildren().androidAutoWindow(window)
            ID_QUEUE -> queueTracks(window).map { trackItem(it) }
            ID_RECOMMENDED -> smartRecommended().androidAutoWindow(window).map { trackItem(it) }
            ID_ALBUMS -> albumChildren().androidAutoWindow(window)
            ID_ARTISTS -> artistChildren().androidAutoWindow(window)
            ID_HOME_DRIVER -> drivingMix().androidAutoWindow(window).map { trackItem(it) }
            ID_HOME_TOP_IT -> topLocal().androidAutoWindow(window).map { trackItem(it) }
            ID_HOME_OFFLINE -> downloads(window).map { trackItem(it) }
            ID_FLOW -> flowTracks().androidAutoWindow(window).map { trackItem(it) }
            ID_AUTO_HOME_RECOMMENDED -> smartRecommended().androidAutoWindow(window).map { trackItem(it) }
            ID_AUTO_HOME_FLOW -> flowTracks().androidAutoWindow(window).map { trackItem(it) }
            ID_FAVORITES -> favorites(window).map { trackItem(it) }
            ID_DOWNLOADS -> downloads(window).map { trackItem(it) }
            ID_RECENTS -> recents(window).map { trackItem(it) }
            ID_PLAYLISTS -> playlists(window).map { playlist -> playlistFolder(playlist) }
            ID_RADIO_FAVORITES -> radioFavoriteItems().androidAutoWindow(window)
            ID_LOCAL -> localRootChildren().androidAutoWindow(window)
            ID_LOCAL_SONGS, ID_LOCAL_ALBUMS, ID_LOCAL_ARTISTS -> localListChildren(parentId, page, pageSize)
            else -> when {
                parentId.startsWith(ID_LOCAL_SECTION_PREFIX) ||
                    parentId.startsWith(ID_LOCAL_ALBUM_PREFIX) || parentId.startsWith(ID_LOCAL_ARTIST_PREFIX) ->
                    localListChildren(parentId, page, pageSize)
                parentId.startsWith(ID_PLAYLIST_PREFIX) ->
                    playlistTracks(parentId.removePrefix(ID_PLAYLIST_PREFIX), window).map { trackItem(it) }
                parentId.startsWith(ID_ALBUM_PREFIX) -> albumTracks(parentId).androidAutoWindow(window).map { trackItem(it) }
                parentId.startsWith(ID_ARTIST_PREFIX) -> artistTracks(parentId).androidAutoWindow(window).map { trackItem(it) }
                else -> emptyList()
            }
        }
    }

    suspend fun item(mediaId: String): MediaItem = withContext(Dispatchers.IO) {
        localizedFolders()[mediaId] ?: findTrack(mediaId)?.let { trackItem(it, mediaId) } ?: when {
            mediaId == ID_ROOT -> root()
            mediaId == ID_HOME -> folder(
                ID_HOME,
                appContext.getString(R.string.car_home),
                appContext.getString(R.string.car_home_subtitle)
            )
            mediaId == ID_QUEUE -> folder(
                ID_QUEUE,
                appContext.getString(R.string.car_queue_title),
                appContext.getString(R.string.car_queue_subtitle)
            )
            mediaId == ID_RECOMMENDED -> folder(
                ID_RECOMMENDED,
                appContext.getString(R.string.car_recommended_title),
                appContext.getString(R.string.car_recommended_subtitle)
            )
            mediaId == ID_ALBUMS -> folder(
                ID_ALBUMS,
                appContext.getString(R.string.car_albums_title),
                appContext.getString(R.string.car_albums_subtitle)
            )
            mediaId == ID_ARTISTS -> folder(
                ID_ARTISTS,
                appContext.getString(R.string.car_artists_title),
                appContext.getString(R.string.car_artists_subtitle)
            )
            mediaId == ID_FLOW -> folder(
                ID_FLOW,
                appContext.getString(R.string.car_flow_title),
                appContext.getString(R.string.car_flow_subtitle)
            )
            mediaId == ID_AUTO_HOME_RECOMMENDED -> folder(
                ID_AUTO_HOME_RECOMMENDED,
                appContext.getString(R.string.car_home_recommended_title),
                appContext.getString(R.string.car_home_recommended_subtitle)
            )
            mediaId == ID_AUTO_HOME_FLOW -> folder(
                ID_AUTO_HOME_FLOW,
                appContext.getString(R.string.car_home_flow_title),
                appContext.getString(R.string.car_home_flow_subtitle)
            )
            mediaId == ID_HOME_DRIVER || mediaId == ID_HOME_OFFLINE || mediaId == ID_HOME_TOP_IT ->
                homeChildren().first { it.mediaId == mediaId }
            mediaId == ID_FAVORITES -> folder(
                ID_FAVORITES,
                appContext.getString(R.string.car_favorites),
                appContext.getString(R.string.car_favorites_subtitle)
            )
            mediaId == ID_DOWNLOADS -> folder(
                ID_DOWNLOADS,
                appContext.getString(R.string.car_downloads),
                appContext.getString(R.string.car_downloads_subtitle)
            )
            mediaId == ID_PLAYLISTS -> folder(
                ID_PLAYLISTS,
                appContext.getString(R.string.car_playlists),
                appContext.getString(R.string.car_playlists_subtitle)
            )
            mediaId == ID_RECENTS -> folder(
                ID_RECENTS,
                appContext.getString(R.string.car_recents_title),
                appContext.getString(R.string.car_recents_subtitle)
            )
            mediaId == ID_RADIO_FAVORITES -> radioFavoritesFolder()
            mediaId == ID_LOCAL || mediaId == ID_LOCAL_SONGS || mediaId == ID_LOCAL_ALBUMS || mediaId == ID_LOCAL_ARTISTS ->
                (listOf(localFolder()) + localRootChildren()).first { it.mediaId == mediaId }
            mediaId.startsWith(ID_RADIO_STATION_PREFIX) ->
                radioStore.favorites().firstOrNull { it.uuid == mediaId.removePrefix(ID_RADIO_STATION_PREFIX) }
                    ?.let { stationItem(it, groupTitle = null) }
                    ?: folder(mediaId, radioLibraryCopy(contentLanguage()).favorites, appContext.getString(R.string.car_item_unavailable))
            mediaId.startsWith(ID_LOCAL_SECTION_PREFIX) ->
                localSectionFolder(mediaId)
                    ?: LevyraStrings.forCode(contentLanguage()).let { strings -> folder(mediaId, strings.localOnDevice, strings.localFileUnavailable) }
            mediaId.startsWith(ID_LOCAL_ALBUM_PREFIX) -> localCatalog().albumsById[mediaId]?.let(::localAlbumFolder)
                ?: folder(mediaId, appContext.getString(R.string.car_albums_title), appContext.getString(R.string.car_album_unavailable))
            mediaId.startsWith(ID_LOCAL_ARTIST_PREFIX) -> localCatalog().artistsById[mediaId]?.let(::localArtistFolder)
                ?: folder(mediaId, appContext.getString(R.string.car_artists_title), appContext.getString(R.string.car_artist_unavailable))
            mediaId.startsWith(ID_LOCAL_TRACK_PREFIX) -> localTrackFor(mediaId)?.let { (track, parentId) -> localTrackItem(track, parentId) }
                ?: LevyraStrings.forCode(contentLanguage()).let { strings -> folder(mediaId, strings.localOnDevice, strings.localFileUnavailable) }
            mediaId.startsWith(ID_PLAYLIST_PREFIX) -> playlistStore.load(mediaId.removePrefix(ID_PLAYLIST_PREFIX))?.let { playlistFolder(it) }
                ?: folder(
                    mediaId,
                    appContext.getString(R.string.car_playlists),
                    appContext.getString(R.string.car_playlist_unavailable)
                )
            mediaId.startsWith(ID_ALBUM_PREFIX) -> albumFolders[mediaId]?.let { pair -> folder(mediaId, pair.first, pair.second) }
                ?: folder(
                    mediaId,
                    appContext.getString(R.string.car_albums_title),
                    appContext.getString(R.string.car_album_unavailable)
                )
            mediaId.startsWith(ID_ARTIST_PREFIX) -> artistFolders[mediaId]?.let { artist -> folder(mediaId, artist, appContext.getString(R.string.car_artist_folder_subtitle)) }
                ?: folder(
                    mediaId,
                    appContext.getString(R.string.car_artists_title),
                    appContext.getString(R.string.car_artist_unavailable)
                )
            else -> folder(
                mediaId,
                appContext.getString(R.string.car_root_title),
                appContext.getString(R.string.car_item_unavailable)
            )
        }
    }

    suspend fun search(query: String): List<MediaItem> = withContext(Dispatchers.IO) {
        val clean = query.voiceSearchQuery()
        if (clean.length < 2) return@withContext emptyList()
        searchItems(clean)
    }

    fun close() {
        observerScope.cancel()
        localCatalogCache = null
        synchronized(searchCacheLock) { searchCache.clear() }
        catalog.clear()
        searchAlbums.clear()
        folders.clear()
        albumFolders.clear()
        artistFolders.clear()
    }

    suspend fun playableItems(mediaItems: List<MediaItem>): List<MediaItem> = withContext(Dispatchers.IO) {
        mediaItems.mapNotNull { item ->
            try {
                playableItem(item)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: AndroidAutoBrowseException) {
                if (mediaItems.size == 1) throw error
                null
            } catch (error: Exception) {
                Timber.w("Android Auto item resolution failed: %s", error.javaClass.simpleName)
                null
            }
        }
    }

    suspend fun playableSelection(mediaItems: List<MediaItem>, startIndex: Int): MediaItem = withContext(Dispatchers.IO) {
        val index = startIndex.takeIf { it in mediaItems.indices } ?: 0
        val selectedId = mediaItems.getOrNull(index)?.mediaId.orEmpty()
        if (mediaItems.size == 1 && !selectedId.startsWith(ID_RADIO_STATION_PREFIX) && !selectedId.startsWith(ID_LOCAL_TRACK_PREFIX)) {
            return@withContext playableItem(mediaItems.single())
        }
        val request = selectionRequests.incrementAndGet()
        if (selectedId.startsWith(ID_RADIO_STATION_PREFIX)) return@withContext playableRadio(selectedId)
        if (selectedId.startsWith(ID_LOCAL_TRACK_PREFIX)) return@withContext playableLocal(selectedId)
        val tracks = mediaItems.map { item ->
            findTrack(item.mediaId)
                ?: item.mediaMetadata.extras?.getString(EXTRA_TRACK_PAYLOAD)?.let(TrackPayloadCodec::decode)
                ?: throw IllegalArgumentException("Android Auto track unavailable")
        }
        playableQueue(request, tracks, index)
    }

    internal fun spokenRequest(mediaItem: MediaItem): AndroidAutoSpokenRequest? {
        val request = mediaItem.requestMetadata
        val query = request.searchQuery ?: return null
        fun named(key: String) = request.extras?.getString(key)?.takeIf(String::isNotBlank)
        val title = named(MediaStore.EXTRA_MEDIA_TITLE)
        val album = named(MediaStore.EXTRA_MEDIA_ALBUM).takeIf { title == null }
        val spokenWords = query.voiceSearchQuery()
        val artistOnly = named(MediaStore.EXTRA_MEDIA_FOCUS) == MediaStore.Audio.Artists.ENTRY_CONTENT_TYPE
        val words = androidAutoNamedWords(spokenWords, title ?: album, named(MediaStore.EXTRA_MEDIA_ARTIST), artistOnly)
        val queries = listOf(words.cleanQuery(), spokenWords)
            .filter { searchQueryKey(it).isNotEmpty() }
            .distinct()
        return AndroidAutoSpokenRequest(queries, title, namesAlbum = album != null)
    }

    internal suspend fun playableSearch(spoken: AndroidAutoSpokenRequest): MediaItem = withContext(Dispatchers.IO) {
        val request = selectionRequests.incrementAndGet()
        val deviceSongs = deviceSongs()
        val matches = spoken.queries.firstNotNullOfOrNull { query ->
            searchOnDevice(query, deviceSongs, spoken).dropWhile { !fileStillThere(it) }.ifEmpty { null }
        }.orEmpty()
        val best = matches.firstOrNull() ?: searchSpokenOnline(spoken.queries.first())
            ?: throw AndroidAutoBrowseException(SessionError.ERROR_BAD_VALUE, appContext.getString(R.string.car_no_results))
        val queue = if (best.streamUrl.isLocalUri()) (matches + deviceSongs).distinctTracks() else listOf(best)
        playableQueue(request, queue, index = 0)
    }

    private fun fileStillThere(track: Track): Boolean {
        if (!track.streamUrl.isLocalUri() || localLibrary.contentReadable(track.streamUrl)) return true
        localLibrary.requestScan(LocalScanMode.Quick, force = true)
        return false
    }

    private suspend fun searchSpokenOnline(query: String): Track? {
        if (com.luc4n3x.levyra.data.locallibrary.LocalModePolicy.isEnabled()) return null
        val results = try {
            withTimeoutOrNull(SPOKEN_SEARCH_TIMEOUT_MS) { musicRepository.searchForAndroidAuto(query, contentLanguage()) }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            Timber.w("Android Auto spoken search failed: %s", error.javaClass.simpleName)
            throw AndroidAutoBrowseException(SessionError.ERROR_IO, LevyraStrings.forCode(contentLanguage()).networkTestUnknown)
        } ?: throw AndroidAutoBrowseException(SessionError.ERROR_IO, LevyraStrings.forCode(contentLanguage()).networkTestTimeout)
        return results.songs.firstOrNull() ?: results.videos.firstOrNull()
    }

    private suspend fun playableQueue(request: Long, tracks: List<Track>, index: Int): MediaItem {
        val ready = resolveAutoTrack(tracks[index])
        commitSelection(request) {
            val normalized = tracks.toMutableList().apply { this[index] = ready }.distinctBy(::playbackQueueIdentity)
            val selectedIndex = normalized.indexOfFirst { playbackQueueIdentity(it) == playbackQueueIdentity(ready) }
            queueEngine.replace(
                tracks = normalized.toMutableList().apply { this[selectedIndex] = ready },
                currentIndex = selectedIndex,
                keepPlaybackModes = true,
                radioEnabled = continuesWithRadio(ready)
            )
        }
        return buildPlaybackItem(ready)
    }

    private fun rootChildren(): List<MediaItem> {
        if (com.luc4n3x.levyra.data.locallibrary.LocalModePolicy.isEnabled()) {
            return listOf(
                localFolder(),
                folder(
                    ID_QUEUE,
                    appContext.getString(R.string.car_queue_title),
                    appContext.getString(R.string.car_queue_subtitle)
                ),
                folder(
                    ID_PLAYLISTS,
                    appContext.getString(R.string.car_playlists),
                    appContext.getString(R.string.car_playlists_subtitle)
                ),
                folder(
                    ID_FAVORITES,
                    appContext.getString(R.string.car_favorites),
                    appContext.getString(R.string.car_favorites_subtitle)
                ),
                folder(
                    ID_DOWNLOADS,
                    appContext.getString(R.string.car_downloads),
                    appContext.getString(R.string.car_downloads_subtitle)
                )
            )
        }
        return listOf(
        folder(
            ID_HOME,
            appContext.getString(R.string.car_home),
            appContext.getString(R.string.car_home_subtitle)
        ),
        folder(
            ID_QUEUE,
            appContext.getString(R.string.car_queue_title),
            appContext.getString(R.string.car_queue_subtitle)
        ),
        folder(
            ID_RECOMMENDED,
            appContext.getString(R.string.car_recommended_title),
            appContext.getString(R.string.car_recommended_subtitle)
        ),
        folder(
            ID_ALBUMS,
            appContext.getString(R.string.car_albums_title),
            appContext.getString(R.string.car_albums_subtitle)
        ),
        folder(
            ID_ARTISTS,
            appContext.getString(R.string.car_artists_title),
            appContext.getString(R.string.car_artists_subtitle)
        ),
        folder(
            ID_FLOW,
            appContext.getString(R.string.car_flow_title),
            appContext.getString(R.string.car_flow_subtitle)
        ),
        folder(
            ID_FAVORITES,
            appContext.getString(R.string.car_favorites),
            appContext.getString(R.string.car_favorites_subtitle)
        ),
        radioFavoritesFolder(),
        localFolder(),
        folder(
            ID_DOWNLOADS,
            appContext.getString(R.string.car_downloads),
            appContext.getString(R.string.car_downloads_subtitle)
        ),
        folder(
            ID_PLAYLISTS,
            appContext.getString(R.string.car_playlists),
            appContext.getString(R.string.car_playlists_subtitle)
        ),
        folder(
            ID_RECENTS,
            appContext.getString(R.string.car_recents_title),
            appContext.getString(R.string.car_recents_subtitle)
        )
    )
    }

    private fun homeChildren(): List<MediaItem> = listOf(
        folder(
            ID_AUTO_HOME_RECOMMENDED,
            appContext.getString(R.string.car_home_recommended_title),
            appContext.getString(R.string.car_home_recommended_subtitle)
        ),
        radioFavoritesFolder(),
        localFolder(),
        folder(
            ID_HOME_DRIVER,
            appContext.getString(R.string.car_home_driver_title),
            appContext.getString(R.string.car_home_driver_subtitle)
        ),
        folder(
            ID_HOME_OFFLINE,
            appContext.getString(R.string.car_home_offline_title),
            appContext.getString(R.string.car_home_offline_subtitle)
        ),
        folder(
            ID_HOME_TOP_IT,
            appContext.getString(R.string.car_home_top_local_title),
            appContext.getString(R.string.car_home_top_local_subtitle)
        ),
        folder(
            ID_AUTO_HOME_FLOW,
            appContext.getString(R.string.car_home_flow_title),
            appContext.getString(R.string.car_home_flow_subtitle)
        )
    )

    private fun localizedFolders(): MutableMap<String, MediaItem> {
        val locale = "${appContext.resources.configuration.locales[0].toLanguageTag()}|${contentLanguage()}"
        if (locale != foldersLocale) {
            folders.clear()
            foldersLocale = locale
        }
        return folders
    }

    private fun folder(
        id: String,
        title: String,
        subtitle: String,
        artwork: String = "",
        extras: Bundle? = null
    ): MediaItem {
        return localizedFolders().getOrPut(id) {
            MediaItem.Builder()
                .setMediaId(id)
                .setMediaMetadata(
                    MediaMetadata.Builder()
                        .setTitle(title)
                        .setSubtitle(subtitle)
                        .setDescription(subtitle)
                        .setIsBrowsable(true)
                        .setIsPlayable(false)
                        .setExtras(extras)
                        .apply { mediaSessionArtworkUri(artwork)?.let(::setArtworkUri) }
                        .build()
                )
                .build()
        }
    }

    private fun radioFavoritesFolder(): MediaItem = folder(
        ID_RADIO_FAVORITES,
        radioLibraryCopy(contentLanguage()).favorites,
        LevyraLiveRadioCatalog.forCode(contentLanguage()).live,
        extras = contentStyle(MediaConstants.EXTRAS_KEY_CONTENT_STYLE_PLAYABLE, MediaConstants.EXTRAS_VALUE_CONTENT_STYLE_GRID_ITEM)
    )

    private fun localFolder(): MediaItem {
        val strings = LevyraStrings.forCode(contentLanguage())
        return folder(ID_LOCAL, strings.localOnDevice, strings.localOnDeviceSubtitle)
    }

    private fun localRootChildren(): List<MediaItem> {
        val strings = LevyraStrings.forCode(contentLanguage())
        return listOf(
            folder(ID_LOCAL_SONGS, strings.songs, strings.localOnDevice),
            folder(
                ID_LOCAL_ALBUMS,
                appContext.getString(R.string.car_albums_title),
                strings.localOnDevice,
                extras = localListStyle(ID_LOCAL_ALBUMS)
            ),
            folder(ID_LOCAL_ARTISTS, appContext.getString(R.string.car_artists_title), strings.localOnDevice)
        )
    }

    private fun localListStyle(listId: String): Bundle? = if (listId == ID_LOCAL_ALBUMS) {
        contentStyle(MediaConstants.EXTRAS_KEY_CONTENT_STYLE_BROWSABLE, MediaConstants.EXTRAS_VALUE_CONTENT_STYLE_GRID_ITEM)
    } else {
        null
    }

    private fun localListId(parentId: String): String =
        parentId.removePrefix(ID_LOCAL_SECTION_PREFIX).substringBefore(LOCAL_TRACK_SEPARATOR)

    private suspend fun localListChildren(parentId: String, page: Int, pageSize: Int): List<MediaItem> {
        val local = localCatalog()
        val listId = localListId(parentId)
        return when (listId) {
            ID_LOCAL_SONGS -> localListPage(parentId, page, pageSize, local.catalog.songs, local.songSections, { it.largeThumbnailUrl }) {
                localTrackItem(it, ID_LOCAL_SONGS)
            }
            ID_LOCAL_ALBUMS ->
                localListPage(parentId, page, pageSize, local.catalog.albums, local.albumSections, { it.artworkModel }, ::localAlbumFolder)
            ID_LOCAL_ARTISTS ->
                localListPage(parentId, page, pageSize, local.catalog.artists, local.artistSections, { it.artworkModel }, ::localArtistFolder)
            else ->
                localListPage(parentId, page, pageSize, local.tracksOf(listId).orEmpty(), local.trackSections(listId), { it.largeThumbnailUrl }) {
                    localTrackItem(it, listId)
                }
        }
    }

    private fun <T> localListPage(
        parentId: String,
        page: Int,
        pageSize: Int,
        items: List<T>,
        sections: Map<String, List<T>>,
        artworkOf: (T) -> String,
        toItem: (T) -> MediaItem
    ): List<MediaItem> {
        val window = AndroidAutoPageWindow.of(page, pageSize, MAX_PAGE_ITEMS)
        val section = parentId.takeIf { it.startsWith(ID_LOCAL_SECTION_PREFIX) }?.substringAfter(LOCAL_TRACK_SEPARATOR)
        val members = if (sections.isEmpty() && section == null) items else sections[section]
        if (members != null) return members.androidAutoWindow(window).map(toItem)
        val listId = localListId(parentId)
        val subtitle = LevyraStrings.forCode(contentLanguage()).localOnDevice
        return sections.androidAutoSectionFolders(section, MAX_FOLDER_TRACKS).entries.toList()
            .androidAutoWindow(window)
            .map { (label, first) ->
                folder(
                    localSectionId(listId, label),
                    label,
                    subtitle,
                    artwork = artworkOf(first),
                    extras = localListStyle(listId)
                )
            }
    }

    private suspend fun localSectionFolder(mediaId: String): MediaItem? {
        val listId = localListId(mediaId)
        val group = androidAutoSectionGroup(mediaId.substringAfter(LOCAL_TRACK_SEPARATOR), MAX_FOLDER_TRACKS)
        return listOf(listId, localSectionId(listId, group)).firstNotNullOfOrNull { parentId ->
            localListChildren(parentId, page = 0, pageSize = 0).firstOrNull { it.mediaId == mediaId }
        }
    }

    private fun contentStyle(key: String, value: Int): Bundle = Bundle().apply { putInt(key, value) }

    private suspend fun radioFavoriteItems(): List<MediaItem> {
        radioFavoritesObserver.start()
        val favorites = radioStore.favorites()
        if (favorites.isEmpty()) return emptyList()
        val groups = localizedRadioFavoriteGroups(favorites, radioStore.observeFavoriteSort().first(), contentLanguage(), radioStore.favoriteOrder())
        return groups.flatMap { group -> group.items.map { stationItem(it, group.title) } }
    }

    fun radioSkipTrackIds(): Flow<Set<String>> = radioStore.observeFavorites().map { favorites ->
        if (favorites.size < 2) emptySet() else favorites.mapTo(HashSet()) { "live-radio:${it.uuid}" }
    }

    suspend fun favoriteRadioStation(trackId: String): RadioStation? =
        radioStore.favorites().firstOrNull { "live-radio:${it.uuid}" == trackId }

    suspend fun adjacentRadioStation(currentTrackId: String, forward: Boolean): RadioStation? = withContext(Dispatchers.IO) {
        val favorites = radioStore.favorites()
        val ordered = localizedRadioFavoriteGroups(favorites, radioStore.observeFavoriteSort().first(), contentLanguage(), radioStore.favoriteOrder())
            .flatMap { it.items }
        adjacentLiveRadioStation(ordered, currentTrackId, forward)
    }

    suspend fun playableRadioStation(station: RadioStation): MediaItem = withContext(Dispatchers.IO) {
        playableRadio(ID_RADIO_STATION_PREFIX + station.uuid)
    }

    private fun stationItem(station: RadioStation, groupTitle: String?): MediaItem {
        val subtitle = listOf(station.country.ifBlank { station.language }, station.qualityLabel)
            .filter { it.isNotBlank() }
            .joinToString(" · ")
        val extras = groupTitle?.let { title ->
            Bundle().apply { putString(MediaConstants.EXTRAS_KEY_CONTENT_STYLE_GROUP_TITLE, title) }
        }
        return MediaItem.Builder()
            .setMediaId(ID_RADIO_STATION_PREFIX + station.uuid)
            .setMediaMetadata(
                MediaMetadata.Builder()
                    .setTitle(station.name)
                    .setSubtitle(subtitle)
                    .setDescription(subtitle)
                    .setIsBrowsable(false)
                    .setIsPlayable(true)
                    .setMediaType(MediaMetadata.MEDIA_TYPE_RADIO_STATION)
                    .setExtras(extras)
                    .apply { mediaSessionArtworkUri(station.safeFaviconUrl)?.let(::setArtworkUri) }
                    .build()
            )
            .build()
    }

    private suspend fun playableRadio(mediaId: String): MediaItem {
        val languageCode = contentLanguage()
        val uuid = mediaId.removePrefix(ID_RADIO_STATION_PREFIX)
        val station = radioStore.favorites().firstOrNull { it.uuid == uuid }
            ?: throw AndroidAutoBrowseException(SessionError.ERROR_BAD_VALUE, LevyraLiveRadioCatalog.streamUnavailable(languageCode))
        val stream = station.preferredStreamUrl
        if (stream.isBlank()) {
            throw AndroidAutoBrowseException(SessionError.ERROR_NOT_SUPPORTED, LevyraLiveRadioCatalog.streamUnavailable(languageCode))
        }
        if (!hasNetwork()) {
            throw AndroidAutoBrowseException(SessionError.ERROR_IO, LevyraLiveRadioCatalog.forCode(languageCode).internetRequired)
        }
        val track = station.toTrack(stream, station.safeFaviconUrl)
        currentCoroutineContext().ensureActive()
        if (queueEngine.isTransientPlaybackActive) {
            queueEngine.replaceTransient(listOf(track), 0)
        } else {
            if (queueEngine.state.value.tracks.isEmpty()) {
                queueEngine.restore(
                    fallbackTracks = emptyList(),
                    fallbackIndex = -1,
                    fallbackPositionMs = 0L,
                    fallbackRadioEnabled = true
                )
            }
            queueEngine.beginTransientPlayback(queueEngine.state.value, listOf(track), 0)
        }
        radioStore.savePlaybackStation(station)
        radioStore.recordRecent(station, System.currentTimeMillis())
        return buildPlaybackItem(track)
    }

    private suspend fun leaveAutoRadio() {
        if (queueEngine.state.value.currentTrack?.isLiveRadio() != true) return
        val preserved = queueEngine.transientPreservedSnapshot ?: return
        queueEngine.endTransientPlayback(preserved)
        radioStore.savePlaybackStation(null)
    }

    private suspend fun localCatalog(): AutoLocalCatalog {
        if (!localLibrary.refreshPermission()) {
            throw AndroidAutoBrowseException(
                SessionError.ERROR_PERMISSION_DENIED,
                LevyraStrings.forCode(contentLanguage()).localPermissionRequired
            )
        }
        val rows = localRows.filterNotNull().first()
        val settings = preferences.interfaceSettings()
        val sort = settings.librarySort to settings.librarySortDirection
        localCatalogCache?.takeIf { it.rows === rows && it.sort == sort }?.let { return it }
        val catalog = withContext(Dispatchers.Default) { buildLocalLibraryCatalog(rows, sort.first, sort.second) }
        folders.clear()
        return AutoLocalCatalog(
            rows = rows,
            sort = sort,
            catalog = catalog,
            albumsById = catalog.albums.associateBy { ID_LOCAL_ALBUM_PREFIX + it.key.sha256().take(22) },
            artistsById = catalog.artists.associateBy { ID_LOCAL_ARTIST_PREFIX + it.key.sha256().take(22) }
        ).also { localCatalogCache = it }
    }

    private fun localAlbumFolder(album: LocalAlbumGroup): MediaItem {
        val strings = LevyraStrings.forCode(contentLanguage())
        val subtitle = listOf(
            album.artist.ifBlank { strings.localUnknownArtist },
            appContext.resources.getQuantityString(R.plurals.car_tracks_count, album.tracks.size, album.tracks.size)
        ).joinToString(" · ")
        return folder(
            ID_LOCAL_ALBUM_PREFIX + album.key.sha256().take(22),
            album.title.ifBlank { strings.localUnknownAlbum },
            subtitle,
            artwork = album.artworkModel
        )
    }

    private fun localArtistFolder(artist: LocalArtistGroup): MediaItem = folder(
        ID_LOCAL_ARTIST_PREFIX + artist.key.sha256().take(22),
        artist.name.ifBlank { LevyraStrings.forCode(contentLanguage()).localUnknownArtist },
        appContext.resources.getQuantityString(R.plurals.car_tracks_count, artist.tracks.size, artist.tracks.size),
        artwork = artist.artworkModel
    )

    private fun localTrackItem(track: Track, parentId: String): MediaItem {
        val display = if (track.artist.isBlank()) {
            track.copy(artist = LevyraStrings.forCode(contentLanguage()).localUnknownArtist)
        } else {
            track
        }
        return trackItem(display, localTrackMediaId(parentId, track))
    }

    private fun localTrackMediaId(parentId: String, track: Track): String =
        ID_LOCAL_TRACK_PREFIX + parentId + LOCAL_TRACK_SEPARATOR + localTrackKey(track)

    private fun localTrackKey(track: Track): String = track.streamUrl.sha256().take(24)

    private suspend fun localTrackFor(mediaId: String): Pair<Track, String>? {
        val parentId = mediaId.removePrefix(ID_LOCAL_TRACK_PREFIX).substringBeforeLast(LOCAL_TRACK_SEPARATOR)
        val key = mediaId.substringAfterLast(LOCAL_TRACK_SEPARATOR)
        val track = localCatalog().tracksOf(parentId)?.firstOrNull { localTrackKey(it) == key } ?: return null
        return track to parentId
    }

    private suspend fun playableLocal(mediaId: String): MediaItem {
        val parentId = mediaId.removePrefix(ID_LOCAL_TRACK_PREFIX).substringBeforeLast(LOCAL_TRACK_SEPARATOR)
        val key = mediaId.substringAfterLast(LOCAL_TRACK_SEPARATOR)
        val tracks = localCatalog().tracksOf(parentId).orEmpty()
        val index = tracks.indexOfFirst { localTrackKey(it) == key }
        if (index < 0 || !localLibrary.contentReadable(tracks[index].streamUrl)) {
            localLibrary.requestScan(LocalScanMode.Quick, force = true)
            throw AndroidAutoBrowseException(SessionError.ERROR_IO, LevyraStrings.forCode(contentLanguage()).localFileUnavailable)
        }
        leaveAutoRadio()
        currentCoroutineContext().ensureActive()
        queueEngine.replace(tracks = tracks, currentIndex = index, keepPlaybackModes = true, radioEnabled = false)
        return buildPlaybackItem(tracks[index])
    }

    private fun playlistFolder(playlist: Playlist): MediaItem {
        val id = ID_PLAYLIST_PREFIX + playlist.id
        return folder(
            id,
            playlist.name,
            appContext.resources.getQuantityString(R.plurals.car_tracks_count, playlist.size, playlist.size)
        )
    }

    private fun trackItem(track: Track, forcedMediaId: String? = null): MediaItem {
        val mediaId = forcedMediaId ?: trackMediaId(track)
        catalog[mediaId] = track
        val art = track.largeThumbnailUrl.ifBlank { track.thumbnailUrl }
        val extras = Bundle().apply {
            if (!mediaId.startsWith(ID_LOCAL_TRACK_PREFIX)) putString(EXTRA_TRACK_PAYLOAD, TrackPayloadCodec.encode(track.copy(streamUrl = streamUrlForPayload(track))))
            putString(EXTRA_SOURCE, track.source)
        }
        val metadata = MediaMetadata.Builder()
            .setTitle(track.title)
            .setArtist(track.artist)
            .setAlbumTitle(track.album)
            .setSubtitle(track.artist.ifBlank { track.source })
            .setDescription(track.source)
            .setIsBrowsable(false)
            .setIsPlayable(true)
            .setDurationMs(track.durationMs.takeIf { it > 0L })
            .setExtras(extras)
            .apply { mediaSessionArtworkUri(art)?.let(::setArtworkUri) }
            .build()
        return MediaItem.Builder()
            .setMediaId(mediaId)
            .setMediaMetadata(metadata)
            .apply { if (track.streamUrl.isNotBlank()) setUri(track.streamUrl) }
            .build()
    }

    private val selectionRequests = java.util.concurrent.atomic.AtomicLong()
    private val selectionMutex = Mutex()

    private suspend fun ensureLatestSelection(request: Long) {
        currentCoroutineContext().ensureActive()
        if (request != selectionRequests.get()) throw CancellationException("Android Auto selection superseded")
    }

    private suspend fun commitSelection(request: Long, update: () -> Unit) {
        selectionMutex.withLock {
            ensureLatestSelection(request)
            leaveAutoRadio()
            ensureLatestSelection(request)
            update()
        }
    }

    private suspend fun playableItem(mediaItem: MediaItem): MediaItem {
        val request = selectionRequests.incrementAndGet()
        if (mediaItem.mediaId.startsWith(ID_RADIO_STATION_PREFIX)) return playableRadio(mediaItem.mediaId)
        if (mediaItem.mediaId.startsWith(ID_LOCAL_TRACK_PREFIX)) return playableLocal(mediaItem.mediaId)
        if (!mediaItem.mediaId.startsWith(ID_TRACK_PREFIX) && mediaItem.localConfiguration?.uri != null) return mediaItem
        val mediaId = mediaItem.mediaId
        val track = findTrack(mediaId)
            ?: mediaItem.mediaMetadata.extras?.getString(EXTRA_TRACK_PAYLOAD)?.let(TrackPayloadCodec::decode)
            ?: return mediaItem
        val ready = resolveAutoTrack(track)
        commitSelection(request) {
            val queueSnapshot = queueEngine.state.value
            val queueIndex = queueSnapshot.tracks.indexOfFirst { playbackQueueIdentity(it) == playbackQueueIdentity(track) }
            if (queueIndex >= 0) {
                queueEngine.select(queueIndex, positionMs = 0L, rememberCurrent = true)
                queueEngine.updateTrackAt(queueIndex, ready)
            } else {
                queueEngine.replace(
                    tracks = listOf(ready),
                    currentIndex = 0,
                    keepPlaybackModes = true,
                    radioEnabled = continuesWithRadio(ready)
                )
            }
        }
        return buildPlaybackItem(ready)
    }

    private fun continuesWithRadio(track: Track): Boolean =
        !com.luc4n3x.levyra.data.locallibrary.LocalModePolicy.isEnabled() &&
            !track.withoutPreferredLocalStream().streamUrl.isLocalUri()

    private suspend fun resolveAutoTrack(requestedTrack: Track): Track {
        val localAudio = PreferredLocalAudio.get(appContext)
        val track = localAudio.streamedIdentity(requestedTrack)
        return localAudio.streamOrCopy(track) { resolveAutoSource(track) }
    }

    private suspend fun resolveAutoSource(track: Track): Track = when {
        track.source == LOCAL_MEDIA_SOURCE && !fileStillThere(track) ->
            throw AndroidAutoBrowseException(SessionError.ERROR_IO, LevyraStrings.forCode(contentLanguage()).localFileUnavailable)
        track.streamUrl.isLocalUri() -> track
        com.luc4n3x.levyra.data.locallibrary.LocalModePolicy.isEnabled() ->
            track.id.takeIf(String::isNotBlank)
                ?.let { database.downloadedTracksDao().byTrackId(it) }
                ?.let { track.copy(streamUrl = it.uri.trim(), videoStreamUrl = "") }
                ?: resolver.resolve(track)
        track.isPersonalCollectionTrack() -> resolver.resolve(track)
        else -> resolver.resolve(track.ensureYoutubeIdentity())
    }

    private suspend fun Track.ensureYoutubeIdentity(): Track {
        if (streamUrl.isNotBlank() && !streamUrl.isLocalUri()) return this
        if (videoUrl.isNotBlank() && !id.startsWith("chart-", true) && !id.startsWith("auto-", true)) return this
        val match = musicRepository.searchSongMatch(title.cleanQuery(), artist.cleanQuery(), contentLanguage())
            ?: return this
        return match.copy(
            title = title.ifBlank { match.title },
            artist = artist.ifBlank { match.artist },
            album = album.ifBlank { match.album },
            thumbnailUrl = thumbnailUrl.ifBlank { match.thumbnailUrl },
            largeThumbnailUrl = largeThumbnailUrl.ifBlank { match.largeThumbnailUrl },
            accentStart = accentStart,
            accentEnd = accentEnd
        )
    }

    private fun buildPlaybackItem(track: Track): MediaItem {
        return LevyraMediaItemFactory.build(track)
    }

    private fun trackMediaId(track: Track): String {
        return ID_TRACK_PREFIX + playbackQueueIdentity(track).sha256().take(24)
    }

    private suspend fun findTrack(mediaId: String): Track? {
        catalog[mediaId]?.let { return it }
        if (!mediaId.startsWith(ID_TRACK_PREFIX)) return null
        fun List<Track>.matching(): Track? = firstOrNull { trackMediaId(it) == mediaId }
        val known = queueEngine.state.value.tracks.matching()
            ?: musicRepository.cachedTracks().matching()
            ?: favoritesStore.load().matching()
            ?: preferences.loadRecentSearches().matching()
            ?: playlistStore.loadAll().asSequence().flatMap { it.tracks.asSequence() }.firstOrNull { trackMediaId(it) == mediaId }
            ?: deviceSongs().matching()
        if (known != null) return known.also { catalog[mediaId] = it }
        var offset = 0
        while (true) {
            currentCoroutineContext().ensureActive()
            val page = downloads(AndroidAutoPageWindow(offset, MAX_PAGE_ITEMS))
            page.matching()?.let { return it.also { track -> catalog[mediaId] = track } }
            if (page.size < MAX_PAGE_ITEMS) return null
            offset += MAX_PAGE_ITEMS
        }
    }

    private suspend fun queueTracks(window: AndroidAutoPageWindow = DERIVED_WINDOW): List<Track> = withContext(Dispatchers.IO) {
        if (queueEngine.state.value.tracks.isEmpty()) {
            queueEngine.restore(
                fallbackTracks = emptyList(),
                fallbackIndex = -1,
                fallbackPositionMs = 0L,
                fallbackRadioEnabled = true
            )
        }
        val tracks = queueEngine.state.value.tracks
        if (com.luc4n3x.levyra.data.locallibrary.LocalModePolicy.isEnabled()) localModeTracks(tracks).androidAutoWindow(window) else tracks.androidAutoWindow(window)
    }

    private suspend fun favorites(window: AndroidAutoPageWindow = DERIVED_WINDOW): List<Track> = withContext(Dispatchers.IO) {
        val tracks = favoritesStore.load().distinctTracks()
        if (com.luc4n3x.levyra.data.locallibrary.LocalModePolicy.isEnabled()) localModeTracks(tracks).androidAutoWindow(window) else tracks.androidAutoWindow(window)
    }

    private suspend fun recents(window: AndroidAutoPageWindow = DERIVED_WINDOW): List<Track> = withContext(Dispatchers.IO) {
        preferences.loadRecentSearches().distinctTracks().androidAutoWindow(window)
    }

    private suspend fun downloads(window: AndroidAutoPageWindow = DERIVED_WINDOW): List<Track> = withContext(Dispatchers.IO) {
        database.downloadedTracksDao()
            .page(limit = window.limit, offset = window.offset)
            .map { it.toAutoTrack() }
    }

    private suspend fun playlists(window: AndroidAutoPageWindow = PLAYLIST_WINDOW): List<Playlist> = withContext(Dispatchers.IO) {
        val all = playlistStore.loadAll()
        if (!com.luc4n3x.levyra.data.locallibrary.LocalModePolicy.isEnabled()) return@withContext all.androidAutoWindow(window)
        val downloads = downloadedTracksById()
        all.filter { localModeTracks(it.tracks + it.albums.flatMap { album -> album.tracks }, downloads).isNotEmpty() }
            .androidAutoWindow(window)
    }

    private suspend fun playlistTracks(
        playlistId: String,
        window: AndroidAutoPageWindow = DERIVED_WINDOW
    ): List<Track> = withContext(Dispatchers.IO) {
        val playlist = playlistStore.load(playlistId) ?: return@withContext emptyList()
        if (!com.luc4n3x.levyra.data.locallibrary.LocalModePolicy.isEnabled()) return@withContext playlist.tracks.distinctTracks().androidAutoWindow(window)
        localModeTracks(playlist.items().flatMap { item ->
            when (item) {
                is com.luc4n3x.levyra.domain.PlaylistItem.Song -> listOf(item.track)
                is com.luc4n3x.levyra.domain.PlaylistItem.Album -> item.entry.tracks
            }
        }.distinctTracks()).androidAutoWindow(window)
    }

    private suspend fun downloadedTracksById(): Map<String, DownloadEntity> =
        database.downloadedTracksDao().all().filter { it.trackId.isNotBlank() }.associateBy { it.trackId }

    private suspend fun localModeTracks(
        tracks: List<Track>,
        downloads: Map<String, DownloadEntity>? = null
    ): List<Track> {
        val byId = downloads ?: downloadedTracksById()
        return tracks.mapNotNull { track ->
            when {
                com.luc4n3x.levyra.data.locallibrary.isLocalModePlayableTrack(track) -> track
                else -> byId[track.id]?.let { track.copy(streamUrl = it.uri.trim(), videoStreamUrl = "") }
            }
        }
    }

    private fun contentLanguage(): String = preferences.languageCode()

    private suspend fun topLocal(): List<Track> = withContext(Dispatchers.IO) {
        val locale = LevyraContentLocales.forLanguage(contentLanguage())
        val ranked = runCatching { chartsRepository.topSongs(locale.chartCountry, 40) }.getOrDefault(emptyList())
        runCatching { chartsRepository.officialChartArtwork(ranked, locale.chartCountry) }.getOrDefault(ranked).distinctTracks().take(40)
    }

    private suspend fun drivingMix(): List<Track> = withContext(Dispatchers.IO) {
        val mixed = buildList {
            addAll(favorites().filter { it.energy >= 55 }.take(18))
            addAll(recents().filter { it.energy >= 50 }.take(18))
            addAll(downloads().take(12))
            addAll(topLocal().take(16))
        }
        mixed.distinctTracks().take(MAX_FOLDER_TRACKS)
    }

    private suspend fun flowTracks(): List<Track> = withContext(Dispatchers.IO) {
        val local = buildList {
            addAll(favorites())
            addAll(recents())
            addAll(downloads())
        }.distinctTracks()
        if (local.size >= 16) return@withContext local.sortedByDescending { it.replayScore + it.cacheScore + it.energy }.take(MAX_FOLDER_TRACKS)
        val languageCode = contentLanguage()
        val query = LevyraContentLocales.forLanguage(languageCode).homeQueries.joinToString(" ")
        val fallback = runCatching { musicRepository.search(query, 36, languageCode) }.getOrDefault(emptyList())
        (local + fallback).distinctTracks().take(MAX_FOLDER_TRACKS)
    }

    private suspend fun searchItems(query: String): List<MediaItem> = withContext(Dispatchers.IO) {
        val languageCode = contentLanguage()
        if (com.luc4n3x.levyra.data.locallibrary.LocalModePolicy.isEnabled()) {
            return@withContext searchOnDevice(query, deviceSongs()).map { trackItem(it) }
        }
        val cacheKey = "$languageCode\u001f${query.lowercase(Locale.ROOT)}"
        cachedSearch(cacheKey)?.let { return@withContext it }
        val local = searchOnDevice(query, deviceSongs()).map { trackItem(it) }
        val remote = try {
            val results = musicRepository.searchForAndroidAuto(query, languageCode)
            buildList<MediaItem> {
                addAll((results.songs + results.videos).distinctTracks().map { trackItem(it) })
                results.artists.take(8).forEach { artist ->
                    val id = ID_ARTIST_PREFIX + artist.name.lowercase(Locale.ROOT).sha256().take(22)
                    artistFolders[id] = artist.name
                    add(folder(id, artist.name, appContext.getString(R.string.car_artist_folder_subtitle)))
                }
                results.albums.take(8).forEach { album ->
                    val id = ID_ALBUM_PREFIX + album.browseId.ifBlank { album.query }.sha256().take(22)
                    searchAlbums[id] = album
                    albumFolders[id] = album.title to album.artist
                    add(folder(id, album.title, album.artist))
                }
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            Timber.w("Android Auto remote search failed: %s at %s; local=%d", error.javaClass.simpleName,
                error.stackTrace.firstOrNull { it.className.startsWith("com.luc4n3x.levyra") }, local.size)
            if (local.isNotEmpty()) return@withContext local
            throw error
        }
        val result = (local + remote).distinctBy { it.mediaId }.take(MAX_FOLDER_TRACKS)
        currentCoroutineContext().ensureActive()
        cacheSearch(cacheKey, result)
        result
    }

    private fun cachedSearch(query: String): List<MediaItem>? = synchronized(searchCacheLock) {
        val now = android.os.SystemClock.elapsedRealtime()
        val iterator = searchCache.entries.iterator()
        while (iterator.hasNext()) {
            if (now - iterator.next().value.createdAt >= SEARCH_TTL_MS) iterator.remove()
        }
        searchCache[query]?.items
    }

    private fun cacheSearch(query: String, items: List<MediaItem>) {
        synchronized(searchCacheLock) {
            searchCache[query] = TimedItems(items, android.os.SystemClock.elapsedRealtime())
        }
    }

    private suspend fun deviceSongs(): List<Track> = try {
        localCatalog().catalog.songs
    } catch (_: AndroidAutoBrowseException) {
        emptyList()
    }

    private suspend fun searchOnDevice(
        query: String,
        deviceSongs: List<Track>,
        spoken: AndroidAutoSpokenRequest? = null
    ): List<Track> = withContext(Dispatchers.IO) {
        val needle = searchQueryKey(query)
        val tokens = searchQueryTokens(query).filter { it !in SEARCH_STOP_WORDS }
        val offline = spoken != null && !hasNetwork()
        val matches = buildList {
            addAll(deviceSongs)
            addAll(favorites())
            addAll(recents())
            addAll(downloads())
            playlists().forEach { addAll(it.tracks) }
        }.mapNotNull { track ->
            val score = if (spoken == null) {
                androidAutoSearchScore(needle, tokens, track.title, track.artist, track.album)
            } else {
                spoken.score(needle, tokens, track.title, track.artist, track.album)
            }
            score?.let { track to it }
        }.sortedWith(
            compareByDescending<Pair<Track, Int>> { offline && it.first.streamUrl.isLocalUri() }.thenByDescending { it.second }
        ).map { it.first }.distinctTracks()
        (if (com.luc4n3x.levyra.data.locallibrary.LocalModePolicy.isEnabled()) localModeTracks(matches) else matches).take(24)
    }

    private suspend fun smartRecommended(): List<Track> = withContext(Dispatchers.IO) {
        val profile = smartProfileStore.load()
        val local = buildList {
            addAll(favorites())
            addAll(recents())
            addAll(downloads())
            playlists().take(12).forEach { addAll(it.tracks) }
        }.distinctTracks()
        val rankedLocal = local.sortedByDescending { smartWeight(it, profile) }.take(MAX_FOLDER_TRACKS)
        if (rankedLocal.size >= 18) return@withContext rankedLocal
        val languageCode = contentLanguage()
        val queries = (profile.albumQueries + profile.artistQueries).ifEmpty { LevyraContentLocales.forLanguage(languageCode).homeQueries }
        val remote = queries.take(4).flatMap { query ->
            runCatching { musicRepository.search(query, 12, languageCode) }.getOrDefault(emptyList())
        }
        (rankedLocal + remote).distinctTracks().sortedByDescending { smartWeight(it, profile) }.take(MAX_FOLDER_TRACKS)
    }

    private suspend fun albumChildren(): List<MediaItem> = withContext(Dispatchers.IO) {
        val profile = smartProfileStore.load()
        val local = buildList {
            addAll(downloads())
            addAll(favorites())
            addAll(recents())
            playlists().take(20).forEach { addAll(it.tracks) }
        }.distinctTracks()
        val grouped = local
            .filter { it.album.isNotBlank() && !it.album.equals(it.title, ignoreCase = true) }
            .groupBy { "${it.album.trim()}|${it.artist.trim()}" }
            .entries
            .sortedByDescending { entry -> entry.value.sumOf { smartWeight(it, profile) } + entry.value.size * 20 }
            .take(36)
        grouped.map { entry ->
            val first = entry.value.first()
            val title = first.album.trim()
            val artist = first.artist.trim()
            val id = ID_ALBUM_PREFIX + entry.key.sha256().take(22)
            albumFolders[id] = title to artist
            folder(
                id,
                title,
                listOf(
                    artist,
                    appContext.resources.getQuantityString(R.plurals.car_tracks_count, entry.value.size, entry.value.size)
                ).filter { it.isNotBlank() }.joinToString(" · ")
            )
        }
    }

    private suspend fun artistChildren(): List<MediaItem> = withContext(Dispatchers.IO) {
        val profile = smartProfileStore.load()
        val localArtists = buildList {
            addAll(profile.topArtists.map { it.label })
            addAll(favorites().map { it.artist })
            addAll(recents().map { it.artist })
            addAll(downloads().map { it.artist })
        }.map { it.trim() }.filter { it.isNotBlank() && !it.equals("YouTube Music", ignoreCase = true) }.distinctBy { it.lowercase(Locale.ROOT) }.take(40)
        localArtists.map { artist ->
            val id = ID_ARTIST_PREFIX + artist.sha256().take(22)
            artistFolders[id] = artist
            folder(id, artist, appContext.getString(R.string.car_artist_folder_subtitle))
        }
    }

    private suspend fun albumTracks(parentId: String): List<Track> = withContext(Dispatchers.IO) {
        searchAlbums[parentId]?.let { album ->
            return@withContext musicRepository.albumDetail(album, contentLanguage()).tracks.take(MAX_FOLDER_TRACKS)
        }
        val pair = albumFolders[parentId] ?: return@withContext emptyList()
        val local = buildList {
            addAll(downloads())
            addAll(favorites())
            addAll(recents())
            playlists().take(20).forEach { addAll(it.tracks) }
        }.filter { it.album.equals(pair.first, ignoreCase = true) && (pair.second.isBlank() || it.artist.equals(pair.second, ignoreCase = true)) }
            .distinctTracks()
        if (local.isNotEmpty()) return@withContext local.take(MAX_FOLDER_TRACKS)
        val query = listOf(pair.first, pair.second, "album").filter { it.isNotBlank() }.joinToString(" ")
        runCatching { musicRepository.search(query, 30, contentLanguage()) }.getOrDefault(emptyList()).distinctTracks().take(MAX_FOLDER_TRACKS)
    }

    private suspend fun artistTracks(parentId: String): List<Track> = withContext(Dispatchers.IO) {
        val artist = artistFolders[parentId] ?: return@withContext emptyList()
        val local = buildList {
            addAll(favorites())
            addAll(recents())
            addAll(downloads())
            playlists().take(20).forEach { addAll(it.tracks) }
        }.filter { it.artist.equals(artist, ignoreCase = true) }
            .distinctTracks()
        if (local.size >= 8) return@withContext local.take(MAX_FOLDER_TRACKS)
        val remote = runCatching { musicRepository.search(artist, 30, contentLanguage()) }.getOrDefault(emptyList())
        (local + remote).distinctTracks().take(MAX_FOLDER_TRACKS)
    }

    private fun smartWeight(track: Track, profile: SmartMusicProfile): Int {
        val artist = track.artist.trim().lowercase(Locale.ROOT)
        val album = track.album.trim().lowercase(Locale.ROOT)
        val artistScore = profile.topArtists.firstOrNull { it.label.lowercase(Locale.ROOT) == artist }?.weight ?: 0
        val albumScore = profile.topAlbums.firstOrNull { seed -> seed.label.lowercase(Locale.ROOT).contains(album) && seed.label.lowercase(Locale.ROOT).contains(artist) }?.weight ?: 0
        return track.replayScore + track.cacheScore + track.energy / 2 + artistScore * 2 + albumScore * 3
    }

    private fun DownloadEntity.toAutoTrack(): Track = Track(
        id = "download-$id-${trackId.ifBlank { fileName }}".sha256().take(20),
        title = title.ifBlank { fileName },
        artist = artist,
        album = album.ifBlank { "Download" },
        durationMs = durationMs,
        streamUrl = uri,
        videoUrl = "",
        thumbnailUrl = "",
        largeThumbnailUrl = "",
        source = "Download",
        moodTags = setOf("offline", "download"),
        energy = 64,
        vocal = 50,
        replayScore = 90,
        cacheScore = 100,
        accentStart = 0xFF00E5FF.toInt(),
        accentEnd = 0xFF7C4DFF.toInt()
    )

    private fun List<Track>.distinctTracks(): List<Track> {
        val seen = LinkedHashSet<String>()
        val result = ArrayList<Track>(size)
        forEach { track ->
            val key = when {
                track.streamUrl.isLocalUri() -> "local:${track.streamUrl}"
                track.videoUrl.isNotBlank() -> "video:${track.videoUrl}"
                else -> "meta:${track.id}:${track.title}:${track.artist}"
            }.lowercase(Locale.ROOT)
            if (seen.add(key) && track.title.isNotBlank()) result += track
        }
        return result
    }

    private fun String.cleanQuery(): String = trim()
        .replace(Regex("[^\\p{L}\\p{M}\\p{N} .,'’&+_-]+"), " ")
        .replace(Regex("\\s+"), " ")
        .take(90)
        .trim()

    private fun String.voiceSearchQuery(): String {
        var value = cleanQuery()
        while (true) {
            val prefix = VOICE_COMMAND_PREFIXES.firstOrNull {
                value.startsWith(it, ignoreCase = true)
            } ?: break
            value = value.drop(prefix.length).trim()
        }
        while (true) {
            val lowered = value.lowercase(Locale.ROOT)
            val suffix = VOICE_APP_SUFFIXES.firstOrNull(lowered::endsWith) ?: break
            value = value.dropLast(suffix.length).trim()
        }
        return value.cleanQuery()
    }

    private fun String.sha256(): String = MessageDigest.getInstance("SHA-256")
        .digest(toByteArray(StandardCharsets.UTF_8))
        .joinToString("") { "%02x".format(it) }

    private fun String.isLocalUri(): Boolean {
        val lower = lowercase(Locale.ROOT)
        return lower.startsWith("content://") || lower.startsWith("file://")
    }

    private fun streamUrlForPayload(track: Track): String = if (track.streamUrl.isLocalUri()) track.streamUrl else ""

    private data class TimedItems(val items: List<MediaItem>, val createdAt: Long)

    private class AutoLocalCatalog(
        val rows: List<LocalMediaEntity>,
        val sort: Pair<LibrarySort, LibrarySortDirection>,
        val catalog: LocalLibraryCatalog,
        val albumsById: Map<String, LocalAlbumGroup>,
        val artistsById: Map<String, LocalArtistGroup>
    ) {
        private val alphabet by lazy { AndroidAutoAlphabet(Locale.getDefault()) }
        val songSections by lazy { sections(catalog.songs) { it.title } }
        val albumSections by lazy { sections(catalog.albums) { it.title } }
        val artistSections by lazy { sections(catalog.artists) { it.name } }
        val sectionIds: List<String>
            get() = listOf(ID_LOCAL_SONGS to songSections, ID_LOCAL_ALBUMS to albumSections, ID_LOCAL_ARTISTS to artistSections)
                .flatMap { (listId, sections) ->
                    (sections.keys + sections.androidAutoSectionFolders(null, MAX_FOLDER_TRACKS).keys).map { localSectionId(listId, it) }
                } + (albumsById.keys + artistsById.keys).flatMap { id -> trackSections(id).keys.map { localSectionId(id, it) } }

        fun trackSections(parentId: String): Map<String, List<Track>> =
            tracksOf(parentId).orEmpty().androidAutoNumberedSections(MAX_FOLDER_TRACKS)

        private fun <T> sections(items: List<T>, nameOf: (T) -> String): Map<String, List<T>> =
            if (items.size <= MAX_FOLDER_TRACKS) emptyMap()
            else items.androidAutoSections(MAX_FOLDER_TRACKS, { alphabet.bucketOf(nameOf(it)) }, alphabet::labelOf)

        fun tracksOf(parentId: String): List<Track>? = when {
            parentId == ID_LOCAL_SONGS -> catalog.songs
            parentId.startsWith(ID_LOCAL_ALBUM_PREFIX) -> albumsById[parentId]?.tracks
            parentId.startsWith(ID_LOCAL_ARTIST_PREFIX) -> artistsById[parentId]?.tracks
            else -> null
        }
    }

    companion object {
        const val ID_ROOT = "levyra:auto:root"
        const val ID_HOME = "levyra:auto:home"
        const val ID_QUEUE = "levyra:auto:queue"
        const val ID_HOME_DRIVER = "levyra:auto:home:driver"
        const val ID_HOME_TOP_IT = "levyra:auto:home:top-it"
        const val ID_HOME_OFFLINE = "levyra:auto:home:offline"
        const val ID_RECOMMENDED = "levyra:auto:recommended"
        const val ID_ALBUMS = "levyra:auto:albums"
        const val ID_ARTISTS = "levyra:auto:artists"
        const val ID_FLOW = "levyra:auto:flow"
        const val ID_AUTO_HOME_RECOMMENDED = "levyra:auto:home:recommended"
        const val ID_AUTO_HOME_FLOW = "levyra:auto:home:flow"
        const val ID_FAVORITES = "levyra:auto:favorites"
        const val ID_DOWNLOADS = "levyra:auto:downloads"
        const val ID_PLAYLISTS = "levyra:auto:playlists"
        const val ID_RECENTS = "levyra:auto:recents"
        const val ID_PLAYLIST_PREFIX = "levyra:auto:playlist:"
        const val ID_ALBUM_PREFIX = "levyra:auto:album:"
        const val ID_ARTIST_PREFIX = "levyra:auto:artist:"
        const val ID_TRACK_PREFIX = "levyra:auto:track:"
        const val ID_RADIO_FAVORITES = "levyra:auto:radio-favorites"
        const val ID_RADIO_STATION_PREFIX = "levyra:auto:radio-station:"
        const val ID_LOCAL = "levyra:auto:local"
        const val ID_LOCAL_SONGS = "levyra:auto:local:songs"
        const val ID_LOCAL_ALBUMS = "levyra:auto:local:albums"
        const val ID_LOCAL_ARTISTS = "levyra:auto:local:artists"
        const val ID_LOCAL_ALBUM_PREFIX = "levyra:auto:local:album:"
        const val ID_LOCAL_ARTIST_PREFIX = "levyra:auto:local:artist:"
        const val ID_LOCAL_SECTION_PREFIX = "levyra:auto:local:section:"
        const val ID_LOCAL_TRACK_PREFIX = "levyra:auto:local-track:"
        private const val LOCAL_TRACK_SEPARATOR = '#'
        private val LOCAL_LIST_IDS = listOf(ID_LOCAL_SONGS, ID_LOCAL_ALBUMS, ID_LOCAL_ARTISTS)
        private const val LOCAL_CHANGE_SETTLE_MS = 750L
        private const val SPOKEN_SEARCH_TIMEOUT_MS = 12_000L

        private fun localSectionId(listId: String, label: String): String =
            ID_LOCAL_SECTION_PREFIX + listId + LOCAL_TRACK_SEPARATOR + label

        fun isAutoSelection(mediaId: String): Boolean =
            mediaId.startsWith(ID_TRACK_PREFIX) ||
                mediaId.startsWith(ID_RADIO_STATION_PREFIX) ||
                mediaId.startsWith(ID_LOCAL_TRACK_PREFIX)
        const val EXTRA_TRACK_PAYLOAD = "levyra.auto.TRACK_PAYLOAD"
        const val EXTRA_SOURCE = "levyra.auto.SOURCE"
        const val EXTRA_SEARCH_FAILURE = "levyra.auto.SEARCH_FAILURE"
        private const val MAX_FOLDER_TRACKS = 80
        private const val MAX_PLAYLISTS = 60
        private const val MAX_PAGE_ITEMS = 100
        private val DERIVED_WINDOW = AndroidAutoPageWindow.limited(MAX_FOLDER_TRACKS)
        private val PLAYLIST_WINDOW = AndroidAutoPageWindow.limited(MAX_PLAYLISTS)
        private const val SEARCH_TTL_MS = 3L * 60L * 1000L
        private const val MAX_SEARCH_CACHE_ENTRIES = 64
        private val VOICE_COMMAND_PREFIXES = listOf(
            "riproduci ", "suona ", "metti ", "ascolta ", "cerca ",
            "play ", "reproduce ", "toca ", "escucha ", "écoute ", "joue ",
            "spiele ", "suche ", "ouvir ", "toque "
        )
        private val VOICE_APP_SUFFIXES = listOf(
            " su levyra", " on levyra", " in levyra", " en levyra", " dans levyra", " mit levyra"
        )
        private val SEARCH_STOP_WORDS = setOf(
            "di", "del", "della", "dei", "degli", "delle", "da", "by", "the",
            "un", "una", "uno", "il", "lo", "la", "i", "gli", "le"
        )
    }
}
