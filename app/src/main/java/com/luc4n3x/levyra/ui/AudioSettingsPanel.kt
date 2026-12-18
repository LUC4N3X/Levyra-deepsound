package com.luc4n3x.levyra.ui

import com.luc4n3x.levyra.ui.components.keyAdjustStep
import com.luc4n3x.levyra.ui.components.levyraKeyAdjustable
import com.luc4n3x.levyra.ui.components.levyraPointerOnly
import com.luc4n3x.levyra.ui.settings.PureDirectSection

import com.luc4n3x.levyra.domain.PlaybackTransitionMode
import com.luc4n3x.levyra.domain.transitionMode
import com.luc4n3x.levyra.ui.i18n.autoMixCopy
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.PI
import com.luc4n3x.levyra.ui.lyrics.rememberLyricsAudioOutputRoute
import com.luc4n3x.levyra.ui.i18n.spectrumCopy
import com.luc4n3x.levyra.ui.i18n.SpectrumText
import com.luc4n3x.levyra.player.LevyraEqualizerExport
import com.luc4n3x.levyra.player.EqualizerExportFormat
import com.luc4n3x.levyra.domain.SpectrumVisualizerStyle
import com.luc4n3x.levyra.data.MAX_LYRICS_OFFSET_MS
import com.luc4n3x.levyra.data.LyricsLatencyProfiles
import androidx.compose.material.icons.rounded.SaveAlt
import kotlinx.coroutines.launch
import androidx.compose.runtime.rememberCoroutineScope
import android.widget.Toast
import androidx.compose.material3.TextButton
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.RadioButton
import androidx.compose.foundation.lazy.rememberLazyListState
import com.luc4n3x.levyra.ui.player.horizontalFadeEdges
import com.luc4n3x.levyra.ui.theme.LevyraIsNocturne
import com.luc4n3x.levyra.ui.theme.LevyraIsPrism

import androidx.compose.ui.graphics.lerp
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.toShape
import androidx.compose.material3.IconButtonDefaults
import com.luc4n3x.levyra.ui.components.LevyraExpressiveIconButton
import com.luc4n3x.levyra.ui.components.levyraExpressiveCorner
import com.luc4n3x.levyra.ui.components.levyraExpressiveToggleCorner
import com.luc4n3x.levyra.ui.components.levyraGroupedListShape
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.ui.text.TextStyle
import androidx.compose.foundation.layout.offset
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.ui.semantics.heading
import com.luc4n3x.levyra.ui.i18n.AudioTabsCopy
import androidx.compose.material.icons.rounded.Check
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.semantics.role
import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.progressSemantics
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.FileOpen
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SurroundSound
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.luc4n3x.levyra.domain.AutoEqCatalog
import com.luc4n3x.levyra.domain.AutoEqCatalogEntry
import com.luc4n3x.levyra.domain.AutoEqImporter
import com.luc4n3x.levyra.domain.HighQualityAudioMode
import com.luc4n3x.levyra.domain.LevyraAudioPresets
import com.luc4n3x.levyra.domain.LevyraAudioSettings
import com.luc4n3x.levyra.domain.PlaybackBufferMode
import com.luc4n3x.levyra.domain.PlaybackBufferSettings
import com.luc4n3x.levyra.domain.OrbitEqualizer
import com.luc4n3x.levyra.domain.ParametricEqualizer
import com.luc4n3x.levyra.domain.ParametricEqProfile
import com.luc4n3x.levyra.domain.AudioOffloadPreference
import com.luc4n3x.levyra.domain.ReplayGainMode
import com.luc4n3x.levyra.domain.Track
import com.luc4n3x.levyra.feature.audio.rememberLevyraAudioOutputState
import com.luc4n3x.levyra.player.equalPowerCrossfade
import com.luc4n3x.levyra.ui.i18n.LocalLevyraStrings
import com.luc4n3x.levyra.ui.i18n.CrossfadeLabCopy
import com.luc4n3x.levyra.ui.i18n.audioTabsCopy
import com.luc4n3x.levyra.ui.i18n.automationCopy
import com.luc4n3x.levyra.ui.i18n.crossfadeLabCopy
import com.luc4n3x.levyra.ui.i18n.localizedAudioPresetLabel
import com.luc4n3x.levyra.ui.i18n.orbitEqCopy
import com.luc4n3x.levyra.ui.i18n.parametricEqCopy
import com.luc4n3x.levyra.ui.i18n.parametricProfileCopy
import com.luc4n3x.levyra.ui.i18n.PlaybackBufferCopy
import com.luc4n3x.levyra.ui.i18n.playbackBufferCopy
import com.luc4n3x.levyra.ui.i18n.replayGainCopy
import com.luc4n3x.levyra.ui.i18n.volumeNormalizationSubtitle
import com.luc4n3x.levyra.ui.i18n.volumeNormalizationTitle
import com.luc4n3x.levyra.ui.theme.LevyraBlack
import com.luc4n3x.levyra.ui.theme.LevyraCyan
import com.luc4n3x.levyra.ui.theme.LevyraMuted
import com.luc4n3x.levyra.ui.theme.LevyraOrange
import com.luc4n3x.levyra.ui.theme.LevyraPanel
import com.luc4n3x.levyra.ui.theme.LevyraText
import com.luc4n3x.levyra.viewmodel.AutoEqCatalogStatus
import com.luc4n3x.levyra.viewmodel.AutoEqCatalogUiState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Locale
import java.text.NumberFormat
import kotlin.math.abs
import kotlin.math.roundToInt

private val PanelShape = RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp)
private val CardShape = RoundedCornerShape(28.dp)
private val ChipShape = RoundedCornerShape(50)
private val AudioSegmentInnerCorner = 8.dp
internal val AudioPanelSurface: Color get() = if (LevyraIsLight) LevyraPanel else Color(0xFF111214)
internal val AudioCardSurface: Color get() = if (LevyraIsLight) LevyraAdaptiveCard else Color(0xFF1C1D21)
internal val AudioTonalSurface: Color get() = if (LevyraIsLight) LevyraCyan.copy(alpha = 0.14f) else lerp(Color(0xFF1C1D21), LevyraCyan, 0.30f)
internal val AudioSelected: Color get() = if (LevyraIsLight) LevyraCyan else lerp(LevyraCyan, Color.White, 0.42f)
private val AudioSegmentGap = 3.dp
private val AudioScrollFade = 28.dp
private val AudioPanelGutter = 20.dp
private val AudioCardGutter = 18.dp
private const val DISABLED_ALPHA = 0.42f
private const val EqualizerBandKeyStep = 5f
private const val CROSSFADE_CURVE_SAMPLE_COUNT = 49
private val EqualizerHandleRadius = 5.dp

private enum class AudioPanelTab { SOUND, PLAYBACK, SMART }

internal class AudioPlaybackExtras(
    val skipSilence: Boolean,
    val onSkipSilence: (Boolean) -> Unit,
    val sponsorBlock: Boolean,
    val onSponsorBlock: (Boolean) -> Unit,
    val skipUnrecoverable: Boolean,
    val onSkipUnrecoverable: (Boolean) -> Unit
)

@Composable
internal fun AudioSettingsPanel(
    selected: String,
    currentTrack: Track?,
    audioSettings: LevyraAudioSettings,
    audioNormalization: Boolean,
    onSelect: (String) -> Unit,
    highQualityAudioMode: HighQualityAudioMode,
    onHighQualityAudioMode: (HighQualityAudioMode) -> Unit,
    onEqualizerEnabled: (Boolean) -> Unit,
    onPreset: (String) -> Unit,
    onBandLevel: (Int, Int) -> Unit,
    onBassBoost: (Int) -> Unit,
    onVirtualizer: (Int) -> Unit,
    onHeadphoneSpatialization: (Boolean) -> Unit = {},
    onPreamp: (Float) -> Unit,
    onLimiter: (Boolean) -> Unit,
    onEnhancedAudio: (Boolean) -> Unit = {},
    onCrossfade: (Int) -> Unit,
    onDjSoft: (Boolean) -> Unit,
    onNormalization: () -> Unit,
    onReplayGain: (Boolean) -> Unit,
    onTempo: (Float) -> Unit,
    onPitch: (Float) -> Unit,
    onGapless: (Boolean) -> Unit,
    onPreloadNextTrack: (Boolean) -> Unit,
    playbackExtras: AudioPlaybackExtras,
    aaudioOutputAvailable: Boolean,
    onAaudioOutput: (Boolean) -> Unit,
    onAudioOffloadPreference: (AudioOffloadPreference) -> Unit = {},
    spectrumVisualizer: SpectrumVisualizerControls? = null,
    autoMix: AutoMixControls? = null,
    onPlaybackBuffer: (PlaybackBufferSettings) -> Unit,
    onResetEqualizer: () -> Unit,
    onApplyAutoEq: (AutoEqImporter.ImportedProfile) -> Unit,
    onSaveAutoEqPreset: (String, AutoEqImporter.ImportedProfile) -> Boolean,
    parametricActions: ParametricProfileActions,
    onApplyParametricAutoEq: (ParametricEqProfile) -> Unit,
    onSaveParametricProfile: (String, ParametricEqProfile) -> Boolean,
    autoEqCatalog: AutoEqCatalogUiState,
    onOpenAutoEqCatalog: () -> Unit,
    onAutoEqCatalogQuery: (String) -> Unit,
    onSelectAutoEqCatalogEntry: (AutoEqCatalogEntry) -> Unit,
    onDismissAutoEqCatalogProfile: () -> Unit,
    onCloseAutoEqCatalog: () -> Unit,
    onReplayGainMode: (ReplayGainMode) -> Unit,
    onReplayGainPreamp: (Float) -> Unit,
    onReplayGainPreventClipping: (Boolean) -> Unit,
    onClose: () -> Unit,
    smartAudioSections: @Composable () -> Unit = {}
) {
    val strings = LocalLevyraStrings.current
    val replayGainCopy = strings.replayGainCopy()
    val automationCopy = strings.automationCopy()
    val parametricCopy = strings.parametricEqCopy()
    val parametricProfileCopy = strings.parametricProfileCopy()
    val outputState = rememberLevyraAudioOutputState()
    val bufferCopy = playbackBufferCopy(strings.code)
    val autoMixCopy = remember(strings.code) { autoMixCopy(strings.code) }
    val blocker = remember { MutableInteractionSource() }
    val equalizerEnabled = audioSettings.equalizerEnabled
    var showAutoEqImport by remember { mutableStateOf(false) }
    val orbitCopy = strings.orbitEqCopy()
    val tabsCopy = remember(strings.code) { audioTabsCopy(strings.code) }
    var panelTab by rememberSaveable { mutableStateOf(AudioPanelTab.SOUND) }
    val orbitActive = audioSettings.parametricEqualizerEnabled &&
        OrbitEqualizer.restore(audioSettings.activeParametricProfile, audioSettings.orbitLayout) != null
    var equalizerMode by rememberSaveable {
        mutableStateOf(activeEqualizerMode(audioSettings.parametricEqualizerEnabled, orbitActive))
    }
    LaunchedEffect(audioSettings.equalizerEnabled, audioSettings.parametricEqualizerEnabled) {
        equalizerMode = syncedEqualizerMode(
            current = equalizerMode,
            equalizerEnabled = audioSettings.equalizerEnabled,
            parametricEnabled = audioSettings.parametricEqualizerEnabled,
            orbitActive = orbitActive
        )
    }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(LevyraBlack.copy(alpha = 0.62f))
            .levyraPointerOnly()
            .clickable(interactionSource = blocker, indication = null) { onClose() },
        contentAlignment = Alignment.BottomCenter
    ) {
        Surface(
            color = AudioPanelSurface,
            shape = PanelShape,
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.94f)
                .navigationBarsPadding()
                .levyraPointerOnly()
                .clickable(interactionSource = blocker, indication = null) {}
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 10.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                AudioPanelHandle()
                AudioPanelHeader(
                    title = strings.audioEngine,
                    volumeLabel = "${outputState.volumePercent}%",
                    closeLabel = strings.close,
                    onClose = onClose
                )
                AudioPanelTabs(
                    selected = panelTab,
                    copy = tabsCopy,
                    onSelect = { panelTab = it }
                )
            }
            val tabListState = remember(panelTab) { LazyListState() }
            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                state = tabListState,
                contentPadding = PaddingValues(start = AudioPanelGutter, end = AudioPanelGutter, top = 12.dp, bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (panelTab == AudioPanelTab.PLAYBACK) {
                item {
                    LevyraOutputHub(
                        output = outputState,
                        track = currentTrack,
                        audioSettings = audioSettings
                    )
                }

                item { AudioSectionLabel(strings.audioSectionQuality) }
                item {
                    AudioQualityRow(
                        selected = selected,
                        labels = listOf(
                            strings.audioQualityAuto to "Auto",
                            strings.audioQualityHigh to "High",
                            strings.audioQualityLow to "Low"
                        ),
                        onSelect = onSelect
                    )
                }
                item {
                    AlternativeAudioCard(
                        title = strings.alternativeAudioTitle,
                        description = strings.alternativeAudioSubtitle,
                        selected = highQualityAudioMode,
                        options = listOf(
                            HighQualityAudioMode.OFF to strings.alternativeAudioOff,
                            HighQualityAudioMode.AUTOMATIC to strings.alternativeAudioAutomatic,
                            HighQualityAudioMode.PREFER_320 to strings.alternativeAudioPrefer320,
                            HighQualityAudioMode.PREFER_LOSSLESS to strings.alternativeAudioPreferLossless
                        ),
                        onSelect = onHighQualityAudioMode
                    )
                }
                }
                if (panelTab == AudioPanelTab.SMART) {
                    item { smartAudioSections() }
                }
                if (panelTab == AudioPanelTab.SOUND) {
                item { AudioSectionLabel(strings.audioSectionEqualizer) }
                item {
                    EqualizerModeSelector(
                        selected = equalizerMode,
                        copy = parametricCopy,
                        orbitLabel = orbitCopy.title,
                        onSelect = { equalizerMode = it }
                    )
                }
                if (equalizerMode == EqualizerEditorMode.GRAPHIC) {
                item {
                    val selectedCustomPreset = audioSettings.customPresets
                        .firstOrNull { it.id == audioSettings.presetId }
                    val customCurve = selectedCustomPreset == null &&
                        audioSettings.presetId == LevyraAudioPresets.FLAT &&
                        audioSettings.bandLevels != LevyraAudioPresets.flatLevels
                    AudioCard {
                        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                            AudioEqualizerSwitchRow(
                                label = strings.equalizer,
                                subtitle = strings.equalizerSubtitle,
                                checked = equalizerEnabled,
                                onCheckedChange = onEqualizerEnabled
                            )
                            AudioCardHeader(
                                title = strings.preset,
                                trailing = when {
                                    selectedCustomPreset != null -> selectedCustomPreset.fallbackLabel
                                    customCurve -> strings.audioPresetCustom
                                    else -> strings.localizedAudioPresetLabel(
                                        audioSettings.presetId,
                                        LevyraAudioPresets.labelFor(audioSettings.presetId)
                                    )
                                }
                            )
                            val presetRow = rememberLazyListState()
                            LazyRow(
                                state = presetRow,
                                modifier = Modifier.horizontalFadeEdges(presetRow.canScrollBackward, presetRow.canScrollForward, AudioScrollFade),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                contentPadding = PaddingValues(end = 4.dp)
                            ) {
                                items(audioSettings.customPresets, key = { "custom:${it.id}" }, contentType = { "AudioSettingsPanel-customPresets" }) { preset ->
                                    AudioPresetChip(
                                        label = preset.fallbackLabel,
                                        selected = audioSettings.presetId == preset.id,
                                        enabled = true,
                                        onClick = { onPreset(preset.id) }
                                    )
                                }
                                items(LevyraAudioPresets.presets, key = { it.id }, contentType = { "AudioSettingsPanel-presets" }) { preset ->
                                    AudioPresetChip(
                                        label = strings.localizedAudioPresetLabel(preset.id, preset.fallbackLabel),
                                        selected = selectedCustomPreset == null &&
                                            !customCurve &&
                                            audioSettings.presetId == preset.id,
                                        enabled = equalizerEnabled,
                                        onClick = { onPreset(preset.id) }
                                    )
                                }
                            }
                            EqualizerCurve(
                                levels = audioSettings.bandLevels,
                                enabled = equalizerEnabled,
                                bandsLabel = strings.audioBands,
                                resetLabel = strings.audioResetEqualizer,
                                onBandLevel = onBandLevel,
                                onReset = onResetEqualizer
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                AudioActionButton(
                                    label = strings.autoEqCatalog,
                                    icon = Icons.Rounded.Headphones,
                                    primary = true,
                                    enabled = equalizerEnabled,
                                    onClick = onOpenAutoEqCatalog
                                )
                                AudioActionButton(
                                    label = strings.autoEqImport,
                                    icon = Icons.Rounded.FileOpen,
                                    primary = false,
                                    enabled = equalizerEnabled,
                                    onClick = { showAutoEqImport = true }
                                )
                                AutoEqExportAction(audioSettings)
                            }
                        }
                    }
                }
                item {
                    AudioSliderRow(
                        title = strings.preamp,
                        valueLabel = decibels(audioSettings.preampDb),
                        value = audioSettings.preampDb,
                        range = -12f..3f,
                        onValue = { onPreamp((it * 2f).roundToInt() / 2f) }
                    )
                }
                item {
                    AudioSliderRow(
                        title = strings.bassBoost,
                        valueLabel = "${audioSettings.bassBoost}%",
                        value = audioSettings.bassBoost.toFloat(),
                        range = 0f..100f,
                        onValue = { onBassBoost(it.roundToInt()) }
                    )
                }
                } else if (equalizerMode == EqualizerEditorMode.ORBIT) {
                    item {
                        OrbitEqualizerCard(
                            enabled = orbitActive,
                            activeProfile = audioSettings.activeParametricProfile,
                            layout = audioSettings.orbitLayout,
                            customProfiles = audioSettings.customParametricProfiles,
                            copy = orbitCopy,
                            savedTitle = parametricProfileCopy.yourProfiles,
                            actions = parametricActions,
                            onSave = onSaveParametricProfile
                        )
                    }
                } else {
                    item {
                        ParametricEqualizerCard(
                            enabled = audioSettings.parametricEqualizerEnabled,
                            activeProfile = audioSettings.activeParametricProfile,
                            customProfiles = audioSettings.customParametricProfiles,
                            copy = parametricCopy,
                            profileCopy = parametricProfileCopy,
                            actions = parametricActions
                        )
                    }
                    item {
                        AudioCard {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                AudioActionButton(
                                    label = strings.autoEqCatalog,
                                    icon = Icons.Rounded.Headphones,
                                    primary = true,
                                    enabled = true,
                                    onClick = onOpenAutoEqCatalog
                                )
                                AudioActionButton(
                                    label = strings.autoEqImport,
                                    icon = Icons.Rounded.FileOpen,
                                    primary = false,
                                    enabled = true,
                                    onClick = { showAutoEqImport = true }
                                )
                                AutoEqExportAction(audioSettings)
                            }
                        }
                    }
                }

                item { AudioSectionLabel(strings.audioSectionSpatial) }
                spatialAudioItems(audioSettings, strings, onHeadphoneSpatialization, onVirtualizer)

                item { AudioSectionLabel(strings.audioSectionEnhancement) }
                item {
                    AudioToggleRow(
                        title = strings.enhancedAudioTitle,
                        subtitle = strings.enhancedAudioSubtitle,
                        checked = audioSettings.enhancedAudioEnabled,
                        onCheckedChange = onEnhancedAudio
                    )
                }

                item { AudioSectionLabel(strings.audioSectionDynamics) }
                item {
                    AudioToggleRow(
                        title = strings.truePeakLimiter,
                        subtitle = strings.truePeakLimiterSubtitle,
                        checked = audioSettings.limiterEnabled,
                        onCheckedChange = onLimiter
                    )
                }
                item {
                    AudioToggleRow(
                        title = volumeNormalizationTitle(strings.code),
                        subtitle = volumeNormalizationSubtitle(strings.code),
                        checked = audioNormalization,
                        onCheckedChange = { onNormalization() }
                    )
                }
                item {
                    AudioToggleRow(
                        title = strings.replayGain,
                        subtitle = replayGainCopy.modeLabel(audioSettings.effectiveReplayGainMode),
                        checked = audioSettings.replayGainActive,
                        onCheckedChange = onReplayGain
                    )
                }
                if (audioSettings.replayGainActive) {
                    item {
                        AudioQualityRow(
                            selected = audioSettings.effectiveReplayGainMode.storageValue,
                            labels = listOf(
                                replayGainCopy.track to ReplayGainMode.TRACK.storageValue,
                                replayGainCopy.album to ReplayGainMode.ALBUM.storageValue,
                                replayGainCopy.smart to ReplayGainMode.SMART.storageValue
                            ),
                            onSelect = { value ->
                                val mode = ReplayGainMode.fromStorage(value, legacyEnabled = true)
                                onReplayGainMode(mode)
                            }
                        )
                    }
                    item {
                        AudioSliderRow(
                            title = "${strings.replayGain} · ${strings.preamp}",
                            valueLabel = decibels(audioSettings.replayGainPreampDb),
                            value = audioSettings.replayGainPreampDb,
                            range = -12f..12f,
                            onValue = { onReplayGainPreamp((it * 2f).roundToInt() / 2f) }
                        )
                    }
                    item {
                        AudioToggleRow(
                            title = "${strings.replayGain} · ${replayGainCopy.clippingProtection}",
                            subtitle = replayGainCopy.peakAware,
                            checked = audioSettings.replayGainPreventClipping,
                            onCheckedChange = onReplayGainPreventClipping
                        )
                    }
                }

                }

                if (panelTab == AudioPanelTab.PLAYBACK) {
                transitionSettingsItems(audioSettings, strings, autoMix, autoMixCopy, onCrossfade, onDjSoft, onGapless)
                item {
                    AudioToggleRow(
                        title = strings.preloadNextTrack,
                        subtitle = strings.preloadNextTrackSubtitle,
                        checked = audioSettings.preloadNextTrack,
                        onCheckedChange = onPreloadNextTrack
                    )
                }
                item {
                    AudioToggleRow(
                        title = strings.skipSilence,
                        subtitle = strings.skipSilenceSubtitle,
                        checked = playbackExtras.skipSilence,
                        onCheckedChange = playbackExtras.onSkipSilence
                    )
                }
                item {
                    AudioToggleRow(
                        title = strings.sponsorBlock,
                        subtitle = strings.sponsorBlockSubtitle,
                        checked = playbackExtras.sponsorBlock,
                        onCheckedChange = playbackExtras.onSponsorBlock
                    )
                }
                item {
                    AudioToggleRow(
                        title = automationCopy.skipUnrecoverable,
                        subtitle = automationCopy.skipUnrecoverableSubtitle,
                        checked = playbackExtras.skipUnrecoverable,
                        onCheckedChange = playbackExtras.onSkipUnrecoverable
                    )
                }
                item { AudioSectionLabel(bufferCopy.title) }
                item {
                    PlaybackBufferModeCard(
                        settings = audioSettings.playbackBuffer,
                        copy = bufferCopy,
                        onSettings = onPlaybackBuffer
                    )
                }
                if (audioSettings.playbackBuffer.mode == PlaybackBufferMode.CUSTOM) {
                    item {
                        PlaybackBufferPresetCard(
                            settings = audioSettings.playbackBuffer,
                            copy = bufferCopy,
                            onSettings = onPlaybackBuffer
                        )
                    }
                    item {
                        PlaybackBufferSlider(
                            title = bufferCopy.minimum,
                            value = audioSettings.playbackBuffer.minBufferSeconds,
                            range = PlaybackBufferSettings.MIN_BUFFER_SECONDS..PlaybackBufferSettings.MAX_MIN_BUFFER_SECONDS,
                            languageCode = strings.code,
                            onValue = { seconds ->
                                onPlaybackBuffer(audioSettings.playbackBuffer.copy(minBufferSeconds = seconds))
                            }
                        )
                    }
                    item {
                        PlaybackBufferSlider(
                            title = bufferCopy.maximum,
                            value = audioSettings.playbackBuffer.maxBufferSeconds,
                            range = audioSettings.playbackBuffer.minBufferSeconds..PlaybackBufferSettings.MAX_BUFFER_SECONDS,
                            languageCode = strings.code,
                            onValue = { seconds ->
                                onPlaybackBuffer(audioSettings.playbackBuffer.copy(maxBufferSeconds = seconds))
                            }
                        )
                    }
                    item {
                        PlaybackBufferSlider(
                            title = bufferCopy.start,
                            value = audioSettings.playbackBuffer.playbackBufferSeconds,
                            range = PlaybackBufferSettings.MIN_THRESHOLD_SECONDS..
                                audioSettings.playbackBuffer.minBufferSeconds.coerceAtMost(PlaybackBufferSettings.MAX_THRESHOLD_SECONDS),
                            languageCode = strings.code,
                            onValue = { seconds ->
                                onPlaybackBuffer(audioSettings.playbackBuffer.copy(playbackBufferSeconds = seconds))
                            }
                        )
                    }
                    item {
                        PlaybackBufferSlider(
                            title = bufferCopy.afterInterruption,
                            value = audioSettings.playbackBuffer.rebufferSeconds,
                            range = PlaybackBufferSettings.MIN_THRESHOLD_SECONDS..
                                audioSettings.playbackBuffer.minBufferSeconds.coerceAtMost(PlaybackBufferSettings.MAX_THRESHOLD_SECONDS),
                            languageCode = strings.code,
                            onValue = { seconds ->
                                onPlaybackBuffer(audioSettings.playbackBuffer.copy(rebufferSeconds = seconds))
                            }
                        )
                    }
                    item {
                        AudioActionButton(
                            label = bufferCopy.restoreAutomatic,
                            icon = Icons.Rounded.RestartAlt,
                            primary = false,
                            enabled = true,
                            onClick = {
                                onPlaybackBuffer(audioSettings.playbackBuffer.copy(mode = PlaybackBufferMode.AUTOMATIC))
                            }
                        )
                    }
                }
                item { PureDirectSection() }
                if (aaudioOutputAvailable) {
                    item {
                        AudioToggleRow(
                            title = strings.audioOutputAaudio,
                            subtitle = strings.audioOutputAaudioSubtitle,
                            checked = audioSettings.aaudioOutputEnabled,
                            onCheckedChange = onAaudioOutput
                        )
                    }
                }
                item {
                    AudioEfficiencyRow(
                        preference = audioSettings.audioOffloadPreference,
                        onPreference = onAudioOffloadPreference
                    )
                }
                spectrumVisualizer?.let { controls ->
                    item { SpectrumVisualizerSection(audioSettings.spectrumVisualizerStyle, controls) }
                }
                item {
                    AudioSliderRow(
                        title = strings.tempo,
                        valueLabel = "${trimAudioSpeed(audioSettings.playbackSpeed)}x",
                        value = audioSettings.playbackSpeed,
                        range = 0.5f..2.0f,
                        step = 0.05f,
                        onValue = { onTempo((it * 100f).roundToInt() / 100f) }
                    )
                }
                item {
                    AudioSliderRow(
                        title = strings.pitch,
                        valueLabel = "${trimAudioSpeed(audioSettings.pitch)}x",
                        value = audioSettings.pitch,
                        range = 0.5f..2.0f,
                        step = 0.05f,
                        onValue = { onPitch((it * 100f).roundToInt() / 100f) }
                    )
                }
                }
                item {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        Surface(
                            color = LevyraCyan,
                            shape = RoundedCornerShape(18.dp),
                            modifier = Modifier
                                .width(136.dp)
                                .heightIn(min = 52.dp)
                                .clickable(onClick = onClose)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(strings.done, color = LevyraBlack, fontSize = 15.sp, fontWeight = FontWeight.Black)
                            }
                        }
                    }
                }
            }
            }
        }
    }

    if (showAutoEqImport) {
        AutoEqImportDialog(
            onDismiss = { showAutoEqImport = false },
            onApply = onApplyAutoEq,
            onSavePreset = onSaveAutoEqPreset,
            onApplyParametric = onApplyParametricAutoEq,
            onSaveParametric = onSaveParametricProfile
        )
    }

    AutoEqCatalogDialogs(
        catalog = autoEqCatalog,
        onApplyAutoEq = onApplyAutoEq,
        onSaveAutoEqPreset = onSaveAutoEqPreset,
        onApplyParametricAutoEq = onApplyParametricAutoEq,
        onSaveParametricProfile = onSaveParametricProfile,
        onDismissProfile = onDismissAutoEqCatalogProfile,
        onQuery = onAutoEqCatalogQuery,
        onSelect = onSelectAutoEqCatalogEntry,
        onRetry = onOpenAutoEqCatalog,
        onClose = onCloseAutoEqCatalog
    )
}

private fun syncedEqualizerMode(
    current: EqualizerEditorMode,
    equalizerEnabled: Boolean,
    parametricEnabled: Boolean,
    orbitActive: Boolean
): EqualizerEditorMode = when {
    parametricEnabled && current == EqualizerEditorMode.GRAPHIC -> activeEqualizerMode(parametricEnabled = true, orbitActive = orbitActive)
    equalizerEnabled -> EqualizerEditorMode.GRAPHIC
    else -> current
}

@Composable
private fun AutoEqCatalogDialogs(
    catalog: AutoEqCatalogUiState,
    onApplyAutoEq: (AutoEqImporter.ImportedProfile) -> Unit,
    onSaveAutoEqPreset: (String, AutoEqImporter.ImportedProfile) -> Boolean,
    onApplyParametricAutoEq: (ParametricEqProfile) -> Unit,
    onSaveParametricProfile: (String, ParametricEqProfile) -> Boolean,
    onDismissProfile: () -> Unit,
    onQuery: (String) -> Unit,
    onSelect: (AutoEqCatalogEntry) -> Unit,
    onRetry: () -> Unit,
    onClose: () -> Unit
) {
    val selection = catalog.selection
    if (selection != null) {
        AutoEqImportDialog(
            initialText = selection.profileText,
            initialPresetName = selection.name,
            catalogDetail = selection.detail,
            onDismiss = onDismissProfile,
            onApply = onApplyAutoEq,
            onSavePreset = onSaveAutoEqPreset,
            onApplyParametric = onApplyParametricAutoEq,
            onSaveParametric = onSaveParametricProfile
        )
    } else if (catalog.visible) {
        AutoEqCatalogDialog(
            state = catalog,
            onQuery = onQuery,
            onSelect = onSelect,
            onRetry = onRetry,
            onDismiss = onClose
        )
    }
}

@Composable
internal fun AutoEqCatalogDialog(
    state: AutoEqCatalogUiState,
    onQuery: (String) -> Unit,
    onSelect: (AutoEqCatalogEntry) -> Unit,
    onRetry: () -> Unit,
    onDismiss: () -> Unit
) {
    val strings = LocalLevyraStrings.current
    var query by rememberSaveable { mutableStateOf(state.query) }
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            color = LevyraPanel,
            shape = CardShape,
            border = BorderStroke(1.dp, LevyraAdaptiveHairline),
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .heightIn(max = 620.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text(
                    strings.autoEqCatalog,
                    color = LevyraText,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = (-0.4).sp
                )
                Text(
                    strings.autoEqCatalogHint,
                    color = LevyraMuted,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium
                )
                OutlinedTextField(
                    value = query,
                    onValueChange = { candidate ->
                        query = candidate.take(AutoEqCatalog.MAX_QUERY_CHARS)
                        onQuery(query)
                    },
                    enabled = state.status == AutoEqCatalogStatus.READY,
                    singleLine = true,
                    placeholder = { Text(strings.autoEqCatalogSearch, color = LevyraMuted, fontSize = 13.sp) },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = LevyraMuted) },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    textStyle = LocalTextStyle.current.copy(fontSize = 14.sp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = LevyraText,
                        unfocusedTextColor = LevyraText,
                        disabledTextColor = LevyraMuted,
                        focusedBorderColor = LevyraCyan.copy(alpha = 0.7f),
                        unfocusedBorderColor = LevyraAdaptiveHairline,
                        disabledBorderColor = LevyraAdaptiveHairline,
                        cursorColor = LevyraCyan
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
                when {
                    state.status == AutoEqCatalogStatus.LOADING -> Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = LevyraCyan)
                        Text(strings.autoEqCatalogLoading, color = LevyraMuted, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                    }
                    state.status == AutoEqCatalogStatus.UNAVAILABLE -> {
                        Text(strings.autoEqCatalogUnavailable, color = LevyraOrange, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        AudioTextAction(label = strings.autoEqCatalogRetry, enabled = true, onClick = onRetry)
                    }
                    state.results.isNotEmpty() -> LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 360.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(state.results, key = { it.key }, contentType = { "AudioSettingsPanel-results" }) { entry ->
                            AutoEqCatalogRow(
                                entry = entry,
                                loading = state.loadingKey == entry.key,
                                failed = state.failedKey == entry.key,
                                enabled = state.loadingKey == null,
                                onClick = { onSelect(entry) }
                            )
                        }
                    }
                    query.isNotBlank() && state.resultsQuery == state.query -> Text(
                        strings.autoEqCatalogEmpty,
                        color = LevyraMuted,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
                Text(
                    strings.autoEqCatalogAttribution,
                    color = LevyraMuted,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium
                )
                AutoEqDialogButton(
                    label = strings.cancel,
                    primary = false,
                    enabled = true,
                    modifier = Modifier.fillMaxWidth(),
                    onClick = onDismiss
                )
            }
        }
    }
}

@Composable
private fun AutoEqCatalogRow(
    entry: AutoEqCatalogEntry,
    loading: Boolean,
    failed: Boolean,
    enabled: Boolean,
    onClick: () -> Unit
) {
    val strings = LocalLevyraStrings.current
    Surface(
        color = AudioCardSurface,
        shape = ChipShape,
        border = BorderStroke(1.dp, LevyraAdaptiveHairline),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    entry.name,
                    color = LevyraText,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    if (failed) strings.autoEqCatalogProfileFailed else "${entry.source} · ${entry.variant}",
                    color = if (failed) LevyraOrange else LevyraMuted,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (loading) {
                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = LevyraCyan)
            }
        }
    }
}

@Composable
private fun AutoEqImportDialog(
    onDismiss: () -> Unit,
    onApply: (AutoEqImporter.ImportedProfile) -> Unit,
    onSavePreset: (String, AutoEqImporter.ImportedProfile) -> Boolean,
    onApplyParametric: (ParametricEqProfile) -> Unit,
    onSaveParametric: (String, ParametricEqProfile) -> Boolean,
    initialText: String = "",
    initialPresetName: String = "",
    catalogDetail: String? = null
) {
    val fromCatalog = catalogDetail != null
    val strings = LocalLevyraStrings.current
    val parametricCopy = strings.parametricEqCopy()
    val context = LocalContext.current
    var rawText by remember(initialText) { mutableStateOf(initialText) }
    var presetName by remember(initialPresetName) { mutableStateOf(initialPresetName.take(ParametricEqualizer.MAX_NAME_CHARS)) }
    var presetNameDirty by remember(initialPresetName) { mutableStateOf(initialPresetName.isNotBlank()) }
    var readError by remember { mutableStateOf<String?>(null) }
    var pendingUris by remember { mutableStateOf<List<Uri>>(emptyList()) }
    var fileRequest by remember { mutableIntStateOf(0) }
    var readingFile by remember { mutableStateOf(false) }
    var saveError by remember { mutableStateOf<String?>(null) }
    var parsed by remember { mutableStateOf<ParsedAutoEqImport>(ParsedAutoEqImport.Empty) }
    var parsedInput by remember { mutableStateOf<String?>(null) }
    val parsing = parsedInput != rawText
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        if (uris.size > LevyraAudioPresets.MAX_CUSTOM_PRESETS) {
            readError = strings.parametricProfileCopy().limitReached
        } else if (uris.isNotEmpty()) {
            readError = null
            saveError = null
            rawText = ""
            readingFile = true
            pendingUris = uris.distinct()
            fileRequest += 1
        }
    }

    fun finishProfile() {
        if (pendingUris.size > 1) {
            rawText = ""
            readError = null
            saveError = null
            readingFile = true
            pendingUris = pendingUris.drop(1)
        } else {
            onDismiss()
        }
    }

    LaunchedEffect(pendingUris.firstOrNull(), fileRequest) {
        val uri = pendingUris.firstOrNull() ?: return@LaunchedEffect
        val outcome = withContext(Dispatchers.IO) { readBoundedAutoEqText(context, uri) }
        readingFile = false
        when (outcome) {
            is AutoEqFileRead.Success -> {
                rawText = outcome.text
                presetName = outcome.name.take(ParametricEqualizer.MAX_NAME_CHARS)
                presetNameDirty = presetName.isNotBlank()
                readError = null
            }
            AutoEqFileRead.TooLarge -> readError = strings.autoEqInputTooLarge
            AutoEqFileRead.Unreadable -> readError = strings.autoEqInvalidProfile
        }
    }

    LaunchedEffect(rawText, initialPresetName, parametricCopy.parametricEq) {
        val input = rawText
        parsed = withContext(Dispatchers.Default) {
            parseAutoEqImport(input, initialPresetName.ifBlank { parametricCopy.parametricEq })
        }
        parsedInput = input
    }
    val profile = parsed.takeIf {
        !readingFile && !parsing && readError == null && (it is ParsedAutoEqImport.Graphic || it is ParsedAutoEqImport.Parametric)
    }
    LaunchedEffect(profile?.name) {
        if (!presetNameDirty) presetName = profile?.name.orEmpty()
    }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            color = LevyraPanel,
            shape = CardShape,
            border = BorderStroke(1.dp, LevyraAdaptiveHairline),
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .heightIn(max = 620.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text(
                    if (fromCatalog) initialPresetName else strings.autoEqImport,
                    color = LevyraText,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = (-0.4).sp
                )
                Text(
                    catalogDetail ?: parametricCopy.importHint,
                    color = LevyraMuted,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium
                )
                if (!fromCatalog) OutlinedTextField(
                    value = rawText,
                    onValueChange = { candidate ->
                        if (candidate.length > AutoEqImporter.MAX_INPUT_CHARS) {
                            readError = strings.autoEqInputTooLarge
                        } else {
                            readError = null
                            rawText = candidate
                        }
                    },
                    placeholder = { Text("GraphicEQ: 20 4.5; 25 4.4; ...", color = LevyraMuted, fontSize = 12.sp) },
                    minLines = 3,
                    maxLines = 6,
                    textStyle = LocalTextStyle.current.copy(fontSize = 13.sp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = LevyraText,
                        unfocusedTextColor = LevyraText,
                        focusedBorderColor = LevyraCyan.copy(alpha = 0.7f),
                        unfocusedBorderColor = LevyraAdaptiveHairline,
                        cursorColor = LevyraCyan
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
                if (!fromCatalog) {
                    AudioTextAction(
                        label = strings.autoEqPickFile,
                        enabled = true,
                        onClick = { picker.launch(AutoEqDocumentMimeTypes) }
                    )
                }

                val errorMessage = saveError ?: readError ?: if (!parsing && parsed is ParsedAutoEqImport.Error) {
                    if ((parsed as ParsedAutoEqImport.Error).tooLarge) {
                        strings.autoEqInputTooLarge
                    } else {
                        strings.autoEqInvalidProfile
                    }
                } else {
                    null
                }
                if (errorMessage != null) {
                    Text(errorMessage, color = LevyraOrange, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                }

                if (profile != null) {
                    when (profile) {
                        is ParsedAutoEqImport.Graphic -> AutoEqProfilePreview(
                            profile = profile.profile,
                            title = if (fromCatalog) strings.audioBands else presetName.ifBlank {
                                profile.profile.name ?: strings.audioPresetCustom
                            }
                        )
                        is ParsedAutoEqImport.Parametric -> ParametricAutoEqProfilePreview(
                            profile = profile.profile,
                            title = if (fromCatalog) parametricCopy.bands else presetName.ifBlank { profile.profile.name },
                            copy = parametricCopy
                        )
                        is ParsedAutoEqImport.Error, ParsedAutoEqImport.Empty -> Unit
                    }
                    OutlinedTextField(
                        value = presetName,
                        onValueChange = {
                            presetNameDirty = true
                            saveError = null
                            presetName = it.take(ParametricEqualizer.MAX_NAME_CHARS)
                        },
                        singleLine = true,
                        label = { Text(strings.autoEqPresetName, color = LevyraMuted, fontSize = 12.sp) },
                        textStyle = LocalTextStyle.current.copy(fontSize = 14.sp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = LevyraText,
                            unfocusedTextColor = LevyraText,
                            focusedBorderColor = LevyraCyan.copy(alpha = 0.7f),
                            unfocusedBorderColor = LevyraAdaptiveHairline,
                            cursorColor = LevyraCyan
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    AutoEqDialogButton(
                        label = strings.autoEqSavePreset,
                        primary = false,
                        enabled = profile != null && presetName.isNotBlank(),
                        modifier = Modifier.weight(1f),
                        onClick = {
                            val saved = when (val value = profile) {
                                is ParsedAutoEqImport.Graphic -> onSavePreset(presetName.trim(), value.profile)
                                is ParsedAutoEqImport.Parametric -> onSaveParametric(presetName.trim(), value.profile)
                                is ParsedAutoEqImport.Error, ParsedAutoEqImport.Empty, null -> false
                            }
                            if (saved) finishProfile() else saveError = strings.parametricProfileCopy().limitReached
                        }
                    )
                    AutoEqDialogButton(
                        label = strings.autoEqApply,
                        primary = true,
                        enabled = profile != null,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            when (val value = profile) {
                                is ParsedAutoEqImport.Graphic -> onApply(value.profile)
                                is ParsedAutoEqImport.Parametric -> onApplyParametric(value.profile)
                                is ParsedAutoEqImport.Error, ParsedAutoEqImport.Empty, null -> Unit
                            }
                            finishProfile()
                        }
                    )
                }
                if (pendingUris.size > 1) {
                    AudioTextAction(
                        label = "${strings.next} · ${pendingUris.size - 1}",
                        enabled = !readingFile,
                        onClick = ::finishProfile
                    )
                }
                AutoEqDialogButton(
                    label = strings.cancel,
                    primary = false,
                    enabled = true,
                    modifier = Modifier.fillMaxWidth(),
                    onClick = onDismiss
                )
            }
        }
    }
}

private sealed interface ParsedAutoEqImport {
    val name: String?

    data object Empty : ParsedAutoEqImport {
        override val name: String? = null
    }

    data class Error(val tooLarge: Boolean) : ParsedAutoEqImport {
        override val name: String? = null
    }

    data class Graphic(val profile: AutoEqImporter.ImportedProfile) : ParsedAutoEqImport {
        override val name: String? get() = profile.name
    }

    data class Parametric(val profile: ParametricEqProfile) : ParsedAutoEqImport {
        override val name: String get() = profile.name
    }
}

private fun parseAutoEqImport(text: String, fallbackName: String): ParsedAutoEqImport {
    if (text.isBlank()) return ParsedAutoEqImport.Empty
    val hasParametricFilters = text.lineSequence().any {
        it.trimStart().removePrefix("\uFEFF").startsWith("Filter", ignoreCase = true)
    }
    return if (hasParametricFilters) {
        when (val result = AutoEqImporter.parseParametric(text, fallbackName)) {
            is AutoEqImporter.ParametricParseResult.Success -> ParsedAutoEqImport.Parametric(result.profile)
            is AutoEqImporter.ParametricParseResult.Error -> ParsedAutoEqImport.Error(
                tooLarge = result.error == AutoEqImporter.ParametricParseError.TOO_LARGE
            )
        }
    } else {
        when (val result = AutoEqImporter.parse(text)) {
            is AutoEqImporter.ParseResult.Success -> ParsedAutoEqImport.Graphic(result.profile)
            is AutoEqImporter.ParseResult.Error -> ParsedAutoEqImport.Error(
                tooLarge = result.error == AutoEqImporter.ParseError.TOO_LARGE
            )
        }
    }
}

@Composable
private fun ParametricAutoEqProfilePreview(
    profile: ParametricEqProfile,
    title: String,
    copy: com.luc4n3x.levyra.ui.i18n.ParametricEqCopy
) {
    Surface(
        color = AudioCardSurface,
        shape = CardShape,
        border = BorderStroke(1.dp, LevyraAdaptiveHairline),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            AudioCardHeader(title = title, trailing = "${copy.bands} · ${profile.bands.size}")
            Text(
                text = "${LocalLevyraStrings.current.preamp} ${decibels(profile.preampDb)}",
                color = LevyraMuted,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold
            )
            profile.bands.take(5).forEachIndexed { index, band ->
                Text(
                    text = "${index + 1} · ${band.filterType.autoEqCode} · ${band.frequencyHz.roundToInt()} Hz · " +
                        "${decibels(band.gainDb)} · Q ${String.format(Locale.US, "%.2f", band.q)}",
                    color = if (band.enabled) LevyraText else LevyraMuted,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (profile.bands.size > 5) {
                Text(
                    text = "+${profile.bands.size - 5}",
                    color = LevyraMuted,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun AutoEqProfilePreview(profile: AutoEqImporter.ImportedProfile, title: String) {
    val strings = LocalLevyraStrings.current
    val bandSummary = remember(profile) {
        LevyraAudioPresets.bandFrequencyLabels.mapIndexed { index, label ->
            "$label Hz ${decibels(profile.bandGainDb.getOrElse(index) { 0f })}"
        }.joinToString(", ")
    }
    Surface(
        color = AudioCardSurface,
        shape = CardShape,
        border = BorderStroke(1.dp, LevyraAdaptiveHairline),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            AudioCardHeader(
                title = title,
                trailing = "${strings.preamp} ${decibels(profile.preampDb)}"
            )
            EqualizerCurvePreview(levels = profile.bandLevels, description = bandSummary)
            if (profile.clamped || profile.interpolated || profile.skippedPoints > 0) {
                Text(
                    strings.autoEqAdjustedNotice,
                    color = LevyraMuted,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium
                )
            }
        }
    }
}

@Composable
private fun AutoEqDialogButton(
    label: String,
    primary: Boolean,
    enabled: Boolean,
    modifier: Modifier,
    onClick: () -> Unit
) {
    Surface(
        color = if (primary) LevyraCyan else LevyraAdaptiveChip,
        shape = ChipShape,
        border = if (primary) null else BorderStroke(1.dp, LevyraAdaptiveHairline),
        modifier = modifier
            .heightIn(min = 48.dp)
            .alpha(if (enabled) 1f else DISABLED_ALPHA)
            .clickable(enabled = enabled, onClick = onClick)
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 8.dp, vertical = 12.dp)) {
            Text(
                label,
                color = if (primary) LevyraBlack else LevyraText,
                fontSize = 13.sp,
                fontWeight = FontWeight.Black,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )
        }
    }
}

private sealed interface AutoEqFileRead {
    data class Success(val text: String, val name: String) : AutoEqFileRead
    data object TooLarge : AutoEqFileRead
    data object Unreadable : AutoEqFileRead
}

private val AutoEqDocumentMimeTypes = arrayOf("text/plain", "application/octet-stream", "*/*")

private fun readBoundedAutoEqText(context: Context, uri: Uri): AutoEqFileRead {
    val limit = AutoEqImporter.MAX_INPUT_CHARS
    return runCatching {
        val name = runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0).orEmpty().substringBeforeLast('.') else ""
            }.orEmpty()
        }.getOrDefault("")
        context.contentResolver.openInputStream(uri)?.buffered()?.use { stream ->
            stream.mark(3)
            val first = stream.read()
            val second = stream.read()
            stream.reset()
            val charset = when {
                first == 0xFF && second == 0xFE -> Charsets.UTF_16LE
                first == 0xFE && second == 0xFF -> Charsets.UTF_16BE
                else -> Charsets.UTF_8
            }
            if (charset != Charsets.UTF_8) stream.skip(2)
            val reader = stream.reader(charset)
            val buffer = CharArray(limit + 1)
            var read = 0
            while (read <= limit) {
                val count = reader.read(buffer, read, buffer.size - read)
                if (count <= 0) break
                read += count
            }
            if (read > limit) AutoEqFileRead.TooLarge else AutoEqFileRead.Success(String(buffer, 0, read), name)
        } ?: AutoEqFileRead.Unreadable
    }.getOrElse { AutoEqFileRead.Unreadable }
}

@Composable
private fun AudioPanelHandle() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(14.dp),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .width(44.dp)
                .height(4.dp)
                .clip(RoundedCornerShape(999.dp))
                .background(LevyraMuted.copy(alpha = 0.5f))
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun AudioPanelHeader(
    title: String,
    volumeLabel: String,
    closeLabel: String,
    onClose: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Box(
            modifier = Modifier
                .size(52.dp)
                .clip(MaterialShapes.Cookie9Sided.toShape())
                .background(LevyraCyan.copy(alpha = 0.2f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Rounded.Equalizer, null, tint = LevyraCyan, modifier = Modifier.size(26.dp))
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, color = LevyraText, fontSize = 26.sp, lineHeight = 30.sp, fontWeight = FontWeight.Black)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier
                        .clip(ChipShape)
                        .background(LevyraCyan.copy(alpha = 0.16f))
                        .padding(horizontal = 8.dp, vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(Icons.Rounded.GraphicEq, null, tint = LevyraCyan, modifier = Modifier.size(14.dp))
                    Text(volumeLabel, color = LevyraCyan, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
        LevyraExpressiveIconButton(
            onClick = onClose,
            modifier = Modifier.size(48.dp),
            colors = IconButtonDefaults.filledTonalIconButtonColors(
                containerColor = AudioCardSurface,
                contentColor = LevyraText
            )
        ) {
            Icon(Icons.Rounded.Close, contentDescription = closeLabel)
        }
    }
}

@Composable
private fun AudioSectionLabel(text: String) {
    val strings = LocalLevyraStrings.current
    val locale = remember(strings.code) { Locale.forLanguageTag(strings.code.replace('_', '-')) }
    val title = remember(text, locale) {
        text.trim().lowercase(locale).replaceFirstChar { character ->
            if (character.isLowerCase()) character.titlecase(locale) else character.toString()
        }
    }
    Text(
        title,
        color = LevyraMuted,
        fontSize = 13.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 0.2.sp,
        modifier = Modifier.padding(top = 14.dp, start = 6.dp, bottom = 2.dp).semantics { heading() }
    )
}

@Composable
private fun AudioPanelTabs(
    selected: AudioPanelTab,
    copy: AudioTabsCopy,
    onSelect: (AudioPanelTab) -> Unit
) {
    val tabs = listOf(
        Triple(AudioPanelTab.SOUND, copy.sound, Icons.Rounded.Tune),
        Triple(AudioPanelTab.PLAYBACK, copy.playback, Icons.Rounded.PlayCircle),
        Triple(AudioPanelTab.SMART, copy.smart, Icons.Rounded.AutoAwesome)
    )
    val animate = LocalAnimationsEnabled.current
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .height(56.dp)
            .clip(CircleShape)
            .background(AudioCardSurface)
            .padding(4.dp)
    ) {
        val segment = maxWidth / tabs.size
        val indicatorOffset by animateDpAsState(
            targetValue = segment * selected.ordinal,
            animationSpec = if (animate) spring(dampingRatio = 0.68f, stiffness = Spring.StiffnessMediumLow) else snap(),
            label = "audio-tab-indicator"
        )
        Box(
            modifier = Modifier
                .offset(x = indicatorOffset)
                .width(segment)
                .fillMaxHeight()
                .clip(CircleShape)
                .background(AudioSelected)
        )
        Row(modifier = Modifier.fillMaxSize().selectableGroup()) {
            tabs.forEach { (tab, label, icon) ->
                val isSelected = selected == tab
                val content = if (isSelected) LevyraBlack else LevyraMuted
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(CircleShape)
                        .selectable(selected = isSelected, role = Role.Tab, onClick = { onSelect(tab) })
                        .padding(horizontal = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(1.dp, Alignment.CenterVertically)
                ) {
                    Icon(icon, contentDescription = null, tint = content, modifier = Modifier.size(16.dp))
                    BasicText(
                        text = label,
                        style = TextStyle(
                            color = content,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        autoSize = TextAutoSize.StepBased(minFontSize = 8.sp, maxFontSize = 13.sp)
                    )
                }
            }
        }
    }
}

@Composable
internal fun AudioCard(content: @Composable () -> Unit) {
    Surface(
        color = AudioCardSurface,
        shape = CardShape,
        modifier = Modifier.fillMaxWidth()
    ) {
        Box(modifier = Modifier.padding(horizontal = AudioCardGutter, vertical = 18.dp)) {
            content()
        }
    }
}

@Composable
private fun AudioExpressiveSwitch(checked: Boolean, onCheckedChange: ((Boolean) -> Unit)?, modifier: Modifier = Modifier) {
    Switch(
        checked = checked,
        onCheckedChange = onCheckedChange,
        thumbContent = if (checked) {
            { Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(SwitchDefaults.IconSize)) }
        } else {
            null
        },
        colors = SwitchDefaults.colors(
            checkedThumbColor = LevyraBlack,
            checkedIconColor = LevyraCyan,
            checkedTrackColor = LevyraCyan,
            uncheckedThumbColor = LevyraMuted,
            uncheckedTrackColor = LevyraAdaptiveTrack,
            uncheckedBorderColor = LevyraMuted.copy(alpha = 0.6f)
        ),
        modifier = modifier
    )
}

@Composable
private fun PlaybackBufferModeCard(
    settings: PlaybackBufferSettings,
    copy: PlaybackBufferCopy,
    onSettings: (PlaybackBufferSettings) -> Unit
) {
    AudioCard {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
                copy.description,
                color = LevyraMuted,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                lineHeight = 18.sp
            )
            AudioQualityRow(
                selected = settings.mode.storageValue,
                labels = listOf(
                    copy.automatic to PlaybackBufferMode.AUTOMATIC.storageValue,
                    copy.custom to PlaybackBufferMode.CUSTOM.storageValue
                ),
                gutter = AudioCardGutter,
                onSelect = { selected ->
                    onSettings(settings.copy(mode = PlaybackBufferMode.fromStorage(selected)))
                }
            )
            Text(
                if (settings.mode == PlaybackBufferMode.AUTOMATIC) copy.automaticDetail else copy.customDetail,
                color = LevyraMuted,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                lineHeight = 17.sp
            )
        }
    }
}

@Composable
private fun PlaybackBufferPresetCard(
    settings: PlaybackBufferSettings,
    copy: PlaybackBufferCopy,
    onSettings: (PlaybackBufferSettings) -> Unit
) {
    AudioCard {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            AudioCardHeader(copy.presets, "")
            val presetRow = rememberLazyListState()
            LazyRow(
                state = presetRow,
                modifier = Modifier.horizontalFadeEdges(presetRow.canScrollBackward, presetRow.canScrollForward, AudioScrollFade),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val presets = listOf(
                    copy.reduced to PlaybackBufferSettings.Reduced,
                    copy.balanced to PlaybackBufferSettings.Balanced,
                    copy.high to PlaybackBufferSettings.High
                )
                items(presets, key = { it.first }, contentType = { "AudioSettingsPanel-presets" }) { (label, preset) ->
                    AudioPresetChip(
                        label = label,
                        selected = settings.normalized() == preset,
                        enabled = true,
                        onClick = { onSettings(preset) }
                    )
                }
            }
        }
    }
}

@Composable
private fun PlaybackBufferSlider(
    title: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    languageCode: String,
    onValue: (Float) -> Unit
) {
    AudioSliderRow(
        title = title,
        valueLabel = "${formatBufferSeconds(value, languageCode)} s",
        value = value,
        range = range,
        minKeyStep = 0.1f,
        onValue = { onValue((it * 10f).roundToInt() / 10f) }
    )
}

@Composable
private fun CrossfadeCurveLab(
    seconds: Int,
    autoMixEnabled: Boolean,
    gaplessEnabled: Boolean,
    copy: CrossfadeLabCopy
) {
    val outgoingColor = LevyraOrange
    val incomingColor = LevyraCyan
    val enabled = gaplessEnabled && seconds > 0
    val samples = remember {
        val outgoing = FloatArray(CROSSFADE_CURVE_SAMPLE_COUNT)
        val incoming = FloatArray(CROSSFADE_CURVE_SAMPLE_COUNT)
        for (index in 0 until CROSSFADE_CURVE_SAMPLE_COUNT) {
            val gains = equalPowerCrossfade(index.toFloat() / (CROSSFADE_CURVE_SAMPLE_COUNT - 1).toFloat())
            outgoing[index] = gains.outgoing
            incoming[index] = gains.incoming
        }
        outgoing to incoming
    }
    val status = when {
        !gaplessEnabled -> copy.gaplessRequired
        seconds <= 0 -> copy.off
        autoMixEnabled -> copy.adaptiveDuration
        else -> copy.fixedDuration
    }

    AudioCard {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier.weight(1f).padding(end = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(copy.title, color = LevyraText, fontSize = 15.sp, fontWeight = FontWeight.Black)
                    Text(
                        "$seconds s · $status",
                        color = LevyraMuted,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Surface(
                    color = LevyraCyan.copy(alpha = 0.13f),
                    shape = ChipShape
                ) {
                    Text(
                        copy.equalPower,
                        color = LevyraCyan,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Black,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                CrossfadeLegend(copy.outgoing, outgoingColor)
                CrossfadeLegend(copy.incoming, incomingColor)
            }

            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(116.dp)
                    .semantics {
                        contentDescription = "${copy.title}: ${copy.equalPower}, $seconds s. $status"
                    }
            ) {
                val horizontalInset = 5.dp.toPx()
                val verticalInset = 7.dp.toPx()
                val graphWidth = (size.width - horizontalInset * 2f).coerceAtLeast(1f)
                val graphHeight = (size.height - verticalInset * 2f).coerceAtLeast(1f)
                val gridColor = LevyraMuted.copy(alpha = if (enabled) 0.18f else 0.10f)
                for (step in 0..4) {
                    val fraction = step / 4f
                    val x = horizontalInset + graphWidth * fraction
                    val y = verticalInset + graphHeight * fraction
                    drawLine(gridColor, Offset(x, verticalInset), Offset(x, size.height - verticalInset), 1f)
                    drawLine(gridColor, Offset(horizontalInset, y), Offset(size.width - horizontalInset, y), 1f)
                }

                val outgoingPath = Path()
                val incomingPath = Path()
                samples.first.indices.forEach { index ->
                    val fraction = index.toFloat() / (samples.first.size - 1).toFloat()
                    val x = horizontalInset + graphWidth * fraction
                    val outgoingY = verticalInset + (1f - samples.first[index]) * graphHeight
                    val incomingY = verticalInset + (1f - samples.second[index]) * graphHeight
                    if (index == 0) {
                        outgoingPath.moveTo(x, outgoingY)
                        incomingPath.moveTo(x, incomingY)
                    } else {
                        outgoingPath.lineTo(x, outgoingY)
                        incomingPath.lineTo(x, incomingY)
                    }
                }
                val alpha = if (enabled) 1f else DISABLED_ALPHA
                drawPath(
                    outgoingPath,
                    outgoingColor.copy(alpha = alpha),
                    style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round)
                )
                drawPath(
                    incomingPath,
                    incomingColor.copy(alpha = alpha),
                    style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round)
                )
            }

            if (gaplessEnabled) {
                Text(
                    copy.sameReleasePolicy,
                    color = LevyraMuted,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    lineHeight = 15.sp
                )
            }
        }
    }
}

@Composable
private fun CrossfadeLegend(label: String, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(modifier = Modifier.size(7.dp).background(color, RoundedCornerShape(50)))
        Text(label, color = LevyraMuted, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun AudioEqualizerSwitchRow(
    label: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .toggleable(value = checked, role = Role.Switch, onValueChange = onCheckedChange)
            .semantics { contentDescription = label },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(label, color = LevyraText, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            Text(
                subtitle,
                color = LevyraMuted,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                lineHeight = 18.sp,
            )
        }
        AudioExpressiveSwitch(checked = checked, onCheckedChange = null)
    }
}

@Composable
internal fun AudioCardHeader(title: String, trailing: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            title,
            color = LevyraText,
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold,
        )
        if (trailing.isNotBlank()) {
            Text(
                trailing,
                color = LevyraCyan,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.End,
                modifier = Modifier
                    .padding(start = 12.dp)
                    .weight(1f, fill = false)
                    .clip(ChipShape)
                    .background(LevyraCyan.copy(alpha = 0.14f))
                    .padding(horizontal = 10.dp, vertical = 4.dp)
            )
        }
    }
}

@Composable
private fun AudioEfficiencyRow(
    preference: AudioOffloadPreference,
    onPreference: (AudioOffloadPreference) -> Unit
) {
    val strings = LocalLevyraStrings.current
    val automatic = preference == AudioOffloadPreference.AUTOMATIC
    val mode = if (automatic) strings.audioEfficiencyAutomatic else strings.audioEfficiencyOff
    AudioToggleRow(
        title = strings.audioEfficiencyTitle,
        subtitle = "$mode · ${strings.audioEfficiencySubtitle}",
        checked = automatic,
        onCheckedChange = { enabled ->
            onPreference(if (enabled) AudioOffloadPreference.AUTOMATIC else AudioOffloadPreference.OFF)
        }
    )
}

@Composable
internal fun AudioToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Surface(
        checked = checked,
        onCheckedChange = onCheckedChange,
        color = AudioCardSurface,
        shape = CardShape,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 64.dp)
                .padding(horizontal = 18.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(title, color = LevyraText, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                if (subtitle.isNotBlank()) {
                    Text(
                        subtitle,
                        color = LevyraMuted,
                        fontSize = 13.sp,
                        lineHeight = 18.sp,
                        fontWeight = FontWeight.Medium,
                    )
                }
            }
            AudioExpressiveSwitch(checked = checked, onCheckedChange = null)
        }
    }
}

@Composable
private fun AudioSliderRow(
    title: String,
    valueLabel: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    icon: Boolean = false,
    step: Float? = null,
    minKeyStep: Float = 0f,
    onValue: (Float) -> Unit
) {
    Surface(
        color = AudioCardSurface,
        shape = CardShape,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (icon) {
                        Icon(Icons.Rounded.SurroundSound, null, tint = LevyraCyan, modifier = Modifier.size(18.dp))
                    }
                    Text(title, color = LevyraText, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                }
                Text(
                    valueLabel,
                    color = LevyraCyan,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Black,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier
                        .clip(ChipShape)
                        .background(LevyraCyan.copy(alpha = 0.14f))
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
            if (step == null) {
                AudioLevelSlider(
                    value = value,
                    range = range,
                    label = title,
                    valueLabel = valueLabel,
                    minKeyStep = minKeyStep,
                    onValue = onValue
                )
            } else {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    AudioStepButton(
                        icon = Icons.Rounded.Remove,
                        contentDescription = "$title −",
                        enabled = value > range.start,
                        onClick = { onValue((value - step).coerceIn(range.start, range.endInclusive)) }
                    )
                    Box(modifier = Modifier.weight(1f)) {
                        AudioLevelSlider(
                            value = value,
                            range = range,
                            label = title,
                            valueLabel = valueLabel,
                            minKeyStep = minKeyStep,
                            onValue = onValue
                        )
                    }
                    AudioStepButton(
                        icon = Icons.Rounded.Add,
                        contentDescription = "$title +",
                        enabled = value < range.endInclusive,
                        onClick = { onValue((value + step).coerceIn(range.start, range.endInclusive)) }
                    )
                }
            }
        }
    }
}

@Composable
private fun AudioStepButton(
    icon: ImageVector,
    contentDescription: String,
    enabled: Boolean,
    onClick: () -> Unit
) {
    IconButton(onClick = onClick, enabled = enabled, modifier = Modifier.size(48.dp)) {
        Icon(
            icon,
            contentDescription = contentDescription,
            tint = if (enabled) LevyraCyan else LevyraMuted.copy(alpha = DISABLED_ALPHA),
            modifier = Modifier.size(22.dp)
        )
    }
}

@Composable
private fun AudioPresetChip(label: String, selected: Boolean, enabled: Boolean, onClick: () -> Unit) {
    val corner = levyraExpressiveToggleCorner(selected, unchecked = 14.dp, checkedCorner = 24.dp, label = "audio-preset-corner")
    Surface(
        selected = selected,
        onClick = onClick,
        enabled = enabled,
        color = if (selected) AudioSelected else LevyraAdaptiveChip,
        contentColor = if (selected) LevyraBlack else LevyraText,
        shape = RoundedCornerShape(corner),
        modifier = Modifier
            .widthIn(max = 240.dp)
            .heightIn(min = 48.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            AnimatedVisibility(visible = selected) {
                Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(16.dp))
            }
            Text(
                label,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
internal fun AudioSegment(
    label: String,
    selected: Boolean,
    first: Boolean,
    last: Boolean,
    showCheck: Boolean = true,
    onClick: () -> Unit
) {
    val interaction = remember { MutableInteractionSource() }
    val outer = 26.dp
    val inner = levyraExpressiveCorner(
        interactionSource = interaction,
        rest = if (selected) outer else AudioSegmentInnerCorner,
        pressed = outer,
        label = "audio-segment-inner"
    )
    Surface(
        selected = selected,
        onClick = onClick,
        interactionSource = interaction,
        color = if (selected) AudioSelected else LevyraAdaptiveChip,
        contentColor = if (selected) LevyraBlack else LevyraText,
        shape = RoundedCornerShape(
            topStart = if (first) outer else inner,
            bottomStart = if (first) outer else inner,
            topEnd = if (last) outer else inner,
            bottomEnd = if (last) outer else inner
        ),
        modifier = Modifier
            .heightIn(min = 52.dp)
            .semantics { role = Role.RadioButton }
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally)
        ) {
            AnimatedVisibility(visible = selected && showCheck) {
                Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(18.dp))
            }
            Text(
                label,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                softWrap = false,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
internal fun AudioSegmentStrip(
    gap: Dp = AudioSegmentGap,
    gutter: Dp = AudioPanelGutter,
    content: @Composable () -> Unit
) {
    BoxWithConstraints(Modifier.fillMaxWidth().recentSearchesBleed(gutter)) {
        val available = constraints.maxWidth - 2 * with(LocalDensity.current) { gutter.roundToPx() }
        val scroll = rememberScrollState()
        Layout(
            content = content,
            modifier = Modifier
                .horizontalFadeEdges(scroll.canScrollBackward, scroll.canScrollForward, AudioScrollFade)
                .horizontalScroll(scroll)
                .padding(horizontal = gutter)
                .selectableGroup()
        ) { measurables, _ ->
            val gapPx = gap.roundToPx()
            val widths = audioSegmentWidths(
                naturalWidths = measurables.map { it.maxIntrinsicWidth(Constraints.Infinity) },
                availableWidth = available,
                gap = gapPx
            )
            val height = measurables.indices.maxOfOrNull { measurables[it].minIntrinsicHeight(widths[it]) } ?: 0
            val placeables = measurables.mapIndexed { index, measurable ->
                measurable.measure(Constraints.fixed(widths[index], height))
            }
            val total = widths.sum() + gapPx * (placeables.size - 1).coerceAtLeast(0)
            layout(total, height) {
                var x = 0
                placeables.forEach { placeable ->
                    placeable.placeRelative(x, 0)
                    x += placeable.width + gapPx
                }
            }
        }
    }
}

internal fun audioSegmentWidths(naturalWidths: List<Int>, availableWidth: Int, gap: Int): List<Int> {
    if (naturalWidths.isEmpty()) return emptyList()
    val used = naturalWidths.sum() + gap * (naturalWidths.size - 1)
    val spare = (availableWidth - used).coerceAtLeast(0)
    val share = spare / naturalWidths.size
    val remainder = spare % naturalWidths.size
    return naturalWidths.mapIndexed { index, width -> width + share + if (index < remainder) 1 else 0 }
}

@Composable
internal fun AudioQualityRow(
    selected: String,
    labels: List<Pair<String, String>>,
    gutter: Dp = AudioPanelGutter,
    onSelect: (String) -> Unit
) {
    AudioSegmentStrip(gutter = gutter) {
        labels.forEachIndexed { index, (label, quality) ->
            AudioSegment(
                label = label,
                selected = selected.equals(quality, ignoreCase = true),
                first = index == 0,
                last = index == labels.lastIndex,
                onClick = { onSelect(quality) }
            )
        }
    }
}

@Composable
private fun AlternativeAudioCard(
    title: String,
    description: String,
    selected: HighQualityAudioMode,
    options: List<Pair<HighQualityAudioMode, String>>,
    onSelect: (HighQualityAudioMode) -> Unit
) {
    AudioCard {
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(title, color = LevyraText, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                Text(
                    description,
                    color = LevyraMuted,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    lineHeight = 18.sp
                )
            }
            Column(
                modifier = Modifier.selectableGroup(),
                verticalArrangement = Arrangement.spacedBy(AudioSegmentGap)
            ) {
                options.forEachIndexed { index, (mode, label) ->
                    val isSelected = mode == selected
                    Surface(
                        color = if (isSelected) LevyraCyan.copy(alpha = 0.2f) else LevyraAdaptiveChip,
                        shape = levyraGroupedListShape(index, options.size),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 56.dp)
                            .selectable(
                                selected = isSelected,
                                role = Role.RadioButton,
                                onClick = { onSelect(mode) }
                            )
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text(
                                label,
                                color = if (isSelected) LevyraCyan else LevyraText,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Box(
                                modifier = Modifier
                                    .size(24.dp)
                                    .clip(CircleShape)
                                    .background(if (isSelected) LevyraCyan else Color.Transparent)
                                    .border(2.dp, if (isSelected) LevyraCyan else LevyraMuted.copy(alpha = 0.6f), CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                if (isSelected) {
                                    Icon(Icons.Rounded.Check, contentDescription = null, tint = LevyraBlack, modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AudioTextAction(label: String, enabled: Boolean, onClick: () -> Unit) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
        Surface(
            color = Color.Transparent,
            shape = ChipShape,
            modifier = Modifier
                .heightIn(min = 48.dp)
                .clickable(enabled = enabled, onClick = onClick)
        ) {
            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
                Text(label, color = LevyraCyan, fontSize = 13.sp, fontWeight = FontWeight.Black)
            }
        }
    }
}

@Composable
private fun EqualizerCurve(
    levels: List<Int>,
    enabled: Boolean,
    bandsLabel: String,
    resetLabel: String,
    onBandLevel: (Int, Int) -> Unit,
    onReset: () -> Unit
) {
    val bandCount = LevyraAudioPresets.bandCount
    val safeLevels = remember(levels) {
        if (levels.size == bandCount) levels else LevyraAudioPresets.flatLevels
    }
    var activeBand by remember { mutableIntStateOf(-1) }
    val handleRadiusPx = with(LocalDensity.current) { EqualizerHandleRadius.toPx() }
    val curveColor = LevyraCyan
    val gridColor = LevyraMuted.copy(alpha = 0.28f)
    val handleFill = LevyraPanel
    val density = LocalDensity.current

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(modifier = Modifier.weight(1f)) {
                AudioCardHeader(
                    title = bandsLabel,
                    trailing = if (activeBand in 0 until bandCount) {
                        "${LevyraAudioPresets.bandFrequencyLabels[activeBand]} Hz · " +
                            decibels(LevyraAudioPresets.bandDb(safeLevels[activeBand]))
                    } else {
                        "±${LevyraAudioPresets.maxBandDb.roundToInt()} dB"
                    }
                )
            }
            IconButton(onClick = onReset, enabled = enabled, modifier = Modifier.size(48.dp)) {
                Icon(
                    Icons.Rounded.RestartAlt,
                    contentDescription = resetLabel,
                    tint = if (enabled) LevyraMuted else LevyraMuted.copy(alpha = DISABLED_ALPHA),
                    modifier = Modifier.size(20.dp)
                )
            }
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(236.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(if (LevyraIsLight) LevyraBlack.copy(alpha = 0.05f) else LevyraBlack.copy(alpha = 0.35f))
                .border(1.dp, LevyraAdaptiveHairline, RoundedCornerShape(20.dp))
                .alpha(if (enabled) 1f else DISABLED_ALPHA)
                .pointerInput(enabled, bandCount) {
                    if (!enabled) return@pointerInput
                    detectTapGestures(
                        onPress = { offset ->
                            val band = bandAt(offset.x, size.width, bandCount)
                            activeBand = band
                            onBandLevel(band, bandLevelAt(offset.y, size.height.toFloat(), handleRadiusPx))
                            tryAwaitRelease()
                            activeBand = -1
                        }
                    )
                }
                .pointerInput(enabled, bandCount) {
                    if (!enabled) return@pointerInput
                    detectDragGestures(
                        onDragStart = { offset -> activeBand = bandAt(offset.x, size.width, bandCount) },
                        onDragEnd = { activeBand = -1 },
                        onDragCancel = { activeBand = -1 }
                    ) { change, _ ->
                        val band = bandAt(change.position.x, size.width, bandCount)
                        activeBand = band
                        onBandLevel(band, bandLevelAt(change.position.y, size.height.toFloat(), handleRadiusPx))
                        change.consume()
                    }
                }
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawEqualizerCurve(
                    levels = safeLevels,
                    curveColor = curveColor,
                    gridColor = gridColor,
                    handleFill = handleFill,
                    activeBand = activeBand,
                    handleRadius = handleRadiusPx,
                    strokeWidth = with(density) { 2.dp.toPx() }
                )
            }
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                val maxDb = LevyraAudioPresets.maxBandDb.roundToInt()
                Column(
                    modifier = Modifier.fillMaxHeight().padding(start = 8.dp, top = 6.dp, bottom = 6.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    listOf("+$maxDb", "0", "−$maxDb").forEach { label ->
                        Text(label, color = LevyraMuted.copy(alpha = 0.8f), fontSize = 9.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                Row(modifier = Modifier.fillMaxSize()) {
                    safeLevels.forEachIndexed { index, level ->
                    val frequency = LevyraAudioPresets.bandFrequencyLabels[index]
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .progressSemantics(level.toFloat(), -100f..100f, 0)
                                .semantics {
                                    contentDescription = "$frequency Hz"
                                    stateDescription = decibels(LevyraAudioPresets.bandDb(level))
                                    if (enabled) {
                                        setProgress { target ->
                                            onBandLevel(index, target.roundToInt())
                                            true
                                        }
                                    }
                                }
                                .levyraKeyAdjustable(
                                    value = level.toFloat(),
                                    step = EqualizerBandKeyStep,
                                    range = -100f..100f,
                                    enabled = enabled,
                                    vertical = true
                                ) { target -> onBandLevel(index, target.roundToInt()) }
                        )
                    }
                }
            }
        }
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            Row(modifier = Modifier.fillMaxWidth()) {
                LevyraAudioPresets.bandFrequencyLabels.forEach { frequency ->
                    Text(
                        frequency,
                        color = LevyraMuted,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
private fun EqualizerCurvePreview(levels: List<Int>, description: String) {
    val handleRadiusPx = with(LocalDensity.current) { 4.dp.toPx() }
    val strokeWidthPx = with(LocalDensity.current) { 2.dp.toPx() }
    val curveColor = LevyraCyan
    val gridColor = LevyraMuted.copy(alpha = 0.28f)
    val handleFill = AudioCardSurface
    Column(
        modifier = Modifier.semantics(mergeDescendants = true) { contentDescription = description },
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(112.dp)
        ) {
            drawEqualizerCurve(
                levels = levels,
                curveColor = curveColor,
                gridColor = gridColor,
                handleFill = handleFill,
                activeBand = -1,
                handleRadius = handleRadiusPx,
                strokeWidth = strokeWidthPx
            )
        }
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            Row(modifier = Modifier.fillMaxWidth()) {
                LevyraAudioPresets.bandFrequencyLabels.forEach { frequency ->
                    Text(
                        frequency,
                        color = LevyraMuted,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
private fun AudioLevelSlider(
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    label: String,
    valueLabel: String,
    minKeyStep: Float,
    onValue: (Float) -> Unit
) {
    val span = (range.endInclusive - range.start).takeIf { it > 0f } ?: 1f
    val bounded = value.coerceIn(range.start, range.endInclusive)
    val origin = 0f.coerceIn(range.start, range.endInclusive)
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val density = LocalDensity.current
    val thumbRadius = with(density) { 9.dp.toPx() }
    val nocturne = LevyraIsNocturne
    val trackHeight = with(density) { (if (nocturne || LevyraIsPrism) 3.dp else 14.dp).toPx() }
    val handleWidth = with(density) { 4.dp.toPx() }
    val handleHeight = with(density) { 36.dp.toPx() }
    val handleGap = with(density) { 5.dp.toPx() }
    val activeColor = LevyraCyan
    val inactiveColor = LevyraAdaptiveTrack
    val ringColor = AudioCardSurface
    fun valueAt(x: Float, width: Int): Float {
        val usable = (width - thumbRadius * 2f).coerceAtLeast(1f)
        val raw = ((x - thumbRadius) / usable).coerceIn(0f, 1f)
        val fraction = if (rtl) 1f - raw else raw
        return range.start + fraction * span
    }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .progressSemantics(bounded, range, 0)
            .semantics {
                contentDescription = label
                stateDescription = valueLabel
                setProgress { target ->
                    onValue(target.coerceIn(range.start, range.endInclusive))
                    true
                }
            }
            .levyraKeyAdjustable(bounded, step = keyAdjustStep(range, minKeyStep), range = range, reversed = rtl, onValue = onValue)
            .pointerInput(range, rtl) {
                detectTapGestures(onTap = { offset -> onValue(valueAt(offset.x, size.width)) })
            }
            .pointerInput(range, rtl) {
                detectHorizontalDragGestures { change, _ ->
                    onValue(valueAt(change.position.x, size.width))
                    change.consume()
                }
            }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val usable = size.width - thumbRadius * 2f
            fun xOf(level: Float): Float {
                val fraction = (level - range.start) / span
                return thumbRadius + usable * if (rtl) 1f - fraction else fraction
            }
            val centerY = size.height / 2f
            val handleX = xOf(bounded)
            val originX = xOf(origin)
            val trackLeft = thumbRadius - trackHeight / 2f
            val trackRight = size.width - thumbRadius + trackHeight / 2f
            val corner = CornerRadius(trackHeight / 2f, trackHeight / 2f)
            fun segment(left: Float, right: Float, color: Color) {
                if (right - left <= 0.5f) return
                drawRoundRect(
                    color = color,
                    topLeft = Offset(left, centerY - trackHeight / 2f),
                    size = Size(right - left, trackHeight),
                    cornerRadius = corner
                )
            }
            segment(trackLeft, handleX - handleGap, inactiveColor)
            segment(handleX + handleGap, trackRight, inactiveColor)
            val originEdge = when {
                origin > range.start -> originX
                rtl -> trackRight
                else -> trackLeft
            }
            if (handleX > originEdge) {
                segment(originEdge, handleX - handleGap, activeColor)
            } else if (handleX < originEdge) {
                segment(handleX + handleGap, originEdge, activeColor)
            }
            if (origin > range.start) {
                drawCircle(ringColor, trackHeight / 5f, Offset(originX, centerY))
            }
            val stopX = if (rtl) trackLeft + trackHeight / 2f else trackRight - trackHeight / 2f
            drawCircle(activeColor, trackHeight / 7f, Offset(stopX, centerY))
            drawRoundRect(
                color = activeColor,
                topLeft = Offset(handleX - handleWidth / 2f, centerY - handleHeight / 2f),
                size = Size(handleWidth, handleHeight),
                cornerRadius = CornerRadius(handleWidth / 2f, handleWidth / 2f)
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun AudioActionButton(
    label: String,
    icon: ImageVector,
    primary: Boolean,
    enabled: Boolean,
    onClick: () -> Unit
) {
    val contentColor = if (primary) LevyraCyan else LevyraText
    Surface(
        onClick = onClick,
        enabled = enabled,
        color = if (primary) LevyraCyan.copy(alpha = 0.14f) else LevyraAdaptiveChip,
        shape = RoundedCornerShape(22.dp),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 60.dp)
            .alpha(if (enabled) 1f else DISABLED_ALPHA)
    ) {
        Row(
            modifier = Modifier.padding(start = 10.dp, end = 12.dp, top = 10.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(MaterialShapes.Cookie4Sided.toShape())
                    .background(contentColor.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = contentColor, modifier = Modifier.size(20.dp))
            }
            Text(
                label,
                color = contentColor,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Icon(
                Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = null,
                tint = contentColor.copy(alpha = 0.7f),
                modifier = Modifier.size(22.dp)
            )
        }
    }
}

private fun bandLevelAt(y: Float, height: Float, handleRadius: Float): Int {
    val half = height / 2f
    val usable = (half - handleRadius * 2f).coerceAtLeast(1f)
    val fraction = 0.5f - ((half - y) / usable) / 2f
    return LevyraAudioPresets.bandLevelFromVerticalFraction(fraction)
}

private fun bandAt(x: Float, width: Int, bandCount: Int): Int {
    if (width <= 0) return 0
    val slot = width.toFloat() / bandCount
    return (x / slot).toInt().coerceIn(0, bandCount - 1)
}

private fun DrawScope.drawEqualizerCurve(
    levels: List<Int>,
    curveColor: Color,
    gridColor: Color,
    handleFill: Color,
    activeBand: Int,
    handleRadius: Float,
    strokeWidth: Float
) {
    val slot = size.width / levels.size
    val zeroY = size.height / 2f
    val amplitude = size.height / 2f - handleRadius * 2f
    val guideColor = gridColor.copy(alpha = gridColor.alpha * 0.45f)
    val dash = PathEffect.dashPathEffect(floatArrayOf(strokeWidth * 2f, strokeWidth * 3f))
    EQUALIZER_GRID_FRACTIONS.forEach { fraction ->
        val y = zeroY - fraction * amplitude
        drawLine(guideColor, Offset(0f, y), Offset(size.width, y), strokeWidth = strokeWidth / 2f, pathEffect = dash)
    }
    repeat(levels.size) { index ->
        val x = slot * index + slot / 2f
        drawLine(guideColor, Offset(x, handleRadius), Offset(x, size.height - handleRadius), strokeWidth = strokeWidth / 2f)
    }
    drawLine(gridColor, Offset(0f, zeroY), Offset(size.width, zeroY), strokeWidth = strokeWidth / 2f)

    val points = levels.mapIndexed { index, level ->
        val x = slot * index + slot / 2f
        val y = zeroY - level / 100f * amplitude
        Offset(x, y)
    }
    val curve = Path().apply {
        moveTo(points.first().x, points.first().y)
        for (index in 0 until points.size - 1) {
            val current = points[index]
            val next = points[index + 1]
            val midX = (current.x + next.x) / 2f
            cubicTo(midX, current.y, midX, next.y, next.x, next.y)
        }
    }
    val fill = Path().apply {
        addPath(curve)
        lineTo(points.last().x, zeroY)
        lineTo(points.first().x, zeroY)
        close()
    }
    drawPath(
        path = fill,
        brush = Brush.verticalGradient(
            0f to curveColor.copy(alpha = 0.30f),
            0.5f to curveColor.copy(alpha = 0.05f),
            1f to curveColor.copy(alpha = 0.30f)
        )
    )
    drawPath(path = curve, color = curveColor.copy(alpha = 0.22f), style = Stroke(width = strokeWidth * 4f, cap = StrokeCap.Round))
    drawPath(path = curve, color = curveColor, style = Stroke(width = strokeWidth, cap = StrokeCap.Round))
    points.forEachIndexed { index, point ->
        if (index == activeBand) drawCircle(curveColor.copy(alpha = 0.22f), handleRadius * 2.6f, point)
        drawCircle(handleFill, handleRadius + strokeWidth, point)
        drawCircle(curveColor, if (index == activeBand) handleRadius * 1.25f else handleRadius, point)
    }
}

private val EQUALIZER_GRID_FRACTIONS = floatArrayOf(-1f, -0.5f, 0.5f, 1f)

private fun decibels(value: Float): String = String.format(Locale.US, "%+.1f dB", value)

private fun trimAudioSpeed(value: Float): String {
    val rounded = (value * 100f).roundToInt() / 100f
    return if (abs(rounded - rounded.roundToInt()) < 0.005f) {
        rounded.roundToInt().toString()
    } else {
        String.format(Locale.US, "%.2f", rounded).trimEnd('0').trimEnd('.')
    }
}

private fun formatBufferSeconds(value: Float, languageCode: String): String =
    NumberFormat.getNumberInstance(Locale.forLanguageTag(languageCode)).apply {
        minimumFractionDigits = 0
        maximumFractionDigits = 1
    }.format(value.toDouble())

internal class SpectrumVisualizerControls(
    val latencyProfiles: LyricsLatencyProfiles,
    val onStyle: (SpectrumVisualizerStyle) -> Unit,
    val onAdjustLatency: (String?, Boolean, Long) -> Unit
)

@Composable
private fun SpectrumVisualizerSection(style: SpectrumVisualizerStyle, controls: SpectrumVisualizerControls) {
    val copy = LocalLevyraStrings.current.spectrumCopy
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        AudioCard {
            Column(modifier = Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(copy[SpectrumText.Title], color = LevyraText, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                Text(copy[SpectrumText.Subtitle], color = LevyraMuted, fontSize = 13.sp, lineHeight = 18.sp)
                SpectrumVisualizerStyle.entries.forEach { option ->
                    SpectrumStyleRow(
                        style = option,
                        title = copy[spectrumTitleKey(option)],
                        description = copy[spectrumDescriptionKey(option)],
                        selected = option == style,
                        onClick = { controls.onStyle(option) }
                    )
                }
            }
        }
        if (style.enabled) SpectrumLatencyCard(controls)
    }
}

private fun spectrumTitleKey(style: SpectrumVisualizerStyle): SpectrumText = when (style) {
    SpectrumVisualizerStyle.OFF -> SpectrumText.Off
    SpectrumVisualizerStyle.BARS -> SpectrumText.Bars
    SpectrumVisualizerStyle.MIRROR -> SpectrumText.Mirror
    SpectrumVisualizerStyle.LED -> SpectrumText.Led
    SpectrumVisualizerStyle.CURVE -> SpectrumText.Curve
    SpectrumVisualizerStyle.ANALYZER -> SpectrumText.Analyzer
    SpectrumVisualizerStyle.SPECTROGRAM -> SpectrumText.Spectrogram
    SpectrumVisualizerStyle.OSCILLOSCOPE -> SpectrumText.Oscilloscope
}

private fun spectrumDescriptionKey(style: SpectrumVisualizerStyle): SpectrumText = when (style) {
    SpectrumVisualizerStyle.OFF -> SpectrumText.OffDesc
    SpectrumVisualizerStyle.BARS -> SpectrumText.BarsDesc
    SpectrumVisualizerStyle.MIRROR -> SpectrumText.MirrorDesc
    SpectrumVisualizerStyle.LED -> SpectrumText.LedDesc
    SpectrumVisualizerStyle.CURVE -> SpectrumText.CurveDesc
    SpectrumVisualizerStyle.ANALYZER -> SpectrumText.AnalyzerDesc
    SpectrumVisualizerStyle.SPECTROGRAM -> SpectrumText.SpectrogramDesc
    SpectrumVisualizerStyle.OSCILLOSCOPE -> SpectrumText.OscilloscopeDesc
}

@Composable
private fun SpectrumStyleRow(
    style: SpectrumVisualizerStyle,
    title: String,
    description: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .heightIn(min = 56.dp)
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        SpectrumStylePreview(
            style = style,
            modifier = Modifier
                .size(width = 54.dp, height = 32.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(LevyraBlack.copy(alpha = if (LevyraIsLight) 0.08f else 0.35f))
        )
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, color = LevyraText, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            Text(description, color = LevyraMuted, fontSize = 12.sp, lineHeight = 16.sp)
        }
        RadioButton(
            selected = selected,
            onClick = null,
            colors = RadioButtonDefaults.colors(selectedColor = LevyraCyan, unselectedColor = LevyraMuted)
        )
    }
}

private val SpectrumPreviewLevels = floatArrayOf(0.42f, 0.78f, 0.95f, 0.72f, 0.58f, 0.82f, 0.5f, 0.38f, 0.62f, 0.33f, 0.46f, 0.24f)

@Composable
private fun SpectrumStylePreview(style: SpectrumVisualizerStyle, modifier: Modifier) {
    val accent = LevyraCyan
    val muted = LevyraMuted
    Canvas(modifier.padding(horizontal = 6.dp, vertical = 5.dp)) {
        drawSpectrumPreview(style, accent, muted)
    }
}

private fun DrawScope.drawSpectrumPreview(style: SpectrumVisualizerStyle, accent: Color, muted: Color) {
    val count = SpectrumPreviewLevels.size
    val slot = size.width / count
    when (style) {
        SpectrumVisualizerStyle.OFF ->
            drawLine(muted, Offset(0f, size.height / 2f), Offset(size.width, size.height / 2f), strokeWidth = 2.dp.toPx())
        SpectrumVisualizerStyle.BARS, SpectrumVisualizerStyle.ANALYZER -> {
            if (style == SpectrumVisualizerStyle.ANALYZER) {
                for (line in 1..2) {
                    val y = size.height * line / 3f
                    drawLine(muted.copy(alpha = 0.45f), Offset(0f, y), Offset(size.width, y), strokeWidth = 1f)
                }
            }
            SpectrumPreviewLevels.forEachIndexed { index, level ->
                val height = level * size.height
                drawRect(accent, Offset(index * slot + slot * 0.15f, size.height - height), Size(slot * 0.7f, height))
            }
        }
        SpectrumVisualizerStyle.MIRROR -> SpectrumPreviewLevels.forEachIndexed { index, level ->
            val half = level * size.height / 2f
            drawRect(accent, Offset(index * slot + slot * 0.15f, size.height / 2f - half), Size(slot * 0.7f, half * 2f))
        }
        SpectrumVisualizerStyle.LED -> SpectrumPreviewLevels.forEachIndexed { index, level ->
            val cells = 6
            val cell = size.height / cells
            for (row in 0 until cells) {
                drawRect(
                    if (row < (level * cells).toInt()) accent else muted.copy(alpha = 0.25f),
                    Offset(index * slot + slot * 0.15f, size.height - (row + 1) * cell + cell * 0.2f),
                    Size(slot * 0.7f, cell * 0.6f)
                )
            }
        }
        SpectrumVisualizerStyle.CURVE -> {
            val path = Path()
            SpectrumPreviewLevels.forEachIndexed { index, level ->
                val x = index * size.width / (count - 1)
                val y = size.height - level * size.height
                if (index == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            drawPath(path, accent, style = Stroke(width = 2.dp.toPx()))
        }
        SpectrumVisualizerStyle.SPECTROGRAM -> {
            val rows = 5
            SpectrumPreviewLevels.forEachIndexed { index, level ->
                for (row in 0 until rows) {
                    drawRect(
                        accent.copy(alpha = (level - row * 0.14f).coerceIn(0.08f, 1f)),
                        Offset(index * slot, size.height - (row + 1) * size.height / rows),
                        Size(slot, size.height / rows)
                    )
                }
            }
        }
        SpectrumVisualizerStyle.OSCILLOSCOPE -> {
            val path = Path()
            val steps = 48
            for (step in 0..steps) {
                val x = size.width * step / steps
                val phase = step / steps.toFloat() * 4f * PI.toFloat()
                val y = size.height / 2f - sin(phase) * size.height * 0.38f * (0.6f + 0.4f * cos(phase / 2f))
                if (step == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            drawPath(path, accent, style = Stroke(width = 2.dp.toPx()))
        }
    }
}

@Composable
private fun SpectrumLatencyCard(controls: SpectrumVisualizerControls) {
    val copy = LocalLevyraStrings.current.spectrumCopy
    val route = rememberLyricsAudioOutputRoute()
    val routeKey = route?.stableKey
    val bluetooth = route?.bluetooth == true
    val offsetMs = controls.latencyProfiles.resolve(routeKey, bluetooth)
    val label = when {
        offsetMs > 0L -> "+$offsetMs ms"
        offsetMs < 0L -> "−${-offsetMs} ms"
        else -> "0 ms"
    }
    AudioCard {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(copy[SpectrumText.Latency], color = LevyraText, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                Text(label, color = LevyraCyan, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                Text(copy[SpectrumText.LatencyDesc], color = LevyraMuted, fontSize = 12.sp, lineHeight = 16.sp)
                if (offsetMs != 0L) {
                    AudioTextAction(label = copy[SpectrumText.Reset], enabled = true) {
                        controls.onAdjustLatency(routeKey, bluetooth, -offsetMs)
                    }
                }
            }
            AudioStepButton(
                icon = Icons.Rounded.Remove,
                contentDescription = copy[SpectrumText.Earlier],
                enabled = offsetMs > -MAX_LYRICS_OFFSET_MS,
                onClick = { controls.onAdjustLatency(routeKey, bluetooth, -SPECTRUM_LATENCY_STEP_MS) }
            )
            AudioStepButton(
                icon = Icons.Rounded.Add,
                contentDescription = copy[SpectrumText.Later],
                enabled = offsetMs < MAX_LYRICS_OFFSET_MS,
                onClick = { controls.onAdjustLatency(routeKey, bluetooth, SPECTRUM_LATENCY_STEP_MS) }
            )
        }
    }
}

private const val SPECTRUM_LATENCY_STEP_MS = 10L

@Composable
private fun AutoEqExportAction(audioSettings: LevyraAudioSettings) {
    val strings = LocalLevyraStrings.current
    val copy = strings.spectrumCopy
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var choosing by remember { mutableStateOf(false) }
    var pendingFormat by rememberSaveable { mutableStateOf<EqualizerExportFormat?>(null) }
    val profileName = audioSettings.activeParametricProfile
        ?.takeIf { audioSettings.parametricEqualizerEnabled }
        ?.name
        ?: EQUALIZER_EXPORT_DEFAULT_NAME
    val exportable = remember(audioSettings, profileName) {
        LevyraEqualizerExport.currentProfile(audioSettings, profileName) != null
    }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/plain")) { uri ->
        val format = pendingFormat
        pendingFormat = null
        if (uri == null || format == null) return@rememberLauncherForActivityResult
        val profile = LevyraEqualizerExport.currentProfile(audioSettings, profileName)
            ?: return@rememberLauncherForActivityResult
        val text = LevyraEqualizerExport.render(profile, format)
        scope.launch {
            val written = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openOutputStream(uri, "wt")?.use { stream ->
                        stream.write(text.toByteArray(Charsets.UTF_8))
                    } != null
                }.getOrDefault(false)
            }
            Toast.makeText(
                context,
                if (written) copy[SpectrumText.Exported] else copy[SpectrumText.ExportFailed],
                Toast.LENGTH_SHORT
            ).show()
        }
    }
    AudioActionButton(
        label = copy[SpectrumText.ExportTitle],
        icon = Icons.Rounded.SaveAlt,
        primary = false,
        enabled = exportable,
        onClick = { choosing = true }
    )
    if (choosing) {
        AlertDialog(
            onDismissRequest = { choosing = false },
            title = { Text(copy[SpectrumText.ExportTitle]) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(copy[SpectrumText.ExportSubtitle], color = LevyraMuted, fontSize = 13.sp)
                    EqualizerExportFormat.entries.forEach { format ->
                        val graphic = format == EqualizerExportFormat.GRAPHIC_EQ
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .clickable(role = Role.Button) {
                                    choosing = false
                                    pendingFormat = format
                                    launcher.launch(LevyraEqualizerExport.fileName(profileName, format))
                                }
                                .padding(horizontal = 12.dp, vertical = 10.dp)
                        ) {
                            Text(
                                copy[if (graphic) SpectrumText.ExportGraphic else SpectrumText.ExportParametric],
                                color = LevyraText,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 15.sp
                            )
                            Text(
                                copy[if (graphic) SpectrumText.ExportGraphicDesc else SpectrumText.ExportParametricDesc],
                                color = LevyraMuted,
                                fontSize = 12.sp
                            )
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { choosing = false }) { Text(strings.cancel) }
            }
        )
    }
}

private const val EQUALIZER_EXPORT_DEFAULT_NAME = "Levyra EQ"

private fun LazyListScope.transitionSettingsItems(
    audioSettings: LevyraAudioSettings,
    strings: com.luc4n3x.levyra.ui.i18n.LevyraStrings,
    autoMix: AutoMixControls?,
    autoMixCopy: com.luc4n3x.levyra.ui.i18n.AutoMixCopy,
    onCrossfade: (Int) -> Unit,
    onDjSoft: (Boolean) -> Unit,
    onGapless: (Boolean) -> Unit
) {
    item { AudioSectionLabel(autoMix?.let { autoMixCopy.transitions } ?: strings.audioSectionPlayback) }
    autoMix?.let { controls -> autoMixTransitionItems(audioSettings, autoMixCopy, controls) }
    if (autoMix == null || audioSettings.transitionMode == PlaybackTransitionMode.CROSSFADE) {
        item {
            AudioSliderRow(
                title = strings.crossfade,
                valueLabel = "${audioSettings.crossfadeSeconds}s",
                value = audioSettings.crossfadeSeconds.toFloat(),
                range = if (autoMix == null) 0f..12f else 1f..12f,
                minKeyStep = 1f,
                onValue = { onCrossfade(it.roundToInt()) }
            )
        }
        item {
            CrossfadeCurveLab(
                seconds = audioSettings.crossfadeSeconds,
                autoMixEnabled = audioSettings.djSoftMode,
                gaplessEnabled = audioSettings.gaplessEnabled,
                copy = crossfadeLabCopy(strings.code)
            )
        }
        item {
            AudioToggleRow(
                title = strings.djSoft,
                subtitle = "${strings.crossfade} ${audioSettings.crossfadeSeconds}s",
                checked = audioSettings.djSoftMode,
                onCheckedChange = onDjSoft
            )
        }
    }
    if (autoMix == null) {
        item {
            AudioToggleRow(
                title = strings.gapless,
                subtitle = "",
                checked = audioSettings.gaplessEnabled,
                onCheckedChange = onGapless
            )
        }
    } else {
        item { AudioSectionLabel(strings.audioSectionPlayback) }
    }
}

private fun LazyListScope.spatialAudioItems(
    audioSettings: LevyraAudioSettings,
    strings: com.luc4n3x.levyra.ui.i18n.LevyraStrings,
    onHeadphoneSpatialization: (Boolean) -> Unit,
    onVirtualizer: (Int) -> Unit
) {
    item {
        AudioToggleRow(
            title = com.luc4n3x.levyra.ui.i18n.HeadphoneAudioStrings.title(strings.code),
            subtitle = com.luc4n3x.levyra.ui.i18n.HeadphoneAudioStrings.subtitle(strings.code),
            checked = audioSettings.headphoneSpatializationEnabled,
            onCheckedChange = onHeadphoneSpatialization
        )
    }
    if (audioSettings.headphoneSpatializationEnabled) return
    item {
        AudioSliderRow(
            title = strings.virtualizer,
            valueLabel = "${audioSettings.virtualizer}%",
            value = audioSettings.virtualizer.toFloat(),
            range = 0f..100f,
            icon = true,
            onValue = { onVirtualizer(it.roundToInt()) }
        )
    }
}
