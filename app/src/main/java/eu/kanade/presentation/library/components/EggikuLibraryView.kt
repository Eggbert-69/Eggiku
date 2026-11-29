package eu.kanade.presentation.library.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import tachiyomi.core.common.preference.PreferenceStore
import tachiyomi.presentation.core.util.collectAsState
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get

// KMK -->
/**
 * Eggiku: whether the Library shows categories as tabs (colour pills) or as a grid of shelves.
 * With "Separate view when unfolded" on, folded and unfolded each remember their own choice.
 */
object EggikuLibraryView {

    private val store: PreferenceStore by lazy { Injekt.get() }

    fun separateFold() = store.getBoolean("eggiku_library_view_separate_fold", true)
    private fun folded() = store.getBoolean("eggiku_library_shelves_folded", false)
    private fun unfolded() = store.getBoolean("eggiku_library_shelves_unfolded", true)
    private fun single() = store.getBoolean("eggiku_library_shelves", false)

    private fun pref(unfoldedNow: Boolean) = when {
        !separateFold().get() -> single()
        unfoldedNow -> unfolded()
        else -> folded()
    }

    /** Whether shelves view is on right now, and a way to flip it */
    @Composable
    fun rememberShelves(): Pair<Boolean, () -> Unit> {
        val unfoldedNow = LocalConfiguration.current.smallestScreenWidthDp >= 600
        val separate by remember { separateFold() }.collectAsState()
        val pref = remember(unfoldedNow, separate) { pref(unfoldedNow) }
        val shelves by pref.collectAsState()
        return shelves to {
            val newValue = !pref.get()
            pref.set(newValue)
            // Keep the single setting in step, so turning "separate" off keeps what you last picked
            if (separate) single().set(newValue)
        }
    }
}
// KMK <--
