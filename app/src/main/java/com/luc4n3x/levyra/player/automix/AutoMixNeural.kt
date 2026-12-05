package com.luc4n3x.levyra.player.automix

import android.content.Context
import com.luc4n3x.levyra.automix.analysis.BeatActivationModel
import com.luc4n3x.levyra.automix.model.BeatModelDescriptor
import com.luc4n3x.levyra.automix.model.BeatModelStore
import com.luc4n3x.levyra.automix.model.ModelIntegrityException
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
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

    @Volatile
    private var downloading = false

    fun refresh(context: Context) {
        if (!downloading) publishDiskState(context)
    }

    private fun publishDiskState(context: Context) {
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
        mutableState.value = AutoMixModelState.Downloading(target.partialBytes(), descriptor.sizeBytes)
        downloading = true
        try {
            downloadWithRetry(context, target)
        } finally {
            downloading = false
        }
    }

    private suspend fun downloadWithRetry(context: Context, target: BeatModelStore) {
        val coroutine = currentCoroutineContext()
        var attempt = 0
        while (true) {
            val resumed = target.partialBytes() > 0L
            try {
                transfer(target) { !coroutine.isActive }
                publishDiskState(context)
                return
            } catch (cancelled: CancellationException) {
                publishDiskState(context)
                throw cancelled
            } catch (error: Exception) {
                if (!coroutine.isActive) {
                    publishDiskState(context)
                    return
                }
                attempt++
                val retryable = error is IOException && (error !is ModelIntegrityException || resumed)
                if (!retryable || attempt >= MAX_ATTEMPTS) {
                    Timber.w(error, "AutoMix model download failed")
                    mutableState.value = AutoMixModelState.Failed(error.message ?: error.javaClass.simpleName)
                    return
                }
                Timber.d(error, "AutoMix model download interrupted, retry %d", attempt)
                try {
                    delay(RETRY_BASE_DELAY_MS shl attempt - 1)
                } catch (cancelled: CancellationException) {
                    publishDiskState(context)
                    throw cancelled
                }
            }
        }
    }

    private fun transfer(target: BeatModelStore, isCancelled: () -> Boolean) {
        val offset = target.partialBytes()
        val connection = (URL(descriptor.url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 15_000
            readTimeout = 30_000
            instanceFollowRedirects = true
            setRequestProperty("Accept", "application/octet-stream")
            if (offset > 0L) setRequestProperty("Range", "bytes=$offset-")
        }
        try {
            val code = connection.responseCode
            if (code == HTTP_RANGE_NOT_SATISFIABLE) {
                target.discardPartial()
                throw IOException("HTTP $code")
            }
            val resumeFrom = when {
                code == HttpURLConnection.HTTP_PARTIAL && rangeStart(connection) == offset -> offset
                code in 200..299 && code != HttpURLConnection.HTTP_PARTIAL -> 0L
                else -> throw IOException("HTTP $code")
            }
            mutableState.value = AutoMixModelState.Downloading(resumeFrom, descriptor.sizeBytes)
            connection.inputStream.use { input ->
                target.install(
                    input,
                    resumeFrom = resumeFrom,
                    onProgress = { mutableState.value = AutoMixModelState.Downloading(it, descriptor.sizeBytes) },
                    isCancelled = isCancelled
                )
            }
        } finally {
            connection.disconnect()
        }
    }

    private fun rangeStart(connection: HttpURLConnection): Long? =
        connection.getHeaderField("Content-Range")
            ?.substringAfter("bytes ", "")
            ?.substringBefore('-')
            ?.trim()
            ?.toLongOrNull()

    fun delete(context: Context) {
        synchronized(lock) {
            loaded?.let(AutoMixNativeRuntime::close)
            loaded = null
            loadedPath = null
        }
        store(context).delete()
        refresh(context)
    }

    private const val MAX_ATTEMPTS = 4
    private const val HTTP_RANGE_NOT_SATISFIABLE = 416
    private const val RETRY_BASE_DELAY_MS = 2_000L
}
