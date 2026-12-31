package com.luc4n3x.levyra.ui.support

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import com.luc4n3x.levyra.BuildConfig
import com.luc4n3x.levyra.data.LevyraPreferences
import com.luc4n3x.levyra.data.donation.DonationPrompt
import com.luc4n3x.levyra.data.donation.DonationUpdatePrompt
import com.luc4n3x.levyra.domain.LevyraLanguageCatalog
import com.luc4n3x.levyra.ui.i18n.LevyraStrings
import com.luc4n3x.levyra.ui.i18n.supportDonationCopy
import com.luc4n3x.levyra.ui.i18n.supportDonationUpdateBadge
import com.luc4n3x.levyra.ui.i18n.supportNewYearAnswers
import com.luc4n3x.levyra.ui.i18n.supportNewYearCopy
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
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
    val scope = rememberCoroutineScope()
    var decided by rememberSaveable { mutableStateOf(false) }
    var prompt by rememberSaveable { mutableStateOf(DonationPrompt.NONE) }
    var visible by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(enabled) {
        if (!enabled || decided) return@LaunchedEffect
        val chosen = withContext(Dispatchers.IO) { chooseDonationPrompt(context, preferences) }
        decided = true
        prompt = chosen
        onDecided(chosen != DonationPrompt.NONE)
        if (chosen != DonationPrompt.NEW_YEAR) {
            withContext(NonCancellable + Dispatchers.IO) { recordDonationPromptVersion(preferences) }
        }
    }

    LaunchedEffect(enabled, prompt) {
        if (!enabled || prompt == DonationPrompt.NONE || visible) return@LaunchedEffect
        delay(DONATION_UPDATE_PROMPT_DELAY_MS)
        visible = true
    }

    if (!visible || !enabled) return
    val newYear = prompt == DonationPrompt.NEW_YEAR
    val close = {
        prompt = DonationPrompt.NONE
        visible = false
        onClosed()
    }
    DonationUpdateSheet(newYear, languageCode) {
        close()
        if (newYear) {
            scope.launch(start = CoroutineStart.UNDISPATCHED) {
                withContext(NonCancellable) { saveNewYearAnswer(preferences) }
            }
        }
    }
}

@Composable
private fun DonationUpdateSheet(newYear: Boolean, languageCode: String, onDismiss: () -> Unit) {
    val copy = remember(languageCode, newYear) {
        if (newYear) supportNewYearCopy(languageCode) else supportDonationCopy(languageCode)
    }
    val badge = remember(languageCode) { supportDonationUpdateBadge(languageCode, BuildConfig.VERSION_NAME) }
    val later = remember(languageCode) { LevyraStrings.forCode(languageCode).later }
    val answers = remember(languageCode, newYear) { if (newYear) supportNewYearAnswers(languageCode) else null }
    val goal = rememberDonationGoal()
    val layoutDirection = if (LevyraLanguageCatalog.isRtl(languageCode)) LayoutDirection.Rtl else LayoutDirection.Ltr
    CompositionLocalProvider(LocalLayoutDirection provides layoutDirection) {
        SupportDonationSheet(
            copy = copy,
            languageCode = languageCode,
            goal = goal,
            badge = badge,
            laterLabel = later.takeUnless { newYear },
            newYearAnswers = answers,
            onDismiss = onDismiss
        )
    }
}

private fun chooseDonationPrompt(context: Context, preferences: LevyraPreferences): DonationPrompt {
    return try {
        if (preferences.isOnboarded()) {
            DonationUpdatePrompt.choose(
                seenVersion = preferences.donationPromptVersion(),
                currentVersion = BuildConfig.VERSION_NAME,
                existingUser = appWasUpdated(context),
                newYearSeen = preferences.newYearDonationSeen()
            )
        } else {
            DonationPrompt.NONE
        }
    } catch (error: CancellationException) {
        throw error
    } catch (error: Exception) {
        Timber.w(error, "Unable to read donation prompt state")
        DonationPrompt.NONE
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

private suspend fun saveNewYearAnswer(preferences: LevyraPreferences) {
    try {
        preferences.finishNewYearDonation(BuildConfig.VERSION_NAME)
    } catch (error: CancellationException) {
        throw error
    } catch (error: Exception) {
        Timber.w(error, "Unable to save New Year donation answer")
    }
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
