package com.luc4n3x.levyra.ui.iconstudio

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.core.view.WindowCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.luc4n3x.levyra.data.LevyraPreferences
import com.luc4n3x.levyra.launcher.LauncherIconSwitcher
import com.luc4n3x.levyra.ui.components.LevyraStudioTheme
import com.luc4n3x.levyra.ui.i18n.LevyraStrings
import com.luc4n3x.levyra.ui.i18n.LocalLevyraStrings
import com.luc4n3x.levyra.ui.i18n.iconStudioCopy
import com.luc4n3x.levyra.ui.splash.FluidPulseLaunch
import com.luc4n3x.levyra.ui.theme.LevyraTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class IconStudioActivity : ComponentActivity() {

    private val viewModel: IconStudioViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.enableEdgeToEdge(window)
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                LauncherIconSwitcher.selection.filterNotNull().collect { icon ->
                    FluidPulseLaunch.syncSystemSplashIcon(this@IconStudioActivity, icon)
                }
            }
        }
        setContent {
            val strings by produceState<LevyraStrings?>(initialValue = null) {
                value = withContext(Dispatchers.IO) {
                    LevyraStrings.forCode(LevyraPreferences(applicationContext).languageCode())
                }
            }
            val resolved = strings ?: return@setContent
            LevyraTheme {
                LevyraStudioTheme {
                    CompositionLocalProvider(LocalLevyraStrings provides resolved) {
                        IconStudioScreen(
                            copy = resolved.iconStudioCopy,
                            viewModel = viewModel,
                            onExit = ::finish
                        )
                    }
                }
            }
        }
    }

    companion object {
        fun intent(context: Context): Intent =
            Intent(context, IconStudioActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
}
