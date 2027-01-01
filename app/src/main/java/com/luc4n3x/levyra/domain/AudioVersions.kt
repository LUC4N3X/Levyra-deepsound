package com.luc4n3x.levyra.domain

import com.luc4n3x.levyra.nexus.identity.MusicIdentityText
import java.time.Instant
import java.time.ZoneOffset
import java.time.temporal.ChronoUnit
import kotlin.math.abs

data class AudioVersionUpload(
    val videoId: String,
    val title: String,
    val channel: String,
    val durationMs: Long,
    val publishedText: String
)

data class AudioVersion(
    val videoId: String,
    val title: String,
    val channel: String,
    val durationMs: Long = 0L,
    val year: Int? = null,
    val uncensored: Boolean = false
) {
    val thumbnailUrl: String get() = "https://i.ytimg.com/vi/$videoId/mqdefault.jpg"
}

data class AudioVersionUiState(
    val trackId: String = "",
    val official: AudioVersion? = null,
    val versions: List<AudioVersion> = emptyList(),
    val selectedVideoId: String = "",
    val loading: Boolean = false
)

fun audioVersionQuery(title: String, artist: String): String =
    "${artist.substringBefore(',').substringBefore(';')} $title".trim()

fun audioVersionsOf(
    title: String,
    artist: String,
    durationMs: Long,
    uploads: List<AudioVersionUpload>,
    now: Instant = Instant.now()
): List<AudioVersion> {
    val titleWords = MusicIdentityText.title(title).core.words()
    val artistNames = MusicIdentityText.artistNames(artist)
    val artists = artistNames.map { it.words() }.filter { it.isNotEmpty() }
    val ownMarkers = alteredMarkers(title)
    if (titleWords.isEmpty() || artists.isEmpty()) return emptyList()
    return uploads
        .filter { upload ->
            val uploadWords = MusicIdentityText.normalize("${upload.title} ${upload.channel}").words()
            sameLength(durationMs, upload.durationMs) &&
                uploadWords.containsAll(titleWords) &&
                artists.any(uploadWords::containsAll) &&
                sameRecording(ownMarkers, alteredMarkers(withoutArtistCredit(upload.title, artistNames)))
        }
        .distinctBy { it.videoId }
        .map { upload ->
            val ageDays = publishedAgeDays(upload.publishedText)
            ageDays to AudioVersion(
                videoId = upload.videoId,
                title = upload.title,
                channel = upload.channel,
                durationMs = upload.durationMs,
                year = ageDays?.let { now.minus(it, ChronoUnit.DAYS).atZone(ZoneOffset.UTC).year },
                uncensored = isUncensoredTitle(upload.title)
            )
        }
        .sortedWith(
            compareByDescending<Pair<Long?, AudioVersion>> { (_, version) -> version.uncensored }
                .thenByDescending { (ageDays, _) -> ageDays ?: -1L }
        )
        .take(MAX_AUDIO_VERSIONS)
        .map { (_, version) -> version }
}

internal fun publishedAgeDays(englishText: String): Long? {
    val match = ENGLISH_AGE.find(englishText) ?: return null
    val count = match.groupValues[1].toLongOrNull() ?: return null
    return when (match.groupValues[2]) {
        "year" -> count * 365 + 182
        "month" -> count * 30 + 15
        "week" -> count * 7
        "day" -> count
        else -> 0
    }
}

private fun sameLength(expectedMs: Long, actualMs: Long): Boolean =
    expectedMs <= 0L || abs(expectedMs - actualMs) <= AUDIO_VERSION_LENGTH_TOLERANCE_MS

private fun sameRecording(own: Set<String>, upload: Set<String>): Boolean =
    own.containsAll(upload) && CENSORED_PHRASES.containsAll(own - upload)

private fun isUncensoredTitle(title: String): Boolean = UNCENSORED_PHRASES.any(phrasesIn(title)::contains)

private fun alteredMarkers(title: String): Set<String> = ALTERED_PHRASES.filterTo(HashSet(), phrasesIn(title)::contains)

private fun withoutArtistCredit(title: String, artistNames: List<String>): String {
    val parts = title.split(CREDIT_SEPARATOR, limit = 2)
    return if (parts.size == 2 && artistNames.containsAll(MusicIdentityText.artistNames(parts[0]))) parts[1] else title
}

private fun phrasesIn(title: String): String = " ${MusicIdentityText.normalize(title)} "

private fun String.words(): Set<String> = MusicIdentityText.normalize(this).split(' ').filterTo(LinkedHashSet(), String::isNotBlank)

private fun phrases(vararg values: String): List<String> = values.map { " ${MusicIdentityText.normalize(it)} " }.distinct()

private val UNCENSORED_PHRASES = phrases(
    "без цензуры", "без цензури", "без ркн", "uncensored", "senza censura", "sin censura", "sem censura", "non censuré", "unzensiert"
)

private val CENSORED_PHRASES = phrases("clean", "edit", "без мата", "без матов", "без мату", "норматив")

private val ALTERED_PHRASES = CENSORED_PHRASES + phrases(
    "live", "remix", "acoustic", "unplugged", "demo", "extended", "instrumental", "karaoke", "cover", "nightcore", "slowed", "reverb",
    "s l o w e d", "sped up", "speed up", "spedup", "speedup", "bass boost", "bass boosted", "bassboost", "bassboosted", "bassbooster",
    "8d", "type beat", "reaction", "parody", "mashup", "ai cover",
    "ремикс", "кавер", "караоке", "минус", "минусовка", "инструментал", "акустика", "концерт", "лайв",
    "пародия", "разбор", "реакция", "нейросеть", "нейросети", "замедленная", "замедлено", "ускоренная", "ускорено"
)

private const val AUDIO_VERSION_LENGTH_TOLERANCE_MS = 5_000L
private const val MAX_AUDIO_VERSIONS = 12
private val CREDIT_SEPARATOR = Regex("\\s[-–—]\\s")
private val ENGLISH_AGE = Regex("(\\d{1,3}) (year|month|week|day|hour|minute|second)s? ago")
