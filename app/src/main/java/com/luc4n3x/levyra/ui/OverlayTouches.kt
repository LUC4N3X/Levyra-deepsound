package com.luc4n3x.levyra.ui

import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput

internal fun Modifier.blockTouchesBehind(): Modifier = pointerInput(Unit) {}
