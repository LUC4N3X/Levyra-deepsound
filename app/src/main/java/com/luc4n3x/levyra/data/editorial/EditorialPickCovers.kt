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
import com.luc4n3x.levyra.data.LevyraArtworkCache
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
    private var pixelBuffer = IntArray(0)

    suspend fun existing(context: Context, playlistId: String, coverUrl: String): String? {
        if (!coverUrl.startsWith("https://")) return null
        val directory = File(context.applicationContext.filesDir, DIRECTORY)
        val name = digest("playlist|$playlistId")
        val file = File(directory, "$name.jpg")
        val marker = File(directory, "$name.source")
        val source = digest("$VERSION|$coverUrl")
        return if (withContext(Dispatchers.IO) { current(file, marker, source) }) versioned(file, source) else null
    }

    suspend fun cover(context: Context, playlistId: String, coverUrl: String, fallbackUrl: String): String {
        if (!coverUrl.startsWith("https://")) return fallbackUrl
        existing(context, playlistId, coverUrl)?.let { return it }
        val appContext = context.applicationContext
        if (!LevyraArtworkCache.memoryDeviceProfile(appContext).bitmapTransformationsAllowed) return fallbackUrl
        val directory = File(appContext.filesDir, DIRECTORY)
        val name = digest("playlist|$playlistId")
        val file = File(directory, "$name.jpg")
        val marker = File(directory, "$name.source")
        val source = digest("$VERSION|$coverUrl")
        return cleanup.withLock { clean(appContext, coverUrl, fallbackUrl, directory, file, marker, source) }
    }

    private fun current(file: File, marker: File, source: String): Boolean =
        file.isFile && file.length() > 0L && marker.isFile && runCatching { marker.readText() }.getOrNull() == source

    private suspend fun clean(
        appContext: Context,
        coverUrl: String,
        fallbackUrl: String,
        directory: File,
        file: File,
        marker: File,
        sourceKey: String
    ): String {
        if (withContext(Dispatchers.IO) { current(file, marker, sourceKey) }) return versioned(file, sourceKey)
        val source = load(appContext, coverUrl) ?: return fallbackUrl
        val cleaned = withContext(Dispatchers.Default) {
            val size = source.width * source.height
            if (pixelBuffer.size < size) pixelBuffer = IntArray(size)
            val pixels = pixelBuffer
            source.getPixels(pixels, 0, source.width, 0, 0, source.width, source.height)
            EditorialCoverCleanup.removeBadge(pixels, source.width, source.height)
            Bitmap.createBitmap(pixels, source.width, source.height, Bitmap.Config.ARGB_8888)
        }
        val written = withContext(Dispatchers.IO) {
            runCatching {
                directory.mkdirs()
                val temporary = File(directory, file.name + ".tmp")
                temporary.outputStream().use { cleaned.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, it) }
                if (!temporary.renameTo(file)) {
                    file.delete()
                    temporary.renameTo(file)
                }
                marker.writeText(sourceKey)
                file.isFile
            }.onFailure { error -> Timber.w(error, "Editorial pick cover write failed") }.getOrDefault(false)
        }
        cleaned.recycle()
        return if (written) versioned(file, sourceKey) else fallbackUrl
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

    private fun versioned(file: File, source: String): String =
        Uri.fromFile(file).buildUpon().appendQueryParameter("v", source).build().toString()

    private fun digest(value: String): String =
        MessageDigest.getInstance("SHA-256").digest(value.toByteArray()).take(12).joinToString("") { "%02x".format(it) }

    private const val DIRECTORY = "editorial-pick-covers"
    private const val VERSION = 6
    private const val SIZE_PX = 640
    private const val JPEG_QUALITY = 90
}
