package com.luc4n3x.levyra.data.lore

import android.content.Context
import com.luc4n3x.levyra.BuildConfig
import com.luc4n3x.levyra.data.local.LevyraDatabase
import com.luc4n3x.levyra.data.network.LevyraHttpClientFactory

fun ArtistLoreRepository(context: Context?): ArtistLoreRepository {
    val appContext = context?.applicationContext
    return ArtistLoreRepository(
        dao = appContext?.let { LevyraDatabase.get(it).artistLoreDao() },
        baseClient = LevyraHttpClientFactory.media(appContext),
        userAgent = "Levyra/${BuildConfig.VERSION_NAME} (https://github.com/LUC4N3X/Levyra-deepsound) Android"
    )
}
