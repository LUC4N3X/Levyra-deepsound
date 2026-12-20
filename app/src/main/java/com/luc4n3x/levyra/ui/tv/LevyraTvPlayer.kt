package com.luc4n3x.levyra.ui.tv

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.luc4n3x.levyra.domain.RepeatMode
import com.luc4n3x.levyra.domain.Track
import com.luc4n3x.levyra.feature.radio.isLiveRadio
import com.luc4n3x.levyra.feature.radio.liveRadioSkipAvailable
import com.luc4n3x.levyra.ui.PlayerDarkSurface
import com.luc4n3x.levyra.ui.artwork.SeamlessArtworkImage
import com.luc4n3x.levyra.ui.components.levyraPointerOnly
import com.luc4n3x.levyra.ui.components.rememberNowPlayingAccent
import com.luc4n3x.levyra.ui.i18n.LevyraStrings
import com.luc4n3x.levyra.ui.i18n.LocalLevyraStrings
import com.luc4n3x.levyra.ui.player.CinemaLyricsStage
import com.luc4n3x.levyra.ui.player.PlayerCinemaLyrics
import com.luc4n3x.levyra.ui.player.PlayerProgress
import com.luc4n3x.levyra.ui.player.PlayerSurfaceTokens
import com.luc4n3x.levyra.ui.player.playerSurfaceTokens
import com.luc4n3x.levyra.ui.playerMix
import com.luc4n3x.levyra.ui.preferredPlayerArtworkUrl
import com.luc4n3x.levyra.ui.theme.LevyraCyan
import com.luc4n3x.levyra.viewmodel.LevyraUiState
import com.luc4n3x.levyra.viewmodel.PlayerViewModel
import kotlinx.coroutines.delay
import com.luc4n3x.levyra.viewmodel.PlayerPlaybackTick
import kotlinx.coroutines.flow.StateFlow
import com.luc4n3x.levyra.ui.player.WithPlaybackTick

private const val ControlsIdleMs = 4_000L
private const val ControlsFadeMs = 220
private const val BackdropDepth = 0.62f
private const val BackdropPureBlackDepth = 0.86f
internal val LevyraTvPlayerInsets = PaddingValues(horizontal = 48.dp, vertical = 28.dp)
private val SingleRowControlsWidth = 800.dp
private val ArtworkShape = RoundedCornerShape(20.dp)

private val RevealKeys = setOf(
    Key.DirectionUp,
    Key.DirectionDown,
    Key.DirectionLeft,
    Key.DirectionRight,
    Key.DirectionCenter,
    Key.Enter,
    Key.NumPadEnter,
    Key.Spacebar
)

internal class LevyraTvControls {
    var visible by mutableStateOf(true)
    var interactions by mutableIntStateOf(0)
        private set
    private var revealing = false
    private var pressed = false
    private var pressReveals = false

    fun touched() {
        interactions++
    }

    fun onKey(event: KeyEvent): Boolean = onKey(event.key, event.type == KeyEventType.KeyDown)

    fun onKey(key: Key, down: Boolean): Boolean {
        if (key == Key.Back) return false
        if (down && !revealing) revealing = !visible && key in RevealKeys
        val consumed = revealing
        if (down) touched() else revealing = false
        return consumed
    }

    fun onPointer(down: Boolean): Boolean {
        if (down && !pressed) pressReveals = !visible
        val consumed = pressReveals
        pressed = down
        if (!down) pressReveals = false
        touched()
        return consumed
    }
}

@Composable
internal fun LevyraTvPlayer(
    viewModel: PlayerViewModel,
    state: LevyraUiState,
    videoSurface: @Composable (Modifier) -> Unit
) {
    val track = state.currentTrack
    val accent = rememberNowPlayingAccent(track, LevyraCyan)
    val pureBlack = state.interfaceSettings.pureBlack
    val surfaces = remember(accent, pureBlack) { playerSurfaceTokens(accent, pureBlack) }
    val backdrop = remember(accent, pureBlack) { tvPlayerBackdrop(accent, pureBlack) }
    val playButton = remember { FocusRequester() }
    val controls = remember { LevyraTvControls() }
    val controlsAlpha = rememberTvControlsAlpha(state, controls)
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(backdrop)
            .revealControlsOnTouch(controls)
            .onPreviewKeyEvent(controls::onKey)
            .levyraTvOverlay(landing = playButton)
    ) {
        if (track == null) return@Box
        if (state.isVideoMode) videoSurface(Modifier.fillMaxSize().levyraPointerOnly())
        TvPlayerContent(viewModel, track, state, accent, surfaces, playButton) { controlsAlpha.value }
    }
}

private fun tvPlayerBackdrop(accent: Color, pureBlack: Boolean): Brush {
    val base = if (pureBlack) Color.Black else PlayerDarkSurface
    val depth = if (pureBlack) BackdropPureBlackDepth else BackdropDepth
    return Brush.linearGradient(listOf(accent.playerMix(base, depth), base))
}

@Composable
private fun rememberTvControlsAlpha(state: LevyraUiState, controls: LevyraTvControls): State<Float> {
    val autoHide = state.isVideoMode && state.isPlaying && !state.isResolving
    LaunchedEffect(autoHide, controls.interactions) {
        controls.visible = true
        if (!autoHide) return@LaunchedEffect
        delay(ControlsIdleMs)
        controls.visible = false
    }
    return animateFloatAsState(
        targetValue = if (controls.visible) 1f else 0f,
        animationSpec = if (state.animationsEnabled) tween(ControlsFadeMs) else snap(),
        label = "tv-player-controls"
    )
}

private fun Modifier.revealControlsOnTouch(controls: LevyraTvControls): Modifier = pointerInput(controls) {
    awaitPointerEventScope {
        while (true) {
            val changes = awaitPointerEvent(PointerEventPass.Initial).changes
            if (controls.onPointer(changes.any { it.pressed })) changes.forEach { it.consume() }
        }
    }
}

@Composable
private fun TvPlayerContent(
    viewModel: PlayerViewModel,
    track: Track,
    state: LevyraUiState,
    accent: Color,
    surfaces: PlayerSurfaceTokens,
    playButton: FocusRequester,
    alpha: () -> Float
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer {
                this.alpha = alpha()
                compositingStrategy = CompositingStrategy.ModulateAlpha
            }
            .then(if (state.isVideoMode) Modifier.background(VideoControlsScrim) else Modifier)
            .padding(LevyraTvPlayerInsets)
    ) {
        if (state.isVideoMode) {
            Spacer(Modifier.weight(1f))
            TvHeadline(track, state, surfaces)
        } else {
            TvStage(track, state, viewModel.playbackTick, accent, surfaces, Modifier.fillMaxWidth().weight(1f))
        }
        Spacer(Modifier.height(16.dp))
        if (!track.isLiveRadio()) {
            WithPlaybackTick(viewModel.playbackTick) { tick ->
                PlayerProgress(
                    positionMs = tick.positionMs,
                    bufferedPositionMs = tick.bufferedPositionMs,
                    durationMs = state.durationMs,
                    activeColor = surfaces.hero,
                    secondaryColor = surfaces.hero,
                    surfaces = surfaces,
                    isPlaying = state.isPlaying,
                    playbackSpeed = state.audioSettings.playbackSpeed,
                    animationsEnabled = false,
                    motionActive = false,
                    compact = true,
                    onSeek = viewModel::seekTo
                )
            }
            Spacer(Modifier.height(8.dp))
        }
        TvControls(viewModel, track, state, surfaces, playButton)
    }
}

internal fun tvArtworkSide(maxWidth: Int, maxHeight: Int): Int =
    minOf(maxHeight, (maxWidth * ArtworkMaxWidthShare).toInt())

private fun Modifier.tvArtworkSquare(): Modifier = layout { measurable, constraints ->
    val side = tvArtworkSide(constraints.maxWidth, constraints.maxHeight)
    val placeable = measurable.measure(Constraints.fixed(side, side))
    layout(side, side) { placeable.place(0, 0) }
}

private const val ArtworkMaxWidthShare = 0.5f

private val VideoControlsScrim = Brush.verticalGradient(
    0f to Color.Transparent,
    0.45f to Color.Transparent,
    1f to Color.Black.copy(alpha = 0.86f)
)

@Composable
private fun TvStage(
    track: Track,
    state: LevyraUiState,
    playbackTick: StateFlow<PlayerPlaybackTick>,
    accent: Color,
    surfaces: PlayerSurfaceTokens,
    modifier: Modifier
) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        SeamlessArtworkImage(
            preferredPlayerArtworkUrl(track),
            Modifier.tvArtworkSquare().clip(ArtworkShape),
            contentDescription = null
        ) {
            Box(Modifier.fillMaxSize().background(surfaces.tonal), contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.MusicNote, null, Modifier.size(64.dp), tint = surfaces.contentMuted)
            }
        }
        Spacer(Modifier.size(40.dp))
        Column(Modifier.weight(1f)) {
            TvHeadline(track, state, surfaces)
            if (state.lyrics.isNotEmpty() && !track.isLiveRadio()) {
                Spacer(Modifier.height(12.dp))
                Box(Modifier.fillMaxWidth().weight(1f)) {
                    CinemaLyricsStage(
                        lyrics = PlayerCinemaLyrics(
                            trackId = track.id,
                            lines = state.lyrics,
                            synced = state.lyricsSynced,
                            playbackTick = playbackTick,
                            playbackSpeed = state.audioSettings.playbackSpeed,
                            latencyProfiles = state.lyricsLatencyProfiles
                        ),
                        isPlaying = state.isPlaying,
                        tone = accent,
                        surfaces = surfaces,
                        animated = state.animationsEnabled,
                        compact = true
                    )
                }
            }
        }
    }
}

@Composable
private fun TvHeadline(track: Track, state: LevyraUiState, surfaces: PlayerSurfaceTokens) {
    Text(
        text = track.title,
        style = MaterialTheme.typography.headlineMedium,
        color = surfaces.content,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis
    )
    Spacer(Modifier.height(4.dp))
    Text(
        text = state.liveRadioNowPlaying.takeIf { track.isLiveRadio() && it.isNotBlank() } ?: track.artist,
        style = MaterialTheme.typography.titleMedium,
        color = surfaces.contentMuted,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
    )
    state.playerError?.let { error ->
        Spacer(Modifier.height(8.dp))
        Text(
            text = error,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.error,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun TvControls(
    viewModel: PlayerViewModel,
    track: Track,
    state: LevyraUiState,
    surfaces: PlayerSurfaceTokens,
    playButton: FocusRequester
) {
    val strings = LocalLevyraStrings.current
    val live = track.isLiveRadio()
    val radioFavorites by viewModel.favoriteRadioStations.collectAsStateWithLifecycle(initialValue = emptyList())
    val canSkip = !live || liveRadioSkipAvailable(radioFavorites, track.id)
    val transport: @Composable (Modifier) -> Unit = { modifier ->
        TvTransport(viewModel, state, surfaces, strings, live, canSkip, playButton, modifier)
    }
    val favorite: @Composable () -> Unit = {
        if (!live) TvFavoriteAndVideo(viewModel, track, state, surfaces, strings)
    }
    val extras: @Composable () -> Unit = { TvExtras(viewModel, state, surfaces, strings, live) }
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        if (maxWidth >= SingleRowControlsWidth) {
            Row(Modifier.align(Alignment.CenterStart), horizontalArrangement = Arrangement.spacedBy(8.dp)) { favorite() }
            transport(Modifier.align(Alignment.Center))
            Row(Modifier.align(Alignment.CenterEnd), horizontalArrangement = Arrangement.spacedBy(8.dp)) { extras() }
        } else {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                transport(Modifier)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    favorite()
                    extras()
                }
            }
        }
    }
}

@Composable
private fun TvTransport(
    viewModel: PlayerViewModel,
    state: LevyraUiState,
    surfaces: PlayerSurfaceTokens,
    strings: LevyraStrings,
    live: Boolean,
    canSkip: Boolean,
    playButton: FocusRequester,
    modifier: Modifier
) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (!live) {
            TvButton(Icons.Rounded.Shuffle, strings.shuffle, surfaces, viewModel::toggleShuffle, active = state.shuffleEnabled)
        }
        if (canSkip) TvButton(Icons.Rounded.SkipPrevious, strings.previous, surfaces, viewModel::previous)
        TvPlayButton(state, surfaces, strings, viewModel::togglePlay, Modifier.focusRequester(playButton))
        if (canSkip) TvButton(Icons.Rounded.SkipNext, strings.next, surfaces, viewModel::next)
        if (!live) {
            TvButton(
                icon = if (state.repeatMode == RepeatMode.One) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat,
                label = strings.repeat,
                surfaces = surfaces,
                onClick = viewModel::toggleRepeat,
                active = state.repeatMode != RepeatMode.Off
            )
        }
    }
}

@Composable
private fun TvExtras(
    viewModel: PlayerViewModel,
    state: LevyraUiState,
    surfaces: PlayerSurfaceTokens,
    strings: LevyraStrings,
    live: Boolean
) {
    if (!live) {
        TvButton(Icons.Rounded.Lyrics, strings.lyrics, surfaces, viewModel::openLyrics)
        TvButton(Icons.AutoMirrored.Rounded.QueueMusic, strings.queue, surfaces, viewModel::openQueue)
    }
    TvButton(Icons.Rounded.GraphicEq, strings.audioEngine, surfaces, viewModel::openAudioQualityPanel)
    TvButton(
        icon = Icons.Rounded.Timer,
        label = strings.sleepTimer,
        surfaces = surfaces,
        onClick = viewModel::openSleepTimer,
        active = state.sleepTimerMinutes > 0 || state.sleepTimerEndOfTrack
    )
}

@Composable
private fun TvFavoriteAndVideo(
    viewModel: PlayerViewModel,
    track: Track,
    state: LevyraUiState,
    surfaces: PlayerSurfaceTokens,
    strings: LevyraStrings
) {
    val favorite = track.id in state.favoriteIds
    TvButton(
        icon = if (favorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
        label = if (favorite) strings.removeFromFavorites else strings.addToFavorites,
        surfaces = surfaces,
        onClick = { viewModel.toggleFavorite(track) },
        active = favorite
    )
    if (track.videoUrl.isNotBlank() || track.counterpartVideoId.isNotBlank()) {
        val video = state.pendingVideoMode ?: state.isVideoMode
        TvButton(
            icon = if (video) Icons.Rounded.MusicNote else Icons.Rounded.Videocam,
            label = if (video) strings.song else strings.video,
            surfaces = surfaces,
            onClick = viewModel::toggleVideoMode
        )
    }
}

@Composable
private fun TvPlayButton(
    state: LevyraUiState,
    surfaces: PlayerSurfaceTokens,
    strings: LevyraStrings,
    onClick: () -> Unit,
    modifier: Modifier
) {
    TvButtonSurface(
        label = if (state.isPlaying) strings.pause else strings.play,
        color = surfaces.hero,
        size = 68.dp,
        onClick = onClick,
        modifier = modifier
    ) {
        if (state.isResolving) {
            CircularProgressIndicator(Modifier.size(30.dp), color = surfaces.heroContent)
        } else {
            Icon(
                if (state.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                null,
                Modifier.size(36.dp),
                tint = surfaces.heroContent
            )
        }
    }
}

@Composable
private fun TvButton(
    icon: ImageVector,
    label: String,
    surfaces: PlayerSurfaceTokens,
    onClick: () -> Unit,
    active: Boolean = false
) {
    TvButtonSurface(
        label = label,
        color = if (active) surfaces.active else surfaces.controlQuiet,
        size = 52.dp,
        onClick = onClick,
        modifier = Modifier.semantics { selected = active }
    ) {
        Icon(icon, null, Modifier.size(26.dp), tint = if (active) surfaces.activeContent else surfaces.content)
    }
}

@Composable
private fun TvButtonSurface(
    label: String,
    color: Color,
    size: Dp,
    onClick: () -> Unit,
    modifier: Modifier,
    content: @Composable () -> Unit
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(color)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center
    ) { content() }
}
