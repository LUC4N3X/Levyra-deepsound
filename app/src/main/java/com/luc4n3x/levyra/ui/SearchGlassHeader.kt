package com.luc4n3x.levyra.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

@Composable
internal fun SearchGlassHeader(
    glass: GlassBackdropState,
    listState: LazyListState,
    gutter: Dp,
    onHeight: (Int) -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    Box(
        modifier
            .fillMaxWidth()
            .recentSearchesBleed(gutter)
            .onSizeChanged { onHeight(it.height) }
    ) {
        ProgressiveTopBlur(
            glass = glass,
            listState = listState,
            modifier = Modifier.matchParentSize(),
            fadeHeight = SearchTopBlurFade
        )
        Box(Modifier.padding(horizontal = gutter)) { content() }
    }
}

private val SearchTopBlurFade = 16.dp
