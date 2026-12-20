package com.luc4n3x.levyra.desktop.app.ui.screens

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import com.luc4n3x.levyra.desktop.app.ui.components.LevyraChip
import com.luc4n3x.levyra.desktop.app.ui.components.LevyraSlider
import com.luc4n3x.levyra.desktop.core.model.DesktopSettings
import com.luc4n3x.levyra.domain.ANIMATION_SPEED_STEP
import com.luc4n3x.levyra.domain.ListEntranceStyle
import com.luc4n3x.levyra.domain.MAX_ANIMATION_SPEED
import com.luc4n3x.levyra.domain.MIN_ANIMATION_SPEED
import com.luc4n3x.levyra.domain.MotionPreset
import com.luc4n3x.levyra.domain.MotionSetup
import com.luc4n3x.levyra.domain.animationSpeedLabel
import com.luc4n3x.levyra.domain.normalizeAnimationSpeed
import com.luc4n3x.levyra.ui.i18n.LevyraL10n
import com.luc4n3x.levyra.ui.i18n.LevyraL10nPack

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun MotionSettings(
    settings: DesktopSettings,
    onUpdate: ((DesktopSettings) -> DesktopSettings) -> Unit
) {
    val craft = LevyraL10n.app(settings.language.tag)
    var customOpen by remember { mutableStateOf(false) }
    val preset = MotionPreset.of(settings.motionSetup())
    val selected = if (settings.animationsEnabled && customOpen) null else preset
    SettingsRow(title = craft["core_animations"], body = craft["visual_craft_motion_presets_subtitle"]) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            FlowRow(
                modifier = Modifier.weight(1f).selectableGroup(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                MotionPreset.entries.forEach { choice ->
                    LevyraChip(
                        label = craft["visual_craft_motion_${choice.name.lowercase()}"],
                        selected = selected == choice,
                        onClick = {
                            customOpen = false
                            onUpdate { it.withMotion(choice.applyTo(it.motionSetup())) }
                        }
                    )
                }
                LevyraChip(
                    label = craft["visual_craft_motion_custom"],
                    selected = selected == null,
                    onClick = {
                        customOpen = true
                        if (!settings.animationsEnabled) onUpdate { it.copy(animationsEnabled = true) }
                    }
                )
            }
            MotionPreview(animated = settings.animationsEnabled, replay = selected to settings.animationSpeed)
        }
    }
    if (selected == null) {
        AnimationSpeedSlider(settings, craft, onUpdate)
        ListEntranceChoice(settings, onUpdate)
    }
}

@Composable
internal fun AnimationSpeedSlider(
    settings: DesktopSettings,
    craft: LevyraL10nPack,
    onUpdate: ((DesktopSettings) -> DesktopSettings) -> Unit
) {
    var preview by remember(settings.animationSpeed) { mutableFloatStateOf(settings.animationSpeed) }
    val title = craft["visual_craft_animation_speed"]
    SettingsRow(title = "$title · ${animationSpeedLabel(preview)}", body = craft["visual_craft_animation_speed_subtitle"]) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            LevyraSlider(
                fraction = (preview - MIN_ANIMATION_SPEED) / (MAX_ANIMATION_SPEED - MIN_ANIMATION_SPEED),
                onFractionChange = { fraction ->
                    preview = normalizeAnimationSpeed(MIN_ANIMATION_SPEED + fraction * (MAX_ANIMATION_SPEED - MIN_ANIMATION_SPEED))
                },
                onChangeFinished = { onUpdate { it.copy(animationSpeed = preview) } },
                activeColor = MaterialTheme.colorScheme.primary,
                description = title,
                keyStep = ANIMATION_SPEED_STEP / (MAX_ANIMATION_SPEED - MIN_ANIMATION_SPEED),
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
            )
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(craft["visual_craft_animation_speed_slower"], style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(craft["visual_craft_animation_speed_faster"], style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun MotionPreview(animated: Boolean, replay: Any?) {
    Box(
        modifier = Modifier
            .size(width = 56.dp, height = 28.dp)
            .background(MaterialTheme.colorScheme.surfaceContainerHigh, CircleShape)
            .padding(4.dp)
    ) {
        if (animated) {
            MovingDot(MaterialTheme.colorScheme.primary, replay)
        } else {
            Box(Modifier.size(20.dp).background(MaterialTheme.colorScheme.outlineVariant, CircleShape))
        }
    }
}

@Composable
private fun MovingDot(color: Color, replay: Any?) {
    val travel = remember { Animatable(0f) }
    LaunchedEffect(replay) {
        repeat(2) {
            travel.animateTo(1f, tween(durationMillis = 900, easing = FastOutSlowInEasing))
            travel.animateTo(0f, tween(durationMillis = 900, easing = FastOutSlowInEasing))
        }
    }
    Box(
        Modifier
            .offset { IntOffset((travel.value * (56 - 8 - 20).dp.toPx()).roundToInt(), 0) }
            .size(20.dp)
            .background(color, CircleShape)
    )
}

private fun DesktopSettings.motionSetup(): MotionSetup = MotionSetup(
    enabled = animationsEnabled,
    speed = animationSpeed,
    listEntrance = ListEntranceStyle.fromStorage(listEntrance),
    listEntranceOnlyFirst = listEntranceOnlyFirst
)

private fun DesktopSettings.withMotion(setup: MotionSetup): DesktopSettings = copy(
    animationsEnabled = setup.enabled,
    animationSpeed = setup.speed,
    listEntrance = setup.listEntrance.storageValue,
    listEntranceOnlyFirst = setup.listEntranceOnlyFirst
)
