package com.luc4n3x.levyra.player.automix

import android.content.Context
import com.luc4n3x.levyra.automix.analysis.BeatActivationModel
import com.luc4n3x.levyra.automix.model.BeatModelDescriptor
import com.luc4n3x.levyra.automix.model.BeatModelStore
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import timber.log.Timber

sealed interface AutoMixModelState {
    data object Unsupported : AutoMixModelState
    data object NotInstalled : AutoMixModelState
    data class Downloading(val downloadedBytes: Long, val totalBytes: Long) : AutoMixModelState
    data class Installed(val sizeBytes: Long) : AutoMixModelState
    data class Failed(val message: String) : AutoMixModelState
}

object AutoMixNeural {
    val descriptor = BeatModelDescriptor(
        id = "beat-this-final0-q8",
        version = 1,
        url = "https://github.com/LUC4N3X/Levyra-deepsound/releases/download/automix-model-v1/beat-this-final0-q8-v1.ort",
        sizeBytes = AutoMixModelArtifact.SIZE_BYTES,
        sha256 = AutoMixModelArtifact.SHA256
    )

    private val mutableState = MutableStateFlow<AutoMixModelState>(AutoMixModelState.NotInstalled)
    val state: StateFlow<AutoMixModelState> = mutableState.asStateFlow()

    private val lock = Any()
    private var loaded: BeatActivationModel? = null
    private var loadedPath: String? = null
    private var store: BeatModelStore? = null

    private fun store(context: Context): BeatModelStore = synchronized(lock) {
        store ?: BeatModelStore(File(context.applicationContext.filesDir, "automix/models"), descriptor).also { store = it }
    }

    fun refresh(context: Context) {
        mutableState.value = when {
            !AutoMixNativeRuntime.available -> AutoMixModelState.Unsupported
            else -> store(context).installedFile()?.let { AutoMixModelState.Installed(it.length()) } ?: AutoMixModelState.NotInstalled
        }
        AutoMixMonitor.update { it.copy(modelReady = mutableState.value is AutoMixModelState.Installed) }
    }

    fun model(context: Context): BeatActivationModel? {
        if (!AutoMixNativeRuntime.available) return null
        val file = store(context).installedFile() ?: return null
        synchronized(lock) {
            if (loadedPath == file.path) return loaded
            loaded?.let(AutoMixNativeRuntime::close)
            loaded = runCatching { AutoMixNativeRuntime.open(file.path) }
                .onFailure { Timber.w(it, "AutoMix neural model failed to load") }
                .getOrNull()
            loadedPath = file.path.takeIf { loaded != null }
            return loaded
        }
    }

    suspend fun download(context: Context) = withContext(Dispatchers.IO) {
        if (!AutoMixNativeRuntime.available) {
            mutableState.value = AutoMixModelState.Unsupported
            return@withContext
        }
        val target = store(context)
        mutableState.value = AutoMixModelState.Downloading(0L, descriptor.sizeBytes)
        val coroutine = currentCoroutineContext()
        try {
            val connection = (URL(descriptor.url).openConnection() as HttpURLConnection).apply {
                connectTimeout = 15_000
                readTimeout = 30_000
                instanceFollowRedirects = true
                setRequestProperty("Accept", "application/octet-stream")
            }
            try {
                if (connection.responseCode !in 200..299) throw IOException("HTTP ${connection.responseCode}")
                connection.inputStream.use { input ->
                    target.install(
                        input,
                        onProgress = { mutableState.value = AutoMixModelState.Downloading(it, descriptor.sizeBytes) },
                        isCancelled = { !coroutine.isActive }
                    )
                }
            } finally {
                connection.disconnect()
            }
            refresh(context)
        } catch (cancelled: CancellationException) {
            refresh(context)
            throw cancelled
        } catch (error: Exception) {
            if (!coroutine.isActive) {
                refresh(context)
                return@withContext
            }
            Timber.w(error, "AutoMix model download failed")
            mutableState.value = AutoMixModelState.Failed(error.message ?: error.javaClass.simpleName)
        }
    }

    fun delete(context: Context) {
        synchronized(lock) {
            loaded?.let(AutoMixNativeRuntime::close)
            loaded = null
            loadedPath = null
        }
        store(context).delete()
        refresh(context)
    }
}
