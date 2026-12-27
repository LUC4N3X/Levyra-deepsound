package com.luc4n3x.levyra.ui.settings

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PictureInPictureAlt
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.net.toUri
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.luc4n3x.levyra.data.LevyraPreferences
import com.luc4n3x.levyra.ui.SettingsToggle
import com.luc4n3x.levyra.ui.i18n.FloatingPlayerCopy
import com.luc4n3x.levyra.ui.i18n.LocalLevyraStrings
import com.luc4n3x.levyra.ui.i18n.floatingPlayerCopy
import com.luc4n3x.levyra.ui.tv.LocalLevyraTvMode
import timber.log.Timber

@Composable
internal fun FloatingPlayerSettingsPanel() {
    if (LocalLevyraTvMode.current) return
    val context = LocalContext.current
    val strings = LocalLevyraStrings.current
    val copy = remember(strings.code) { floatingPlayerCopy(strings.code) }
    val preferences = remember(context) { LevyraPreferences(context) }
    var enabled by remember { mutableStateOf(preferences.floatingPlayerEnabled()) }
    var allowed by remember { mutableStateOf(Settings.canDrawOverlays(context)) }
    LifecycleResumeEffect(context) {
        allowed = Settings.canDrawOverlays(context)
        onPauseOrDispose { }
    }
    SettingsToggle(
        icon = Icons.Rounded.PictureInPictureAlt,
        title = copy.title,
        subtitle = floatingPlayerSubtitle(copy, waitingForPermission = enabled && !allowed, sdk = Build.VERSION.SDK_INT),
        checked = enabled && allowed,
        onCheckedChange = { checked ->
            preferences.setFloatingPlayerEnabled(checked)
            enabled = checked
            if (checked && !allowed) openOverlayPermission(context)
        }
    )
}

internal fun floatingPlayerSubtitle(copy: FloatingPlayerCopy, waitingForPermission: Boolean, sdk: Int): String = when {
    !waitingForPermission -> copy.subtitle
    sdk >= Build.VERSION_CODES.VANILLA_ICE_CREAM -> "${copy.permissionNeeded}\n${copy.restrictedHint}"
    else -> copy.permissionNeeded
}

private fun openOverlayPermission(context: Context) {
    try {
        context.startActivity(
            Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, "package:${context.packageName}".toUri())
        )
    } catch (error: ActivityNotFoundException) {
        Timber.w(error, "Overlay permission screen is missing")
    }
}
