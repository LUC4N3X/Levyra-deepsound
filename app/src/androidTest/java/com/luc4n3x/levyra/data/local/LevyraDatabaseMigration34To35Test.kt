package com.luc4n3x.levyra.data.local

import androidx.room.Room
import androidx.room.testing.MigrationTestHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class LevyraDatabaseMigration34To35Test {
    @get:Rule
    val helper = MigrationTestHelper(
        InstrumentationRegistry.getInstrumentation(),
        LevyraDatabase::class.java,
        emptyList(),
        FrameworkSQLiteOpenHelperFactory()
    )

    @Test
    fun existingDataSurvivesAndPendingScrobblesTableIsUsable() {
        val name = "migration-34-35-test"
        helper.createDatabase(name, 34).use { db ->
            db.execSQL(
                "INSERT INTO playlists (id, name, coverUrl, createdAt, updatedAt) VALUES ('p1', 'Mix', '', 1, 1)"
            )
        }
        helper.runMigrationsAndValidate(name, 35, true, *LevyraDatabase.MIGRATIONS).use { db ->
            db.query("SELECT name FROM playlists WHERE id = 'p1'").use { rows ->
                assertTrue(rows.moveToFirst())
                assertEquals("Mix", rows.getString(0))
            }
            db.query("SELECT COUNT(*) FROM pending_scrobbles").use { rows ->
                assertTrue(rows.moveToFirst())
                assertEquals(0, rows.getInt(0))
            }
        }
    }

    @Test
    fun pendingScrobblesAreUniqueOrderedAndScopedToTheAccount() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val database = Room.inMemoryDatabaseBuilder(context, LevyraDatabase::class.java).build()
        try {
            val dao = database.pendingScrobblesDao()
            fun row(trackId: String, startedAt: Long, account: String = "a") = PendingScrobbleEntity(
                provider = "lastfm", accountKey = account, trackId = trackId, title = "T", artist = "A", album = "",
                durationMs = 200_000, startedAt = startedAt, listenedMs = 120_000, queuedAt = startedAt
            )
            assertTrue(dao.insert(row("x", 300)) > 0)
            assertEquals(-1L, dao.insert(row("x", 300)))
            dao.insert(row("y", 100))
            dao.insert(row("z", 200))
            dao.insert(row("other", 50, account = "b"))
            assertEquals(listOf("y", "z", "x"), dao.oldest("lastfm", "a", 10).map { it.trackId })

            dao.keepNewest("lastfm", "a", 2)
            assertEquals(listOf("z", "x"), dao.oldest("lastfm", "a", 10).map { it.trackId })

            dao.deleteOtherAccounts("lastfm", "a", Long.MAX_VALUE)
            assertEquals(2, dao.count())
            dao.deleteStartedBefore("lastfm", "a", 250)
            assertEquals(listOf("x"), dao.oldest("lastfm", "a", 10).map { it.trackId })
            dao.deleteProvider("lastfm")
            assertEquals(0, dao.count())
        } finally {
            database.close()
        }
    }
}
