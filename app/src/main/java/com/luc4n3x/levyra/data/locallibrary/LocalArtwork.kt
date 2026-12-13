package com.luc4n3x.levyra.data.locallibrary

import android.content.ContentUris
import android.content.Context
import android.media.MediaMetadataRetriever
import android.os.Build
import android.provider.MediaStore
import android.util.Size
import coil3.ImageLoader
import coil3.asImage
import coil3.decode.DataSource
import coil3.decode.ImageSource
import coil3.fetch.FetchResult
import coil3.fetch.Fetcher
import coil3.fetch.ImageFetchResult
import coil3.fetch.SourceFetchResult
import coil3.request.Options
import coil3.size.Dimension
import coil3.size.pxOrElse
import com.luc4n3x.levyra.player.offline.isOfflineAudioStoreUri
import java.io.FileNotFoundException
import java.io.IOException
import java.net.URLDecoder
import java.net.URLEncoder
import okio.Buffer
import okio.buffer
import okio.source

private const val LOCAL_ARTWORK_SCHEME = "levyra-local-art"
private const val LOCAL_ARTWORK_PREFIX = "$LOCAL_ARTWORK_SCHEME://art?"
private const val DEFAULT_LOCAL_ARTWORK_PX = 512
private const val MIN_LOCAL_ARTWORK_PX = 96
private const val MAX_LOCAL_ARTWORK_PX = 1024
private val MEDIA_STORE_URI_PREFIX = "content://" + MediaStore.AUTHORITY + "/"
private const val EXTERNAL_DOCUMENT_URI_PREFIX = "content://com.android.externalstorage.documents/"
private val LEGACY_ALBUM_ART_URI by lazy(LazyThreadSafetyMode.NONE) {
    android.net.Uri.parse("content://media/external/audio/albumart")
}

fun localArtworkModel(contentUri: String, albumId: Long, revision: Long = 0L, fallbackUrl: String = ""): String = buildString {
    append(LOCAL_ARTWORK_PREFIX).append("a=").append(albumId.coerceAtLeast(0L))
    if (revision > 0L) append("&v=").append(revision)
    if (isSecureArtworkUrl(fallbackUrl)) append("&f=").append(URLEncoder.encode(fallbackUrl, Charsets.UTF_8.name()))
    append("&u=").append(contentUri)
}

private fun isSecureArtworkUrl(value: String): Boolean = value.startsWith("https://", ignoreCase = true)

fun isLocalArtworkModel(value: String): Boolean = value.startsWith(LOCAL_ARTWORK_PREFIX)

fun downloadArtworkModel(downloadUri: String): String {
    val uri = downloadUri.trim()
    return if (isReadableArtworkSource(uri)) localArtworkModel(uri, 0L) else ""
}

fun downloadArtworkModel(downloadUri: String, fallbackArtworkUrl: String): String {
    val uri = downloadUri.trim()
    return when {
        isReadableArtworkSource(uri) -> localArtworkModel(uri, 0L, fallbackUrl = fallbackArtworkUrl)
        isSecureArtworkUrl(fallbackArtworkUrl) -> fallbackArtworkUrl
        else -> ""
    }
}

private fun isMediaStoreUri(uri: String): Boolean = uri.startsWith(MEDIA_STORE_URI_PREFIX, ignoreCase = true)

private fun isReadableArtworkSource(uri: String): Boolean {
    if (uri.contains("..")) return false
    return isMediaStoreUri(uri) ||
        uri.startsWith(EXTERNAL_DOCUMENT_URI_PREFIX, ignoreCase = true) ||
        isOfflineAudioStoreUri(uri)
}

internal data class LocalArtworkReference(
    val contentUri: String,
    val albumId: Long,
    val revision: Long = 0L,
    val fallbackUrl: String = ""
)

internal fun parseLocalArtworkModel(value: String): LocalArtworkReference? {
    if (!isLocalArtworkModel(value)) return null
    val parameters = value.removePrefix(LOCAL_ARTWORK_PREFIX)
    val contentUri = parameters.substringAfter("&u=", "")
    if (!isReadableArtworkSource(contentUri)) return null
    val fields = parameters.substringBefore("&u=")
        .split('&')
        .associate { field -> field.substringBefore('=') to field.substringAfter('=', "") }
    val albumId = fields["a"]?.toLongOrNull() ?: 0L
    val revision = fields["v"]?.toLongOrNull() ?: 0L
    val fallbackUrl = fields["f"]
        ?.let { runCatching { URLDecoder.decode(it, Charsets.UTF_8.name()) }.getOrNull() }
        ?.takeIf(::isSecureArtworkUrl)
        .orEmpty()
    return LocalArtworkReference(contentUri, albumId, revision, fallbackUrl)
}

fun mediaSessionArtworkUri(artwork: String): android.net.Uri? {
    if (artwork.isBlank()) return null
    if (!isLocalArtworkModel(artwork)) return android.net.Uri.parse(artwork)
    val reference = parseLocalArtworkModel(artwork) ?: return null
    val albumId = reference.albumId.takeIf { it > 0L }
        ?: return reference.fallbackUrl.takeIf(String::isNotBlank)?.let(android.net.Uri::parse)
    val albumArt = ContentUris.withAppendedId(LEGACY_ALBUM_ART_URI, albumId)
    if (reference.revision <= 0L) return albumArt
    return albumArt.buildUpon().appendQueryParameter("v", reference.revision.toString()).build()
}

class LocalArtworkFetcher private constructor(
    private val reference: LocalArtworkReference,
    private val options: Options,
    private val context: Context,
    private val imageLoader: ImageLoader
) : Fetcher {

    override suspend fun fetch(): FetchResult = try {
        fetchLocal()
    } catch (error: IOException) {
        fetchFallback() ?: throw error
    } catch (error: SecurityException) {
        fetchFallback() ?: throw error
    }

    private suspend fun fetchFallback(): FetchResult? {
        if (LocalModePolicy.isEnabled()) return null
        if (reference.fallbackUrl.isBlank()) return null
        val data = imageLoader.components.map(reference.fallbackUrl, options)
        val fetcher = imageLoader.components.newFetcher(data, options, imageLoader)?.first ?: return null
        return fetcher.fetch()
    }

    private fun fetchLocal(): FetchResult {
        if (!isMediaStoreUri(reference.contentUri)) return fetchEmbeddedPicture()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val target = targetPixels()
            val bitmap = try {
                context.contentResolver.loadThumbnail(
                    android.net.Uri.parse(reference.contentUri),
                    Size(target, target),
                    null
                )
            } catch (error: IOException) {
                if (reference.albumId > 0L) throw error
                return fetchEmbeddedPicture()
            } catch (error: SecurityException) {
                if (reference.albumId > 0L) throw error
                return fetchEmbeddedPicture()
            }
            return ImageFetchResult(image = bitmap.asImage(), isSampled = true, dataSource = DataSource.DISK)
        }
        val albumId = reference.albumId.takeIf { it > 0L } ?: return fetchEmbeddedPicture()
        val stream = context.contentResolver.openInputStream(ContentUris.withAppendedId(LEGACY_ALBUM_ART_URI, albumId))
            ?: throw FileNotFoundException("Album artwork unavailable")
        return SourceFetchResult(
            source = ImageSource(source = stream.source().buffer(), fileSystem = options.fileSystem),
            mimeType = null,
            dataSource = DataSource.DISK
        )
    }

    private fun fetchEmbeddedPicture(): FetchResult {
        val retriever = MediaMetadataRetriever()
        val picture = try {
            retriever.setDataSource(context, android.net.Uri.parse(reference.contentUri))
            retriever.embeddedPicture
        } finally {
            runCatching { retriever.release() }
        } ?: throw FileNotFoundException("No embedded artwork")
        return SourceFetchResult(
            source = ImageSource(source = Buffer().write(picture), fileSystem = options.fileSystem),
            mimeType = null,
            dataSource = DataSource.DISK
        )
    }

    private fun targetPixels(): Int {
        val size = options.size
        if (size.width !is Dimension.Pixels && size.height !is Dimension.Pixels) return DEFAULT_LOCAL_ARTWORK_PX
        val requested = maxOf(
            size.width.pxOrElse { 0 },
            size.height.pxOrElse { 0 }
        )
        return requested.coerceIn(MIN_LOCAL_ARTWORK_PX, MAX_LOCAL_ARTWORK_PX)
    }

    class Factory(context: Context) : Fetcher.Factory<coil3.Uri> {
        private val appContext = context.applicationContext

        override fun create(data: coil3.Uri, options: Options, imageLoader: ImageLoader): Fetcher? {
            if (data.scheme != LOCAL_ARTWORK_SCHEME) return null
            val reference = parseLocalArtworkModel(data.toString()) ?: return null
            return LocalArtworkFetcher(reference, options, appContext, imageLoader)
        }
    }
}
