package com.luc4n3x.levyra.feature.floatingplayer

import android.annotation.SuppressLint
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.res.Configuration
import android.graphics.PixelFormat
import android.graphics.Rect
import android.hardware.display.DisplayManager
import android.os.Build
import android.os.PowerManager
import android.util.Size
import android.view.Display
import android.view.Gravity
import android.view.MotionEvent
import android.view.ViewConfiguration
import android.view.WindowInsets
import android.view.WindowManager
import android.widget.FrameLayout
import androidx.annotation.WorkerThread
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.core.content.ContextCompat
import androidx.core.content.edit
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.luc4n3x.levyra.data.LevyraPreferences
import com.luc4n3x.levyra.domain.LevyraLanguageCatalog
import com.luc4n3x.levyra.ui.floatingplayer.FloatingPlayerActions
import com.luc4n3x.levyra.ui.floatingplayer.FloatingPlayerPill
import com.luc4n3x.levyra.ui.floatingplayer.FloatingPlayerUiState
import com.luc4n3x.levyra.ui.i18n.LevyraStrings
import com.luc4n3x.levyra.ui.i18n.LocalLevyraStrings
import com.luc4n3x.levyra.ui.theme.LevyraTheme
import kotlin.math.hypot
import kotlin.math.roundToInt
import timber.log.Timber

internal class FloatingPlayerWindow private constructor(
    private val context: Context,
    initialState: FloatingPlayerUiState,
    private val actions: FloatingPlayerActions
) : SavedStateRegistryOwner {
    private val lifecycleRegistry = LifecycleRegistry(this)
    private val savedStateController = SavedStateRegistryController.create(this)
    override val lifecycle: Lifecycle get() = lifecycleRegistry
    override val savedStateRegistry: SavedStateRegistry get() = savedStateController.savedStateRegistry

    private val windowManager = context.getSystemService(WindowManager::class.java)
    private val store = placementStore(context)
    private var anchor = FloatingPlayerAnchor().let {
        FloatingPlayerAnchor(store.getFloat(KEY_X, it.x), store.getFloat(KEY_Y, it.y))
    }
    private val languageCode = LevyraPreferences(context).languageCode()
    private val rtl = LevyraLanguageCatalog.isRtl(languageCode)
    private var expanded by mutableStateOf(store.getBoolean(KEY_EXPANDED, true))
    private var state by mutableStateOf(initialState)
    private val root = FloatingPlayerLayout(context, ::drag, ::savePlacement, ::place)
    private val params = WindowManager.LayoutParams(
        WindowManager.LayoutParams.WRAP_CONTENT,
        WindowManager.LayoutParams.WRAP_CONTENT,
        WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
        PixelFormat.TRANSLUCENT
    ).apply {
        @SuppressLint("RtlHardcoded")
        gravity = Gravity.TOP or Gravity.LEFT
        title = "Levyra floating player"
    }

    private val screenReceiver = object : BroadcastReceiver() {
        override fun onReceive(receiverContext: Context, intent: Intent) = followScreen()
    }

    fun update(value: FloatingPlayerUiState) {
        state = value
    }

    fun close() {
        context.unregisterReceiver(screenReceiver)
        windowManager.removeView(root)
        lifecycleRegistry.currentState = Lifecycle.State.DESTROYED
    }

    private fun show() {
        savedStateController.performRestore(null)
        lifecycleRegistry.currentState = Lifecycle.State.CREATED
        val strings = LevyraStrings.forCode(languageCode)
        val direction = if (rtl) LayoutDirection.Rtl else LayoutDirection.Ltr
        root.setViewTreeLifecycleOwner(this)
        root.setViewTreeSavedStateRegistryOwner(this)
        root.addView(
            ComposeView(context).apply {
                setContent {
                    LevyraTheme {
                        CompositionLocalProvider(
                            LocalLevyraStrings provides strings,
                            LocalLayoutDirection provides direction
                        ) {
                            FloatingPlayerPill(
                                state = state,
                                expanded = expanded,
                                actions = actions,
                                onExpandedChange = {
                                    expanded = it
                                    savePlacement()
                                },
                                onSeekArea = root.seekArea::set
                            )
                        }
                    }
                }
            }
        )
        windowManager.addView(root, params)
        ContextCompat.registerReceiver(
            context,
            screenReceiver,
            IntentFilter(Intent.ACTION_SCREEN_ON).apply { addAction(Intent.ACTION_SCREEN_OFF) },
            ContextCompat.RECEIVER_NOT_EXPORTED
        )
        followScreen()
        place()
    }

    private fun followScreen() {
        val interactive = context.getSystemService(PowerManager::class.java).isInteractive
        lifecycleRegistry.currentState = if (interactive) Lifecycle.State.RESUMED else Lifecycle.State.CREATED
    }

    private fun drag(deltaX: Float, deltaY: Float) {
        val area = availableArea()
        anchor = FloatingPlayerAnchor(
            x = horizontal(area).drag(anchor.x, deltaX),
            y = floatingPlayerFraction(anchor.y, deltaY, area.height, root.height)
        )
        place()
    }

    private fun place() {
        if (lifecycleRegistry.currentState == Lifecycle.State.DESTROYED) return
        val area = availableArea()
        val x = horizontal(area).left(anchor.x).roundToInt()
        val y = floatingPlayerOffset(anchor.y, area.height, root.height)
        if (params.x == x && params.y == y) return
        params.x = x
        params.y = y
        windowManager.updateViewLayout(root, params)
    }

    private fun horizontal(area: Size) = FloatingPlayerWidth(
        screen = area.width,
        pill = root.width,
        cover = minOf(root.width, root.height),
        coverOnRight = rtl
    )

    private fun savePlacement() = store.edit {
        putFloat(KEY_X, anchor.x)
        putFloat(KEY_Y, anchor.y)
        putBoolean(KEY_EXPANDED, expanded)
    }

    private fun availableArea(): Size {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
            return context.resources.displayMetrics.let { Size(it.widthPixels, it.heightPixels) }
        }
        val metrics = windowManager.currentWindowMetrics
        val insets = metrics.windowInsets.getInsetsIgnoringVisibility(
            WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout()
        )
        return Size(
            metrics.bounds.width() - insets.left - insets.right,
            metrics.bounds.height() - insets.top - insets.bottom
        )
    }

    companion object {
        private const val STORE_NAME = "levyra_floating_player"
        private const val KEY_X = "x"
        private const val KEY_Y = "y"
        private const val KEY_EXPANDED = "expanded"

        private fun placementStore(context: Context) = context.getSharedPreferences(STORE_NAME, Context.MODE_PRIVATE)

        @WorkerThread
        fun loadPlacement(context: Context) {
            placementStore(context).contains(KEY_X)
        }

        fun open(context: Context, state: FloatingPlayerUiState, actions: FloatingPlayerActions): FloatingPlayerWindow? {
            val window = FloatingPlayerWindow(overlayContext(context), state, actions)
            return try {
                window.show()
                window
            } catch (error: WindowManager.BadTokenException) {
                Timber.w(error, "Floating player window was refused")
                null
            } catch (error: SecurityException) {
                Timber.w(error, "Floating player window is not allowed")
                null
            }
        }

        private fun overlayContext(context: Context): Context {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return context
            val display = context.getSystemService(DisplayManager::class.java).getDisplay(Display.DEFAULT_DISPLAY)
                ?: return context
            return context.createDisplayContext(display)
                .createWindowContext(WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY, null)
        }
    }
}

@SuppressLint("ViewConstructor")
private class FloatingPlayerLayout(
    context: Context,
    private val onDrag: (Float, Float) -> Unit,
    private val onDragEnd: () -> Unit,
    private val onBoundsChanged: () -> Unit
) : FrameLayout(context) {
    val seekArea = Rect()
    private val touchSlop = ViewConfiguration.get(context).scaledTouchSlop
    private var downX = 0f
    private var downY = 0f
    private var lastX = 0f
    private var lastY = 0f
    private var draggable = false
    private var dragging = false

    override fun onInterceptTouchEvent(event: MotionEvent): Boolean = trackDrag(event)

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean {
        trackDrag(event)
        return true
    }

    override fun onSizeChanged(width: Int, height: Int, oldWidth: Int, oldHeight: Int) {
        super.onSizeChanged(width, height, oldWidth, oldHeight)
        post(onBoundsChanged)
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        post(onBoundsChanged)
    }

    private fun trackDrag(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downX = event.rawX
                downY = event.rawY
                draggable = !seekArea.contains(event.x.toInt(), event.y.toInt())
                dragging = false
            }
            MotionEvent.ACTION_MOVE -> {
                if (draggable && !dragging) {
                    dragging = hypot(event.rawX - downX, event.rawY - downY) > touchSlop
                }
                if (dragging) {
                    onDrag(event.rawX - lastX, event.rawY - lastY)
                }
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> if (dragging) {
                dragging = false
                onDragEnd()
            }
        }
        lastX = event.rawX
        lastY = event.rawY
        return dragging
    }
}
