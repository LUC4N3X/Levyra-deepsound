package com.luc4n3x.levyra.ui.settings

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.FormatListBulleted
import androidx.compose.material.icons.rounded.Animation
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.LooksOne
import androidx.compose.material.icons.rounded.MotionPhotosOff
import androidx.compose.material.icons.rounded.Spa
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.luc4n3x.levyra.domain.ANIMATION_SPEED_STEPS
import com.luc4n3x.levyra.domain.LevyraInterfaceSettings
import com.luc4n3x.levyra.domain.ListEntranceStyle
import com.luc4n3x.levyra.domain.MAX_ANIMATION_SPEED
import com.luc4n3x.levyra.domain.MIN_ANIMATION_SPEED
import com.luc4n3x.levyra.domain.MotionPreset
import com.luc4n3x.levyra.domain.MotionSetup
import com.luc4n3x.levyra.domain.animationSpeedLabel
import com.luc4n3x.levyra.domain.normalizeAnimationSpeed
import com.luc4n3x.levyra.ui.LocalAnimationsEnabled
import com.luc4n3x.levyra.ui.SettingsChoiceRow
import com.luc4n3x.levyra.ui.SettingsGroupCollector
import com.luc4n3x.levyra.ui.SettingsTile
import com.luc4n3x.levyra.ui.SettingsTileIcon
import com.luc4n3x.levyra.ui.SettingsTileText
import com.luc4n3x.levyra.ui.SettingsToggle
import com.luc4n3x.levyra.ui.components.LevyraSlider
import com.luc4n3x.levyra.ui.i18n.LevyraStrings
import com.luc4n3x.levyra.ui.i18n.VisualCraftCopy
import com.luc4n3x.levyra.ui.i18n.VisualCraftText
import com.luc4n3x.levyra.ui.i18n.visualCraftCopy
import com.luc4n3x.levyra.ui.listEntranceLabel
import com.luc4n3x.levyra.ui.settingsDisclosureSection
import com.luc4n3x.levyra.ui.settingsSelectionColor
import com.luc4n3x.levyra.ui.settingsSelectionContent
import com.luc4n3x.levyra.ui.theme.LevyraHapticAction
import com.luc4n3x.levyra.ui.theme.LevyraMuted
import com.luc4n3x.levyra.ui.theme.LevyraText
import com.luc4n3x.levyra.ui.theme.LocalLevyraHaptics
import com.luc4n3x.levyra.ui.theme.SkinChrome
import kotlin.math.roundToInt

internal val MOTION_CUSTOM_SEARCH_IDS = setOf("design.startup_animation", "design.animation_speed")

internal fun SettingsGroupCollector.motionSettingItems(
    strings: LevyraStrings,
    animationsEnabled: Boolean,
    interfaceSettings: LevyraInterfaceSettings,
    customOpen: Boolean,
    onCustomOpen: (Boolean) -> Unit,
    onAnimations: (Boolean) -> Unit,
    onInterfaceSettings: (LevyraInterfaceSettings) -> Unit
) {
    val craft = strings.visualCraftCopy
    val setup = MotionSetup(
        enabled = animationsEnabled,
        speed = interfaceSettings.animationSpeed,
        listEntrance = interfaceSettings.listEntrance,
        listEntranceOnlyFirst = interfaceSettings.listEntranceOnlyFirst,
        startupAnimation = interfaceSettings.startupAnimation
    )
    val preset = MotionPreset.of(setup)
    standaloneItem {
        MotionPresetCard(
            title = strings.animations,
            craft = craft,
            selected = if (animationsEnabled && customOpen) null else preset,
            animated = animationsEnabled,
            replay = setup.speed,
            onPreset = { chosen ->
                onCustomOpen(false)
                val next = chosen.applyTo(setup)
                if (next != setup.copy(enabled = next.enabled)) {
                    onInterfaceSettings(
                        interfaceSettings.copy(
                            animationSpeed = next.speed,
                            listEntrance = next.listEntrance,
                            listEntranceOnlyFirst = next.listEntranceOnlyFirst,
                            startupAnimation = next.startupAnimation
                        )
                    )
                }
                if (next.enabled != animationsEnabled) onAnimations(next.enabled)
            },
            onCustom = {
                if (!animationsEnabled) onAnimations(true)
                onCustomOpen(true)
            }
        )
    }
    settingsDisclosureSection(
        title = craft[VisualCraftText.MotionCustomize],
        summary = listOf(
            craft[VisualCraftText.AnimationSpeed],
            craft[VisualCraftText.StartupAnimation],
            craft[VisualCraftText.ListAnimation]
        ).joinToString(" · "),
        expanded = customOpen,
        onToggle = { onCustomOpen(!customOpen) },
        rows = buildList {
            add {
                AnimationSpeedRow(craft, interfaceSettings.animationSpeed) { speed ->
                    onInterfaceSettings(interfaceSettings.copy(animationSpeed = speed))
                }
            }
            add {
                SettingsToggle(
                    icon = Icons.Rounded.AutoAwesome,
                    title = craft[VisualCraftText.StartupAnimation],
                    subtitle = craft[VisualCraftText.StartupAnimationSubtitle],
                    checked = interfaceSettings.startupAnimation,
                    onCheckedChange = { onInterfaceSettings(interfaceSettings.copy(startupAnimation = it)) }
                )
            }
            add {
                SettingsChoiceRow(
                    icon = Icons.AutoMirrored.Rounded.FormatListBulleted,
                    title = craft[VisualCraftText.ListAnimation],
                    subtitle = craft[VisualCraftText.ListAnimationSubtitle],
                    options = ListEntranceStyle.entries.map { it.storageValue to listEntranceLabel(it, craft) },
                    selected = interfaceSettings.listEntrance.storageValue,
                    onSelect = { value ->
                        onInterfaceSettings(interfaceSettings.copy(listEntrance = ListEntranceStyle.fromStorage(value)))
                    }
                )
            }
            if (interfaceSettings.listEntrance.custom) add {
                SettingsToggle(
                    icon = Icons.Rounded.LooksOne,
                    title = craft[VisualCraftText.ListAnimationOnlyFirst],
                    subtitle = craft[VisualCraftText.ListAnimationOnlyFirstSubtitle],
                    checked = interfaceSettings.listEntranceOnlyFirst,
                    onCheckedChange = { onInterfaceSettings(interfaceSettings.copy(listEntranceOnlyFirst = it)) }
                )
            }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MotionPresetCard(
    title: String,
    craft: VisualCraftCopy,
    selected: MotionPreset?,
    animated: Boolean,
    replay: Float,
    onPreset: (MotionPreset) -> Unit,
    onCustom: () -> Unit
) {
    val accent = settingsSelectionColor()
    SettingsTile {
        Column(
            modifier = Modifier.padding(start = 14.dp, end = 14.dp, top = 14.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                SettingsTileIcon(icon = Icons.Rounded.Animation, accent = accent)
                SettingsTileText(
                    title = title,
                    subtitle = craft[VisualCraftText.MotionPresetsSubtitle],
                    modifier = Modifier.weight(1f)
                )
                MotionPreview(animated = animated, accent = accent, replay = selected to replay)
            }
            FlowRow(
                modifier = Modifier.fillMaxWidth().selectableGroup(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                MotionPreset.entries.forEach { preset ->
                    MotionPresetPill(
                        label = craft[preset.labelKey],
                        icon = preset.icon,
                        selected = selected == preset,
                        onClick = { onPreset(preset) }
                    )
                }
                MotionPresetPill(
                    label = craft[VisualCraftText.MotionCustom],
                    icon = Icons.Rounded.Tune,
                    selected = selected == null,
                    onClick = onCustom
                )
            }
        }
    }
}

private fun <T> pillSpec(animate: Boolean): AnimationSpec<T> = if (animate) spring() else snap()

@Composable
private fun MotionPresetPill(label: String, icon: ImageVector, selected: Boolean, onClick: () -> Unit) {
    val haptics = LocalLevyraHaptics.current
    val animate = LocalAnimationsEnabled.current
    val corner by animateDpAsState(
        if (selected) 14.dp else 24.dp,
        animationSpec = pillSpec(animate),
        label = "motion-preset-corner"
    )
    val container by animateColorAsState(
        if (selected) settingsSelectionColor() else if (SkinChrome.active) Color.Transparent else LevyraText.copy(alpha = 0.07f),
        animationSpec = pillSpec(animate),
        label = "motion-preset-container"
    )
    val content by animateColorAsState(
        if (selected) settingsSelectionContent() else LevyraText,
        animationSpec = pillSpec(animate),
        label = "motion-preset-content"
    )
    Surface(
        selected = selected,
        onClick = {
            if (!selected) haptics.perform(LevyraHapticAction.Confirm)
            onClick()
        },
        shape = if (SkinChrome.active) SkinChrome.chipShape else RoundedCornerShape(corner),
        color = container,
        contentColor = content,
        border = if (!selected && SkinChrome.active) BorderStroke(1.dp, LevyraText.copy(alpha = 0.18f)) else null,
        modifier = Modifier.heightIn(min = 48.dp).semantics { role = Role.RadioButton }
    ) {
        Row(
            modifier = Modifier.padding(start = 14.dp, end = 16.dp, top = 12.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
            Text(label, fontSize = 14.sp, fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold)
        }
    }
}

@Composable
private fun MotionPreview(animated: Boolean, accent: Color, replay: Any?) {
    Box(
        modifier = Modifier
            .size(width = 64.dp, height = 32.dp)
            .background(LevyraText.copy(alpha = 0.08f), CircleShape)
            .padding(5.dp)
    ) {
        if (animated) MovingDot(accent, replay) else Box(Modifier.size(22.dp).background(LevyraMuted.copy(alpha = 0.5f), CircleShape))
    }
}

@Composable
private fun MovingDot(accent: Color, replay: Any?) {
    val travel = remember { Animatable(0f) }
    LaunchedEffect(replay) {
        repeat(2) {
            travel.animateTo(1f, tween(durationMillis = 900, easing = FastOutSlowInEasing))
            travel.animateTo(0f, tween(durationMillis = 900, easing = FastOutSlowInEasing))
        }
    }
    Box(
        Modifier
            .offset { IntOffset((travel.value * (64 - 10 - 22).dp.toPx()).roundToInt(), 0) }
            .size(22.dp)
            .background(accent, CircleShape)
    )
}

@Composable
private fun AnimationSpeedRow(craft: VisualCraftCopy, speed: Float, onSpeed: (Float) -> Unit) {
    var preview by remember(speed) { mutableFloatStateOf(speed) }
    val accent = settingsSelectionColor()
    val title = craft[VisualCraftText.AnimationSpeed]
    val label = animationSpeedLabel(preview)
    SettingsTile {
        Column(
            modifier = Modifier.padding(start = 14.dp, end = 16.dp, top = 14.dp, bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                SettingsTileIcon(icon = Icons.Rounded.Speed, accent = accent)
                SettingsTileText(
                    title = title,
                    subtitle = craft[VisualCraftText.AnimationSpeedSubtitle],
                    modifier = Modifier.weight(1f)
                )
                Text(label, color = accent, fontSize = 22.sp, fontWeight = FontWeight.Bold)
            }
            LevyraSlider(
                value = preview,
                onValueChange = { preview = it },
                onValueChangeFinished = { onSpeed(normalizeAnimationSpeed(preview)) },
                valueRange = MIN_ANIMATION_SPEED..MAX_ANIMATION_SPEED,
                steps = ANIMATION_SPEED_STEPS,
                colors = SliderDefaults.colors(
                    thumbColor = accent,
                    activeTrackColor = accent,
                    inactiveTrackColor = LevyraText.copy(alpha = 0.14f),
                    activeTickColor = LevyraText.copy(alpha = 0f),
                    inactiveTickColor = LevyraText.copy(alpha = 0f)
                ),
                modifier = Modifier.fillMaxWidth().semantics {
                    contentDescription = title
                    stateDescription = label
                }
            )
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(craft[VisualCraftText.AnimationSpeedSlower], color = LevyraMuted, fontSize = 12.sp)
                Text(craft[VisualCraftText.AnimationSpeedFaster], color = LevyraMuted, fontSize = 12.sp)
            }
        }
    }
}

private val MotionPreset.labelKey: VisualCraftText
    get() = when (this) {
        MotionPreset.Off -> VisualCraftText.MotionOff
        MotionPreset.Calm -> VisualCraftText.MotionCalm
        MotionPreset.Standard -> VisualCraftText.MotionStandard
        MotionPreset.Snappy -> VisualCraftText.MotionSnappy
    }

private val MotionPreset.icon: ImageVector
    get() = when (this) {
        MotionPreset.Off -> Icons.Rounded.MotionPhotosOff
        MotionPreset.Calm -> Icons.Rounded.Spa
        MotionPreset.Standard -> Icons.Rounded.Animation
        MotionPreset.Snappy -> Icons.Rounded.Bolt
    }
