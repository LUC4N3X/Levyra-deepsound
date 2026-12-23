package com.luc4n3x.levyra.desktop.core.stream

import com.luc4n3x.levyra.data.hqaudio.*
import com.luc4n3x.levyra.data.hqaudio.jiosaavn.JioSaavnAudioProvider
import com.luc4n3x.levyra.data.hqaudio.lossless.ArcodAudioProvider
import com.luc4n3x.levyra.data.hqaudio.lossless.KuwoAudioProvider
import com.luc4n3x.levyra.data.hqaudio.lossless.cyan.CyanAudioProvider
import com.luc4n3x.levyra.data.hqaudio.tidal.TidalAudioProvider
import com.luc4n3x.levyra.desktop.core.model.AudioQuality
import com.luc4n3x.levyra.desktop.core.model.PreferredCodec
import com.luc4n3x.levyra.desktop.core.model.Track
import com.luc4n3x.levyra.domain.HighQualityAudioMode
import com.luc4n3x.levyra.domain.PlaybackDeliveryMethod
import java.nio.file.Path
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope

class DesktopHighQualityResolver internal constructor(
    private val original: StreamResolver,
    private val resolver: HighQualityAudioResolver,
    private val mode: () -> HighQualityAudioMode,
    private val forDownload: Boolean,
    private val clock: () -> Long,
    private val jumoPlaybackUrl: (String) -> String = DesktopJumoStream.shared::playbackUrl,
    private val cyanPlaybackUrl: (String) -> String = DesktopCyanStream.shared::playbackUrl,
    private val dashPlaybackUrl: (String) -> String = DesktopDashRelay.shared::playbackUrl
) : StreamResolver {
    private val selected = ConcurrentHashMap<String, ResolvedHighQualityStream>()

    override suspend fun resolve(track: Track, quality: AudioQuality, codec: PreferredCodec): ResolvedAudio {
        if (track.offlinePath.isNotBlank()) return original.resolve(track, quality, codec)
        resolver.mode = mode()
        if (quality == AudioQuality.LOW || track.title.isBlank() || track.artist.isBlank()) {
            return original.resolve(track, quality, codec)
        }
        val query = AlternativeTrackQuery(track.title, track.artist, track.album, track.durationMs,
            track.explicit, track.isrc, musicVideo = track.musicVideo)
        if (!resolver.mode.enabled) return resolveWithRescue(track, quality, codec, query)
        val started = clock()
        val pending = resolver.begin(track.id, query)
        val early = resolver.await(pending, 1_200L)
        choose(track, early)?.let { return it }
        val normal = try {
            Result.success(original.resolve(track, quality, codec))
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            Result.failure(error)
        }
        val budget = when {
            forDownload && resolver.mode.lossless -> 35_000L
            resolver.mode == HighQualityAudioMode.AUTOMATIC -> 2_500L
            else -> 8_500L
        }
        val result = resolver.await(pending, (budget - (clock() - started)).coerceAtLeast(0L))
        choose(track, result)?.let { return it }
        return normal.getOrThrow()
    }

    private suspend fun resolveWithRescue(
        track: Track,
        quality: AudioQuality,
        codec: PreferredCodec,
        query: AlternativeTrackQuery
    ): ResolvedAudio {
        try {
            return original.resolve(track, quality, codec)
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            if (forDownload || track.durationMs <= 0L) throw error
            val rescued = choose(track, resolver.resolveRescue(track.id, query), rescue = true) ?: throw error
            return rescued
        }
    }

    private fun choose(track: Track, result: HighQualityResolution, rescue: Boolean = false): ResolvedAudio? {
        val stream = (result as? HighQualityResolution.Selected)?.stream ?: return null
        if (!rescue && (!mode().enabled || stream.tier.lossless && !mode().lossless)) return null
        if (!rescue && !stream.tier.lossless && stream.tier != AudioQualityTier.KBPS_320) return null
        if (forDownload && (!stream.offlineAllowed || stream.deliveryMethod !in setOf(PlaybackDeliveryMethod.PROGRESSIVE, PlaybackDeliveryMethod.DASH))) return null
        val url = playableUrl(stream) ?: return null
        if (selected.size >= 192) selected.keys.firstOrNull()?.let(selected::remove)
        selected[track.id] = stream
        return ResolvedAudio(
            url = url,
            label = "${resolver.providerName(stream.providerId)} · ${stream.qualityLabel}",
            expiresAtMillis = stream.expiresAtMs,
            durationMs = track.durationMs,
            artworkUrl = track.artworkUrl,
            title = track.title,
            artist = track.artist,
            contentLength = stream.contentLength,
            container = stream.container,
            codec = stream.codec,
            offlineAllowed = stream.offlineAllowed,
            sourceIdentity = "${stream.providerId}:${stream.providerTrackId}",
            deliveryMethod = stream.deliveryMethod
        )
    }

    private fun playableUrl(stream: ResolvedHighQualityStream): String? = when {
        forDownload -> stream.url
        DesktopJumoStream.isJumoUrl(stream.url) -> runCatching { jumoPlaybackUrl(stream.url) }.getOrNull()
        DesktopCyanStream.isCyanUrl(stream.url) -> runCatching { cyanPlaybackUrl(stream.url) }.getOrNull()
        stream.deliveryMethod == PlaybackDeliveryMethod.DASH -> runCatching { dashPlaybackUrl(stream.url) }.getOrNull()
        else -> stream.url
    }

    override fun refresh(track: Track) {
        selected.remove(track.id)
        resolver.refreshStream(track.id)
        original.refresh(track)
    }

    override fun invalidate(track: Track) {
        selected.remove(track.id)?.let { stream ->
            resolver.reportPlaybackFailure(track.id, stream.providerTrackId, "playback failed", stream.providerId)
        }
        original.invalidate(track)
    }

    companion object {
        fun create(scope: CoroutineScope, original: StreamResolver, cache: Path,
                   mode: () -> HighQualityAudioMode, forDownload: Boolean = false): DesktopHighQualityResolver {
            val exchange = OkHttpProviderExchange(if (forDownload) HighQualityProviderHttpClient::downloadClient else HighQualityProviderHttpClient::client)
            val providers = buildList {
                add(TidalAudioProvider(cache.resolve("tidal-manifests").toFile(), loudlBudgetMs =
                    if (forDownload) TidalAudioProvider.LOUDL_DOWNLOAD_BUDGET_MS else TidalAudioProvider.LOUDL_PLAYBACK_BUDGET_MS))
                add(KuwoAudioProvider(exchange))
                add(ArcodAudioProvider(exchange))
                add(CyanAudioProvider(if (forDownload) HighQualityProviderHttpClient::downloadClient else HighQualityProviderHttpClient::client))
                add(JioSaavnAudioProvider(exchange))
            }
            val mappings = object : HighQualityMappingStorage {
                private val entries = ConcurrentHashMap<String, String>()
                override fun read(key: String) = entries[key]
                override fun write(key: String, value: String) { entries[key] = value }
                override fun remove(key: String) { entries.remove(key) }
                override fun keys(): Set<String> = entries.keys.toSet()
            }
            return DesktopHighQualityResolver(original, HighQualityAudioResolver(providers, HighQualityMappingStore(mappings), scope,
                lookupBudgetMs = if (forDownload) 35_000L else 8_000L,
                losslessLaneBudgetMs = if (forDownload) 30_000L else 4_000L,
                arcodMinimumTimeoutBudgetMs = if (forDownload) HighQualityProviderHttpClient.DOWNLOAD_READ_TIMEOUT_MS else 0L),
                mode, forDownload, System::currentTimeMillis)
        }
    }
}
