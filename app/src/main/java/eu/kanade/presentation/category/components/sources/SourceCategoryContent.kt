package eu.kanade.presentation.category.components.sources

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import eu.kanade.presentation.category.components.genre.SmallPageHint
import kotlinx.collections.immutable.ImmutableList
import tachiyomi.domain.source.model.Source
import tachiyomi.i18n.kmk.KMR
import tachiyomi.presentation.core.i18n.stringResource

@Composable
fun SourceCategoryContent(
    categories: ImmutableList<String>,
    // KMK -->
    sources: List<Source>,
    onClickSources: (String) -> Unit,
    // KMK <--
    lazyListState: LazyListState,
    paddingValues: PaddingValues,
    onClickRename: (String) -> Unit,
    onClickDelete: (String) -> Unit,
) {
    LazyColumn(
        state = lazyListState,
        contentPadding = paddingValues,
        // KMK -->
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        // KMK <--
    ) {
        // KMK -->
        item(key = "source-category-hint") { SmallPageHint(stringResource(KMR.strings.groups_hint)) }
        // KMK <--
        items(categories, key = { "source-category-$it" }) { category ->
            SourceCategoryListItem(
                modifier = Modifier.animateItem()/* KMK --> */.widthIn(max = 720.dp)/* KMK <-- */,
                category = category,
                // KMK -->
                sources = sources.filter { category in it.categories },
                onClickSources = { onClickSources(category) },
                // KMK <--
                onRename = { onClickRename(category) },
                onDelete = { onClickDelete(category) },
            )
        }
    }
}
