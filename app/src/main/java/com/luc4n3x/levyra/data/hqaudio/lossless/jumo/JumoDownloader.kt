package com.luc4n3x.levyra.data.hqaudio.lossless.jumo

import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import okhttp3.OkHttpClient
import okhttp3.Request

internal class JumoDownloader(
    private val httpClient: OkHttpClient
) {
    suspend fun download(
        spec: JumoStreamSpec,
        destinationFile: File,
        consumed: suspend (Int) -> Unit = {},
        resume: Boolean = false,
        progress: suspend (Int) -> Unit
    ): File {
        val totalSegments = spec.segmentCount
        if (totalSegments <= 0) {
            throw IOException("Jumo stream carries no segments")
        }
        if (totalSegments != spec.initInfo.table.size) {
            throw IOException("Jumo manifest lists $totalSegments segments but init table has ${spec.initInfo.table.size}")
        }

        val headerBytes = if (spec.isLossless) spec.initInfo.header.size.toLong() else 0L
        val firstSegment = if (resume) completedJumoSegments(spec.initInfo.table.map { it.byteLength }, headerBytes, destinationFile.length()) else 0
        if (firstSegment > 0) {
            java.io.RandomAccessFile(destinationFile, "rw").use { it.setLength(segmentBoundary(spec, headerBytes, firstSegment)) }
        }
        FileOutputStream(destinationFile, firstSegment > 0).use { output ->
            if (firstSegment == 0 && spec.isLossless) {
                output.write(spec.initInfo.header)
            }

            for (index in firstSegment until totalSegments) {
                currentCoroutineContext().ensureActive()

                val segmentBytes = fetchSegmentWithRetry(spec, index)
                consumed(segmentBytes.size)
                val layout = JumoContainer.parseSegment(segmentBytes)
                val mdatBytes = (layout.mdatEnd - layout.dataStart).toLong()

                if (index < spec.initInfo.table.size && mdatBytes != spec.initInfo.table[index].byteLength) {
                    throw IOException(
                        "Jumo segment ${index + 1} truncated: $mdatBytes vs ${spec.initInfo.table[index].byteLength} bytes"
                    )
                }

                val decrypted = JumoContainer.decryptSegment(segmentBytes, spec.contentKey, layout)
                output.write(decrypted)

                val currentProgress = (12 + (index + 1).toDouble() / totalSegments * 70.0).toInt().coerceIn(12, 82)
                progress(currentProgress)
            }
            output.flush()
        }

        if (destinationFile.length() == 0L) {
            destinationFile.delete()
            throw IOException("Jumo download produced an empty file")
        }
        val expectedBytes = segmentBoundary(spec, headerBytes, totalSegments)
        if (destinationFile.length() != expectedBytes) {
            destinationFile.delete()
            throw IOException("Jumo download size ${destinationFile.length()} differs from expected $expectedBytes")
        }

        return destinationFile
    }

    private fun segmentBoundary(spec: JumoStreamSpec, headerBytes: Long, segments: Int): Long =
        headerBytes + spec.initInfo.table.take(segments).sumOf { it.byteLength }

    private suspend fun fetchSegmentWithRetry(spec: JumoStreamSpec, index: Int, maxAttempts: Int = 3): ByteArray {
        val segmentUrl = spec.segmentUrl(index + 1)
        val request = Request.Builder()
            .url(segmentUrl)
            .get()
            .header("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/149.0.0.0 Safari/537.36")
            .build()

        var lastError: IOException? = null
        for (attempt in 1..maxAttempts) {
            try {
                val (code, body, _) = httpClient.executeJumo(request, JUMO_MAX_SEGMENT_BYTES)
                if (code !in 200..299) {
                    throw IOException("Jumo segment ${index + 1} HTTP $code")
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

internal fun completedJumoSegments(segmentLengths: List<Long>, headerBytes: Long, existingBytes: Long): Int {
    if (existingBytes <= headerBytes) return 0
    var written = headerBytes
    segmentLengths.forEachIndexed { index, length ->
        if (written + length > existingBytes) return index
        written += length
    }
    return segmentLengths.size
}
