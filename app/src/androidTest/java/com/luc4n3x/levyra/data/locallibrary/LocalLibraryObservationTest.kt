package com.luc4n3x.levyra.data.locallibrary

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.luc4n3x.levyra.data.local.LevyraDatabase
import com.luc4n3x.levyra.data.local.LocalMediaEntity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class LocalLibraryObservationTest {
    @Test
    fun concurrentObserversShareRowsAndReceiveRoomInvalidations() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val database = Room.inMemoryDatabaseBuilder(context, LevyraDatabase::class.java).build()
        val sharingJob = SupervisorJob()
        try {
            val repository = LocalLibraryRepository(context, database, CoroutineScope(sharingJob + Dispatchers.IO))
            val dao = database.localMediaDao()
            dao.insertAll(listOf(track(1, "Zulu").copy(levyraTrackId = "download"), track(2, "alpha"), track(3, "Missing").copy(available = false)))
            withTimeout(10_000) {
                val catalogSnapshots = Channel<List<LocalMediaEntity>>(1)
                val pinsSnapshots = Channel<List<LocalMediaEntity>>(1)
                launch { repository.availableMedia.take(2).collect { catalogSnapshots.send(it) } }
                val initial = catalogSnapshots.receive()
                launch { repository.availableMedia.take(2).collect { pinsSnapshots.send(it) } }

                assertSame(initial, pinsSnapshots.receive())
                assertEquals(listOf("alpha", "Zulu"), initial.map { it.title })
                assertEquals("legacy custom tag", initial.first().fullTagSearchText)

                assertEquals(setOf("local:${initial.first().identityKey}", "download"), repository.readAvailableTrackIds())

                dao.markMissing(listOf(initial.first().id), now = 2L)
                assertEquals(listOf("Zulu"), repository.readAvailableMedia().map { it.title })
                val updated = catalogSnapshots.receive()
                assertSame(updated, pinsSnapshots.receive())
                assertEquals(listOf("Zulu"), updated.map { it.title })
            }
        } finally {
            sharingJob.cancelAndJoin()
            database.close()
        }
    }

    private fun track(id: Long, title: String): LocalMediaEntity =
        ScannedLocalAudio(
            volumeName = "external",
            mediaStoreId = id,
            contentUri = "content://media/external/audio/media/$id",
            filePath = "",
            relativePath = "Music/",
            displayName = "$title.flac",
            title = title,
            artist = "Artist",
            album = "Album",
            albumArtist = "Artist",
            genre = "",
            year = 2026,
            trackField = 1,
            trackText = "",
            discText = "",
            durationMs = 180_000L,
            mimeType = "audio/flac",
            bitrate = 1000,
            sizeBytes = 1_000_000L,
            dateAddedMs = 1L,
            dateModifiedMs = 1L,
            albumId = 1L
        ).toLocalMediaEntity(levyraTrackId = "", now = 1L).copy(fullTagSearchText = "legacy custom tag")
}
