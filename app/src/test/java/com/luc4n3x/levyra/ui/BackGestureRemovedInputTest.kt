package com.luc4n3x.levyra.ui

import androidx.navigationevent.DirectNavigationEventInput
import androidx.navigationevent.NavigationEvent
import androidx.navigationevent.NavigationEventDispatcher
import org.junit.Test

class BackGestureRemovedInputTest {
    @Test
    fun backProgressAfterThePopupIsGoneIsIgnored() {
        val dispatcher = NavigationEventDispatcher()
        val popupInput = DirectNavigationEventInput()
        dispatcher.addInput(popupInput)
        popupInput.backStarted(NavigationEvent())

        dispatcher.removeInput(popupInput)

        popupInput.backProgressed(NavigationEvent(progress = 0.5f))
        popupInput.backCancelled()
    }
}
