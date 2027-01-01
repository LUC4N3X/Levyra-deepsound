package com.luc4n3x.levyra.desktop.core.catalog

import com.luc4n3x.levyra.desktop.core.charts.PlayableMatcher
import com.luc4n3x.levyra.data.spotify.SpotifyArtistAudience
import com.luc4n3x.levyra.desktop.core.extractor.ExtractorHttp
import com.luc4n3x.levyra.desktop.core.extractor.ExtractorRuntime
import com.luc4n3x.levyra.desktop.core.extractor.YoutubeMusicBrowse
import com.luc4n3x.levyra.domain.AudioVersionUpload
import com.luc4n3x.levyra.domain.ReleaseType
import com.luc4n3x.levyra.domain.isSingleLike
import com.luc4n3x.levyra.desktop.core.model.ArtistDetail
import com.luc4n3x.levyra.desktop.core.catalog.YoutubeMusicArtistPage.linkedTo
import com.luc4n3x.levyra.desktop.core.model.CatalogPage
import com.luc4n3x.levyra.desktop.core.model.CollectionDetail
import com.luc4n3x.levyra.desktop.core.model.CollectionKind
import com.luc4n3x.levyra.desktop.core.model.CollectionRef
import com.luc4n3x.levyra.desktop.core.model.PageCursor
import com.luc4n3x.levyra.desktop.core.model.SearchFilter
import com.luc4n3x.levyra.desktop.core.model.Track
import java.util.Locale
import com.luc4n3x.levyra.data.YoutubeMusicPlaylistPageParser
import java.util.concurrent.ConcurrentHashMap
import org.json.JSONObject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import org.schabi.newpipe.extractor.ServiceList
import org.schabi.newpipe.extractor.StreamingService
import org.schabi.newpipe.extractor.channel.ChannelInfo
import org.schabi.newpipe.extractor.channel.ChannelInfoItem
import org.schabi.newpipe.extractor.channel.ChannelTabInfo
import org.schabi.newpipe.extractor.linkhandler.ChannelTabs
import org.schabi.newpipe.extractor.linkhandler.ListLinkHandler
import org.schabi.newpipe.extractor.localization.Localization
import org.schabi.newpipe.extractor.playlist.PlaylistInfo
import org.schabi.newpipe.extractor.search.SearchInfo
import org.schabi.newpipe.extractor.services.youtube.search.filter.YoutubeFilters
import org.schabi.newpipe.extractor.stream.StreamInfo
import org.schabi.newpipe.extractor.stream.StreamInfoItem

class CatalogRepository(
    private val dispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val personalBrowse: (suspend (browseId: String, language: String, continuation: String) -> JSONObject?)? = null,
    private val personalAccount: () -> String? = { null },
    private val onSyntheticDisclosure: (track: Track, videoId: String, uploaderName: String) -> Unit = { _, _, _ -> },
    musicClient: OkHttpClient = ExtractorHttp.client
) {
    private val music = YoutubeMusicBrowse(musicClient)
    private val artistAudience = SpotifyArtistAudience(clientFactory = { ExtractorHttp.client })
    private val service: StreamingService get() = ServiceList.YouTube

    suspend fun search(query: String, filter: SearchFilter): CatalogPage = withContext(dispatcher) {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return@withContext CatalogPage()
        val handler = service.searchQHFactory.fromQuery(
            trimmed,
            SearchFilterCatalog.contentFilters(service, filter),
            emptyList()
        )
        val info = SearchInfo.getInfo(service, handler)
        CatalogMapper.toPage(info.relatedItems.orEmpty(), info.nextPage, filter)
    }

    suspend fun searchUploads(query: String): List<AudioVersionUpload> = withContext(dispatcher) {
        val handler = service.searchQHFactory.fromQuery(
            query,
            SearchFilterCatalog.contentFilters(service, YoutubeFilters.VIDEOS),
            emptyList()
        )
        val extractor = service.getSearchExtractor(handler)
        extractor.forceLocalization(Localization("en", "US"))
        extractor.fetchPage()
        SearchInfo.getInfo(extractor).relatedItems.orEmpty().filterIsInstance<StreamInfoItem>().mapNotNull(CatalogMapper::toUpload)
    }

    suspend fun searchMore(
        query: String,
        filter: SearchFilter,
        cursor: PageCursor
    ): CatalogPage = withContext(dispatcher) {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return@withContext CatalogPage()
        val handler = service.searchQHFactory.fromQuery(
            trimmed,
            SearchFilterCatalog.contentFilters(service, filter),
            emptyList()
        )
        val page = SearchInfo.getMoreItems(service, handler, cursor.page)
        CatalogMapper.toPage(page.items.orEmpty(), page.nextPage, filter)
    }

    suspend fun artistMonthlyListeners(name: String): Long? = artistAudience.monthlyListeners(name)

    suspend fun findArtist(name: String): CollectionRef? {
        val identity = desktopArtistIdentity(name)
        if (identity.isBlank()) return null
        return search(name, SearchFilter.ARTISTS).collections.firstOrNull { desktopArtistIdentity(it.title) == identity }
    }

    suspend fun creditedArtists(credit: String): List<CollectionRef> = resolveCreditedArtists(credit, ::findArtist)

    suspend fun artistBanner(name: String): String {
        val ref = findArtist(name) ?: return ""
        val id = ref.id.takeIf { it.startsWith("UC") } ?: CatalogMapper.collectionIdOf(ref.url).takeIf { it.startsWith("UC") } ?: return ""
        return withContext(dispatcher) { musicBrowse(id)?.let(YoutubeMusicArtistPage::banner).orEmpty() }
    }

    suspend fun suggestions(query: String): List<String> = withContext(dispatcher) {
        val trimmed = query.trim()
        if (trimmed.length < 2) return@withContext emptyList()
        runCatching { service.suggestionExtractor?.suggestionList(trimmed).orEmpty() }
            .getOrDefault(emptyList())
            .filter { it.isNotBlank() }
            .distinct()
            .take(8)
    }

    suspend fun collection(
        ref: CollectionRef,
        onArtistPreview: (CollectionDetail) -> Unit = {}
    ): CollectionDetail = withContext(dispatcher) {
        when (ref.kind) {
            CollectionKind.ARTIST -> artistDetail(ref, onArtistPreview)
            CollectionKind.ALBUM -> {
                val browseId = ref.url.removePrefix("https://music.youtube.com/browse/")
                if (browseId.startsWith("MPRE")) {
                    val tracks = musicBrowse(browseId)?.let { YoutubeMusicArtistPage.tracks(it, ref.subtitle, videos = false) }.orEmpty()
                    CollectionDetail(ref, CatalogPage(tracks = tracks))
                } else {
                    playlistDetail(ref)
                }
            }
            CollectionKind.PLAYLIST -> playlistDetail(ref)
        }
    }

    suspend fun collectionMore(ref: CollectionRef, cursor: PageCursor): CatalogPage =
        withContext(dispatcher) {
            when (ref.kind) {
                CollectionKind.ARTIST -> CatalogPage()
                else -> {
                    val page = PlaylistInfo.getMoreItems(service, ref.url, cursor.page)
                    CatalogMapper.toPage(page.items.orEmpty(), page.nextPage, null)
                }
            }
        }

    suspend fun collectionFromUrl(
        url: String,
        onArtistPreview: (CollectionDetail) -> Unit = {}
    ): CollectionDetail = withContext(dispatcher) {
        val normalized = url.trim()
        require(normalized.isNotBlank()) { "URL vuoto" }
        val ref = CollectionRef(
            id = CatalogMapper.collectionIdOf(normalized),
            title = normalized,
            url = normalized,
            kind = if (isChannelUrl(normalized)) CollectionKind.ARTIST else CollectionKind.PLAYLIST
        )
        collection(ref, onArtistPreview)
    }

    private fun isChannelUrl(url: String): Boolean =
        runCatching { service.channelLHFactory.acceptUrl(url) }.getOrDefault(false)

    suspend fun findPlayable(track: Track): Track? = withContext(dispatcher) {
        if (track.videoUrl.isNotBlank()) return@withContext track
        val query = listOf(track.title, track.artist)
            .filter { it.isNotBlank() }
            .joinToString(" ")
            .trim()
        if (query.isEmpty()) return@withContext null
        val songs = runCatching { search(query, SearchFilter.SONGS).tracks }.getOrDefault(emptyList())
        val candidates = songs.ifEmpty {
            runCatching { search(query, SearchFilter.VIDEOS).tracks }.getOrDefault(emptyList())
        }
        val match = PlayableMatcher.best(track, candidates) ?: return@withContext null
        match.copy(
            title = track.title.ifBlank { match.title },
            artist = track.artist.ifBlank { match.artist },
            album = track.album.ifBlank { match.album },
            artworkUrl = track.artworkUrl.ifBlank { match.artworkUrl }
        )
    }

    suspend fun radio(track: Track, limit: Int = 25): List<Track> = withContext(dispatcher) {
        val info = StreamInfo.getInfo(service, track.videoUrl)
        if (info.isSyntheticContentDisclosed) onSyntheticDisclosure(track, info.id, info.uploaderName.orEmpty())
        info.relatedItems
            .orEmpty()
            .filterIsInstance<StreamInfoItem>()
            .mapNotNull(CatalogMapper::toTrack)
            .filter { it.id != track.id }
            .distinctBy { it.id }
            .take(limit)
    }

    private suspend fun playlistDetail(ref: CollectionRef): CollectionDetail {
        val mixId = CatalogMapper.collectionIdOf(ref.url).takeIf(::isGeneratedMixId)
            ?: return fetchPlaylistDetail(ref)
        val generation = generatedMixGeneration.get()
        val account = personalAccount().orEmpty()
        val key = "$account|" + generatedMixKey(mixId, ExtractorRuntime.localization().localizationCode, ExtractorRuntime.contentCountry().countryCode)
        val now = System.currentTimeMillis()
        generatedMixSnapshots[key]?.takeIf { now - it.first < GENERATED_MIX_TTL_MS }?.let { return it.second }
        val detail = personalMix(ref, mixId.removePrefix("VL")) ?: fetchPlaylistDetail(ref)
        if (detail.page.tracks.isNotEmpty() && generatedMixGeneration.get() == generation && personalAccount().orEmpty() == account) {
            if (generatedMixSnapshots.size >= MAX_GENERATED_MIX_SNAPSHOTS) generatedMixSnapshots.clear()
            generatedMixSnapshots[key] = now to detail
        }
        return detail
    }

    fun forgetGeneratedMixes() {
        generatedMixGeneration.incrementAndGet()
        generatedMixSnapshots.clear()
    }

    private suspend fun personalMix(ref: CollectionRef, mixId: String): CollectionDetail? {
        val browse = personalBrowse ?: return null
        val language = ExtractorRuntime.localization().languageCode
        val tracks = pagedTracks("", PERSONAL_MIX_TRACK_LIMIT, PERSONAL_MIX_CONTINUATIONS) { continuation ->
            browse(if (continuation.isBlank()) "VL$mixId" else "", language, continuation)
        }
        if (tracks.isEmpty()) return null
        return CollectionDetail(
            ref = ref.copy(artworkUrl = ref.artworkUrl.ifBlank { tracks.first().artworkUrl }, itemCount = tracks.size.toLong()),
            page = CatalogPage(tracks = tracks)
        )
    }

    suspend fun artistSongs(artist: ArtistDetail): List<Track> = withContext(dispatcher) {
        if (artist.songsBrowseId.isBlank()) return@withContext emptyList()
        pagedTracks(artist.name, ARTIST_SONGS_LIMIT, ARTIST_SONGS_CONTINUATIONS) { continuation ->
            browseSongsPage(artist.songsBrowseId, continuation)
        }.linkedTo(artist.name, artist.channelUrl)
    }

    private suspend fun browseSongsPage(browseId: String, continuation: String): JSONObject? {
        for (retryDelayMs in SONGS_PAGE_RETRY_DELAYS_MS) {
            musicBrowse(browseId, continuation = continuation)?.let { return it }
            delay(retryDelayMs)
        }
        return musicBrowse(browseId, continuation = continuation)
    }

    private suspend fun pagedTracks(
        artist: String,
        limit: Int,
        maxContinuations: Int,
        browse: suspend (continuation: String) -> JSONObject?
    ): List<Track> {
        val collected = LinkedHashMap<String, Track>()
        var continuation = ""
        var continuations = 0
        do {
            currentCoroutineContext().ensureActive()
            val page = browse(continuation) ?: break
            val pageTracks = YoutubeMusicArtistPage.tracks(page, artist, videos = false)
            if (pageTracks.isEmpty() && continuation.isNotBlank()) break
            pageTracks.forEach { collected.putIfAbsent(it.id, it) }
            continuation = YoutubeMusicPlaylistPageParser.continuation(page)
        } while (continuation.isNotBlank() && collected.size < limit && continuations++ < maxContinuations)
        return collected.values.take(limit)
    }

    private suspend fun fetchPlaylistDetail(ref: CollectionRef): CollectionDetail = coroutineScope {
        val header = async {
            runCatching { musicBrowse("VL" + CatalogMapper.collectionIdOf(ref.url).removePrefix("VL"))?.let(CollectionHeaderParser::parse) }.getOrNull()
        }
        val info = PlaylistInfo.getInfo(service, ref.url)
        val page = CatalogMapper.toPage(info.relatedItems.orEmpty(), info.nextPage, null)
        val artwork = ref.artworkUrl.ifBlank { info.thumbnailUrl.orEmpty() }
        val localized = header.await()
        CollectionDetail(
            ref = ref.copy(
                title = localized?.title.orEmpty()
                    .ifBlank { ref.title.takeUnless { it == ref.url }.orEmpty() }
                    .ifBlank { info.name.orEmpty() }
                    .ifBlank { ref.title },
                subtitle = CatalogMapper.cleanArtist(info.uploaderName.orEmpty()).ifBlank { ref.subtitle },
                artworkUrl = artwork.ifBlank { page.tracks.firstOrNull()?.artworkUrl.orEmpty() },
                itemCount = info.streamCount.coerceAtLeast(0L).takeIf { it > 0 } ?: page.tracks.size.toLong()
            ),
            page = page,
            description = localized?.description.orEmpty(),
            metadata = localized?.metadata.orEmpty()
        )
    }

    private suspend fun artistDetail(ref: CollectionRef, onPreview: (CollectionDetail) -> Unit): CollectionDetail {
        val id = ref.id.takeIf { it.startsWith("UC") } ?: CatalogMapper.collectionIdOf(ref.url).takeIf { it.startsWith("UC") }
        val root = id?.let { musicBrowse(it) }
        if (root != null) {
            val preview = YoutubeMusicArtistPage.parse(root, ref.copy(id = id))
            if (preview != null && preview.tracks.isNotEmpty()) {
                onPreview(musicArtistDetail(ref, id, preview))
                val expanded = coroutineScope {
                    YoutubeMusicArtistPage.shelves(root).mapNotNull { shelf ->
                        val endpoint = shelf.more ?: return@mapNotNull null
                        val browseId = endpoint.optString("browseId")
                        val params = endpoint.optString("params")
                        if (shelf.type == ReleaseType.Unknown && !browseId.startsWith("VL")) return@mapNotNull null
                        Triple(shelf.type, browseId, params)
                    }.distinct().take(6).map { (type, browseId, params) ->
                        async { type to musicBrowse(browseId, params) }
                    }.awaitAll()
                }
                val releases = expanded.flatMap { (type, page) -> page?.let { YoutubeMusicArtistPage.releases(it, type) }.orEmpty() }
                val moreTracks = expanded.filter { it.first == ReleaseType.Unknown }.flatMap { (_, page) ->
                    page?.let { YoutubeMusicArtistPage.tracks(it, preview.name, videos = false) }.orEmpty()
                }.linkedTo(preview.name, preview.channelUrl)
                val artist = preview.copy(
                    tracks = (preview.tracks + moreTracks).distinctBy { it.id }.take(50),
                    albums = (preview.albums + releases.filter { it.first == ReleaseType.Album }.map { it.second }).distinctBy { it.id },
                    singles = (preview.singles + releases.filter { it.first.isSingleLike }.map { it.second }).distinctBy { it.id },
                    compilations = (preview.compilations + releases.filter { it.first == ReleaseType.Compilation }.map { it.second }).distinctBy { it.id }
                )
                return musicArtistDetail(ref, id, artist)
            }
        }
        return extractorArtistDetail(ref)
    }

    private fun musicArtistDetail(ref: CollectionRef, id: String, artist: ArtistDetail) = CollectionDetail(
        ref.copy(id = id, title = artist.name, artworkUrl = artist.portraitUrl, itemCount = artist.tracks.size.toLong()),
        CatalogPage(
            tracks = artist.tracks,
            collections = artist.albums + artist.singles + artist.compilations + artist.playlists + artist.featuredPlaylists + artist.relatedArtists
        ),
        artist
    )

    private fun musicBrowse(id: String, params: String = "", continuation: String = "") = music.browse(
        ExtractorRuntime.localization().languageCode,
        ExtractorRuntime.contentCountry().countryCode,
        id,
        params,
        continuation
    )

    private suspend fun extractorArtistDetail(ref: CollectionRef): CollectionDetail {
        val info = ChannelInfo.getInfo(service, ref.url)
        val resolvedName = chooseDesktopArtistName(ref.title, info.name.orEmpty())
        val tabPages = info.tabs.orEmpty().mapNotNull { handler ->
            val page = runCatching { ChannelTabInfo.getInfo(service, handler) }
                .getOrNull()
                ?.let { CatalogMapper.toPage(it.relatedItems.orEmpty(), null, null) }
                ?: return@mapNotNull null
            ArtistTabPage(desktopArtistTabKind(handler), page)
        }
        val merged = tabPages
            .map(ArtistTabPage::page)
            .fold(CatalogPage()) { accumulator, page -> accumulator.mergedWith(page) }

        val tracksFromTab = tabPages
            .filter { it.kind == DesktopArtistTabKind.TRACKS }
            .flatMap { it.page.tracks }
            .distinctBy { it.id }
        val topTracks = tracksFromTab
            .ifEmpty { merged.tracks.filter { artistLabelMatches(it.artist, resolvedName) } }
            .ifEmpty { fallbackArtistTracks(ref.title.ifBlank { resolvedName }) }
            .distinctBy { it.id }
            .take(MAX_ARTIST_TRACKS)

        val videos = tabPages
            .filter { it.kind == DesktopArtistTabKind.VIDEOS }
            .flatMap { it.page.tracks }
            .filterNot { video -> topTracks.any { it.id == video.id } }
            .distinctBy { it.id }
            .take(MAX_ARTIST_VIDEOS)

        val albumsFromTab = tabPages
            .filter { it.kind == DesktopArtistTabKind.ALBUMS }
            .flatMap { it.page.collections }
            .map { it.copy(kind = CollectionKind.ALBUM) }
            .distinctBy { it.id }
        val albums = albumsFromTab
            .ifEmpty { fallbackArtistAlbums(ref.title.ifBlank { resolvedName }) }
            .distinctBy { it.id }
            .take(MAX_ARTIST_ALBUMS)

        val playlists = tabPages
            .filter { it.kind == DesktopArtistTabKind.PLAYLISTS }
            .flatMap { it.page.collections }
            .map { it.copy(kind = CollectionKind.PLAYLIST) }
            .distinctBy { it.id }
            .take(MAX_ARTIST_PLAYLISTS)

        val relatedArtists = info.relatedItems
            .orEmpty()
            .filterIsInstance<ChannelInfoItem>()
            .mapNotNull(CatalogMapper::toCollection)
            .filterNot { artistLabelMatches(it.title, resolvedName) }
            .distinctBy { it.id }
            .take(MAX_RELATED_ARTISTS)

        val portrait = desktopArtistArtworkUrl(
            info.avatarUrl.orEmpty().ifBlank { ref.artworkUrl },
            ARTIST_PORTRAIT_SIZE
        )
        val banner = info.bannerUrl.orEmpty().trim()
        val biography = info.description.orEmpty()
            .replace(Regex("\\s*\\n+\\s*"), "\n")
            .replace(Regex("[ \\t]{2,}"), " ")
            .trim()
        val artist = ArtistDetail(
            name = resolvedName,
            biography = biography,
            portraitUrl = portrait,
            bannerUrl = banner,
            subscriberCount = info.subscriberCount,
            tracks = topTracks,
            videos = videos,
            albums = albums,
            playlists = playlists,
            relatedArtists = relatedArtists
        )
        val page = CatalogPage(
            tracks = (topTracks + videos).distinctBy { it.id },
            collections = (albums + playlists + relatedArtists).distinctBy { it.id },
            cursor = null
        )
        return CollectionDetail(
            ref = ref.copy(
                title = resolvedName,
                artworkUrl = portrait,
                itemCount = topTracks.size.toLong()
            ),
            page = page,
            artist = artist
        )
    }

    private suspend fun fallbackArtistTracks(name: String): List<Track> {
        val page = searchOrEmpty(name, SearchFilter.SONGS)
        val matching = page.tracks.filter { artistLabelMatches(it.artist, name) }
        return matching.ifEmpty { page.tracks }.take(MAX_ARTIST_TRACKS)
    }

    private suspend fun fallbackArtistAlbums(name: String): List<CollectionRef> {
        val page = searchOrEmpty(name, SearchFilter.ALBUMS)
        val matching = page.collections.filter { artistLabelMatches(it.subtitle, name) }
        return matching.ifEmpty { page.collections }
            .map { it.copy(kind = CollectionKind.ALBUM) }
            .take(MAX_ARTIST_ALBUMS)
    }

    private suspend fun searchOrEmpty(name: String, filter: SearchFilter): CatalogPage = try {
        search(name, filter)
    } catch (cancellation: CancellationException) {
        throw cancellation
    } catch (_: Exception) {
        CatalogPage()
    }

    private data class ArtistTabPage(
        val kind: DesktopArtistTabKind?,
        val page: CatalogPage
    )

    private companion object {
        const val MAX_ARTIST_TRACKS = 20
        const val MAX_ARTIST_VIDEOS = 16
        const val MAX_ARTIST_ALBUMS = 24
        const val MAX_ARTIST_PLAYLISTS = 16
        const val MAX_RELATED_ARTISTS = 16
        const val ARTIST_PORTRAIT_SIZE = 720
    }
}

internal enum class DesktopArtistTabKind {
    TRACKS,
    VIDEOS,
    ALBUMS,
    PLAYLISTS
}

internal fun isGeneratedMixId(playlistId: String): Boolean = playlistId.removePrefix("VL").startsWith("RDTMAK")

internal fun generatedMixKey(mixId: String, language: String, country: String): String = "$language|$country|${mixId.removePrefix("VL")}"

private val generatedMixSnapshots = ConcurrentHashMap<String, Pair<Long, CollectionDetail>>()
private val generatedMixGeneration = java.util.concurrent.atomic.AtomicLong()
private const val PERSONAL_MIX_TRACK_LIMIT = 200
private const val PERSONAL_MIX_CONTINUATIONS = 3
private const val ARTIST_SONGS_LIMIT = 500
private const val ARTIST_SONGS_CONTINUATIONS = 19
private val SONGS_PAGE_RETRY_DELAYS_MS = longArrayOf(500L, 2_000L)
private const val GENERATED_MIX_TTL_MS = 6L * 60L * 60L * 1_000L
private const val MAX_GENERATED_MIX_SNAPSHOTS = 24

internal fun desktopArtistTabKind(handler: ListLinkHandler): DesktopArtistTabKind? {
    val labels = handler.contentFilters.orEmpty().map { it.name }
    return desktopArtistTabKind(labels)
}

internal fun desktopArtistTabKind(labels: List<String>): DesktopArtistTabKind? {
    val tokens = labels.map { it.trim().lowercase(Locale.ROOT) }
    fun matches(primary: String, aliases: List<String>): Boolean {
        val expected = primary.lowercase(Locale.ROOT)
        return tokens.any { token ->
            token == expected || aliases.any { alias -> token.contains(alias) }
        }
    }
    return when {
        matches(ChannelTabs.TRACKS, listOf("track", "song", "brani", "canzoni")) -> DesktopArtistTabKind.TRACKS
        matches(ChannelTabs.VIDEOS, listOf("video", "clip")) -> DesktopArtistTabKind.VIDEOS
        matches(ChannelTabs.ALBUMS, listOf("album", "release", "discografia")) -> DesktopArtistTabKind.ALBUMS
        matches(ChannelTabs.PLAYLISTS, listOf("playlist", "mix")) -> DesktopArtistTabKind.PLAYLISTS
        else -> null
    }
}

internal fun chooseDesktopArtistName(requestedName: String, resolvedName: String): String {
    val requested = CatalogMapper.cleanArtist(requestedName).trim()
    val resolved = CatalogMapper.cleanArtist(resolvedName).trim()
    if (resolved.isBlank()) return requested
    if (requested.isBlank()) return resolved
    val requestedKey = desktopArtistIdentity(requested)
    val resolvedKey = desktopArtistIdentity(resolved)
    val looksLikeTrackTitle = !requested.contains(" - ") &&
        resolved.startsWith("$requested - ", ignoreCase = true)
    return when {
        looksLikeTrackTitle -> requested
        requestedKey == resolvedKey -> requested
        else -> resolved
    }
}

internal fun desktopArtistArtworkUrl(url: String, size: Int = 720): String {
    val clean = url.trim()
    if (clean.isBlank()) return ""
    val youtubeImage = clean.contains("yt3.", ignoreCase = true) ||
        clean.contains("googleusercontent.com", ignoreCase = true) ||
        clean.contains("ggpht.com", ignoreCase = true)
    if (!youtubeImage) return clean
    val suffix = clean.substringAfterLast('=', "")
    if (suffix.isBlank() || (!suffix.startsWith('s') && !suffix.startsWith('w'))) return clean
    val base = clean.substringBeforeLast('=')
    return "$base=s${size.coerceIn(256, 1280)}-c-k-c0x00ffffff-no-rj"
}

fun artistCreditMatches(credit: String, artistName: String): Boolean {
    val identity = desktopArtistIdentity(artistName)
    if (identity.isBlank()) return false
    return desktopArtistIdentity(credit) == identity || ArtistCreditSeparator.split(credit).any { desktopArtistIdentity(it) == identity }
}

private val ArtistCreditSeparator = Regex(""",| & | feat\. | feat | featuring | x """, RegexOption.IGNORE_CASE)

internal fun artistLabelMatches(candidate: String, artistName: String): Boolean {
    val candidateKey = desktopArtistIdentity(candidate)
    val artistKey = desktopArtistIdentity(artistName)
    if (candidateKey.isBlank() || artistKey.isBlank()) return false
    return candidateKey == artistKey ||
        candidateKey.contains(artistKey) ||
        artistKey.contains(candidateKey)
}

private val DesktopArtistSeparators = Regex("""[^\p{L}\p{N}]+""")

private fun desktopArtistIdentity(value: String): String = CatalogMapper.cleanArtist(value)
    .lowercase(Locale.ROOT)
    .replace(DesktopArtistSeparators, " ")
    .trim()
