package com.luc4n3x.levyra.ui.i18n

internal data class FloatingPlayerCopy(
    val title: String,
    val subtitle: String,
    val permissionNeeded: String,
    val restrictedHint: String
)

internal fun floatingPlayerCopy(code: String): FloatingPlayerCopy =
    LevyraL10n.app(code).memo("floating_player") { p ->
        FloatingPlayerCopy(
            title = p["floating_player_title"],
            subtitle = p["floating_player_subtitle"],
            permissionNeeded = p["floating_player_permission_needed"],
            restrictedHint = p["floating_player_restricted_hint"]
        )
    }
