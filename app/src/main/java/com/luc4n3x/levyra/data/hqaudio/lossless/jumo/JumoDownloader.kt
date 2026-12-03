package com.luc4n3x.levyra.data.hqaudio.lossless.jumo

import com.luc4n3x.levyra.domain.Track
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import okhttp3.OkHttpClient
import okhttp3.Request

internal class JumoDownloader(
    private val httpClient: OkHttpClient
) {
    suspend fun download(
        spec: JumoStreamSpec,
        destinationFile: File,
        progress: suspend (Int) -> Unit
    ): File {
        val totalSegments = spec.segmentCount
        if (totalSegments <= 0) {
            throw IOException("Jumo stream carries no segments")
        }

        FileOutputStream(destinationFile).use { output ->
            if (spec.isLossless) {
                output.write(spec.initInfo.header)
            }

            for (index in 0 until totalSegments) {
                currentCoroutineContext().ensureActive()

                val segmentBytes = fetchSegmentWithRetry(spec, index)
                val layout = JumoContainer.parseSegment(segmentBytes)
                val mdatBytes = (layout.mdatEnd - layout.dataStart).toLong()

                if (index < spec.initInfo.table.size && mdatBytes != spec.initInfo.table[index].byteLength) {
                    throw IOException(
                        "Jumo segment ${index + 1} truncated: $mdatBytes vs ${spec.initInfo.table[index].byteLength} bytes"
                    )
                }

                val decrypted = JumoContainer.decryptSegment(segmentBytes, spec.contentKey, layout)
                output.write(decrypted)

                val currentProgress = (12 + ((index + 1).toDouble() / totalSegments) * 70.0).toInt().coerceIn(12, 82)
                progress(currentProgress)
            }
            output.flush()
        }

        if (destinationFile.length() == 0L) {
            destinationFile.delete()
            throw IOException("Jumo download produced an empty file")
        }

        return destinationFile
    }

    private fun fetchSegmentWithRetry(spec: JumoStreamSpec, index: Int, maxAttempts: Int = 3): ByteArray {
        val segmentUrl = spec.segmentUrl(index + 1)
        val request = Request.Builder()
            .url(segmentUrl)
            .get()
            .header("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/149.0.0.0 Safari/537.36")
            .build()

        var lastError: IOException? = null
        for (attempt in 1..maxAttempts) {
            try {
                val call = httpClient.newCall(request)
                call.execute().use { response ->
                    if (!response.isSuccessful) {
                        throw IOException("Jumo segment ${index + 1} HTTP ${response.code}")
                    }
                    return response.body.bytes()
                }
            } catch (e: IOException) {
                lastError = e
                if (attempt < maxAttempts) {
                    try {
                        Thread.sleep(300L * attempt)
                    } catch (ie: InterruptedException) {
                        Thread.currentThread().interrupt()
                        throw IOException("Segment download interrupted", ie)
                    }
                }
            }
        }
        throw lastError ?: IOException("Failed to download segment ${index + 1}")
    }
}
