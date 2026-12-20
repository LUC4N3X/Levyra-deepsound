package com.luc4n3x.levyra.viewmodel

import android.content.Context
import com.luc4n3x.levyra.data.EditorialChartsRepository
import com.luc4n3x.levyra.data.LevyraPreferences
import com.luc4n3x.levyra.data.PlaylistStore
import com.luc4n3x.levyra.data.YoutubeMusicRepository
import com.luc4n3x.levyra.data.apple.AppleMetadataEnricher
import com.luc4n3x.levyra.data.hqaudio.AlternativeTrackQuery
import com.luc4n3x.levyra.data.hqaudio.MusicBrainzIsrcResolver
import com.luc4n3x.levyra.data.locallibrary.LocalLibraryRepository
import com.luc4n3x.levyra.data.locallibrary.toLocalTrack
import com.luc4n3x.levyra.data.network.LevyraHttpClientFactory
import com.luc4n3x.levyra.data.playlistimport.AppleMusicPlaylistAdapter
import com.luc4n3x.levyra.data.playlistimport.BandcampAlbumAdapter
import com.luc4n3x.levyra.data.playlistimport.DeezerPlaylistAdapter
import com.luc4n3x.levyra.data.playlistimport.ImportAlbumSource
import com.luc4n3x.levyra.data.playlistimport.ImportSearchBackoff
import com.luc4n3x.levyra.data.playlistimport.JioSaavnPlaylistAdapter
import com.luc4n3x.levyra.data.playlistimport.LevyraSharePlaylistAdapter
import com.luc4n3x.levyra.data.playlistimport.PlaylistImportCatalog
import com.luc4n3x.levyra.data.playlistimport.PlaylistImportFetcher
import com.luc4n3x.levyra.data.playlistimport.PlaylistImportMetadata
import com.luc4n3x.levyra.data.playlistimport.PlaylistImportSessionStore
import com.luc4n3x.levyra.data.playlistimport.SpotifyPlaylistAdapter
import com.luc4n3x.levyra.data.playlistimport.TextPlaylistAdapter
import com.luc4n3x.levyra.data.playlistimport.YoutubePlaylistAdapter
import com.luc4n3x.levyra.data.spotify.SpotifySearchClient
import com.luc4n3x.levyra.domain.AlbumHit
import com.luc4n3x.levyra.domain.ChartsCatalog
import com.luc4n3x.levyra.domain.Track
import com.luc4n3x.levyra.feature.playlistimport.PlaylistImportNotice
import com.luc4n3x.levyra.feature.playlistimport.PlaylistImportService
import com.luc4n3x.levyra.ui.i18n.playlistImportHubCopy
import com.luc4n3x.levyra.ui.playlistimport.playlistImportProgressLine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.combine
import java.io.File

interface PlaylistImportHost {
    fun languageCode(): String

    fun playlistsChanged()

    fun openPlaylist(playlistId: String)
}

class PlaylistImportEngine private constructor(context: Context) {
    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val repository = YoutubeMusicRepository(appContext)
    private val playlistStore = PlaylistStore(appContext)
    private val localLibrary = LocalLibraryRepository.get(appContext)
    private val preferences = LevyraPreferences(appContext)

    @Volatile
    private var host: PlaylistImportHost? = null

    private fun languageCode(): String = host?.languageCode() ?: preferences.languageCode()

    private fun country(): String = ChartsCatalog.defaultRegionForLanguage(languageCode()).country

    private val spotifySearch by lazy {
        SpotifySearchClient(
            catalogSearch = EditorialChartsRepository.get(appContext)::searchSpotifyMetadata,
            countryProvider = ::country
        )
    }

    val catalog: PlaylistImportCatalog by lazy {
        val metadata = PlaylistImportMetadata(
            AppleMetadataEnricher(appContext),
            { query -> spotifySearch.search(query, 12).songs },
            ::country
        )
        PlaylistImportCatalog(
            repository = repository,
            localTracks = { localLibrary.readAvailableMedia().map { it.toLocalTrack() } },
            languageCode = ::languageCode,
            metadataSearch = metadata::search,
            youtubeSearch = { query -> repository.searchYoutubeForImport(query, 12) },
            albumSource = object : ImportAlbumSource {
                override suspend fun albums(query: String, languageCode: String) =
                    repository.searchAlbumsForImport(query, languageCode)

                override suspend fun tracks(album: AlbumHit, languageCode: String) =
                    repository.albumTracksForImport(album, languageCode)
            },
            durationLookup = { videoId, languageCode -> repository.videoDurationForImport(videoId, languageCode) },
            searchBackoff = ImportSearchBackoff(),
            isrcLookup = { identity ->
                MusicBrainzIsrcResolver.shared.isrcFor(
                    AlternativeTrackQuery(
                        title = identity.title,
                        artist = identity.primaryArtist,
                        album = identity.album,
                        durationMs = identity.durationMs,
                        explicit = identity.explicit
                    )
                )
            }
        )
    }

    @Volatile
    private var playlistsDirty = false
    private val batch by lazy {
        val favoritesStore = com.luc4n3x.levyra.data.FavoritesStore(appContext)
        com.luc4n3x.levyra.data.playlistimport.PlaylistImportBatch(
            scope, catalog, PlaylistImportSessionStore(File(appContext.noBackupFilesDir, "spotify-import"))
        ) { id, name, favorites, tracks ->
            if (favorites) {
                favoritesStore.addMissingFavorites(tracks).added.size
            } else {
                playlistStore.importMissingTracks(id, name, tracks).also { if (it > 0) playlistsDirty = true }
            }
        }
    }

    val spotifyLibrary: com.luc4n3x.levyra.data.playlistimport.PlaylistImportBatch
        get() {
            controller
            return batch
        }

    val controller: PlaylistImportController by lazy {
        val fetcher = PlaylistImportFetcher(LevyraHttpClientFactory.media(appContext))
        PlaylistImportController(
            scope = scope,
            adapters = listOf(
                LevyraSharePlaylistAdapter(),
                TextPlaylistAdapter(),
                YoutubePlaylistAdapter(repository, ::languageCode),
                SpotifyPlaylistAdapter(fetcher),
                DeezerPlaylistAdapter(fetcher),
                AppleMusicPlaylistAdapter(fetcher),
                JioSaavnPlaylistAdapter(fetcher),
                BandcampAlbumAdapter(fetcher)
            ),
            catalog = catalog,
            store = PlaylistImportSessionStore(File(appContext.filesDir, "playlist-import-sessions")),
            gateway = object : PlaylistImportGateway {
                override fun languageCode(): String = this@PlaylistImportEngine.languageCode()

                override suspend fun commit(name: String, tracks: List<Track>, playlistId: String) =
                    playlistStore.createWithTracks(name, tracks, playlistId)

                override suspend fun append(playlistId: String, tracks: List<Track>, skipDuplicates: Boolean): Int =
                    playlistStore.addTracks(playlistId, tracks, skipDuplicates)

                override suspend fun existingPlaylists(): List<PlaylistTargetOption> =
                    playlistStore.loadAll().map { PlaylistTargetOption(it.id, it.name) }

                override fun playlistsChanged() {
                    host?.playlistsChanged()
                }

                override fun openPlaylist(playlistId: String) {
                    host?.openPlaylist(playlistId)
                }
            }
        ).also(::keepAliveWhileBusy)
    }

    fun attach(next: PlaylistImportHost) {
        host = next
    }

    fun detach(previous: PlaylistImportHost) {
        if (host === previous) host = null
    }

    private fun keepAliveWhileBusy(target: PlaylistImportController) {
        scope.launch {
            combine(target.state, batch.state) { state, progress -> state to progress }.collect { (state, progress) ->
                if (!progress.busy && playlistsDirty) {
                    playlistsDirty = false
                    host?.playlistsChanged()
                }
                val notice = if (progress.busy) {
                    val copy = playlistImportHubCopy(languageCode())
                    PlaylistImportNotice(
                        title = "Spotify",
                        text = if (progress.total == 0) copy.format("reading", "source" to "Spotify")
                            else copy.format("matching", "done" to progress.done, "total" to progress.total),
                        done = progress.done,
                        total = progress.total.takeIf { it > 0 }
                    )
                } else state.takeIf { it.busy }?.let {
                    val copy = playlistImportHubCopy(languageCode())
                    PlaylistImportNotice(
                        title = copy["title"],
                        text = playlistImportProgressLine(it, copy),
                        done = it.progressDone,
                        total = it.progressTotal
                    )
                }
                PlaylistImportService.update(appContext, notice)
            }
        }
    }

    companion object {
        @Volatile
        private var instance: PlaylistImportEngine? = null

        fun get(context: Context): PlaylistImportEngine =
            instance ?: synchronized(this) {
                instance ?: PlaylistImportEngine(context).also { instance = it }
            }
    }
}
