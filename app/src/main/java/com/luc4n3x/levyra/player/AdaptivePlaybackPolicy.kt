package com.luc4n3x.levyra.player

import android.app.ActivityManager
import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.BatteryManager
import android.os.Build
import android.os.PowerManager
import com.luc4n3x.levyra.domain.PlaybackBufferMode
import com.luc4n3x.levyra.domain.PlaybackBufferSettings
import com.luc4n3x.levyra.isMemoryConstrainedDevice
import java.util.Locale
import kotlin.math.roundToInt

class AdaptivePlaybackPolicy(context: Context) {
    private val appContext = context.applicationContext
    private val activityManager = appContext.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
    private val connectivityManager = appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
    private val batteryManager = appContext.getSystemService(Context.BATTERY_SERVICE) as BatteryManager
    private val powerManager = appContext.getSystemService(Context.POWER_SERVICE) as PowerManager

    fun current(videoMode: Boolean): PlaybackPrefetchPlan {
        val memoryInfo = ActivityManager.MemoryInfo().also(activityManager::getMemoryInfo)
        val lowRam = appContext.isMemoryConstrainedDevice() || memoryInfo.lowMemory
        val manufacturer = "${Build.MANUFACTURER} ${Build.BRAND}".lowercase(Locale.ROOT)
        val aggressiveOem = isAggressiveOem(manufacturer)
        val battery = batteryManager.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY).takeIf { it in 0..100 } ?: 100
        val charging = batteryManager.isCharging
        val powerSave = powerManager.isPowerSaveMode
        val network = connectivityManager.activeNetwork
        val capabilities = network?.let(connectivityManager::getNetworkCapabilities)
        val unmetered = capabilities?.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED) == true
        val fastTransport = capabilities?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true || capabilities?.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) == true
        val constrained = lowRam || powerSave || (!charging && battery <= 20)
        val resolveCount = when {
            constrained -> 1
            videoMode -> if (unmetered) 2 else 1
            !unmetered -> 2
            else -> 3
        }
        val primeCount = queuePrefetchPrimeDepth(
            resolveCount = resolveCount,
            videoMode = videoMode,
            lowRam = lowRam,
            powerConstrained = constrained,
            unmetered = unmetered
        )
        return PlaybackPrefetchPlan(
            resolveCount = resolveCount,
            primeCount = primeCount,
            concurrency = if (!constrained && (charging || !aggressiveOem) && unmetered && fastTransport) 2 else 1,
            primeBytes = primeBytes(videoMode, constrained, unmetered, fastAndCharging = fastTransport && charging),
            staggerMs = if (constrained) 120L else if (unmetered) 30L else 70L,
            lowRam = lowRam,
            powerConstrained = constrained,
            manufacturer = manufacturer
        )
    }

    private fun primeBytes(videoMode: Boolean, constrained: Boolean, unmetered: Boolean, fastAndCharging: Boolean): Long = when {
        videoMode && constrained -> 192L * 1024L
        videoMode -> 384L * 1024L
        constrained -> 160L * 1024L
        fastAndCharging -> 640L * 1024L
        unmetered -> 448L * 1024L
        else -> 256L * 1024L
    }

    fun serviceBuffers(): PlaybackBufferProfile {
        val memoryInfo = ActivityManager.MemoryInfo().also(activityManager::getMemoryInfo)
        val lowRam = appContext.isMemoryConstrainedDevice() || memoryInfo.lowMemory
        val manufacturer = "${Build.MANUFACTURER} ${Build.BRAND}".lowercase(Locale.ROOT)
        val aggressiveOem = isAggressiveOem(manufacturer)
        return when {
            lowRam -> PlaybackBufferProfile(6_000, 12_000, 100, 250, 0)
            aggressiveOem -> PlaybackBufferProfile(10_000, 20_000, 100, 300, 2_000)
            else -> PlaybackBufferProfile(12_000, 24_000, 100, 300, 4_000)
        }
    }

    private fun isAggressiveOem(value: String): Boolean {
        return listOf("xiaomi", "redmi", "poco", "honor", "huawei", "samsung").any(value::contains)
    }
}

data class PlaybackPrefetchPlan(
    val resolveCount: Int,
    val primeCount: Int,
    val concurrency: Int,
    val primeBytes: Long,
    val staggerMs: Long,
    val lowRam: Boolean,
    val powerConstrained: Boolean,
    val manufacturer: String
)

data class PlaybackBufferProfile(
    val minBufferMs: Int,
    val maxBufferMs: Int,
    val playbackBufferMs: Int,
    val rebufferMs: Int,
    val backBufferMs: Int
)

internal fun playbackBufferProfile(
    automatic: PlaybackBufferProfile,
    settings: PlaybackBufferSettings
): PlaybackBufferProfile {
    val normalized = settings.normalized()
    if (normalized.mode == PlaybackBufferMode.AUTOMATIC) return automatic
    return PlaybackBufferProfile(
        minBufferMs = normalized.minBufferSeconds.secondsToMs(),
        maxBufferMs = normalized.maxBufferSeconds.secondsToMs(),
        playbackBufferMs = normalized.playbackBufferSeconds.secondsToMs(),
        rebufferMs = normalized.rebufferSeconds.secondsToMs(),
        backBufferMs = automatic.backBufferMs
    )
}

internal fun stabilityBufferProfile(profile: PlaybackBufferProfile, customProfile: Boolean): PlaybackBufferProfile =
    if (customProfile) profile else AdaptiveStabilityLoadControl.stableProfileOf(profile)

internal fun transitionPlaybackBufferMs(playbackBufferMs: Int): Int =
    playbackBufferMs.coerceAtMost(2_000)

private fun Float.secondsToMs(): Int = (this * 1_000f).roundToInt()
