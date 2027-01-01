package com.luc4n3x.levyra.ui.player

import android.widget.Toast
import androidx.compose.material.icons.rounded.GraphicEq
import com.luc4n3x.levyra.ui.automix.AutoMixPlayerIndicator
import com.luc4n3x.levyra.ui.components.LevyraMarqueeSpec
import com.luc4n3x.levyra.ui.i18n.AutoMixStudioLabel
import com.luc4n3x.levyra.ui.i18n.radioLibraryCopy
import com.luc4n3x.levyra.ui.theme.*
import com.luc4n3x.levyra.ui.theme.Nocturne78Palette
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.statusBars
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.vector.ImageVector
import com.luc4n3x.levyra.ui.components.LevyraMediaTitle
import com.luc4n3x.levyra.ui.PlayerAccentPair
import com.luc4n3x.levyra.ui.theme.LevyraIsNocturne

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.media.AudioManager
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ThumbDown
import androidx.compose.material.icons.rounded.CloseFullscreen
import androidx.compose.material.icons.rounded.DeleteOutline
import com.luc4n3x.levyra.data.hqaudio.AlternativeTrackMatcher
import com.luc4n3x.levyra.ui.trackAlbumHit
import java.util.Locale
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import com.luc4n3x.levyra.ui.components.LevyraPressScale
import com.luc4n3x.levyra.ui.components.LevyraUndoPill
import com.luc4n3x.levyra.ui.components.undoPillTimeoutMs
import com.luc4n3x.levyra.ui.components.levyraPressable
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel as composeViewModel
import com.luc4n3x.levyra.ui.i18n.SmartAudioText
import com.luc4n3x.levyra.ui.i18n.smartAudioCopy
import com.luc4n3x.levyra.ui.theme.LevyraIsDefaultSkin
import com.luc4n3x.levyra.data.ArtworkPalette
import com.luc4n3x.levyra.data.ArtworkPaletteCache
import com.luc4n3x.levyra.data.PlaybackSourceIdentity
import com.luc4n3x.levyra.data.youtubeWatchUrl
import com.luc4n3x.levyra.domain.ArtistHit
import com.luc4n3x.levyra.domain.PlayerBackgroundMode
import com.luc4n3x.levyra.domain.PlayerVisualMode
import com.luc4n3x.levyra.domain.RecommendationFeedbackKind
import com.luc4n3x.levyra.domain.Track
import com.luc4n3x.levyra.feature.jam.JamRole
import com.luc4n3x.levyra.ui.i18n.trackDislikeCopy
import com.luc4n3x.levyra.feature.radio.isLiveRadio
import com.luc4n3x.levyra.feature.radio.liveRadioSkipAvailable
import com.luc4n3x.levyra.feature.radio.LiveRadioViewModel
import com.luc4n3x.levyra.feature.radio.RadioStation
import com.luc4n3x.levyra.player.LevyraPipBridge
import com.luc4n3x.levyra.ui.LevyraLayoutMode
import com.luc4n3x.levyra.ui.LevyraPlayerPane
import com.luc4n3x.levyra.ui.MotionBackdropPalette
import com.luc4n3x.levyra.ui.artwork.ArtworkPreviewOverlay
import com.luc4n3x.levyra.ui.artwork.livingArtworkColors
import com.luc4n3x.levyra.ui.artwork.rememberArtworkPalette
import com.luc4n3x.levyra.ui.components.PlayerControlLabels
import com.luc4n3x.levyra.ui.components.PlayerGlassIconButton
import com.luc4n3x.levyra.ui.components.PlayerIcon
import com.luc4n3x.levyra.ui.harmonizePlayerAccents
import com.luc4n3x.levyra.ui.i18n.LevyraLiveRadioCatalog
import com.luc4n3x.levyra.ui.i18n.LevyraStrings
import com.luc4n3x.levyra.ui.i18n.LocalLevyraStrings
import com.luc4n3x.levyra.ui.i18n.sectionLoopCopy
import com.luc4n3x.levyra.ui.i18n.systemPlayerCopy
import com.luc4n3x.levyra.player.SectionLoopState
import com.luc4n3x.levyra.ui.i18n.technicalAudioInfoCopy
import com.luc4n3x.levyra.ui.i18n.trackCreditsCopy
import com.luc4n3x.levyra.ui.i18n.shareMomentCopy
import com.luc4n3x.levyra.ui.i18n.VisualCraftText
import com.luc4n3x.levyra.ui.i18n.visualCraftCopy
import com.luc4n3x.levyra.ui.share.StoryShareSheet
import com.luc4n3x.levyra.domain.RepeatMode
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.AutoAwesome
import com.luc4n3x.levyra.ui.isLevyraCompactLandscape
import com.luc4n3x.levyra.ui.levyraCompactLandscapeVideoPaneWeight
import com.luc4n3x.levyra.ui.levyraContentMaxWidthDp
import com.luc4n3x.levyra.ui.levyraFoldAwareGutterDp
import com.luc4n3x.levyra.ui.levyraPlayerArtworkMaxWidthDp
import com.luc4n3x.levyra.ui.playerAmbienceOf
import com.luc4n3x.levyra.ui.rememberPlayerFixedAccents
import com.luc4n3x.levyra.ui.preferredPlayerArtworkUrl
import com.luc4n3x.levyra.ui.resolveLevyraLayoutMode
import com.luc4n3x.levyra.ui.resolveNowPlayingPane
import com.luc4n3x.levyra.ui.theme.LevyraCyan
import com.luc4n3x.levyra.ui.theme.LevyraHapticAction
import com.luc4n3x.levyra.ui.theme.LevyraPlayerDesign
import com.luc4n3x.levyra.ui.theme.LevyraPlayerShapes
import com.luc4n3x.levyra.ui.theme.LevyraViolet
import com.luc4n3x.levyra.ui.theme.LocalLevyraHaptics
import com.luc4n3x.levyra.ui.theme.LocalLevyraVisualCapabilities
import com.luc4n3x.levyra.viewmodel.LevyraUiState
import com.luc4n3x.levyra.viewmodel.PlayerViewModel
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

private const val CreditsPrefetchDelayMs = 1_200L
private val MinimumFittedPlayerHeight = 600.dp
private val ScrollingArtworkMax = 260.dp
private val HeaderSideReserve = 108.dp
private val HeaderButtonMinimumWidth = 40.dp
private val HeaderMoreGlyph = 20.dp
private const val HeaderMoreAlpha = 0.78f
private val HeaderCenterMinimumWidth = 112.dp
private const val DefaultBackdropFocus = 0.34f

@Composable
fun LevyraNowPlaying(
    viewModel: PlayerViewModel,
    state: LevyraUiState,
    morphAnchors: PlayerMorphAnchors,
    morphActive: () -> Boolean,
    collapseActions: PlayerCollapseActions,
    modifier: Modifier = Modifier,
    motionSuspended: Boolean = false,
    modeSwitchContent: (@Composable () -> Unit)? = null,
    videoSurfaceContent: (@Composable (Track, Modifier) -> Unit)? = null,
    gestureLayerContent: (@Composable (Track, PlayerGestureConfig, PlayerGestureMediaActions, PlayerGestureUiActions, androidx.compose.runtime.MutableState<PlayerVideoTransform>?, Modifier) -> Unit)? = null,
    commentsEnabled: Boolean = false,
    similarSongsContent: (@Composable (Track) -> Unit)? = null,
    errorContent: (@Composable () -> Unit)? = null,
    playlistDialogContent: (@Composable () -> Unit)? = null,
    onOpenPlaylistDialog: ((Track) -> Unit)? = null
) {
    var playerSheetOpen by remember { mutableStateOf(false) }
    val spectrumShown = playerSpectrumVisible(state) && !playerSheetOpen
    Column(modifier) {
        Box(
            Modifier
                .weight(1f)
                .then(if (spectrumShown) Modifier.consumeWindowInsets(WindowInsets.navigationBars) else Modifier)
        ) {
            if (state.interfaceSettings.playerFocusEnabled) {
                PlayerFocus(viewModel, state, Modifier, videoSurfaceContent, errorContent)
            } else {
                val velvet = !LevyraSkinManagesLayout && state.interfaceSettings.playerVisualMode == PlayerVisualMode.CanvasImmersive
                AppleMusicPlayerStyleScope(velvet) {
                    LevyraNowPlayingContent(
                        viewModel, state, morphAnchors, morphActive, collapseActions, Modifier, motionSuspended,
                        modeSwitchContent, videoSurfaceContent, gestureLayerContent, commentsEnabled,
                        similarSongsContent, errorContent, playlistDialogContent, onOpenPlaylistDialog,
                        onSheetOpenChange = { open -> playerSheetOpen = open }
                    )
                }
            }
        }
        AnimatedVisibility(
            visible = spectrumShown,
            enter = expandVertically(expandFrom = Alignment.Top),
            exit = shrinkVertically(shrinkTowards = Alignment.Top)
        ) {
            PlayerSpectrumStrip(state)
        }
    }
}

@Composable
private fun LevyraNowPlayingContent(
    viewModel: PlayerViewModel,
    state: LevyraUiState,
    morphAnchors: PlayerMorphAnchors,
    morphActive: () -> Boolean,
    collapseActions: PlayerCollapseActions,
    modifier: Modifier,
    motionSuspended: Boolean,
    modeSwitchContent: (@Composable () -> Unit)?,
    videoSurfaceContent: (@Composable (Track, Modifier) -> Unit)?,
    gestureLayerContent: (@Composable (Track, PlayerGestureConfig, PlayerGestureMediaActions, PlayerGestureUiActions, androidx.compose.runtime.MutableState<PlayerVideoTransform>?, Modifier) -> Unit)?,
    commentsEnabled: Boolean,
    similarSongsContent: (@Composable (Track) -> Unit)?,
    errorContent: (@Composable () -> Unit)?,
    playlistDialogContent: (@Composable () -> Unit)?,
    onOpenPlaylistDialog: ((Track) -> Unit)?,
    onSheetOpenChange: (Boolean) -> Unit = {}
) {
    val strings = LocalLevyraStrings.current
    val track = state.currentTrack
    val liveRadio = track?.isLiveRadio() == true
    val liveRadioStrings = LevyraLiveRadioCatalog.forCode(strings.code)
    val playerContext = LocalContext.current
    val playerActivity = playerContext as? Activity
    val audioManager = remember(playerContext) { playerContext.getSystemService(AudioManager::class.java) }
    val hapticFeedback = LocalLevyraHaptics.current
    val density = LocalDensity.current
    val rightToLeft = LocalLayoutDirection.current == LayoutDirection.Rtl
    val artworkUrl = track?.let(::preferredPlayerArtworkUrl).orEmpty()
    val nocturne = LevyraIsNocturne
    val selectedVisualMode = if (LevyraIsPrism) PlayerVisualMode.Artwork else state.interfaceSettings.playerVisualMode
    val appleMusicPalette = LocalAppleMusicPlayerPalette.current
    val velvetAppleMusic = appleMusicPalette != null
    val appleMusicPlayer = LevyraIsAppleMusic || velvetAppleMusic
    val visualMode = if (velvetAppleMusic) PlayerVisualMode.Artwork else selectedVisualMode
    val backgroundMode = state.interfaceSettings.playerBackground.let { selected ->
        if (nocturne || selected == PlayerBackgroundMode.Dark && state.interfaceSettings.pureBlack) {
            PlayerBackgroundMode.PureBlack
        } else {
            selected
        }
    }
    val animated = state.animationsEnabled
    val reactiveAuraStyle = remember(
        state.interfaceSettings.reactiveAuraPreset,
        state.interfaceSettings.reactiveAuraIntensity
    ) {
        ReactiveAuraStyle(
            preset = state.interfaceSettings.reactiveAuraPreset,
            intensity = state.interfaceSettings.reactiveAuraIntensity
        )
    }

    val fallbackPalette = remember(track?.accentStart, track?.accentEnd) {
        ArtworkPalette(track?.accentStart ?: LevyraCyan.toArgb(), track?.accentEnd ?: LevyraViolet.toArgb())
    }
    val paletteKey = remember(track?.id, track?.thumbnailUrl, track?.largeThumbnailUrl) {
        if (track != null) {
            ArtworkPaletteCache.key(
                trackId = track.id,
                thumbnailUrl = track.thumbnailUrl,
                largeThumbnailUrl = track.largeThumbnailUrl
            )
        } else ""
    }
    val paletteArtworkUrl = track?.let { current ->
        artworkUrl.ifBlank { current.largeThumbnailUrl.ifBlank { current.thumbnailUrl } }
    }.orEmpty()
    val fixedAccents = if (appleMusicPalette != null) {
        PlayerAccentPair(appleMusicPalette.cyan, appleMusicPalette.violet)
    } else if (LevyraIsPrism) PlayerAccentPair(LevyraCyan, LevyraViolet) else rememberPlayerFixedAccents(state.interfaceSettings)
    val activePalette by rememberArtworkPalette(
        paletteKey = if (fixedAccents == null) paletteKey else "",
        artworkUrl = paletteArtworkUrl,
        fallback = fallbackPalette,
        retainPreviousUntilLoaded = true
    )
    val motionEnabled = animated && !state.isVideoMode && !motionSuspended
    var canvasBackdropPalette by remember(track?.id, state.isVideoMode) {
        mutableStateOf<MotionBackdropPalette?>(null)
    }
    val rawPrimaryTarget = Color(activePalette.start)
    val rawSecondaryTarget = Color(activePalette.end)
    val artworkTargets = remember(rawPrimaryTarget, rawSecondaryTarget) {
        harmonizePlayerAccents(rawPrimaryTarget, rawSecondaryTarget)
    }
    val canvasTargets = canvasBackdropPalette
        ?.takeIf { palette -> motionEnabled && palette.identityKey == state.motionArtwork?.identityKey }
        ?.let { palette -> remember(palette) { harmonizePlayerAccents(palette.primary, palette.secondary) } }
    val harmonizedTargets = fixedAccents ?: canvasTargets ?: artworkTargets
    val primaryTarget = harmonizedTargets.primary
    val secondaryTarget = harmonizedTargets.secondary
    val primary by animateColorAsState(
        targetValue = primaryTarget,
        animationSpec = LevyraPlayerDesign.motion(animated, LevyraPlayerDesign.paletteTween()),
        label = "player-primary-color"
    )
    val secondary by animateColorAsState(
        targetValue = secondaryTarget,
        animationSpec = LevyraPlayerDesign.motion(animated, LevyraPlayerDesign.paletteTween()),
        label = "player-secondary-color"
    )
    val amoled = backgroundMode == PlayerBackgroundMode.PureBlack
    val surfaces = if (appleMusicPalette != null) prismPlayerSurfaces(appleMusicPalette) else if (LevyraIsPrism) prismPlayerSurfaces(LevyraActivePalette) else remember(primaryTarget, amoled, nocturne) { playerSurfaceTokens(primaryTarget, amoled, nocturne) }
    val heroTone by animateColorAsState(
        targetValue = surfaces.hero,
        animationSpec = LevyraPlayerDesign.motion(animated, LevyraPlayerDesign.paletteTween()),
        label = "player-hero-tone"
    )
    val livingArtwork = remember(primaryTarget, secondaryTarget) {
        livingArtworkColors(primaryTarget, secondaryTarget)
    }
    val playerControlLabels = remember(strings) {
        PlayerControlLabels(
            shuffle = strings.shuffle,
            previous = strings.previous,
            play = strings.play,
            pause = strings.pause,
            next = strings.next,
            repeat = strings.repeat
        )
    }
    var showActions by remember { mutableStateOf(false) }
    var showRelay by remember { mutableStateOf(false) }
    val relayState by viewModel.relayViewModel.relayState.collectAsStateWithLifecycle()
    var dislikeUndoTrack by remember { mutableStateOf<Track?>(null) }
    val undoTimeoutMs = undoPillTimeoutMs()
    LaunchedEffect(dislikeUndoTrack) {
        if (dislikeUndoTrack != null) {
            delay(undoTimeoutMs)
            dislikeUndoTrack = null
        }
    }
    var showTechnicalAudioInfo by remember(track?.id) { mutableStateOf(false) }
    var storySharePositionMs by androidx.compose.runtime.saveable.rememberSaveable(track?.id) { mutableStateOf<Long?>(null) }
    var showTrackCredits by remember(track?.id) { mutableStateOf(false) }
    var showAudioVersions by remember(track?.id, state.isVideoMode) { mutableStateOf(false) }
    var creditWriters by remember { mutableStateOf<Pair<String, List<String>>?>(null) }
    LaunchedEffect(track?.id, track?.composer, liveRadio) {
        val current = track
        if (current == null || liveRadio) return@LaunchedEffect
        delay(CreditsPrefetchDelayMs)
        val writers = viewModel.trackCredits(current, false).writers
        creditWriters = current.id to writers
    }
    var showAudioRouteCenter by rememberSaveable { mutableStateOf(false) }
    var showDeck by rememberSaveable { mutableStateOf(false) }
    var downloadRemovalTrackId by rememberSaveable { mutableStateOf<String?>(null) }
    val artistPicker = remember(track?.id) { PlayerArtistPickerState() }
    val artistHits = remember(track?.id, track?.artist, track?.artistBrowseIds) { PlayerArtistHits() }
    val localMode by com.luc4n3x.levyra.data.locallibrary.LocalModePolicy.enabled.collectAsStateWithLifecycle()
    LaunchedEffect(track?.id, track?.artist, track?.artistBrowseIds, localMode) {
        val activeTrack = track
        artistHits.list = emptyList()
        artistHits.resolved = false
        if (activeTrack == null || activeTrack.isLiveRadio() || localMode) {
            artistPicker.visible = false
            artistHits.resolved = true
            return@LaunchedEffect
        }
        artistHits.list = viewModel.playerArtistHits(activeTrack, resolveArtwork = false)
        artistHits.list = viewModel.playerArtistHits(activeTrack, resolveArtwork = true)
        artistHits.resolved = true
        if (artistHits.list.size < 2 && artistPicker.visible && !artistPicker.closing) {
            artistPicker.visible = false
            viewModel.openSinglePlayerArtist(activeTrack, artistHits)
        }
    }
    var spotifyArtistProfile by remember(track?.id) { mutableStateOf<com.luc4n3x.levyra.domain.ArtistProfile?>(null) }
    LaunchedEffect(track?.id, LevyraIsSpotify, com.luc4n3x.levyra.ui.theme.LevyraIsMono) {
        val activeTrack = track
        if ((LevyraIsSpotify || com.luc4n3x.levyra.ui.theme.LevyraIsMono) && activeTrack != null && !activeTrack.isLiveRadio()) {
            spotifyArtistProfile = viewModel.playerArtistProfile(activeTrack)
        }
    }
    LaunchedEffect(state.isVideoMode, track == null) {
        if (state.isVideoMode || track == null) {
            showDeck = false
            showAudioRouteCenter = false
        }
    }
    var mediaSeekFeedbackMs by remember(track?.id) { mutableStateOf(0L) }
    var mediaSeekFeedbackEvent by remember(track?.id) { mutableIntStateOf(0) }
    var gestureFeedback by remember(track?.id) { mutableStateOf("") }
    var gestureFeedbackEvent by remember(track?.id) { mutableIntStateOf(0) }
    val swipe = rememberPlayerSwipeMotion(animated)
    val swipeOffset: () -> Float = { swipe.offsetFor(track?.id) }
    val stepDirection = rememberTrackStepDirection(
        trackId = track?.id,
        queue = state.queue,
        queueIndex = state.queueCurrentIndex
    )
    val lyricsFlip = rememberPlayerLyricsFlipState()
    val lyricsFlipDepth = LocalLevyraVisualCapabilities.current.depthTransitions
    val latestMorphActive by rememberUpdatedState(morphActive)

    LaunchedEffect(mediaSeekFeedbackEvent) {
        if (mediaSeekFeedbackEvent > 0) {
            delay(650L)
            mediaSeekFeedbackMs = 0L
        }
    }
    LaunchedEffect(gestureFeedbackEvent) {
        if (gestureFeedbackEvent > 0) {
            delay(700L)
            gestureFeedback = ""
        }
    }

    val artworkRestsFullBleed = if (com.luc4n3x.levyra.ui.theme.LevyraIsMono) state.isPlaying else nocturne || velvetAppleMusic || LevyraIsSpotify || state.isPlaying ||
        state.interfaceSettings.playerVisualMode == PlayerVisualMode.Artwork ||
        state.interfaceSettings.playerVisualMode == PlayerVisualMode.Folio ||
        state.interfaceSettings.playerVisualMode == PlayerVisualMode.Flow ||
        state.interfaceSettings.playerVisualMode == PlayerVisualMode.Pulse ||
        state.interfaceSettings.playerVisualMode == PlayerVisualMode.Ember ||
        state.interfaceSettings.playerVisualMode == PlayerVisualMode.Stack
    val artRestScale = if (artworkRestsFullBleed) 1f else LevyraPlayerDesign.ArtworkPausedScale
    val artRestOffset = if (artworkRestsFullBleed) 0.dp else 4.dp
    SideEffect {
        morphAnchors.updateFullRest(artRestScale, with(density) { artRestOffset.toPx() })
    }
    val artScale by animateFloatAsState(
        targetValue = artRestScale,
        animationSpec = LevyraPlayerDesign.motion(animated, LevyraPlayerDesign.expressiveSpring()),
        label = "artwork-scale"
    )
    val artOffset by animateDpAsState(
        targetValue = artRestOffset,
        animationSpec = LevyraPlayerDesign.motion(animated, LevyraPlayerDesign.expressiveSpring()),
        label = "artwork-offset"
    )

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(if (com.luc4n3x.levyra.ui.theme.LevyraIsAtelier && track != null && !state.isVideoMode && !liveRadio) Color.Transparent else Color.Black)
    ) {
        val layoutMode = resolveLevyraLayoutMode(maxWidth.value, maxHeight.value)
        val compactLandscape = isLevyraCompactLandscape(maxWidth.value, maxHeight.value)
        val playerPane = resolveNowPlayingPane(maxWidth.value, maxHeight.value, state.isVideoMode)
        val atelierScene = com.luc4n3x.levyra.ui.theme.LevyraIsAtelier && track != null && !state.isVideoMode && !liveRadio && playerPane != LevyraPlayerPane.SideBySide
        if (com.luc4n3x.levyra.ui.theme.LevyraIsAtelier && !atelierScene) Box(Modifier.matchParentSize().background(Color.Black))
        val appleMusicCanvas = AppleMusicCanvas(state.motionArtwork, motionEnabled && !lyricsFlip.lyricsSettled, state.interfaceSettings.canvasQuality, livingArtwork = null)
        val appleMusicImmersive = appleMusicPlayer && appleMusicCanvasImmersive(appleMusicCanvas, maxWidth, maxHeight, state.isVideoMode)
        val showTopArtistCluster = artistHits.list.size > 1 &&
            !LevyraIsQobuz &&
            !com.luc4n3x.levyra.ui.theme.LevyraIsAtelier &&
            !com.luc4n3x.levyra.ui.theme.LevyraIsMono &&
            !appleMusicImmersive &&
            !liveRadio &&
            !state.isVideoMode &&
            playerPane != LevyraPlayerPane.SideBySide
        val deckLayout = if (LevyraSkinManagesLayout || velvetAppleMusic) PlayerDeckLayout.Levyra else resolvePlayerDeckLayout(
            mode = visualMode,
            isVideoMode = state.isVideoMode,
            isLiveRadio = liveRadio,
            pane = playerPane,
            hasTrack = track != null
        )
        val deckMode = if (liveRadio) PlayerVisualMode.Artwork else resolvePlayerDeckVisualMode(visualMode, deckLayout)
        val deckOwnsStageGestures = deckLayout != PlayerDeckLayout.Levyra
        val lyricsFlipAvailable = track != null && !liveRadio && !state.isVideoMode && deckLayout.showsLyricsFace()
        LaunchedEffect(lyricsFlipAvailable) {
            snapshotFlow { latestMorphActive() }.collect { active ->
                if (!lyricsFlipAvailable || active) lyricsFlip.snapTo(PlayerLyricsFace.Player)
            }
        }
        val lyricsFlipSwipeModifier = Modifier.playerLyricsFlipDrag(
            state = lyricsFlip,
            enabled = lyricsFlipAvailable,
            rightToLeft = rightToLeft,
            depth = lyricsFlipDepth
        )
        SideEffect {
            morphAnchors.updateLanding(
                when (deckLayout) {
                    PlayerDeckLayout.Folio -> PlayerMorphLanding.Cookie
                    PlayerDeckLayout.Flow -> if (state.isPlaying) PlayerMorphLanding.FlowPlaying else PlayerMorphLanding.FlowPaused
                    else -> PlayerMorphLanding.Rounded
                }
            )
        }
        val motionBackdropVisible = !liveRadio
        LaunchedEffect(
            motionEnabled,
            motionBackdropVisible,
            state.motionArtwork?.identityKey
        ) {
            val activeIdentity = state.motionArtwork?.identityKey
            if (
                !canvasBackdropPaletteMatches(
                    palette = canvasBackdropPalette,
                    motionEnabled = motionEnabled,
                    motionBackdropVisible = motionBackdropVisible,
                    activeIdentity = activeIdentity
                )
            ) {
                canvasBackdropPalette = null
            }
        }
        val backdropAmbience = remember(primaryTarget, secondaryTarget) {
            playerAmbienceOf(primaryTarget, secondaryTarget)
        }
        val acceptDynamicBackdropPalette: (MotionBackdropPalette?) -> Unit = { palette ->
            val activeIdentity = state.motionArtwork?.identityKey
            if (palette == null || (activeIdentity != null && palette.identityKey == activeIdentity)) {
                canvasBackdropPalette = palette
            }
        }
        val compactPlayer = layoutMode == LevyraLayoutMode.Compact && (maxWidth < 380.dp || maxHeight < 720.dp)
        val fitsViewport = maxHeight >= MinimumFittedPlayerHeight || playerPane == LevyraPlayerPane.SideBySide
        val gutter = if (state.isVideoMode) {
            LevyraPlayerDesign.SpaceMd
        } else {
            levyraFoldAwareGutterDp(layoutMode, compactPlayer).dp
        }
        val detailMaxWidth = levyraContentMaxWidthDp(layoutMode).dp
        val artworkCap = levyraPlayerArtworkMaxWidthDp(playerPane, layoutMode).dp
        val containerHeightPx = with(density) { maxHeight.toPx() }
        val scrollingArtworkHeight = min(maxWidth - gutter * 2, ScrollingArtworkMax)

        val artworkPreviewAvailable = !liveRadio && !state.isVideoMode && artworkUrl.isNotBlank() && deckMode == PlayerVisualMode.Artwork
        var showArtworkPreview by remember(track?.id, state.isVideoMode) { mutableStateOf(false) }
        var videoFullscreen by remember(track?.id, state.isVideoMode) { mutableStateOf(false) }
        val videoTransform = remember(track?.id, state.isVideoMode) {
            mutableStateOf(PlayerVideoTransform.None)
        }
        BackHandler(enabled = videoFullscreen) {
            videoFullscreen = false
        }

        var rootCoordinates by remember { mutableStateOf<LayoutCoordinates?>(null) }
        var stageTopPx by remember { mutableIntStateOf(-1) }
        var stageBottomPx by remember { mutableIntStateOf(-1) }
        val backdropFocus = if (stageBottomPx > 0 && containerHeightPx > 0f) {
            ((stageTopPx + stageBottomPx) / 2f / containerHeightPx).coerceIn(0.1f, 0.9f)
        } else {
            DefaultBackdropFocus
        }

        if (!atelierScene && deckLayout.usesPlayerBackground()) PlayerVisualHost(
            backgroundMode = backgroundMode,
            artworkUrl = artworkUrl,
            ambience = backdropAmbience,
            animationsEnabled = animated,
            isPlaying = state.isPlaying,
            fixedColors = fixedAccents != null,
            backdropFocus = backdropFocus,
            reactiveAura = reactiveAuraStyle,
            motionSuspended = motionSuspended,
            modifier = Modifier.fillMaxSize()
        )

        val headerButtonFill = surfaces.controlQuiet
        val headerTint = if (com.luc4n3x.levyra.ui.LevyraIsPrismOnly && com.luc4n3x.levyra.ui.theme.LevyraActivePalette.isLight) Color(0xFF17121A) else LevyraPlayerDesign.TextPrimary
        val headerButtonBorder = if (surfaces.amoled) surfaces.outline else Color.Transparent
        val headerButtonSize = if (compactPlayer) LevyraPlayerDesign.HeaderButtonCompact else LevyraPlayerDesign.HeaderButton
        val headerSlotWidth = maxOf(headerButtonSize, HeaderButtonMinimumWidth)
        val headerPolicy = playerHeaderPolicy(
            isVideoMode = state.isVideoMode,
            isLiveRadio = liveRadio,
            hasTrack = track != null,
            slotWidthDp = headerSlotWidth.value,
            spacingDp = LevyraPlayerDesign.SpaceXs.value,
            sideReserveDp = HeaderSideReserve.value
        )
        val headerCentered = headerPolicy.centerLocked

        val headerLeading: @Composable () -> Unit = {
            if (appleMusicPlayer) {
                PlayerGlassIconButton(
                    icon = Icons.Rounded.KeyboardArrowDown,
                    contentDescription = strings.collapsePlayer,
                    size = headerButtonSize,
                    iconSize = 24.dp,
                    fill = headerButtonFill,
                    tint = headerTint,
                    borderTop = headerButtonBorder,
                    borderBottom = headerButtonBorder,
                    onClick = collapseActions.collapse
                )
            } else {
                Box(
                    Modifier
                        .size(LevyraPlayerDesign.MinimumTouchTarget)
                        .clearAndSetSemantics {
                            contentDescription = strings.collapsePlayer
                            onClick(label = strings.collapsePlayer) {
                                collapseActions.collapse()
                                true
                            }
                        }
                )
            }
        }
        val headerCenter: @Composable () -> Unit = {
            if (track != null && (track.videoUrl.isNotBlank() || track.counterpartVideoId.isNotBlank())) {
                modeSwitchContent?.invoke()
            } else {
                PlayerSourceEyebrow(
                    label = strings.playingFrom,
                    source = track?.source ?: "LEVYRA",
                    surfaces = surfaces
                )
            }
        }
        val headerTrailing: @Composable () -> Unit = {
            if (state.isVideoMode && track != null) {
                var videoOptionsOpen by remember(track.id) { mutableStateOf(false) }
                PlayerGlassIconButton(
                    icon = Icons.Rounded.Tune,
                    contentDescription = strings.videoOptions,
                    size = headerButtonSize,
                    iconSize = 20.dp,
                    fill = headerButtonFill,
                    tint = if (state.selectedVideoSubtitleId != null) surfaces.activeContent else headerTint,
                    borderTop = headerButtonBorder,
                    borderBottom = headerButtonBorder,
                    onClick = {
                        if (!liveRadio) viewModel.loadVideoSources()
                        videoOptionsOpen = true
                    }
                )
                if (videoOptionsOpen) {
                    val videoSources by viewModel.videoSources.collectAsStateWithLifecycle()
                    VideoOptionsSheet(
                        quality = state.videoQuality,
                        subtitles = track.videoSubtitleTracks,
                        selectedSubtitleId = state.selectedVideoSubtitleId,
                        sources = videoSources,
                        showSources = !liveRadio,
                        switching = state.isResolving,
                        onPictureInPicture = {
                            videoOptionsOpen = false
                            LevyraPipBridge.enter()
                        },
                        onQuality = viewModel::selectVideoQuality,
                        onSubtitle = viewModel::selectVideoSubtitle,
                        onSource = { videoId ->
                            videoOptionsOpen = false
                            viewModel.selectVideoSource(videoId)
                        },
                        onDismiss = { videoOptionsOpen = false }
                    )
                }
            }
            if (track != null && LevyraIsQobuz) {
                QobuzPlayerMoreButton(strings.more) { showActions = true }
            } else if (track != null && appleMusicPlayer && liveRadio) {
                PlayerGlassIconButton(
                    icon = PlayerIcons.more,
                    contentDescription = strings.more,
                    size = headerButtonSize,
                    iconSize = 22.dp,
                    fill = headerButtonFill,
                    tint = headerTint,
                    borderTop = headerButtonBorder,
                    borderBottom = headerButtonBorder,
                    onClick = { showActions = true }
                )
            } else if (track != null && !appleMusicPlayer) {
                Box(
                    modifier = Modifier
                        .size(LevyraPlayerDesign.MinimumTouchTarget)
                        .levyraPressable(
                            onClick = { showActions = true },
                            role = Role.Button,
                            pressedScale = LevyraPressScale.Control
                        )
                        .clearAndSetSemantics { contentDescription = strings.more },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = PlayerIcons.more,
                        contentDescription = null,
                        tint = headerTint.copy(alpha = HeaderMoreAlpha),
                        modifier = Modifier.size(HeaderMoreGlyph)
                    )
                }
            }
        }

        val headerRow: @Composable (Boolean) -> Unit = { centered ->
            if (centered) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(LevyraPlayerDesign.MinimumTouchTarget)
                ) {
                    Row(
                        modifier = Modifier.align(Alignment.CenterStart),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(LevyraPlayerDesign.SpaceXs)
                    ) { headerLeading() }
                    Box(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(horizontal = HeaderSideReserve),
                        contentAlignment = Alignment.Center
                    ) { headerCenter() }
                    Row(
                        modifier = Modifier.align(Alignment.CenterEnd),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(LevyraPlayerDesign.SpaceXs)
                    ) { headerTrailing() }
                }
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(LevyraPlayerDesign.MinimumTouchTarget),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(LevyraPlayerDesign.SpaceXs)
                ) {
                    headerLeading()
                    Box(
                        modifier = Modifier.weight(1f),
                        contentAlignment = Alignment.Center
                    ) { headerCenter() }
                    headerTrailing()
                }
            }
        }
        val headerBlock: @Composable () -> Unit = { headerRow(headerCentered) }

        val stageGestureBlock: @Composable (Track, Modifier) -> Unit = { activeTrack, gestureModifier ->
            val videoGesturesEnabled = state.isVideoMode && activeTrack.videoUrl.isNotBlank()
            val gesturesAllowed = !liveRadio &&
                (state.interfaceSettings.playerGesturesEnabled || videoGesturesEnabled) &&
                !videoFullscreen &&
                lyricsFlip.playerSettled
            Box(modifier = gestureModifier) {
                if (gesturesAllowed && gestureLayerContent != null) {
                    gestureLayerContent(
                        activeTrack,
                        PlayerGestureConfig(
                            trackId = activeTrack.id,
                            settings = state.interfaceSettings,
                            playbackSpeed = state.playbackSpeed,
                            environment = PlayerGestureEnvironment(
                                activity = playerActivity,
                                audioManager = audioManager,
                                brightnessLabel = strings.brightness,
                                volumeLabel = strings.volume,
                                rightToLeft = rightToLeft
                            )
                        ),
                        PlayerGestureMediaActions(
                            seekBy = { delta ->
                                viewModel.seekBy(delta)
                                hapticFeedback.perform(LevyraHapticAction.TrackSwipe)
                                mediaSeekFeedbackMs = delta
                                mediaSeekFeedbackEvent += 1
                            },
                            togglePlay = viewModel::togglePlay,
                            next = viewModel::next,
                            previous = viewModel::previous,
                            swipeOffset = { offset -> swipe.follow(activeTrack.id, offset) },
                            swipeSettled = { committed -> swipe.release(committed, carry = false) },
                            temporarySpeed = viewModel::setTemporaryPlaybackSpeed
                        ),
                        PlayerGestureUiActions(
                            feedback = { message ->
                                gestureFeedback = message
                                gestureFeedbackEvent += 1
                            },
                            haptic = {
                                hapticFeedback.perform(LevyraHapticAction.TrackSwipe)
                            },
                            toggleFavorite = { viewModel.toggleFavorite(activeTrack) },
                            openQueue = viewModel::openQueue,
                            openLyrics = viewModel::openLyrics,
                            collapse = collapseActions,
                            artworkPreview = if (artworkPreviewAvailable) {
                                { showArtworkPreview = true }
                            } else {
                                null
                            }
                        ),
                        videoTransform.takeIf { videoGesturesEnabled },
                        Modifier.matchParentSize()
                    )
                }
                PlayerGestureFeedbackPill(
                    text = gestureFeedback,
                    modifier = Modifier.align(Alignment.Center)
                )
                if (state.audioSettings.autoMixEnabled && !state.isVideoMode && !liveRadio) {
                    AutoMixPlayerIndicator(
                        onOpen = viewModel::openAutoMixStudio,
                        modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = LevyraPlayerDesign.SpaceMd)
                    )
                }
            }
        }

        if (showArtworkPreview && artworkPreviewAvailable && track != null) {
            ArtworkPreviewOverlay(
                artworkUrl = artworkUrl,
                title = track.title,
                previewLabel = strings.artworkPreview,
                closeLabel = strings.close,
                saveLabel = strings.saveArtwork,
                savedMessage = strings.artworkSaved,
                saveFailedMessage = strings.artworkSaveFailed,
                onFeedback = { message ->
                    gestureFeedback = message
                    gestureFeedbackEvent += 1
                },
                onDismiss = { showArtworkPreview = false }
            )
        }

        val mediaHeroBlock: @Composable (Track, Dp, Dp?) -> Unit = { activeTrack, heroSize, cornerOverride ->
            val artworkCorner = cornerOverride ?: LevyraPlayerShapes.artworkCorner(heroSize)
            Box(
                modifier = if (state.isVideoMode) {
                    Modifier.aspectRatio(16f / 9f)
                } else {
                    Modifier.size(heroSize)
                },
                contentAlignment = Alignment.Center
            ) {
                if (state.isVideoMode && activeTrack.videoUrl.isNotBlank() && videoSurfaceContent != null) {
                    val zoom = videoTransform.value
                    if (!videoFullscreen) {
                        val videoShape = RoundedCornerShape(cornerOverride ?: LevyraPlayerDesign.CornerMd)
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer {
                                    scaleX = artScale
                                    scaleY = artScale
                                    translationY = artOffset.toPx()
                                    shadowElevation = 24.dp.toPx()
                                    shape = videoShape
                                    clip = true
                                }
                        ) {
                            videoSurfaceContent(
                                activeTrack,
                                Modifier
                                    .matchParentSize()
                                    .graphicsLayer {
                                        scaleX = zoom.scale
                                        scaleY = zoom.scale
                                        translationX = zoom.offsetX
                                        translationY = zoom.offsetY
                                    }
                            )
                        }
                    }
                } else {
                    PlayerArtworkHero(
                        track = activeTrack,
                        artworkUrl = artworkUrl,
                        motionArtwork = state.motionArtwork,
                        livingArtwork = livingArtwork.takeUnless { appleMusicPlayer },
                        animationsEnabled = animated && !state.isVideoMode,
                        motionEnabled = motionEnabled && !lyricsFlip.lyricsSettled,
                        isPlaying = state.isPlaying,
                        cornerRadius = artworkCorner,
                        canvasQuality = state.interfaceSettings.canvasQuality,
                        morphAnchors = morphAnchors,
                        morphActive = morphActive,
                        swipeOffset = swipeOffset,
                        artScale = artScale,
                        artOffset = artOffset,
                        glowColor = if (!nocturne && (deckLayout == PlayerDeckLayout.Levyra || deckLayout == PlayerDeckLayout.Cinema || deckLayout == PlayerDeckLayout.Pulse || deckLayout == PlayerDeckLayout.Ember)) primary else Color.Transparent,
                        modifier = Modifier
                            .fillMaxSize()
                            .playerLyricsFlipFace(
                                state = lyricsFlip,
                                back = false,
                                depth = lyricsFlipDepth,
                                rightToLeft = rightToLeft
                            ),
                        dynamicBackdropEnabled = motionBackdropVisible && fixedAccents == null,
                        onDynamicBackdropPalette = acceptDynamicBackdropPalette,
                        staticPresentation = LevyraIsSpotify,
                        staticArtworkMotion = deckLayout != PlayerDeckLayout.Ember
                    )
                    if (lyricsFlipAvailable && lyricsFlip.lyricsComposed) {
                        WithPlaybackTick(viewModel.playbackTick) { tick ->
                            PlayerLyricsCard(
                                trackId = activeTrack.id,
                                lines = state.lyrics,
                                synced = state.lyricsSynced,
                                loading = state.lyricsLoading,
                                positionMs = tick.positionMs,
                                isPlaying = state.isPlaying,
                                playbackSpeed = state.playbackSpeed,
                                latencyProfiles = state.lyricsLatencyProfiles,
                                interactive = lyricsFlip.lyricsSettled,
                                animated = animated,
                                cornerRadius = artworkCorner,
                                surfaces = surfaces,
                                accent = primaryTarget,
                                onSeekToMs = { positionMs ->
                                    if (state.durationMs > 0L) {
                                        viewModel.seekTo((positionMs.toFloat() / state.durationMs.toFloat()).coerceIn(0f, 1f))
                                    }
                                },
                                onShowArtwork = { lyricsFlip.show(PlayerLyricsFace.Player, lyricsFlipDepth) },
                                onOpenFullLyrics = viewModel::openLyrics,
                                modifier = Modifier
                                    .matchParentSize()
                                    .zIndex(19f)
                                    .then(lyricsFlipSwipeModifier)
                                    .playerLyricsFlipFace(
                                        state = lyricsFlip,
                                        back = true,
                                        depth = lyricsFlipDepth,
                                        rightToLeft = rightToLeft,
                                        frontVisible = true
                                    )
                            )
                        }
                    }
                }

                val videoGesturesEnabled = state.isVideoMode && activeTrack.videoUrl.isNotBlank()
                if (!deckOwnsStageGestures) {
                    stageGestureBlock(
                        activeTrack,
                        Modifier
                            .matchParentSize()
                            .zIndex(if (videoGesturesEnabled) 21f else 20f)
                    )
                }

                if (videoGesturesEnabled && !videoFullscreen) {
                    PlayerGlassIconButton(
                        icon = Icons.Rounded.Fullscreen,
                        contentDescription = strings.enterImmersive,
                        size = LevyraPlayerDesign.HeaderButton,
                        iconSize = 21.dp,
                        fill = Color.Black.copy(alpha = 0.42f),
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(end = LevyraPlayerDesign.SpaceSm, bottom = LevyraPlayerDesign.SpaceSm)
                            .zIndex(23f),
                        onClick = { videoFullscreen = true }
                    )
                }

            }
        }

        val stageBlock: @Composable (Track, Modifier, Dp?) -> Unit = { activeTrack, stageModifier, stageCorner ->
            BoxWithConstraints(
                modifier = stageModifier
                    .fillMaxWidth()
                    .onGloballyPositioned { coordinates ->
                        val root = rootCoordinates ?: return@onGloballyPositioned
                        if (!root.isAttached || !coordinates.isAttached) return@onGloballyPositioned
                        val top = root.localPositionOf(coordinates, Offset.Zero).y.roundToInt()
                        val bottom = top + coordinates.size.height
                        if (top != stageTopPx) stageTopPx = top
                        if (bottom != stageBottomPx) stageBottomPx = bottom
                    },
                contentAlignment = Alignment.Center
            ) {
                val heroSize = minOf(maxWidth, maxHeight, artworkCap)
                if (heroSize > 0.dp) {
                    mediaHeroBlock(activeTrack, heroSize, stageCorner)
                }
            }
        }

        val metadataBlock: @Composable (Track) -> Unit = { activeTrack ->
            if (activeTrack.isLiveRadio()) {
                PlayerLiveRadioMetadata(
                    track = activeTrack,
                    station = state.liveRadioStation,
                    animated = animated,
                    nowPlaying = when {
                        state.isResolving && state.liveRadioReconnectAttempt > 0 -> LevyraLiveRadioCatalog.reconnecting(strings.code)
                        else -> state.playerError ?: state.liveRadioNowPlaying
                    },
                    liveLabel = liveRadioStrings.live,
                    details = state.liveRadioStation?.let { station ->
                        listOf(station.country, station.language, station.qualityLabel)
                            .filter(String::isNotBlank)
                            .joinToString(" · ")
                    }.orEmpty(),
                    surfaces = surfaces,
                    compact = compactPlayer
                )
            } else {
                PlayerTrackMetadata(
                    track = activeTrack,
                    isFavorite = activeTrack.id in state.favoriteIds,
                    surfaces = surfaces,
                    animationsEnabled = animated,
                    stepDirection = stepDirection,
                    compact = compactPlayer,
                    openArtistLabel = strings.openArtist,
                    favoritesLabel = strings.favoritesPlain,
                    onArtistClick = { viewModel.openPlayerArtist(activeTrack, artistHits, artistPicker) },
                    onToggleFavorite = { viewModel.toggleFavorite(activeTrack) },
                    modifier = lyricsFlipSwipeModifier,
                    moreLabel = strings.more,
                    onMore = { showActions = true }.takeIf { appleMusicPlayer }
                )
            }
        }

        val mixChapters by viewModel.mixChapters.collectAsStateWithLifecycle()
        val progressBlock: @Composable (PlayerProgressStyle) -> Unit = { style ->
            WithPlaybackTick(viewModel.playbackTick) { tick ->
                Column(modifier = Modifier.fillMaxWidth()) {
                    mixChapters?.takeIf { LevyraIsDefaultSkin && !liveRadio }?.let { chapters ->
                        MixChapterStrip(
                            chapters = chapters,
                            positionMs = tick.positionMs,
                            activeColor = if (nocturne) primary else heroTone,
                            inactiveColor = LevyraPlayerDesign.TrackInactive,
                            contentColor = surfaces.content,
                            animated = animated,
                            onOpen = viewModel::openMixChapters
                        )
                    }
                    if (liveRadio) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = LevyraPlayerDesign.SpaceMd)
                                .height(LevyraPlayerDesign.TrackHeight)
                                .background(
                                    heroTone.copy(alpha = if (state.isResolving) 0.36f else 0.9f),
                                    CircleShape
                                )
                        )
                    } else {
                        PlayerProgress(
                            positionMs = tick.positionMs,
                            bufferedPositionMs = tick.bufferedPositionMs,
                            durationMs = state.durationMs,
                            activeColor = if (nocturne) primary else heroTone,
                            secondaryColor = secondary,
                            surfaces = surfaces,
                            isPlaying = state.isPlaying,
                            playbackSpeed = state.playbackSpeed.coerceIn(0.5f, 2f),
                            animationsEnabled = animated,
                            motionActive = !motionSuspended,
                            compact = compactPlayer,
                            onSeek = viewModel::seekTo,
                            style = style
                        )
                    }
                }
            }
        }

        val transportBlock: @Composable () -> Unit = {
            if (liveRadio) {
                val radioFavorites by viewModel.favoriteRadioStations.collectAsStateWithLifecycle(initialValue = emptyList())
                PlayerLiveRadioTransportBar(
                    isPlaying = state.isPlaying,
                    isResolving = state.isResolving,
                    surfaces = surfaces,
                    compact = compactPlayer,
                    animated = animated,
                    useAuraPlayPause = !nocturne && visualMode.usesAuraPlayPause(),
                    useExpressivePlayPill = !nocturne && visualMode.usesExpressivePlayPill(),
                    labels = playerControlLabels,
                    stopLabel = strings.close,
                    canSkip = liveRadioSkipAvailable(radioFavorites, track?.id),
                    onStop = viewModel::closePlayer,
                    onPrevious = viewModel::previous,
                    onTogglePlay = viewModel::togglePlay,
                    onNext = viewModel::next
                )
            } else {
                PlayerTransportBar(
                    isPlaying = state.isPlaying,
                    isResolving = state.isResolving,
                    shuffleOn = state.shuffleEnabled,
                    repeatMode = state.repeatMode,
                    surfaces = surfaces,
                    compact = compactPlayer,
                    animated = animated,
                    useAuraPlayPause = !nocturne && visualMode.usesAuraPlayPause(),
                    useExpressivePlayPill = !nocturne && visualMode.usesExpressivePlayPill(),
                    labels = playerControlLabels,
                    onShuffle = viewModel::toggleShuffle,
                    onPrevious = viewModel::previous,
                    onTogglePlay = viewModel::togglePlay,
                    onNext = viewModel::next,
                    onRepeat = viewModel::toggleRepeat
                )
            }
        }

        val dockActionsFor: @Composable (Track) -> List<PlayerDockAction> = { activeTrack ->
            val isDownloaded = activeTrack.id in state.downloadedTrackIds
            val playerIcons = PlayerIcons
            val localMode = com.luc4n3x.levyra.ui.localmode.LocalLevyraLocalMode.current
            remember(
                playerIcons,
                activeTrack.id,
                state.showLyrics,
                state.isVideoMode,
                state.isOfflineExporting,
                isDownloaded,
                selectedVisualMode,
                visualMode,
                nocturne,
                LevyraSkinManagesLayout,
                LevyraSkinLabel,
                strings,
                viewModel,
                hapticFeedback,
                localMode,
                state.interfaceSettings.playerComments
            ) {
                val baseActions = playerDockActions(
                    icons = playerIcons,
                    strings = strings,
                    visualMode = selectedVisualMode,
                    presentedMode = visualMode,
                    showLyrics = state.showLyrics,
                    videoMode = state.isVideoMode,
                    isDownloaded = isDownloaded,
                    isExporting = state.isOfflineExporting,
                    onLyrics = viewModel::openLyrics,
                    onQueue = viewModel::openQueue,
                    onOpenDeck = { showDeck = true },
                    onDownload = if (isDownloaded) {
                        { downloadRemovalTrackId = activeTrack.id }
                    } else {
                        viewModel::exportCurrentTrack
                    }
                ).let { actions -> if (localMode) actions.filterNot { it.key == "download" } else actions }
                baseActions + if (!localMode && com.luc4n3x.levyra.ui.theme.LevyraIsYouTubeMusic) {
                    youTubeMusicPlayerExtraActions(
                        icons = playerIcons,
                        strings = strings,
                        onComments = viewModel::openYoutubeComments.takeIf { state.interfaceSettings.playerComments },
                        onSave = onOpenPlaylistDialog?.let { open -> { open(activeTrack) } },
                        onShare = { shareTrack(playerContext, activeTrack, strings) },
                        onMix = {
                            viewModel.startSongRadio()
                            viewModel.openQueue()
                        }
                    )
                } else {
                    emptyList()
                }
            }
        }

        val dockBlock: @Composable (Track) -> Unit = { activeTrack ->
            PlayerActionDock(
                actions = dockActionsFor(activeTrack),
                surfaces = surfaces,
                compact = compactPlayer,
                animated = animated
            )
        }

        val playerLocalMode = com.luc4n3x.levyra.ui.localmode.LocalLevyraLocalMode.current
        val commentsTeaser = track?.takeIf { !playerLocalMode && commentsEnabled && !it.isLiveRadio() }?.let { current ->
            val engagement = state.youtubeEngagement
            val comments = engagement.comments
            PlayerCommentsTeaser(
                trackId = current.id,
                countBadge = com.luc4n3x.levyra.ui.youtubeCommentCountBadge(comments.countText),
                topComments = if (comments.videoId == engagement.videoId) comments.items.take(3) else emptyList(),
                loading = comments.loading,
                fallbackText = strings.tapToOpenComments,
                onOpen = viewModel::openYoutubeComments
            ).takeIf { engagement.videoId.isNotBlank() && !comments.disabled }
        }
        val engagementContent: (@Composable (Track) -> Unit)? = commentsTeaser?.let { teaser ->
            { activeTrack -> if (activeTrack.id == teaser.trackId) PlayerCommentsTeaserCard(teaser, surfaces) }
        }
        val playerEngagementContent = if (state.interfaceSettings.playerComments) engagementContent else null

        val controlsTailBlock: @Composable ColumnScope.(Track) -> Unit = { activeTrack ->
            if (!activeTrack.isLiveRadio()) {
                playerEngagementContent?.invoke(activeTrack)
            }
            Spacer(modifier = Modifier.height(if (compactPlayer) LevyraPlayerDesign.SpaceXs else LevyraPlayerDesign.SpaceSm))
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                progressBlock(PlayerProgressStyle.Classic)
            }
            errorContent?.invoke()
            Spacer(modifier = Modifier.height(if (compactPlayer) LevyraPlayerDesign.SpaceXs else LevyraPlayerDesign.SpaceMd))
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                transportBlock()
            }
            if (!activeTrack.isLiveRadio()) {
                Spacer(modifier = Modifier.height(if (compactPlayer) LevyraPlayerDesign.SpaceMd else LevyraPlayerDesign.SpaceLg + LevyraPlayerDesign.SpaceXs))
                dockBlock(activeTrack)
            }
        }

        val controlsBlock: @Composable ColumnScope.(Track) -> Unit = { activeTrack ->
            metadataBlock(activeTrack)
            controlsTailBlock(activeTrack)
        }

        val rootModifier = Modifier
            .fillMaxSize()
            .onGloballyPositioned { rootCoordinates = it }

        val deckSlots = PlayerDeckSlots(
            header = headerBlock,
            stage = stageBlock,
            gestures = stageGestureBlock,
            controls = controlsBlock,
            controlsWithoutMetadata = controlsTailBlock,
            engagement = { activeTrack ->
                if (!activeTrack.isLiveRadio() && playerEngagementContent != null) {
                    playerEngagementContent(activeTrack)
                    Spacer(modifier = Modifier.height(if (compactPlayer) LevyraPlayerDesign.SpaceXs else LevyraPlayerDesign.SpaceSm))
                }
            },
            progress = { style ->
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    progressBlock(style)
                }
                errorContent?.invoke()
            },
            dock = dockBlock,
            dockActions = dockActionsFor,
            addToPlaylist = onOpenPlaylistDialog,
            status = { errorContent?.invoke() },
            headerTrailing = headerTrailing,
            modeSwitch = {
                if (track != null && (track.videoUrl.isNotBlank() || track.counterpartVideoId.isNotBlank())) modeSwitchContent?.invoke()
            },
            lyricsPreview = track?.takeIf { (LevyraIsSpotify || com.luc4n3x.levyra.ui.theme.LevyraIsMono) && state.lyrics.isNotEmpty() }?.let { current ->
                PlayerLyricsPreview(current.id, state.lyrics, state.lyricsSynced, viewModel.playbackTick, viewModel::openLyrics)
            },
            artistPanel = track?.takeIf { (LevyraIsSpotify || LevyraIsQobuz || com.luc4n3x.levyra.ui.theme.LevyraIsMono) && !it.isLiveRadio() }?.let { current ->
                PlayerArtistPanel(
                    trackId = current.id,
                    trackTitle = current.title,
                    artistName = artistHits.list.firstOrNull()?.name ?: current.artist,
                    profile = spotifyArtistProfile,
                    writers = creditWriters?.takeIf { it.first == current.id }?.second.orEmpty(),
                    onOpenArtist = { viewModel.openArtist(current) },
                    onOpenRelated = { hit -> viewModel.openArtist(hit) },
                    onSongRadio = viewModel::startSongRadio,
                    onCredits = { showTrackCredits = true },
                    songRadioEnabled = !state.jam.isActive || state.jam.isHost
                )
            }
        )
        val deckModifier = rootModifier
            .widthIn(max = detailMaxWidth)
            .align(Alignment.TopCenter)

        if ((LevyraIsPrism || velvetAppleMusic) && track != null && (!state.isVideoMode || appleMusicPlayer) && !liveRadio && (playerPane != LevyraPlayerPane.SideBySide || appleMusicPlayer)) {
            if (com.luc4n3x.levyra.ui.theme.LevyraIsMono) {
                MonoPlayerScene(
                    track, deckSlots, artworkCap, state.isPlaying,
                    metadata = { metadataBlock(track) }, transport = transportBlock,
                    actions = MonoPlayerActions(
                        sleepActive = state.sleepTimerMinutes > 0 || state.sleepTimerEndOfTrack,
                        onOutput = { showAudioRouteCenter = true },
                        onSleepTimer = viewModel::openSleepTimer,
                        onShare = { shareTrack(playerContext, track, strings) },
                        onQueue = viewModel::openQueue,
                        onLyrics = viewModel::openLyrics,
                        similar = similarSongsContent
                    ),
                    modifier = deckModifier,
                    motionSuspended = motionSuspended
                )
            } else if (LevyraIsYouTubeMusic) {
                YouTubeMusicPlayerScene(
                    track, deckSlots, artworkCap, state.isPlaying,
                    metadata = { metadataBlock(track) }, transport = transportBlock, modifier = deckModifier,
                    canvas = AppleMusicCanvas(state.motionArtwork, motionEnabled && !lyricsFlip.lyricsSettled, state.interfaceSettings.canvasQuality, livingArtwork = null)
                )
            } else             if (appleMusicPlayer) {
                AppleMusicPlayerScene(
                    track, deckSlots, artworkCap, state.isPlaying,
                    metadata = { metadataBlock(track) }, transport = transportBlock, modifier = deckModifier,
                    canvas = appleMusicCanvas,
                    video = state.isVideoMode,
                    showVolume = !velvetAppleMusic || state.interfaceSettings.playerVolumeBar
                )
            } else {
                PrismPlayerScene(
                    track, deckSlots, artworkCap,
                    metadata = { metadataBlock(track) },
                    transport = transportBlock,
                    modifier = deckModifier,
                    playing = state.isPlaying,
                    playbackTick = viewModel.playbackTick,
                    durationMs = state.durationMs,
                    hasCanvas = state.motionArtwork != null && motionEnabled,
                    motionSuspended = motionSuspended
                )
            }
        } else if (deckLayout == PlayerDeckLayout.Aura && track != null) {
            PlayerAuraDeck(
                track = track,
                slots = deckSlots,
                artworkUrl = artworkUrl,
                motionArtwork = state.motionArtwork,
                livingArtwork = livingArtwork,
                motionEnabled = motionEnabled,
                canvasQuality = state.interfaceSettings.canvasQuality,
                isFavorite = track.id in state.favoriteIds,
                isDownloaded = track.id in state.downloadedTrackIds,
                isPlaying = state.isPlaying,
                isResolving = state.isResolving,
                playbackTick = viewModel.playbackTick,
                durationMs = state.durationMs,
                labels = playerControlLabels,
                animated = animated,
                showVolume = state.interfaceSettings.playerVolumeBar,
                onCollapse = collapseActions.collapse,
                onMore = { showActions = true },
                onArtistClick = { viewModel.openPlayerArtist(track, artistHits, artistPicker) },
                onToggleFavorite = { viewModel.toggleFavorite(track) },
                onDownload = {
                    if (track.id in state.downloadedTrackIds) downloadRemovalTrackId = track.id else viewModel.exportCurrentTrack()
                },
                onSeek = viewModel::seekTo,
                onPrevious = viewModel::previous,
                onTogglePlay = viewModel::togglePlay,
                onNext = viewModel::next,
                headlineModifier = lyricsFlipSwipeModifier,
                modifier = rootModifier
            )
        } else if (deckLayout == PlayerDeckLayout.Stack && track != null) {
            PlayerStackDeck(
                track = track,
                gesturesEnabled = state.interfaceSettings.playerGesturesEnabled,
                slots = deckSlots,
                surfaces = surfaces,
                accent = heroTone,
                artworkColors = Color(activePalette.start) to Color(activePalette.end),
                queue = state.queue,
                queueIndex = state.queueCurrentIndex,
                shuffleOn = state.shuffleEnabled,
                repeatMode = state.repeatMode,
                swipeEnabled = state.interfaceSettings.swipeTrackChangeEnabled,
                playbackTick = viewModel.playbackTick,
                durationMs = state.durationMs,
                onSeek = viewModel::seekTo,
                isFavorite = track.id in state.favoriteIds,
                isPlaying = state.isPlaying,
                isResolving = state.isResolving,
                labels = playerControlLabels,
                animated = animated,
                compact = compactPlayer,
                scrollable = !fitsViewport,
                gutter = gutter,
                artworkCap = artworkCap,
                stepDirection = stepDirection,
                stageOverlay = state.isVideoMode || state.motionArtwork != null || track.isLiveRadio(),
                onArtistClick = { viewModel.openPlayerArtist(track, artistHits, artistPicker) },
                onToggleFavorite = { viewModel.toggleFavorite(track) },
                onShuffle = viewModel::toggleShuffle,
                onPrevious = viewModel::previous,
                onTogglePlay = viewModel::togglePlay,
                onNext = viewModel::next,
                onRepeat = viewModel::toggleRepeat,
                onOpenQueue = viewModel::openQueue,
                headlineModifier = lyricsFlipSwipeModifier,
                modifier = deckModifier
            )
        } else if (deckLayout == PlayerDeckLayout.Folio && track != null) {
            PlayerFolioDeck(
                track = track,
                slots = deckSlots,
                surfaces = surfaces,
                isFavorite = track.id in state.favoriteIds,
                isPlaying = state.isPlaying,
                isResolving = state.isResolving,
                shuffleOn = state.shuffleEnabled,
                labels = playerControlLabels,
                animated = animated,
                compact = compactPlayer,
                scrollable = !fitsViewport,
                gutter = gutter,
                artworkCap = artworkCap,
                onArtistClick = { viewModel.openPlayerArtist(track, artistHits, artistPicker) },
                onToggleFavorite = { viewModel.toggleFavorite(track) },
                onShuffle = viewModel::toggleShuffle,
                onPrevious = viewModel::previous,
                onTogglePlay = viewModel::togglePlay,
                onNext = viewModel::next,
                headlineModifier = lyricsFlipSwipeModifier,
                modifier = deckModifier
            )
        } else if (deckLayout == PlayerDeckLayout.Cinema && track != null) {
            PlayerCinemaDeck(
                track = track,
                shuffleOn = state.shuffleEnabled,
                repeatMode = state.repeatMode,
                onShuffle = viewModel::toggleShuffle,
                onRepeat = viewModel::toggleRepeat,
                artworkUrl = artworkUrl,
                slots = deckSlots,
                surfaces = surfaces,
                accent = heroTone,
                lyrics = PlayerCinemaLyrics(
                    trackId = state.currentTrack?.id.orEmpty(),
                    lines = state.lyrics,
                    synced = state.lyricsSynced,
                    playbackTick = viewModel.playbackTick,
                    playbackSpeed = state.playbackSpeed,
                    latencyProfiles = state.lyricsLatencyProfiles
                ),
                isFavorite = track.id in state.favoriteIds,
                isPlaying = state.isPlaying,
                isResolving = state.isResolving,
                labels = playerControlLabels,
                animated = animated,
                compact = compactPlayer,
                scrollable = !fitsViewport,
                gutter = gutter,
                artworkCap = artworkCap,
                stepDirection = stepDirection,
                onArtistClick = { viewModel.openPlayerArtist(track, artistHits, artistPicker) },
                onToggleFavorite = { viewModel.toggleFavorite(track) },
                onPrevious = viewModel::previous,
                onTogglePlay = viewModel::togglePlay,
                onNext = viewModel::next,
                headlineModifier = lyricsFlipSwipeModifier,
                modifier = deckModifier,
                motionSuspended = motionSuspended
            )
        } else if (deckLayout == PlayerDeckLayout.Ember && track != null) {
            PlayerEmberDeck(
                track = track,
                slots = deckSlots,
                surfaces = surfaces,
                accent = heroTone,
                isFavorite = track.id in state.favoriteIds,
                isPlaying = state.isPlaying,
                isResolving = state.isResolving,
                shuffleOn = state.shuffleEnabled,
                repeatMode = state.repeatMode,
                labels = playerControlLabels,
                animated = animated,
                compact = compactPlayer,
                scrollable = !fitsViewport,
                gutter = gutter,
                artworkCap = artworkCap,
                stepDirection = stepDirection,
                onArtistClick = { viewModel.openPlayerArtist(track, artistHits, artistPicker) },
                onToggleFavorite = { viewModel.toggleFavorite(track) },
                onShuffle = viewModel::toggleShuffle,
                onPrevious = viewModel::previous,
                onTogglePlay = viewModel::togglePlay,
                onNext = viewModel::next,
                onRepeat = viewModel::toggleRepeat,
                headlineModifier = lyricsFlipSwipeModifier,
                modifier = deckModifier
            )
        } else if (deckLayout == PlayerDeckLayout.Flow && track != null) {
            PlayerFlowDeck(
                track = track,
                slots = deckSlots,
                surfaces = surfaces,
                isFavorite = track.id in state.favoriteIds,
                isPlaying = state.isPlaying,
                isResolving = state.isResolving,
                shuffleOn = state.shuffleEnabled,
                repeatMode = state.repeatMode,
                labels = playerControlLabels,
                animated = animated,
                compact = compactPlayer,
                scrollable = !fitsViewport,
                gutter = gutter,
                artworkCap = artworkCap,
                stepDirection = stepDirection,
                onArtistClick = { viewModel.openPlayerArtist(track, artistHits, artistPicker) },
                onToggleFavorite = { viewModel.toggleFavorite(track) },
                onShuffle = viewModel::toggleShuffle,
                onPrevious = viewModel::previous,
                onTogglePlay = viewModel::togglePlay,
                onNext = viewModel::next,
                onRepeat = viewModel::toggleRepeat,
                headlineModifier = lyricsFlipSwipeModifier,
                modifier = deckModifier
            )
        } else if (deckLayout == PlayerDeckLayout.Expressive && track != null) {
            PlayerExpressiveDeck(
                track = track,
                slots = deckSlots,
                surfaces = surfaces,
                isFavorite = track.id in state.favoriteIds,
                isPlaying = state.isPlaying,
                isResolving = state.isResolving,
                shuffleOn = state.shuffleEnabled,
                repeatMode = state.repeatMode,
                labels = playerControlLabels,
                animated = animated,
                compact = compactPlayer,
                scrollable = !fitsViewport,
                gutter = gutter,
                onArtistClick = { viewModel.openPlayerArtist(track, artistHits, artistPicker) },
                onToggleFavorite = { viewModel.toggleFavorite(track) },
                onShuffle = viewModel::toggleShuffle,
                onPrevious = viewModel::previous,
                onTogglePlay = viewModel::togglePlay,
                onNext = viewModel::next,
                onRepeat = viewModel::toggleRepeat,
                headlineModifier = lyricsFlipSwipeModifier,
                modifier = deckModifier,
                motionActive = !motionSuspended
            )
        } else if (deckLayout == PlayerDeckLayout.Turntable && track != null) {
            PlayerTurntableDeck(
                track = track,
                slots = deckSlots,
                surfaces = surfaces,
                accent = heroTone,
                isFavorite = track.id in state.favoriteIds,
                isPlaying = state.isPlaying,
                isResolving = state.isResolving,
                engagementAvailability = turntableEngagementAvailability(
                    hasTeaser = playerEngagementContent != null,
                    comments = state.youtubeEngagement.comments,
                    isResolving = state.isResolving
                ),
                engagementReserved = state.interfaceSettings.playerComments,
                shuffleOn = state.shuffleEnabled,
                repeatMode = state.repeatMode,
                playbackTick = viewModel.playbackTick,
                durationMs = state.durationMs,
                labels = playerControlLabels,
                animated = animated && !motionSuspended,
                compact = compactPlayer,
                scrollable = !fitsViewport,
                gutter = gutter,
                stepDirection = stepDirection,
                onArtistClick = { viewModel.openPlayerArtist(track, artistHits, artistPicker) },
                onToggleFavorite = { viewModel.toggleFavorite(track) },
                onShuffle = viewModel::toggleShuffle,
                onPrevious = viewModel::previous,
                onTogglePlay = viewModel::togglePlay,
                onNext = viewModel::next,
                onRepeat = viewModel::toggleRepeat,
                onSeek = viewModel::seekTo,
                headlineModifier = lyricsFlipSwipeModifier,
                modifier = deckModifier
            )
        } else if (deckLayout == PlayerDeckLayout.Pulse && track != null) {
            PlayerPulseDeck(
                track = track,
                slots = deckSlots,
                surfaces = surfaces,
                accent = heroTone,
                isFavorite = track.id in state.favoriteIds,
                isPlaying = state.isPlaying,
                isResolving = state.isResolving,
                shuffleOn = state.shuffleEnabled,
                repeatMode = state.repeatMode,
                labels = playerControlLabels,
                queuePosition = playerDeckQueuePosition(state.queue, track.id),
                seekStepMs = state.interfaceSettings.doubleTapSeekSeconds * 1_000L,
                animated = animated,
                compact = compactPlayer,
                scrollable = !fitsViewport,
                gutter = gutter,
                artworkCap = artworkCap,
                stepDirection = stepDirection,
                onArtistClick = { viewModel.openPlayerArtist(track, artistHits, artistPicker) },
                onToggleFavorite = { viewModel.toggleFavorite(track) },
                onShuffle = viewModel::toggleShuffle,
                onPrevious = viewModel::previous,
                onTogglePlay = viewModel::togglePlay,
                onNext = viewModel::next,
                onRepeat = viewModel::toggleRepeat,
                onSeekBy = viewModel::seekBy,
                headlineModifier = lyricsFlipSwipeModifier,
                modifier = deckModifier
            )
        } else if (playerPane == LevyraPlayerPane.SideBySide && track != null && compactLandscape && !state.isVideoMode) {
            Row(
                modifier = rootModifier
                    .widthIn(max = detailMaxWidth)
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal))
                    .padding(horizontal = gutter, vertical = LevyraPlayerDesign.SpaceSm),
                horizontalArrangement = Arrangement.spacedBy(LevyraPlayerDesign.SpaceXl),
                verticalAlignment = Alignment.CenterVertically
            ) {
                stageBlock(
                    track,
                    Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .padding(vertical = LevyraPlayerDesign.SpaceSm),
                    null
                )
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                ) {
                    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                        headerRow(headerCentered && maxWidth - HeaderSideReserve * 2 >= HeaderCenterMinimumWidth)
                    }
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        controlsBlock(track)
                    }
                }
            }
        } else if (playerPane == LevyraPlayerPane.SideBySide && track != null) {
            val stageWeight = if (compactLandscape) levyraCompactLandscapeVideoPaneWeight(maxWidth.value) else 1f
            Column(
                modifier = rootModifier
                    .widthIn(max = detailMaxWidth)
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal))
                    .padding(
                        horizontal = gutter,
                        vertical = if (compactLandscape) LevyraPlayerDesign.SpaceSm else LevyraPlayerDesign.SpaceMd
                    )
            ) {
                headerBlock()
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(LevyraPlayerDesign.SpaceXl),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    stageBlock(
                        track,
                        Modifier
                            .weight(stageWeight)
                            .fillMaxHeight()
                            .padding(vertical = if (compactLandscape) LevyraPlayerDesign.SpaceSm else LevyraPlayerDesign.SpaceMd),
                        null
                    )
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        controlsBlock(track)
                    }
                }
            }
        } else {
            Column(
                modifier = rootModifier
                    .widthIn(max = detailMaxWidth)
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .then(if (fitsViewport) Modifier else Modifier.verticalScroll(rememberScrollState()))
                    .padding(
                        start = gutter,
                        end = gutter,
                        top = LevyraPlayerDesign.SpaceXs,
                        bottom = if (compactPlayer) LevyraPlayerDesign.SpaceMd else LevyraPlayerDesign.SpaceXl
                    ),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                headerBlock()
                if (track == null) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 48.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(LevyraPlayerDesign.SpaceMd)
                    ) {
                        Text(
                            text = strings.emptyPlayer,
                            color = surfaces.contentMuted,
                            fontSize = 14.sp
                        )
                        RelayRouteChip(
                            relay = relayState,
                            strings = strings,
                            contentColor = surfaces.content,
                            containerColor = surfaces.controlQuiet,
                            onClick = { showRelay = true }
                        )
                    }
                } else {
                    val stageSpacing = if (compactPlayer) LevyraPlayerDesign.SpaceMd else LevyraPlayerDesign.SpaceXl
                    stageBlock(
                        track,
                        if (fitsViewport) {
                            Modifier
                                .weight(1f)
                                .padding(top = stageSpacing - LevyraPlayerDesign.SpaceXs, bottom = stageSpacing)
                        } else {
                            Modifier
                                .height(scrollingArtworkHeight)
                                .padding(vertical = LevyraPlayerDesign.SpaceMd)
                        },
                        null
                    )
                    controlsBlock(track)
                }
            }
        }

        if (videoFullscreen &&
            state.isVideoMode &&
            track != null &&
            track.videoUrl.isNotBlank() &&
            videoSurfaceContent != null
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black)
                    .zIndex(100f)
            ) {
                val zoom = videoTransform.value
                videoSurfaceContent(
                    track,
                    Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            scaleX = zoom.scale
                            scaleY = zoom.scale
                            translationX = zoom.offsetX
                            translationY = zoom.offsetY
                        }
                )
                if (gestureLayerContent != null) {
                    gestureLayerContent(
                        track,
                        PlayerGestureConfig(
                            trackId = track.id,
                            settings = state.interfaceSettings,
                            playbackSpeed = state.playbackSpeed,
                            environment = PlayerGestureEnvironment(
                                activity = playerActivity,
                                audioManager = audioManager,
                                brightnessLabel = strings.brightness,
                                volumeLabel = strings.volume,
                                rightToLeft = rightToLeft
                            )
                        ),
                        PlayerGestureMediaActions(
                            seekBy = { delta ->
                                viewModel.seekBy(delta)
                                hapticFeedback.perform(LevyraHapticAction.TrackSwipe)
                                mediaSeekFeedbackMs = delta
                                mediaSeekFeedbackEvent += 1
                            },
                            togglePlay = viewModel::togglePlay,
                            next = viewModel::next,
                            previous = viewModel::previous,
                            swipeOffset = { offset -> swipe.follow(track.id, offset) },
                            swipeSettled = { committed -> swipe.release(committed, carry = false) },
                            temporarySpeed = viewModel::setTemporaryPlaybackSpeed
                        ),
                        PlayerGestureUiActions(
                            feedback = { message ->
                                gestureFeedback = message
                                gestureFeedbackEvent += 1
                            },
                            haptic = {
                                hapticFeedback.perform(LevyraHapticAction.TrackSwipe)
                            },
                            toggleFavorite = { viewModel.toggleFavorite(track) },
                            openQueue = viewModel::openQueue,
                            openLyrics = viewModel::openLyrics,
                            collapse = collapseActions
                        ),
                        videoTransform,
                        Modifier
                            .matchParentSize()
                            .zIndex(101f)
                    )
                }
                PlayerGlassIconButton(
                    icon = Icons.Rounded.CloseFullscreen,
                    contentDescription = strings.exitImmersive,
                    size = LevyraPlayerDesign.MinimumTouchTarget,
                    iconSize = 22.dp,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .statusBarsPadding()
                        .padding(top = LevyraPlayerDesign.SpaceSm, end = LevyraPlayerDesign.SpaceSm)
                        .zIndex(102f),
                    onClick = { videoFullscreen = false }
                )
            }
        }

        if (showTopArtistCluster) {
            PlayerTopArtistCluster(
                artists = artistHits.list,
                surfaces = surfaces,
                contentDescription = strings.openArtist,
                onClick = { artistPicker.visible = true },
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .statusBarsPadding()
                    .padding(
                        start = gutter,
                        top = LevyraPlayerDesign.MinimumTouchTarget + LevyraPlayerDesign.SpaceLg
                    )
                    .zIndex(24f)
            )
        }

        dislikeUndoTrack?.let { disliked ->
            val dislikeCopy = trackDislikeCopy(strings.code)
            LevyraUndoPill(
                icon = Icons.Rounded.ThumbDown,
                message = dislikeCopy.skipped,
                undoLabel = dislikeCopy.undo,
                onUndo = {
                    dislikeUndoTrack = null
                    if (state.recommendationFeedback.isExplicitlyAvoided(disliked)) {
                        viewModel.setTrackFeedback(disliked, RecommendationFeedbackKind.LESS_LIKE_THIS)
                    }
                    hapticFeedback.perform(LevyraHapticAction.Confirm)
                },
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(
                        start = gutter,
                        end = gutter,
                        top = LevyraPlayerDesign.MinimumTouchTarget + LevyraPlayerDesign.SpaceLg
                    )
                    .zIndex(26f)
            )
        }

        val sheetOpen = showActions || artistPicker.visible || storySharePositionMs != null || showTechnicalAudioInfo ||
            showTrackCredits || showAudioVersions || showAudioRouteCenter || showDeck || showArtworkPreview || downloadRemovalTrackId != null
        val currentSheetOpenChange by rememberUpdatedState(onSheetOpenChange)
        LaunchedEffect(sheetOpen) { currentSheetOpenChange(sheetOpen) }
        DisposableEffect(Unit) { onDispose { currentSheetOpenChange(false) } }
        if (showActions && track != null) {
            WithPlaybackTick(viewModel.playbackTick) { sheetTick ->
                val sectionLoop by viewModel.sectionLoop.collectAsStateWithLifecycle()
                val sheetActions = playerSheetActions(
                    icons = PlayerIcons,
                    track = track,
                    state = state,
                    positionMs = sheetTick.positionMs,
                    sectionLoop = sectionLoop,
                    strings = strings,
                    onToggleDislike = {
                        val wasDisliked = state.recommendationFeedback.isExplicitlyAvoided(track)
                        viewModel.setTrackFeedback(track, RecommendationFeedbackKind.LESS_LIKE_THIS)
                        dislikeUndoTrack = if (wasDisliked) null else track
                        hapticFeedback.perform(LevyraHapticAction.Confirm)
                    },
                    hasMixChapters = mixChapters != null,
                    onMixChapters = {
                        showActions = false
                        viewModel.openMixChapters()
                    },
                    onNightListening = {
                        viewModel.setNightListeningEnabled(!state.audioSettings.nightListeningEnabled)
                        hapticFeedback.perform(LevyraHapticAction.Confirm)
                    },
                    onAddToPlaylist = { onOpenPlaylistDialog?.invoke(track) },
                    onStartRadio = {
                        viewModel.startSongRadio()
                        viewModel.openQueue()
                        hapticFeedback.perform(LevyraHapticAction.Confirm)
                    },
                    onShare = { shareTrack(playerContext, track, strings) },
                    onShareStory = {
                        showActions = false
                        storySharePositionMs = viewModel.livePlaybackPositionMs()
                    },
                    onShareMoment = {
                        shareMomentSeconds(viewModel.livePlaybackPositionMs(), state.durationMs)?.let { seconds ->
                            shareTrackMoment(playerContext, track, seconds, strings)
                        }
                    },
                    onSleepTimer = viewModel::openSleepTimer,
                    onSpeed = viewModel::cycleSpeed,
                    onSectionLoop = viewModel::advanceSectionLoop,
                    onNormalization = viewModel::toggleAudioNormalization,
                    onAudioOutput = {
                        showActions = false
                        showAudioRouteCenter = true
                    },
                    onAudioSettings = viewModel::openAudioQualityPanel,
                    onTechnicalAudioInfo = {
                        showActions = false
                        showTechnicalAudioInfo = true
                    },
                    onTrackCredits = {
                        showActions = false
                        showTrackCredits = true
                    },
                    onRepeat = viewModel::toggleRepeat,
                    onRefreshMotionArtwork = {
                        showActions = false
                        viewModel.refreshCurrentMotionArtwork()
                        hapticFeedback.perform(LevyraHapticAction.Confirm)
                    },
                    onAmbient = viewModel::openAmbient,
                    onOpenAlbum = { viewModel.openAlbum(trackAlbumHit(track)) },
                    onOpenArtist = {
                        artistPicker.openAfterActions = true
                    }
                )
                PlayerActionsSheet(
                    track = track,
                    artworkUrl = artworkUrl,
                    surfaces = surfaces,
                    animated = animated,
                    actions = listOf(
                        PlayerSheetAction(
                            key = "player_focus", icon = Icons.Rounded.Fullscreen,
                            label = com.luc4n3x.levyra.ui.i18n.supportCopy(strings.code).focus,
                            onClick = { showActions = false; viewModel.setPlayerFocus(true) }
                        )
                    ) + listOfNotNull(
                        PlayerSheetAction(
                            key = "automix-studio", icon = Icons.Rounded.GraphicEq,
                            label = AutoMixStudioLabel,
                            onClick = { showActions = false; viewModel.openAutoMixStudio() }
                        ).takeIf { state.audioSettings.autoMixEnabled && !state.isVideoMode && !liveRadio },
                        audioVersionsAction(track, state.isVideoMode, strings.code) {
                            showActions = false
                            showAudioVersions = true
                        }
                    ) + sheetActions,
                    castContent = if (!state.isVideoMode && !liveRadio) {
                        {
                            androidx.compose.foundation.layout.FlowRow(
                                horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp),
                                verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp)
                            ) {
                            RelayRouteChip(
                                relay = relayState,
                                strings = strings,
                                contentColor = surfaces.content,
                                containerColor = surfaces.controlQuiet,
                                onClick = {
                                    showActions = false
                                    showRelay = true
                                }
                            )
                            if (appleMusicPlayer) {
                                com.luc4n3x.levyra.feature.cast.CastRouteChip(
                                    label = strings.playerGoogleCast,
                                    contentColor = com.luc4n3x.levyra.ui.theme.AppleMusicVibrant.primary,
                                    containerColor = com.luc4n3x.levyra.ui.theme.AppleMusicVibrant.quaternary,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            } else {
                                com.luc4n3x.levyra.feature.cast.CastRouteChip(
                                    label = strings.playerGoogleCast,
                                    contentColor = surfaces.content,
                                    containerColor = surfaces.controlQuiet
                                )
                            }
                            }
                        }
                    } else {
                        null
                    },
                    onDismiss = {
                        showActions = false
                        if (artistPicker.openAfterActions) {
                            artistPicker.openAfterActions = false
                            viewModel.openPlayerArtist(track, artistHits, artistPicker)
                        }
                    },
                    engagementContent = if (engagementContent != null && !liveRadio) {
                        { engagementContent(track) }
                    } else {
                        null
                    },
                    discoverContent = if (similarSongsContent != null && !liveRadio) {
                        { similarSongsContent(track) }
                    } else {
                        null
                    }
                )
            }
        }

        if (showRelay) {
            RelaySheet(
                viewModel = viewModel.relayViewModel,
                relay = relayState,
                strings = strings,
                surfaces = surfaces,
                animated = animated,
                localHasQueue = state.queue.isNotEmpty(),
                onDismiss = { showRelay = false }
            )
        }

        if (artistPicker.visible && track != null) {
            NowPlayingArtistPicker(viewModel, track, artistHits, artistPicker, strings.openArtist, surfaces, animated)
        }

        val storyPosition = storySharePositionMs
        if (storyPosition != null && track != null) {
            StoryShareSheet(
                track = track,
                positionMs = storyPosition,
                durationMs = state.durationMs,
                onDismiss = { storySharePositionMs = null }
            )
        }

        if (showTechnicalAudioInfo && track != null) {
            TechnicalAudioInfoSheet(
                track = track,
                audioSettings = state.audioSettings,
                audioNormalization = state.audioNormalization,
                onDismiss = { showTechnicalAudioInfo = false }
            )
        }

        if (showTrackCredits && track != null && !track.isLiveRadio()) {
            NowPlayingCreditsSheet(viewModel, state, track, artworkUrl, artistHits, animated) { showTrackCredits = false }
        }

        if (showAudioVersions && track != null && !state.isVideoMode) {
            AudioVersionsSheet(viewModel) { showAudioVersions = false }
        }

        if (showAudioRouteCenter && track != null && !state.isVideoMode) {
            AudioRouteCenterSheet(
                surfaces = surfaces,
                animated = animated,
                onDismiss = { showAudioRouteCenter = false }
            )
        }

        val removalTrackId = downloadRemovalTrackId
        if (removalTrackId != null && (track?.id != removalTrackId || removalTrackId !in state.downloadedTrackIds)) {
            SideEffect { downloadRemovalTrackId = null }
        }
        if (removalTrackId != null && track?.id == removalTrackId && removalTrackId in state.downloadedTrackIds) {
            PlayerRemoveDownloadDialog(
                title = strings.removeDownloadPrompt,
                cancelLabel = strings.cancel,
                removeLabel = strings.remove,
                onDismiss = { downloadRemovalTrackId = null },
                onConfirm = {
                    downloadRemovalTrackId = null
                    viewModel.deleteTrackDownload(removalTrackId)
                }
            )
        }

        if (showDeck && track != null && !state.isVideoMode) {
            NowPlayingDeckSheet(
                viewModel = viewModel,
                state = state,
                track = track,
                artworkUrl = artworkUrl,
                selectedVisualMode = selectedVisualMode,
                surfaces = surfaces,
                accent = heroTone,
                animated = animated,
                backgroundMode = backgroundMode,
                liveRadio = liveRadio,
                playerPane = playerPane
            ) { showDeck = false }
        }

        playlistDialogContent?.invoke()
    }
}

@Composable
private fun PlayerSourceEyebrow(
    label: String,
    source: String,
    surfaces: PlayerSurfaceTokens
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = label,
            color = surfaces.contentFaint,
            fontSize = 10.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 1.2.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = source,
            color = surfaces.contentMuted,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 0.2.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun PlayerLiveRadioMetadata(
    track: Track,
    station: RadioStation?,
    animated: Boolean,
    nowPlaying: String,
    liveLabel: String,
    details: String,
    surfaces: PlayerSurfaceTokens,
    compact: Boolean
) {
    val context = LocalContext.current
    val factory = remember(context.applicationContext) { LiveRadioViewModel.factory(context.applicationContext) }
    val radioViewModel: LiveRadioViewModel = composeViewModel(key = "levyra-live-radio", factory = factory)
    val radioState by radioViewModel.state.collectAsStateWithLifecycle()
    val strings = LocalLevyraStrings.current
    LaunchedEffect(station?.uuid) { radioViewModel.refreshFavorites() }
    val titleSize = if (compact) 22.sp else 26.sp
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(LevyraPlayerDesign.SpaceXs)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            LevyraMediaTitle(
                text = track.title, explicit = track.explicit,
                iterations = LevyraMarqueeSpec.PlayerIterations, initialDelayMillis = LevyraMarqueeSpec.PlayerInitialDelayMillis, velocity = LevyraMarqueeSpec.PlayerVelocity,
                color = surfaces.content,
                fontSize = titleSize,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.6).sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            if (station != null) {
                val favorite = radioState.favorites.any { it.uuid.equals(station.uuid, ignoreCase = true) }
                PlayerFavoriteButton(
                    trackId = track.id,
                    isFavorite = favorite,
                    surfaces = surfaces,
                    label = if (favorite) strings.removeFromFavorites else strings.addToFavorites,
                    animated = animated,
                    onToggle = {
                        val appContext = context.applicationContext
                        radioViewModel.toggleFavorite(station) { reason ->
                            Toast.makeText(appContext, radioLibraryCopy(strings.code).error(reason), Toast.LENGTH_LONG).show()
                        }
                    }
                )
            }
        }
        Text(
            text = nowPlaying.ifBlank { liveLabel },
            color = if (nowPlaying.isBlank()) surfaces.activeContent else surfaces.contentMuted,
            fontSize = 15.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        if (details.isNotBlank()) {
            Text(
                text = details,
                color = surfaces.contentFaint,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

private fun playerDockActions(
    icons: PlayerActionIcons,
    strings: LevyraStrings,
    visualMode: PlayerVisualMode,
    presentedMode: PlayerVisualMode,
    showLyrics: Boolean,
    videoMode: Boolean,
    isDownloaded: Boolean,
    isExporting: Boolean,
    onLyrics: () -> Unit,
    onQueue: () -> Unit,
    onOpenDeck: () -> Unit,
    onDownload: () -> Unit
): List<PlayerDockAction> {
    return buildList {
        add(
            PlayerDockAction(
                key = "lyrics",
                icon = icons.lyrics,
                label = strings.lyrics,
                active = showLyrics,
                onClick = onLyrics
            )
        )
        add(
            PlayerDockAction(
                key = "queue",
                icon = icons.queue,
                label = strings.queue,
                onClick = onQueue
            )
        )
        if (!videoMode) {
            add(
                PlayerDockAction(
                    key = "visual-mode",
                    icon = icons.playerStyle,
                    label = if (LevyraSkinManagesLayout) LevyraSkinLabel else visualModeLabel(strings),
                    stateDescription = if (LevyraSkinManagesLayout) LevyraSkinLabel else visualModeStateDescription(visualMode, strings),
                    active = presentedMode != PlayerVisualMode.Artwork,
                    toggle = false,
                    onClick = onOpenDeck
                )
            )
        }
        add(
            PlayerDockAction(
                key = "download",
                icon = icons.download(isDownloaded),
                label = when {
                    isExporting -> strings.downloadInProgress
                    isDownloaded -> strings.downloaded
                    else -> strings.download
                },
                active = isDownloaded || isExporting,
                busy = isExporting,
                onClick = onDownload
            )
        )
    }
}

@Composable
private fun PlayerRemoveDownloadDialog(
    title: String,
    cancelLabel: String,
    removeLabel: String,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Rounded.DeleteOutline, contentDescription = null) },
        title = { Text(title, textAlign = TextAlign.Center) },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text(removeLabel, color = MaterialTheme.colorScheme.error)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(cancelLabel) } }
    )
}

private fun canvasBackdropPaletteMatches(
    palette: MotionBackdropPalette?,
    motionEnabled: Boolean,
    motionBackdropVisible: Boolean,
    activeIdentity: String?
): Boolean {
    val presentationActive = motionEnabled && motionBackdropVisible
    val identityMatches = activeIdentity != null && palette?.identityKey == activeIdentity
    return presentationActive && identityMatches
}

private fun Track.isLocalMotionArtworkTrack(): Boolean {
    if (source.equals("Offline", ignoreCase = true)) return true
    val cleanStreamUrl = streamUrl.trim()
    return cleanStreamUrl.startsWith("content://", ignoreCase = true) ||
        cleanStreamUrl.startsWith("file://", ignoreCase = true)
}

private fun playerDislikeAction(
    icons: PlayerActionIcons,
    track: Track,
    state: LevyraUiState,
    strings: LevyraStrings,
    onToggleDislike: () -> Unit
): PlayerSheetAction {
    val disliked = state.recommendationFeedback.isExplicitlyAvoided(track)
    val copy = trackDislikeCopy(strings.code)
    return PlayerSheetAction(
        key = "dislike",
        icon = icons.dislike,
        label = if (disliked) copy.removeDislike else copy.dislike,
        value = copy.skipped.takeIf { disliked },
        active = disliked,
        enabled = state.jam.role != JamRole.Guest,
        onClick = onToggleDislike
    )
}

private fun playerRepeatAction(repeatMode: RepeatMode, strings: LevyraStrings, onRepeat: () -> Unit) = PlayerSheetAction(
    key = "repeat",
    icon = if (repeatMode == RepeatMode.One) androidx.compose.material.icons.Icons.Rounded.RepeatOne else androidx.compose.material.icons.Icons.Rounded.Repeat,
    label = strings.repeat,
    active = repeatMode != RepeatMode.Off,
    toggle = true,
    keepsSheetOpen = true,
    onClick = onRepeat
)

private fun playerSheetActions(
    icons: PlayerActionIcons,
    track: Track,
    state: LevyraUiState,
    positionMs: Long,
    sectionLoop: SectionLoopState,
    strings: LevyraStrings,
    onToggleDislike: () -> Unit,
    onAddToPlaylist: () -> Unit,
    onStartRadio: () -> Unit,
    onShare: () -> Unit,
    onShareStory: () -> Unit,
    onShareMoment: () -> Unit,
    onSleepTimer: () -> Unit,
    onSpeed: () -> Unit,
    onSectionLoop: () -> Unit,
    onNormalization: () -> Unit,
    onAudioOutput: () -> Unit,
    onAudioSettings: () -> Unit,
    onTechnicalAudioInfo: () -> Unit,
    onTrackCredits: () -> Unit,
    onRepeat: () -> Unit,
    onRefreshMotionArtwork: () -> Unit,
    onAmbient: () -> Unit,
    onOpenAlbum: () -> Unit,
    onOpenArtist: () -> Unit,
    hasMixChapters: Boolean,
    onMixChapters: () -> Unit,
    onNightListening: () -> Unit
): List<PlayerSheetAction> {
    val sleepActive = state.sleepTimerMinutes > 0 || state.sleepTimerEndOfTrack
    val sleepAction = PlayerSheetAction(
        key = "sleep",
        icon = icons.sleepTimer,
        label = strings.sleepTimer,
        value = when {
            state.sleepTimerEndOfTrack -> strings.sleepTimerEndOfTrack
            state.sleepTimerMinutes > 0 -> strings.formatSleepTimerMinutes(state.sleepTimerMinutes)
            else -> null
        },
        active = sleepActive,
        onClick = onSleepTimer
    )
    val audioOutputAction = if (
        playerAudioRoutePlacement(
            isVideoMode = state.isVideoMode,
            hasTrack = true
        ) == PlayerAudioRoutePlacement.Overflow
    ) {
        PlayerSheetAction(
            key = "audio-output",
            icon = icons.output,
            label = strings.systemPlayerCopy().outputTitle,
            onClick = onAudioOutput
        )
    } else {
        null
    }
    val audioAction = PlayerSheetAction(
        key = "audio",
        icon = icons.audioQuality,
        label = strings.audioQuality,
        onClick = onAudioSettings
    )
    val technicalAudioAction = PlayerSheetAction(
        key = "technical-audio-info",
        icon = icons.technicalAudio,
        label = strings.technicalAudioInfoCopy().title,
        onClick = onTechnicalAudioInfo
    )
    val ambientAction = PlayerSheetAction(
        key = "ambient",
        icon = icons.ambient,
        label = strings.ambientMode,
        onClick = onAmbient
    )
    val refreshMotionArtworkAction = if (
        state.animationsEnabled &&
        state.motionArtworkEnabled &&
        !state.isVideoMode &&
        !track.isLocalMotionArtworkTrack()
    ) {
        PlayerSheetAction(
            key = "refresh-motion-artwork",
            icon = icons.refreshArtwork,
            label = strings.motionArtwork,
            value = strings.exploreSamplesRetry,
            onClick = onRefreshMotionArtwork
        )
    } else {
        null
    }
    if (track.isLiveRadio()) {
        return listOfNotNull(
            sleepAction,
            audioOutputAction,
            audioAction,
            technicalAudioAction,
            ambientAction
        )
    }

    val canStartRadio = !state.jam.isActive || state.jam.isHost
    return listOfNotNull(
        PlayerSheetAction(
            key = "playlist",
            icon = icons.addToPlaylist,
            label = strings.addToPlaylist,
            onClick = onAddToPlaylist
        ),
        PlayerSheetAction(
            key = "radio",
            icon = icons.startRadio,
            label = strings.startRadio,
            enabled = canStartRadio,
            onClick = onStartRadio
        ),
        PlayerSheetAction(
            key = "share",
            icon = icons.share,
            label = strings.share,
            onClick = onShare
        ),
        PlayerSheetAction(
            key = "share-story",
            icon = androidx.compose.material.icons.Icons.Rounded.AutoAwesome,
            label = strings.visualCraftCopy[VisualCraftText.ShareStory],
            enabled = !track.isLiveRadio(),
            onClick = onShareStory
        ),
        playerDislikeAction(icons, track, state, strings, onToggleDislike),
        shareMomentSeconds(positionMs, state.durationMs)
            ?.takeIf {
                !state.isResolving &&
                    !track.isLiveRadio() &&
                    PlaybackSourceIdentity.sourceVideoId(track).isNotBlank()
            }
            ?.let { seconds ->
                PlayerSheetAction(
                    key = "share-moment",
                    icon = icons.shareMoment,
                    label = strings.shareMomentCopy().action,
                    value = formatShareMomentTimestamp(seconds),
                    onClick = onShareMoment
                )
            },
        sleepAction,
        PlayerSheetAction(
            key = "speed",
            icon = icons.speed,
            label = strings.tempo,
            value = "${formatPlaybackSpeed(state.playbackSpeed)}x",
            active = state.playbackSpeed != 1f,
            keepsSheetOpen = true,
            onClick = onSpeed
        ),
        PlayerSheetAction(
            key = "section-loop",
            icon = icons.sectionLoop,
            label = strings.sectionLoopCopy().action,
            value = sectionLoopValue(sectionLoop, strings.sectionLoopCopy().setEnd),
            active = sectionLoop !is SectionLoopState.Off,
            keepsSheetOpen = true,
            onClick = onSectionLoop
        ),
        PlayerSheetAction(
            key = "normalization",
            icon = icons.normalization,
            label = strings.normalizationShort,
            active = state.audioNormalization,
            toggle = true,
            keepsSheetOpen = true,
            onClick = onNormalization
        ),
        audioOutputAction,
        audioAction,
        PlayerSheetAction(
            key = "night-listening",
            icon = icons.nightListening,
            label = smartAudioCopy(strings.code)[SmartAudioText.NightTitle],
            onClick = onNightListening,
            active = state.audioSettings.nightListeningEnabled,
            toggle = true,
            keepsSheetOpen = true
        ),
        if (hasMixChapters) {
            PlayerSheetAction(
                key = "mix-chapters",
                icon = icons.mixChapters,
                label = smartAudioCopy(strings.code)[SmartAudioText.ChaptersTitle],
                onClick = onMixChapters
            )
        } else {
            null
        },
        PlayerSheetAction(
            key = "track-credits",
            icon = icons.credits,
            label = strings.trackCreditsCopy().title,
            onClick = onTrackCredits
        ),
        playerRepeatAction(state.repeatMode, strings, onRepeat),
        technicalAudioAction,
        refreshMotionArtworkAction,
        ambientAction,
        if (track.hasOpenableAlbum()) {
            PlayerSheetAction(
                key = "album",
                icon = icons.album,
                label = strings.openAlbum,
                onClick = onOpenAlbum
            )
        } else {
            null
        },
        PlayerSheetAction(
            key = "artist",
            icon = icons.artist,
            label = strings.openArtist,
            onClick = onOpenArtist
        )
    )
}

internal fun Track.hasOpenableAlbum(): Boolean =
    albumBrowseId.isNotBlank() ||
        (album.isNotBlank() && album.trim().lowercase(Locale.ROOT) !in AlternativeTrackMatcher.untrustedAlbumNames)

internal fun formatPlaybackSpeed(speed: Float): String =
    if (speed % 1f == 0f) speed.toInt().toString() else speed.toString().trimEnd('0').trimEnd('.')

private fun shareTrack(context: Context, track: Track, strings: LevyraStrings) {
    val videoId = PlaybackSourceIdentity.sourceVideoId(track)
    val text = buildString {
        append(track.title)
        if (track.artist.isNotBlank()) append(" — ").append(track.artist)
        if (videoId.isNotBlank()) append("\n").append(youtubeWatchUrl(videoId))
    }
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, "${track.title} — ${track.artist}")
        putExtra(Intent.EXTRA_TEXT, text)
    }
    context.startActivity(Intent.createChooser(intent, strings.shareSong))
}

private fun shareTrackMoment(context: Context, track: Track, seconds: Long, strings: LevyraStrings) {
    val videoId = PlaybackSourceIdentity.sourceVideoId(track)
    if (videoId.isBlank()) return
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, shareMomentSubject(track.title, track.artist))
        putExtra(
            Intent.EXTRA_TEXT,
            shareMomentText(track.title, track.artist, videoId, seconds, strings.shareMomentCopy().fromTemplate)
        )
    }
    context.startActivity(Intent.createChooser(intent, strings.shareSong))
}

internal fun visualModeLabel(strings: LevyraStrings): String =
    strings.playerVisualMode

internal fun visualModeStateDescription(
    mode: PlayerVisualMode,
    strings: LevyraStrings
): String = when (mode) {
    PlayerVisualMode.Artwork -> strings.playerVisualModeArtwork
    PlayerVisualMode.Cinema -> strings.playerVisualModeCinema
    PlayerVisualMode.CanvasImmersive -> strings.playerVisualModeCanvasImmersive
    PlayerVisualMode.Expressive -> strings.playerDeckExpressive
    PlayerVisualMode.Pulse -> strings.playerDeckPulse
    PlayerVisualMode.Stack -> strings.playerDeckStack
    PlayerVisualMode.Folio -> strings.playerDeckFolio
    PlayerVisualMode.Flow -> strings.playerDeckFlow
    PlayerVisualMode.Ember -> strings.playerDeckEmber
}

@Composable
private fun PlayerGestureFeedbackPill(text: String, modifier: Modifier = Modifier) {
    AnimatedVisibility(
        visible = text.isNotBlank(),
        modifier = modifier,
        enter = fadeIn(animationSpec = tween(110)),
        exit = fadeOut(animationSpec = tween(180))
    ) {
        Surface(
            color = Color.Black.copy(alpha = 0.74f),
            border = BorderStroke(LevyraPlayerDesign.Hairline, Color.White.copy(alpha = 0.16f)),
            shape = CircleShape
        ) {
            Text(
                text = text,
                color = Color.White,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 18.dp, vertical = 12.dp)
            )
        }
    }
}

private fun PlayerViewModel.openSinglePlayerArtist(track: Track, hits: PlayerArtistHits) {
    hits.list.firstOrNull()?.let(::openArtist) ?: openArtist(track)
}

private fun PlayerViewModel.openPlayerArtist(track: Track, hits: PlayerArtistHits, picker: PlayerArtistPickerState) {
    when (
        resolvePlayerArtistTapAction(
            track = track,
            resolvedHits = hits.list,
            hitsResolved = hits.resolved,
            localModeEnabled = com.luc4n3x.levyra.data.locallibrary.LocalModePolicy.isEnabled()
        )
    ) {
        PlayerArtistTapAction.OpenPicker -> picker.visible = true
        PlayerArtistTapAction.OpenSingle -> openSinglePlayerArtist(track, hits)
        PlayerArtistTapAction.None -> Unit
    }
}

@Composable
private fun NowPlayingArtistPicker(
    viewModel: PlayerViewModel,
    track: Track,
    artistHits: PlayerArtistHits,
    artistPicker: PlayerArtistPickerState,
    title: String,
    surfaces: PlayerSurfaceTokens,
    animated: Boolean
) {
    PlayerArtistPickerSheet(
        track = track,
        artists = artistHits.list,
        title = title,
        surfaces = surfaces,
        animated = animated,
        onArtistClick = { artist ->
            artistPicker.visible = false
            artistPicker.closing = false
            viewModel.openArtist(artist)
        },
        onDismissStart = { artistPicker.closing = true },
        onDismiss = {
            artistPicker.visible = false
            artistPicker.closing = false
        }
    )
}

@Composable
private fun NowPlayingCreditsSheet(
    viewModel: PlayerViewModel,
    state: LevyraUiState,
    track: Track,
    artworkUrl: String,
    artistHits: PlayerArtistHits,
    animated: Boolean,
    onClose: () -> Unit
) {
    TrackCreditsSheet(
        track = track,
        artworkUrl = artworkUrl,
        artists = artistHits.list,
        animated = animated,
        loadCredits = viewModel::trackCredits,
        onOpenArtist = { artistIndex ->
            onClose()
            artistHits.list.getOrNull(artistIndex)?.let(viewModel::openArtist)
                ?: viewModel.openArtist(track, artistIndex)
        },
        onDismiss = onClose,
        onToggleFollow = { artistIndex -> artistHits.list.getOrNull(artistIndex)?.let(viewModel::toggleFollowArtist) },
        isFollowed = { artistIndex ->
            artistHits.list.getOrNull(artistIndex)?.let { hit -> state.followedArtists.any { it.browseId == hit.browseId } } ?: false
        }
    )
}

@Composable
private fun NowPlayingDeckSheet(
    viewModel: PlayerViewModel,
    state: LevyraUiState,
    track: Track,
    artworkUrl: String,
    selectedVisualMode: PlayerVisualMode,
    surfaces: PlayerSurfaceTokens,
    accent: Color,
    animated: Boolean,
    backgroundMode: PlayerBackgroundMode,
    liveRadio: Boolean,
    playerPane: LevyraPlayerPane,
    onDismiss: () -> Unit
) {
    val hapticFeedback = LocalLevyraHaptics.current
    val deckPreviewLayout: (PlayerVisualMode) -> PlayerDeckLayout = { mode ->
        if (LevyraSkinManagesLayout) PlayerDeckLayout.Levyra else resolvePlayerDeckLayout(
            mode = mode,
            isVideoMode = state.isVideoMode,
            isLiveRadio = liveRadio,
            pane = playerPane,
            hasTrack = true
        )
    }
    PlayerDeckSheet(
        track = track,
        artworkUrl = artworkUrl,
        selected = selectedVisualMode,
        surfaces = surfaces,
        accent = accent,
        animated = animated,
        background = backgroundMode,
        onSelect = { mode ->
            if (mode != selectedVisualMode) {
                viewModel.setPlayerVisualMode(mode)
                hapticFeedback.perform(LevyraHapticAction.Confirm)
            }
        },
        onSelectBackground = { mode ->
            if (mode != backgroundMode) {
                viewModel.setPlayerBackground(mode)
                hapticFeedback.perform(LevyraHapticAction.Confirm)
            }
        },
        onDismiss = onDismiss,
        showBackgroundFor = { mode -> deckPreviewLayout(mode).usesPlayerBackground() },
        showVolumeBarFor = { mode -> deckPreviewLayout(mode).offersVolumeBarToggle() },
        volumeBar = state.interfaceSettings.playerVolumeBar,
        comments = state.interfaceSettings.playerComments,
        onVolumeBar = { visible ->
            viewModel.setPlayerVolumeBar(visible)
            hapticFeedback.perform(LevyraHapticAction.Confirm)
        },
        reactiveAuraPreset = state.interfaceSettings.reactiveAuraPreset,
        reactiveAuraIntensity = state.interfaceSettings.reactiveAuraIntensity,
        onSelectReactiveAuraPreset = { preset ->
            if (preset != state.interfaceSettings.reactiveAuraPreset) {
                viewModel.setReactiveAuraPreset(preset)
                hapticFeedback.perform(LevyraHapticAction.Confirm)
            }
        },
        onSelectReactiveAuraIntensity = viewModel::setReactiveAuraIntensity
    )
}
