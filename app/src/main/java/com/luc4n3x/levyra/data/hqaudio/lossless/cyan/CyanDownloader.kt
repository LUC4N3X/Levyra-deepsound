package com.luc4n3x.levyra.data.hqaudio.lossless.cyan

import com.luc4n3x.levyra.data.hqaudio.lossless.jumo.JUMO_MAX_SEGMENT_BYTES
import com.luc4n3x.levyra.data.hqaudio.lossless.jumo.completedJumoSegments
import com.luc4n3x.levyra.data.hqaudio.lossless.jumo.executeJumo
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import okhttp3.OkHttpClient
import okhttp3.Request

internal class CyanDownloader(
    private val httpClient: OkHttpClient
) {
    suspend fun download(
        spec: CyanStreamSpec,
        destinationFile: File,
        consumed: suspend (Int) -> Unit = {},
        resume: Boolean = false,
        progress: suspend (Int) -> Unit
    ): File {
        val totalSegments = spec.segmentCount
        if (totalSegments <= 0) {
            throw IOException("Cyan stream carries no segments")
        }
        if (totalSegments != spec.initInfo.table.size) {
            throw IOException("Cyan manifest lists $totalSegments segments but table has ${spec.initInfo.table.size}")
        }

        val headerBytes = spec.initInfo.header.size.toLong()
        val firstSegment = if (resume) {
            completedJumoSegments(spec.initInfo.table.map { it.byteLength }, headerBytes, destinationFile.length())
        } else {
            0
        }
        if (firstSegment > 0) {
            java.io.RandomAccessFile(destinationFile, "rw").use { it.setLength(segmentBoundary(spec, headerBytes, firstSegment)) }
        }
        FileOutputStream(destinationFile, firstSegment > 0).use { output ->
            if (firstSegment == 0) {
                output.write(spec.initInfo.header)
            }

            for (index in firstSegment until totalSegments) {
                currentCoroutineContext().ensureActive()

                val segmentBytes = fetchSegmentWithRetry(spec, index)
                consumed(segmentBytes.size)
                val info = CyanContainer.parseSegmentInfo(segmentBytes)
                val mdatBytes = (info.mdatEnd - info.dataStart).toLong()

                if (index < spec.initInfo.table.size && mdatBytes != spec.initInfo.table[index].byteLength) {
                    throw IOException(
                        "Cyan segment ${index + 1} truncated: $mdatBytes vs ${spec.initInfo.table[index].byteLength} bytes"
                    )
                }

                val decrypted = CyanContainer.decryptSegment(segmentBytes, spec.contentKey, info)
                output.write(decrypted)

                val currentProgress = (12 + (index + 1).toDouble() / totalSegments * 70.0).toInt().coerceIn(12, 82)
                progress(currentProgress)
            }
            output.flush()
        }

        if (destinationFile.length() == 0L) {
            destinationFile.delete()
            throw IOException("Cyan download produced an empty file")
        }
        val expectedBytes = segmentBoundary(spec, headerBytes, totalSegments)
        if (destinationFile.length() != expectedBytes) {
            destinationFile.delete()
            throw IOException("Cyan download size ${destinationFile.length()} differs from expected $expectedBytes")
        }

        return destinationFile
    }

    private fun segmentBoundary(spec: CyanStreamSpec, headerBytes: Long, segments: Int): Long =
        headerBytes + spec.initInfo.table.take(segments).sumOf { it.byteLength }

    private suspend fun fetchSegmentWithRetry(spec: CyanStreamSpec, index: Int, maxAttempts: Int = 3): ByteArray {
        val request = Request.Builder()
            .url(spec.cdnUrl)
            .get()
            .header("Range", "bytes=${spec.segmentRange(index)}")
            .header("Referer", "${CyanClient.ORIGIN}/")
            .header("User-Agent", CyanClient.BROWSER_USER_AGENT)
            .build()

        var lastError: IOException? = null
        for (attempt in 1..maxAttempts) {
            try {
                val (code, body, _) = httpClient.executeJumo(request, JUMO_MAX_SEGMENT_BYTES)
                if (code !in 200..299) {
                    throw IOException("Cyan segment ${index + 1} HTTP $code")
                }
                return body
            } catch (e: IOException) {
                lastError = e
                if (attempt < maxAttempts) {
                    delay(300L * attempt)
                }
            }
        }
        throw lastError ?: IOException("Failed to download segment ${index + 1}")
    }
}