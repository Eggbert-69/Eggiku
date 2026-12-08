package eu.kanade.presentation.more.onboarding

import androidx.compose.runtime.Composable
import eu.kanade.presentation.more.settings.screen.appearance.EggikuGuiOnboardingPicker

// KMK -->

/** Eggiku: pick a GUI right after the theme. It shows once onboarding finishes */
internal class GuiStep : OnboardingStep {

    override val isComplete: Boolean = true

    @Composable
    override fun Content() {
        EggikuGuiOnboardingPicker()
    }
}
// KMK <--
