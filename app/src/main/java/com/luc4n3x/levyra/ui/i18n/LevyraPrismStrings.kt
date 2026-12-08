package com.luc4n3x.levyra.ui.i18n

internal data class PrismCopy(
    val body: String, val appearance: String, val player: String,
    val translucency: String, val night: String, val light: String, val automatic: String,
    val reduced: String, val torqueBody: String, val accent: String, val cover: String, val red: String,
    val ivoryBody: String, val dark: String, val spotifyBody: String, val appleMusicBody: String,
    val youTubeMusicBody: String
)

internal object LevyraPrismStrings {
    fun forCode(code: String): PrismCopy =
        LevyraL10n.app(code).memo("prism") { p ->
            PrismCopy(
                body = p["prism_body"],
                appearance = p["prism_appearance"],
                player = p["prism_player"],
                translucency = p["prism_translucency"],
                night = p["prism_night"],
                light = p["prism_light"],
                automatic = p["prism_automatic"],
                reduced = p["prism_reduced"],
                torqueBody = p["prism_torque_body"],
                accent = p["prism_accent"],
                cover = p["prism_cover"],
                red = p["prism_red"],
                ivoryBody = p["prism_ivory_body"],
                dark = p["prism_dark"],
                spotifyBody = p["prism_spotify_body"],
                appleMusicBody = p["prism_apple_music_body"],
                youTubeMusicBody = p["prism_you_tube_music_body"]
            )
        }
}
