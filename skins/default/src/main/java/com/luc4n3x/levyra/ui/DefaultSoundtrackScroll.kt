package com.luc4n3x.levyra.ui

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Stable
import androidx.compose.ui.Modifier
import com.luc4n3x.levyra.ui.media.heroScrollAway

private const val SOUNDTRACK_ITEM_KEY = "home-top"

@Stable
internal class SoundtrackScrollState(private val list: LazyListState) {
    val progress: Float
        get() {
            val hero = list.layoutInfo.visibleItemsInfo.firstOrNull { it.key == SOUNDTRACK_ITEM_KEY } ?: return 1f
            if (hero.size <= 0) return 0f
            return (-hero.offset / hero.size.toFloat()).coerceIn(0f, 1f)
        }
}

internal fun Modifier.soundtrackScrollAway(state: SoundtrackScrollState, blur: Boolean): Modifier =
    heroScrollAway(blur) { state.progress }
