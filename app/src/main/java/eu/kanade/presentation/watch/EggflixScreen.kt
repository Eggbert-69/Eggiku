package eu.kanade.presentation.watch

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Tv
import androidx.compose.material.icons.outlined.Vrpano
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cafe.adriel.voyager.core.model.rememberScreenModel
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import eu.kanade.presentation.components.EggikuLoaderJob
import eu.kanade.presentation.components.EggikuSpinningEgg
import eu.kanade.presentation.util.Screen
import eu.kanade.tachiyomi.R
import eu.kanade.tachiyomi.data.offline.EggikuOffline
import eu.kanade.tachiyomi.data.watch.EggikuWatchDownloads
import eu.kanade.tachiyomi.data.watch.EggikuWatchSpots
import kotlinx.coroutines.flow.filter
import tachiyomi.i18n.kmk.KMR
import tachiyomi.presentation.core.components.material.LocalEggikuMotion
import tachiyomi.presentation.core.components.material.PullRefresh
import tachiyomi.presentation.core.i18n.pluralStringResource
import tachiyomi.presentation.core.i18n.stringResource

// KMK -->
// EggFlix: tapping the button at the top of the library turns Eggiku into a streaming app for the
// user's own Jellyfin server, with its own look, bars and rows. The Eggiku button turns it back.

internal val EggflixFont = FontFamily(Font(R.font.eggiku_nunito_bold, FontWeight.Bold))

/** "EggFlix", with a little egg for the dot on the i */
@Composable
fun EggflixWordmark(size: TextUnit, modifier: Modifier = Modifier) {
    val label = stringResource(KMR.strings.eggflix_name)
    val style = TextStyle(fontFamily = EggflixFont, fontWeight = FontWeight.Bold, fontSize = size, lineHeight = size)
    Row(
        verticalAlignment = Alignment.Bottom,
        modifier = modifier.clearAndSetSemantics { contentDescription = label },
    ) {
        Text("Egg", style = style, color = EggflixColors.text)
        Text("Fl", style = style, color = EggflixColors.accent)
        Box(contentAlignment = Alignment.TopCenter) {
            Text("ı", style = style, color = EggflixColors.accent)
            val egg = (size.value * 0.3f).dp
            EggShape(
                color = EggflixColors.text,
                modifier = Modifier
                    .offset(y = -(size.value * 0.06f).dp)
                    .size(width = egg, height = egg * 1.2f),
            )
        }
        Text("x", style = style, color = EggflixColors.accent)
    }
}

@Composable
private fun EggShape(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val sx = size.width / 100f
        val sy = size.height / 120f
        val path = Path().apply {
            moveTo(50f * sx, 6f * sy)
            cubicTo(28f * sx, 6f * sy, 12f * sx, 44f * sy, 12f * sx, 72f * sy)
            arcTo(Rect(12f * sx, 34f * sy, 88f * sx, 110f * sy), 180f, -180f, false)
            cubicTo(88f * sx, 44f * sy, 72f * sx, 6f * sy, 50f * sx, 6f * sy)
            close()
        }
        drawPath(path, color)
    }
}

/** The way into EggFlix, at the top of the library */
@Composable
fun EggflixLibraryButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(22.dp)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .padding(horizontal = 16.dp, vertical = 6.dp)
            .widthIn(max = 720.dp)
            .fillMaxWidth()
            .height(64.dp)
            .clip(shape)
            .background(Brush.linearGradient(listOf(Color(0xFF2A1A10), Color(0xFF5C3418), Color(0xFFB8742E))))
            .border(BorderStroke(1.dp, EggflixColors.accent.copy(alpha = 0.35f)), shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(40.dp)
                .background(EggflixColors.accent, CircleShape),
        ) { Icon(Icons.Filled.PlayArrow, null, tint = EggflixColors.onAccent) }
        Column(
            Modifier
                .padding(start = 12.dp)
                .weight(1f),
        ) {
            EggflixWordmark(size = 20.sp)
            Text(
                stringResource(KMR.strings.eggflix_open_subtitle),
                style = MaterialTheme.typography.labelMedium,
                color = Color(0xFFF3DDBF),
            )
        }
        Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, null, tint = EggflixColors.accent)
    }
}

/** EggFlix mode: the whole screen, with its own top and bottom bars */
class EggflixScreen : Screen() {

    private enum class Page { HOME, MOVIES, SHOWS, OCULUS }

    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val model = rememberScreenModel { EggikuWatchHomeModel() }
        var page by rememberSaveable { mutableStateOf(Page.HOME) }
        var showSettings by remember { mutableStateOf(false) }
        BackHandler(enabled = page != Page.HOME) { page = Page.HOME }

        val top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
        val bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
        val barsPadding = PaddingValues(top = top + 64.dp, bottom = bottom + 96.dp)

        EggflixTheme {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(EggflixColors.background),
            ) {
                // KMK -->
                // Back online: tell the server what you watched without it, and fetch episodes that were waiting
                val context = LocalContext.current
                LaunchedEffect(Unit) {
                    EggikuOffline.online.filter { it }.collect {
                        EggikuWatchSpots.send(context)
                        EggikuWatchDownloads.catchUp(context)
                    }
                }
                // KMK <--
                // Each page keeps its scroll spot and sorting while you're on another one
                val pageStates = rememberSaveableStateHolder()
                val motion = LocalEggikuMotion.current
                AnimatedContent(
                    targetState = page,
                    transitionSpec = { fadeIn(motion.tween(200)) togetherWith fadeOut(motion.tween(140)) },
                    label = "eggflixPage",
                ) { current ->
                    pageStates.SaveableStateProvider(current) {
                        when (current) {
                            Page.HOME -> EggflixHome(
                                model = model,
                                padding = barsPadding,
                                onOpenOculus = { page = Page.OCULUS },
                            )
                            Page.MOVIES -> EggflixBrowse(model, types = "Movie", padding = barsPadding)
                            Page.SHOWS -> EggflixBrowse(model, types = "Series", padding = barsPadding)
                            Page.OCULUS -> EggflixOculus(model = model, padding = barsPadding, onBack = { page = Page.HOME })
                        }
                    }
                }

                // Top bar: the name, search, and the way back to manga
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.verticalGradient(
                                listOf(EggflixColors.background.copy(alpha = 0.92f), EggflixColors.background.copy(alpha = 0f)),
                            ),
                        )
                        .statusBarsPadding()
                        .padding(start = 16.dp, end = 12.dp, top = 8.dp, bottom = 12.dp),
                ) {
                    EggflixWordmark(size = 28.sp, modifier = Modifier.weight(1f))
                    RoundButton(Icons.Outlined.Search, stringResource(KMR.strings.watch_search)) {
                        navigator.push(EggikuWatchSearchScreen())
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .padding(start = 8.dp)
                            .height(44.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.35f))
                            .border(1.dp, Color.White.copy(alpha = 0.22f), CircleShape)
                            .clickable(onClickLabel = stringResource(KMR.strings.eggflix_back)) { navigator.pop() }
                            .padding(horizontal = 14.dp),
                    ) {
                        Icon(Icons.AutoMirrored.Outlined.MenuBook, null, tint = Color.White, modifier = Modifier.size(18.dp))
                        Text(
                            stringResource(KMR.strings.eggflix_eggiku),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            modifier = Modifier.padding(start = 6.dp),
                        )
                    }
                }

                // Bottom bar: a floating glass pill
                Row(
                    horizontalArrangement = Arrangement.SpaceAround,
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .padding(start = 16.dp, end = 16.dp, bottom = 12.dp)
                        .widthIn(max = 560.dp)
                        .fillMaxWidth()
                        .height(68.dp)
                        .clip(CircleShape)
                        .background(EggflixColors.raised.copy(alpha = 0.96f))
                        .border(1.dp, EggflixColors.accent.copy(alpha = 0.16f), CircleShape),
                ) {
                    NavItem(Icons.Outlined.Home, stringResource(KMR.strings.eggflix_home), page == Page.HOME || page == Page.OCULUS) {
                        page = Page.HOME
                    }
                    NavItem(Icons.Outlined.Movie, stringResource(KMR.strings.eggflix_movies), page == Page.MOVIES) {
                        page = Page.MOVIES
                    }
                    NavItem(Icons.Outlined.Tv, stringResource(KMR.strings.eggflix_shows), page == Page.SHOWS) {
                        page = Page.SHOWS
                    }
                    NavItem(Icons.Outlined.Download, stringResource(KMR.strings.watch_downloads), false) {
                        navigator.push(EggikuWatchDownloadsScreen())
                    }
                    NavItem(Icons.Outlined.Settings, stringResource(KMR.strings.eggflix_settings), false) {
                        showSettings = true
                    }
                }
            }
            if (showSettings) EggikuWatchSettingsDialog(onDismiss = { showSettings = false })
        }
    }
}

@Composable
private fun RoundButton(icon: ImageVector, label: String, onClick: () -> Unit) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(44.dp)
            .clip(CircleShape)
            .background(Color.Black.copy(alpha = 0.35f))
            .border(1.dp, Color.White.copy(alpha = 0.22f), CircleShape)
            .clickable(onClickLabel = label, onClick = onClick)
            .semantics { contentDescription = label },
    ) { Icon(icon, null, tint = Color.White, modifier = Modifier.size(20.dp)) }
}

@Composable
private fun NavItem(icon: ImageVector, label: String, selected: Boolean, onClick: () -> Unit) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .semantics {
                role = Role.Tab
                this.selected = selected
            }
            .padding(horizontal = 6.dp, vertical = 4.dp),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(width = 52.dp, height = 30.dp)
                .cinemaHalo(selected)
                .then(
                    if (selected) {
                        Modifier.background(
                            Brush.linearGradient(listOf(EggflixColors.gradientStart, EggflixColors.accent)),
                            CircleShape,
                        )
                    } else {
                        Modifier
                    },
                ),
        ) {
            Icon(
                icon,
                null,
                tint = if (selected) EggflixColors.onAccent else EggflixColors.muted,
                modifier = Modifier.size(22.dp),
            )
        }
        Text(
            label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
            color = if (selected) EggflixColors.text else EggflixColors.muted,
        )
    }
}

/** A small pill on a picture: "4K", "1080p", "3D SBS"… */
@Composable
fun EggflixBadge(text: String, color: Color, modifier: Modifier = Modifier, filled: Boolean = false) {
    Text(
        text,
        style = MaterialTheme.typography.labelSmall,
        fontWeight = FontWeight.Black,
        color = if (filled) EggflixColors.onAccent else color,
        modifier = modifier
            .background(if (filled) color else EggflixColors.background.copy(alpha = 0.9f), RoundedCornerShape(7.dp))
            .padding(horizontal = 6.dp, vertical = 1.dp),
    )
}

/** 4K stands out in gold; everything else is quieter */
@Composable
internal fun resolutionColor(resolution: String): Color = when (resolution) {
    "4K" -> EggflixColors.accent
    "1080p" -> EggflixColors.text
    else -> EggflixColors.muted
}

/** Every movie or every show, newest first by default, loaded a page at a time. 3D movies stay out. */
@Composable
private fun EggflixBrowse(model: EggikuWatchHomeModel, types: String, padding: PaddingValues) {
    val navigator = LocalNavigator.currentOrThrow
    val jellyfin = rememberJellyfin()
    var sort by rememberSaveable(types) { mutableStateOf(BrowseSort.ADDED) }
    val pages = rememberWatchPages(model.lists, types, sort) { offset ->
        jellyfin.items(
            parentId = null,
            startIndex = offset,
            sortBy = sort.by,
            sortOrder = sort.order,
            types = types,
            hide3D = true,
        )
    }
    val items = pages.items

    PullRefresh(
        refreshing = pages.refreshing,
        enabled = true,
        onRefresh = pages::refresh,
        indicatorPadding = PaddingValues(top = padding.calculateTopPadding()),
    ) {
        LazyVerticalGrid(
            state = pages.grid,
            columns = GridCells.Adaptive(112.dp),
            contentPadding = PaddingValues(
                start = 12.dp,
                end = 12.dp,
                top = padding.calculateTopPadding(),
                bottom = padding.calculateBottomPadding(),
            ),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        stringResource(if (types == "Movie") KMR.strings.eggflix_movies else KMR.strings.eggflix_shows),
                        style = MaterialTheme.typography.headlineSmall.copy(fontFamily = EggflixFont),
                        color = EggflixColors.text,
                        modifier = Modifier.padding(start = 4.dp),
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        BrowseSort.entries.forEach { option ->
                            EggflixChip(stringResource(option.label), sort == option) { sort = option }
                        }
                    }
                }
            }
            items(items, key = { it.id }) { item ->
                if (item.id == items.lastOrNull()?.id) LaunchedEffect(pages) { pages.loadMore() }
                WatchPosterCard(item, null, onClick = { navigator.push(EggikuWatchItemScreen(item.id)) })
            }
            if (pages.loading && !pages.refreshing) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        contentAlignment = Alignment.Center,
                    ) { EggikuSpinningEgg(EggikuLoaderJob.LOADING, size = 40.dp) }
                }
            } else if (pages.failed) {
                item(span = { GridItemSpan(maxLineSpan) }) { PagesFailed(pages::retry) }
            } else if (items.isEmpty() && !pages.loading) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    Text(
                        stringResource(KMR.strings.eggflix_nothing),
                        color = EggflixColors.muted,
                        modifier = Modifier.padding(16.dp),
                    )
                }
            }
        }
    }
}

/** A page of a list didn't arrive */
@Composable
internal fun PagesFailed(onRetry: () -> Unit) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
    ) {
        Text(stringResource(KMR.strings.watch_page_failed), color = EggflixColors.muted, textAlign = TextAlign.Center)
        TextButton(onClick = onRetry) { Text(stringResource(KMR.strings.watch_retry)) }
    }
}

private enum class BrowseSort(val by: String, val order: String, val label: dev.icerock.moko.resources.StringResource) {
    ADDED("DateCreated,SortName", "Descending", KMR.strings.watch_sort_added),
    NAME("SortName", "Ascending", KMR.strings.watch_sort_name),
    YEAR("ProductionYear,SortName", "Descending", KMR.strings.watch_sort_year),
    RATING("CommunityRating,SortName", "Descending", KMR.strings.watch_sort_rating),
}

@Composable
internal fun EggflixChip(label: String, selected: Boolean, onClick: () -> Unit) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(label, fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium) },
        shape = CircleShape,
        colors = FilterChipDefaults.filterChipColors(
            containerColor = EggflixColors.text.copy(alpha = 0.08f),
            labelColor = EggflixColors.text,
            selectedContainerColor = EggflixColors.accent,
            selectedLabelColor = EggflixColors.onAccent,
        ),
        border = FilterChipDefaults.filterChipBorder(
            enabled = true,
            selected = selected,
            borderColor = EggflixColors.text.copy(alpha = 0.16f),
            selectedBorderColor = Color.Transparent,
        ),
    )
}

/** For Oculus only: every 3D movie, kept out of the other rows */
@Composable
private fun EggflixOculus(model: EggikuWatchHomeModel, padding: PaddingValues, onBack: () -> Unit) {
    val navigator = LocalNavigator.currentOrThrow
    val state by model.state.collectAsState()
    var kind by rememberSaveable { mutableStateOf<String?>(null) }
    val kinds = remember(state.threeD) { state.threeD.mapNotNull { it.threeDKind }.distinct().sorted() }
    val shown = state.threeD.filter { kind == null || it.threeDKind == kind }

    LazyVerticalGrid(
        columns = GridCells.Adaptive(112.dp),
        contentPadding = PaddingValues(
            start = 12.dp,
            end = 12.dp,
            top = padding.calculateTopPadding(),
            bottom = padding.calculateBottomPadding(),
        ),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        item(span = { GridItemSpan(maxLineSpan) }) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    RoundButton(Icons.AutoMirrored.Outlined.ArrowBack, stringResource(KMR.strings.eggflix_home), onBack)
                    Text(
                        stringResource(KMR.strings.eggflix_oculus_title),
                        style = MaterialTheme.typography.headlineSmall.copy(fontFamily = EggflixFont),
                        color = EggflixColors.text,
                        modifier = Modifier.padding(start = 12.dp),
                    )
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .background(EggflixColors.oculus.copy(alpha = 0.12f))
                        .border(1.dp, EggflixColors.oculus.copy(alpha = 0.3f), RoundedCornerShape(20.dp))
                        .padding(14.dp),
                ) {
                    Icon(Icons.Outlined.Vrpano, null, tint = EggflixColors.oculus, modifier = Modifier.size(24.dp))
                    Text(
                        stringResource(KMR.strings.eggflix_oculus_info),
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFFDCDFFA),
                        modifier = Modifier.padding(start = 12.dp),
                    )
                }
                if (kinds.size > 1) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        EggflixChip(stringResource(KMR.strings.eggflix_all_3d), kind == null) { kind = null }
                        kinds.forEach { k ->
                            EggflixChip(threeDKindLabel(k), kind == k) { kind = k }
                        }
                    }
                }
            }
        }
        items(shown, key = { it.id }) { item ->
            WatchPosterCard(
                item,
                null,
                onClick = { navigator.push(EggikuWatchItemScreen(item.id)) },
                stamp3D = false,
            )
        }
        if (shown.isEmpty()) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                if (state.loading) {
                    Box(Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
                        EggikuSpinningEgg(EggikuLoaderJob.LOADING, size = 40.dp)
                    }
                } else {
                    Text(stringResource(KMR.strings.eggflix_oculus_empty), color = EggflixColors.muted, modifier = Modifier.padding(16.dp))
                }
            }
        }
    }
}

@Composable
internal fun threeDKindLabel(kind: String): String = when (kind) {
    "SBS" -> stringResource(KMR.strings.eggflix_sbs)
    "OU" -> stringResource(KMR.strings.eggflix_ou)
    else -> kind
}

/** The Oculus shelf's way in, at the bottom of the EggFlix home */
@Composable
internal fun EggflixOculusCard(count: Int, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(22.dp)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .padding(horizontal = 16.dp)
            .widthIn(max = 720.dp)
            .fillMaxWidth()
            .clip(shape)
            .background(EggflixColors.oculus.copy(alpha = 0.12f))
            .border(1.dp, EggflixColors.oculus.copy(alpha = 0.32f), shape)
            .clickable(onClick = onClick)
            .padding(14.dp),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(44.dp)
                .background(EggflixColors.oculus.copy(alpha = 0.22f), CircleShape),
        ) { Icon(Icons.Outlined.Vrpano, null, tint = EggflixColors.oculus) }
        Column(
            Modifier
                .padding(start = 12.dp)
                .weight(1f),
        ) {
            Text(
                stringResource(KMR.strings.eggflix_oculus_title),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = EggflixColors.text,
            )
            Text(
                pluralStringResource(KMR.plurals.eggflix_oculus_card, count, count),
                style = MaterialTheme.typography.bodySmall,
                color = Color(0xFFC9CDEB),
            )
        }
        Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, null, tint = EggflixColors.oculus)
    }
}
// KMK <--
