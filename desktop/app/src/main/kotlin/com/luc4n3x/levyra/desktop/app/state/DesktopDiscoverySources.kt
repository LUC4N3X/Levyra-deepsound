package com.luc4n3x.levyra.desktop.app.state

import com.luc4n3x.levyra.data.apple.AppleCatalogShelfKind
import com.luc4n3x.levyra.data.apple.AppleCatalogTracks
import com.luc4n3x.levyra.data.apple.AppleMusicEditorialRepository
import com.luc4n3x.levyra.desktop.core.catalog.CatalogRepository
import com.luc4n3x.levyra.desktop.core.charts.ChartsRepository
import com.luc4n3x.levyra.desktop.core.model.CollectionKind
import com.luc4n3x.levyra.desktop.core.model.CollectionRef
import com.luc4n3x.levyra.desktop.core.model.SearchFilter
import com.luc4n3x.levyra.desktop.core.moods.MoodsRepository
import com.luc4n3x.levyra.domain.ChartsCatalog
import com.luc4n3x.levyra.domain.ExploreCategory
import com.luc4n3x.levyra.domain.LevyraContentLocales
import com.luc4n3x.levyra.domain.Track
import com.luc4n3x.levyra.feature.discovery.BubbleRegions
import com.luc4n3x.levyra.feature.discovery.DiscoverySources
import com.luc4n3x.levyra.feature.discovery.MusicBrainzScout
import com.luc4n3x.levyra.feature.discovery.discoveryArtistKeys
import com.luc4n3x.levyra.feature.discovery.discoveryPrimaryArtistKey
import com.luc4n3x.levyra.viewmodel.playbackTitleKey
import java.time.LocalDate
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import okhttp3.OkHttpClient
import com.luc4n3x.levyra.desktop.core.model.Track as DesktopTrack

class DesktopDiscoverySources(
    private val catalog: CatalogRepository,
    private val charts: ChartsRepository,
    private val moods: MoodsRepository,
    private val apple: AppleMusicEditorialRepository,
    client: OkHttpClient,
    userAgent: String,
    private val language: () -> String,
    private val contentCountry: () -> String
) {
    private val scout = MusicBrainzScout(client, userAgent)
    private val sceneMutex = Mutex()
    @Volatile private var sceneCache: List<ExploreCategory> = emptyList()

    fun sources(): DiscoverySources = DiscoverySources(
        similarToTrack = { seed -> catalog.radio(seed.toDesktopTrack(), SOURCE_LIMIT).map { it.toDiscoveryTrack() } },
        newMusic = { market, language -> newMusic(market, language) },
        followedReleases = { throw UnsupportedOperationException("followed releases are not available on desktop") },
        similarArtistTracks = { artist -> artistTracks(artist) },
        regional = { market -> charts.topSongs(market, REGIONAL_LIMIT).map { it.toDiscoveryTrack() } },
        editorial = { language ->
            LevyraContentLocales.forLanguage(language).homeQueries.take(2)
                .flatMap { query -> songs(query).take(SOURCE_LIMIT) }
        },
        sceneCategories = { scenes() },
        sceneTracks = { params -> sceneTracks(params) },
        cityTracks = { city, rotation -> cityTracks(city, rotation) },
        decadeTracks = { year, rotation -> decadeTracks(year, rotation) },
        distantRegions = { market, language -> BubbleRegions.distant(ChartsCatalog.regions.map { it.id to it.label }, market, language) }
    )

    suspend fun scenes(): List<ExploreCategory> = sceneMutex.withLock {
        sceneCache.takeIf { it.isNotEmpty() }?.let { return@withLock it }
        val all = moods.categories(SCENE_LANGUAGE, contentCountry())
        val genres = all.filter { it.section.contains("genre", ignoreCase = true) }
            .ifEmpty { all }
            .filter { it.params.isNotBlank() && it.title.isNotBlank() }
            .distinctBy { it.params }
            .map { ExploreCategory(it.title, it.params, it.section, it.sectionIndex) }
        if (genres.isNotEmpty()) sceneCache = genres
        genres
    }

    private suspend fun newMusic(market: String, language: String): List<Track> = coroutineScope {
        val appleSongs = async {
            quietly {
                apple.newMusic(market, language)?.page?.shelves.orEmpty()
                    .filter { it.kind == AppleCatalogShelfKind.Songs }
                    .flatMap { shelf -> shelf.items.mapNotNull(AppleCatalogTracks::fromItem) }
            }.orEmpty()
        }
        val fresh = async { quietly { charts.freshCurrents(market).take(SOURCE_LIMIT).map { it.toDiscoveryTrack() } }.orEmpty() }
        val tracks = fresh.await() + appleSongs.await()
        if (tracks.isEmpty()) throw IllegalStateException("No new music available")
        tracks
    }

    private suspend fun sceneTracks(params: String): List<Track> {
        val playlists = moods.shelves(params, language(), contentCountry()).flatMap { it.playlists }
            .filter { it.id.isNotBlank() }
            .take(SCENE_PLAYLISTS * 3)
            .shuffled(kotlin.random.Random(params.hashCode().toLong() + LocalDate.now().toEpochDay()))
            .take(SCENE_PLAYLISTS)
        return coroutineScope {
            playlists.map { playlist ->
                async {
                    quietly {
                        val ref = CollectionRef(playlist.id, playlist.title, url = "https://www.youtube.com/playlist?list=${playlist.id}", kind = CollectionKind.PLAYLIST)
                        catalog.collection(ref).page.tracks.take(SOURCE_LIMIT * 2).map { it.toDiscoveryTrack() }
                    }.orEmpty()
                }
            }.awaitAll().flatten()
        }
    }

    private suspend fun cityTracks(city: String, rotation: Long): List<Track> {
        val offset = Math.floorMod(rotation, SCOUT_PAGES.toLong()).toInt() * SCOUT_PAGE
        val artists = scout.artistsFromArea(city, offset).ifEmpty { if (offset > 0) scout.artistsFromArea(city, 0) else emptyList() }
        return coroutineScope {
            artists.take(SCOUT_ARTISTS).map { artist ->
                async { quietly { artistTracks(artist.name).take(2) }.orEmpty() }
            }.awaitAll().flatten()
        }
    }

    private suspend fun decadeTracks(startYear: Int, rotation: Long): List<Track> {
        val offset = Math.floorMod(rotation, SCOUT_PAGES.toLong()).toInt() * SCOUT_PAGE
        val releases = scout.releasesFromDecade(startYear, offset)
        return coroutineScope {
            releases.take(SCOUT_ARTISTS).map { release ->
                async {
                    quietly {
                        val artistKey = discoveryPrimaryArtistKey(release.artist)
                        val albumKey = playbackTitleKey(release.title)
                        songs("${release.artist} ${release.title}").take(ARTIST_LIMIT)
                            .filter { candidate ->
                                artistKey.isNotBlank() && discoveryArtistKeys(candidate.artist).contains(artistKey) &&
                                    (playbackTitleKey(candidate.album) == albumKey || candidate.year.take(4).toIntOrNull()?.let { it in startYear..startYear + 9 } == true)
                            }
                            .take(2)
                    }.orEmpty()
                }
            }.awaitAll().flatten()
        }
    }

    private suspend fun artistTracks(artist: String): List<Track> {
        val artistKey = discoveryPrimaryArtistKey(artist)
        if (artistKey.isBlank()) return emptyList()
        return songs(artist).take(ARTIST_LIMIT).filter { discoveryArtistKeys(it.artist).contains(artistKey) }
    }

    private suspend fun songs(query: String): List<Track> =
        catalog.search(query, SearchFilter.SONGS).tracks.map { it.toDiscoveryTrack() }

    private suspend fun <T> quietly(block: suspend () -> T): T? = try {
        block()
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (_: Exception) {
        null
    }

    private companion object {
        const val SOURCE_LIMIT = 16
        const val REGIONAL_LIMIT = 30
        const val ARTIST_LIMIT = 8
        const val SCENE_LANGUAGE = "en"
        const val SCENE_PLAYLISTS = 2
        const val SCOUT_PAGES = 5
        const val SCOUT_PAGE = 40
        const val SCOUT_ARTISTS = 10
    }
}

fun DesktopTrack.toDiscoveryTrack(): Track = Track(
    id = id,
    title = title,
    artist = artist,
    album = album,
    durationMs = durationMs,
    streamUrl = "",
    videoUrl = videoUrl,
    thumbnailUrl = artworkUrl,
    largeThumbnailUrl = artworkUrl,
    source = DESKTOP_DISCOVERY_SOURCE,
    moodTags = emptySet(),
    energy = 0,
    vocal = 0,
    replayScore = 0,
    cacheScore = 0,
    accentStart = 0,
    accentEnd = 0,
    isrc = isrc,
    explicit = explicit == true
)

fun Track.toDesktopTrack(): DesktopTrack = DesktopTrack(
    id = id,
    title = title,
    artist = artist,
    album = album,
    videoUrl = videoUrl,
    artworkUrl = largeThumbnailUrl.ifBlank { thumbnailUrl },
    durationMs = durationMs,
    explicit = explicit.takeIf { it },
    isrc = isrc
)

private const val DESKTOP_DISCOVERY_SOURCE = "Discovery"
