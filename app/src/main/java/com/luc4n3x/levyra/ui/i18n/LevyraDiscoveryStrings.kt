package com.luc4n3x.levyra.ui.i18n

internal class DiscoveryCopy(private val values: List<String>) {

    init { require(values.size == DISCOVERY_COPY_SIZE && values.all(String::isNotBlank)) }
    val title get() = values[0]
    val lead get() = values[1]
    val start get() = values[2]
    val save get() = values[3]
    val skip get() = values[4]
    val undo get() = values[5]
    val playPreview get() = values[6]
    val pausePreview get() = values[7]
    val playFull get() = values[8]
    val weeklyPlaylist get() = values[9]
    val savedMessage get() = values[10]
    val savedThisWeek get() = values[11]
    val reasonNewRelease get() = values[12]
    val reasonFollowedArtist get() = values[13]
    fun reasonBecause(track: String): String = values[14].replace("{track}", track)
    val reasonSimilarArtist get() = values[15]
    val reasonTrending get() = values[16]
    val reasonEditorial get() = values[17]
    val loading get() = values[18]
    val error get() = values[19]
    val retry get() = values[20]
    val empty get() = values[21]
    val previewUnavailable get() = values[22]
    val swipeHint get() = values[23]
    val openSaved get() = values[24]
    fun cardDescription(title: String, artist: String): String = values[25].replace("{title}", title).replace("{artist}", artist)
    val saveFailed get() = values[26]
    val close get() = values[27]
    val refresh get() = values[28]
    val previewLoading get() = values[29]
    val dailyTitle get() = values[30]
    fun reasonSimilarTo(track: String, artist: String): String = values[31].replace("{track}", track).replace("{artist}", artist)
    fun reasonForFansOf(artist: String): String = values[32].replace("{artist}", artist)
}

internal const val DISCOVERY_COPY_SIZE = 33

internal fun discoveryCopy(code: String): DiscoveryCopy =
    LevyraL10n.app(code).memo("discovery") { p ->
        DiscoveryCopy(
            values = p.list("discovery_values")
        )
    }

internal fun discoveryCopyLanguages(): Set<String> = LevyraL10n.appLocales()
