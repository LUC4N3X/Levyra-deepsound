package com.luc4n3x.levyra.desktop.app.ui.player

import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.use
import com.luc4n3x.levyra.desktop.app.state.PlaybackUiState
import com.luc4n3x.levyra.desktop.core.model.Track
import com.luc4n3x.levyra.desktop.player.PlayerQueue
import org.junit.Assert.assertEquals
import org.junit.Test

@OptIn(ExperimentalComposeUiApi::class)
class MiniPlayerSeekBarTest {
    @Test
    fun draggingSeeksOnceWhenThePointerIsReleased() {
        val seeks = mutableListOf<Long>()
        scene(playing(durationMs = 200_000L), seeks).use { scene ->
            scene.pointer(PointerEventType.Press, 116f)
            scene.pointer(PointerEventType.Move, 216f)
            scene.pointer(PointerEventType.Move, 316f)
            assertEquals(emptyList<Long>(), seeks)
            scene.pointer(PointerEventType.Release, 316f)
            assertEquals(listOf(150_000L), seeks)
        }
    }

    @Test
    fun aStreamWithoutDurationCannotSeek() {
        val seeks = mutableListOf<Long>()
        scene(playing(durationMs = 0L), seeks).use { scene ->
            scene.pointer(PointerEventType.Press, 216f)
            scene.pointer(PointerEventType.Release, 216f)
            assertEquals(emptyList<Long>(), seeks)
        }
    }

    private fun playing(durationMs: Long) = PlaybackUiState(
        queue = PlayerQueue(items = listOf(Track(id = "a", title = "A", videoUrl = "https://example.com/a")), index = 0),
        durationMs = durationMs
    )

    private fun scene(state: PlaybackUiState, seeks: MutableList<Long>) = ImageComposeScene(432, 16) {
        MiniPlayerSeekBar(state, "Seek") { seeks += it }
    }

    private fun ImageComposeScene.pointer(type: PointerEventType, x: Float) {
        render().close()
        sendPointerEvent(type, Offset(x, 8f))
        render().close()
    }
}
