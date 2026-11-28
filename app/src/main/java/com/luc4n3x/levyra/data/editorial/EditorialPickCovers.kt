package com.luc4n3x.levyra.data.editorial

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import coil3.SingletonImageLoader
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.request.allowHardware
import coil3.size.Size
import coil3.toBitmap
import java.io.File
import java.security.MessageDigest
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import timber.log.Timber

internal object EditorialPickCovers {
    private val cleanup = Mutex()

    suspend fun cover(context: Context, coverUrl: String, fallbackUrl: String): String {
        if (!coverUrl.startsWith("https://")) return fallbackUrl
        val appContext = context.applicationContext
        val directory = File(appContext.cacheDir, DIRECTORY)
        val file = File(directory, digest("$VERSION|$coverUrl") + ".jpg")
        if (withContext(Dispatchers.IO) { file.isFile && file.length() > 0L }) return Uri.fromFile(file).toString()
        return cleanup.withLock { clean(appContext, coverUrl, fallbackUrl, directory, file) }
    }

    private suspend fun clean(appContext: Context, coverUrl: String, fallbackUrl: String, directory: File, file: File): String {
        if (withContext(Dispatchers.IO) { file.isFile && file.length() > 0L }) return Uri.fromFile(file).toString()
        val source = load(appContext, coverUrl) ?: return fallbackUrl
        val cleaned = withContext(Dispatchers.Default) {
            val pixels = IntArray(source.width * source.height)
            source.getPixels(pixels, 0, source.width, 0, 0, source.width, source.height)
            EditorialCoverCleanup.removeBadge(pixels, source.width, source.height)
            Bitmap.createBitmap(pixels, source.width, source.height, Bitmap.Config.ARGB_8888)
        }
        val written = withContext(Dispatchers.IO) {
            runCatching {
                directory.mkdirs()
                prune(directory)
                val temporary = File(directory, file.name + ".tmp")
                temporary.outputStream().use { cleaned.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, it) }
                if (!temporary.renameTo(file)) {
                    file.delete()
                    temporary.renameTo(file)
                }
                file.isFile
            }.onFailure { error -> Timber.w(error, "Editorial pick cover write failed") }.getOrDefault(false)
        }
        cleaned.recycle()
        return if (written) Uri.fromFile(file).toString() else fallbackUrl
    }

    private suspend fun load(context: Context, url: String): Bitmap? {
        val request = ImageRequest.Builder(context).data(url).size(Size(SIZE_PX, SIZE_PX)).allowHardware(false).build()
        return try {
            (SingletonImageLoader.get(context).execute(request) as? SuccessResult)?.image?.toBitmap()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            Timber.w(error, "Editorial pick cover unavailable")
            null
        }
    }

    private fun prune(directory: File) {
        val cutoff = System.currentTimeMillis() - MAX_COVER_AGE_MS
        directory.listFiles()?.filter { it.isFile && it.lastModified() < cutoff }?.forEach { it.delete() }
    }

    private fun digest(value: String): String =
        MessageDigest.getInstance("SHA-256").digest(value.toByteArray()).take(12).joinToString("") { "%02x".format(it) }

    private const val DIRECTORY = "editorial-pick-covers"
    private const val VERSION = 5
    private const val SIZE_PX = 1000
    private const val JPEG_QUALITY = 90
    private const val MAX_COVER_AGE_MS = 7L * 24L * 60L * 60L * 1000L
}
