package com.luc4n3x.levyra.desktop.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import kotlin.math.PI
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.focusable
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type

@Composable
fun LevyraSlider(
    fraction: Float,
    onFractionChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    onChangeFinished: () -> Unit = {},
    enabled: Boolean = true,
    activeColor: Color = MaterialTheme.colorScheme.onSurface,
    inactiveColor: Color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.16f),
    description: String = "",
    waveform: FloatArray? = null,
    keyStep: Float = KEY_STEP
) {
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    var dragging by remember { mutableStateOf(false) }
    val change by rememberUpdatedState(onFractionChange)
    val finished by rememberUpdatedState(onChangeFinished)
    val emphasized = enabled && (hovered || dragging)
    Canvas(
        modifier = modifier
            .height(if (waveform != null) 26.dp else 16.dp)
            .hoverable(interaction, enabled)
            .then(if (enabled) Modifier.pointerHoverIcon(PointerIcon.Hand).sliderInput(interaction, fraction, keyStep, description, { dragging = it }, { change(it) }, { finished() }) else Modifier.sliderSemantics(fraction, description))
    ) {
        if (waveform != null) {
            drawWaveform(
                levels = waveform,
                value = fraction.coerceIn(0f, 1f),
                active = activeTint(activeColor, enabled, emphasized),
                inactive = inactiveColor.copy(alpha = max(inactiveColor.alpha, WAVEFORM_INACTIVE_ALPHA)),
                emphasized = emphasized
            )
            return@Canvas
        }
        val track = (if (emphasized) 5.dp else 4.dp).toPx()
        val top = (size.height - track) / 2f
        val radius = CornerRadius(track / 2f)
        val value = fraction.coerceIn(0f, 1f)
        drawRoundRect(inactiveColor, Offset(0f, top), Size(size.width, track), radius)
        val active = activeTint(activeColor, enabled, emphasized)
        drawRoundRect(active, Offset(0f, top), Size(size.width * value, track), radius)
        if (emphasized) {
            drawCircle(activeColor, radius = 6.dp.toPx(), center = Offset(size.width * value, size.height / 2f))
        }
    }
}

fun waveformFor(seed: String, points: Int = WAVEFORM_POINTS): FloatArray {
    val random = Random(seed.hashCode())
    val phases = DoubleArray(3) { random.nextDouble() * 2.0 * PI }
    val cycles = doubleArrayOf(2.0 + random.nextDouble() * 2.0, 7.0 + random.nextDouble() * 5.0, 19.0 + random.nextDouble() * 9.0)
    val last = (points - 1).coerceAtLeast(1)
    return FloatArray(points) { index ->
        val t = index.toDouble() / last
        val envelope = min(1.0, t / 0.06) * min(1.0, (1.0 - t) / 0.08)
        val body = 0.55 +
            0.24 * sin(2.0 * PI * cycles[0] * t + phases[0]) +
            0.12 * sin(2.0 * PI * cycles[1] * t + phases[1]) +
            0.07 * sin(2.0 * PI * cycles[2] * t + phases[2])
        val level = (body + random.nextDouble() * 0.24 - 0.12) * (0.3 + 0.7 * envelope)
        level.coerceIn(WAVEFORM_FLOOR.toDouble(), 1.0).toFloat()
    }
}

private fun DrawScope.drawWaveform(
    levels: FloatArray,
    value: Float,
    active: Color,
    inactive: Color,
    emphasized: Boolean
) {
    if (levels.isEmpty()) return
    val bar = 2.dp.toPx()
    val step = 4.dp.toPx()
    val count = ((size.width - bar) / step).toInt() + 1
    if (count <= 0) return
    val start = (size.width - (count - 1) * step - bar) / 2f
    val playhead = size.width * value
    val scale = if (emphasized) 1f else 0.86f
    val floor = 2.dp.toPx()
    val corner = CornerRadius(bar / 2f)
    for (index in 0 until count) {
        val level = levels[index * levels.size / count]
        val height = max(floor, level * size.height * scale)
        val x = start + index * step
        drawRoundRect(
            color = if (x + bar / 2f <= playhead) active else inactive,
            topLeft = Offset(x, (size.height - height) / 2f),
            size = Size(bar, height),
            cornerRadius = corner
        )
    }
    if (emphasized) {
        val width = 2.dp.toPx()
        drawRoundRect(active, Offset(playhead - width / 2f, 0f), Size(width, size.height), CornerRadius(width / 2f))
    }
}

private fun activeTint(color: Color, enabled: Boolean, emphasized: Boolean): Color = when {
    !enabled -> color.copy(alpha = 0.38f)
    emphasized -> color
    else -> color.copy(alpha = 0.92f)
}

private fun Modifier.sliderSemantics(fraction: Float, description: String, onSet: ((Float) -> Unit)? = null): Modifier = semantics {
    if (description.isNotBlank()) contentDescription = description
    progressBarRangeInfo = ProgressBarRangeInfo(fraction.coerceIn(0f, 1f), 0f..1f)
    if (onSet != null) {
        setProgress { target ->
            onSet(target.coerceIn(0f, 1f))
            true
        }
    }
}

private fun Modifier.sliderInput(
    interaction: MutableInteractionSource,
    fraction: Float,
    keyStep: Float,
    description: String,
    onDragging: (Boolean) -> Unit,
    change: (Float) -> Unit,
    finished: () -> Unit
): Modifier = this
    .onPreviewKeyEvent { event ->
        val step = when (event.key) {
            Key.DirectionRight, Key.DirectionUp -> keyStep
            Key.DirectionLeft, Key.DirectionDown -> -keyStep
            else -> return@onPreviewKeyEvent false
        }
        if (event.type == KeyEventType.KeyDown) {
            change((fraction + step).coerceIn(0f, 1f))
            finished()
        }
        true
    }
    .indication(interaction, LevyraFocusIndication)
    .focusable(interactionSource = interaction)
    .sliderSemantics(fraction, description) { target ->
        change(target)
        finished()
    }
    .pointerInput(Unit) {
        detectTapGestures { offset ->
            change((offset.x / size.width).coerceIn(0f, 1f))
            finished()
        }
    }
    .pointerInput(Unit) {
        detectHorizontalDragGestures(
            onDragStart = { offset ->
                onDragging(true)
                change((offset.x / size.width).coerceIn(0f, 1f))
            },
            onDragEnd = {
                onDragging(false)
                finished()
            },
            onDragCancel = {
                onDragging(false)
                finished()
            },
            onHorizontalDrag = { pointer, _ ->
                change((pointer.position.x / size.width).coerceIn(0f, 1f))
            }
        )
    }

private const val KEY_STEP = 0.05f
private const val WAVEFORM_POINTS = 180
private const val WAVEFORM_FLOOR = 0.1f
private const val WAVEFORM_INACTIVE_ALPHA = 0.26f
