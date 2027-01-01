package com.luc4n3x.levyra.desktop.core.stream

import com.luc4n3x.levyra.desktop.core.model.AudioQuality
import com.luc4n3x.levyra.desktop.core.model.PreferredCodec
import com.luc4n3x.levyra.desktop.core.model.Track
import com.luc4n3x.levyra.desktop.core.storage.AudioVersionStore
import kotlinx.coroutines.CancellationException

class ChosenVersionResolver(
    private val youtube: StreamResolver,
    private val official: StreamResolver,
    private val versions: AudioVersionStore
) : StreamResolver {
    override suspend fun resolve(track: Track, quality: AudioQuality, codec: PreferredCodec): ResolvedAudio {
        val chosen = versions.choiceFor(track) ?: return resolveOfficial(track, quality, codec)
        return try {
            youtube.resolve(track.playing(chosen.videoId), quality, codec)
                .copy(title = track.title, artist = track.artist, artworkUrl = track.artworkUrl, chosenVideoId = chosen.videoId)
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (_: Exception) {
            official.resolve(track, quality, codec).also { versions.markUnavailable(chosen.videoId) }
        }
    }

    override fun invalidate(track: Track) {
        val chosen = versions.choiceFor(track) ?: return official.invalidate(track)
        youtube.invalidate(track.playing(chosen.videoId))
    }

    override fun refresh(track: Track) {
        val chosen = versions.choiceFor(track) ?: return official.refresh(track)
        youtube.refresh(track.playing(chosen.videoId))
    }

    private suspend fun resolveOfficial(track: Track, quality: AudioQuality, codec: PreferredCodec): ResolvedAudio = try {
        official.resolve(track, quality, codec)
    } catch (cancellation: CancellationException) {
        throw cancellation
    } catch (error: Exception) {
        versions.clearUnavailable(track)
        throw error
    }

    private fun Track.playing(videoId: String): Track = copy(videoUrl = Track.watchUrlOf(videoId))
}
