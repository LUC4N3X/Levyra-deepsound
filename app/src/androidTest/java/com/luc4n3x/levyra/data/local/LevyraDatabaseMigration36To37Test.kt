package com.luc4n3x.levyra.data.local

import androidx.room.Room
import androidx.room.testing.MigrationTestHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.luc4n3x.levyra.domain.ListenPlayPolicy
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class LevyraDatabaseMigration36To37Test {
    @get:Rule
    val helper = MigrationTestHelper(
        InstrumentationRegistry.getInstrumentation(),
        LevyraDatabase::class.java,
        emptyList(),
        FrameworkSQLiteOpenHelperFactory()
    )

    @Test
    fun existingListenEventsSurviveWithEmptyGenreDefault() {
        val name = "migration-36-37-test"
        helper.createDatabase(name, 36).use { db ->
            db.execSQL(
                "INSERT INTO listen_events " +
                    "(trackId, title, artist, album, durationMs, videoUrl, thumbnailUrl, largeThumbnailUrl, source, listenedMs, completed, startedAt, artistBrowseIds) " +
                    "VALUES ('t1', 'Song', 'Artist', 'Album', 200000, '', '', '', 'yt', 120000, 1, 1000, 'UC1')"
            )
        }
        helper.runMigrationsAndValidate(name, 37, true, *LevyraDatabase.MIGRATIONS).use { db ->
            db.query("SELECT trackId, listenedMs, genre FROM listen_events WHERE trackId = 't1'").use { rows ->
                assertTrue(rows.moveToFirst())
                assertEquals("t1", rows.getString(0))
                assertEquals(120_000L, rows.getLong(1))
                assertEquals("", rows.getString(2))
            }
        }
    }

    @Test
    fun genreFillAndAggregationPreserveExistingNonEmptyGenres() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val database = Room.inMemoryDatabaseBuilder(context, LevyraDatabase::class.java).build()
        try {
            val dao = database.listenEventsDao()
            dao.insert(
                ListenEventEntity(
                    trackId = "t1",
                    title = "Song 1",
                    artist = "Artist",
                    album = "Album",
                    durationMs = 180_000L,
                    videoUrl = "",
                    thumbnailUrl = "",
                    largeThumbnailUrl = "",
                    source = "test",
                    listenedMs = 90_000L,
                    completed = true,
                    startedAt = 1_000L,
                    genre = ""
                )
            )
            dao.insert(
                ListenEventEntity(
                    trackId = "t1",
                    title = "Song 1",
                    artist = "Artist",
                    album = "Album",
                    durationMs = 180_000L,
                    videoUrl = "",
                    thumbnailUrl = "",
                    largeThumbnailUrl = "",
                    source = "test",
                    listenedMs = 60_000L,
                    completed = true,
                    startedAt = 2_000L,
                    genre = "Jazz"
                )
            )

            assertEquals(1, dao.fillMissingGenre("t1", "Electronic"))
            val rows = dao.insightsGenres(
                fromMs = 0L,
                toMs = 10_000L,
                minimumEventMs = ListenPlayPolicy.MIN_EVENT_MS,
                countedPlayMs = ListenPlayPolicy.COUNTED_PLAY_MS,
                completionNumerator = ListenPlayPolicy.SHORT_TRACK_COMPLETION_NUMERATOR,
                completionDenominator = ListenPlayPolicy.SHORT_TRACK_COMPLETION_DENOMINATOR
            )
            assertEquals(2, rows.size)
            assertEquals("Electronic", rows[0].genre)
            assertEquals(90_000L, rows[0].listenedMs)
            assertEquals("Jazz", rows[1].genre)
            assertEquals(60_000L, rows[1].listenedMs)
        } finally {
            database.close()
        }
    }
}
