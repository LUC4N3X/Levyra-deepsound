package com.luc4n3x.levyra.desktop.app.state

import com.luc4n3x.levyra.desktop.core.model.Track
import com.luc4n3x.levyra.desktop.core.radio.SavedStation
import com.luc4n3x.levyra.desktop.core.storage.AppPaths
import com.luc4n3x.levyra.desktop.core.storage.JsonFileStore
import com.luc4n3x.levyra.desktop.core.storage.LibraryStore
import com.luc4n3x.levyra.feature.discovery.BubbleLevel
import com.luc4n3x.levyra.feature.discovery.DiscoveryCard
import com.luc4n3x.levyra.feature.discovery.DiscoveryEngine
import com.luc4n3x.levyra.feature.discovery.DiscoveryReason
import com.luc4n3x.levyra.feature.discovery.DiscoveryReasonKind
import com.luc4n3x.levyra.feature.discovery.DiscoverySources
import java.nio.file.Files
import java.nio.file.Path
import java.time.LocalDate
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.serializer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class DiscoveryDeckControllerTest {
    @get:Rule
    val temporary = TemporaryFolder()

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
    private val monday = LocalDate.of(2026, 11, 23)

    @After
    fun tearDown() = scope.cancel()

    @Test
    fun saveAddsToWeeklyPlaylistAndUndoRemovesIt() {
        val library = libraryStore()
        val controller = controller(library)
        controller.open(listOf(card("a"), card("b")))
        controller.save()
        val weekly = library.current.playlists.single { it.id == controller.weeklyPlaylistId }
        assertEquals("levyra-discovery-2026-w48", weekly.id)
        assertEquals(listOf("a"), weekly.tracks.map { it.id })
        assertEquals("b", controller.deck.value.current?.track?.id)
        assertEquals(DiscoveryNoticeKind.Saved, controller.deck.value.notice?.kind)
        controller.undo()
        assertEquals("a", controller.deck.value.current?.track?.id)
        assertTrue(library.current.playlists.single { it.id == controller.weeklyPlaylistId }.tracks.isEmpty())
    }

    @Test
    fun dismissedAndSavedTracksAreNotShownAgain() {
        val library = libraryStore()
        val interactions = temporary.root.toPath().resolve("interactions.json")
        val first = controller(library, interactions)
        first.open(listOf(card("a"), card("b"), card("c")))
        first.dismiss()
        first.save()
        assertTrue(first.deck.value.canUndo)
        val reopened = controller(library, interactions)
        reopened.open(listOf(card("a"), card("b"), card("c")))
        assertEquals(listOf("c"), reopened.deck.value.deck.cards.map { it.track.id })
    }

    @Test
    fun undoingDismissalShowsTheCardAgainLater() {
        val library = libraryStore()
        val interactions = temporary.root.toPath().resolve("interactions.json")
        val controller = controller(library, interactions)
        controller.open(listOf(card("a"), card("b")))
        controller.dismiss()
        controller.undo()
        assertEquals("a", controller.deck.value.current?.track?.id)
        val reopened = controller(library, interactions).apply { open(listOf(card("a"))) }
        assertEquals("a", reopened.deck.value.current?.track?.id)
    }

    @Test
    fun failedSaveAdvancesLikeAndroidAndReportsIt() {
        val paths = AppPaths(temporary.newFolder().toPath()).prepare()
        val library = LibraryStore.create(paths)
        Files.createDirectories(paths.libraryFile.resolveSibling("${paths.libraryFile.fileName}.tmp"))
        val controller = controller(library)
        controller.open(listOf(card("a"), card("b")))
        controller.save()
        assertEquals("b", controller.deck.value.current?.track?.id)
        assertEquals(DiscoveryNoticeKind.SaveFailed, controller.deck.value.notice?.kind)
        assertEquals("", controller.deck.value.deck.history.single().playlistId)
        assertTrue(library.current.playlists.none { it.id == controller.weeklyPlaylistId && it.tracks.isNotEmpty() })
    }

    @Test
    fun failedUndoKeepsTheSongSavedAndReportsIt() {
        val paths = AppPaths(temporary.newFolder().toPath()).prepare()
        val library = LibraryStore.create(paths)
        val controller = controller(library)
        controller.open(listOf(card("a"), card("b")))
        controller.save()
        Files.createDirectories(paths.libraryFile.resolveSibling("${paths.libraryFile.fileName}.tmp"))
        controller.undo()
        assertEquals("b", controller.deck.value.current?.track?.id)
        assertEquals(DiscoveryNoticeKind.SaveFailed, controller.deck.value.notice?.kind)
        assertEquals(listOf("a"), library.current.playlists.single { it.id == controller.weeklyPlaylistId }.tracks.map { it.id })
    }

    @Test
    fun swipeDecisionForAnOlderCardIsIgnored() {
        val controller = controller(libraryStore())
        controller.open(listOf(card("a"), card("b"), card("c")))
        val draggedKey = controller.deck.value.current!!.key
        controller.save()
        controller.decide(draggedKey, save = false)
        assertEquals("b", controller.deck.value.current?.track?.id)
        controller.decide(controller.deck.value.current!!.key, save = false)
        assertEquals("c", controller.deck.value.current?.track?.id)
    }

    @Test
    fun legacyDesktopDismissalsStillHideTheirCards() {
        val controller = controller(libraryStore(), legacyDismissed = listOf("title a|artist a"))
        controller.open(listOf(card("a"), card("b")))
        assertEquals(listOf("b"), controller.deck.value.deck.cards.map { it.track.id })
    }

    @Test
    fun undoStaysAvailableAfterTheLastCard() {
        val controller = controller(libraryStore())
        controller.open(listOf(card("a")))
        controller.dismiss()
        assertNull(controller.deck.value.current)
        assertTrue(controller.deck.value.canUndo)
        controller.undo()
        assertEquals("a", controller.deck.value.current?.track?.id)
    }

    @Test
    fun warmBuildsTheFeedFromTheSharedEngine() {
        val engine = DiscoveryEngine(emptySources(regional = { (1..12).map { track("r$it", "Song $it", "Artist $it").toDiscoveryTrack() } }))
        val controller = controller(libraryStore(), engine = engine)
        controller.warm()
        assertEquals(DiscoveryFeedStatus.Ready, controller.deck.value.status)
        assertTrue(controller.deck.value.deck.cards.isNotEmpty())
        assertTrue(controller.deck.value.deck.cards.all { it.reason.kind == DiscoveryReasonKind.Trending })
    }

    @Test
    fun allSourcesFailingShowsTheErrorState() {
        val engine = DiscoveryEngine(emptySources(regional = { error("offline") }, newMusic = { _, _ -> error("offline") }, similarArtist = { error("offline") }, editorial = { error("offline") }))
        val controller = controller(libraryStore(), engine = engine)
        controller.warm()
        assertEquals(DiscoveryFeedStatus.Error, controller.deck.value.status)
    }

    @Test
    fun levelChoiceIsRememberedAcrossSessions() {
        val levelFile = temporary.root.toPath().resolve("level.json")
        val first = controller(libraryStore(), levelFile = levelFile)
        first.setLevel(BubbleLevel.OutOfOrbit)
        assertEquals(BubbleLevel.OutOfOrbit, first.deck.value.request.level)
        assertEquals(BubbleLevel.OutOfOrbit, controller(libraryStore(), levelFile = levelFile).deck.value.request.level)
    }

    @Test
    fun previewStartsInsideLongTracksAndAtZeroForShortOnes() {
        assertEquals(0L, discoveryPreviewStartMs(35_000L))
        assertEquals(63_000L, discoveryPreviewStartMs(210_000L))
    }

    @Test
    fun legacyRadioFavoritesWithoutNewFieldsStillDecode() {
        val file = temporary.root.toPath().resolve("radio.json")
        Files.writeString(file, """[{"uuid":"one","name":"One","streamUrl":"https://radio.example/one","details":"Italy · rock"}]""")
        val store = JsonFileStore(file, ListSerializer(SavedStation.serializer()), { emptyList() })
        val saved = store.read().single()
        assertEquals("One", saved.name)
        assertEquals(0L, saved.addedAt)
        assertTrue(saved.tags.isEmpty())
    }

    private fun libraryStore(): LibraryStore = LibraryStore.create(AppPaths(temporary.newFolder().toPath()).prepare())

    private fun controller(
        library: LibraryStore,
        interactionsFile: Path = temporary.root.toPath().resolve("i-${System.nanoTime()}.json"),
        levelFile: Path = temporary.root.toPath().resolve("l-${System.nanoTime()}.json"),
        engine: DiscoveryEngine = DiscoveryEngine(emptySources()),
        legacyDismissed: List<String> = emptyList()
    ) = DiscoveryDeckController(
        scope = scope,
        libraryStore = library,
        engine = engine,
        interactionStore = JsonFileStore(interactionsFile, String.serializer(), { "" }),
        levelStore = JsonFileStore(levelFile, String.serializer(), { "" }),
        legacyDismissed = { legacyDismissed },
        loadScenes = { emptyList() },
        previewUrl = { "" },
        playerFactory = { error("unused") },
        pauseMain = { false },
        resumeMain = {},
        playTracks = { _, _ -> },
        language = { "it" },
        today = { monday },
        io = Dispatchers.Unconfined
    )

    private fun emptySources(
        regional: suspend (String) -> List<com.luc4n3x.levyra.domain.Track> = { emptyList() },
        newMusic: suspend (String, String) -> List<com.luc4n3x.levyra.domain.Track> = { _, _ -> emptyList() },
        similarArtist: suspend (String) -> List<com.luc4n3x.levyra.domain.Track> = { emptyList() },
        editorial: suspend (String) -> List<com.luc4n3x.levyra.domain.Track> = { emptyList() }
    ) = DiscoverySources(
        similarToTrack = { emptyList() },
        newMusic = newMusic,
        followedReleases = { error("offline") },
        similarArtistTracks = similarArtist,
        regional = regional,
        editorial = editorial
    )

    private fun card(id: String) = DiscoveryCard(track(id, "Title $id", "Artist $id").toDiscoveryTrack(), DiscoveryReason(DiscoveryReasonKind.Editorial))

    private fun track(id: String, title: String, artist: String) =
        Track(id = id, title = title, artist = artist, videoUrl = "https://example.com/$id", artworkUrl = "https://img.example/$id.jpg", durationMs = 200_000L)
}
