package eu.kanade.presentation.watch

import androidx.activity.compose.BackHandler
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
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.vector.ImageVector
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
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cafe.adriel.voyager.core.model.rememberScreenModel
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import eu.kanade.presentation.util.Screen
import eu.kanade.tachiyomi.R
import eu.kanade.tachiyomi.data.watch.JfItem
import kotlinx.coroutines.launch
import tachiyomi.i18n.kmk.KMR
import tachiyomi.presentation.core.i18n.pluralStringResource
import tachiyomi.presentation.core.i18n.stringResource

// KMK -->
// EggFlix: tapping the button at the top of the library turns Eggiku into a streaming app for the
// user's own Jellyfin server, with its own look, bars and rows. The Eggiku button turns it back.

/** EggFlix's own colours: the same whatever Eggiku theme is on, like any streaming app */
internal object EggflixColors {
    val Background = Color(0xFF0A0806)
    val Surface = Color(0xFF17100A)
    val SurfaceHigh = Color(0xFF251A10)
    val Gold = Color(0xFFFFD98A)
    val GoldDeep = Color(0xFFE3A452)
    val OnGold = Color(0xFF2A1A10)
    val Text = Color(0xFFF7F2EA)
    val Muted = Color(0xFFB8AC9B)
    val Oculus = Color(0xFFC9D1FF)
}

internal val EggflixFont = FontFamily(Font(R.font.eggiku_nunito_bold, FontWeight.Bold))

private val EggflixScheme = darkColorScheme(
    primary = EggflixColors.Gold,
    onPrimary = EggflixColors.OnGold,
    primaryContainer = EggflixColors.SurfaceHigh,
    onPrimaryContainer = EggflixColors.Gold,
    secondary = EggflixColors.GoldDeep,
    onSecondary = EggflixColors.OnGold,
    secondaryContainer = EggflixColors.SurfaceHigh,
    onSecondaryContainer = EggflixColors.Gold,
    background = EggflixColors.Background,
    onBackground = EggflixColors.Text,
    surface = EggflixColors.Background,
    onSurface = EggflixColors.Text,
    surfaceVariant = EggflixColors.Surface,
    onSurfaceVariant = EggflixColors.Muted,
    surfaceContainerLowest = EggflixColors.Background,
    surfaceContainerLow = EggflixColors.Surface,
    surfaceContainer = EggflixColors.Surface,
    surfaceContainerHigh = EggflixColors.SurfaceHigh,
    surfaceContainerHighest = EggflixColors.SurfaceHigh,
    outline = Color(0xFF6E6152),
    outlineVariant = Color(0xFF3A2E22),
)

/** Everything inside looks like EggFlix: dark, with gold for what you can tap */
@Composable
fun EggflixTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = EggflixScheme,
        typography = MaterialTheme.typography,
        shapes = MaterialTheme.shapes,
        content = content,
    )
}

/** "EggFlix", with a little egg for the dot on the i */
@Composable
fun EggflixWordmark(size: TextUnit, modifier: Modifier = Modifier) {
    val label = stringResource(KMR.strings.eggflix_name)
    val style = TextStyle(fontFamily = EggflixFont, fontWeight = FontWeight.Bold, fontSize = size, lineHeight = size)
    Row(
        verticalAlignment = Alignment.Bottom,
        modifier = modifier.clearAndSetSemantics { contentDescription = label },
    ) {
        Text("Egg", style = style, color = EggflixColors.Text)
        Text("Fl", style = style, color = EggflixColors.Gold)
        Box(contentAlignment = Alignment.TopCenter) {
            Text("ı", style = style, color = EggflixColors.Gold)
            val egg = (size.value * 0.3f).dp
            EggShape(
                color = EggflixColors.Text,
                modifier = Modifier
                    .offset(y = -(size.value * 0.06f).dp)
                    .size(width = egg, height = egg * 1.2f),
            )
        }
        Text("x", style = style, color = EggflixColors.Gold)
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
            .border(BorderStroke(1.dp, EggflixColors.Gold.copy(alpha = 0.35f)), shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(40.dp)
                .background(EggflixColors.Gold, CircleShape),
        ) { Icon(Icons.Filled.PlayArrow, null, tint = EggflixColors.OnGold) }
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
        Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, null, tint = EggflixColors.Gold)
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
                    .background(EggflixColors.Background),
            ) {
                when (page) {
                    Page.HOME -> EggflixHome(
                        model = model,
                        padding = barsPadding,
                        onOpenOculus = { page = Page.OCULUS },
                    )
                    Page.MOVIES -> EggflixBrowse(types = "Movie", padding = barsPadding)
                    Page.SHOWS -> EggflixBrowse(types = "Series", padding = barsPadding)
                    Page.OCULUS -> EggflixOculus(model = model, padding = barsPadding, onBack = { page = Page.HOME })
                }

                // Top bar: the name, search, and the way back to manga
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.verticalGradient(
                                listOf(EggflixColors.Background.copy(alpha = 0.92f), EggflixColors.Background.copy(alpha = 0f)),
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
                        .background(Color(0xE6241C14))
                        .border(1.dp, EggflixColors.Gold.copy(alpha = 0.16f), CircleShape),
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
                .then(
                    if (selected) {
                        Modifier.background(
                            Brush.linearGradient(listOf(EggflixColors.GoldDeep, EggflixColors.Gold)),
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
                tint = if (selected) EggflixColors.OnGold else EggflixColors.Muted,
                modifier = Modifier.size(22.dp),
            )
        }
        Text(
            label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
            color = if (selected) Color.White else EggflixColors.Muted,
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
        color = if (filled) EggflixColors.OnGold else color,
        modifier = modifier
            .background(if (filled) color else Color.Black.copy(alpha = 0.6f), RoundedCornerShape(7.dp))
            .padding(horizontal = 6.dp, vertical = 1.dp),
    )
}

/** 4K stands out in gold; everything else is quieter */
internal fun resolutionColor(resolution: String): Color = when (resolution) {
    "4K" -> EggflixColors.Gold
    "1080p" -> Color.White
    else -> Color(0xFFC9C2B6)
}

/** Every movie or every show, newest first by default, loaded a page at a time. 3D movies stay out. */
@Composable
private fun EggflixBrowse(types: String, padding: PaddingValues) {
    val navigator = LocalNavigator.currentOrThrow
    val jellyfin = rememberJellyfin()
    val scope = rememberCoroutineScope()
    val items = remember(types) { mutableStateListOf<JfItem>() }
    var total by remember(types) { mutableStateOf(Int.MAX_VALUE) }
    var loading by remember(types) { mutableStateOf(false) }
    var sort by rememberSaveable(types) { mutableStateOf(BrowseSort.ADDED) }

    fun loadMore() {
        if (loading || items.size >= total) return
        loading = true
        scope.launch {
            runCatching {
                jellyfin.items(
                    parentId = null,
                    startIndex = items.size,
                    sortBy = sort.by,
                    sortOrder = sort.order,
                    types = types,
                    hide3D = true,
                )
            }
                .onSuccess { page ->
                    items.addAll(page.items.filter { new -> !new.is3D && items.none { old -> old.id == new.id } })
                    total = page.totalRecordCount
                    // A page that was all 3D still counts, so the next one gets asked for
                    if (page.items.isEmpty()) total = items.size
                }
                .onFailure { total = items.size }
            loading = false
        }
    }
    LaunchedEffect(types, sort) {
        items.clear()
        total = Int.MAX_VALUE
        loading = false
        loadMore()
    }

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
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    stringResource(if (types == "Movie") KMR.strings.eggflix_movies else KMR.strings.eggflix_shows),
                    style = MaterialTheme.typography.headlineSmall.copy(fontFamily = EggflixFont),
                    color = EggflixColors.Text,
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
            if (item.id == items.lastOrNull()?.id) LaunchedEffect(Unit) { loadMore() }
            WatchPosterCard(item, null, onClick = { navigator.push(EggikuWatchItemScreen(item.id)) })
        }
        if (loading) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    contentAlignment = Alignment.Center,
                ) { CircularProgressIndicator() }
            }
        } else if (items.isEmpty()) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Text(
                    stringResource(KMR.strings.eggflix_nothing),
                    color = EggflixColors.Muted,
                    modifier = Modifier.padding(16.dp),
                )
            }
        }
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
            containerColor = Color.White.copy(alpha = 0.08f),
            labelColor = EggflixColors.Text,
            selectedContainerColor = Color.White,
            selectedLabelColor = Color(0xFF1A120A),
        ),
        border = FilterChipDefaults.filterChipBorder(
            enabled = true,
            selected = selected,
            borderColor = Color.White.copy(alpha = 0.16f),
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
                        color = EggflixColors.Text,
                        modifier = Modifier.padding(start = 12.dp),
                    )
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .background(EggflixColors.Oculus.copy(alpha = 0.12f))
                        .border(1.dp, EggflixColors.Oculus.copy(alpha = 0.3f), RoundedCornerShape(20.dp))
                        .padding(14.dp),
                ) {
                    Icon(Icons.Outlined.Vrpano, null, tint = EggflixColors.Oculus, modifier = Modifier.size(24.dp))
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
                    Box(Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
                } else {
                    Text(stringResource(KMR.strings.eggflix_oculus_empty), color = EggflixColors.Muted, modifier = Modifier.padding(16.dp))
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
            .background(EggflixColors.Oculus.copy(alpha = 0.12f))
            .border(1.dp, EggflixColors.Oculus.copy(alpha = 0.32f), shape)
            .clickable(onClick = onClick)
            .padding(14.dp),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(44.dp)
                .background(EggflixColors.Oculus.copy(alpha = 0.22f), CircleShape),
        ) { Icon(Icons.Outlined.Vrpano, null, tint = EggflixColors.Oculus) }
        Column(
            Modifier
                .padding(start = 12.dp)
                .weight(1f),
        ) {
            Text(
                stringResource(KMR.strings.eggflix_oculus_title),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = EggflixColors.Text,
            )
            Text(
                pluralStringResource(KMR.plurals.eggflix_oculus_card, count, count),
                style = MaterialTheme.typography.bodySmall,
                color = Color(0xFFC9CDEB),
            )
        }
        Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, null, tint = EggflixColors.Oculus)
    }
}
// KMK <--
