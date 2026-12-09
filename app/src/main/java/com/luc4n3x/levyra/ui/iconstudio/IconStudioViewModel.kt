package com.luc4n3x.levyra.ui.iconstudio

import android.app.Application
import androidx.compose.runtime.Immutable
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.luc4n3x.levyra.domain.LevyraAppIcon
import com.luc4n3x.levyra.launcher.LauncherIconSwitcher
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import timber.log.Timber

internal enum class IconStudioOutcome { Applied, Failed }

@Immutable
internal data class IconStudioUiState(
    val current: LevyraAppIcon? = null,
    val preview: LevyraAppIcon? = null,
    val applying: Boolean = false,
    val outcome: IconStudioOutcome? = null
) {
    val canApply: Boolean get() = !applying && current != null && preview != null && preview != current
}

internal class IconStudioViewModel(application: Application) : AndroidViewModel(application) {

    private val state = MutableStateFlow(IconStudioUiState())
    val uiState: StateFlow<IconStudioUiState> = state.asStateFlow()

    init {
        viewModelScope.launch {
            val current = loadCurrent()
            state.update { it.copy(current = current, preview = it.preview ?: current) }
        }
    }

    fun preview(icon: LevyraAppIcon) {
        state.update { it.copy(preview = icon, outcome = null) }
    }

    fun apply() {
        val snapshot = state.value
        val target = snapshot.preview ?: return
        if (!snapshot.canApply) return
        state.update { it.copy(applying = true, outcome = null) }
        viewModelScope.launch {
            val applied = try {
                LauncherIconSwitcher.select(getApplication(), target)
                true
            } catch (error: CancellationException) {
                throw error
            } catch (error: RuntimeException) {
                Timber.w(error, "Launcher icon change to %s failed", target.id)
                false
            }
            val current = if (applied) target else loadCurrent()
            state.update {
                it.copy(
                    current = current,
                    applying = false,
                    outcome = if (applied) IconStudioOutcome.Applied else IconStudioOutcome.Failed
                )
            }
        }
    }

    private suspend fun loadCurrent(): LevyraAppIcon = try {
        LauncherIconSwitcher.reconcile(getApplication())
    } catch (error: CancellationException) {
        throw error
    } catch (error: RuntimeException) {
        Timber.w(error, "Launcher icon state unavailable")
        LevyraAppIcon.Default
    }
}
