package com.luc4n3x.levyra.desktop.core.charts

import com.luc4n3x.levyra.desktop.core.catalog.YoutubeMusicArtistPage
import com.luc4n3x.levyra.desktop.core.extractor.ExtractorRuntime
import com.luc4n3x.levyra.desktop.core.extractor.YoutubeMusicBrowse
import com.luc4n3x.levyra.desktop.core.model.Track
import java.text.Normalizer
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

class MusicVideoChart {
    private val music = YoutubeMusicBrowse()

    suspend fun trending(country: String, limit: Int = CHART_SIZE): List<Track> = withContext(Dispatchers.IO) {
        val region = country.trim().uppercase(Locale.ROOT).take(2).ifBlank { FALLBACK_COUNTRY }
        val local = chart(region, limit)
        if (local.isNotEmpty() || region == FALLBACK_COUNTRY) local else chart(FALLBACK_COUNTRY, limit)
    }

    private fun chart(country: String, limit: Int): List<Track> {
        val formData = JSONObject().put("selectedValues", JSONArray().put(country))
        val page = music.browse(TITLE_LANGUAGE, country, "FEmusic_charts", "", formData = formData) ?: return emptyList()
        val playlistId = YoutubeMusicArtistPage.topMusicVideosPlaylistId(page)
        if (playlistId.isBlank()) return emptyList()
        val playlist = music.browse(ExtractorRuntime.localization().languageCode, country, "VL$playlistId", "") ?: return emptyList()
        return YoutubeMusicArtistPage.chartVideos(playlist).take(limit)
    }

    companion object {
        private const val CHART_SIZE = 15
        private const val FALLBACK_COUNTRY = "US"
        private const val TITLE_LANGUAGE = "en"
        private val NON_WORD = Regex("[^\\p{L}\\p{N}]+")
        private val MARKS = Regex("\\p{M}+")

        fun normalize(value: String): String =
            Normalizer.normalize(value.lowercase(Locale.ROOT), Normalizer.Form.NFKD)
                .replace(MARKS, "")
                .replace(NON_WORD, " ")
                .trim()
    }
}
