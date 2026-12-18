package com.luc4n3x.levyra.feature.radio

import android.content.ContentProvider
import android.content.ContentValues
import android.database.Cursor
import android.net.Uri
import android.os.ParcelFileDescriptor
import java.io.File
import java.io.FileNotFoundException

internal const val LIVE_RADIO_ARTWORK_DIRECTORY = "live-radio-artwork"
internal const val LIVE_RADIO_ARTWORK_AUTHORITY_SUFFIX = ".live-radio-artwork"

private val storedArtworkName = Regex("[0-9a-f]{64}")

internal fun liveRadioArtworkUri(packageName: String, fileName: String): String =
    "content://$packageName$LIVE_RADIO_ARTWORK_AUTHORITY_SUFFIX/$fileName"

internal fun liveRadioArtworkFileName(segment: String?): String? =
    segment?.takeIf(storedArtworkName::matches)

internal fun isLiveRadioArtworkContentUri(model: String): Boolean {
    if (!model.startsWith("content://")) return false
    val authority = model.removePrefix("content://").substringBefore('/')
    return authority.endsWith(LIVE_RADIO_ARTWORK_AUTHORITY_SUFFIX) &&
        liveRadioArtworkFileName(model.substringAfter("$authority/", "")) != null
}

class LiveRadioArtworkProvider : ContentProvider() {
    override fun onCreate(): Boolean = true

    override fun openFile(uri: Uri, mode: String): ParcelFileDescriptor {
        if (mode != "r") throw FileNotFoundException("Read-only artwork")
        val name = liveRadioArtworkFileName(uri.pathSegments.singleOrNull())
            ?: throw FileNotFoundException("Unknown artwork")
        val context = context ?: throw FileNotFoundException("Provider not attached")
        val file = File(File(context.cacheDir, LIVE_RADIO_ARTWORK_DIRECTORY), name)
        if (!file.isFile) throw FileNotFoundException("Missing artwork")
        return ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
    }

    override fun getType(uri: Uri): String? = null

    override fun query(
        uri: Uri,
        projection: Array<out String>?,
        selection: String?,
        selectionArgs: Array<out String>?,
        sortOrder: String?
    ): Cursor? = null

    override fun insert(uri: Uri, values: ContentValues?): Uri? = null

    override fun update(uri: Uri, values: ContentValues?, selection: String?, selectionArgs: Array<out String>?): Int = 0

    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int = 0
}
