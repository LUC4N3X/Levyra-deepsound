package com.luc4n3x.levyra.desktop.app.ui.motion

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.unit.dp
import androidx.compose.ui.use
import com.luc4n3x.levyra.ui.motion.CollectionCardSource
import com.luc4n3x.levyra.ui.motion.CollectionMotionState
import com.luc4n3x.levyra.ui.motion.LocalCollectionMotion
import com.luc4n3x.levyra.ui.motion.collectionContainerMotion
import com.luc4n3x.levyra.ui.motion.rememberCollectionCardSource
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalComposeUiApi::class)
class CollectionMotionSceneTest {
    @Test fun normalizedIdentityAndDisposedSourceKeepTheReturnAnimation() {
        var visible by mutableStateOf(false)
        var sourceVisible by mutableStateOf(true)
        var identity by mutableStateOf("album:requested")
        var source: CollectionCardSource? = null
        ImageComposeScene(800, 600) {
            val motion = remember { CollectionMotionState() }
            CompositionLocalProvider(LocalCollectionMotion provides motion) {
                Box(Modifier.fillMaxSize()) {
                    if (sourceVisible) {
                        val card = rememberCollectionCardSource("album:requested")
                        source = card
                        Box(Modifier.offset(80.dp, 160.dp).size(160.dp).then(card.modifier).background(Color.Blue))
                    }
                    AnimatedVisibility(visible, enter = EnterTransition.None, exit = ExitTransition.None) {
                        Box(Modifier.fillMaxSize().then(collectionContainerMotion(identity, true, modulateAlpha = false)).testTag("detail").background(Color.Red))
                    }
                }
            }
        }.use { scene ->
            scene.render(0L).close()
            source!!.open { visible = true }
            scene.render(16_000_000L).close()
            scene.render(32_000_000L).close()
            scene.render(600_000_000L).close()
            scene.render(650_000_000L).close()
            assertNotNull(detailBounds(scene))
            assertTrue(detailBounds(scene)!!.width > 790f)

            identity = "album:resolved"
            sourceVisible = false
            scene.render(700_000_000L).close()
            visible = false
            scene.render(800_000_000L).close()
            scene.render(960_000_000L).close()
            scene.render(1_000_000_000L).close()
            val closing = detailBounds(scene)
            assertNotNull("Exit content must remain composed until its transform finishes", closing)
            assertTrue("Exit must shrink toward the original card after normalization and disposal: $closing", closing!!.width in 160f..790f)
            scene.render(1_300_000_000L).close()
            assertNull("Finished exit must dispose the detail", detailBounds(scene))
        }
    }

    private fun detailBounds(scene: ImageComposeScene): Rect? =
        scene.semanticsOwners.firstNotNullOfOrNull { findDetail(it.rootSemanticsNode)?.boundsInRoot }

    private fun findDetail(node: SemanticsNode): SemanticsNode? =
        if (node.config.getOrNull(SemanticsProperties.TestTag) == "detail") node
        else node.children.firstNotNullOfOrNull(::findDetail)
}
