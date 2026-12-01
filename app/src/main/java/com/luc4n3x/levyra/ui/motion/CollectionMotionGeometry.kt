package com.luc4n3x.levyra.ui.motion

import androidx.compose.ui.geometry.Rect

internal data class CollectionTransform(
    val scaleX: Float,
    val scaleY: Float,
    val translationX: Float,
    val translationY: Float
)

internal fun collectionTransform(source: Rect?, target: Rect, progress: Float, enabled: Boolean): CollectionTransform? {
    if (!enabled || source == null || !source.isUsable() || !target.isUsable() || !progress.isFinite()) return null
    val remaining = 1f - progress.coerceIn(0f, 1f)
    return CollectionTransform(
        scaleX = 1f + (source.width / target.width - 1f) * remaining,
        scaleY = 1f + (source.height / target.height - 1f) * remaining,
        translationX = (source.left - target.left) * remaining,
        translationY = (source.top - target.top) * remaining
    )
}

private fun Rect.isUsable(): Boolean =
    left.isFinite() && top.isFinite() && right.isFinite() && bottom.isFinite() && width > 0f && height > 0f

internal fun collectionHeaderProgress(firstIndex: Int, scrollOffset: Int, collapseDistance: Float): Float = when {
    firstIndex > 0 -> 1f
    collapseDistance <= 0f || !collapseDistance.isFinite() -> 0f
    else -> (scrollOffset / collapseDistance).coerceIn(0f, 1f)
}
