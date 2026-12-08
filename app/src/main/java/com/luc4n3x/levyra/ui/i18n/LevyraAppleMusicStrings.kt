package com.luc4n3x.levyra.ui.i18n

internal data class AppleMusicSkinCopy(
    val editorialUnavailable: String,
    val editorialRetry: String,
    val editorialOffline: String,
    val updated: String,
    val more: String,
    val explicit: String,
    val songs: (Int) -> String,
    val collectionUnavailable: String
)

internal object LevyraAppleMusicStrings {
    fun forCode(code: String): AppleMusicSkinCopy =
        LevyraL10n.app(code).memo("apple_music") { p ->
            AppleMusicSkinCopy(
                editorialUnavailable = p["apple_music_editorial_unavailable"],
                editorialRetry = p["apple_music_editorial_retry"],
                editorialOffline = p["apple_music_editorial_offline"],
                updated = p["apple_music_updated"],
                more = p["apple_music_more"],
                explicit = p["apple_music_explicit"],
                songs = { n -> p.withCountOneOther("apple_music_songs", n) },
                collectionUnavailable = p["apple_music_collection_unavailable"]
            )
        }
}
