package eu.kanade.tachiyomi.ui.stats

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.icerock.moko.resources.StringResource
import eu.kanade.presentation.components.EggikuGlyph
import eu.kanade.presentation.components.EggikuGlyphText
import eu.kanade.tachiyomi.data.achievements.EggikuTitles
import eu.kanade.tachiyomi.data.achievements.EggikuTitles.Group
import eu.kanade.tachiyomi.data.achievements.EggikuTitles.Rarity
import tachiyomi.core.common.util.lang.withIOContext
import tachiyomi.i18n.kmk.KMR
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.collectAsState as collectPrefAsState

// KMK -->

private val PillShape = RoundedCornerShape(50)

/** Text colour for a rarity: the rarity colour, lifted towards white so it reads on dark cards */
private fun Rarity.ink() = lerp(Color(color), Color.White, 0.45f)

/**
 * The title you wear, as a pill in its rarity colour. Epic and up glow, Mythic shimmers.
 * With nothing worn it asks you to pick one.
 */
@Composable
fun EggikuTitlePill(
    title: EggikuTitles.Title?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    contentColor: Color = LocalContentColor.current,
) {
    if (title == null) {
        Row(
            modifier = modifier
                .clip(PillShape)
                .border(1.dp, contentColor.copy(alpha = 0.5f), PillShape)
                .clickable(onClick = onClick)
                .padding(start = 10.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            EggikuGlyphText(
                emoji = "🏷",
                text = stringResource(KMR.strings.titles_pick),
                style = MaterialTheme.typography.labelLarge,
                color = contentColor,
                iconSize = 16.dp,
            )
            Icon(
                Icons.Outlined.KeyboardArrowDown,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(18.dp),
            )
        }
        return
    }
    TitleChip(title = title, onClick = onClick, modifier = modifier, arrow = true)
}

@Composable
private fun TitleChip(
    title: EggikuTitles.Title,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    arrow: Boolean = false,
    selected: Boolean = false,
    onLongClick: (() -> Unit)? = null,
    onLongClickLabel: String? = null,
) {
    val color = Color(title.rarity.color)
    val glow = title.rarity >= Rarity.EPIC
    val background = if (title.rarity == Rarity.MYTHIC) {
        val shimmer = rememberInfiniteTransition(label = "titleShimmer")
        val x by shimmer.animateFloat(
            initialValue = -1f,
            targetValue = 2f,
            animationSpec = infiniteRepeatable(tween(SHIMMER_MILLIS, easing = LinearEasing), RepeatMode.Restart),
            label = "titleShimmerX",
        )
        Brush.linearGradient(
            colors = listOf(color.copy(alpha = 0.18f), Color.White.copy(alpha = 0.38f), color.copy(alpha = 0.18f)),
            start = Offset(x * SHIMMER_WIDTH - SHIMMER_WIDTH / 2, 0f),
            end = Offset(x * SHIMMER_WIDTH + SHIMMER_WIDTH / 2, 0f),
        )
    } else {
        Brush.horizontalGradient(listOf(color.copy(alpha = 0.26f), color.copy(alpha = 0.1f)))
    }
    Row(
        modifier = modifier
            .then(if (glow) Modifier.shadow(10.dp, PillShape, ambientColor = color, spotColor = color) else Modifier)
            .clip(PillShape)
            .background(MaterialTheme.colorScheme.surfaceContainerHighest)
            .background(background)
            .border(if (selected) 2.dp else 1.dp, color.copy(alpha = if (selected) 1f else 0.7f), PillShape)
            .then(
                if (onLongClick == null) {
                    Modifier.clickable(onClick = onClick)
                } else {
                    Modifier.combinedClickable(
                        onClick = onClick,
                        onLongClick = onLongClick,
                        onLongClickLabel = onLongClickLabel,
                        hapticFeedbackEnabled = true,
                    )
                },
            )
            .padding(start = 8.dp, end = if (arrow) 6.dp else 10.dp, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        EggikuGlyph(
            emoji = title.emoji,
            size = 16.dp,
            tint = title.rarity.ink(),
            modifier = Modifier.padding(end = 5.dp),
        )
        Text(
            text = title.name,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            color = title.rarity.ink(),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (arrow) {
            Icon(
                Icons.Outlined.KeyboardArrowDown,
                contentDescription = null,
                tint = title.rarity.ink(),
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

/**
 * Your title with the picker right there: tap the pill, pick a title. Loads on its own, so it can
 * sit anywhere (the More tab card)
 */
@Composable
fun EggikuTitleSlot(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val wornKey by remember { EggikuTitles.wornPref() }.collectPrefAsState()
    var open by remember { mutableStateOf(false) }
    var version by remember { mutableIntStateOf(0) }
    val snapshot by produceState<EggikuTitles.Snapshot?>(null, wornKey, version) {
        value = withIOContext { EggikuTitles.snapshot(context) }
    }
    val current = snapshot ?: return
    EggikuTitlePill(
        title = current.worn,
        onClick = {
            version++
            open = true
        },
        modifier = modifier,
    )
    if (open) {
        EggikuTitlesSheet(
            snapshot = current,
            onWear = { key ->
                EggikuTitles.wornPref().set(key)
                open = false
            },
            onDismiss = { open = false },
        )
    }
}

private enum class Filter(val label: StringResource, val group: Group? = null) {
    ALL(KMR.strings.titles_filter_all),
    SERIES(KMR.strings.titles_group_series, Group.SERIES),
    GENRE(KMR.strings.titles_group_genre, Group.GENRE),
    FEAT(KMR.strings.titles_group_feat, Group.FEAT),
    RANK(KMR.strings.titles_group_rank, Group.RANK),
    SECRET(KMR.strings.titles_group_secret, Group.SECRET),
}

private val EggikuTitles.Title.isHidden: Boolean
    get() = !earned && (group == Group.SECRET || (group == Group.GENRE && rarity == Rarity.MYTHIC))

/** Pick which title to wear. Earned ones can be tapped; locked ones show how to get them */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EggikuTitlesSheet(snapshot: EggikuTitles.Snapshot, onWear: (String) -> Unit, onDismiss: () -> Unit) {
    var filter by rememberSaveable { mutableStateOf(Filter.ALL) }
    var query by rememberSaveable { mutableStateOf("") }
    val favoritesPref = remember { EggikuTitles.favoritesPref() }
    val favorites by favoritesPref.collectPrefAsState()
    val wornKey = snapshot.worn?.key
    fun shows(group: Group) = filter.group == null || filter.group == group
    fun toggleFavorite(key: String) {
        val pinned = favoritesPref.get()
        favoritesPref.set(if (key in pinned) pinned - key else pinned + key)
    }

    val byGroup = remember(snapshot.titles) { snapshot.titles.groupBy { it.group } }
    val pinnedTitles = remember(snapshot.titles, favorites) { snapshot.titles.filter { it.earned && it.key in favorites } }
    val searchIndex = remember(snapshot.titles) {
        snapshot.titles
            .filterNot { it.isHidden }
            .sortedWith(compareByDescending<EggikuTitles.Title> { it.earned }.thenByDescending { it.rarity })
            .map { title ->
                title to listOfNotNull(title.name, title.line, title.requirement).map(EggikuTitles::normalize)
            }
    }
    val matches = remember(searchIndex, query, filter) {
        val normalized = EggikuTitles.normalize(query)
        if (normalized.isEmpty()) {
            emptyList()
        } else {
            searchIndex.mapNotNull { (title, terms) ->
                title.takeIf { shows(title.group) && terms.any { normalized in it } }
            }
        }
    }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding(),
            contentPadding = PaddingValues(bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item(key = "head") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(KMR.strings.titles_sheet_title),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.ExtraBold,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = stringResource(KMR.strings.titles_count, snapshot.earnedCount, snapshot.titles.size),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            item(key = "search") {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    singleLine = true,
                    placeholder = { Text(stringResource(KMR.strings.titles_search_hint)) },
                    leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                    trailingIcon = {
                        if (query.isNotEmpty()) {
                            IconButton(onClick = { query = "" }) {
                                Icon(
                                    Icons.Outlined.Close,
                                    contentDescription = stringResource(KMR.strings.titles_search_clear),
                                )
                            }
                        }
                    },
                    shape = PillShape,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                )
            }
            item(key = "filters") {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    contentPadding = PaddingValues(horizontal = 16.dp),
                ) {
                    items(Filter.entries) { f ->
                        FilterChip(
                            selected = filter == f,
                            onClick = { filter = f },
                            label = { Text(stringResource(f.label)) },
                        )
                    }
                }
            }
            if (query.isNotBlank()) {
                if (matches.isEmpty()) {
                    item(key = "search-empty") { Hint(stringResource(KMR.strings.titles_search_empty)) }
                }
                items(matches, key = { it.key }) { title ->
                    TitleRow(title, wornKey, favorites, onWear, ::toggleFavorite)
                }
                return@LazyColumn
            }

            item(key = "rank-only") {
                TitleRow(
                    emoji = "🐣",
                    name = stringResource(KMR.strings.titles_show_rank),
                    line = null,
                    rarity = null,
                    earned = true,
                    worn = wornKey == null,
                    onClick = { onWear("") },
                )
            }

            if (pinnedTitles.isNotEmpty()) {
                item(key = "favorites-head") { SectionLabel(KMR.strings.titles_section_favorites) }
                items(pinnedTitles, key = { "favorite-${it.key}" }) { title ->
                    TitleRow(title, wornKey, favorites, onWear, ::toggleFavorite)
                }
            }

            if (shows(Group.SERIES)) {
                val earned = byGroup[Group.SERIES].orEmpty().filter { it.earned }.sortedByDescending { it.rarity }
                item(key = "series-head") { SectionLabel(KMR.strings.titles_section_series) }
                items(earned, key = { it.key }) { title ->
                    TitleRow(title, wornKey, favorites, onWear, ::toggleFavorite)
                }
                item(key = "series-more") {
                    Hint(
                        if (earned.isEmpty()) {
                            stringResource(KMR.strings.titles_series_none)
                        } else {
                            stringResource(KMR.strings.titles_series_more, snapshot.seriesTotal - earned.size)
                        },
                    )
                }
            }

            if (shows(Group.GENRE)) {
                item(key = "genre-head") { SectionLabel(KMR.strings.titles_section_genre) }
                item(key = "genre-pin-hint") { Hint(stringResource(KMR.strings.titles_genre_pin_hint)) }
                items(
                    snapshot.genres.sortedByDescending { it.finished },
                    key = { "genre-${it.genre.key}" },
                ) { progress ->
                    GenreCard(progress, wornKey, favorites, onWear, ::toggleFavorite)
                }
            }

            if (shows(Group.FEAT)) {
                item(key = "feat-head") { SectionLabel(KMR.strings.titles_group_feat) }
                items(byGroup[Group.FEAT].orEmpty().sortedByDescending { it.earned }, key = { it.key }) { title ->
                    TitleRow(title, wornKey, favorites, onWear, ::toggleFavorite)
                }
            }

            if (shows(Group.RANK)) {
                item(key = "rank-head") { SectionLabel(KMR.strings.titles_group_rank) }
                items(byGroup[Group.RANK].orEmpty().sortedByDescending { it.earned }, key = { it.key }) { title ->
                    TitleRow(title, wornKey, favorites, onWear, ::toggleFavorite)
                }
            }

            if (shows(Group.SECRET)) {
                item(key = "secret-head") { SectionLabel(KMR.strings.titles_group_secret) }
                items(byGroup[Group.SECRET].orEmpty().sortedByDescending { it.earned }, key = { it.key }) { title ->
                    if (title.earned) {
                        TitleRow(title, wornKey, favorites, onWear, ::toggleFavorite)
                    } else {
                        TitleRow(
                            emoji = "❓",
                            name = stringResource(KMR.strings.titles_hidden),
                            line = stringResource(KMR.strings.titles_secret_line),
                            rarity = null,
                            earned = false,
                            worn = false,
                            onClick = null,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SectionLabel(text: StringResource) {
    Text(
        text = stringResource(text).uppercase(),
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 12.dp),
    )
}

@Composable
private fun Hint(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = 20.dp),
    )
}

@Composable
private fun TitleRow(
    title: EggikuTitles.Title,
    wornKey: String?,
    favorites: Set<String>,
    onWear: (String) -> Unit,
    onToggleFavorite: (String) -> Unit,
) {
    TitleRow(
        emoji = title.emoji,
        name = title.name,
        line = title.requirement ?: title.line,
        rarity = title.rarity,
        earned = title.earned,
        worn = title.key == wornKey,
        onClick = { onWear(title.key) },
        pinned = title.key in favorites,
        onToggleFavorite = { onToggleFavorite(title.key) },
    )
}

@Composable
private fun TitleRow(
    emoji: String,
    name: String,
    line: String?,
    rarity: Rarity?,
    earned: Boolean,
    worn: Boolean,
    onClick: (() -> Unit)?,
    pinned: Boolean = false,
    onToggleFavorite: (() -> Unit)? = null,
) {
    val shape = RoundedCornerShape(16.dp)
    val accent = rarity?.let { Color(it.color) } ?: MaterialTheme.colorScheme.primary
    val pinAction = onToggleFavorite?.takeIf { earned }
    Row(
        modifier = Modifier
            .padding(horizontal = 16.dp)
            .fillMaxWidth()
            .alpha(if (earned) 1f else 0.5f)
            .clip(shape)
            .background(
                if (worn) accent.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surfaceContainerHigh,
            )
            .border(if (worn) 2.dp else 0.dp, if (worn) accent else Color.Transparent, shape)
            .then(if (earned && onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 14.dp, vertical = if (pinAction != null) 6.dp else 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        EggikuGlyph(
            emoji = emoji,
            size = 26.dp,
            tint = if (earned) accent else MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Column(Modifier.weight(1f)) {
            Text(
                text = name,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = if (earned && rarity != null) rarity.ink() else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (line != null) {
                Text(
                    text = if (rarity != null) "$line · ${stringResource(rarity.label())}" else line,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = if (earned) 2 else Int.MAX_VALUE,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (worn) {
            Icon(Icons.Outlined.Check, contentDescription = null, tint = accent)
        } else if (!earned) {
            EggikuGlyph(emoji = "🔒", size = 18.dp, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (pinAction != null) {
            IconButton(onClick = pinAction) {
                Icon(
                    imageVector = if (pinned) Icons.Filled.Star else Icons.Outlined.StarOutline,
                    contentDescription = stringResource(favoriteAction(pinned), name),
                    tint = if (pinned) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun GenreCard(
    progress: EggikuTitles.GenreProgress,
    wornKey: String?,
    favorites: Set<String>,
    onWear: (String) -> Unit,
    onToggleFavorite: (String) -> Unit,
) {
    val steps = EggikuTitles.GENRE_STEPS
    val earnedRanks = progress.titles.count { it.earned }
    val next = steps.getOrNull(earnedRanks)
    val previous = steps.getOrNull(earnedRanks - 1) ?: 0
    Column(
        modifier = Modifier
            .padding(horizontal = 16.dp)
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            EggikuGlyphText(
                emoji = progress.genre.emoji,
                text = progress.genre.name,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                iconTint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = if (next == null) {
                    stringResource(KMR.strings.titles_genre_maxed, progress.finished)
                } else {
                    stringResource(KMR.strings.titles_genre_progress, progress.finished, next - progress.finished)
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        LinearProgressIndicator(
            progress = {
                if (next == null) {
                    1f
                } else {
                    ((progress.finished - previous).toFloat() / (next - previous)).coerceIn(0f, 1f)
                }
            },
            modifier = Modifier.fillMaxWidth(),
            color = Color(progress.titles.getOrNull(earnedRanks)?.rarity?.color ?: Rarity.MYTHIC.color),
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            progress.titles.forEachIndexed { index, title ->
                if (title.earned) {
                    TitleChip(
                        title = title,
                        onClick = { onWear(title.key) },
                        selected = title.key == wornKey,
                        onLongClick = { onToggleFavorite(title.key) },
                        onLongClickLabel = stringResource(favoriteAction(title.key in favorites), title.name),
                    )
                } else {
                    val name = if (title.isHidden) stringResource(KMR.strings.titles_hidden) else title.name
                    Text(
                        text = "${steps[index]} · $name",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .clip(PillShape)
                            .border(1.dp, Color(title.rarity.color).copy(alpha = 0.4f), PillShape)
                            .padding(horizontal = 10.dp, vertical = 5.dp)
                            .alpha(0.7f),
                    )
                }
            }
        }
    }
}

private fun favoriteAction(pinned: Boolean) = if (pinned) KMR.strings.titles_favorite_remove else KMR.strings.titles_favorite_add

private fun Rarity.label(): StringResource = when (this) {
    Rarity.COMMON -> KMR.strings.titles_rarity_common
    Rarity.RARE -> KMR.strings.titles_rarity_rare
    Rarity.EPIC -> KMR.strings.titles_rarity_epic
    Rarity.LEGENDARY -> KMR.strings.titles_rarity_legendary
    Rarity.MYTHIC -> KMR.strings.titles_rarity_mythic
}

private const val SHIMMER_MILLIS = 2_200
private const val SHIMMER_WIDTH = 400f
// KMK <--
