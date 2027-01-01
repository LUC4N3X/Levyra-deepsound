package com.luc4n3x.levyra.desktop.core.storage

import com.luc4n3x.levyra.desktop.core.model.Track
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class AudioVersionStoreTest {
    @get:Rule val temporary = TemporaryFolder()
    private var now = 1_000L

    @Test
    fun aChoiceSurvivesARestartAndReachesEveryCopyOfTheSong() {
        val paths = AppPaths(temporary.root.toPath())
        AudioVersionStore.create(paths).choose(song(), OLDER)

        val reopened = AudioVersionStore.create(paths)
        assertEquals(OLDER, reopened.choiceFor(song().copy(id = "playlist-row", videoUrl = "https://music.youtube.com/watch?v=$OFFICIAL"))?.videoId)
        assertNull(reopened.choiceFor(song("otherSong01")))
    }

    @Test
    fun pickingTheOfficialUploadForgetsTheChoice() {
        val store = store()
        store.choose(song(), OLDER)
        store.choose(song(), OFFICIAL)
        assertNull(store.choiceFor(song()))
        assertNull(store().choiceFor(song()))
    }

    @Test
    fun aMissingUploadIsTriedAgainLater() {
        val store = store()
        store.choose(song(), OLDER)
        store.markUnavailable(OLDER)
        assertNull(store.choiceFor(song()))
        now += 10 * 60_000L
        assertEquals(OLDER, store.choiceFor(song())?.videoId)
    }

    @Test
    fun onlyCopiesSavedBeforeTheChoiceAreOutdated() {
        val store = store()
        assertFalse(store.outdates(song(), 0L))
        store.choose(song(), OLDER)
        assertTrue(store.outdates(song(), now))
        assertFalse(store.outdates(song(), now + 1))
    }

    @Test
    fun theOldestChoiceLeavesWhenTheFileIsFull() {
        val store = store()
        val songs = (0..500).map { song("song%07d".format(it)) }
        songs.forEach { now++; store.choose(it, OLDER) }
        assertNull(store.choiceFor(songs.first()))
        assertEquals(500, songs.count { store.choiceFor(it) != null })
    }

    @Test
    fun goingBackToTheOfficialUploadOutdatesOnlyCopiesOfTheOtherOnes() {
        listOf(OLDER to 5_000L, "thirdCopy01" to 6_000L, OFFICIAL to 7_000L).forEach { (upload, at) ->
            now = at
            store().choose(song(), upload)
        }
        val reopened = store()
        assertTrue(reopened.hasChanged(song()))
        assertEquals(listOf(false, true, true, false), listOf(4_999L, 5_000L, 7_000L, 7_001L).map { reopened.outdates(song(), it) })
    }

    @Test
    fun aDownloadOfAnotherUploadDoesNotCountAsTheChosenOne() {
        val store = store()
        store.noteDownloaded(song(), OLDER)
        assertFalse(store.hasChanged(song()))
        store.choose(song(), OLDER)
        now = 8_000L
        store.noteDownloaded(song(), OLDER)
        assertFalse(store.outdates(song(), 8_000L))
        store.noteDownloaded(song(), "")
        assertTrue(store.outdates(song(), 8_000L))
        store.markUnavailable(OLDER)
        store.noteDownloaded(song(), "")
        assertNull(store.choiceFor(song()))
        assertEquals(OLDER, store.savedVideoId(song()))
    }

    @Test
    fun pickingTheOfficialUploadFirstStoresNothing() {
        val store = store()
        store.choose(song(), OFFICIAL)
        assertFalse(store.hasChanged(song()))
    }

    @Test
    fun onlyStreamedSongsOfferOtherVersions() {
        val store = store()
        assertTrue(store.offers(song()))
        assertFalse(store.offers(song().copy(artist = "")))
        assertFalse(store.offers(song().copy(musicVideo = true)))
        assertFalse(store.offers(song().copy(live = true)))
        assertFalse(store.offers(song().copy(offlinePath = "song.mp3")))
        assertFalse(store.offers(song().copy(videoUrl = "https://radio.example/live.mp3")))
    }

    private fun store() = AudioVersionStore(
        JsonFileStore(
            temporary.root.toPath().resolve("audio-versions.json"),
            MapSerializer(String.serializer(), AudioVersionChoice.serializer()),
            { emptyMap() }
        ),
        nowMillis = { now }
    )

    private fun song(id: String = OFFICIAL) = Track(id, "Road", "North Wind", videoUrl = Track.watchUrlOf(id))

    private companion object {
        const val OFFICIAL = "official001"
        const val OLDER = "olderCopy01"
    }
}
