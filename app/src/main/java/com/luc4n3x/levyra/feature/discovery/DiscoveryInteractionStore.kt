package com.luc4n3x.levyra.feature.discovery

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

internal class DiscoveryInteractionStore(private val preferences: SharedPreferences) {
    constructor(context: Context) : this(context.applicationContext.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE))

    private val mutex = Mutex()

    suspend fun load(): DiscoveryInteractions = withContext(Dispatchers.IO) {
        DiscoveryInteractionCodec.decode(preferences.getString(KEY_INTERACTIONS, null))
    }

    suspend fun record(card: DiscoveryCard, decision: DiscoveryDecision, nowMs: Long = System.currentTimeMillis()): DiscoveryInteractions =
        update { it.recorded(card, decision, nowMs) }

    suspend fun revert(step: DiscoveryStep): DiscoveryInteractions = update { it.reverted(step) }

    private suspend fun update(transform: (DiscoveryInteractions) -> DiscoveryInteractions): DiscoveryInteractions = withContext(Dispatchers.IO) {
        mutex.withLock {
            val next = transform(DiscoveryInteractionCodec.decode(preferences.getString(KEY_INTERACTIONS, null)))
            preferences.edit().putString(KEY_INTERACTIONS, DiscoveryInteractionCodec.encode(next)).apply()
            next
        }
    }

    private companion object {
        const val PREFERENCES = "levyra_discovery"
        const val KEY_INTERACTIONS = "interactions"
    }
}
