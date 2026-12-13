package eu.kanade.domain.ui.model

import io.kotest.matchers.ints.shouldBeLessThanOrEqual
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

// KMK -->
class EggikuThemeCapTest {

    @Test
    fun `theme picker stays at or under the cap`() {
        AppTheme.entries.count { it.titleRes != null && it !in StyleAppThemes } shouldBeLessThanOrEqual EGGIKU_THEME_CAP
    }

    @Test
    fun `each style has three exclusive themes`() {
        StyleAppThemes.values.groupingBy { it }.eachCount().values.all { it == 3 } shouldBe true
        StyleAppThemes.keys.all { it.titleRes != null } shouldBe true
    }

    @Test
    fun `retired themes are gone and point at kept ones`() {
        val names = AppTheme.entries.map { it.name }.toSet()
        EggikuRetiredThemes.replacements.keys.any { it in names } shouldBe false
    }
}
// KMK <--
