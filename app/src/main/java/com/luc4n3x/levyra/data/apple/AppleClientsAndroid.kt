package com.luc4n3x.levyra.data.apple

import android.content.Context
import com.luc4n3x.levyra.BuildConfig
import com.luc4n3x.levyra.data.network.LevyraHttpClientFactory

@Volatile
private var tokenProviderInstance: AppleDeveloperTokenProvider? = null

@Volatile
private var editorialRepositoryInstance: AppleMusicEditorialRepository? = null

fun AppleDeveloperTokenProvider.Companion.get(context: Context): AppleDeveloperTokenProvider =
    tokenProviderInstance ?: synchronized(AppleDeveloperTokenProvider) {
        tokenProviderInstance ?: AppleDeveloperTokenProvider(LevyraHttpClientFactory.general(context.applicationContext))
            .also { tokenProviderInstance = it }
    }

fun AppleMusicEditorialRepository.Companion.get(context: Context): AppleMusicEditorialRepository =
    editorialRepositoryInstance ?: synchronized(AppleMusicEditorialRepository) {
        val appContext = context.applicationContext
        editorialRepositoryInstance ?: AppleMusicEditorialRepository(
            baseClient = LevyraHttpClientFactory.feeds(appContext),
            cacheRoot = appContext.cacheDir,
            tokenProvider = AppleDeveloperTokenProvider.get(appContext),
            userAgent = "Levyra/${BuildConfig.VERSION_NAME} Android"
        ).also { editorialRepositoryInstance = it }
    }
