package com.luc4n3x.levyra.ui.components

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.automirrored.rounded.PlaylistPlay
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DoNotDisturbOn
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Recommend
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.ThumbDown
import androidx.compose.material.icons.rounded.ThumbUp
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.luc4n3x.levyra.ui.contentfilter.AiLabelMenu
import com.luc4n3x.levyra.ui.contentfilter.TrackContentFilterActions
import com.luc4n3x.levyra.ui.contentfilter.aiLabelName
import com.luc4n3x.levyra.ui.i18n.aiMusicFilterCopy
import com.luc4n3x.levyra.domain.RecommendationFeedbackKind
import com.luc4n3x.levyra.domain.Track
import com.luc4n3x.levyra.player.queue.QueueSpaceSummary
import com.luc4n3x.levyra.ui.player.queueSpaceLabel
import com.luc4n3x.levyra.ui.StableRemoteArtwork
import com.luc4n3x.levyra.ui.i18n.LocalLevyraStrings
import com.luc4n3x.levyra.ui.i18n.speedDialCopy
import com.luc4n3x.levyra.ui.i18n.trackDislikeCopy
import com.luc4n3x.levyra.ui.theme.LevyraActivePalette
import com.luc4n3x.levyra.ui.theme.LevyraCyan
import com.luc4n3x.levyra.ui.theme.LevyraMuted
import com.luc4n3x.levyra.ui.theme.LevyraPanel
import com.luc4n3x.levyra.ui.theme.LevyraPink
import com.luc4n3x.levyra.ui.theme.LevyraText
import com.luc4n3x.levyra.ui.theme.LevyraViolet
import com.luc4n3x.levyra.ui.tv.levyraTvOverlay
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt
import com.luc4n3x.levyra.ui.theme.LevyraTypeRhythm

private const val TrackActionSheetExitMs = 210
private const val TrackActionSheetEnterMs = 260
private val TrackActionSheetShape get() = if (com.luc4n3x.levyra.ui.theme.LevyraIsSpotify) RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp) else RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp)
private val TrackActionSheetDismissDistance = 108.dp

private val trackActionSheetSurface: Color
    get() = if (LevyraActivePalette.isLight) Color(0xFFF6F5FB) else LevyraPanel

private val trackActionSheetBorder: Color
    get() = if (LevyraActivePalette.isLight) Color(0x1A101322) else Color.White.copy(alpha = 0.11f)

private val trackActionSheetTile: Color
    get() = if (LevyraActivePalette.isLight) Color(0x0F101322) else Color.White.copy(alpha = 0.07f)

private val trackActionSheetTileBorder: Color
    get() = if (LevyraActivePalette.isLight) Color(0x14101322) else Color.White.copy(alpha = 0.09f)

@Composable
internal fun LevyraTrackActionSheet(
    track: Track,
    isFavorite: Boolean,
    isDownloaded: Boolean,
    isDownloading: Boolean,
    canRemoveFromHistory: Boolean,
    animationsEnabled: Boolean,
    feedbackKind: RecommendationFeedbackKind?,
    canExcludeArtist: Boolean,
    isArtistExcluded: Boolean,
    onDismiss: () -> Unit,
    onPlayNext: () -> Unit,
    onAddToQueue: () -> Unit,
    queueSpaces: List<QueueSpaceSummary> = emptyList(),
    activeQueueSpaceId: String = "",
    onAddToQueueSpace: (String) -> Unit = {},
    onAddToPlaylist: () -> Unit,
    onRemoveFromQueue: (() -> Unit)? = null,
    onToggleFavorite: () -> Unit,
    onDownload: () -> Unit,
    onDeleteDownload: () -> Unit,
    onKeepOffline: (() -> Unit)? = null,
    onOpenAlbum: () -> Unit,
    onOpenArtist: () -> Unit,
    onRemoveFromHistory: () -> Unit,
    onMoreLikeThis: () -> Unit,
    onLessLikeThis: () -> Unit,
    onToggleExcludeArtist: () -> Unit,
    isPinnedToHome: Boolean = false,
    onTogglePinToHome: (() -> Unit)? = null,
    contentFilter: TrackContentFilterActions? = null
) {
    val strings = LocalLevyraStrings.current
    val localMode = com.luc4n3x.levyra.ui.localmode.LocalLevyraLocalMode.current
    val speedDialCopy = remember(strings) { strings.speedDialCopy() }
    val context = LocalContext.current
    var queueSpacePickerVisible by remember { mutableStateOf(false) }
    val queueSpaceChoices = remember(queueSpaces, activeQueueSpaceId) {
        queueSpaces.sortedBy { it.id != activeQueueSpaceId }
    }
    LevyraActionSheetFrame(animationsEnabled = animationsEnabled, onDismiss = onDismiss) { perform ->
        TrackActionHeader(
            track = track,
            isFavorite = isFavorite,
            favoriteLabel = if (isFavorite) strings.removeFromFavorites else strings.addToFavorites,
            onToggleFavorite = { onToggleFavorite() }
        )

        TrackActionDivider()

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            TrackActionTile(
                icon = Icons.AutoMirrored.Rounded.PlaylistPlay,
                label = strings.playNext,
                animationsEnabled = animationsEnabled,
                modifier = Modifier.weight(1f),
                onClick = { perform(onPlayNext) }
            )
            TrackActionTile(
                icon = Icons.AutoMirrored.Rounded.QueueMusic,
                label = strings.addToQueue,
                animationsEnabled = animationsEnabled,
                modifier = Modifier.weight(1f),
                onClick = {
                    if (queueSpaceChoices.size > 1) {
                        queueSpacePickerVisible = !queueSpacePickerVisible
                    } else {
                        perform(onAddToQueue)
                    }
                }
            )
            TrackActionTile(
                icon = Icons.Rounded.Share,
                label = strings.share,
                animationsEnabled = animationsEnabled,
                modifier = Modifier.weight(1f),
                onClick = {
                    perform {
                        val shareText = buildString {
                            append(track.title)
                            if (track.artist.isNotBlank()) append(" - ").append(track.artist)
                            if (!localMode) {
                                val link = track.videoUrl.ifBlank { track.streamUrl }
                                if (link.isNotBlank()) append("\n").append(link)
                            }
                        }
                        val intent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_TEXT, shareText)
                        }
                        context.startActivity(Intent.createChooser(intent, strings.shareSong))
                    }
                }
            )
        }

        TrackActionDivider()

        Column(modifier = Modifier.padding(top = 6.dp, bottom = 14.dp)) {
            if (queueSpacePickerVisible && queueSpaceChoices.size > 1) {
                queueSpaceChoices.forEach { space ->
                    TrackActionRow(
                        icon = Icons.Rounded.Add,
                        label = queueSpaceLabel(space, strings),
                        tint = LevyraCyan,
                        onClick = {
                            perform {
                                if (space.id == activeQueueSpaceId) {
                                    onAddToQueue()
                                } else {
                                    onAddToQueueSpace(space.id)
                                }
                            }
                        }
                    )
                }
            }
            TrackActionRow(
                icon = Icons.AutoMirrored.Rounded.PlaylistAdd,
                label = strings.addToPlaylist,
                onClick = { perform(onAddToPlaylist) }
            )
            if (onRemoveFromQueue != null) {
                TrackActionRow(
                    icon = Icons.Rounded.Delete,
                    label = strings.removeFromQueue,
                    tint = LevyraPink,
                    onClick = { perform(onRemoveFromQueue) }
                )
            }
            if (!localMode && onTogglePinToHome != null) {
                TrackActionRow(
                    icon = Icons.Rounded.PushPin,
                    label = if (isPinnedToHome) speedDialCopy.removeFromHome else speedDialCopy.addToHome,
                    tint = if (isPinnedToHome) LevyraCyan else LevyraText,
                    onClick = { perform(onTogglePinToHome) }
                )
            }
            if (!localMode) {
            if (isDownloaded && !isDownloading && onKeepOffline != null) {
                TrackActionRow(
                    icon = Icons.Rounded.DownloadDone,
                    label = strings.saveOffline,
                    onClick = { perform(onKeepOffline) }
                )
            }
            when {
                isDownloading -> TrackActionRow(
                    icon = Icons.Rounded.Download,
                    label = strings.downloadInProgress,
                    enabled = false,
                    trailing = {
                        CircularProgressIndicator(
                            modifier = Modifier.size(17.dp),
                            strokeWidth = 2.dp,
                            color = LevyraCyan
                        )
                    },
                    onClick = {}
                )
                isDownloaded -> TrackActionRow(
                    icon = Icons.Rounded.Delete,
                    label = strings.deleteDownload,
                    tint = if (com.luc4n3x.levyra.ui.theme.LevyraIsSpotify) LevyraText else LevyraPink,
                    trailing = {
                        Icon(
                            imageVector = Icons.Rounded.DownloadDone,
                            contentDescription = strings.downloaded,
                            tint = LevyraCyan.copy(alpha = 0.85f),
                            modifier = Modifier.size(17.dp)
                        )
                    },
                    onClick = { perform(onDeleteDownload) }
                )
                else -> TrackActionRow(
                    icon = Icons.Rounded.Download,
                    label = strings.download,
                    onClick = { perform(onDownload) }
                )
            }
            if (track.album.isNotBlank()) {
                TrackActionRow(
                    icon = Icons.Rounded.Album,
                    label = strings.openAlbum,
                    onClick = { perform(onOpenAlbum) }
                )
            }
            if (track.artist.isNotBlank()) {
                TrackActionRow(
                    icon = Icons.Rounded.Person,
                    label = strings.openArtist,
                    onClick = { perform(onOpenArtist) }
                )
            }
            if (canRemoveFromHistory) {
                TrackActionRow(
                    icon = Icons.Rounded.History,
                    label = strings.removeFromRecentSearches,
                    tint = if (com.luc4n3x.levyra.ui.theme.LevyraIsSpotify) LevyraText else LevyraPink,
                    onClick = { perform(onRemoveFromHistory) }
                )
            }
            }
        }

        if (!localMode) {
        TrackActionDivider()

        Column(modifier = Modifier.padding(top = 6.dp, bottom = 14.dp)) {
            TrackActionRow(
                icon = Icons.Rounded.ThumbUp,
                label = strings.moreLikeThis,
                tint = if (feedbackKind == RecommendationFeedbackKind.MORE_LIKE_THIS) {
                    LevyraCyan
                } else {
                    LevyraText
                },
                onClick = { perform(onMoreLikeThis) }
            )
            TrackActionRow(
                icon = Icons.Rounded.ThumbDown,
                label = trackDislikeCopy(strings.code).let { copy ->
                    if (feedbackKind == RecommendationFeedbackKind.LESS_LIKE_THIS) copy.removeDislike else copy.dislike
                },
                tint = if (feedbackKind == RecommendationFeedbackKind.LESS_LIKE_THIS) {
                    LevyraPink
                } else {
                    LevyraText
                },
                onClick = { perform(onLessLikeThis) }
            )
            if (canExcludeArtist) {
                TrackActionRow(
                    icon = if (isArtistExcluded) {
                        Icons.Rounded.Recommend
                    } else {
                        Icons.Rounded.DoNotDisturbOn
                    },
                    label = if (isArtistExcluded) strings.includeArtist else strings.excludeArtist,
                    tint = if (com.luc4n3x.levyra.ui.theme.LevyraIsSpotify) LevyraText else if (isArtistExcluded) LevyraCyan else LevyraPink,
                    onClick = { perform(onToggleExcludeArtist) }
                )
            }
            contentFilter?.let { filter ->
                val aiCopy = remember(strings.code) { aiMusicFilterCopy(strings.code) }
                var labelMenuVisible by remember { mutableStateOf(false) }
                TrackActionRow(
                    icon = Icons.Rounded.Block,
                    label = if (filter.isBlocked) aiCopy.unblockSong else aiCopy.blockSong,
                    tint = if (filter.isBlocked) LevyraCyan else LevyraText,
                    onClick = { perform(filter.onToggleBlock) }
                )
                Box {
                    TrackActionRow(
                        icon = Icons.Rounded.AutoAwesome,
                        label = filter.userLabel?.let { "${aiCopy.label} · ${aiLabelName(it, aiCopy)}" } ?: aiCopy.label,
                        onClick = { labelMenuVisible = true }
                    )
                    AiLabelMenu(
                        expanded = labelMenuVisible,
                        copy = aiCopy,
                        current = filter.userLabel,
                        removable = filter.userLabel != null,
                        onDismiss = { labelMenuVisible = false },
                        onSelect = { label ->
                            labelMenuVisible = false
                            perform { filter.onLabel(label) }
                        }
                    )
                }
            }
        }
        }
    }
}

@Composable
internal fun LevyraActionSheetFrame(
    animationsEnabled: Boolean,
    onDismiss: () -> Unit,
    content: @Composable ColumnScope.(perform: (() -> Unit) -> Unit) -> Unit
) {
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val dragOffset = remember { Animatable(0f) }
    val dismissDistancePx = remember(density) { with(density) { TrackActionSheetDismissDistance.toPx() } }
    var visible by remember { mutableStateOf(false) }
    var closing by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) { visible = true }
    LaunchedEffect(closing) {
        if (closing) {
            if (animationsEnabled) delay(TrackActionSheetExitMs.toLong())
            onDismiss()
        }
    }

    val dismiss: () -> Unit = {
        if (!closing) {
            visible = false
            closing = true
        }
    }
    val perform: (() -> Unit) -> Unit = { action ->
        if (!closing) {
            action()
            dismiss()
        }
    }

    BackHandler(enabled = !closing, onBack = dismiss)

    val scrimEnter = if (animationsEnabled) {
        fadeIn(animationSpec = tween(TrackActionSheetEnterMs))
    } else {
        EnterTransition.None
    }
    val scrimExit = if (animationsEnabled) {
        fadeOut(animationSpec = tween(TrackActionSheetExitMs))
    } else {
        ExitTransition.None
    }
    val sheetEnter = if (animationsEnabled) {
        slideInVertically(
            animationSpec = tween(TrackActionSheetEnterMs),
            initialOffsetY = { it }
        ) + fadeIn(animationSpec = tween(TrackActionSheetEnterMs))
    } else {
        EnterTransition.None
    }
    val sheetExit = if (animationsEnabled) {
        slideOutVertically(
            animationSpec = tween(TrackActionSheetExitMs),
            targetOffsetY = { it }
        ) + fadeOut(animationSpec = tween(TrackActionSheetExitMs))
    } else {
        ExitTransition.None
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .levyraTvOverlay(visible, zIndex = 60f)
    ) {
        AnimatedVisibility(
            visible = visible,
            enter = scrimEnter,
            exit = scrimExit
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.58f))
                    .levyraPointerOnly()
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = dismiss
                    )
            )
        }

        AnimatedVisibility(
            visible = visible,
            modifier = Modifier.align(Alignment.BottomCenter),
            enter = sheetEnter,
            exit = sheetExit
        ) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 620.dp)
                    .offset { IntOffset(0, dragOffset.value.roundToInt()) }
                    .levyraPointerOnly()
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {}
                    ),
                color = trackActionSheetSurface,
                border = BorderStroke(1.dp, trackActionSheetBorder),
                shape = TrackActionSheetShape,
                tonalElevation = 0.dp,
                shadowElevation = 26.dp
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .pointerInput(Unit) {
                                detectVerticalDragGestures(
                                    onDragEnd = {
                                        if (dragOffset.value > dismissDistancePx) {
                                            dismiss()
                                        } else {
                                            scope.launch { settleDragOffset(dragOffset, animationsEnabled) }
                                        }
                                    },
                                    onDragCancel = {
                                        scope.launch { settleDragOffset(dragOffset, animationsEnabled) }
                                    }
                                ) { change, delta ->
                                    change.consume()
                                    scope.launch {
                                        dragOffset.snapTo((dragOffset.value + delta).coerceAtLeast(0f))
                                    }
                                }
                            }
                            .padding(top = 11.dp, bottom = 7.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .width(44.dp)
                                .height(4.dp)
                                .clip(CircleShape)
                                .background(LevyraMuted.copy(alpha = 0.34f))
                        )
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                    ) {
                        content(perform)
                    }
                }
            }
        }
    }
}

private suspend fun settleDragOffset(dragOffset: Animatable<Float, AnimationVector1D>, animationsEnabled: Boolean) {
    if (animationsEnabled) {
        dragOffset.animateTo(
            targetValue = 0f,
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioLowBouncy,
                stiffness = Spring.StiffnessMediumLow
            )
        )
    } else {
        dragOffset.snapTo(0f)
    }
}

@Composable
private fun TrackActionHeader(
    track: Track,
    isFavorite: Boolean,
    favoriteLabel: String,
    onToggleFavorite: () -> Unit
) {
    ActionSheetHeader(
        artworkUrl = track.largeThumbnailUrl.ifBlank { track.thumbnailUrl },
        title = track.title,
        subtitle = track.artist,
        explicit = track.explicit,
        placeholder = Icons.Rounded.MusicNote
    ) {
        Box(
            modifier = Modifier
                .size(46.dp)
                .clip(CircleShape)
                .clickable(onClick = onToggleFavorite),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                contentDescription = favoriteLabel,
                tint = if (isFavorite) LevyraPink else LevyraMuted,
                modifier = Modifier.size(23.dp)
            )
        }
    }
}

@Composable
private fun ActionSheetHeader(
    artworkUrl: String,
    title: String,
    subtitle: String,
    explicit: Boolean,
    placeholder: ImageVector,
    trailing: (@Composable () -> Unit)? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 18.dp, end = if (trailing != null) 8.dp else 18.dp, top = 6.dp, bottom = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        val artworkShape = RoundedCornerShape(14.dp)
        Box(
            modifier = Modifier
                .size(56.dp)
                .clip(artworkShape)
                .background(trackActionSheetTile),
            contentAlignment = Alignment.Center
        ) {
            if (artworkUrl.isNotBlank()) {
                StableRemoteArtwork(
                    url = artworkUrl,
                    contentDescription = title,
                    modifier = Modifier
                        .fillMaxSize()
                        .aspectRatio(1f),
                    contentScale = ContentScale.Crop
                )
            } else {
                Icon(
                    imageVector = placeholder,
                    contentDescription = null,
                    tint = LevyraMuted,
                    modifier = Modifier.size(24.dp)
                )
            }
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            LevyraMediaTitle(
                text = title, explicit = explicit,
                color = LevyraText,
                fontSize = 15.sp,
                lineHeight = LevyraTypeRhythm.lineHeight(15.sp),
                fontWeight = FontWeight.Black,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (subtitle.isNotBlank()) {
                Text(
                    text = subtitle,
                    color = LevyraMuted,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        trailing?.invoke()
    }
}

@Composable
internal fun LevyraCollectionActionSheet(
    title: String,
    subtitle: String,
    artworkUrl: String,
    explicit: Boolean,
    animationsEnabled: Boolean,
    onDismiss: () -> Unit,
    onOpen: () -> Unit,
    openLabel: String,
    openIcon: ImageVector = Icons.Rounded.Album,
    onPlay: (() -> Unit)? = null,
    onShare: (() -> Unit)? = null,
    onDownload: (() -> Unit)? = null,
    downloadLabel: String? = null,
    isPinnedToHome: Boolean = false,
    onTogglePinToHome: (() -> Unit)? = null,
    hideFromHomeLabel: String = "",
    onHideFromHome: (() -> Unit)? = null
) {
    val strings = LocalLevyraStrings.current
    val localMode = com.luc4n3x.levyra.ui.localmode.LocalLevyraLocalMode.current
    val speedDialCopy = remember(strings) { strings.speedDialCopy() }
    LevyraActionSheetFrame(animationsEnabled = animationsEnabled, onDismiss = onDismiss) { perform ->
        ActionSheetHeader(
            artworkUrl = artworkUrl,
            title = title,
            subtitle = subtitle,
            explicit = explicit,
            placeholder = Icons.AutoMirrored.Rounded.QueueMusic
        )
        TrackActionDivider()
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (onPlay != null) {
                TrackActionTile(
                    icon = Icons.Rounded.PlayArrow,
                    label = strings.play,
                    animationsEnabled = animationsEnabled,
                    modifier = Modifier.weight(1f),
                    onClick = { perform(onPlay) }
                )
            }
            TrackActionTile(
                icon = openIcon,
                label = openLabel,
                animationsEnabled = animationsEnabled,
                modifier = Modifier.weight(1f),
                onClick = { perform(onOpen) }
            )
            if (onShare != null) {
                TrackActionTile(
                    icon = Icons.Rounded.Share,
                    label = strings.share,
                    animationsEnabled = animationsEnabled,
                    modifier = Modifier.weight(1f),
                    onClick = { perform(onShare) }
                )
            }
        }
        if (onTogglePinToHome != null || onDownload != null || onHideFromHome != null) {
            TrackActionDivider()
            Column(modifier = Modifier.padding(top = 6.dp, bottom = 14.dp)) {
                if (onTogglePinToHome != null) {
                    TrackActionRow(
                        icon = Icons.Rounded.PushPin,
                        label = if (isPinnedToHome) speedDialCopy.removeFromHome else speedDialCopy.addToHome,
                        tint = if (isPinnedToHome) LevyraCyan else LevyraText,
                        onClick = { perform(onTogglePinToHome) }
                    )
                }
                if (onDownload != null) {
                    TrackActionRow(
                        icon = Icons.Rounded.Download,
                        label = downloadLabel ?: strings.download,
                        onClick = { perform(onDownload) }
                    )
                }
                if (onHideFromHome != null) {
                    TrackActionRow(
                        icon = Icons.Rounded.VisibilityOff,
                        label = hideFromHomeLabel,
                        onClick = { perform(onHideFromHome) }
                    )
                }
            }
        }
    }
}

@Composable
private fun TrackActionDivider() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(
                if (com.luc4n3x.levyra.ui.theme.LevyraIsSpotify) androidx.compose.ui.graphics.SolidColor(com.luc4n3x.levyra.ui.theme.SpotifyDesign.highlight) else Brush.horizontalGradient(
                    listOf(
                        Color.Transparent,
                        LevyraCyan.copy(alpha = 0.26f),
                        LevyraViolet.copy(alpha = 0.22f),
                        Color.Transparent
                    )
                )
            )
    )
}

@Composable
private fun TrackActionTile(
    icon: ImageVector,
    label: String,
    animationsEnabled: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp)
                .semantics {
                    contentDescription = label
                    role = Role.Button
                }
                .trackActionPressable(animationsEnabled = animationsEnabled, onClick = onClick),
            color = trackActionSheetTile,
            border = BorderStroke(1.dp, trackActionSheetTileBorder),
            shape = RoundedCornerShape(18.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = LevyraText,
                    modifier = Modifier.size(23.dp)
                )
            }
        }
        Text(
            text = label,
            color = LevyraText.copy(alpha = 0.88f),
            fontSize = 11.5.sp,
            lineHeight = LevyraTypeRhythm.lineHeight(11.5.sp),
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun TrackActionRow(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    enabled: Boolean = true,
    tint: Color = LevyraText,
    trailing: (@Composable () -> Unit)? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 15.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(17.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (enabled) tint.copy(alpha = 0.92f) else LevyraMuted.copy(alpha = 0.6f),
            modifier = Modifier.size(22.dp)
        )
        Text(
            text = label,
            color = if (enabled) tint else LevyraMuted.copy(alpha = 0.7f),
            fontSize = 14.5.sp,
            lineHeight = LevyraTypeRhythm.lineHeight(14.5.sp),
            fontWeight = FontWeight.SemiBold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        if (trailing != null) {
            trailing()
        }
    }
}

@Composable
private fun Modifier.trackActionPressable(
    animationsEnabled: Boolean,
    onClick: () -> Unit
): Modifier {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && animationsEnabled) 0.95f else 1f,
        animationSpec = spring(dampingRatio = 0.6f, stiffness = 400f),
        label = "track-action-tile"
    )
    return this
        .graphicsLayer { scaleX = scale; scaleY = scale }
        .clickable(
            interactionSource = interaction,
            indication = if (animationsEnabled) LevyraFocusIndication else LocalIndication.current,
            onClick = onClick
        )
}
