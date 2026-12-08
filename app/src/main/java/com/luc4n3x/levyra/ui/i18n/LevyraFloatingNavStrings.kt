package com.luc4n3x.levyra.ui.i18n

data class LevyraFloatingNavCopy(
    val title: String,
    val subtitle: String,
    val side: String,
    val sideSubtitle: String,
    val left: String,
    val right: String,
    val handle: String,
    val expand: String,
    val collapse: String,
    val moveUp: String,
    val moveDown: String,
    val switchSide: String,
    val hideBottomBar: String,
    val hideBottomBarSubtitle: String
)

fun LevyraStrings.floatingNav(): LevyraFloatingNavCopy =
    LevyraL10n.app(code).memo("floating_nav") { p ->
        LevyraFloatingNavCopy(
            title = p["floating_nav_title"],
            subtitle = p["floating_nav_subtitle"],
            side = p["floating_nav_side"],
            sideSubtitle = p["floating_nav_side_subtitle"],
            left = p["floating_nav_left"],
            right = p["floating_nav_right"],
            handle = p["floating_nav_handle"],
            expand = p["floating_nav_expand"],
            collapse = p["floating_nav_collapse"],
            moveUp = p["floating_nav_move_up"],
            moveDown = p["floating_nav_move_down"],
            switchSide = p["floating_nav_switch_side"],
            hideBottomBar = p["floating_nav_hide_bottom_bar"],
            hideBottomBarSubtitle = p["floating_nav_hide_bottom_bar_subtitle"]
        )
    }
