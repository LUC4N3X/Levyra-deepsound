package com.luc4n3x.levyra.domain

import org.junit.Assert.assertEquals
import org.junit.Test
import kotlin.random.Random

class LevyraPersonalOrbitLargeLibraryTest {
    @Test
    fun largeFavoriteLibraryFillsOrbitFromFavoritesInOrder() {
        val ids = buildOrbit(favoriteCount = 1_500).map(Track::id)

        assertEquals((0 until LevyraPersonalOrbit.DISPLAY_LIMIT * 4).map { "fav-$it" }, ids)
    }

    @Test
    fun largeLibraryFallbackKeepsTasteAffinityRanking() {
        val ids = buildOrbit(favoriteCount = 60).map(Track::id)

        val rankedFallback = listOf(
            "lib-2428", "lib-918", "sec3-6", "lib-1602", "lib-361", "lib-2321", "lib-1537", "lib-2122",
            "lib-1530", "lib-57", "sec0-31", "lib-2467", "lib-314", "lib-50", "lib-711", "lib-2044",
            "lib-1068", "lib-822", "lib-226", "lib-2258", "lib-1190", "lib-816", "sec5-34", "lib-1361",
            "lib-1635", "lib-1891", "lib-372", "lib-474", "lib-1096", "lib-1999", "lib-2117", "lib-218",
            "lib-2474", "lib-394", "lib-612", "lib-1250", "lib-1414", "lib-1133", "lib-1978", "lib-899",
            "lib-1566", "lib-1449", "lib-249", "lib-998", "lib-1954", "lib-2289", "lib-1170", "lib-1198"
        )

        assertEquals((0 until 60).map { "fav-$it" } + rankedFallback, ids)
    }

    private fun buildOrbit(favoriteCount: Int): List<Track> {
        val random = Random(1431)
        val favorites = (0 until favoriteCount).map { index -> libraryTrack(random, "fav", index) }
        val library = (0 until 2_500).map { index -> libraryTrack(random, "lib", index) }
        val charts = (0 until 120).map { index -> libraryTrack(random, "chart", index) }
        val sections = (0 until 6).map { section ->
            HomeSection(
                title = "Section $section",
                tracks = (0 until 40).map { index -> libraryTrack(random, "sec$section", index) }
            )
        }
        return LevyraPersonalOrbit.build(
            currentTrack = favorites.first(),
            recentSearches = favorites.take(12),
            favorites = favorites,
            tracks = library,
            homeSections = sections,
            charts = charts,
            limit = LevyraPersonalOrbit.DISPLAY_LIMIT * 4,
            languageCode = "en"
        )
    }

    private fun libraryTrack(random: Random, prefix: String, index: Int): Track {
        val id = "$prefix${index.toString().padStart(7, '0')}".take(11).padEnd(11, 'x')
        val artistCount = 1 + random.nextInt(2)
        val artist = (0 until artistCount).joinToString(" & ") { "Artist ${random.nextInt(180)}" }
        return Track(
            id = "$prefix-$index",
            title = "Song $prefix $index",
            artist = artist,
            album = "Album ${random.nextInt(400)}",
            durationMs = 150_000L + random.nextInt(120_000),
            streamUrl = "",
            videoUrl = "https://www.youtube.com/watch?v=$id",
            thumbnailUrl = "https://i.scdn.co/image/${id.padEnd(22, '0')}",
            largeThumbnailUrl = "https://i.scdn.co/image/${id.padEnd(22, '0')}",
            source = "YouTube Music",
            moodTags = setOf("rap", "pop", "rock", "chill", "dance", "indie").shuffled(random).take(random.nextInt(4)).toSet(),
            energy = 50,
            vocal = 50,
            replayScore = 80,
            cacheScore = 80,
            accentStart = 0,
            accentEnd = 0
        )
    }
}
