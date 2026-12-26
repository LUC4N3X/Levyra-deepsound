package com.luc4n3x.levyra.desktop.app.ui.components

import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.window.WindowDraggableArea
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.window.WindowScope

@Composable
internal fun WindowScope.MacTitleBarArea(onToggleMaximize: () -> Unit, content: @Composable () -> Unit) {
    val toggleMaximize by rememberUpdatedState(onToggleMaximize)
    WindowDraggableArea(
        modifier = Modifier.pointerInput(Unit) { detectTapGestures(onDoubleTap = { toggleMaximize() }) },
        content = content
    )
}
