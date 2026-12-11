package eu.kanade.presentation.more.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.fastForEachIndexed
import eu.kanade.presentation.more.settings.screen.SearchableSettings
import eu.kanade.presentation.more.settings.widget.PreferenceGroupHeader
import kotlinx.coroutines.delay
import tachiyomi.presentation.core.components.ScrollbarLazyColumn
import tachiyomi.presentation.core.components.material.EggikuCorners
import tachiyomi.presentation.core.components.material.EggikuGui
import tachiyomi.presentation.core.components.material.LocalEggikuCorners
import tachiyomi.presentation.core.components.material.LocalGlassEnabled
import tachiyomi.presentation.core.components.material.eggikuCardAlpha
import tachiyomi.presentation.core.components.material.eggikuGui
import tachiyomi.presentation.core.components.material.eggikuGuiRow
import kotlin.time.Duration.Companion.seconds

/**
 * Preference Screen composable which contains a list of [Preference] items
 * @param items [Preference] items which should be displayed on the preference screen. An item can be a single [PreferenceItem] or a group ([Preference.PreferenceGroup])
 * @param modifier [Modifier] to be applied to the preferenceScreen layout
 */
@Composable
fun PreferenceScreen(
    items: List<Preference>,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(0.dp),
) {
    val state = rememberLazyListState()
    val highlightKey = SearchableSettings.highlightKey
    if (highlightKey != null) {
        LaunchedEffect(Unit) {
            val i = items.findHighlightedIndex(highlightKey)
            if (i >= 0) {
                delay(0.5.seconds)
                state.animateScrollToItem(i)
            }
            SearchableSettings.highlightKey = null
        }
    }

    ScrollbarLazyColumn(
        modifier = modifier,
        state = state,
        contentPadding = contentPadding,
    ) {
        items.fastForEachIndexed { i, preference ->
            when (preference) {
                // Create Preference Group
                is Preference.PreferenceGroup -> {
                    if (!preference.enabled) return@fastForEachIndexed

                    item {
                        Column {
                            PreferenceGroupHeader(title = preference.title)
                        }
                    }
                    // KMK -->
                    // Each group is one rounded card made of segments, like the main settings page
                    val shown = preference.preferenceItems.filter { it.enabled }
                    itemsIndexed(shown) { index, item ->
                        EggikuPreferenceCard(index = index, count = shown.size) {
                            PreferenceItem(
                                item = item,
                                highlightKey = highlightKey,
                            )
                        }
                    }
                    // KMK <--
                    item {
                        if (i < items.lastIndex) {
                            Spacer(modifier = Modifier.height(12.dp))
                        }
                    }
                }

                // Create Preference Item
                is Preference.PreferenceItem<*, *> -> item {
                    // KMK -->
                    EggikuPreferenceCard(index = 0, count = 1, modifier = Modifier.padding(vertical = 4.dp)) {
                        // KMK <--
                        PreferenceItem(
                            item = preference,
                            highlightKey = highlightKey,
                        )
                        // KMK -->
                    }
                    // KMK <--
                }
            }
        }
    }
}

// KMK -->
/**
 * Eggiku: a settings row as one segment of a rounded group card. The first and last rows get the
 * big outer corners, rows in between get small ones, with a hairline gap between them.
 * Classic flat rows when the glass look is off.
 */
@Composable
fun EggikuPreferenceCard(
    index: Int,
    count: Int,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    if (!LocalGlassEnabled.current) {
        content()
        return
    }
    // Floating Islands: separate floating cards; Aurora: one frosted panel per group
    if (eggikuGui != EggikuGui.CUSTOM) {
        Box(modifier = modifier.fillMaxWidth().eggikuGuiRow(index, count)) { content() }
        return
    }
    val big = LocalEggikuCorners.current.card + 4.dp
    val small = if (LocalEggikuCorners.current == EggikuCorners.SHARP) 4.dp else 6.dp
    val shape = RoundedCornerShape(
        topStart = if (index == 0) big else small,
        topEnd = if (index == 0) big else small,
        bottomStart = if (index == count - 1) big else small,
        bottomEnd = if (index == count - 1) big else small,
    )
    Box(
        modifier = modifier
            .padding(horizontal = 12.dp)
            .padding(bottom = if (index == count - 1) 0.dp else 2.dp)
            .fillMaxWidth()
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = eggikuCardAlpha())),
    ) {
        content()
    }
}
// KMK <--

private fun List<Preference>.findHighlightedIndex(highlightKey: String): Int {
    return flatMap {
        if (it is Preference.PreferenceGroup) {
            buildList<String?> {
                add(null) // Header
                // KMK -->
                addAll(it.preferenceItems.filter { groupItem -> groupItem.enabled }.map { groupItem -> groupItem.title })
                // KMK <--
                add(null) // Spacer
            }
        } else {
            listOf(it.title)
        }
    }.indexOfFirst { it == highlightKey }
}
