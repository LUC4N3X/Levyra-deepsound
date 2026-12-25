package com.luc4n3x.levyra.data.editorial

import android.graphics.Bitmap
import coil3.intercept.Interceptor
import coil3.request.ErrorResult
import coil3.request.ImageResult
import coil3.request.allowHardware
import coil3.request.transformations
import coil3.size.Size
import coil3.transform.Transformation

internal object EditorialPickCovers {
    private const val MARK = "#levyra-editorial-cover:"

    fun coverUrl(coverUrl: String, fallbackUrl: String): String =
        if (coverUrl.startsWith("https://")) "$coverUrl$MARK$fallbackUrl" else fallbackUrl

    fun sourceOf(data: String): Pair<String, String>? {
        val index = data.indexOf(MARK)
        if (index <= 0) return null
        return data.substring(0, index) to data.substring(index + MARK.length)
    }
}

internal class EditorialCoverInterceptor : Interceptor {
    override suspend fun intercept(chain: Interceptor.Chain): ImageResult {
        val (source, fallback) = (chain.request.data as? String)?.let(EditorialPickCovers::sourceOf) ?: return chain.proceed()
        val request = chain.request.newBuilder()
            .data(source)
            .transformations(editorialTransformations(chain.request.transformations, chain.request.allowHardware))
            .build()
        val result = chain.withRequest(request).proceed()
        if (result !is ErrorResult || fallback.isBlank()) return result
        return chain.withRequest(chain.request.newBuilder().data(fallback).build()).proceed()
    }
}

internal fun editorialTransformations(following: List<Transformation>, allowHardware: Boolean): List<Transformation> =
    listOf(EditorialBadgeRemoval(hardwareOutput = allowHardware && following.isEmpty())) + following

internal class EditorialBadgeRemoval(val hardwareOutput: Boolean) : Transformation() {
    override val cacheKey: String = "levyra-editorial-badge-v1"

    override suspend fun transform(input: Bitmap, size: Size): Bitmap {
        val source = if (input.config == Bitmap.Config.HARDWARE) input.copy(Bitmap.Config.ARGB_8888, false) else input
        val pixels = IntArray(source.width * source.height)
        source.getPixels(pixels, 0, source.width, 0, 0, source.width, source.height)
        EditorialCoverCleanup.removeBadge(pixels, source.width, source.height)
        val cleaned = Bitmap.createBitmap(pixels, source.width, source.height, Bitmap.Config.ARGB_8888)
        if (!hardwareOutput) return cleaned
        return cleaned.copy(Bitmap.Config.HARDWARE, false)?.also { cleaned.recycle() } ?: cleaned
    }
}
