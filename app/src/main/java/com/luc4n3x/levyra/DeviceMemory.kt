package com.luc4n3x.levyra

import android.app.ActivityManager
import android.app.UiModeManager
import android.content.Context
import android.content.pm.PackageManager
import android.content.res.Configuration

internal const val CONSTRAINED_TV_MAX_RAM_BYTES = 2_560L * 1024L * 1024L

@Volatile
private var memoryConstrainedDevice: Boolean? = null

internal fun isMemoryConstrained(lowRamDevice: Boolean, television: Boolean, totalMemoryBytes: Long): Boolean =
    lowRamDevice || (television && totalMemoryBytes in 1..CONSTRAINED_TV_MAX_RAM_BYTES)

internal fun Context.isTelevision(): Boolean {
    val uiMode = getSystemService(UiModeManager::class.java)?.currentModeType
    return uiMode == Configuration.UI_MODE_TYPE_TELEVISION ||
        packageManager.hasSystemFeature(PackageManager.FEATURE_LEANBACK)
}

internal fun Context.isMemoryConstrainedDevice(): Boolean = memoryConstrainedDevice ?: run {
    val appContext = applicationContext
    val manager = appContext.getSystemService(ActivityManager::class.java)
    val totalMemoryBytes = manager?.let { ActivityManager.MemoryInfo().also(it::getMemoryInfo).totalMem } ?: 0L
    isMemoryConstrained(
        lowRamDevice = manager?.isLowRamDevice == true,
        television = appContext.isTelevision(),
        totalMemoryBytes = totalMemoryBytes
    ).also { memoryConstrainedDevice = it }
}
