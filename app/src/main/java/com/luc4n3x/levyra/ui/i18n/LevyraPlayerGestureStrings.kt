package com.luc4n3x.levyra.ui.i18n

internal val playerGestureKeys: Set<String> = linkedSetOf(
    "playerGestureHorizontalSwipe",
    "playerGestureHorizontalSwipeSubtitle",
    "playerGestureDoubleTapAction",
    "playerGestureDoubleTapActionSubtitle",
    "playerGestureLongPressAction",
    "playerGestureLongPressActionSubtitle",
    "playerGestureVerticalSwipe",
    "playerGestureVerticalSwipeSubtitle",
    "gestureActionSeek",
    "gestureActionPlayPause",
    "gestureActionFavorite",
    "gestureActionQueue",
    "gestureActionLyrics",
    "gestureActionSpeed",
    "gestureActionBrightnessVolume",
    "gestureActionVolume",
    "gestureActionDisabled"
)

internal fun playerGestureLocalizationEntries(code: String): Map<String, String> =
    coreOverlayEntries(code, playerGestureKeys)
