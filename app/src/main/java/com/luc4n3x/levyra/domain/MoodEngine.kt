package com.luc4n3x.levyra.domain

import com.luc4n3x.levyra.ui.i18n.LevyraL10n

class MoodEngine {
    val moods: List<Mood> by lazy(LazyThreadSafetyMode.PUBLICATION) { moodsForLanguage("it") }
    val tastes: List<Taste> by lazy(LazyThreadSafetyMode.PUBLICATION) { tastesForLanguage("it") }
    val defaultHomeQueries: List<String> = LevyraContentLocales.forLanguage("it").homeQueries

    fun moodsForLanguage(languageCode: String): List<Mood> {
        val texts = moodTexts(languageCode)
        return listOf(
            Mood(
                id = "hits",
                title = texts.getValue("hits").first,
                subtitle = texts.getValue("hits").second,
                icon = "🔥",
                energyTarget = 78,
                tags = setOf("hit", "pop", "new"),
                accentStart = 0xFFFF512F.toInt(),
                accentEnd = 0xFFDD2476.toInt()
            ),
            Mood(
                id = "gym",
                title = texts.getValue("gym").first,
                subtitle = texts.getValue("gym").second,
                icon = "🏋️",
                energyTarget = 92,
                tags = setOf("gym", "bass", "rap", "energy", "trap"),
                accentStart = 0xFF1B5CFF.toInt(),
                accentEnd = 0xFF00E5FF.toInt()
            ),
            Mood(
                id = "chill",
                title = texts.getValue("chill").first,
                subtitle = texts.getValue("chill").second,
                icon = "😌",
                energyTarget = 42,
                tags = setOf("chill", "rnb", "ambient", "night"),
                accentStart = 0xFF11998E.toInt(),
                accentEnd = 0xFF38EF7D.toInt()
            ),
            Mood(
                id = "focus",
                title = texts.getValue("focus").first,
                subtitle = texts.getValue("focus").second,
                icon = "🎧",
                energyTarget = 48,
                tags = setOf("focus", "electronic", "deep", "ambient"),
                accentStart = 0xFF6A11CB.toInt(),
                accentEnd = 0xFF2575FC.toInt()
            ),
            Mood(
                id = "italia",
                title = musicRegionLabel(languageCode) ?: texts.getValue("local").first,
                subtitle = if (musicRegionLabel(languageCode) == null) texts.getValue("local").second else texts.getValue("hits").second,
                icon = localIcon(languageCode),
                energyTarget = 70,
                tags = setOf("local", "pop", "hit"),
                accentStart = 0xFF00D4A6.toInt(),
                accentEnd = 0xFFFF3B5C.toInt()
            ),
            Mood(
                id = "party",
                title = texts.getValue("party").first,
                subtitle = texts.getValue("party").second,
                icon = "🎉",
                energyTarget = 95,
                tags = setOf("party", "dance", "hit", "energy"),
                accentStart = 0xFFFFB000.toInt(),
                accentEnd = 0xFFFF4FD8.toInt()
            ),
            Mood(
                id = "drive",
                title = texts.getValue("drive").first,
                subtitle = texts.getValue("drive").second,
                icon = "🚗",
                energyTarget = 64,
                tags = setOf("night", "chill", "pop", "rap"),
                accentStart = 0xFF8E2DE2.toInt(),
                accentEnd = 0xFF4A00E0.toInt()
            ),
            Mood(
                id = "sad",
                title = texts.getValue("sad").first,
                subtitle = texts.getValue("sad").second,
                icon = "💔",
                energyTarget = 34,
                tags = setOf("sad", "rnb", "chill"),
                accentStart = 0xFF355C7D.toInt(),
                accentEnd = 0xFFC06C84.toInt()
            )
        )
    }

    fun tastesForLanguage(languageCode: String): List<Taste> {
        val locale = LevyraContentLocales.forLanguage(languageCode)
        val labels = tasteLabels(languageCode)
        return listOf(
            Taste("hits", labels.getValue("hits"), "🔥", locale.queryForTaste("hits")),
            Taste("rap", labels.getValue("rap"), "🎤", locale.queryForTaste("rap")),
            Taste("italiana", musicRegionLabel(languageCode) ?: labels.getValue("local"), localIcon(languageCode), locale.queryForTaste("italiana")),
            Taste("pop", labels.getValue("pop"), "✨", locale.queryForTaste("pop")),
            Taste("gym", labels.getValue("gym"), "🏋️", locale.queryForTaste("gym")),
            Taste("chill", labels.getValue("chill"), "😌", locale.queryForTaste("chill")),
            Taste("focus", labels.getValue("focus"), "🎧", locale.queryForTaste("focus")),
            Taste("sad", labels.getValue("sad"), "💔", locale.queryForTaste("sad")),
            Taste("party", labels.getValue("party"), "🎉", locale.queryForTaste("party")),
            Taste("rock", labels.getValue("rock"), "🎸", locale.queryForTaste("rock")),
            Taste("electro", labels.getValue("electro"), "🎛️", locale.queryForTaste("electro")),
            Taste("rnb", labels.getValue("rnb"), "🕺", locale.queryForTaste("rnb"))
        )
    }

    fun defaultHomeQueries(languageCode: String): List<String> = LevyraContentLocales.forLanguage(languageCode).homeQueries

    fun queriesForTastes(ids: Set<String>, languageCode: String): List<String> {
        val locale = LevyraContentLocales.forLanguage(languageCode)
        val selected = (OnboardingArtists.selectedNames(ids) + ids.mapNotNull { id -> locale.tasteQueries[id] }).distinct()
        return if (selected.isEmpty()) locale.homeQueries else selected
    }

    fun buildQueue(mood: Mood?, tracks: List<Track>): List<Track> {
        return tracks.sortedWith(
            compareByDescending<Track> { it.smartWeightFor(mood) }
                .thenByDescending { it.replayScore }
                .thenBy { it.title.lowercase() }
        )
    }

    fun tagQueryFor(mood: Mood, languageCode: String): String = LevyraContentLocales.forLanguage(languageCode).queryForMood(mood.id).ifBlank { mood.title }

    private fun musicRegionLabel(languageCode: String): String? {
        val locale = LevyraContentLocales.forLanguage(languageCode)
        return ChartsCatalog.supportedRegion(locale.chartRegionId)
            ?.takeIf { locale.contentLanguageCode != locale.languageCode }
            ?.label
    }

    private fun localIcon(languageCode: String): String {
        return when (LevyraContentLocales.contentLanguage(languageCode)) {
            "it" -> "🇮🇹"
            "es" -> "🇪🇸"
            "fr" -> "🇫🇷"
            "de" -> "🇩🇪"
            "pt" -> "🇵🇹"
            "pt-BR" -> "🇧🇷"
            "nl" -> "🇳🇱"
            "pl" -> "🇵🇱"
            "ro" -> "🇷🇴"
            "el" -> "🇬🇷"
            "sv" -> "🇸🇪"
            "da" -> "🇩🇰"
            "cs" -> "🇨🇿"
            "uk" -> "🇺🇦"
            "ru" -> "🇷🇺"
            "tr" -> "🇹🇷"
            "ar" -> "🇸🇦"
            "zh" -> "🇨🇳"
            "ja" -> "🇯🇵"
            "ko" -> "🇰🇷"
            "hi", "ta", "te", "mr", "gu" -> "🇮🇳"
            "ur" -> "🇵🇰"
            "id" -> "🇮🇩"
            "vi" -> "🇻🇳"
            "th" -> "🇹🇭"
            "fil" -> "🇵🇭"
            "he" -> "🇮🇱"
            else -> "🇬🇧"
        }
    }

    private fun moodTexts(languageCode: String): Map<String, Pair<String, String>> {
        val pack = LevyraL10n.app(languageCode)
        return mapOf(
            "hits" to (pack["mood_hits_title"] to pack["mood_hits_subtitle"]),
            "gym" to (pack["mood_gym_title"] to pack["mood_gym_subtitle"]),
            "chill" to (pack["mood_chill_title"] to pack["mood_chill_subtitle"]),
            "focus" to (pack["mood_focus_title"] to pack["mood_focus_subtitle"]),
            "local" to (pack["mood_local_title"] to pack["mood_local_subtitle"]),
            "party" to (pack["mood_party_title"] to pack["mood_party_subtitle"]),
            "drive" to (pack["mood_drive_title"] to pack["mood_drive_subtitle"]),
            "sad" to (pack["mood_sad_title"] to pack["mood_sad_subtitle"])
        )
    }

    private fun tasteLabels(languageCode: String): Map<String, String> {
        val pack = LevyraL10n.app(languageCode)
        return mapOf(
            "hits" to pack["taste_hits"],
            "rap" to pack["taste_rap"],
            "local" to pack["taste_local"],
            "pop" to pack["taste_pop"],
            "gym" to pack["taste_gym"],
            "chill" to pack["taste_chill"],
            "focus" to pack["taste_focus"],
            "sad" to pack["taste_sad"],
            "party" to pack["taste_party"],
            "rock" to pack["taste_rock"],
            "electro" to pack["taste_electro"],
            "rnb" to pack["taste_rnb"]
        )
    }
}
