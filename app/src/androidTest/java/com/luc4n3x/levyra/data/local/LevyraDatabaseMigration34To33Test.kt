package com.luc4n3x.levyra.data.local

import androidx.room.testing.MigrationTestHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class LevyraDatabaseMigration34To33Test {
    @get:Rule
    val helper = MigrationTestHelper(
        InstrumentationRegistry.getInstrumentation(),
        LevyraDatabase::class.java,
        emptyList(),
        FrameworkSQLiteOpenHelperFactory()
    )

    @Test
    fun newerLocalMediaSchemaOpensAndKeepsRows() {
        val name = "migration-34-33-test"
        helper.createDatabase(name, 33).use { db ->
            db.execSQL(
                "INSERT INTO local_media (identityKey, contentUri, volumeName, mediaStoreId, filePath, relativePath, " +
                    "displayName, folderKey, folderName, title, artist, album, albumArtist, genre, year, trackNumber, " +
                    "discNumber, durationMs, mimeType, bitrate, sizeBytes, dateAddedMs, dateModifiedMs, albumId, albumKey, " +
                    "artistKey, contentFingerprint, levyraTrackId, isLevyraDownload, available, missingSince, lastSeenAt) " +
                    "VALUES ('key', 'content://media/1', 'external', 1, '/music/a.flac', 'Music/', 'a.flac', 'music', " +
                    "'Music', 'Song', 'Artist', 'Album', 'Artist', 'Pop', 2024, 1, 1, 1000, 'audio/flac', 900, 10, 1, 1, " +
                    "1, 'album', 'artist', 'fp', '', 0, 1, 0, 1)"
            )
            db.execSQL("ALTER TABLE local_media ADD COLUMN deepTagVersion INTEGER NOT NULL DEFAULT 0")
            db.execSQL("PRAGMA user_version = 34")
        }
        helper.runMigrationsAndValidate(name, 33, true, *LevyraDatabase.MIGRATIONS).use { db ->
            db.query("SELECT identityKey, title FROM local_media").use { rows ->
                assertTrue(rows.moveToFirst())
                assertEquals("key", rows.getString(0))
                assertEquals("Song", rows.getString(1))
            }
            db.query("PRAGMA table_info(local_media)").use { columns ->
                val names = buildList { while (columns.moveToNext()) add(columns.getString(1)) }
                assertFalse("deepTagVersion" in names)
            }
        }
    }
}
