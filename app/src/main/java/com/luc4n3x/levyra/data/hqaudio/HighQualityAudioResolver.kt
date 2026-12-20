package com.luc4n3x.levyra.data.hqaudio

import kotlinx.coroutines.launch
import com.luc4n3x.levyra.data.runCatchingPreservingCancellation
import com.luc4n3x.levyra.domain.HighQualityAudioMode
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.selects.select
import kotlin.coroutines.AbstractCoroutineContextElement
import kotlin.coroutines.CoroutineContext
import com.luc4n3x.levyra.data.hqaudio.lossless.ArcodAudioProvider
import com.luc4n3x.levyra.data.hqaudio.lossless.KuwoAudioProvider
import com.luc4n3x.levyra.data.hqaudio.lossless.jumo.JumoAudioProvider
import com.luc4n3x.levyra.data.hqaudio.tidal.TidalAudioProvider
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.TimeSource

class HighQualityBackgroundLookup : AbstractCoroutineContextElement(Key) {
    companion object Key : CoroutineContext.Key<HighQualityBackgroundLookup>
}

enum class HighQualityFallbackReason {
    DISABLED,
    QUARANTINED,
    BUSY,
    NO_MATCH,
    AMBIGUOUS,
    PROVIDER_UNAVAILABLE,
    STREAM_UNAVAILABLE,
    TIMEOUT,
    NOT_READY,
    QUALITY_NOT_HIGHER
}

sealed interface HighQualityResolution {
    data class Selected(
        val stream: ResolvedHighQualityStream,
        val evaluation: AlternativeMatchEvaluation
    ) : HighQualityResolution

    data class Fallback(
        val reason: HighQualityFallbackReason,
        val detail: String = ""
    ) : HighQualityResolution
}

internal fun HighQualityResolution.selectedFromAnotherProvider(providerId: String): Boolean =
    this is HighQualityResolution.Selected && stream.providerId != providerId

class HighQualityAudioResolver(
    private val providers: List<HighQualityAudioProvider>,
    private val mappingStore: HighQualityMappingStore,
    private val scope: CoroutineScope,
    matcher: AlternativeTrackMatcher = AlternativeTrackMatcher(),
    private val clock: () -> Long = System::currentTimeMillis,
    private val lookupBudgetMs: Long = LOOKUP_BUDGET_MS,
    private val losslessLaneBudgetMs: Long = LOSSLESS_LANE_BUDGET_MS,
    private val arcodMinimumTimeoutBudgetMs: Long = 0L,
    private val isrcEnricher: IsrcEnricher? = null,
    private val enrichBeforeDownload: Boolean = false
) {
    constructor(
        provider: HighQualityAudioProvider,
        mappingStore: HighQualityMappingStore,
        scope: CoroutineScope,
        matcher: AlternativeTrackMatcher = AlternativeTrackMatcher(),
        clock: () -> Long = System::currentTimeMillis,
        lookupBudgetMs: Long = LOOKUP_BUDGET_MS
    ) : this(listOf(provider), mappingStore, scope, matcher, clock, lookupBudgetMs)

    init {
        require(providers.isNotEmpty()) { "At least one provider is required" }
    }

    private val lanes = providers.map { provider ->
        HighQualityProviderLane(provider, mappingStore, matcher, clock) { providerTrackId ->
            isQuarantined(quarantinedProviderTracks, trackKey(provider.id, providerTrackId))
        }
    }
    private val offlineLanes = providers.map { provider ->
        HighQualityProviderLane(provider, mappingStore, matcher, clock, { it.offlineAllowed }) { providerTrackId ->
            isQuarantined(quarantinedProviderTracks, trackKey(provider.id, providerTrackId))
        }
    }
    private val warmingIsrc = AtomicBoolean(false)
    private val streams = ConcurrentHashMap<String, HighQualityResolution.Selected>()
    private val losslessRetryAfter = ConcurrentHashMap<String, Long>()
    private val quarantinedIdentities = ConcurrentHashMap<String, Long>()
    private val quarantinedProviderTracks = ConcurrentHashMap<String, Long>()
    private val unmatchedIdentities = ConcurrentHashMap<String, Long>()
    private val unmatchedRescueIdentities = ConcurrentHashMap<String, Long>()
    private val inFlight = ConcurrentHashMap<String, Deferred<HighQualityResolution>>()
    private val inFlightLock = Any()
    private val backgroundLookups = ConcurrentHashMap.newKeySet<String>()
    private val queuedBackground = ConcurrentHashMap.newKeySet<String>()
    private val playbackDeadlines = HashMap<String, PlaybackDeadline>()
    private val backgroundGate = Semaphore(MAX_BACKGROUND_LOOKUPS)
    private val backgroundStarts = ArrayDeque<Long>()

    @Volatile
    var qobuzEnabled: Boolean = true
        set(value) {
            synchronized(inFlightLock) {
                if (field == value) return
                field = value
                inFlight.values.forEach { it.cancel() }
                inFlight.clear()
                backgroundLookups.clear()
                queuedBackground.clear()
                playbackDeadlines.clear()
                streams.entries.removeIf { it.value.stream.providerId == RetiredAudioProviders.QOBUZ_ID }
                if (value) {
                    unmatchedIdentities.clear()
                    unmatchedRescueIdentities.clear()
                }
            }
        }

    @Volatile
    var mode: HighQualityAudioMode = HighQualityAudioMode.OFF
        set(value) {
            synchronized(inFlightLock) {
                val losslessChanged = field.lossless != value.lossless
                field = value
                if (!value.enabled || losslessChanged) {
                    streams.clear()
                    losslessRetryAfter.clear()
                    inFlight.values.forEach { it.cancel() }
                    inFlight.clear()
                    backgroundLookups.clear()
                    queuedBackground.clear()
                    playbackDeadlines.clear()
                }
                if (losslessChanged) unmatchedIdentities.clear()
            }
            if (value.lossless) prewarmLosslessProviders()
        }

    @Volatile private var prewarmedAtMs = 0L

    private fun prewarmLosslessProviders() {
        val now = clock()
        if (now - prewarmedAtMs < PREWARM_INTERVAL_MS) return
        prewarmedAtMs = now
        providers.filter { it.lossless }.forEach { provider ->
            scope.launch { runCatchingPreservingCancellation { provider.prewarm() } }
        }
    }

    fun providerName(providerId: String): String =
        providers.firstOrNull { it.id == providerId }?.displayName ?: providers.first().displayName

    fun providerHealth(): List<ProviderBackendHealth> = providers.flatMap { it.health() }

    fun cachedSelection(identityKey: String): HighQualityResolution.Selected? {
        if (!mode.enabled || isQuarantined(quarantinedIdentities, identityKey)) return null
        val cached = streams[identityKey] ?: return null
        val usable = cached.stream.isFresh(clock(), STREAM_REFRESH_MARGIN_MS) &&
            (mode.lossless || !cached.stream.tier.lossless) &&
            !isQuarantined(quarantinedProviderTracks, trackKey(cached.stream.providerId, cached.stream.providerTrackId))
        if (!usable) {
            if (streams.remove(identityKey, cached)) losslessRetryAfter.remove(identityKey)
            return null
        }
        return cached
    }

    /** True while a provider stream could still be found for this identity and none is cached yet. */
    fun upgradePending(identityKey: String): Boolean {
        if (!mode.enabled) return false
        if (isQuarantined(quarantinedIdentities, identityKey)) return false
        if (isQuarantined(unmatchedIdentities, identityKey)) return false
        if (cachedSelection(identityKey) != null) return false
        return synchronized(inFlightLock) {
            inFlight.containsKey(identityKey) || inFlight.size - backgroundLookups.size < MAX_IN_FLIGHT_LOOKUPS
        }
    }

    fun begin(
        identityKey: String,
        query: AlternativeTrackQuery,
        background: Boolean = false,
        playbackWaitMs: Long? = null
    ): Deferred<HighQualityResolution> {
        if (!mode.enabled) return completed(HighQualityFallbackReason.DISABLED)
        if (isQuarantined(quarantinedIdentities, identityKey)) return completed(HighQualityFallbackReason.QUARANTINED)
        if (isQuarantined(unmatchedIdentities, identityKey)) return completed(HighQualityFallbackReason.NO_MATCH)
        cachedSelection(identityKey)?.let { cached ->
            retryLosslessInBackground(identityKey, query, cached)
            return CompletableDeferred(cached)
        }
        val queued = background && mode.lossless
        val lookup = synchronized(inFlightLock) {
            val busy = if (queued) {
                inFlight.size >= MAX_IN_FLIGHT_LOOKUPS
            } else {
                inFlight.size - backgroundLookups.size >= MAX_IN_FLIGHT_LOOKUPS
            }
            val foregroundDeadline = playbackWaitMs?.takeUnless { queued }?.let { TimeSource.Monotonic.markNow() + it.milliseconds }
            reuseLookupOrPromotePrefetch(identityKey, !queued && !busy, foregroundDeadline)?.let { return it }
            if (busy) return completed(HighQualityFallbackReason.BUSY)
            if (queued && !admitBackgroundLookup()) return completed(HighQualityFallbackReason.BUSY)
            val deadline = PlaybackDeadline(foregroundDeadline)
            val created = if (queued) {
                backgroundLookups += identityKey
                queuedBackground += identityKey
                scope.async(start = CoroutineStart.LAZY) {
                    backgroundGate.withPermit {
                        queuedBackground.remove(identityKey)
                        lookup(identityKey, query, deadline)
                    }
                }
            } else {
                scope.async(start = CoroutineStart.LAZY) { lookup(identityKey, query, deadline) }
            }
            playbackDeadlines[identityKey] = deadline
            created.also { inFlight[identityKey] = it }
        }
        lookup.invokeOnCompletion {
            synchronized(inFlightLock) { releaseLookup(identityKey, lookup) }
        }
        lookup.start()
        return lookup
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    private fun Deferred<HighQualityResolution>.selectedFromAnotherProvider(providerId: String): Boolean =
        !isCancelled && getCompletionExceptionOrNull() == null && getCompleted().selectedFromAnotherProvider(providerId)

    private fun releaseLookup(identityKey: String, lookup: Deferred<HighQualityResolution>) {
        if (!inFlight.remove(identityKey, lookup)) return
        playbackDeadlines.remove(identityKey)
        backgroundLookups.remove(identityKey)
        queuedBackground.remove(identityKey)
    }

    private fun reuseLookupOrPromotePrefetch(
        identityKey: String,
        canPromote: Boolean,
        playbackDeadline: TimeSource.Monotonic.ValueTimeMark?
    ): Deferred<HighQualityResolution>? {
        val existing = inFlight[identityKey] ?: return null
        if (!canPromote || !queuedBackground.remove(identityKey)) {
            if (playbackDeadline != null) playbackDeadlines[identityKey]?.tighten(playbackDeadline)
            return existing
        }

        existing.cancel()
        releaseLookup(identityKey, existing)
        return null
    }

    private class PlaybackDeadline(initial: TimeSource.Monotonic.ValueTimeMark?) {
        private val mark = MutableStateFlow(initial)

        fun tighten(candidate: TimeSource.Monotonic.ValueTimeMark) {
            mark.update { current -> if (current == null || candidate < current) candidate else current }
        }

        fun expired(marginMs: Long): Boolean = mark.value?.let { remainingMs(it, marginMs) <= 0L } ?: false

        suspend fun awaitExpiry(marginMs: Long) {
            while (true) {
                val current = mark.value ?: mark.filterNotNull().first()
                val remaining = remainingMs(current, marginMs)
                if (remaining <= 0L) return
                withTimeoutOrNull(remaining) { mark.first { it != current } } ?: return
            }
        }

        private fun remainingMs(deadline: TimeSource.Monotonic.ValueTimeMark, marginMs: Long): Long =
            (-deadline.elapsedNow()).inWholeMilliseconds - marginMs
    }

    suspend fun await(pending: Deferred<HighQualityResolution>, timeoutMs: Long): HighQualityResolution = try {
        when {
            pending.isCompleted -> pending.await()
            timeoutMs <= 0L -> HighQualityResolution.Fallback(HighQualityFallbackReason.NOT_READY)
            else -> withTimeoutOrNull(timeoutMs) { pending.await() }
                ?: HighQualityResolution.Fallback(HighQualityFallbackReason.NOT_READY, "waited ${timeoutMs}ms")
        }
    } catch (error: CancellationException) {
        currentCoroutineContext().ensureActive()
        HighQualityResolution.Fallback(HighQualityFallbackReason.TIMEOUT, "lookup cancelled")
    }

    suspend fun resolveLossy(identityKey: String, query: AlternativeTrackQuery): HighQualityResolution {
        if (!mode.enabled) return HighQualityResolution.Fallback(HighQualityFallbackReason.DISABLED)
        if (isQuarantined(quarantinedIdentities, identityKey)) return HighQualityResolution.Fallback(HighQualityFallbackReason.QUARANTINED)
        cachedSelection(identityKey)?.takeIf { !it.stream.tier.lossless && it.stream.offlineAllowed }?.let { return it }
        val lossy = offlineLanes.filter { !it.provider.lossless }
        if (lossy.isEmpty()) return HighQualityResolution.Fallback(HighQualityFallbackReason.DISABLED)
        return withTimeoutOrNull(lookupBudgetMs) { resolveByPriority(identityKey, enrich(query, wait = true), lossy) }
            ?: HighQualityResolution.Fallback(HighQualityFallbackReason.TIMEOUT, "lossy lookup budget")
    }

    suspend fun resolveRescue(identityKey: String, query: AlternativeTrackQuery): HighQualityResolution {
        if (isQuarantined(quarantinedIdentities, identityKey)) return HighQualityResolution.Fallback(HighQualityFallbackReason.QUARANTINED)
        if (isQuarantined(unmatchedRescueIdentities, identityKey)) return HighQualityResolution.Fallback(HighQualityFallbackReason.NO_MATCH)
        val active = lanes.filter { qobuzEnabled || it.provider.id != RetiredAudioProviders.QOBUZ_ID }
        if (active.isEmpty()) return HighQualityResolution.Fallback(HighQualityFallbackReason.DISABLED)
        val resolution = withTimeoutOrNull(lookupBudgetMs) { resolveByPriority(identityKey, query, active) }
            ?: HighQualityResolution.Fallback(HighQualityFallbackReason.TIMEOUT, "rescue lookup budget")
        if (resolution is HighQualityResolution.Fallback && resolution.reason in DEFINITIVE_MISSES) {
            quarantine(unmatchedRescueIdentities, identityKey, clock() + UNMATCHED_MEMORY_MS)
        }
        return resolution
    }

    fun reportPlaybackFailure(
        identityKey: String,
        providerTrackId: String,
        reason: String,
        providerId: String = providers.first().id
    ) {
        val until = clock() + FAILURE_QUARANTINE_MS
        streams.remove(identityKey)
        losslessRetryAfter.remove(identityKey)
        val failedLossless = providers.firstOrNull { it.id == providerId }?.lossless == true
        if (!failedLossless || providerTrackId.isBlank()) quarantine(quarantinedIdentities, identityKey, until)
        if (providerTrackId.isNotBlank()) quarantine(quarantinedProviderTracks, trackKey(providerId, providerTrackId), until)
        mappingStore.remove(identityKey, providerId)
        synchronized(inFlightLock) {
            inFlight[identityKey]?.takeIf { it.isCompleted && !it.selectedFromAnotherProvider(providerId) }
                ?.let { releaseLookup(identityKey, it) }
        }
        HighQualityAudioDiagnostics.fallback(HighQualityFallbackReason.QUARANTINED, "playback failure: ${reason.take(80)}", providerTrackId)
    }

    private suspend fun enrich(query: AlternativeTrackQuery, wait: Boolean): AlternativeTrackQuery {
        val enricher = isrcEnricher ?: return query
        if (query.isrc.isNotBlank()) return query
        val isrc = if (wait) withTimeoutOrNull(lookupBudgetMs / 3) { enricher.isrcFor(query) }.orEmpty() else enricher.cachedIsrcFor(query)
        if (!wait && isrc.isBlank() && query.durationMs > 0L && warmingIsrc.compareAndSet(false, true)) {
            scope.launch { enricher.isrcFor(query) }.invokeOnCompletion { warmingIsrc.set(false) }
        }
        if (isrc.isBlank()) return query
        return query.copy(
            isrc = isrc,
            isrcInferred = true,
            alternateReading = query.alternateReading?.copy(isrc = isrc, isrcInferred = true)
        )
    }

    private suspend fun lookup(
        identityKey: String,
        query: AlternativeTrackQuery,
        playbackDeadline: PlaybackDeadline? = null
    ): HighQualityResolution {
        val active = lanes.filter { (mode.lossless || !it.provider.lossless) &&
            (qobuzEnabled || it.provider.id != RetiredAudioProviders.QOBUZ_ID) }
        if (active.isEmpty()) return HighQualityResolution.Fallback(HighQualityFallbackReason.DISABLED)
        val resolution = withTimeoutOrNull(lookupBudgetMs) {
            val enriched = enrich(query, wait = enrichBeforeDownload)
            resolveByPriority(identityKey, enriched, active, playbackDeadline)
        }
            ?: HighQualityResolution.Fallback(HighQualityFallbackReason.TIMEOUT, "lookup budget")
        val lookupContext = currentCoroutineContext()
        synchronized(inFlightLock) {
            lookupContext.ensureActive()
            if (resolution is HighQualityResolution.Selected && mode.enabled) rememberStream(identityKey, resolution)
            if (resolution is HighQualityResolution.Fallback && resolution.reason in DEFINITIVE_MISSES) {
                quarantine(unmatchedIdentities, identityKey, clock() + UNMATCHED_MEMORY_MS)
            }
        }
        return resolution
    }

    private suspend fun resolveByPriority(
        identityKey: String,
        query: AlternativeTrackQuery,
        active: List<HighQualityProviderLane>,
        playbackDeadline: PlaybackDeadline? = null
    ): HighQualityResolution {
        val qobuz = active.firstOrNull { it.provider.id == RetiredAudioProviders.QOBUZ_ID && it.provider.lossless }
        if (qobuz != null) return resolveWithQobuz(identityKey, query, qobuz, active.filter { it !== qobuz }, playbackDeadline)
        val arcod = active.firstOrNull { it.provider.id == ArcodAudioProvider.ARCOD_PROVIDER_ID && it.provider.lossless }
        if (arcod != null) {
            val primary = active.filter { it.provider.lossless && it.provider.id in PRIMARY_LOSSLESS_PROVIDERS }
            if (primary.isNotEmpty()) {
                val others = active.filterNot { it === arcod || it in primary }
                return resolveWithArcodFallback(identityKey, query, primary, arcod, others, playbackDeadline)
            }
        }
        val preferred = active.firstOrNull { it.provider.id == "tidal" && it.provider.lossless }
        return if (preferred != null) resolvePreferred(identityKey, query, preferred, active.filter { it !== preferred })
            else resolveRacingProviders(identityKey, query, active)
    }

    private suspend fun resolveWithArcodFallback(
        identityKey: String,
        query: AlternativeTrackQuery,
        primary: List<HighQualityProviderLane>,
        arcod: HighQualityProviderLane,
        others: List<HighQualityProviderLane>,
        playbackDeadline: PlaybackDeadline?
    ): HighQualityResolution = coroutineScope {
        val started = TimeSource.Monotonic.markNow()
        val alternative = if (others.isEmpty()) null else async { resolveByPriority(identityKey, query, others) }
        try {
            val preferred = resolveByPriority(identityKey, query, primary)
            if (preferred is HighQualityResolution.Selected && preferred.stream.tier.lossless) return@coroutineScope preferred

            val lookupRemaining = lookupBudgetMs - started.elapsedNow().inWholeMilliseconds
            val fallbackBudget = minOf(losslessLaneBudgetMs, lookupRemaining - ARCOD_RETURN_MARGIN_MS)
            val backup = if (fallbackBudget > 0L && !(playbackDeadline?.expired(ARCOD_RETURN_MARGIN_MS) ?: false)) {
                val reportTimeout = fallbackBudget >= arcodMinimumTimeoutBudgetMs
                val attempt = async { resolveLane(arcod, identityKey, query, fallbackBudget, reportTimeout = reportTimeout) }
                if (playbackDeadline == null) attempt.await() else raceDeadline(attempt, playbackDeadline)
            } else HighQualityResolution.Fallback(HighQualityFallbackReason.TIMEOUT, "Arcod fallback budget")
            if (backup is HighQualityResolution.Selected) return@coroutineScope backup
            val other = alternative?.await()
            if (other is HighQualityResolution.Selected) return@coroutineScope other

            val failures = listOfNotNull(preferred as? HighQualityResolution.Fallback, backup as? HighQualityResolution.Fallback,
                other as? HighQualityResolution.Fallback)
            failures.firstOrNull { it.reason !in DEFINITIVE_MISSES } ?: backup
        } finally {
            alternative?.cancel()
        }
    }

    private suspend fun raceDeadline(
        attempt: Deferred<HighQualityResolution>,
        deadline: PlaybackDeadline
    ): HighQualityResolution = coroutineScope {
        val expiry = async { deadline.awaitExpiry(ARCOD_RETURN_MARGIN_MS) }
        try {
            select {
                attempt.onAwait { it }
                expiry.onAwait {
                    attempt.cancel()
                    HighQualityResolution.Fallback(HighQualityFallbackReason.TIMEOUT, "Arcod playback deadline")
                }
            }
        } finally {
            expiry.cancel()
        }
    }

    private suspend fun resolveWithQobuz(
        identityKey: String,
        query: AlternativeTrackQuery,
        qobuz: HighQualityProviderLane,
        original: List<HighQualityProviderLane>,
        playbackDeadline: PlaybackDeadline?
    ): HighQualityResolution = coroutineScope {
        val optional = async {
            val result = withTimeoutOrNull(RetiredAudioProviders.QOBUZ_LOOKUP_BUDGET_MS) { qobuz.resolve(identityKey, query) }
                ?: run {
                    qobuz.provider.reportLookupTimeout()
                    HighQualityResolution.Fallback(HighQualityFallbackReason.TIMEOUT, "qobuz lane budget")
                }
            if (result is HighQualityResolution.Fallback) {
                HighQualityAudioDiagnostics.fallback(result.reason, "qobuz: ${result.detail}", query.title)
            }
            result
        }
        if (original.isEmpty()) return@coroutineScope optional.await()
        val fallback = async { resolveByPriority(identityKey, query, original, playbackDeadline) }
        fun HighQualityResolution.verifiedQobuz() = this is HighQualityResolution.Selected && stream.tier.lossless
        fun combine(optionalResult: HighQualityResolution, existing: HighQualityResolution): HighQualityResolution = when {
            optionalResult.verifiedQobuz() -> optionalResult
            existing is HighQualityResolution.Fallback && existing.reason in DEFINITIVE_MISSES &&
                optionalResult is HighQualityResolution.Fallback && optionalResult.reason !in DEFINITIVE_MISSES -> optionalResult
            else -> existing
        }
        try {
            select {
                optional.onAwait { if (it.verifiedQobuz()) it else combine(it, fallback.await()) }
                fallback.onAwait { existing ->
                    if (optional.isCompleted || existing !is HighQualityResolution.Selected) {
                        combine(optional.await(), existing)
                    } else existing
                }
            }
        } finally {
            optional.cancel()
            fallback.cancel()
        }
    }

    private suspend fun resolvePreferred(
        identityKey: String,
        query: AlternativeTrackQuery,
        preferred: HighQualityProviderLane,
        others: List<HighQualityProviderLane>
    ): HighQualityResolution = coroutineScope {
        val fallback = if (others.isNotEmpty()) async { resolveByPriority(identityKey, query, others) } else null
        try {
            val primary = resolveLane(preferred, identityKey, query)
            if (primary is HighQualityResolution.Selected && primary.stream.tier.lossless) primary
            else {
                val existing = fallback?.await() ?: primary
                if (existing is HighQualityResolution.Fallback && existing.reason in DEFINITIVE_MISSES &&
                    primary is HighQualityResolution.Fallback && primary.reason !in DEFINITIVE_MISSES) primary
                else existing
            }
        } finally {
            fallback?.cancel()
        }
    }

    private suspend fun resolveRacingProviders(
        identityKey: String,
        query: AlternativeTrackQuery,
        active: List<HighQualityProviderLane>
    ): HighQualityResolution = coroutineScope {
        val results = Channel<Pair<Boolean, HighQualityResolution>>(active.size)
        val attempts = active.map { lane -> async { results.send(lane.provider.lossless to resolveLane(lane, identityKey, query)) } }
        val fallbacks = ArrayList<HighQualityResolution.Fallback>(active.size)
        var lossy: HighQualityResolution.Selected? = null
        var remainingLossless = active.count { it.provider.lossless }
        try {
            repeat(active.size) {
                val (lossless, resolution) = results.receive()
                if (lossless) remainingLossless--
                when (resolution) {
                    is HighQualityResolution.Selected -> {
                        if (resolution.stream.tier.lossless || remainingLossless == 0) return@coroutineScope resolution
                        lossy = resolution
                    }
                    is HighQualityResolution.Fallback -> fallbacks += resolution
                }
                if (remainingLossless == 0) lossy?.let { return@coroutineScope it }
            }
            lossy ?: fallbacks.firstOrNull { it.reason !in DEFINITIVE_MISSES } ?: fallbacks.first()
        } finally {
            attempts.forEach { it.cancel() }
        }
    }

    private suspend fun resolveLane(
        lane: HighQualityProviderLane,
        identityKey: String,
        query: AlternativeTrackQuery,
        budgetMs: Long = losslessLaneBudgetMs,
        reportTimeout: Boolean = true
    ): HighQualityResolution {
        if (!lane.provider.lossless) return lane.resolve(identityKey, query)
        val resolution = withTimeoutOrNull(budgetMs) { lane.resolve(identityKey, query) }
            ?: run {
                currentCoroutineContext().ensureActive()
                if (reportTimeout) lane.provider.reportLookupTimeout()
                HighQualityResolution.Fallback(HighQualityFallbackReason.TIMEOUT, "${lane.provider.id} lane budget")
            }
        if (resolution is HighQualityResolution.Fallback) {
            HighQualityAudioDiagnostics.fallback(resolution.reason, "${lane.provider.id}: ${resolution.detail}", query.title)
        }
        return resolution
    }

    private fun trackKey(providerId: String, providerTrackId: String): String = "$providerId:$providerTrackId"

    private fun retryLosslessInBackground(identityKey: String, query: AlternativeTrackQuery, cached: HighQualityResolution.Selected) {
        if (!mode.lossless || cached.stream.tier.lossless) return
        val now = clock()
        val due = losslessRetryAfter[identityKey] ?: return
        if (now < due || !losslessRetryAfter.replace(identityKey, due, now + LOSSLESS_FALLBACK_RETRY_MS)) return
        val losslessLanes = lanes.filter { it.provider.lossless }
        if (losslessLanes.isEmpty()) return
        scope.launch {
            val upgrade = runCatchingPreservingCancellation {
                withTimeoutOrNull(lookupBudgetMs) { resolveByPriority(identityKey, query, losslessLanes) }
            }.getOrNull()
            if (upgrade is HighQualityResolution.Selected && upgrade.stream.tier.lossless) {
                synchronized(inFlightLock) {
                    if (mode.lossless && streams[identityKey] === cached) rememberStream(identityKey, upgrade)
                }
            }
        }
    }

    private fun rememberStream(identityKey: String, selection: HighQualityResolution.Selected) {
        if (streams.size >= MAX_CACHED_STREAMS) {
            val now = clock()
            streams.entries.removeIf { !it.value.stream.isFresh(now, STREAM_REFRESH_MARGIN_MS) }
            if (streams.size >= MAX_CACHED_STREAMS) {
                streams.entries.minByOrNull { it.value.stream.expiresAtMs }?.let { streams.remove(it.key, it.value) }
            }
        }
        streams[identityKey] = selection
        if (mode.lossless && !selection.stream.tier.lossless) {
            losslessRetryAfter[identityKey] = clock() + LOSSLESS_FALLBACK_RETRY_MS
        } else {
            losslessRetryAfter.remove(identityKey)
        }
    }

    private fun quarantine(entries: ConcurrentHashMap<String, Long>, key: String, untilMs: Long) {
        if (entries.size >= MAX_QUARANTINE_ENTRIES) {
            val now = clock()
            entries.entries.removeIf { it.value <= now }
            if (entries.size >= MAX_QUARANTINE_ENTRIES) {
                entries.entries.minByOrNull { it.value }?.let { entries.remove(it.key, it.value) }
            }
        }
        entries[key] = untilMs
    }

    private fun isQuarantined(entries: ConcurrentHashMap<String, Long>, key: String): Boolean {
        val until = entries[key] ?: return false
        if (until > clock()) return true
        entries.remove(key, until)
        return false
    }

    private fun admitBackgroundLookup(): Boolean {
        val now = clock()
        while (backgroundStarts.isNotEmpty() && now - backgroundStarts.first() >= BACKGROUND_WINDOW_MS) {
            backgroundStarts.removeFirst()
        }
        if (backgroundStarts.size >= MAX_BACKGROUND_LOOKUPS_PER_WINDOW) return false
        backgroundStarts.addLast(now)
        return true
    }

    private fun completed(reason: HighQualityFallbackReason): Deferred<HighQualityResolution> =
        CompletableDeferred(HighQualityResolution.Fallback(reason))

    companion object {
        private val PRIMARY_LOSSLESS_PROVIDERS = setOf(
            TidalAudioProvider.PROVIDER_ID,
            KuwoAudioProvider.KUWO_PROVIDER_ID,
            JumoAudioProvider.JUMO_PROVIDER_ID
        )
        private const val ARCOD_RETURN_MARGIN_MS = 100L
        const val LOOKUP_BUDGET_MS = 8_000L
        const val LOSSLESS_LANE_BUDGET_MS = 4_000L
        private const val PREWARM_INTERVAL_MS = 5L * 60L * 1_000L
        const val STREAM_REFRESH_MARGIN_MS = 90_000L
        const val LOSSLESS_FALLBACK_RETRY_MS = 90_000L
        const val FAILURE_QUARANTINE_MS = 30L * 60L * 1_000L
        const val UNMATCHED_MEMORY_MS = 30L * 60L * 1_000L
        private val DEFINITIVE_MISSES = setOf(HighQualityFallbackReason.NO_MATCH, HighQualityFallbackReason.AMBIGUOUS)
        const val MAX_IN_FLIGHT_LOOKUPS = 4
        const val MAX_BACKGROUND_LOOKUPS = 1
        const val MAX_BACKGROUND_LOOKUPS_PER_WINDOW = 6
        const val BACKGROUND_WINDOW_MS = 60_000L
        const val MAX_CACHED_STREAMS = 64
        const val MAX_QUARANTINE_ENTRIES = 256
    }
}
