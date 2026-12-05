package com.luc4n3x.levyra.player.automix

import android.content.Context
import com.luc4n3x.levyra.automix.analysis.AnalysisCache
import com.luc4n3x.levyra.automix.analysis.TrackAnalysis
import java.io.File

object AutoMixAnalysisStore {
    private const val MEMORY_ENTRIES = 8

    @Volatile
    private var cache: AnalysisCache? = null
    private val memory = object : LinkedHashMap<String, TrackAnalysis>(MEMORY_ENTRIES, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, TrackAnalysis>?): Boolean = size > MEMORY_ENTRIES
    }

    private fun cache(context: Context): AnalysisCache = cache ?: synchronized(this) {
        cache ?: AnalysisCache(File(context.applicationContext.filesDir, "automix/analysis")).also { cache = it }
    }

    fun get(context: Context, key: String): TrackAnalysis? {
        synchronized(memory) { memory[key] }?.let { return it }
        return cache(context).get(key)?.also(::remember)
    }

    fun put(context: Context, analysis: TrackAnalysis) {
        cache(context).put(analysis)
        remember(analysis)
    }

    fun clear(context: Context) {
        synchronized(memory) { memory.clear() }
        cache(context).clear()
    }

    fun sizeBytes(context: Context): Long = cache(context).sizeBytes()

    fun count(context: Context): Int = cache(context).count()

    private fun remember(analysis: TrackAnalysis) {
        synchronized(memory) { memory[analysis.trackKey] = analysis }
    }
}
