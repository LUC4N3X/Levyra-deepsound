package com.luc4n3x.levyra.launcher

import android.app.Activity
import android.app.ActivityManager
import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.annotation.DrawableRes
import com.luc4n3x.levyra.R
import com.luc4n3x.levyra.domain.LevyraAppIcon
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

internal object LauncherIconSwitcher {

    private const val NAMESPACE = "com.luc4n3x.levyra"
    private val lock = Mutex()
    private val selectionState = MutableStateFlow<LevyraAppIcon?>(null)

    val selection: StateFlow<LevyraAppIcon?> = selectionState.asStateFlow()

    fun aliasClassName(icon: LevyraAppIcon): String =
        if (icon.isDefault) "$NAMESPACE.diagnostics.LevyraLauncherActivity" else "$NAMESPACE.launcher.LauncherIcon${icon.name}"

    @DrawableRes
    fun iconRes(icon: LevyraAppIcon): Int = when (icon) {
        LevyraAppIcon.Aurora -> R.mipmap.ic_launcher
        LevyraAppIcon.Midnight -> R.mipmap.ic_launcher_midnight
        LevyraAppIcon.Daylight -> R.mipmap.ic_launcher_daylight
        LevyraAppIcon.Onyx -> R.mipmap.ic_launcher_onyx
        LevyraAppIcon.Porcelain -> R.mipmap.ic_launcher_porcelain
        LevyraAppIcon.Graphite -> R.mipmap.ic_launcher_graphite
        LevyraAppIcon.Ocean -> R.mipmap.ic_launcher_ocean
        LevyraAppIcon.Forest -> R.mipmap.ic_launcher_forest
        LevyraAppIcon.Ember -> R.mipmap.ic_launcher_ember
        LevyraAppIcon.Rose -> R.mipmap.ic_launcher_rose
        LevyraAppIcon.Violet -> R.mipmap.ic_launcher_violet
        LevyraAppIcon.Gold -> R.mipmap.ic_launcher_gold
    }

    fun applyTaskIcon(activity: Activity, icon: LevyraAppIcon) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return
        val description = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ActivityManager.TaskDescription.Builder().setIcon(iconRes(icon)).build()
        } else {
            @Suppress("DEPRECATION")
            ActivityManager.TaskDescription(null, iconRes(icon))
        }
        activity.setTaskDescription(description)
    }

    suspend fun current(context: Context): LevyraAppIcon = withContext(Dispatchers.IO) {
        lock.withLock { selectedIcon(readStates(context)).also { selectionState.value = it } }
    }

    suspend fun select(context: Context, icon: LevyraAppIcon): LevyraAppIcon = withContext(Dispatchers.IO + NonCancellable) {
        lock.withLock {
            if (!isApplied(readStates(context), icon)) apply(context, icon)
            selectionState.value = icon
            icon
        }
    }

    suspend fun reconcile(context: Context): LevyraAppIcon = withContext(Dispatchers.IO + NonCancellable) {
        lock.withLock {
            val states = readStates(context)
            val selected = selectedIcon(states)
            if (!isApplied(states, selected)) apply(context, selected)
            selectionState.value = selected
            selected
        }
    }

    internal fun selectedIcon(states: Map<LevyraAppIcon, Int>): LevyraAppIcon =
        LevyraAppIcon.entries.firstOrNull { icon ->
            !icon.isDefault && states[icon] == PackageManager.COMPONENT_ENABLED_STATE_ENABLED
        } ?: LevyraAppIcon.Default

    internal fun isApplied(states: Map<LevyraAppIcon, Int>, target: LevyraAppIcon): Boolean =
        LevyraAppIcon.entries.all { icon -> isEffectivelyEnabled(icon, states[icon]) == (icon == target) }

    internal fun plan(target: LevyraAppIcon): List<Pair<LevyraAppIcon, Int>> =
        LevyraAppIcon.entries
            .map { icon ->
                icon to when {
                    icon == target && icon.isDefault -> PackageManager.COMPONENT_ENABLED_STATE_DEFAULT
                    icon == target -> PackageManager.COMPONENT_ENABLED_STATE_ENABLED
                    icon.isDefault -> PackageManager.COMPONENT_ENABLED_STATE_DISABLED
                    else -> PackageManager.COMPONENT_ENABLED_STATE_DEFAULT
                }
            }
            .sortedBy { (icon, _) -> if (icon == target) 0 else 1 }

    private fun isEffectivelyEnabled(icon: LevyraAppIcon, state: Int?): Boolean = when (state) {
        PackageManager.COMPONENT_ENABLED_STATE_ENABLED -> true
        PackageManager.COMPONENT_ENABLED_STATE_DEFAULT, null -> icon.isDefault
        else -> false
    }

    private fun component(context: Context, icon: LevyraAppIcon) = ComponentName(context.packageName, aliasClassName(icon))

    private fun readStates(context: Context): Map<LevyraAppIcon, Int> {
        val packageManager = context.packageManager
        return LevyraAppIcon.entries.associateWith { icon ->
            packageManager.getComponentEnabledSetting(component(context, icon))
        }
    }

    private fun apply(context: Context, target: LevyraAppIcon) {
        val packageManager = context.packageManager
        val steps = plan(target)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            packageManager.setComponentEnabledSettings(
                steps.map { (icon, state) ->
                    PackageManager.ComponentEnabledSetting(component(context, icon), state, PackageManager.DONT_KILL_APP)
                }
            )
        } else {
            steps.forEach { (icon, state) ->
                packageManager.setComponentEnabledSetting(component(context, icon), state, PackageManager.DONT_KILL_APP)
            }
        }
        check(isApplied(readStates(context), target)) { "Launcher icon ${target.id} was not applied" }
    }
}
