package com.luc4n3x.levyra.data

import com.luc4n3x.levyra.data.local.DownloadedSong
import com.luc4n3x.levyra.data.local.LyricsCacheDao
import com.luc4n3x.levyra.data.local.LyricsCacheEntity
import com.luc4n3x.levyra.data.local.LyricsCacheRow
import com.luc4n3x.levyra.data.local.LyricsSelectionDao
import com.luc4n3x.levyra.data.local.LyricsSelectionEntity
import com.luc4n3x.levyra.data.local.findFirst
import com.luc4n3x.levyra.data.local.replace
import com.luc4n3x.levyra.domain.LyricLine
import com.luc4n3x.levyra.domain.LyricsTranslationState
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LyricsTranslationToggleTest {
    private val line = LyricLine(startMs = 0L, endMs = 1_000L, text = "Buenos dias")

    @Test
    fun selectionMadeWithTheOtherTranslationSettingIsStillFound() = runBlocking {
        val dao = FakeSelectionDao()
        dao.upsert(entity("off", "first"))

        assertEquals("first", dao.findFirst(listOf("on", "off"))?.candidateId)

        dao.replace(entity("on", "second"), obsoleteKey = "off")

        assertEquals("second", dao.findFirst(listOf("off", "on"))?.candidateId)
        assertNull(dao.get("off"))
    }

    @Test
    fun localModeExplainsWhyThereIsNoTranslation() {
        assertEquals(
            LyricsTranslationState.UNAVAILABLE,
            lyricsTranslationStateFor(LyricsTranslationState.DISABLED, enabled = true, localMode = true, lines = listOf(line))
        )
        assertEquals(
            LyricsTranslationState.PROVIDER,
            lyricsTranslationStateFor(LyricsTranslationState.DISABLED, enabled = true, localMode = true, lines = listOf(line.copy(translated = "Good morning")))
        )
        assertEquals(
            LyricsTranslationState.DISABLED,
            lyricsTranslationStateFor(LyricsTranslationState.DISABLED, enabled = false, localMode = true, lines = listOf(line))
        )
        assertEquals(
            LyricsTranslationState.DISABLED,
            lyricsTranslationStateFor(LyricsTranslationState.DISABLED, enabled = true, localMode = false, lines = listOf(line))
        )
    }

    @Test
    fun partlyTranslatedSelectionFromTheOtherSettingIsTranslatedAgain() {
        val partial = listOf(line.copy(translated = "Good morning"), LyricLine(startMs = 1_000L, endMs = 2_000L, text = "Buenas noches"))
        assertEquals(
            LyricsTranslationState.DISABLED,
            restoredSelectionTranslationState(LyricsTranslationState.PROVIDER, translate = true, savedWithOtherSetting = true, lines = partial)
        )
        assertEquals(
            LyricsTranslationState.PROVIDER,
            restoredSelectionTranslationState(LyricsTranslationState.PROVIDER, translate = true, savedWithOtherSetting = false, lines = partial)
        )
        assertEquals(
            LyricsTranslationState.PROVIDER,
            restoredSelectionTranslationState(LyricsTranslationState.PROVIDER, translate = true, savedWithOtherSetting = true, lines = partial.map { it.copy(translated = "x") })
        )
    }

    @Test
    fun localModeRestoresSelectedAndCachedJapaneseLyricsWithoutNetwork() = runBlocking {
        val networkCalls = AtomicInteger()
        val translationCalls = AtomicInteger()
        val cacheDao = FakeCacheDao()
        val selectionDao = FakeSelectionDao()
        val onlineText = OnlineLyricsTextService(
            OkHttpClient.Builder()
                .addInterceptor {
                    networkCalls.incrementAndGet()
                    throw AssertionError("unexpected network call in local mode")
                }
                .build()
        )
        val backend = object : LyricsTranslationBackend {
            override val version = "counting"
            override suspend fun translate(texts: List<String>, targetLanguageTag: String): LyricsBatchTranslation {
                translationCalls.incrementAndGet()
                return LyricsBatchTranslation.Success(texts.map { "t:$it" })
            }
        }
        val repository = LyricsRepository.forTests(
            cacheDao = cacheDao,
            selectionDao = selectionDao,
            onlineLyricsText = onlineText,
            translationBackend = backend
        )
        val japaneseResult = LyricsRepository.LyricsResult(
            synced = true,
            lines = listOf(LyricLine(startMs = 0L, endMs = 1_000L, text = "また会う日まで")),
            provider = "LRCLIB",
            confidence = 90,
            cached = true,
            translationState = LyricsTranslationState.ONLINE
        )
        val payload = repository.serializeResult(japaneseResult)
        val onKey = lyricsSelectionKey("Song", "Artist", 180L, "dQw4w9WgXcQ", "en", translate = true)
        selectionDao.upsert(entity(onKey, "selected-jp", payload))

        val selectedEmissions = repository.observe(
            title = "Song",
            artist = "Artist",
            durationSec = 180L,
            videoId = "dQw4w9WgXcQ",
            languageCode = "en",
            translate = false,
            allowNetwork = false
        ).toList()

        assertEquals(1, selectedEmissions.size)
        assertTrue(selectedEmissions.single().manualSelection)
        assertEquals(0, networkCalls.get())
        assertEquals(0, translationCalls.get())

        selectionDao.delete(onKey)
        val now = System.currentTimeMillis()
        cacheDao.upsert(
            LyricsCacheEntity(
                cacheKey = "cached-jp",
                titleKey = LyricsMatcher.normalize("Song"),
                artistKey = LyricsMatcher.normalize("Artist"),
                durationBucket = 180L / 5L,
                videoId = "dQw4w9WgXcQ",
                languageCode = "en",
                translate = false,
                synced = true,
                provider = "LRCLIB",
                confidence = 90,
                payload = payload,
                negative = false,
                createdAt = now,
                updatedAt = now,
                lastAccessedAt = now,
                expiresAt = now + 60_000L
            )
        )

        val cachedEmissions = repository.observe(
            title = "Song",
            artist = "Artist",
            durationSec = 180L,
            videoId = "dQw4w9WgXcQ",
            languageCode = "en",
            translate = false,
            allowNetwork = false
        ).toList()

        assertEquals(1, cachedEmissions.size)
        assertTrue(cachedEmissions.single().cached)
        assertEquals(0, networkCalls.get())
        assertEquals(0, translationCalls.get())
    }

    @Test
    fun lyricsSavedByADownloadAreFoundInEveryAppLanguage() = runBlocking {
        val cacheDao = FakeCacheDao()
        val repository = LyricsRepository.forTests(cacheDao = cacheDao)
        val now = System.currentTimeMillis()
        val payload = repository.serializeResult(
            LyricsRepository.LyricsResult(synced = true, lines = listOf(line), provider = "LRCLIB", confidence = 90, cached = false)
        )
        cacheDao.upsert(
            LyricsCacheEntity(
                cacheKey = "download",
                titleKey = LyricsMatcher.normalize("Song"),
                artistKey = LyricsMatcher.normalize("Artist"),
                durationBucket = 180L / 5L,
                videoId = "dQw4w9WgXcQ",
                languageCode = LyricsRepository.DOWNLOAD_LYRICS_LANGUAGE,
                translate = false,
                synced = true,
                provider = "LRCLIB",
                confidence = 90,
                payload = payload,
                negative = false,
                createdAt = now,
                updatedAt = now,
                lastAccessedAt = now,
                expiresAt = now + 60_000L
            )
        )

        val restored = repository.observe("Song", "Artist", 180L, videoId = "dQw4w9WgXcQ", languageCode = "pt").first()

        assertEquals("Buenos dias", restored.lines.single().text)
        assertTrue(restored.synced)
        assertTrue(restored.cached)
        assertEquals(listOf(restored), repository.observe("Song", "Artist", 180L, languageCode = "pt", allowNetwork = false).toList())

        val seenInEnglish = repository.serializeResult(
            LyricsRepository.LyricsResult(
                synced = true, lines = listOf(line.copy(translated = "Good morning")), provider = "LRCLIB", confidence = 90, cached = false
            )
        )
        cacheDao.upsert(checkNotNull(cacheDao.get("download")).copy(languageCode = "en", payload = seenInEnglish))
        assertEquals("", repository.observe("Song", "Artist", 180L, languageCode = "fr").first().lines.single().translated)

        cacheDao.notFound = checkNotNull(cacheDao.get("download")).copy(cacheKey = "not-found", languageCode = "es", payload = "", negative = true)
        assertEquals("Buenos dias", repository.observe("Song", "Artist", 180L, languageCode = "es").toList().single().lines.single().text)
    }

    @Test
    fun fullCacheKeepsTheLyricsOfDownloadedSongs() = runBlocking {
        val cacheDao = FakeCacheDao()
        val repository = LyricsRepository.forTests(cacheDao = cacheDao)
        val now = System.currentTimeMillis()
        val yearAgo = now - 365L * 24L * 60L * 60L * 1_000L
        val payload = repository.serializeResult(
            LyricsRepository.LyricsResult(synced = true, lines = listOf(line), provider = "LRCLIB", confidence = 90, cached = false)
        )
        val downloaded = LyricsCacheEntity(
            cacheKey = "download",
            titleKey = LyricsMatcher.normalize("Song"),
            artistKey = LyricsMatcher.normalize("Artist"),
            durationBucket = 180L / 5L,
            videoId = "",
            languageCode = "en",
            translate = false,
            synced = true,
            provider = "LRCLIB",
            confidence = 90,
            payload = payload,
            negative = false,
            createdAt = yearAgo,
            updatedAt = yearAgo,
            lastAccessedAt = yearAgo,
            expiresAt = yearAgo
        )
        cacheDao.downloads += DownloadedSong("Song", "Artist")
        cacheDao.upsert(downloaded)
        cacheDao.upsert(downloaded.copy(cacheKey = "expired", titleKey = "streamed"))
        repeat(LyricsRepository.MAX_ROOM_CACHE_ENTRIES + 1) {
            cacheDao.upsert(downloaded.copy(cacheKey = "streamed-$it", titleKey = "streamed", lastAccessedAt = now + it, expiresAt = now + 60_000L))
        }

        repository.pruneRoomCache(cacheDao, now)

        assertEquals(LyricsRepository.MAX_ROOM_CACHE_ENTRIES + 1, cacheDao.evictionOrder().size)
        assertEquals(null, cacheDao.get("expired"))
        assertEquals(null, cacheDao.get("streamed-0"))
        cacheDao.upsert(downloaded.copy(cacheKey = "unreadable", confidence = 99, payload = "{}"))
        assertEquals("Buenos dias", repository.observe("Song", "Artist", 180L, languageCode = "it").first().lines.single().text)
    }

    @Test
    fun lookupsThatChangeNothingLeaveTheSavedSelectionInPlace() = runBlocking {
        val requests = AtomicInteger()
        val selectionDao = FakeSelectionDao()
        val repository = LyricsRepository.forTests(
            selectionDao = selectionDao,
            onlineLyricsText = OnlineLyricsTextService(
                OkHttpClient.Builder()
                    .addInterceptor {
                        requests.incrementAndGet()
                        throw IOException("offline")
                    }
                    .build()
            )
        )
        val payload = repository.serializeResult(
            LyricsRepository.LyricsResult(
                synced = true,
                lines = listOf(LyricLine(startMs = 0L, endMs = 1_000L, text = "また会う日まで")),
                provider = "LRCLIB",
                confidence = 90,
                cached = true,
                translationState = LyricsTranslationState.PENDING
            )
        )
        val onKey = lyricsSelectionKey("Song", "Artist", 180L, "dQw4w9WgXcQ", "en", translate = true)
        val offKey = lyricsSelectionKey("Song", "Artist", 180L, "dQw4w9WgXcQ", "en", translate = false)
        val saved = entity(onKey, "selected-jp", payload)
        selectionDao.upsert(saved)

        repository.prefetch("Song", "Artist", 180L, videoId = "dQw4w9WgXcQ", languageCode = "en", translate = true)

        assertEquals(0, requests.get())
        assertEquals(saved, selectionDao.get(onKey))

        repository.fetch("Song", "Artist", 180L, videoId = "dQw4w9WgXcQ", languageCode = "en", translate = false)

        assertTrue(requests.get() > 0)
        assertEquals(saved, selectionDao.get(onKey))
        assertNull(selectionDao.get(offKey))
    }

    @Test
    fun savingAVersionAgainOfflineKeepsItsTranslation() = runBlocking {
        val repository = LyricsRepository.forTests(
            selectionDao = FakeSelectionDao(),
            translationBackend = object : LyricsTranslationBackend {
                override val version = "prefixing"
                override suspend fun translate(texts: List<String>, targetLanguageTag: String): LyricsBatchTranslation =
                    LyricsBatchTranslation.Success(texts.map { "t:$it" })
            }
        )
        val chosen = LyricsRepository.LyricsVersion(
            id = "v1",
            title = "Song",
            artist = "Artist",
            album = "",
            durationSec = 180L,
            result = LyricsRepository.LyricsResult(
                synced = true,
                lines = listOf(line),
                provider = "LRCLIB",
                confidence = 90,
                cached = false
            )
        )

        repository.selectVersion("Song", "Artist", 180L, "", "dQw4w9WgXcQ", "en", true, chosen)
        repository.selectVersion("Song", "Artist", 180L, "", "dQw4w9WgXcQ", "en", true, chosen, allowNetwork = false)
        val restored = repository.observe(
            title = "Song",
            artist = "Artist",
            durationSec = 180L,
            videoId = "dQw4w9WgXcQ",
            languageCode = "en",
            translate = true,
            allowNetwork = false
        ).toList()

        assertEquals("t:Buenos dias", restored.single().lines.single().translated)

        val other = chosen.copy(id = "v2", result = chosen.result.copy(lines = listOf(line.copy(text = "Buenas noches"))))
        val saved = repository.selectVersion("Song", "Artist", 180L, "", "dQw4w9WgXcQ", "en", true, other, allowNetwork = false)

        assertEquals("Buenas noches", saved?.lines?.single()?.text)
    }

    @Test
    fun savingOfflineFindsTheTranslationKeptUnderTheOtherSetting() = runBlocking {
        val dao = FakeSelectionDao()
        val repository = LyricsRepository.forTests(selectionDao = dao)
        val translated = LyricsRepository.LyricsResult(
            synced = true,
            lines = listOf(line.copy(translated = "Good morning")),
            provider = "LRCLIB",
            confidence = 90,
            cached = false,
            translationState = LyricsTranslationState.ONLINE
        )
        val onKey = lyricsSelectionKey("Song", "Artist", 180L, "dQw4w9WgXcQ", "en", translate = true)
        val offKey = lyricsSelectionKey("Song", "Artist", 180L, "dQw4w9WgXcQ", "en", translate = false)
        dao.upsert(entity(onKey, "another", repository.serializeResult(translated.copy(lines = listOf(line)))))
        dao.upsert(entity(offKey, "v1", repository.serializeResult(translated)))
        val chosen = LyricsRepository.LyricsVersion(
            id = "v1",
            title = "Song",
            artist = "Artist",
            album = "",
            durationSec = 180L,
            result = translated.copy(lines = listOf(line))
        )

        val saved = repository.selectVersion("Song", "Artist", 180L, "", "dQw4w9WgXcQ", "en", true, chosen, allowNetwork = false)

        assertEquals("Good morning", saved?.lines?.single()?.translated)
    }

    @Test
    fun aLookupThatFinishesLateDoesNotUndoANewerChoice() = runBlocking {
        val dao = FakeSelectionDao()
        val key = lyricsSelectionKey("Song", "Artist", 180L, "dQw4w9WgXcQ", "en", translate = true)
        var newer: LyricsSelectionEntity? = null
        val repository = LyricsRepository.forTests(
            selectionDao = dao,
            translationBackend = object : LyricsTranslationBackend {
                override val version = "overtaken"
                override suspend fun translate(texts: List<String>, targetLanguageTag: String): LyricsBatchTranslation {
                    newer?.let { dao.upsert(it) }
                    return LyricsBatchTranslation.Success(texts.map { "t:$it" })
                }
            }
        )
        fun pending(text: String) = repository.serializeResult(
            LyricsRepository.LyricsResult(
                synced = true,
                lines = listOf(line.copy(text = text)),
                provider = "LRCLIB",
                confidence = 90,
                cached = true,
                translationState = LyricsTranslationState.PENDING
            )
        )
        dao.upsert(entity(key, "older", pending("Buenos dias")))
        newer = entity(key, "newer", pending("Buenas noches"))

        val returned = repository.fetch("Song", "Artist", 180L, videoId = "dQw4w9WgXcQ", languageCode = "en", translate = true)

        assertEquals(newer, dao.get(key))
        assertEquals("Buenas noches", returned?.lines?.single()?.text)

        newer = null
        repository.fetch("Song", "Artist", 180L, videoId = "dQw4w9WgXcQ", languageCode = "en", translate = true)

        assertTrue(dao.get(key)?.payload.orEmpty().contains("t:Buenas noches"))
    }

    private fun entity(key: String, candidateId: String, payload: String = "") = LyricsSelectionEntity(
        trackKey = key,
        candidateId = candidateId,
        provider = "LRCLIB",
        title = "Song",
        artist = "Artist",
        durationSec = 180L,
        payload = payload,
        updatedAt = 0L
    )

    private class FakeCacheDao : LyricsCacheDao {
        private val rows = ConcurrentHashMap<String, LyricsCacheEntity>()
        var notFound: LyricsCacheEntity? = null
        override suspend fun get(cacheKey: String) = rows[cacheKey] ?: notFound
        override suspend fun upsert(entity: LyricsCacheEntity) {
            rows[entity.cacheKey] = entity
        }
        override suspend fun touch(cacheKey: String, timestamp: Long) = Unit
        override suspend fun delete(cacheKey: String) {
            rows.remove(cacheKey)
        }
        override suspend fun findBestPositive(
            titleKey: String,
            artistKey: String,
            durationBucket: Long,
            minimumDurationBucket: Long,
            maximumDurationBucket: Long,
            languageCode: String,
            translate: Boolean
        ) = rows.values.firstOrNull { !it.negative && it.titleKey == titleKey && it.artistKey == artistKey && it.translate == translate && it.languageCode == languageCode }
        override suspend fun findPositivesForOffline(
            titleKey: String,
            artistKey: String,
            durationBucket: Long,
            minimumDurationBucket: Long,
            maximumDurationBucket: Long
        ) = rows.values.filter { !it.negative && it.titleKey == titleKey && it.artistKey == artistKey }.sortedByDescending { it.confidence }
        val downloads = mutableListOf<DownloadedSong>()
        override suspend fun evictionOrder() = rows.values
            .sortedWith(compareByDescending<LyricsCacheEntity> { it.negative }.thenBy { it.lastAccessedAt })
            .map { LyricsCacheRow(it.cacheKey, it.titleKey, it.artistKey, it.negative, it.expiresAt) }
        override suspend fun downloadedSongs(): List<DownloadedSong> = downloads
        override suspend fun deleteAll(cacheKeys: List<String>) = cacheKeys.forEach { rows.remove(it) }
    }

    private class FakeSelectionDao : LyricsSelectionDao {
        private val rows = ConcurrentHashMap<String, LyricsSelectionEntity>()
        override suspend fun get(trackKey: String) = rows[trackKey]
        override suspend fun upsert(entity: LyricsSelectionEntity) {
            rows[entity.trackKey] = entity
        }
        override suspend fun delete(trackKey: String) {
            rows.remove(trackKey)
        }
        override suspend fun countProviderSelections() = rows.size
        override suspend fun deleteOldestProviderSelections(count: Int) = Unit
    }
}
