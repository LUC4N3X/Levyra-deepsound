package com.luc4n3x.levyra.data

private const val MAX_IDENTITY_RETRIES = 2

internal class IdentityRetries {
    private var remaining = MAX_IDENTITY_RETRIES

    suspend fun <T> run(
        identityReplaced: suspend (YoutubePlayerRequestException) -> Boolean,
        attempt: suspend () -> T
    ): T {
        while (true) {
            try {
                return attempt()
            } catch (error: YoutubePlayerRequestException) {
                if (remaining == 0 || !identityReplaced(error)) throw error
                remaining--
            }
        }
    }
}
