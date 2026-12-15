package com.luc4n3x.levyra.data.local

import androidx.room.Room
import androidx.room.testing.MigrationTestHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class LevyraDatabaseMigration35To36Test {
    @get:Rule
    val helper = MigrationTestHelper(
        InstrumentationRegistry.getInstrumentation(),
        LevyraDatabase::class.java,
        emptyList(),
        FrameworkSQLiteOpenHelperFactory()
    )

    @Test
    fun existingExclusionsSurviveAndContentFilterTablesStartEmpty() {
        val name = "migration-35-36-test"
        helper.createDatabase(name, 35).use { db ->
            db.execSQL(
                "INSERT INTO excluded_artists (artistKey, browseId, name, excludedAt) VALUES ('UC1', 'UC1', 'Artist', 1)"
            )
            db.execSQL(
                "INSERT INTO recommendation_feedback (trackKey, artistKeys, kind, updatedAt) " +
                    "VALUES ('id|t', 'artist', 'LESS_LIKE_THIS', 1)"
            )
        }
        helper.runMigrationsAndValidate(name, 36, true, *LevyraDatabase.MIGRATIONS).use { db ->
            db.query("SELECT name FROM excluded_artists WHERE artistKey = 'UC1'").use { rows ->
                assertTrue(rows.moveToFirst())
                assertEquals("Artist", rows.getString(0))
            }
            db.query("SELECT kind FROM recommendation_feedback WHERE trackKey = 'id|t'").use { rows ->
                assertTrue(rows.moveToFirst())
                assertEquals("LESS_LIKE_THIS", rows.getString(0))
            }
            db.query("SELECT COUNT(*) FROM blocked_tracks").use { rows ->
                assertTrue(rows.moveToFirst())
                assertEquals(0, rows.getInt(0))
            }
            db.query("SELECT COUNT(*) FROM ai_track_labels").use { rows ->
                assertTrue(rows.moveToFirst())
                assertEquals(0, rows.getInt(0))
            }
        }
    }

    @Test
    fun platformLabelsNeverOverwriteUserVerdictsAndStayBounded() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val database = Room.inMemoryDatabaseBuilder(context, LevyraDatabase::class.java).build()
        try {
            val dao = database.aiTrackLabelsDao()
            val platform = listOf("platform_audio", "platform_video")
            val protectedLabels = listOf("user_ai_music", "user_synthetic_voice", "user_not_ai")
            fun row(key: String, label: String, at: Long) = AiTrackLabelEntity(key, label, "UC1", "T", "A", at)

            dao.upsert(row("yt:aaaaaaaaaaa", "user_not_ai", 1))
            assertFalse(dao.upsertPlatformLabel(row("yt:aaaaaaaaaaa", "platform_audio", 2), protectedLabels, platform, 10))
            assertEquals("user_not_ai", dao.find("yt:aaaaaaaaaaa")?.label)

            assertTrue(dao.upsertPlatformLabel(row("yt:bbbbbbbbbbb", "platform_audio", 3), protectedLabels, platform, 2))
            assertTrue(dao.upsertPlatformLabel(row("yt:ccccccccccc", "platform_video", 4), protectedLabels, platform, 2))
            assertTrue(dao.upsertPlatformLabel(row("yt:ddddddddddd", "platform_audio", 5), protectedLabels, platform, 2))
            val keys = dao.all().map { it.trackKey }.toSet()
            assertEquals(setOf("yt:aaaaaaaaaaa", "yt:ccccccccccc", "yt:ddddddddddd"), keys)

            val blocked = database.blockedTracksDao()
            blocked.upsert(BlockedTrackEntity("yt:eeeeeeeeeee", "Song", "Artist", "", 7))
            assertEquals(listOf("yt:eeeeeeeeeee"), blocked.all().map { it.trackKey })
            blocked.delete(listOf("yt:eeeeeeeeeee"))
            assertTrue(blocked.all().isEmpty())
        } finally {
            database.close()
        }
    }
}
