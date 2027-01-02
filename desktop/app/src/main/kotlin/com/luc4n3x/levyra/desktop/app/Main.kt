package com.luc4n3x.levyra.desktop.app

import com.luc4n3x.levyra.ui.i18n.legalTermsRequired
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.awt.SwingWindow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.isSpecified
import androidx.compose.ui.window.ApplicationScope
import androidx.compose.ui.window.Tray
import androidx.compose.ui.window.WindowPlacement
import androidx.compose.ui.window.WindowPosition
import androidx.compose.ui.window.WindowState
import androidx.compose.ui.window.awaitApplication
import androidx.compose.runtime.SideEffect
import kotlinx.coroutines.runBlocking
import androidx.compose.ui.window.rememberWindowState
import coil3.ImageLoader
import coil3.annotation.ExperimentalCoilApi
import coil3.compose.setSingletonImageLoaderFactory
import coil3.disk.DiskCache
import coil3.network.DeDupeConcurrentRequestStrategy
import coil3.network.okhttp.OkHttpNetworkFetcherFactory
import coil3.request.crossfade
import com.luc4n3x.levyra.data.ArtworkResolutionInterceptor
import com.luc4n3x.levyra.data.YoutubeAvatarFallbackInterceptor
import com.luc4n3x.levyra.desktop.app.di.AppContainer
import com.luc4n3x.levyra.desktop.app.state.Destination
import com.luc4n3x.levyra.desktop.app.state.PlaybackController
import com.luc4n3x.levyra.desktop.app.state.PlaybackUiState
import com.luc4n3x.levyra.desktop.app.ui.DesktopUpdateHost
import com.luc4n3x.levyra.desktop.app.ui.LevyraRoot
import com.luc4n3x.levyra.desktop.app.ui.components.LevyraTitleBar
import com.luc4n3x.levyra.desktop.app.ui.components.MacTitleBarArea
import com.luc4n3x.levyra.desktop.app.ui.components.TextInputFocus
import com.luc4n3x.levyra.desktop.app.ui.components.LocalLevyraAppIcon
import com.luc4n3x.levyra.desktop.app.ui.components.appIconResource
import org.jetbrains.compose.resources.getDrawableResourceBytes
import org.jetbrains.compose.resources.getSystemResourceEnvironment
import com.luc4n3x.levyra.desktop.app.ui.components.levyraAppIconPainter
import com.luc4n3x.levyra.desktop.app.ui.components.levyraMarkPainter
import com.luc4n3x.levyra.domain.LevyraAppIcon
import androidx.compose.ui.graphics.painter.Painter
import com.luc4n3x.levyra.desktop.app.ui.i18n.LevyraStrings
import com.luc4n3x.levyra.desktop.app.ui.i18n.rememberDesktopStrings
import com.luc4n3x.levyra.desktop.app.ui.player.MiniPlayerWindow
import com.luc4n3x.levyra.desktop.app.ui.theme.LevyraTheme
import com.luc4n3x.levyra.desktop.core.model.ThemeMode
import com.luc4n3x.levyra.desktop.core.storage.LibraryData
import com.luc4n3x.levyra.desktop.core.storage.WindowPlacement as StoredPlacement
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import okio.Path.Companion.toOkioPath
import java.awt.Dimension
import java.beans.PropertyChangeListener

@OptIn(ExperimentalCoilApi::class, ExperimentalComposeUiApi::class)
fun main(args: Array<String>) {
    DesktopCrashHandler.install()
    if (DesktopPlatform.isMac) System.setProperty("apple.awt.enableTemplateImages", "true")
    val initialPayload = DesktopLinkRouter.launchPayload(args)
    val instanceManager = DesktopInstanceManager.acquire(initialPayload) ?: return
    LinuxDesktopIntegration.linkWindowsToLauncher()
    val motionScale = DesktopMotionScale()

    runBlocking(motionScale) { awaitApplication {
        val container = remember { AppContainer() }
        val lifecycleScope = rememberCoroutineScope()
        var quitting by remember { mutableStateOf(false) }
        val stored = remember { container.windowPlacementStore.read() }
        val windowState = rememberWindowState(
            size = DpSize(stored.width.dp, stored.height.dp),
            position = if (stored.hasPosition) {
                WindowPosition(stored.x.dp, stored.y.dp)
            } else {
                WindowPosition.PlatformDefault
            },
            placement = if (stored.maximized) {
                WindowPlacement.Maximized
            } else {
                WindowPlacement.Floating
            }
        )
        var windowVisible by remember { mutableStateOf(true) }
        var miniPlayerVisible by remember { mutableStateOf(false) }
        var restorePulse by remember { mutableIntStateOf(0) }
        val trayAvailable = remember { !java.awt.GraphicsEnvironment.isHeadless() && java.awt.SystemTray.isSupported() }
        val settings by container.settingsStore.settings.collectAsState()
        SideEffect { motionScale.follow(settings) }
        val termsPending = legalTermsRequired(settings.termsAcceptedVersion)
        val library by container.libraryStore.library.collectAsState()
        val chromePlaybackFlow = remember(container) {
            container.appModel.relayController.playerState
                .map(PlaybackUiState::withoutTransientUiTicks)
                .distinctUntilChanged()
        }
        val playback by chromePlaybackFlow.collectAsState(
            initial = container.appModel.relayController.playerState.value.withoutTransientUiTicks()
        )
        val strings = rememberDesktopStrings(settings.language)

        setSingletonImageLoaderFactory { context ->
            ImageLoader.Builder(context)
                .components {
                    add(OkHttpNetworkFetcherFactory(concurrentRequestStrategy = ::DeDupeConcurrentRequestStrategy))
                    add(ArtworkResolutionInterceptor(resolveStringModels = false))
                    add(YoutubeAvatarFallbackInterceptor())
                }
                .diskCache {
                    DiskCache.Builder()
                        .directory(container.paths.artworkCache.toOkioPath())
                        .maxSizeBytes(ARTWORK_CACHE_BYTES)
                        .build()
                }
                .crossfade(false)
                .build()
        }

        fun persistWindow() = persistPlacement(container, windowState)

        fun routeLink(payload: String) {
            if (legalTermsRequired(container.settingsStore.settings.value.termsAcceptedVersion)) return
            DesktopLinkRouter.route(payload, container.appModel)
        }

        fun showMainWindow() {
            windowVisible = true
            windowState.isMinimized = false
            restorePulse += 1
        }

        fun quit() {
            if (quitting) return
            quitting = true
            lifecycleScope.launch {
                try {
                    withContext(Dispatchers.IO) {
                        persistWindow()
                        container.shutdown()
                    }
                } finally {
                    instanceManager.close()
                    exitApplication()
                }
            }
        }

        fun closeWindow() {
            if (settings.minimizeToTray && trayAvailable) {
                persistWindow()
                windowVisible = false
            } else {
                quit()
            }
        }

        DisposableEffect(instanceManager) {
            onDispose { instanceManager.close() }
        }

        LaunchedEffect(Unit) {
            MacDesktopIntegration.install(
                onReopen = ::showMainWindow,
                onOpenLink = { payload ->
                    showMainWindow()
                    routeLink(payload)
                },
                onQuit = ::quit
            )
        }

        LaunchedEffect(instanceManager) {
            instanceManager.requests.collect { payload ->
                showMainWindow()
                if (payload.isNotBlank()) {
                    routeLink(payload)
                }
            }
        }

        LaunchedEffect(container) {
            withContext(Dispatchers.IO) { DesktopProtocolRegistrar.register() }
            if (initialPayload.isNotBlank()) {
                routeLink(initialPayload)
            }
        }

        LaunchedEffect(playback.current?.id) {
            if (playback.current == null) miniPlayerVisible = false
        }

        val mediaKeysEnabled = settings.globalMediaKeys && !termsPending
        DisposableEffect(mediaKeysEnabled) {
            val linuxMedia = if (mediaKeysEnabled && DesktopPlatform.isLinux) {
                LinuxMprisService(container.playbackController, ::showMainWindow, ::quit, onOpen = { payload ->
                    showMainWindow()
                    routeLink(payload)
                }).also { it.start() }
            } else null
            val macMedia = if (mediaKeysEnabled && DesktopPlatform.isMac) {
                MacNowPlaying(container.playbackController, container.appModel.relayController.playerState).also { it.start() }
            } else null
            val mediaKeys = if (mediaKeysEnabled) {
                WindowsMediaKeys { action ->
                    when (action) {
                        MediaKeyAction.PLAY_PAUSE -> container.playbackController.togglePlayPause()
                        MediaKeyAction.NEXT -> container.playbackController.next(automatic = false)
                        MediaKeyAction.PREVIOUS -> container.playbackController.previous()
                        MediaKeyAction.STOP -> container.playbackController.stopFromSystem()
                    }
                }.takeIf { it.start() }
            } else {
                null
            }
            onDispose { mediaKeys?.stop(); linuxMedia?.close(); macMedia?.close() }
        }

        val activeStrings = strings ?: return@awaitApplication
        val selectedAppIcon = LevyraAppIcon.fromId(settings.appIcon)
        val appIcon = levyraAppIconPainter(selectedAppIcon)
        LaunchedEffect(container, selectedAppIcon) {
            withContext(Dispatchers.IO) {
                val png = getDrawableResourceBytes(getSystemResourceEnvironment(), appIconResource(selectedAppIcon))
                DesktopLauncherShortcuts.apply(selectedAppIcon, png, container.paths.root)
            }
        }

        LevyraTray(
            icon = if (DesktopPlatform.isMac) levyraMarkPainter() else appIcon,
            strings = activeStrings,
            playbackController = container.playbackController,
            trackTooltip = playback.current?.let { track ->
                listOf(track.title, track.artist)
                    .filter { it.isNotBlank() }
                    .joinToString(" · ")
                    .ifBlank { null }
            },
            miniPlayerVisible = miniPlayerVisible,
            playerAvailable = playback.current != null && !termsPending,
            playbackEnabled = !termsPending,
            onShow = ::showMainWindow,
            onToggleMiniPlayer = { miniPlayerVisible = !miniPlayerVisible },
            onQuit = ::quit
        )

        SwingWindow(
            onCloseRequest = ::closeWindow,
            state = windowState,
            visible = windowVisible,
            title = activeStrings.appName,
            icon = appIcon,
            onKeyEvent = { event ->
                val action = DesktopShortcuts.resolve(event, TextInputFocus.active)
                if (action == null || termsPending) {
                    false
                } else {
                    applyShortcut(
                        action = action,
                        container = container,
                        playback = container.appModel.relayController.playerState.value,
                        onToggleMiniPlayer = {
                            if (container.appModel.relayController.playerState.value.current != null) {
                                miniPlayerVisible = !miniPlayerVisible
                            }
                        }
                    )
                    true
                }
            },
            init = MacWindowChrome::extendContent
        ) {
            DisposableEffect(window) {
                val fitMinimumSize = PropertyChangeListener {
                    val screen = window.graphicsConfiguration.bounds
                    val taskbar = window.toolkit.getScreenInsets(window.graphicsConfiguration)
                    window.minimumSize = Dimension(
                        minOf(MIN_WINDOW_WIDTH, screen.width - taskbar.left - taskbar.right),
                        minOf(MIN_WINDOW_HEIGHT, screen.height - taskbar.top - taskbar.bottom)
                    )
                }
                fitMinimumSize.propertyChange(null)
                window.addPropertyChangeListener("graphicsConfiguration", fitMinimumSize)
                onDispose { window.removePropertyChangeListener("graphicsConfiguration", fitMinimumSize) }
            }

            val systemDark = isSystemInDarkTheme()
            val darkWindow = when (settings.themeMode) {
                ThemeMode.DARK -> true
                ThemeMode.LIGHT -> false
                ThemeMode.SYSTEM -> systemDark
            }

            DisposableEffect(window, darkWindow) {
                WindowsWindowStyling.apply(window, darkWindow)
                onDispose { persistWindow() }
            }

            val fullscreen = windowState.placement == WindowPlacement.Fullscreen
            LaunchedEffect(window, darkWindow, fullscreen) {
                MacWindowChrome.style(window, darkWindow, fullscreen)
            }

            LaunchedEffect(restorePulse, windowVisible) {
                if (windowVisible) {
                    window.toFront()
                    window.requestFocus()
                }
            }

            var caption by remember { mutableStateOf<WindowsCaption?>(null) }
            LaunchedEffect(window, windowVisible, settings.customTitleBar) {
                val installed = caption
                if (!settings.customTitleBar) {
                    installed?.release()
                    caption = null
                } else if (installed == null && windowVisible) {
                    caption = WindowsCaption.install(window)
                }
            }
            DisposableEffect(window) {
                onDispose { caption?.release() }
            }

            fun toggleMaximize() {
                windowState.placement = if (windowState.placement == WindowPlacement.Maximized) {
                    WindowPlacement.Floating
                } else {
                    WindowPlacement.Maximized
                }
            }

            val titleBar: @Composable (WindowsCaption?, Dp) -> Unit = { activeCaption, leadingInset ->
                LevyraTheme(themeMode = settings.themeMode) {
                    LevyraTitleBar(
                        caption = activeCaption,
                        leadingInset = leadingInset,
                        searchLabel = activeStrings.searchPlaceholder,
                        miniPlayerLabel = activeStrings.miniPlayer.takeIf { playback.current != null },
                        miniPlayerActive = miniPlayerVisible,
                        maximized = windowState.placement == WindowPlacement.Maximized,
                        minimizeLabel = activeStrings.windowMinimize,
                        maximizeLabel = activeStrings.windowMaximize,
                        restoreLabel = activeStrings.windowRestore,
                        closeLabel = activeStrings.close,
                        onSearch = { container.appModel.navigate(Destination.SEARCH) },
                        onToggleMiniPlayer = { miniPlayerVisible = !miniPlayerVisible },
                        onMinimize = { windowState.isMinimized = true },
                        onToggleMaximize = ::toggleMaximize,
                        onClose = ::closeWindow
                    )
                }
            }

            CompositionLocalProvider(LocalLevyraAppIcon provides selectedAppIcon) {
                Column(modifier = Modifier.fillMaxSize()) {
                    if (DesktopPlatform.isMac) {
                        MacTitleBarArea(onToggleMaximize = ::toggleMaximize) {
                            titleBar(null, if (fullscreen) TITLE_BAR_INSET else TRAFFIC_LIGHTS_INSET)
                        }
                    } else {
                        val activeCaption = caption
                        if (activeCaption != null || DesktopPlatform.isLinux) titleBar(activeCaption, TITLE_BAR_INSET)
                    }
                    Box(modifier = Modifier.weight(1f)) {
                        DesktopUpdateHost(
                            controller = container.updateController,
                            language = settings.language,
                            themeMode = settings.themeMode,
                            enabled = settings.onboardingCompleted && !termsPending,
                            onInstallReady = ::quit
                        ) {
                            LevyraRoot(model = container.appModel, onExit = ::quit)
                        }
                    }
                }
            }
        }

        if (miniPlayerVisible && playback.current != null && !termsPending) {
            MiniPlayerHost(
                icon = appIcon,
                container = container,
                library = library,
                strings = activeStrings,
                themeMode = settings.themeMode,
                onOpenMain = ::showMainWindow,
                onClose = { miniPlayerVisible = false }
            )
        }
    } }
    exitDesktop(0)
}

@Composable
private fun MiniPlayerHost(
    icon: Painter,
    container: AppContainer,
    library: LibraryData,
    strings: LevyraStrings,
    themeMode: ThemeMode,
    onOpenMain: () -> Unit,
    onClose: () -> Unit
) {
    val playback by container.appModel.relayController.playerState.collectAsState()
    val current = playback.current ?: return
    MiniPlayerWindow(
        icon = icon,
        state = playback,
        strings = strings,
        themeMode = themeMode,
        isFavorite = library.favorites.any { it.id == current.id },
        onPlayPause = container.playbackController::togglePlayPause,
        onPrevious = container.playbackController::previous,
        onNext = { container.playbackController.next(automatic = false) },
        onSeek = container.playbackController::seekTo,
        onToggleFavorite = { container.appModel.toggleFavorite(current) },
        onOpenMain = onOpenMain,
        onClose = onClose
    )
}

@Composable
private fun ApplicationScope.LevyraTray(
    icon: Painter,
    strings: LevyraStrings,
    playbackController: PlaybackController,
    trackTooltip: String?,
    miniPlayerVisible: Boolean,
    playerAvailable: Boolean,
    playbackEnabled: Boolean,
    onShow: () -> Unit,
    onToggleMiniPlayer: () -> Unit,
    onQuit: () -> Unit
) {
    if (!java.awt.SystemTray.isSupported()) return
    Tray(
        icon = icon,
        tooltip = trackTooltip?.let { "${strings.appName} · $it" } ?: strings.appName,
        onAction = onShow,
        menu = {
            Item(strings.trayShow, onClick = onShow)
            if (playbackEnabled) {
                Item(
                    strings.trayPlayPause,
                    onClick = playbackController::togglePlayPause
                )
                Item(
                    strings.trayNext,
                    onClick = { playbackController.next(automatic = false) }
                )
            }
            if (playerAvailable) {
                Item(
                    if (miniPlayerVisible) {
                        "${strings.close} · Mini ${strings.navNowPlaying}"
                    } else {
                        "${strings.settingsOpenFolder} · Mini ${strings.navNowPlaying}"
                    },
                    onClick = onToggleMiniPlayer
                )
            }
            Separator()
            Item(strings.trayQuit, onClick = onQuit)
        }
    )
}

private fun persistPlacement(
    container: AppContainer,
    windowState: WindowState
) {
    runCatching {
        val current = container.windowPlacementStore.read()
        if (windowState.placement != WindowPlacement.Floating) {
            container.windowPlacementStore.write(
                current.copy(maximized = windowState.placement == WindowPlacement.Maximized)
            )
            return@runCatching
        }
        val position = windowState.position
        val hasPosition = position.x.isSpecified && position.y.isSpecified
        container.windowPlacementStore.write(
            StoredPlacement(
                width = windowState.size.width.value.toInt().coerceAtLeast(MIN_WINDOW_WIDTH),
                height = windowState.size.height.value.toInt().coerceAtLeast(MIN_WINDOW_HEIGHT),
                x = if (hasPosition) position.x.value.toInt() else current.x,
                y = if (hasPosition) position.y.value.toInt() else current.y,
                maximized = false
            )
        )
    }
}

private fun applyShortcut(
    action: ShortcutAction,
    container: AppContainer,
    playback: PlaybackUiState,
    onToggleMiniPlayer: () -> Unit
) {
    val controller = container.playbackController
    when (action) {
        ShortcutAction.PLAY_PAUSE -> controller.togglePlayPause()
        ShortcutAction.NEXT -> controller.next(automatic = false)
        ShortcutAction.PREVIOUS -> controller.previous()
        ShortcutAction.SEEK_FORWARD -> controller.seekTo(
            seekTarget(playback, DesktopShortcuts.SEEK_STEP_MS)
        )

        ShortcutAction.SEEK_BACKWARD -> controller.seekTo(
            seekTarget(playback, -DesktopShortcuts.SEEK_STEP_MS)
        )

        ShortcutAction.VOLUME_UP -> controller.setVolume(playback.volume + DesktopShortcuts.VOLUME_STEP)
        ShortcutAction.VOLUME_DOWN -> controller.setVolume(playback.volume - DesktopShortcuts.VOLUME_STEP)
        ShortcutAction.TOGGLE_MUTE -> controller.toggleMuted()
        ShortcutAction.TOGGLE_SHUFFLE -> controller.toggleShuffle()
        ShortcutAction.CYCLE_REPEAT -> controller.cycleRepeat()
        ShortcutAction.TOGGLE_QUEUE -> container.appModel.toggleQueue()
        ShortcutAction.TOGGLE_MINI_PLAYER -> onToggleMiniPlayer()
        ShortcutAction.OPEN_SEARCH -> container.appModel.navigate(Destination.SEARCH)
        ShortcutAction.OPEN_NOW_PLAYING -> container.appModel.navigate(Destination.NOW_PLAYING)
    }
}

private fun seekTarget(playback: PlaybackUiState, deltaMs: Long): Long {
    val target = playback.positionMs + deltaMs
    val duration = playback.durationMs
    return if (duration > 0L) target.coerceIn(0L, duration) else target.coerceAtLeast(0L)
}

private fun PlaybackUiState.withoutTransientUiTicks(): PlaybackUiState = copy(
    positionMs = 0L,
    sleepRemainingMs = 0L
)

private const val ARTWORK_CACHE_BYTES = 512L * 1024L * 1024L
private const val MIN_WINDOW_WIDTH = 960
private const val MIN_WINDOW_HEIGHT = 640
private val TITLE_BAR_INSET = 18.dp
private val TRAFFIC_LIGHTS_INSET = 84.dp
