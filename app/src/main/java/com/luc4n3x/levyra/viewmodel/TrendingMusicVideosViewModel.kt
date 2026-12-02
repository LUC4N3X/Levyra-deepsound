package com.luc4n3x.levyra.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.luc4n3x.levyra.data.YoutubeMusicChartsRepository
import com.luc4n3x.levyra.domain.Track
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import timber.log.Timber

class TrendingMusicVideosViewModel(application: Application) : AndroidViewModel(application) {
    private val charts = YoutubeMusicChartsRepository(application)
    private val state = MutableStateFlow<List<Track>>(emptyList())
    private var loadedKey: String? = null
    private var job: Job? = null

    val videos: StateFlow<List<Track>> = state.asStateFlow()

    fun load(regionId: String, languageCode: String) {
        val country = regionId.takeIf { it.length == 2 } ?: DEFAULT_STOREFRONT
        val key = "$country|$languageCode"
        if (key == loadedKey) return
        loadedKey = key
        job?.cancel()
        job = viewModelScope.launch {
            state.value = try {
                charts.topMusicVideos(country, CHART_SIZE)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                Timber.w(error, "Trending music videos unavailable for %s", country)
                loadedKey = null
                emptyList()
            }
        }
    }

    private companion object {
        const val DEFAULT_STOREFRONT = "us"
        const val CHART_SIZE = 15
    }
}
