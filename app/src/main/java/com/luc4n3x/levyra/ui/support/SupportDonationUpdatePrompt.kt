package com.luc4n3x.levyra.ui.support

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.luc4n3x.levyra.BuildConfig
import com.luc4n3x.levyra.data.LevyraPreferences
import com.luc4n3x.levyra.data.donation.DonationUpdatePrompt
import com.luc4n3x.levyra.ui.i18n.LevyraStrings
import com.luc4n3x.levyra.ui.i18n.supportDonationCopy
import com.luc4n3x.levyra.ui.i18n.supportDonationUpdateBadge
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import timber.log.Timber

private const val DONATION_UPDATE_PROMPT_DELAY_MS = 1_200L

@Composable
internal fun SupportDonationUpdateGate(
    enabled: Boolean,
    languageCode: String,
    onDecided: (Boolean) -> Unit,
    onClosed: () -> Unit
) {
    val context = LocalContext.current.applicationContext
    val preferences = remember(context) { LevyraPreferences(context) }
    var decided by rememberSaveable { mutableStateOf(false) }
    var due by rememberSaveable { mutableStateOf(false) }
    var visible by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(enabled) {
        if (!enabled || decided) return@LaunchedEffect
        val show = withContext(Dispatchers.IO) { decideDonationUpdatePrompt(context, preferences) }
        decided = true
        due = show
        onDecided(show)
        withContext(NonCancellable + Dispatchers.IO) { recordDonationPromptVersion(preferences) }
    }

    LaunchedEffect(enabled, due) {
        if (!enabled || !due || visible) return@LaunchedEffect
        delay(DONATION_UPDATE_PROMPT_DELAY_MS)
        visible = true
    }

    if (!visible || !enabled) return
    val copy = remember(languageCode) { supportDonationCopy(languageCode) }
    val badge = remember(languageCode) { supportDonationUpdateBadge(languageCode, BuildConfig.VERSION_NAME) }
    val later = remember(languageCode) { LevyraStrings.forCode(languageCode).later }
    val goal = rememberDonationGoal()
    SupportDonationSheet(
        copy = copy,
        languageCode = languageCode,
        goal = goal,
        badge = badge,
        laterLabel = later,
        onDismiss = {
            due = false
            visible = false
            onClosed()
        }
    )
}

private fun decideDonationUpdatePrompt(context: Context, preferences: LevyraPreferences): Boolean {
    return try {
        preferences.isOnboarded() && DonationUpdatePrompt.shouldShow(
            seenVersion = preferences.donationPromptVersion(),
            currentVersion = BuildConfig.VERSION_NAME,
            existingUser = appWasUpdated(context)
        )
    } catch (error: CancellationException) {
        throw error
    } catch (error: Exception) {
        Timber.w(error, "Unable to read donation prompt state")
        false
    }
}

@Suppress("DEPRECATION")
private fun appWasUpdated(context: Context): Boolean {
    val packageManager = context.packageManager
    val info = if (Build.VERSION.SDK_INT >= 33) {
        packageManager.getPackageInfo(context.packageName, PackageManager.PackageInfoFlags.of(0L))
    } else {
        packageManager.getPackageInfo(context.packageName, 0)
    }
    return info.lastUpdateTime > info.firstInstallTime
}

private fun recordDonationPromptVersion(preferences: LevyraPreferences) {
    try {
        preferences.setDonationPromptVersion(BuildConfig.VERSION_NAME)
    } catch (error: CancellationException) {
        throw error
    } catch (error: Exception) {
        Timber.w(error, "Unable to save donation prompt version")
    }
}
