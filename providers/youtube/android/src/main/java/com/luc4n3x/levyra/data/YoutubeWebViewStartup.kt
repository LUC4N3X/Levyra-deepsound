package com.luc4n3x.levyra.data

import android.content.Context
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewOutcomeReceiver
import androidx.webkit.WebViewStartUpConfig
import androidx.webkit.WebViewStartUpResult
import androidx.webkit.WebViewStartupException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.asExecutor
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

internal object YoutubeWebViewStartup {
    private val config by lazy { WebViewStartUpConfig.Builder(Dispatchers.IO.asExecutor()).build() }

    suspend fun await(context: Context): Unit = suspendCancellableCoroutine { continuation ->
        WebViewCompat.startUpWebView(
            context.applicationContext,
            config,
            object : WebViewOutcomeReceiver<WebViewStartUpResult, WebViewStartupException> {
                override fun onResult(result: WebViewStartUpResult) {
                    continuation.resume(Unit)
                }

                override fun onError(error: WebViewStartupException) {
                    continuation.resumeWithException(error)
                }
            }
        )
    }
}
