package eu.kanade.presentation.browse

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.FilterList
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import eu.kanade.presentation.browse.components.SourceIcon
import eu.kanade.presentation.manga.components.MangaCover
import eu.kanade.tachiyomi.data.search.EggikuSearchHistory
import eu.kanade.tachiyomi.data.search.EggikuSourceHealth
import eu.kanade.tachiyomi.ui.browse.source.SourcesScreenModel
import eu.kanade.tachiyomi.ui.browse.source.browse.BrowseSourceScreenModel.Listing
import eu.kanade.tachiyomi.ui.browse.source.globalsearch.EggikuFindByPictureScreen
import eu.kanade.tachiyomi.ui.browse.source.globalsearch.GlobalSearchScreen
import eu.kanade.tachiyomi.util.system.LocaleHelper
import exh.recs.RecommendsScreen
import tachiyomi.domain.history.model.HistoryWithRelations
import tachiyomi.domain.history.repository.HistoryRepository
import tachiyomi.domain.source.model.Pin
import tachiyomi.domain.source.model.Source
import tachiyomi.i18n.MR
import tachiyomi.i18n.kmk.KMR
import tachiyomi.presentation.core.components.material.EggikuGui
import tachiyomi.presentation.core.components.material.eggikuInkLabel
import tachiyomi.presentation.core.components.material.glass
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.collectAsState
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get

// KMK -->

private enum class Speed { FAST, SLOW, DOWN, UNTESTED }

/** From the timings global search keeps for each source */
private fun speedOf(sourceId: Long): Speed {
    val health = EggikuSourceHealth.get(sourceId)
    return when {
        health.failuresInARow >= EggikuSourceHealth.FAILS_TO_SKIP -> Speed.DOWN
        health.samples == 0 -> Speed.UNTESTED
        health.avgMs <= EggikuSourceHealth.FAST_MS -> Speed.FAST
        else -> Speed.SLOW
    }
}

@Composable
private fun Speed.label(): String = when (this) {
    Speed.FAST -> stringResource(KMR.strings.gui_speed_fast)
    Speed.SLOW -> stringResource(KMR.strings.gui_speed_slow)
    Speed.DOWN -> stringResource(KMR.strings.gui_speed_down)
    Speed.UNTESTED -> stringResource(KMR.strings.gui_speed_untested)
}

@Composable
private fun Speed.color(): Color = when (this) {
    Speed.FAST -> Color(0xFF3FA66B)
    Speed.SLOW -> Color(0xFFD9A400)
    Speed.DOWN -> MaterialTheme.colorScheme.error
    Speed.UNTESTED -> MaterialTheme.colorScheme.onSurfaceVariant
}

private data class SourceGroup(val title: String?, val sources: List<Source>)

private fun groups(items: List<SourceUiModel>, languageName: (SourceUiModel.Header) -> String): List<SourceGroup> {
    val out = mutableListOf<SourceGroup>()
    var title: String? = null
    var current = mutableListOf<Source>()
    items.forEach { model ->
        when (model) {
            is SourceUiModel.Header -> {
                if (current.isNotEmpty() || title != null) out += SourceGroup(title, current)
                title = languageName(model)
                current = mutableListOf()
            }
            is SourceUiModel.Item -> current += model.source
        }
    }
    if (current.isNotEmpty()) out += SourceGroup(title, current)
    return out.filter { it.sources.isNotEmpty() }
}

/**
 * Browse > Sources for the GUIs: one big search bar for every source (with find by picture), your
 * saved and recent searches, "more like" what you read last, then your sources in the GUI's style:
 * glass tiles (Floating Islands), a table (Midnight Ink) or a frosted panel (Aurora).
 */
@Composable
fun EggikuGuiSources(
    gui: EggikuGui,
    state: SourcesScreenModel.State,
    contentPadding: PaddingValues,
    onClickItem: (Source, Listing) -> Unit,
    onClickPin: (Source) -> Unit,
    onLongClickItem: (Source) -> Unit,
    onChangeSearchQuery: (String?) -> Unit,
) {
    val navigator = LocalNavigator.currentOrThrow
    val context = LocalContext.current
    val saved by EggikuSearchHistory.savedPref().collectAsState()
    val recent by EggikuSearchHistory.recentPref().collectAsState()
    val searches = remember(saved, recent) {
        (EggikuSearchHistory.parse(saved) + EggikuSearchHistory.parse(recent)).distinct().take(8)
    }
    val lastRead by produceState<HistoryWithRelations?>(initialValue = null) {
        value = runCatching { Injekt.get<HistoryRepository>().getLastHistory() }.getOrNull()
    }
    var filterOpen by rememberSaveable { mutableStateOf(!state.searchQuery.isNullOrEmpty()) }
    val sourceGroups = remember(state.items) {
        groups(state.items) { header ->
            if (header.isCategory) header.language else LocaleHelper.getSourceDisplayName(header.language, context)
        }
    }
    val ink = gui == EggikuGui.MIDNIGHT_INK
    val side = if (ink) 22.dp else 16.dp

    LazyColumn(
        contentPadding = contentPadding,
        modifier = Modifier.fillMaxSize(),
    ) {
        item(key = "gui-search") {
            GuiSearchBar(
                gui = gui,
                onSearch = { navigator.push(GlobalSearchScreen()) },
                onPicture = { navigator.push(EggikuFindByPictureScreen()) },
            )
        }
        if (searches.isNotEmpty()) {
            item(key = "gui-searches") {
                Column(modifier = Modifier.padding(top = 18.dp)) {
                    SectionTitle(gui, stringResource(KMR.strings.gui_saved_searches))
                    if (ink) {
                        searches.take(4).forEach { query ->
                            InkLine(onClick = { navigator.push(GlobalSearchScreen(query)) }) {
                                Text(
                                    text = query,
                                    fontFamily = FontFamily.Serif,
                                    fontSize = 18.sp,
                                    modifier = Modifier.weight(1f),
                                )
                                Text("→", color = MaterialTheme.colorScheme.primary)
                            }
                        }
                    } else {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier
                                .horizontalScroll(rememberScrollState())
                                .padding(horizontal = side),
                        ) {
                            searches.forEach { query ->
                                Text(
                                    text = query,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier
                                        .glass(shape = CircleShape)
                                        .clip(CircleShape)
                                        .clickable { navigator.push(GlobalSearchScreen(query)) }
                                        .padding(horizontal = 14.dp, vertical = 9.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
        lastRead?.let { last ->
            item(key = "gui-more-like") {
                MoreLike(
                    gui = gui,
                    last = last,
                    onClick = {
                        navigator.push(
                            RecommendsScreen(RecommendsScreen.Args.SingleSourceManga(last.mangaId, last.coverData.sourceId)),
                        )
                    },
                )
            }
        }
        item(key = "gui-sources-head") {
            Column(modifier = Modifier.padding(top = 18.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(end = 8.dp)) {
                    Box(modifier = Modifier.weight(1f)) {
                        SectionTitle(gui, stringResource(MR.strings.label_sources))
                    }
                    IconButton(
                        onClick = {
                            filterOpen = !filterOpen
                            if (!filterOpen) onChangeSearchQuery(null)
                        },
                    ) {
                        Icon(
                            imageVector = if (filterOpen) Icons.Outlined.Close else Icons.Outlined.FilterList,
                            contentDescription = stringResource(KMR.strings.action_search_for_source),
                        )
                    }
                }
                if (filterOpen) {
                    SourceFilterField(
                        query = state.searchQuery.orEmpty(),
                        onChange = onChangeSearchQuery,
                        modifier = Modifier.padding(horizontal = side, vertical = 4.dp),
                    )
                }
                if (ink) {
                    Row(modifier = Modifier.padding(horizontal = side, vertical = 6.dp)) {
                        val style = eggikuInkLabel(MaterialTheme.typography.labelSmall)
                        val muted = MaterialTheme.colorScheme.onSurfaceVariant
                        Text(stringResource(KMR.strings.gui_col_source).uppercase(), style = style, color = muted, modifier = Modifier.weight(1f))
                        Text(stringResource(KMR.strings.gui_col_speed).uppercase(), style = style, color = muted)
                    }
                    HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.onBackground, modifier = Modifier.padding(horizontal = side))
                }
            }
        }
        sourceGroups.forEachIndexed { groupIndex, group ->
            group.title?.let { title ->
                item(key = "gui-group-$groupIndex") {
                    Text(
                        text = if (ink) title.uppercase() else title,
                        style = if (ink) eggikuInkLabel(MaterialTheme.typography.labelSmall) else MaterialTheme.typography.titleSmall,
                        fontWeight = if (ink) null else FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(start = side, end = side, top = 14.dp, bottom = 6.dp),
                    )
                }
            }
            when (gui) {
                EggikuGui.FLOATING_ISLANDS -> group.sources.chunked(2).forEachIndexed { row, pair ->
                    item(key = "gui-tiles-$groupIndex-$row") {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.padding(horizontal = side, vertical = 5.dp),
                        ) {
                            pair.forEach { source ->
                                IslandsSourceTile(
                                    source = source,
                                    showLatest = state.showLatest,
                                    onClickItem = onClickItem,
                                    onLongClick = { onLongClickItem(source) },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            if (pair.size == 1) Spacer(Modifier.weight(1f))
                        }
                    }
                }
                EggikuGui.MIDNIGHT_INK -> group.sources.forEach { source ->
                    item(key = "gui-src-${source.key()}") {
                        InkSourceRow(
                            source = source,
                            showLatest = state.showLatest,
                            onClickItem = onClickItem,
                            onLongClick = { onLongClickItem(source) },
                        )
                    }
                }
                else -> item(key = "gui-panel-$groupIndex") {
                    Column(
                        modifier = Modifier
                            .padding(horizontal = side, vertical = 4.dp)
                            .fillMaxWidth()
                            .glass(shape = RoundedCornerShape(26.dp)),
                    ) {
                        group.sources.forEachIndexed { index, source ->
                            AuroraSourceRow(
                                source = source,
                                showLatest = state.showLatest,
                                showPin = state.showPin,
                                onClickItem = onClickItem,
                                onClickPin = { onClickPin(source) },
                                onLongClick = { onLongClickItem(source) },
                            )
                            if (index < group.sources.lastIndex) {
                                HorizontalDivider(
                                    thickness = 0.5.dp,
                                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.1f),
                                    modifier = Modifier.padding(start = 70.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
        item(key = "gui-bottom") { Spacer(Modifier.height(16.dp)) }
    }
}

@Composable
private fun SectionTitle(gui: EggikuGui, text: String) {
    if (gui == EggikuGui.MIDNIGHT_INK) {
        Text(
            text = text.uppercase(),
            style = eggikuInkLabel(MaterialTheme.typography.labelSmall),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 22.dp, vertical = 8.dp),
        )
    } else {
        Text(
            text = text,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.ExtraBold,
            modifier = Modifier.padding(horizontal = 18.dp, vertical = 8.dp),
        )
    }
}

@Composable
private fun InkLine(onClick: () -> Unit, content: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 22.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(vertical = 11.dp),
            content = content,
        )
        HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.16f))
    }
}

/** The big "search every source" bar: a glass capsule, or an underline for Midnight Ink */
@Composable
private fun GuiSearchBar(gui: EggikuGui, onSearch: () -> Unit, onPicture: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val hint = stringResource(KMR.strings.gui_search_everything)
    if (gui == EggikuGui.MIDNIGHT_INK) {
        Column(modifier = Modifier.padding(horizontal = 22.dp, vertical = 8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = hint,
                    fontFamily = FontFamily.Serif,
                    fontStyle = FontStyle.Italic,
                    fontSize = 18.sp,
                    color = colors.onSurfaceVariant,
                    modifier = Modifier
                        .weight(1f)
                        .clickable(onClick = onSearch)
                        .padding(vertical = 12.dp),
                )
                IconButton(onClick = onPicture) {
                    Icon(Icons.Outlined.CameraAlt, contentDescription = stringResource(KMR.strings.gui_find_by_picture))
                }
            }
            HorizontalDivider(thickness = 1.dp, color = colors.onBackground)
        }
        return
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .fillMaxWidth()
            .height(56.dp)
            .glass(shape = CircleShape)
            .clip(CircleShape)
            .clickable(onClick = onSearch)
            .padding(start = 18.dp, end = 6.dp),
    ) {
        Icon(Icons.Outlined.Search, contentDescription = null, tint = colors.onSurfaceVariant)
        Text(
            text = hint,
            style = MaterialTheme.typography.bodyLarge,
            color = colors.onSurfaceVariant,
            modifier = Modifier
                .weight(1f)
                .padding(start = 10.dp),
        )
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(44.dp)
                .clip(CircleShape)
                .background(if (gui == EggikuGui.AURORA) colors.onBackground else colors.primary)
                .clickable(onClick = onPicture),
        ) {
            Icon(
                Icons.Outlined.CameraAlt,
                contentDescription = stringResource(KMR.strings.gui_find_by_picture),
                tint = if (gui == EggikuGui.AURORA) colors.background else colors.onPrimary,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@Composable
private fun SourceFilterField(query: String, onChange: (String?) -> Unit, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    BasicTextField(
        value = query,
        onValueChange = { onChange(it) },
        singleLine = true,
        textStyle = MaterialTheme.typography.bodyLarge.copy(color = colors.onSurface),
        cursorBrush = SolidColor(colors.primary),
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(colors.onSurface.copy(alpha = 0.06f))
            .padding(horizontal = 14.dp, vertical = 12.dp),
        decorationBox = { inner ->
            if (query.isEmpty()) {
                Text(
                    text = stringResource(KMR.strings.action_search_for_source),
                    style = MaterialTheme.typography.bodyLarge,
                    color = colors.onSurfaceVariant,
                )
            }
            inner()
        },
    )
}

/** "More like" the series you read last: opens recommendations for it */
@Composable
private fun MoreLike(gui: EggikuGui, last: HistoryWithRelations, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val title = stringResource(KMR.strings.gui_more_like, last.title)
    if (gui == EggikuGui.MIDNIGHT_INK) {
        Column(modifier = Modifier.padding(top = 18.dp)) {
            SectionTitle(gui, stringResource(KMR.strings.gui_discover))
            InkLine(onClick = onClick) {
                Text(
                    text = title,
                    fontFamily = FontFamily.Serif,
                    fontSize = 18.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Text("→", color = colors.primary)
            }
        }
        return
    }
    Column(modifier = Modifier.padding(top = 18.dp)) {
        SectionTitle(gui, stringResource(KMR.strings.gui_discover))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier
                .padding(horizontal = 16.dp)
                .fillMaxWidth()
                .glass(shape = RoundedCornerShape(24.dp))
                .clip(RoundedCornerShape(24.dp))
                .clickable(onClick = onClick)
                .padding(10.dp),
        ) {
            MangaCover.Book(
                data = last.coverData,
                contentDescription = last.title,
                modifier = Modifier
                    .width(if (gui == EggikuGui.AURORA) 72.dp else 54.dp)
                    .clip(RoundedCornerShape(12.dp)),
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = stringResource(KMR.strings.gui_more_like_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                )
            }
            Text("→", style = MaterialTheme.typography.titleMedium, color = colors.primary)
        }
    }
}

@Composable
private fun SpeedDot(speed: Speed) {
    Box(
        modifier = Modifier
            .size(8.dp)
            .clip(CircleShape)
            .background(speed.color()),
    )
}

/** Floating Islands: a source as a glass tile with its icon, name and speed */
@Composable
private fun IslandsSourceTile(
    source: Source,
    showLatest: Boolean,
    onClickItem: (Source, Listing) -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val speed = remember(source.id) { speedOf(source.id) }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = modifier
            .glass(shape = RoundedCornerShape(20.dp))
            .clip(RoundedCornerShape(20.dp))
            .combinedClickable(onClick = { onClickItem(source, Listing.Popular) }, onLongClick = onLongClick)
            .padding(12.dp),
    ) {
        SourceIcon(source = source, modifier = Modifier.size(36.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = source.visualName,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                SpeedDot(speed)
                Text(
                    text = speed.label(),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (Pin.Pinned in source.pin) {
                    Icon(Icons.Filled.PushPin, contentDescription = null, modifier = Modifier.size(12.dp))
                }
            }
        }
        if (source.supportsLatest && showLatest) {
            Text(
                text = stringResource(MR.strings.latest),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .clip(CircleShape)
                    .clickable { onClickItem(source, Listing.Latest) }
                    .padding(4.dp),
            )
        }
    }
}

/** Midnight Ink: a source as a table row. Name, language and speed in small capitals */
@Composable
private fun InkSourceRow(
    source: Source,
    showLatest: Boolean,
    onClickItem: (Source, Listing) -> Unit,
    onLongClick: () -> Unit,
) {
    val speed = remember(source.id) { speedOf(source.id) }
    val label = eggikuInkLabel(MaterialTheme.typography.labelSmall)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(onClick = { onClickItem(source, Listing.Popular) }, onLongClick = onLongClick)
            .padding(horizontal = 22.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 11.dp)) {
            Text(
                text = source.visualName,
                style = MaterialTheme.typography.bodyLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            if (source.supportsLatest && showLatest) {
                Text(
                    text = stringResource(MR.strings.latest).uppercase(),
                    style = label,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .clickable { onClickItem(source, Listing.Latest) }
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                )
            }
            Text(text = speed.label().uppercase(), style = label, color = speed.color())
        }
        HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.16f))
    }
}

/** Aurora: a source in the frosted panel, its icon ringed in its speed's color */
@Composable
private fun AuroraSourceRow(
    source: Source,
    showLatest: Boolean,
    showPin: Boolean,
    onClickItem: (Source, Listing) -> Unit,
    onClickPin: () -> Unit,
    onLongClick: () -> Unit,
) {
    val speed = remember(source.id) { speedOf(source.id) }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(onClick = { onClickItem(source, Listing.Popular) }, onLongClick = onLongClick)
            .padding(horizontal = 14.dp, vertical = 10.dp),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(44.dp)
                .border(2.5.dp, speed.color(), CircleShape)
                .padding(5.dp)
                .clip(CircleShape),
        ) {
            SourceIcon(source = source, modifier = Modifier.fillMaxSize())
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = source.visualName,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = speed.label(),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (source.supportsLatest && showLatest) {
            Text(
                text = stringResource(MR.strings.latest),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f))
                    .clickable { onClickItem(source, Listing.Latest) }
                    .padding(horizontal = 12.dp, vertical = 6.dp),
            )
        }
        if (showPin && Pin.Pinned in source.pin) {
            IconButton(onClick = onClickPin) {
                Icon(Icons.Filled.PushPin, contentDescription = stringResource(MR.strings.action_unpin))
            }
        }
    }
}
// KMK <--
