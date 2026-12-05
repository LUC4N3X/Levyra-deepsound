package com.luc4n3x.levyra.ui

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

internal class LazyListReorderState(private val listState: LazyListState) {
    var localOrder by mutableStateOf<List<String>?>(null)
        private set
    var draggingKey by mutableStateOf<String?>(null)
        private set
    private val offsetState = mutableFloatStateOf(0f)

    fun displayedKeys(keys: List<String>): List<String> {
        val local = localOrder ?: return keys
        return if (sameMembers(local, keys)) local else keys
    }

    fun reconcile() {
        if (draggingKey == null) localOrder = null
    }

    fun start(key: String, keys: List<String>) {
        localOrder = keys
        draggingKey = key
        offsetState.floatValue = 0f
    }

    fun drag(deltaX: Float, edgePx: Float, stepPx: Float): Boolean {
        val key = draggingKey ?: return false
        offsetState.floatValue += deltaX
        val layout = listState.layoutInfo
        val item = layout.visibleItemsInfo.firstOrNull { it.key == key } ?: return false
        val left = item.offset + offsetState.floatValue
        val center = left + item.size / 2f
        val keys = localOrder
        val target = layout.visibleItemsInfo.firstOrNull {
            it.key != key && keys?.any { candidate -> candidate == it.key } == true && center >= it.offset && center <= it.offset + it.size
        }
        var swapped = false
        if (target != null && keys != null) {
            val from = keys.indexOf(key)
            val to = keys.indexOf(target.key)
            if (from >= 0 && to >= 0) {
                if (item.index == listState.firstVisibleItemIndex || target.index == listState.firstVisibleItemIndex) {
                    listState.requestScrollToItem(listState.firstVisibleItemIndex, listState.firstVisibleItemScrollOffset)
                }
                localOrder = keys.toMutableList().apply { add(to, removeAt(from)) }
                offsetState.floatValue += item.offset - reorderLandingOffset(target.offset, target.size, item.size, forward = to > from)
                swapped = true
            }
        }
        val right = left + item.size
        val scroll = when {
            right > layout.viewportEndOffset - edgePx -> stepPx
            left < layout.viewportStartOffset + edgePx -> -stepPx
            else -> 0f
        }
        if (scroll != 0f) offsetState.floatValue += listState.dispatchRawDelta(scroll)
        return swapped
    }

    fun screenOffsetFor(key: String, rtl: Boolean): Float {
        val logical = if (draggingKey == key) offsetState.floatValue else 0f
        return if (rtl) -logical else logical
    }

    fun dragOnScreen(deltaX: Float, rtl: Boolean, edgePx: Float, stepPx: Float): Boolean =
        drag(if (rtl) -deltaX else deltaX, edgePx, stepPx)

    fun orderToPersist(key: String, moved: Boolean, completed: Boolean, persisted: List<String>): List<String>? {
        val finalOrder = finish(key, completed) ?: return null
        return finalOrder.takeIf { completed && moved && it != persisted }
    }

    fun finish(key: String, completed: Boolean): List<String>? {
        if (draggingKey != key) return null
        draggingKey = null
        offsetState.floatValue = 0f
        val result = localOrder
        if (!completed) localOrder = null
        return result
    }

    private fun sameMembers(first: List<String>, second: List<String>): Boolean =
        first.size == second.size && first.toSet() == second.toSet()
}

internal fun reorderLandingOffset(targetOffset: Int, targetSize: Int, draggedSize: Int, forward: Boolean): Int =
    if (forward) targetOffset + targetSize - draggedSize else targetOffset
