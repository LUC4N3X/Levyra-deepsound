package com.luc4n3x.levyra.data

import coil3.ColorImage
import coil3.PlatformContext
import coil3.decode.DataSource
import coil3.intercept.Interceptor
import coil3.network.HttpException
import coil3.network.NetworkHeaders
import coil3.network.NetworkRequestBody
import coil3.network.NetworkResponse
import coil3.network.httpBody
import coil3.network.httpHeaders
import coil3.request.ErrorResult
import coil3.request.ImageRequest
import coil3.request.ImageResult
import coil3.request.SuccessResult
import coil3.size.Size
import kotlinx.coroutines.test.runTest
import okio.BufferedSink
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class YoutubeAvatarFallbackInterceptorTest {
    private val interceptor = YoutubeAvatarFallbackInterceptor()

    @Test
    fun blockedAvatarRetriesOnceOnTheAlternateHost() = runTest {
        val chain = RecordingChain(request().build()) { failed(it, 403) }

        val result = interceptor.intercept(chain)

        assertTrue(result is ErrorResult)
        assertEquals(listOf(ORIGINAL_URL, ALTERNATE_URL), chain.urls)
    }

    @Test
    fun successfulAvatarAndUnexpectedHttpErrorStayOnTheOriginalHost() = runTest {
        val request = request().build()
        val success = SuccessResult(ColorImage(), request, DataSource.NETWORK)
        val successfulChain = RecordingChain(request) { success }
        val serverError = RecordingChain(request) { failed(it, 500) }

        assertEquals(success, interceptor.intercept(successfulChain))
        assertTrue(interceptor.intercept(serverError) is ErrorResult)
        assertEquals(listOf(ORIGINAL_URL), successfulChain.urls)
        assertEquals(listOf(ORIGINAL_URL), serverError.urls)
    }

    @Test
    fun requestsWithCustomHeadersOrBodyStayOnTheOriginalHost() = runTest {
        val headers = NetworkHeaders.Builder().set("X-Test", "value").build()
        val body = object : NetworkRequestBody {
            override suspend fun writeTo(sink: BufferedSink) = Unit
        }
        val withHeaders = RecordingChain(request().httpHeaders(headers).build()) { failed(it, 403) }
        val withBody = RecordingChain(request().httpBody(body).build()) { failed(it, 403) }

        interceptor.intercept(withHeaders)
        interceptor.intercept(withBody)

        assertEquals(listOf(ORIGINAL_URL), withHeaders.urls)
        assertEquals(listOf(ORIGINAL_URL), withBody.urls)
    }

    private fun request() = ImageRequest.Builder(PlatformContext.INSTANCE).data(ORIGINAL_URL)

    private fun failed(request: ImageRequest, code: Int) =
        ErrorResult(null, request, HttpException(NetworkResponse(code = code)))

    private class RecordingChain(
        override val request: ImageRequest,
        override val size: Size = Size.ORIGINAL,
        val urls: MutableList<String> = mutableListOf(),
        private val respond: (ImageRequest) -> ImageResult
    ) : Interceptor.Chain {
        override fun withRequest(request: ImageRequest) = RecordingChain(request, size, urls, respond)

        override fun withSize(size: Size) = RecordingChain(request, size, urls, respond)

        override suspend fun proceed(): ImageResult {
            urls += request.data.toString()
            return respond(request)
        }
    }

    private companion object {
        const val ORIGINAL_URL = "https://yt3.ggpht.com/ytc/Avatar=s176-c-k"
        const val ALTERNATE_URL = "https://yt4.ggpht.com/ytc/Avatar=s176-c-k"
    }
}
