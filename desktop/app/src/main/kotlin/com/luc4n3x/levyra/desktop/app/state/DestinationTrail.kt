package com.luc4n3x.levyra.desktop.app.state

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

internal class DestinationTrail {
    private val state = MutableStateFlow(Destination.HOME)
    private var beforeNowPlaying = Destination.HOME

    var previous = Destination.HOME
        private set
    val flow: StateFlow<Destination> = state.asStateFlow()
    val value: Destination get() = state.value

    fun navigate(destination: Destination) {
        if (destination == Destination.NOW_PLAYING) beforeNowPlaying = value
        previous = value
        state.value = destination
    }

    fun back() {
        state.value = previous
        if (value == Destination.NOW_PLAYING) previous = beforeNowPlaying
    }
}
