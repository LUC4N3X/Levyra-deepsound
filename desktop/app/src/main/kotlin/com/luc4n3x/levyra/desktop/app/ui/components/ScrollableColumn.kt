package com.luc4n3x.levyra.desktop.app.ui.components

import androidx.compose.foundation.VerticalScrollbar
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollbarAdapter
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.unit.dp

private val TopVeilHeight = 72.dp
private val TopVeilFullAt = 140.dp

@Composable
fun ScrollableColumn(
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(0.dp),
    verticalArrangement: Arrangement.Vertical = Arrangement.Top,
    horizontalAlignment: Alignment.Horizontal = Alignment.Start,
    state: LazyListState = rememberLazyListState(),
    content: LazyListScope.() -> Unit
) {
    val veil = MaterialTheme.colorScheme.surfaceContainerLowest
    val leadingSizes = remember(state) { HashMap<Int, Int>() }
    Box(modifier = modifier.fillMaxSize()) {
        LazyColumn(
            state = state,
            modifier = Modifier.fillMaxSize().drawWithCache {
                val veilHeight = TopVeilHeight.toPx()
                val fullAt = TopVeilFullAt.toPx()
                val veilSize = Size(size.width, veilHeight)
                val brush = Brush.verticalGradient(
                    0f to veil.copy(alpha = 0.85f),
                    0.3f to veil.copy(alpha = 0.5f),
                    0.6f to veil.copy(alpha = 0.2f),
                    1f to veil.copy(alpha = 0f),
                    endY = veilHeight
                )
                onDrawWithContent {
                    drawContent()
                    val progress = state.topVeilProgress(fullAt, leadingSizes)
                    if (progress > 0f) drawRect(brush = brush, size = veilSize, alpha = progress)
                }
            },
            contentPadding = contentPadding,
            verticalArrangement = verticalArrangement,
            horizontalAlignment = horizontalAlignment
        ) {
            listEntrance(this, state).content()
        }
        VerticalScrollbar(
            adapter = rememberScrollbarAdapter(state),
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .fillMaxHeight()
                .padding(vertical = 6.dp, horizontal = 2.dp)
        )
    }
}

internal fun LazyListState.topVeilProgress(fullAtPx: Float, leadingSizes: MutableMap<Int, Int>): Float {
    layoutInfo.visibleItemsInfo.forEach { item ->
        if (item.index < TopVeilTrackedItems) leadingSizes[item.index] = item.size
    }
    return topVeilProgress(firstVisibleItemIndex, firstVisibleItemScrollOffset, fullAtPx, leadingSizes::get)
}

internal fun topVeilProgress(firstVisibleItemIndex: Int, firstVisibleItemScrollOffset: Int, fullAtPx: Float, leadingItemSize: (Int) -> Int?): Float {
    val distance = fullAtPx.coerceAtLeast(1f)
    var scrolled = firstVisibleItemScrollOffset.toFloat()
    for (index in 0 until firstVisibleItemIndex) {
        scrolled += leadingItemSize(index) ?: return 1f
        if (scrolled >= distance) return 1f
    }
    return (scrolled / distance).coerceIn(0f, 1f)
}

private const val TopVeilTrackedItems = 8
