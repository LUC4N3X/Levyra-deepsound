package com.luc4n3x.levyra.ui

import android.text.format.Formatter
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.luc4n3x.levyra.automix.plan.MixIntensity
import com.luc4n3x.levyra.domain.LevyraAudioSettings
import com.luc4n3x.levyra.domain.PlaybackTransitionMode
import com.luc4n3x.levyra.domain.transitionMode
import com.luc4n3x.levyra.player.automix.AutoMixAnalysisStore
import com.luc4n3x.levyra.player.automix.AutoMixModelState
import com.luc4n3x.levyra.player.automix.AutoMixNeural
import com.luc4n3x.levyra.ui.i18n.AutoMixBetaLabel
import com.luc4n3x.levyra.ui.i18n.AutoMixCopy
import com.luc4n3x.levyra.ui.i18n.AutoMixLabel
import com.luc4n3x.levyra.ui.i18n.AutoMixSmartLoopLabel
import com.luc4n3x.levyra.ui.i18n.AutoMixStudioLabel
import com.luc4n3x.levyra.ui.theme.LevyraMuted
import com.luc4n3x.levyra.ui.theme.LevyraText
import com.luc4n3x.levyra.viewmodel.LevyraViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal class AutoMixControls(
    val onTransitionMode: (PlaybackTransitionMode) -> Unit,
    val onAutomatic: (Boolean) -> Unit,
    val onIntensity: (MixIntensity) -> Unit,
    val onSmartLoop: (Boolean) -> Unit,
    val onHarmonic: (Boolean) -> Unit,
    val onRefreshModel: () -> Unit,
    val onDownloadModel: () -> Unit,
    val onCancelModelDownload: () -> Unit,
    val onDeleteModel: () -> Unit,
    val onClearAnalysis: (onCleared: () -> Unit) -> Unit,
    val onOpenStudio: () -> Unit
)

@Composable
internal fun rememberAutoMixControls(viewModel: LevyraViewModel): AutoMixControls = remember(viewModel) {
    AutoMixControls(
        onTransitionMode = viewModel::setTransitionMode,
        onAutomatic = viewModel::setAutoMixAutomatic,
        onIntensity = viewModel::setAutoMixIntensity,
        onSmartLoop = viewModel::setAutoMixSmartLoop,
        onHarmonic = viewModel::setAutoMixHarmonic,
        onRefreshModel = viewModel::refreshAutoMixModel,
        onDownloadModel = viewModel::downloadAutoMixModel,
        onCancelModelDownload = viewModel::cancelAutoMixModelDownload,
        onDeleteModel = viewModel::deleteAutoMixModel,
        onClearAnalysis = viewModel::clearAutoMixAnalysis,
        onOpenStudio = viewModel::openAutoMixStudio
    )
}

internal fun LazyListScope.autoMixTransitionItems(
    settings: LevyraAudioSettings,
    copy: AutoMixCopy,
    controls: AutoMixControls
) {
    val mode = settings.transitionMode
    item {
        AudioQualityRow(
            selected = mode.name,
            labels = listOf(
                copy.off to PlaybackTransitionMode.OFF.name,
                copy.gapless to PlaybackTransitionMode.GAPLESS.name,
                copy.crossfade to PlaybackTransitionMode.CROSSFADE.name,
                AutoMixLabel to PlaybackTransitionMode.AUTOMIX.name
            ),
            onSelect = { controls.onTransitionMode(PlaybackTransitionMode.valueOf(it)) }
        )
    }
    if (mode != PlaybackTransitionMode.AUTOMIX) return
    item {
        AudioCard {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                AudioCardHeader(title = AutoMixLabel, trailing = AutoMixBetaLabel)
                Text(copy.description, color = LevyraMuted, fontSize = 13.sp, lineHeight = 18.sp, fontWeight = FontWeight.Medium)
            }
        }
    }
    item {
        AudioToggleRow(
            title = copy.automatic,
            subtitle = copy.automaticDetail,
            checked = settings.autoMixAutomatic,
            onCheckedChange = controls.onAutomatic
        )
    }
    item {
        AudioCard {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(copy.intensity, color = LevyraText, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                AudioQualityRow(
                    selected = settings.autoMixIntensity.name,
                    labels = listOf(
                        copy.subtle to MixIntensity.SUBTLE.name,
                        copy.balanced to MixIntensity.BALANCED.name,
                        copy.club to MixIntensity.CLUB.name
                    ),
                    gutter = 0.dp,
                    onSelect = { controls.onIntensity(MixIntensity.valueOf(it)) }
                )
            }
        }
    }
    item {
        AudioToggleRow(
            title = AutoMixSmartLoopLabel,
            subtitle = copy.smartLoopDetail,
            checked = settings.autoMixSmartLoop,
            onCheckedChange = controls.onSmartLoop
        )
    }
    item {
        AudioToggleRow(
            title = copy.harmonic,
            subtitle = copy.harmonicDetail,
            checked = settings.autoMixHarmonic,
            onCheckedChange = controls.onHarmonic
        )
    }
    item { AutoMixModelCard(copy, controls) }
    item { AutoMixAnalysisCard(copy, controls) }
    item {
        AudioActionButton(
            label = AutoMixStudioLabel,
            icon = Icons.Rounded.GraphicEq,
            primary = true,
            enabled = true,
            onClick = controls.onOpenStudio
        )
    }
}

@Composable
private fun AutoMixModelCard(copy: AutoMixCopy, controls: AutoMixControls) {
    val context = LocalContext.current
    val state by AutoMixNeural.state.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { controls.onRefreshModel() }
    val status = when (val current = state) {
        AutoMixModelState.Unsupported -> copy.unsupported
        AutoMixModelState.NotInstalled -> copy.notInstalled
        is AutoMixModelState.Downloading -> copy.downloading
        is AutoMixModelState.Installed -> "${copy.installed} · ${Formatter.formatShortFileSize(context, current.sizeBytes)}"
        is AutoMixModelState.Failed -> copy.failed
    }
    AudioCard {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            AudioCardHeader(title = copy.model, trailing = status)
            Text(copy.modelDetail, color = LevyraMuted, fontSize = 13.sp, lineHeight = 18.sp, fontWeight = FontWeight.Medium)
            when (val current = state) {
                is AutoMixModelState.Downloading -> {
                    val fraction = if (current.totalBytes > 0) (current.downloadedBytes.toFloat() / current.totalBytes).coerceIn(0f, 1f) else 0f
                    LinearProgressIndicator(progress = { fraction }, modifier = Modifier.fillMaxWidth())
                    AudioActionButton(
                        label = copy.cancel,
                        icon = Icons.Rounded.Close,
                        primary = false,
                        enabled = true,
                        onClick = controls.onCancelModelDownload
                    )
                }
                is AutoMixModelState.Installed -> AudioActionButton(
                    label = copy.delete,
                    icon = Icons.Rounded.DeleteOutline,
                    primary = false,
                    enabled = true,
                    onClick = controls.onDeleteModel
                )
                AutoMixModelState.NotInstalled, is AutoMixModelState.Failed -> AudioActionButton(
                    label = copy.download,
                    icon = Icons.Rounded.Download,
                    primary = true,
                    enabled = true,
                    onClick = controls.onDownloadModel
                )
                AutoMixModelState.Unsupported -> Unit
            }
        }
    }
}

@Composable
private fun AutoMixAnalysisCard(copy: AutoMixCopy, controls: AutoMixControls) {
    val context = LocalContext.current
    var generation by remember { mutableIntStateOf(0) }
    val stats by produceState(initialValue = 0 to 0L, generation) {
        value = withContext(Dispatchers.IO) {
            AutoMixAnalysisStore.count(context) to AutoMixAnalysisStore.sizeBytes(context)
        }
    }
    AudioCard {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            AudioCardHeader(
                title = copy.analysisCache,
                trailing = "${stats.first} · ${Formatter.formatShortFileSize(context, stats.second)}"
            )
            Text(copy.analysedTracks, color = LevyraMuted, fontSize = 13.sp, fontWeight = FontWeight.Medium)
            AudioActionButton(
                label = copy.clear,
                icon = Icons.Rounded.RestartAlt,
                primary = false,
                enabled = stats.first > 0,
                onClick = { controls.onClearAnalysis { generation++ } }
            )
        }
    }
}
