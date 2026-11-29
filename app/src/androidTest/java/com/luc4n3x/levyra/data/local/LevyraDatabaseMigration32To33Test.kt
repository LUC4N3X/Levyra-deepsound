package com.luc4n3x.levyra.data.local

import androidx.room.testing.MigrationTestHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class LevyraDatabaseMigration32To33Test {
    @get:Rule
    val helper = MigrationTestHelper(
        InstrumentationRegistry.getInstrumentation(),
        LevyraDatabase::class.java,
        emptyList(),
        FrameworkSQLiteOpenHelperFactory()
    )

    @Test
    fun existingDownloadKeepsItsFileAndGetsEmptySegments() {
        val name = "migration-32-33-test"
        helper.createDatabase(name, 32).use { db ->
            db.execSQL(
                "INSERT INTO downloaded_tracks (trackId, title, artist, album, durationMs, fileName, " +
                    "uri, mimeType, embeddedMetadata, downloadPreset, downloadQuality, savedAt) " +
                    "VALUES ('abcdefghijk', 'Track', 'Artist', 'Album', 1000, 'track.m4a', " +
                    "'file:///track.m4a', 'audio/mp4', 0, '', '', 1)"
            )
        }
        helper.runMigrationsAndValidate(name, 33, true, *LevyraDatabase.MIGRATIONS).use { db ->
            db.query("SELECT uri, sponsorSegmentsJson FROM downloaded_tracks").use { rows ->
                assertTrue(rows.moveToFirst())
                assertEquals("file:///track.m4a", rows.getString(0))
                assertEquals("", rows.getString(1))
            }
        }
    }
}
