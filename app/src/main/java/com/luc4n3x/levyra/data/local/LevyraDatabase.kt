package com.luc4n3x.levyra.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

const val LEVYRA_DATABASE_VERSION = 33

@Database(
    entities = [
        FavoriteTrackEntity::class,
        DownloadEntity::class,
        PlaylistEntity::class,
        PlaylistTrackEntity::class,
        PlaylistAlbumEntity::class,
        ListenEventEntity::class,
        PlaybackQueueItemEntity::class,
        PlaybackQueueStateEntity::class,
        OfflineDownloadTaskEntity::class,
        LyricsCacheEntity::class,
        LyricsSelectionEntity::class,
        MotionArtworkEntity::class,
        PlaybackSourceMatchEntity::class,
        ArtistLoreEntity::class,
        ListenLifetimeTrackEntity::class,
        ListenLifetimeArtistEntity::class,
        RecognitionHistoryEntity::class,
        FollowedArtistEntity::class,
        PlaylistTagEntity::class,
        PlaylistTagLinkEntity::class,
        ExcludedArtistEntity::class,
        RecommendationFeedbackEntity::class,
        QueueSpaceEntity::class,
        LocalMediaEntity::class,
        PersonalCollectionEntity::class,
        PersonalCollectionTrackEntity::class,
        PodcastSubscriptionEntity::class,
        PodcastEpisodeProgressEntity::class,
        SavedPlaylistEntity::class,
        PlaylistSyncEntity::class
    ],
    version = LEVYRA_DATABASE_VERSION,
    exportSchema = true
)
abstract class LevyraDatabase : RoomDatabase() {
    abstract fun favoriteTracksDao(): FavoriteTracksDao
    abstract fun downloadedTracksDao(): DownloadedTracksDao
    abstract fun playlistDao(): PlaylistDao
    abstract fun listenEventsDao(): ListenEventsDao
    abstract fun playbackQueueDao(): PlaybackQueueDao
    abstract fun offlineDownloadTasksDao(): OfflineDownloadTasksDao
    abstract fun lyricsCacheDao(): LyricsCacheDao
    abstract fun lyricsSelectionDao(): LyricsSelectionDao
    abstract fun motionArtworkDao(): MotionArtworkDao
    abstract fun playbackSourceMatchDao(): PlaybackSourceMatchDao
    abstract fun artistLoreDao(): ArtistLoreDao
    abstract fun listenLifetimeDao(): ListenLifetimeDao
    abstract fun recognitionHistoryDao(): RecognitionHistoryDao
    abstract fun followedArtistsDao(): FollowedArtistsDao
    abstract fun playlistTagsDao(): PlaylistTagsDao
    abstract fun excludedArtistsDao(): ExcludedArtistsDao
    abstract fun recommendationFeedbackDao(): RecommendationFeedbackDao
    abstract fun localMediaDao(): LocalMediaDao
    abstract fun personalCollectionDao(): PersonalCollectionDao
    abstract fun podcastLibraryDao(): PodcastLibraryDao
    abstract fun savedPlaylistsDao(): SavedPlaylistsDao
    abstract fun playlistSyncDao(): PlaylistSyncDao

    companion object {
        @Volatile private var instance: LevyraDatabase? = null

        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS playlists (
                        id TEXT NOT NULL PRIMARY KEY,
                        name TEXT NOT NULL,
                        coverUrl TEXT NOT NULL,
                        createdAt INTEGER NOT NULL,
                        updatedAt INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS playlist_tracks (
                        playlistId TEXT NOT NULL,
                        trackId TEXT NOT NULL,
                        position INTEGER NOT NULL,
                        title TEXT NOT NULL,
                        artist TEXT NOT NULL,
                        album TEXT NOT NULL,
                        durationMs INTEGER NOT NULL,
                        videoUrl TEXT NOT NULL,
                        thumbnailUrl TEXT NOT NULL,
                        largeThumbnailUrl TEXT NOT NULL,
                        source TEXT NOT NULL,
                        accentStart INTEGER NOT NULL,
                        accentEnd INTEGER NOT NULL,
                        addedAt INTEGER NOT NULL,
                        PRIMARY KEY(playlistId, trackId),
                        FOREIGN KEY(playlistId) REFERENCES playlists(id) ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS index_playlist_tracks_playlistId ON playlist_tracks(playlistId)")
            }
        }

        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS listen_events (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        trackId TEXT NOT NULL,
                        title TEXT NOT NULL,
                        artist TEXT NOT NULL,
                        album TEXT NOT NULL,
                        durationMs INTEGER NOT NULL,
                        videoUrl TEXT NOT NULL,
                        thumbnailUrl TEXT NOT NULL,
                        largeThumbnailUrl TEXT NOT NULL,
                        source TEXT NOT NULL,
                        listenedMs INTEGER NOT NULL,
                        completed INTEGER NOT NULL,
                        startedAt INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS index_listen_events_startedAt ON listen_events(startedAt)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_listen_events_trackId ON listen_events(trackId)")
            }
        }

        private val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS playback_queue_items (
                        position INTEGER NOT NULL PRIMARY KEY,
                        payload TEXT NOT NULL,
                        identity TEXT NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS playback_queue_state (
                        singletonId INTEGER NOT NULL PRIMARY KEY,
                        currentIndex INTEGER NOT NULL,
                        positionMs INTEGER NOT NULL,
                        shuffleEnabled INTEGER NOT NULL,
                        shuffleOrder TEXT NOT NULL,
                        shuffleCursor INTEGER NOT NULL,
                        history TEXT NOT NULL,
                        repeatMode TEXT NOT NULL,
                        radioEnabled INTEGER NOT NULL,
                        generation INTEGER NOT NULL,
                        updatedAt INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        private val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS offline_download_tasks (
                        taskKey TEXT NOT NULL PRIMARY KEY,
                        trackId TEXT NOT NULL,
                        payload TEXT NOT NULL,
                        title TEXT NOT NULL,
                        artist TEXT NOT NULL,
                        state TEXT NOT NULL,
                        progress INTEGER NOT NULL,
                        workId TEXT NOT NULL,
                        error TEXT NOT NULL,
                        createdAt INTEGER NOT NULL,
                        updatedAt INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        private val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS lyrics_cache (
                        cacheKey TEXT NOT NULL PRIMARY KEY,
                        titleKey TEXT NOT NULL,
                        artistKey TEXT NOT NULL,
                        durationBucket INTEGER NOT NULL,
                        videoId TEXT NOT NULL,
                        languageCode TEXT NOT NULL,
                        translate INTEGER NOT NULL,
                        synced INTEGER NOT NULL,
                        provider TEXT NOT NULL,
                        confidence INTEGER NOT NULL,
                        payload TEXT NOT NULL,
                        negative INTEGER NOT NULL,
                        createdAt INTEGER NOT NULL,
                        updatedAt INTEGER NOT NULL,
                        lastAccessedAt INTEGER NOT NULL,
                        expiresAt INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS index_lyrics_cache_expiresAt ON lyrics_cache(expiresAt)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_lyrics_cache_lastAccessedAt ON lyrics_cache(lastAccessedAt)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_lyrics_cache_titleKey_artistKey_durationBucket_languageCode_translate ON lyrics_cache(titleKey, artistKey, durationBucket, languageCode, translate)")
            }
        }

        private val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE favorite_tracks RENAME TO favorite_tracks_old")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS favorite_tracks (
                        id TEXT NOT NULL PRIMARY KEY,
                        title TEXT NOT NULL,
                        artist TEXT NOT NULL,
                        album TEXT NOT NULL,
                        durationMs INTEGER NOT NULL,
                        streamUrl TEXT NOT NULL,
                        videoUrl TEXT NOT NULL,
                        thumbnailUrl TEXT NOT NULL,
                        largeThumbnailUrl TEXT NOT NULL,
                        source TEXT NOT NULL,
                        moodTags TEXT NOT NULL,
                        energy INTEGER NOT NULL,
                        vocal INTEGER NOT NULL,
                        replayScore INTEGER NOT NULL,
                        cacheScore INTEGER NOT NULL,
                        accentStart INTEGER NOT NULL,
                        accentEnd INTEGER NOT NULL,
                        youtubeLoudnessDb REAL,
                        youtubePerceptualLoudnessDb REAL,
                        isrc TEXT NOT NULL,
                        upc TEXT NOT NULL,
                        releaseDate TEXT NOT NULL,
                        year TEXT NOT NULL,
                        trackNumber INTEGER NOT NULL,
                        discNumber INTEGER NOT NULL,
                        explicit INTEGER NOT NULL,
                        albumBrowseId TEXT NOT NULL,
                        artistBrowseIds TEXT NOT NULL,
                        counterpartVideoId TEXT NOT NULL,
                        videoType TEXT NOT NULL,
                        metadataProvider TEXT NOT NULL,
                        metadataConfidence INTEGER NOT NULL,
                        canonicalAlbumUrl TEXT NOT NULL,
                        createdAt INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    INSERT INTO favorite_tracks (
                        id, title, artist, album, durationMs, streamUrl, videoUrl,
                        thumbnailUrl, largeThumbnailUrl, source, moodTags, energy,
                        vocal, replayScore, cacheScore, accentStart, accentEnd,
                        youtubeLoudnessDb, youtubePerceptualLoudnessDb, isrc, upc,
                        releaseDate, year, trackNumber, discNumber, explicit,
                        albumBrowseId, artistBrowseIds, counterpartVideoId, videoType,
                        metadataProvider, metadataConfidence, canonicalAlbumUrl, createdAt
                    )
                    SELECT
                        id, title, artist, album, durationMs, streamUrl, videoUrl,
                        thumbnailUrl, largeThumbnailUrl, source, moodTags, energy,
                        vocal, replayScore, cacheScore, accentStart, accentEnd,
                        NULL, NULL, '', '', '', '', 0, 0, 0, '', '', '', '', '', 0, '', createdAt
                    FROM favorite_tracks_old
                    """.trimIndent()
                )
                db.execSQL("DROP TABLE favorite_tracks_old")
                db.execSQL("ALTER TABLE playlist_tracks RENAME TO playlist_tracks_old")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS playlist_tracks (
                        playlistId TEXT NOT NULL,
                        trackId TEXT NOT NULL,
                        position INTEGER NOT NULL,
                        title TEXT NOT NULL,
                        artist TEXT NOT NULL,
                        album TEXT NOT NULL,
                        durationMs INTEGER NOT NULL,
                        videoUrl TEXT NOT NULL,
                        thumbnailUrl TEXT NOT NULL,
                        largeThumbnailUrl TEXT NOT NULL,
                        source TEXT NOT NULL,
                        accentStart INTEGER NOT NULL,
                        accentEnd INTEGER NOT NULL,
                        youtubeLoudnessDb REAL,
                        youtubePerceptualLoudnessDb REAL,
                        isrc TEXT NOT NULL,
                        upc TEXT NOT NULL,
                        releaseDate TEXT NOT NULL,
                        year TEXT NOT NULL,
                        trackNumber INTEGER NOT NULL,
                        discNumber INTEGER NOT NULL,
                        explicit INTEGER NOT NULL,
                        albumBrowseId TEXT NOT NULL,
                        artistBrowseIds TEXT NOT NULL,
                        counterpartVideoId TEXT NOT NULL,
                        videoType TEXT NOT NULL,
                        metadataProvider TEXT NOT NULL,
                        metadataConfidence INTEGER NOT NULL,
                        canonicalAlbumUrl TEXT NOT NULL,
                        addedAt INTEGER NOT NULL,
                        PRIMARY KEY(playlistId, trackId),
                        FOREIGN KEY(playlistId) REFERENCES playlists(id) ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    INSERT INTO playlist_tracks (
                        playlistId, trackId, position, title, artist, album, durationMs,
                        videoUrl, thumbnailUrl, largeThumbnailUrl, source, accentStart,
                        accentEnd, youtubeLoudnessDb, youtubePerceptualLoudnessDb, isrc,
                        upc, releaseDate, year, trackNumber, discNumber, explicit,
                        albumBrowseId, artistBrowseIds, counterpartVideoId, videoType,
                        metadataProvider, metadataConfidence, canonicalAlbumUrl, addedAt
                    )
                    SELECT
                        playlistId, trackId, position, title, artist, album, durationMs,
                        videoUrl, thumbnailUrl, largeThumbnailUrl, source, accentStart,
                        accentEnd, NULL, NULL, '', '', '', '', 0, 0, 0, '', '', '', '', '', 0, '', addedAt
                    FROM playlist_tracks_old
                    """.trimIndent()
                )
                db.execSQL("DROP TABLE playlist_tracks_old")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_playlist_tracks_playlistId ON playlist_tracks(playlistId)")
            }
        }

        private val MIGRATION_7_8 = object : Migration(7, 8) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE listen_events ADD COLUMN artistBrowseIds TEXT NOT NULL DEFAULT ''")
            }
        }

        private val MIGRATION_8_9 = object : Migration(8, 9) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS motion_artwork (
                        identityKey TEXT NOT NULL PRIMARY KEY,
                        provider TEXT,
                        url TEXT,
                        mimeType TEXT,
                        width INTEGER,
                        height INTEGER,
                        confidence INTEGER NOT NULL,
                        expiresAt INTEGER NOT NULL,
                        lastVerifiedAt INTEGER NOT NULL,
                        configEpoch INTEGER NOT NULL,
                        negative INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS index_motion_artwork_expiresAt ON motion_artwork(expiresAt)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_motion_artwork_lastVerifiedAt ON motion_artwork(lastVerifiedAt)")
            }
        }

        private val MIGRATION_9_10 = object : Migration(9, 10) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE downloaded_tracks ADD COLUMN downloadPreset TEXT NOT NULL DEFAULT 'Legacy'")
                db.execSQL("ALTER TABLE downloaded_tracks ADD COLUMN downloadQuality TEXT NOT NULL DEFAULT 'Unknown'")
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS index_downloaded_tracks_trackId_downloadPreset_downloadQuality " +
                        "ON downloaded_tracks(trackId, downloadPreset, downloadQuality)"
                )
            }
        }

        private val MIGRATION_10_11 = object : Migration(10, 11) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS playback_source_matches (
                        matchKey TEXT NOT NULL PRIMARY KEY,
                        canonicalKey TEXT NOT NULL,
                        mode TEXT NOT NULL,
                        audioQuality TEXT NOT NULL,
                        sourceVideoId TEXT NOT NULL,
                        sourceVideoUrl TEXT NOT NULL,
                        provider TEXT NOT NULL,
                        manifestJson TEXT NOT NULL,
                        confidence INTEGER NOT NULL,
                        successCount INTEGER NOT NULL,
                        failureCount INTEGER NOT NULL,
                        blockedUntil INTEGER NOT NULL,
                        createdAt INTEGER NOT NULL,
                        updatedAt INTEGER NOT NULL,
                        lastValidatedAt INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS index_playback_source_matches_canonicalKey ON playback_source_matches(canonicalKey)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_playback_source_matches_sourceVideoId ON playback_source_matches(sourceVideoId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_playback_source_matches_updatedAt ON playback_source_matches(updatedAt)")
            }
        }

        private val MIGRATION_11_12 = object : Migration(11, 12) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS artist_lore (
                        cacheKey TEXT NOT NULL PRIMARY KEY,
                        artistKey TEXT NOT NULL,
                        browseId TEXT NOT NULL,
                        languageCode TEXT NOT NULL,
                        text TEXT NOT NULL,
                        description TEXT NOT NULL,
                        pageTitle TEXT NOT NULL,
                        pageId INTEGER NOT NULL,
                        entityId TEXT NOT NULL,
                        thumbnailUrl TEXT NOT NULL,
                        originalImageUrl TEXT NOT NULL,
                        sourceUrl TEXT NOT NULL,
                        confidence INTEGER NOT NULL,
                        negative INTEGER NOT NULL,
                        createdAt INTEGER NOT NULL,
                        updatedAt INTEGER NOT NULL,
                        lastAccessedAt INTEGER NOT NULL,
                        expiresAt INTEGER NOT NULL,
                        staleUntil INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS index_artist_lore_artistKey_languageCode ON artist_lore(artistKey, languageCode)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_artist_lore_browseId_languageCode ON artist_lore(browseId, languageCode)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_artist_lore_expiresAt ON artist_lore(expiresAt)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_artist_lore_lastAccessedAt ON artist_lore(lastAccessedAt)")
            }
        }

        private val MIGRATION_12_13 = object : Migration(12, 13) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS lyrics_selections (
                        trackKey TEXT NOT NULL PRIMARY KEY,
                        candidateId TEXT NOT NULL,
                        provider TEXT NOT NULL,
                        title TEXT NOT NULL,
                        artist TEXT NOT NULL,
                        durationSec INTEGER NOT NULL,
                        payload TEXT NOT NULL,
                        updatedAt INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS index_lyrics_selections_updatedAt " +
                        "ON lyrics_selections(updatedAt)"
                )
            }
        }

        private val MIGRATION_13_14 = object : Migration(13, 14) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS index_lyrics_selections_updatedAt " +
                        "ON lyrics_selections(updatedAt)"
                )
            }
        }

        private val MIGRATION_14_15 = object : Migration(14, 15) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE offline_download_tasks ADD COLUMN batchKey TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE offline_download_tasks ADD COLUMN batchTitle TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE offline_download_tasks ADD COLUMN batchKind TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE offline_download_tasks ADD COLUMN batchArtworkUrl TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE offline_download_tasks ADD COLUMN batchPosition INTEGER NOT NULL DEFAULT 0")
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS index_offline_download_tasks_batchKey " +
                        "ON offline_download_tasks(batchKey)"
                )
            }
        }

        private val MIGRATION_15_16 = object : Migration(15, 16) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS listen_lifetime_tracks (" +
                        "trackKey TEXT NOT NULL, " +
                        "trackId TEXT NOT NULL, " +
                        "title TEXT NOT NULL, " +
                        "artist TEXT NOT NULL, " +
                        "listenedMs INTEGER NOT NULL, " +
                        "countedPlays INTEGER NOT NULL, " +
                        "completedCount INTEGER NOT NULL, " +
                        "eventCount INTEGER NOT NULL, " +
                        "firstPlayedAt INTEGER NOT NULL, " +
                        "lastPlayedAt INTEGER NOT NULL, " +
                        "PRIMARY KEY(trackKey))"
                )
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS listen_lifetime_artists (" +
                        "artistKey TEXT NOT NULL, " +
                        "name TEXT NOT NULL, " +
                        "listenedMs INTEGER NOT NULL, " +
                        "countedPlays INTEGER NOT NULL, " +
                        "completedCount INTEGER NOT NULL, " +
                        "eventCount INTEGER NOT NULL, " +
                        "firstPlayedAt INTEGER NOT NULL, " +
                        "lastPlayedAt INTEGER NOT NULL, " +
                        "PRIMARY KEY(artistKey))"
                )
            }
        }

        private val MIGRATION_16_17 = object : Migration(16, 17) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS recognition_history (" +
                        "id TEXT NOT NULL, " +
                        "recognizedAt INTEGER NOT NULL, " +
                        "title TEXT NOT NULL, " +
                        "artist TEXT NOT NULL, " +
                        "album TEXT NOT NULL, " +
                        "artworkUrl TEXT NOT NULL, " +
                        "provider TEXT NOT NULL, " +
                        "providerTrackId TEXT NOT NULL, " +
                        "isrc TEXT NOT NULL, " +
                        "youtubeVideoId TEXT NOT NULL, " +
                        "year TEXT NOT NULL, " +
                        "PRIMARY KEY(id))"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS index_recognition_history_recognizedAt " +
                        "ON recognition_history(recognizedAt)"
                )
            }
        }

        private val MIGRATION_17_18 = object : Migration(17, 18) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS followed_artists (" +
                        "artistKey TEXT NOT NULL, browseId TEXT NOT NULL, name TEXT NOT NULL, " +
                        "thumbnailUrl TEXT NOT NULL, followedAt INTEGER NOT NULL, PRIMARY KEY(artistKey))"
                )
            }
        }

        private val MIGRATION_18_19 = object : Migration(18, 19) {
            override fun migrate(db: SupportSQLiteDatabase) {
                val playlistColumns = mutableSetOf<String>()
                db.query("PRAGMA table_info(playlists)").use { cursor ->
                    val nameIndex = cursor.getColumnIndex("name")
                    while (cursor.moveToNext()) {
                        if (nameIndex >= 0) playlistColumns += cursor.getString(nameIndex)
                    }
                }
                if ("hidden" !in playlistColumns) {
                    db.execSQL("ALTER TABLE playlists ADD COLUMN hidden INTEGER NOT NULL DEFAULT 0")
                }
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS playlist_tags (" +
                        "id TEXT NOT NULL, name TEXT NOT NULL, normalizedName TEXT NOT NULL, " +
                        "createdAt INTEGER NOT NULL, PRIMARY KEY(id))"
                )
                db.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS index_playlist_tags_normalizedName " +
                        "ON playlist_tags(normalizedName)"
                )
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS playlist_tag_links (" +
                        "playlistId TEXT NOT NULL, tagId TEXT NOT NULL, assignedAt INTEGER NOT NULL, " +
                        "PRIMARY KEY(playlistId, tagId), " +
                        "FOREIGN KEY(playlistId) REFERENCES playlists(id) ON UPDATE NO ACTION ON DELETE CASCADE, " +
                        "FOREIGN KEY(tagId) REFERENCES playlist_tags(id) ON UPDATE NO ACTION ON DELETE CASCADE)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS index_playlist_tag_links_playlistId ON playlist_tag_links(playlistId)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS index_playlist_tag_links_tagId ON playlist_tag_links(tagId)"
                )
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS excluded_artists (" +
                        "artistKey TEXT NOT NULL, browseId TEXT NOT NULL, name TEXT NOT NULL, " +
                        "excludedAt INTEGER NOT NULL, PRIMARY KEY(artistKey))"
                )
            }
        }

        private val MIGRATION_19_20 = object : Migration(19, 20) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS recommendation_feedback (" +
                        "trackKey TEXT NOT NULL, artistKeys TEXT NOT NULL, kind TEXT NOT NULL, " +
                        "updatedAt INTEGER NOT NULL, PRIMARY KEY(trackKey))"
                )
            }
        }

        private val MIGRATION_20_21 = object : Migration(20, 21) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE playlists ADD COLUMN coverMode TEXT NOT NULL DEFAULT 'AUTO'")
            }
        }

        private val MIGRATION_21_22 = object : Migration(21, 22) {
            override fun migrate(db: SupportSQLiteDatabase) {
                val now = System.currentTimeMillis()
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS queue_spaces (" +
                        "id TEXT NOT NULL, name TEXT NOT NULL, createdAt INTEGER NOT NULL, " +
                        "updatedAt INTEGER NOT NULL, lastActiveAt INTEGER NOT NULL, isActive INTEGER NOT NULL, " +
                        "trackCount INTEGER NOT NULL, durationMs INTEGER NOT NULL, artworkUrls TEXT NOT NULL, " +
                        "PRIMARY KEY(id))"
                )
                db.execSQL(
                    "INSERT OR IGNORE INTO queue_spaces " +
                        "(id, name, createdAt, updatedAt, lastActiveAt, isActive, trackCount, durationMs, artworkUrls) " +
                        "VALUES (?, '', ?, ?, ?, 1, (SELECT COUNT(*) FROM playback_queue_items), 0, '')",
                    arrayOf<Any>(DEFAULT_QUEUE_SPACE_ID, now, now, now)
                )
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS playback_queue_items_v22 (" +
                        "spaceId TEXT NOT NULL, position INTEGER NOT NULL, payload TEXT NOT NULL, " +
                        "identity TEXT NOT NULL, PRIMARY KEY(spaceId, position), " +
                        "FOREIGN KEY(spaceId) REFERENCES queue_spaces(id) ON UPDATE NO ACTION ON DELETE CASCADE)"
                )
                db.execSQL(
                    "INSERT INTO playback_queue_items_v22 (spaceId, position, payload, identity) " +
                        "SELECT ?, position, payload, identity FROM playback_queue_items",
                    arrayOf<Any>(DEFAULT_QUEUE_SPACE_ID)
                )
                db.execSQL("DROP TABLE playback_queue_items")
                db.execSQL("ALTER TABLE playback_queue_items_v22 RENAME TO playback_queue_items")
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS playback_queue_state_v22 (" +
                        "spaceId TEXT NOT NULL, currentIndex INTEGER NOT NULL, positionMs INTEGER NOT NULL, " +
                        "shuffleEnabled INTEGER NOT NULL, shuffleOrder TEXT NOT NULL, shuffleCursor INTEGER NOT NULL, " +
                        "history TEXT NOT NULL, repeatMode TEXT NOT NULL, radioEnabled INTEGER NOT NULL, " +
                        "generation INTEGER NOT NULL, updatedAt INTEGER NOT NULL, PRIMARY KEY(spaceId), " +
                        "FOREIGN KEY(spaceId) REFERENCES queue_spaces(id) ON UPDATE NO ACTION ON DELETE CASCADE)"
                )
                db.execSQL(
                    "INSERT INTO playback_queue_state_v22 (spaceId, currentIndex, positionMs, shuffleEnabled, " +
                        "shuffleOrder, shuffleCursor, history, repeatMode, radioEnabled, generation, updatedAt) " +
                        "SELECT ?, currentIndex, positionMs, shuffleEnabled, shuffleOrder, shuffleCursor, history, " +
                        "repeatMode, radioEnabled, generation, updatedAt FROM playback_queue_state " +
                        "ORDER BY singletonId ASC LIMIT 1",
                    arrayOf<Any>(DEFAULT_QUEUE_SPACE_ID)
                )
                db.execSQL("DROP TABLE playback_queue_state")
                db.execSQL("ALTER TABLE playback_queue_state_v22 RENAME TO playback_queue_state")
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS local_media (" +
                        "id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, identityKey TEXT NOT NULL, " +
                        "contentUri TEXT NOT NULL, volumeName TEXT NOT NULL, mediaStoreId INTEGER NOT NULL, " +
                        "filePath TEXT NOT NULL, relativePath TEXT NOT NULL, displayName TEXT NOT NULL, " +
                        "folderKey TEXT NOT NULL, folderName TEXT NOT NULL, title TEXT NOT NULL, " +
                        "artist TEXT NOT NULL, album TEXT NOT NULL, albumArtist TEXT NOT NULL, genre TEXT NOT NULL, " +
                        "year INTEGER NOT NULL, trackNumber INTEGER NOT NULL, discNumber INTEGER NOT NULL, " +
                        "durationMs INTEGER NOT NULL, mimeType TEXT NOT NULL, bitrate INTEGER NOT NULL, " +
                        "sizeBytes INTEGER NOT NULL, dateAddedMs INTEGER NOT NULL, dateModifiedMs INTEGER NOT NULL, " +
                        "albumId INTEGER NOT NULL, albumKey TEXT NOT NULL, artistKey TEXT NOT NULL, " +
                        "contentFingerprint TEXT NOT NULL, levyraTrackId TEXT NOT NULL, " +
                        "isLevyraDownload INTEGER NOT NULL, available INTEGER NOT NULL, " +
                        "missingSince INTEGER NOT NULL, lastSeenAt INTEGER NOT NULL)"
                )
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_local_media_identityKey ON local_media(identityKey)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_local_media_contentUri ON local_media(contentUri)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_local_media_folderKey ON local_media(folderKey)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_local_media_albumKey ON local_media(albumKey)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_local_media_artistKey ON local_media(artistKey)")
            }
        }

        private val MIGRATION_22_23 = object : Migration(22, 23) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE local_media ADD COLUMN composer TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE local_media ADD COLUMN lyricist TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE local_media ADD COLUMN comment TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE local_media ADD COLUMN copyright TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE local_media ADD COLUMN customTags TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE local_media ADD COLUMN fullTagSearchText TEXT NOT NULL DEFAULT ''")
            }
        }

        private val MIGRATION_23_24 = object : Migration(23, 24) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS playlist_tracks_v24 (
                        entryId TEXT NOT NULL PRIMARY KEY,
                        playlistId TEXT NOT NULL,
                        trackId TEXT NOT NULL,
                        position INTEGER NOT NULL,
                        title TEXT NOT NULL,
                        artist TEXT NOT NULL,
                        album TEXT NOT NULL,
                        durationMs INTEGER NOT NULL,
                        videoUrl TEXT NOT NULL,
                        thumbnailUrl TEXT NOT NULL,
                        largeThumbnailUrl TEXT NOT NULL,
                        source TEXT NOT NULL,
                        accentStart INTEGER NOT NULL,
                        accentEnd INTEGER NOT NULL,
                        youtubeLoudnessDb REAL,
                        youtubePerceptualLoudnessDb REAL,
                        isrc TEXT NOT NULL,
                        upc TEXT NOT NULL,
                        releaseDate TEXT NOT NULL,
                        year TEXT NOT NULL,
                        trackNumber INTEGER NOT NULL,
                        discNumber INTEGER NOT NULL,
                        explicit INTEGER NOT NULL,
                        albumBrowseId TEXT NOT NULL,
                        artistBrowseIds TEXT NOT NULL,
                        counterpartVideoId TEXT NOT NULL,
                        videoType TEXT NOT NULL,
                        metadataProvider TEXT NOT NULL,
                        metadataConfidence INTEGER NOT NULL,
                        canonicalAlbumUrl TEXT NOT NULL,
                        addedAt INTEGER NOT NULL,
                        FOREIGN KEY(playlistId) REFERENCES playlists(id) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    INSERT INTO playlist_tracks_v24 (
                        entryId, playlistId, trackId, position, title, artist, album, durationMs,
                        videoUrl, thumbnailUrl, largeThumbnailUrl, source, accentStart, accentEnd,
                        youtubeLoudnessDb, youtubePerceptualLoudnessDb, isrc, upc, releaseDate, year,
                        trackNumber, discNumber, explicit, albumBrowseId, artistBrowseIds,
                        counterpartVideoId, videoType, metadataProvider, metadataConfidence,
                        canonicalAlbumUrl, addedAt
                    )
                    SELECT
                        playlistId || ':' || trackId,
                        playlistId, trackId, position, title, artist, album, durationMs,
                        videoUrl, thumbnailUrl, largeThumbnailUrl, source, accentStart, accentEnd,
                        youtubeLoudnessDb, youtubePerceptualLoudnessDb, isrc, upc, releaseDate, year,
                        trackNumber, discNumber, explicit, albumBrowseId, artistBrowseIds,
                        counterpartVideoId, videoType, metadataProvider, metadataConfidence,
                        canonicalAlbumUrl, addedAt
                    FROM playlist_tracks
                    ORDER BY playlistId, position
                    """.trimIndent()
                )
                db.execSQL("DROP TABLE playlist_tracks")
                db.execSQL("ALTER TABLE playlist_tracks_v24 RENAME TO playlist_tracks")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_playlist_tracks_playlistId ON playlist_tracks(playlistId)")
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS index_playlist_tracks_playlistId_trackId " +
                        "ON playlist_tracks(playlistId, trackId)"
                )
            }
        }

        private val MIGRATION_24_25 = object : Migration(24, 25) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE downloaded_tracks ADD COLUMN ownership TEXT NOT NULL DEFAULT 'MANUAL'")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_downloaded_tracks_ownership ON downloaded_tracks(ownership)")
                db.execSQL("ALTER TABLE offline_download_tasks ADD COLUMN ownership TEXT NOT NULL DEFAULT 'MANUAL'")
            }
        }

        private val MIGRATION_25_26 = object : Migration(25, 26) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS personal_collections (
                        id TEXT NOT NULL PRIMARY KEY,
                        name TEXT NOT NULL,
                        sourceKind TEXT NOT NULL,
                        sourceUrl TEXT NOT NULL,
                        sourceLabel TEXT NOT NULL,
                        format TEXT NOT NULL,
                        artworkUrl TEXT NOT NULL,
                        artworkFile TEXT NOT NULL,
                        allowCleartext INTEGER NOT NULL,
                        allowLocalNetwork INTEGER NOT NULL,
                        autoRefresh INTEGER NOT NULL,
                        hosts TEXT NOT NULL,
                        etag TEXT NOT NULL,
                        lastModified TEXT NOT NULL,
                        lastSyncedAt INTEGER NOT NULL,
                        lastSyncAttemptAt INTEGER NOT NULL,
                        lastSyncError TEXT NOT NULL,
                        createdAt INTEGER NOT NULL,
                        updatedAt INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS personal_collection_tracks (
                        collectionId TEXT NOT NULL,
                        entryKey TEXT NOT NULL,
                        trackId TEXT NOT NULL,
                        position INTEGER NOT NULL,
                        title TEXT NOT NULL,
                        artist TEXT NOT NULL,
                        album TEXT NOT NULL,
                        albumArtist TEXT NOT NULL,
                        durationMs INTEGER NOT NULL,
                        audioUrl TEXT NOT NULL,
                        videoUrl TEXT NOT NULL,
                        artworkUrl TEXT NOT NULL,
                        artworkFile TEXT NOT NULL,
                        trackNumber INTEGER NOT NULL,
                        discNumber INTEGER NOT NULL,
                        year INTEGER NOT NULL,
                        addedAt INTEGER NOT NULL,
                        PRIMARY KEY(collectionId, entryKey),
                        FOREIGN KEY(collectionId) REFERENCES personal_collections(id) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS index_personal_collection_tracks_trackId " +
                        "ON personal_collection_tracks(trackId)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS index_personal_collection_tracks_collectionId_position " +
                        "ON personal_collection_tracks(collectionId, position)"
                )
            }
        }

        private val MIGRATION_26_27 = object : Migration(26, 27) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS playlist_albums (
                        entryId TEXT NOT NULL PRIMARY KEY,
                        playlistId TEXT NOT NULL,
                        albumKey TEXT NOT NULL,
                        position INTEGER NOT NULL,
                        title TEXT NOT NULL,
                        artist TEXT NOT NULL,
                        year TEXT NOT NULL,
                        thumbnailUrl TEXT NOT NULL,
                        query TEXT NOT NULL,
                        browseId TEXT NOT NULL,
                        artistBrowseId TEXT NOT NULL,
                        audioPlaylistId TEXT NOT NULL,
                        explicit INTEGER NOT NULL,
                        releaseDate TEXT NOT NULL,
                        upc TEXT NOT NULL,
                        canonicalUrl TEXT NOT NULL,
                        metadataProvider TEXT NOT NULL,
                        metadataConfidence INTEGER NOT NULL,
                        releaseType TEXT NOT NULL,
                        tracksJson TEXT NOT NULL,
                        addedAt INTEGER NOT NULL,
                        FOREIGN KEY(playlistId) REFERENCES playlists(id) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS index_playlist_albums_playlistId ON playlist_albums(playlistId)")
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS index_playlist_albums_playlistId_albumKey " +
                        "ON playlist_albums(playlistId, albumKey)"
                )
            }
        }

        private val MIGRATION_27_28 = object : Migration(27, 28) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS podcast_subscriptions (
                        browseId TEXT NOT NULL PRIMARY KEY,
                        title TEXT NOT NULL,
                        author TEXT NOT NULL,
                        thumbnailUrl TEXT NOT NULL,
                        subscribedAt INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS podcast_episode_progress (
                        episodeId TEXT NOT NULL PRIMARY KEY,
                        payload TEXT NOT NULL,
                        positionMs INTEGER NOT NULL,
                        durationMs INTEGER NOT NULL,
                        completed INTEGER NOT NULL,
                        updatedAt INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        private val MIGRATION_28_29 = object : Migration(28, 29) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS saved_playlists (
                        playlistKey TEXT NOT NULL PRIMARY KEY,
                        playlistId TEXT NOT NULL,
                        browseId TEXT NOT NULL,
                        appleStorefront TEXT NOT NULL,
                        title TEXT NOT NULL,
                        author TEXT NOT NULL,
                        thumbnailUrl TEXT NOT NULL,
                        trackCountLabel TEXT NOT NULL,
                        savedAt INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        private val MIGRATION_29_30 = object : Migration(29, 30) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE motion_artwork ADD COLUMN posterUrl TEXT")
            }
        }

        private val MIGRATION_30_31 = object : Migration(30, 31) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE downloaded_tracks ADD COLUMN artworkUrl TEXT NOT NULL DEFAULT ''")
            }
        }

        private val MIGRATION_32_33 = object : Migration(32, 33) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE downloaded_tracks ADD COLUMN sponsorSegmentsJson TEXT NOT NULL DEFAULT ''")
            }
        }

        private val MIGRATION_31_32 = object : Migration(31, 32) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `playlist_sync` (`playlistId` TEXT NOT NULL, `accountId` TEXT NOT NULL, " +
                        "`remotePlaylistId` TEXT NOT NULL, `localTitle` TEXT NOT NULL, `remoteTitle` TEXT NOT NULL, " +
                        "`videoIds` TEXT NOT NULL, `autoSync` INTEGER NOT NULL, `synced` INTEGER NOT NULL, " +
                        "`localUpdatedAt` INTEGER NOT NULL, `lastSyncedAt` INTEGER NOT NULL, `lastError` TEXT NOT NULL, " +
                        "`unmatched` INTEGER NOT NULL, `keptLocal` INTEGER NOT NULL, PRIMARY KEY(`playlistId`), " +
                        "FOREIGN KEY(`playlistId`) REFERENCES `playlists`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )"
                )
                db.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS `index_playlist_sync_accountId_remotePlaylistId` " +
                        "ON `playlist_sync` (`accountId`, `remotePlaylistId`)"
                )
            }
        }

        private val MIGRATION_34_33 = object : Migration(34, 33) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE TABLE IF NOT EXISTS `local_media_v33` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `identityKey` TEXT NOT NULL, `contentUri` TEXT NOT NULL, `volumeName` TEXT NOT NULL, `mediaStoreId` INTEGER NOT NULL, `filePath` TEXT NOT NULL, `relativePath` TEXT NOT NULL, `displayName` TEXT NOT NULL, `folderKey` TEXT NOT NULL, `folderName` TEXT NOT NULL, `title` TEXT NOT NULL, `artist` TEXT NOT NULL, `album` TEXT NOT NULL, `albumArtist` TEXT NOT NULL, `genre` TEXT NOT NULL, `composer` TEXT NOT NULL DEFAULT '', `lyricist` TEXT NOT NULL DEFAULT '', `comment` TEXT NOT NULL DEFAULT '', `copyright` TEXT NOT NULL DEFAULT '', `customTags` TEXT NOT NULL DEFAULT '', `fullTagSearchText` TEXT NOT NULL DEFAULT '', `year` INTEGER NOT NULL, `trackNumber` INTEGER NOT NULL, `discNumber` INTEGER NOT NULL, `durationMs` INTEGER NOT NULL, `mimeType` TEXT NOT NULL, `bitrate` INTEGER NOT NULL, `sizeBytes` INTEGER NOT NULL, `dateAddedMs` INTEGER NOT NULL, `dateModifiedMs` INTEGER NOT NULL, `albumId` INTEGER NOT NULL, `albumKey` TEXT NOT NULL, `artistKey` TEXT NOT NULL, `contentFingerprint` TEXT NOT NULL, `levyraTrackId` TEXT NOT NULL, `isLevyraDownload` INTEGER NOT NULL, `available` INTEGER NOT NULL, `missingSince` INTEGER NOT NULL, `lastSeenAt` INTEGER NOT NULL)")
                db.execSQL("INSERT INTO `local_media_v33` (`id`, `identityKey`, `contentUri`, `volumeName`, `mediaStoreId`, `filePath`, `relativePath`, `displayName`, `folderKey`, `folderName`, `title`, `artist`, `album`, `albumArtist`, `genre`, `composer`, `lyricist`, `comment`, `copyright`, `customTags`, `fullTagSearchText`, `year`, `trackNumber`, `discNumber`, `durationMs`, `mimeType`, `bitrate`, `sizeBytes`, `dateAddedMs`, `dateModifiedMs`, `albumId`, `albumKey`, `artistKey`, `contentFingerprint`, `levyraTrackId`, `isLevyraDownload`, `available`, `missingSince`, `lastSeenAt`) SELECT `id`, `identityKey`, `contentUri`, `volumeName`, `mediaStoreId`, `filePath`, `relativePath`, `displayName`, `folderKey`, `folderName`, `title`, `artist`, `album`, `albumArtist`, `genre`, `composer`, `lyricist`, `comment`, `copyright`, `customTags`, `fullTagSearchText`, `year`, `trackNumber`, `discNumber`, `durationMs`, `mimeType`, `bitrate`, `sizeBytes`, `dateAddedMs`, `dateModifiedMs`, `albumId`, `albumKey`, `artistKey`, `contentFingerprint`, `levyraTrackId`, `isLevyraDownload`, `available`, `missingSince`, `lastSeenAt` FROM `local_media`")
                db.execSQL("DROP TABLE `local_media`")
                db.execSQL("ALTER TABLE `local_media_v33` RENAME TO `local_media`")
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_local_media_identityKey` ON `local_media` (`identityKey`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_local_media_contentUri` ON `local_media` (`contentUri`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_local_media_folderKey` ON `local_media` (`folderKey`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_local_media_albumKey` ON `local_media` (`albumKey`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_local_media_artistKey` ON `local_media` (`artistKey`)")
            }
        }

        internal val MIGRATIONS: Array<Migration> = arrayOf(
            MIGRATION_1_2,
            MIGRATION_2_3,
            MIGRATION_3_4,
            MIGRATION_4_5,
            MIGRATION_5_6,
            MIGRATION_6_7,
            MIGRATION_7_8,
            MIGRATION_8_9,
            MIGRATION_9_10,
            MIGRATION_10_11,
            MIGRATION_11_12,
            MIGRATION_12_13,
            MIGRATION_13_14,
            MIGRATION_14_15,
            MIGRATION_15_16,
            MIGRATION_16_17,
            MIGRATION_17_18,
            MIGRATION_18_19,
            MIGRATION_19_20,
            MIGRATION_20_21,
            MIGRATION_21_22,
            MIGRATION_22_23,
            MIGRATION_23_24,
            MIGRATION_24_25,
            MIGRATION_25_26,
            MIGRATION_26_27,
            MIGRATION_27_28,
            MIGRATION_28_29,
            MIGRATION_29_30,
            MIGRATION_30_31,
            MIGRATION_31_32,
            MIGRATION_32_33,
            MIGRATION_34_33
        )

        fun get(context: Context): LevyraDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    LevyraDatabase::class.java,
                    "levyra.db"
                )
                    .addMigrations(*MIGRATIONS)
                    .build()
                    .also { instance = it }
            }
        }
    }
}
