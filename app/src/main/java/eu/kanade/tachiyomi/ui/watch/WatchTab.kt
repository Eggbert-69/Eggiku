package eu.kanade.tachiyomi.ui.watch

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.outlined.LiveTv
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import cafe.adriel.voyager.core.model.rememberScreenModel
import cafe.adriel.voyager.navigator.Navigator
import cafe.adriel.voyager.navigator.tab.LocalTabNavigator
import cafe.adriel.voyager.navigator.tab.TabOptions
import eu.kanade.presentation.util.Tab
import eu.kanade.presentation.watch.EggikuWatchHome
import eu.kanade.presentation.watch.EggikuWatchHomeModel
import eu.kanade.tachiyomi.data.watch.EggikuWatchPreferences
import tachiyomi.i18n.kmk.KMR
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.collectAsState
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get

// KMK -->

/** Eggiku Watch: movies and shows from the user's own Jellyfin server (Eggflix) */
data object WatchTab : Tab {
    @Suppress("unused")
    private fun readResolve(): Any = WatchTab

    override val options: TabOptions
        @Composable
        get() {
            val isSelected = LocalTabNavigator.current.current.key == key
            return TabOptions(
                index = 5u,
                title = stringResource(KMR.strings.watch_tab),
                icon = rememberVectorPainter(if (isSelected) Icons.Filled.LiveTv else Icons.Outlined.LiveTv),
            )
        }

    @Composable
    override fun isEnabled(): Boolean {
        val preferences = remember { Injekt.get<EggikuWatchPreferences>() }
        val enabled by preferences.showTab().collectAsState()
        return enabled
    }

    override suspend fun onReselect(navigator: Navigator) {}

    @Composable
    override fun Content() {
        val model = rememberScreenModel { EggikuWatchHomeModel() }
        EggikuWatchHome(model)
    }
}
// KMK <--
