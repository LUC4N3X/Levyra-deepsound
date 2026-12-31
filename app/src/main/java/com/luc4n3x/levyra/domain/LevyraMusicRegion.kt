package com.luc4n3x.levyra.domain

object LevyraMusicRegion {
    const val AUTO = ""

    private class Selection(val id: String, val revision: Int)

    @Volatile
    private var selection = Selection(AUTO, 0)

    val selectedId: String get() = selection.id
    val revision: Int get() = selection.revision

    @Synchronized
    fun apply(regionId: String?) {
        val normalized = normalize(regionId)
        if (normalized == selectedId) return
        selection = Selection(normalized, revision + 1)
    }

    suspend fun <T : Any> loadWhile(isCurrent: () -> Boolean, load: suspend () -> T): T? {
        while (true) {
            val started = revision
            if (!isCurrent()) return null
            val loaded = load()
            if (started == revision) return loaded
        }
    }

    fun normalize(regionId: String?): String =
        ChartsCatalog.supportedRegion(regionId.orEmpty())?.id ?: AUTO

    fun cacheScope(languageCode: String, regionId: String = selectedId): String {
        val language = LevyraLanguageCatalog.normalize(languageCode)
        val region = normalize(regionId)
        return if (region == AUTO || LevyraContentLocales.catalogLocale(language).chartRegionId == region) {
            language
        } else {
            "${language}_$region"
        }
    }
}
