package com.luc4n3x.levyra.data.local

import android.content.ContentValues
import android.database.sqlite.SQLiteDatabase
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
class LevyraDatabaseMigration33To34Test {
    @get:Rule
    val helper = MigrationTestHelper(
        InstrumentationRegistry.getInstrumentation(),
        LevyraDatabase::class.java,
        emptyList(),
        FrameworkSQLiteOpenHelperFactory()
    )

    @Test
    fun localMetadataAndPersonalLibrarySurviveWithEnrichmentPending() {
        val name = "migration-33-34-test"
        val before = helper.createDatabase(name, 33).use { db ->
            val values = ContentValues().apply {
                mapOf(
                    "identityKey" to "external_primary:73",
                    "contentUri" to "content://media/external_primary/audio/media/73",
                    "volumeName" to "external_primary",
                    "filePath" to "/storage/emulated/0/Music/Song.flac",
                    "relativePath" to "Music/",
                    "displayName" to "Song.flac",
                    "folderKey" to "external_primary:music/",
                    "folderName" to "Music",
                    "title" to "Song",
                    "artist" to "Artist",
                    "album" to "Album",
                    "albumArtist" to "Album artist",
                    "genre" to "Ambient",
                    "composer" to "Composer",
                    "lyricist" to "Lyricist",
                    "comment" to "User's saved edit",
                    "copyright" to "Owner",
                    "customTags" to "MOOD=Evening",
                    "fullTagSearchText" to "song artist composer evening",
                    "mimeType" to "audio/flac",
                    "albumKey" to "album-key",
                    "artistKey" to "artist-key",
                    "contentFingerprint" to "kept-fingerprint",
                    "levyraTrackId" to "abcdefghijk"
                ).forEach { (column, value) -> put(column, value) }
                mapOf(
                    "id" to 91L, "mediaStoreId" to 73L, "year" to 2026L, "trackNumber" to 2L,
                    "discNumber" to 1L, "durationMs" to 180_000L, "bitrate" to 900_000L,
                    "sizeBytes" to 20_000_000L, "dateAddedMs" to 1_000L, "dateModifiedMs" to 2_000L,
                    "albumId" to 3L, "isLevyraDownload" to 1L, "available" to 1L,
                    "missingSince" to 0L, "lastSeenAt" to 4_000L
                ).forEach { (column, value) -> put(column, value) }
            }
            db.insert("local_media", SQLiteDatabase.CONFLICT_ABORT, values)
            db.execSQL(
                "INSERT INTO downloaded_tracks (trackId, title, artist, album, durationMs, fileName, " +
                    "uri, mimeType, embeddedMetadata, downloadPreset, downloadQuality, savedAt) " +
                    "VALUES ('abcdefghijk', 'Song', 'Artist', 'Album', 180000, 'Song.flac', " +
                    "'content://media/external_primary/audio/media/73', 'audio/flac', 1, 'lossless', 'FLAC', 1000)"
            )
            db.execSQL(
                "INSERT INTO playlists (id, name, coverUrl, createdAt, updatedAt, hidden, coverMode) " +
                    "VALUES ('kept-playlist', 'Saved playlist', '', 100, 200, 0, 'AUTO')"
            )
            db.query("SELECT * FROM local_media WHERE id = 91").use { row ->
                assertTrue(row.moveToFirst())
                row.columnNames.associateWith { row.getString(row.getColumnIndexOrThrow(it)) }
            }
        }

        helper.runMigrationsAndValidate(name, 34, true, *LevyraDatabase.MIGRATIONS).use { db ->
            db.query("SELECT * FROM local_media WHERE id = 91").use { row ->
                assertTrue(row.moveToFirst())
                assertEquals(1, row.count)
                assertEquals(before, before.keys.associateWith { row.getString(row.getColumnIndexOrThrow(it)) })
                assertEquals(0, row.getInt(row.getColumnIndexOrThrow("deepTagVersion")))
            }
            db.query("SELECT COUNT(*) FROM local_media WHERE available = 1 AND deepTagVersion < 1").use { row ->
                assertTrue(row.moveToFirst())
                assertEquals(1, row.getInt(0))
            }
            db.query("SELECT uri, downloadQuality FROM downloaded_tracks WHERE trackId = 'abcdefghijk'").use { row ->
                assertTrue(row.moveToFirst())
                assertEquals("content://media/external_primary/audio/media/73", row.getString(0))
                assertEquals("FLAC", row.getString(1))
            }
            db.query("SELECT name FROM playlists WHERE id = 'kept-playlist'").use { row ->
                assertTrue(row.moveToFirst())
                assertEquals("Saved playlist", row.getString(0))
            }
        }
    }
}
