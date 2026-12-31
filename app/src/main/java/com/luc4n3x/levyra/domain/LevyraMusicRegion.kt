package com.luc4n3x.levyra.domain

object LevyraMusicRegion {
    const val AUTO = ""

    @Volatile
    var selectedId: String = AUTO
        private set

    @Volatile
    var revision: Int = 0
        private set

    @Synchronized
    fun apply(regionId: String?) {
        val normalized = normalize(regionId)
        if (normalized == selectedId) return
        selectedId = normalized
        revision++
    }

    suspend fun <T : Any> loadWhile(isCurrent: () -> Boolean, load: suspend () -> T): T? {
        while (isCurrent()) {
            val started = revision
            val loaded = load()
            if (started == revision) return loaded
        }
        return null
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
