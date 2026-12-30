package com.luc4n3x.levyra.nexus.identity

import org.junit.Assert.assertEquals
import org.junit.Test

class OriginalSongOrderTest {
    private fun order(query: String, vararg songs: Pair<String, String>): List<Pair<String, String>> =
        originalSongsFirst(query, songs.toList(), { it.first }, { it.second })

    @Test fun theNamedArtistComesBeforeEveryOtherVersion() {
        val cover = "One Moment In Time" to "Cover Singer"
        val copied = "One Moment In Time - Original Artist" to "Someone"
        val original = "One Moment in Time (Remastered)" to "Original Artist"

        listOf("one moment in time - original artist", "Original Artist one moment in time").forEach { query ->
            assertEquals(listOf(original, cover, copied), order(query, cover, copied, original))
        }
    }

    @Test fun artistNamesMatchWithoutArticleGuestsOrChannelSuffix() {
        val cover = "Silent Road" to "Someone"
        listOf("The Lanterns", "Guest & The Lanterns", "LanternsVEVO", "Lanterns VEVO", "Lanterns - Topic").forEach { artist ->
            val original = "Silent Road" to artist
            assertEquals(artist, listOf(original, cover), order("silent road lanterns", cover, original))
        }
    }

    @Test fun labeledCoversGoLastWhenOnlyTheTitleIsKnown() {
        val labeled = "Silent Road (Cover)" to "Someone"
        val karaoke = "Silent Road" to "Karaoke Stars"
        val credited = "Silent Road covered by Someone" to "Channel"
        val first = "Silent Road" to "The Lanterns"
        val second = "Silent Road" to "Second Band"

        assertEquals(
            listOf(first, second, labeled, karaoke, credited),
            order("silent road", labeled, karaoke, first, credited, second)
        )
    }

    @Test fun aTrailingCoverLabelCountsOnlyWhenTheCoveredSongIsListed() {
        val cover = "Silent Road cover" to "Someone"
        val credited = "Silent Road Lanterns Cover" to "Channel"
        val original = "Silent Road" to "The Lanterns"
        val ownTitle = "Blow My Cover" to "The Lanterns"

        assertEquals(
            listOf(ownTitle, original, cover, credited),
            order("silent road", cover, ownTitle, credited, original)
        )
    }

    @Test fun aGenuineTitleEndingInCoverIsNotACopyOfAShorterSong() {
        val shorter = "Blow" to "Second Band"
        val ownTitle = "Blow My Cover" to "The Lanterns"

        assertEquals(listOf(ownTitle, shorter), order("lanterns", ownTitle, shorter))
    }

    @Test fun aTrailingCoverLabelMayNameTheStyleOrThePerformer() {
        val original = "Silent Metal" to "The Lanterns"
        listOf(
            "Silent Metal Cover",
            "Silent Metal Acoustic Cover",
            "Silent Metal The Lanterns Piano Cover",
            "Silent Metal Someone Cover"
        ).forEach { title ->
            val cover = title to "Someone"
            assertEquals(title, listOf(original, cover), order("silent metal", cover, original))
        }
    }

    @Test fun packagingWordsDoNotOutweighTheNamedArtist() {
        val original = "Silent Road" to "The Lanterns"
        val requests = mapOf(
            "lyrics" to listOf("Silent Road (Lyrics)", "Silent Road Lyrics"),
            "official music video" to listOf("Silent Road (Official Music Video)", "Silent Road Official Music Video HD"),
            "video" to listOf("Silent Road (Video)"),
            "audio" to listOf("Silent Road (Official Audio)")
        )
        requests.forEach { (packaging, titles) ->
            titles.forEach { title ->
                val cover = title to "Someone"
                val query = "silent road lanterns $packaging"
                assertEquals(title, listOf(original, cover), order(query, cover, original))
            }
        }
    }

    @Test fun aTitleMadeOfPackagingWordsStillMatches() {
        val cover = "Video" to "Someone"
        val original = "Video" to "The Lanterns"

        assertEquals(listOf(original, cover), order("video lanterns", cover, original))
    }

    @Test fun aCoverMayCreditTheWholeNameOfTheOriginalArtist() {
        listOf(
            "Silent Road Night Rock Cover" to "Night Rock",
            "Silent Road Night Rock Piano Cover" to "Night Rock",
            "Silent Road Hill and Valley Cover" to "Hill & Valley",
            "Silent Road by The Lanterns Acoustic Cover" to "The Lanterns"
        ).forEach { (title, artist) ->
            val original = "Silent Road" to artist
            val cover = title to "Someone"
            assertEquals(title, listOf(original, cover), order("silent road", cover, original))
        }
    }

    @Test fun coverWordsInsideAnOrdinaryTitleAreNotLabels() {
        val other = "Bright Sea" to "The Lanterns"
        listOf("Tribute", "Karaoke", "Karaoke Night", "Tribute (Live)", "Covers", "Covered by Roses", "Cover Band").forEach { title ->
            val song = title to "The Lanterns"
            assertEquals(title, listOf(song, other), order("lanterns", song, other))
        }
    }

    @Test fun karaokeAndTributeCopiesOfAListedSongGoLast() {
        val original = "Silent Road" to "The Lanterns"
        listOf(
            "Silent Road Karaoke",
            "Silent Road Karaoke Version",
            "Silent Road Karaoke (Lyrics)",
            "Silent Road Karaoke (Official Audio)",
            "Silent Road Karaoke Instrumental With Lyrics",
            "Silent Road Cover (2020)",
            "Silent Road Cover (feat. Guest)",
            "Silent Road (feat. Guest) Cover",
            "Silent Road Cover Official Video",
            "Silent Road Tribute (Live)",
            "Silent Road | Karaoke",
            "Silent Road (Karaoke Version)",
            "Silent Road Tribute",
            "Silent Road Tribute to The Lanterns",
            "Silent Road (In the Style of The Lanterns)",
            "Silent Road Originally Performed by The Lanterns"
        ).forEach { title ->
            val copy = title to "Someone"
            assertEquals(title, listOf(original, copy), order("silent road", copy, original))
        }
    }

    @Test fun aSongTitleMadeOfCoverWordsIsNotACoverRequest() {
        val cover = "Cover Me (Cover)" to "Someone"
        val original = "Cover Me" to "The Lanterns"

        assertEquals(listOf(original, cover), order("cover me", cover, original))
        assertEquals(listOf(original, cover), order("cover me lanterns", cover, original))
    }

    @Test fun aShorterTitleByTheNamedArtistIsNotTheRequestedSong() {
        val cover = "Silent Road" to "Someone"
        val shorter = "Silent" to "The Lanterns"
        val original = "Silent Road" to "The Lanterns"

        assertEquals(
            listOf(original, cover, shorter),
            order("silent road lanterns", cover, shorter, original)
        )
        assertEquals(listOf(cover, shorter), order("silent road lanterns", cover, shorter))
    }

    @Test fun aShorterTitleDoesNotWinThroughRepeatedOrPackagingWords() {
        listOf(
            Triple("bye bye bye lanterns", "Bye Bye Bye", "Bye"),
            Triple("video games lanterns", "Video Games", "Games"),
            Triple("my video lanterns", "My Video", "My"),
            Triple("silent road lanterns remix", "Silent Road (Night Remix)", "Silent Road")
        ).forEach { (query, requested, shorter) ->
            val asked = requested to "Someone"
            val other = shorter to "The Lanterns"
            assertEquals(query, listOf(asked, other), order(query, asked, other))
        }
    }

    @Test fun aRequestedCoverKeepsTheServiceOrder() {
        val cover = "Silent Road (Cover)" to "Someone"
        val original = "Silent Road" to "The Lanterns"

        assertEquals(listOf(cover, original), order("silent road lanterns cover", cover, original))
    }

    @Test fun aTitleThatContainsAnArtistNameIsNotReadAsAnArtist() {
        val famous = "Love Story (Radio Edit)" to "Famous Singer"
        val other = "Story" to "Love"

        assertEquals(listOf(famous, other), order("love story", famous, other))
    }

    @Test fun theReadingThatExplainsMostOfTheQueryWins() {
        val other = "Story" to "Love"
        val famous = "Love Story" to "Famous Singer"
        val live = "Love Story (Live)" to "Famous Singer & Guest"

        assertEquals(
            listOf(famous, live, other),
            order("love story famous singer", other, famous, live)
        )
    }

    @Test fun unrelatedSongsOfTheNamedArtistDoNotMove() {
        val cover = "Silent Road" to "Someone"
        val unrelated = "Bright Sea" to "The Lanterns"

        assertEquals(listOf(cover, unrelated), order("silent road lanterns", cover, unrelated))
        assertEquals(listOf(cover, unrelated), order("lanterns", cover, unrelated))
    }

    @Test fun titlesThatOnlyContainTheWordCoverAreNotCovers() {
        val song = "Cover Me" to "The Lanterns"
        val other = "Bright Sea" to "The Lanterns"

        assertEquals(listOf(song, other), order("lanterns songs", song, other))
    }
}
