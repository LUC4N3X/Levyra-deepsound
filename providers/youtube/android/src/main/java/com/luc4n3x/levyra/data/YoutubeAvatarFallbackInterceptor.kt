package com.luc4n3x.levyra.data

import coil3.intercept.Interceptor
import coil3.network.HttpException
import coil3.network.httpBody
import coil3.network.httpHeaders
import coil3.network.httpMethod
import coil3.request.ErrorResult
import coil3.request.ImageResult
import java.net.SocketException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

internal class YoutubeAvatarFallbackInterceptor : Interceptor {
    override suspend fun intercept(chain: Interceptor.Chain): ImageResult {
        val result = chain.proceed()
        val error = (result as? ErrorResult)?.throwable ?: return result
        val request = chain.request
        if (request.httpMethod != "GET" || request.httpBody != null || request.httpHeaders.asMap().isNotEmpty()) {
            return result
        }
        val retryable = when (error) {
            is HttpException -> error.response.code in RETRYABLE_AVATAR_STATUS
            is SocketException, is SocketTimeoutException, is UnknownHostException -> true
            else -> false
        }
        if (!retryable) return result
        val source = request.data as? String ?: return result
        val alternative = youtubeAvatarFallbackUrl(source) ?: return result
        return chain.withRequest(request.newBuilder().data(alternative).build()).proceed()
    }
}

internal fun youtubeAvatarFallbackUrl(source: String): String? {
    val url = source.toHttpUrlOrNull() ?: return null
    if (!url.isHttps || url.port != 443 || url.username.isNotEmpty() || url.password.isNotEmpty() ||
        url.query != null || url.fragment != null
    ) return null
    val path = url.encodedPathSegments
    val namedAvatar = path.size == 2 && path.first() in AVATAR_PATH_PREFIXES && path.last().isNotBlank()
    val supported = when (url.host) {
        "yt3.ggpht.com", "yt3.googleusercontent.com" ->
            namedAvatar || (path.size == 1 && path.single().substringBefore('=').length >= 16)
        "lh3.googleusercontent.com", "lh4.googleusercontent.com",
        "lh5.googleusercontent.com", "lh6.googleusercontent.com",
        "lh3.ggpht.com", "lh4.ggpht.com", "lh5.ggpht.com", "lh6.ggpht.com" -> namedAvatar
        else -> false
    }
    return if (supported) url.newBuilder().host("yt4.ggpht.com").build().toString() else null
}

private val AVATAR_PATH_PREFIXES = setOf("a", "a-", "ytc")
private val RETRYABLE_AVATAR_STATUS = setOf(403, 404, 451)
