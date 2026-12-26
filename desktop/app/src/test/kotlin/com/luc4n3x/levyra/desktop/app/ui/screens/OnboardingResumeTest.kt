package com.luc4n3x.levyra.desktop.app.ui.screens

import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.use
import com.luc4n3x.levyra.desktop.app.ui.i18n.stringsFor
import com.luc4n3x.levyra.desktop.app.ui.theme.LevyraTheme
import com.luc4n3x.levyra.desktop.core.model.AppLanguage
import com.luc4n3x.levyra.desktop.core.model.DesktopSettings
import com.luc4n3x.levyra.desktop.core.model.ThemeMode
import com.luc4n3x.levyra.desktop.core.storage.JsonFileStore
import com.luc4n3x.levyra.desktop.core.storage.SettingsStore
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

@OptIn(ExperimentalComposeUiApi::class)
class OnboardingResumeTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val strings = stringsFor(AppLanguage.ENGLISH)

    @Test
    fun closingOnTheTasteStepResumesThereWithNameAndTastes() {
        onboarding(openStore()).use { scene ->
            scene.settle()
            repeat(3) {
                scene.click(strings.onboardingContinue)
                scene.settle()
            }
            scene.find { it.config.getOrNull(SemanticsActions.SetText) != null }!!
                .config[SemanticsActions.SetText].action!!.invoke(AnnotatedString("Ada"))
            scene.settle()
            scene.click(strings.onboardingContinue)
            scene.settle()
            scene.click("Pop")
            scene.settle()
        }

        val reopened = openStore()
        assertFalse(reopened.current.onboardingCompleted)
        assertEquals("Ada", reopened.current.displayName)
        assertEquals(setOf("pop"), reopened.current.selectedTasteIds)
        onboarding(reopened).use { scene ->
            scene.settle()
            assertNotNull(scene.text(strings.onboardingTasteQuestion))
        }
    }

    @Test
    fun lateProgressLeavesACompletedSetupUntouched() {
        onboarding(openStore()).use { it.settle() }

        val completed = DesktopSettings(onboardingCompleted = true, displayName = "Ada")
        assertEquals("INTRO", lastProgress(DesktopSettings()).onboardingStep)
        assertEquals(completed, lastProgress(completed))
    }

    private fun openStore() = SettingsStore(
        JsonFileStore(
            file = folder.root.toPath().resolve("settings.json"),
            serializer = DesktopSettings.serializer(),
            defaultValue = { DesktopSettings(language = AppLanguage.ENGLISH) }
        )
    )

    private fun onboarding(store: SettingsStore) = ImageComposeScene(1200, 800) {
        LevyraTheme(ThemeMode.DARK) {
            OnboardingScreen(
                initialSettings = store.current,
                onLanguagePreview = {},
                onProgress = { transform ->
                    lastProgress = transform
                    store.update(transform)
                },
                onComplete = { _, _, _, _ -> }
            )
        }
    }

    private var lastProgress: (DesktopSettings) -> DesktopSettings = { it }

    private var frame = 0L

    private fun ImageComposeScene.settle() = repeat(40) { render(frame++ * 25_000_000L).close() }

    private fun ImageComposeScene.click(label: String) {
        var target = text(label)
        while (target != null && target.config.getOrNull(SemanticsActions.OnClick) == null) target = target.parent
        requireNotNull(target) { "No clickable node for $label" }.config[SemanticsActions.OnClick].action!!.invoke()
    }

    private fun ImageComposeScene.text(label: String): SemanticsNode? =
        find { node -> node.config.getOrNull(SemanticsProperties.Text).orEmpty().any { it.text == label } }

    private fun ImageComposeScene.find(match: (SemanticsNode) -> Boolean): SemanticsNode? =
        semanticsOwners.firstNotNullOfOrNull { find(it.rootSemanticsNode, match) }

    private fun find(node: SemanticsNode, match: (SemanticsNode) -> Boolean): SemanticsNode? =
        if (match(node)) node else node.children.firstNotNullOfOrNull { find(it, match) }
}
