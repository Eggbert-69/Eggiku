package eu.kanade.presentation.watch

import android.os.SystemClock
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.LiveTv
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import cafe.adriel.voyager.core.model.StateScreenModel
import cafe.adriel.voyager.core.model.screenModelScope
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import eu.kanade.presentation.components.EggikuLoaderJob
import eu.kanade.presentation.components.EggikuSpinningEgg
import eu.kanade.presentation.theme.videoCoversApp
import eu.kanade.tachiyomi.data.watch.EggikuJellyfin
import eu.kanade.tachiyomi.data.watch.EggikuWatchPlayer
import eu.kanade.tachiyomi.data.watch.EggikuWatchPreferences
import eu.kanade.tachiyomi.data.watch.JfItem
import eu.kanade.tachiyomi.util.system.toast
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import tachiyomi.i18n.kmk.KMR
import tachiyomi.presentation.core.components.material.LocalEggikuMotion
import tachiyomi.presentation.core.components.material.PullRefresh
import tachiyomi.presentation.core.i18n.stringResource
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get
import androidx.compose.foundation.lazy.grid.items as gridItems
import tachiyomi.presentation.core.util.collectAsState as collectPrefAsState

// KMK -->

class EggikuWatchHomeModel(
    private val jellyfin: EggikuJellyfin = Injekt.get(),
) : StateScreenModel<EggikuWatchHomeModel.State>(State()) {

    @Immutable
    data class State(
        val loading: Boolean = true,
        val error: String? = null,
        /** The big swipeable preview at the top: what you're watching, then the newest movies and shows */
        val featured: List<JfItem> = emptyList(),
        val resume: List<JfItem> = emptyList(),
        val nextUp: List<JfItem> = emptyList(),
        val libraries: List<JfItem> = emptyList(),
        val latest: List<Pair<JfItem, List<JfItem>>> = emptyList(),
        /** The server's own home rows (Marvel, Holiday, Comedy…), when it has them */
        val serverRows: List<ServerRow> = emptyList(),
        /** 3D movies: only on the Oculus shelf, never in the rows above */
        val threeD: List<JfItem> = emptyList(),
    )

    @Immutable
    data class ServerRow(val key: String, val title: String, val items: List<JfItem>)

    private var loadJob: Job? = null

    /** The movie and show lists, kept while EggFlix is open */
    internal val lists = mutableMapOf<String, WatchPages>()
    private var loadedAt = 0L
    private var loadedFor = ""

    /** Loads the rows unless they're recent and nothing was watched since */
    fun loadIfStale(account: String) {
        val now = SystemClock.elapsedRealtime()
        val current = state.value
        val fresh = loadedFor == account && loadedAt > jellyfin.changedAt && now - loadedAt < FRESH_MS
        if (fresh && current.error == null && current.libraries.isNotEmpty()) return
        if (loadedFor != account) {
            loadedFor = account
            mutableState.value = State()
        }
        load()
    }

    fun load() {
        if (!jellyfin.isSignedIn) return
        val startedAt = SystemClock.elapsedRealtime()
        mutableState.update { it.copy(loading = true, error = null) }
        loadJob?.cancel()
        loadJob = screenModelScope.launch(Dispatchers.Default) {
            runCatching {
                // KMK -->
                // A child that fails must come back here, not crash the screen's scope
                coroutineScope {
                    // KMK <--
                    val resume = async { jellyfin.resume() }
                    val nextUp = async { jellyfin.nextUp() }
                    val sections = async { jellyfin.homeSections() }
                    val threeD = async { runCatching { jellyfin.threeD() }.getOrDefault(emptyList()) }
                    val newest = async { runCatching { jellyfin.latest(limit = 20) }.getOrDefault(emptyList()) }
                    val libraries = jellyfin.libraries().filter { it.collectionType == null || it.collectionType in VIDEO_TYPES }
                    val shown = sections.await()
                        ?.filter { it.section !in SKIPPED_SECTIONS && !it.section.startsWith("Discover") && !it.section.startsWith("Upcoming") }
                        .orEmpty()
                    val serverRows = shown.map { section ->
                        async {
                            val items = runCatching { jellyfin.homeSection(section) }.getOrDefault(emptyList())
                            ServerRow(
                                key = section.section + ":" + section.additionalData.orEmpty(),
                                title = section.displayText?.takeIf { it.isNotBlank() } ?: section.section,
                                items = items.filter { it.isPlayable || it.isSeries || it.type == "BoxSet" }.distinctBy { it.id },
                            )
                        }
                    }
                    // Servers without their own home rows get the "New in…" rows instead
                    val latest = if (shown.isEmpty()) {
                        libraries.map { lib -> async { lib to runCatching { jellyfin.latest(lib.id) }.getOrDefault(emptyList()) } }
                    } else {
                        emptyList()
                    }
                    val threeDItems = threeD.await()
                    val threeDIds = threeDItems.mapTo(HashSet()) { it.id }
                    fun List<JfItem>.flat() = filter { !it.is3D && it.id !in threeDIds }
                    val resumeItems = resume.await().flat()
                    val featured = (
                        resumeItems.take(1) +
                            newest.await().flat().filter { (it.type == "Movie" || it.isSeries) && it.backdropImageTags.isNotEmpty() }
                        )
                        .distinctBy { it.id }
                        .take(FEATURED)
                    State(
                        loading = false,
                        featured = featured,
                        resume = resumeItems,
                        nextUp = nextUp.await().flat(),
                        libraries = libraries,
                        latest = latest.map { it.await() }.map { (lib, items) -> lib to items.flat() }.filter { it.second.isNotEmpty() },
                        serverRows = serverRows.map { it.await() }
                            .map { it.copy(items = it.items.flat()) }
                            .filter { it.items.isNotEmpty() }
                            .distinctBy { it.key },
                        threeD = threeDItems,
                    )
                    // KMK -->
                }
                // KMK <--
            }
                .onSuccess { new ->
                    ensureActive()
                    loadedAt = startedAt
                    mutableState.value = new
                }
                .onFailure { e ->
                    ensureActive()
                    val code = (e as? EggikuJellyfin.JellyfinException)?.code
                    mutableState.update {
                        it.copy(loading = false, error = if (code == 401) SIGNED_OUT else e.message ?: e.javaClass.simpleName)
                    }
                }
        }
    }

    companion object {
        const val SIGNED_OUT = "401"
        private const val FEATURED = 6
        private const val FRESH_MS = 5 * 60_000L
        private val VIDEO_TYPES = setOf("movies", "tvshows", "boxsets", "homevideos", "mixed", "musicvideos")

        // Rows EggFlix already draws itself, or can't play (live TV)
        private val SKIPPED_SECTIONS = setOf(
            "ContinueWatching",
            "NextUp",
            "ContinueWatchingNextUp",
            "MyMedia",
            "LiveTV",
            "MyJellyseerrRequests",
        )
    }
}

/** EggFlix's home: a big preview to swipe through, then rows like any streaming app */
@Composable
fun EggflixHome(model: EggikuWatchHomeModel, padding: PaddingValues, onOpenOculus: () -> Unit) {
    val navigator = LocalNavigator.currentOrThrow
    val preferences = remember { Injekt.get<EggikuWatchPreferences>() }
    val token by preferences.accessToken().collectPrefAsState()
    val state by model.state.collectAsState()
    val mode by EggikuWatchPlayer.mode.collectAsState()
    val signedIn = token.isNotBlank()
    val context = LocalContext.current

    // Fresh rows when you come back from a video
    LaunchedEffect(token, mode) {
        val needsRows = mode == EggikuWatchPlayer.Mode.MINI && state.libraries.isEmpty()
        if (signedIn && (mode == EggikuWatchPlayer.Mode.HIDDEN || needsRows)) model.loadIfStale(token)
    }

    when {
        !signedIn -> Welcome(
            onSetup = { navigator.push(EggikuWatchSetupScreen()) },
            modifier = Modifier.padding(padding),
        )
        state.error == EggikuWatchHomeModel.SIGNED_OUT -> Message(
            text = stringResource(KMR.strings.watch_signed_out),
            button = stringResource(KMR.strings.watch_sign_in_again),
            onClick = { navigator.push(EggikuWatchSetupScreen()) },
            modifier = Modifier.padding(padding),
        )
        // Rows that already loaded stay up when a refresh fails
        state.error != null && state.libraries.isEmpty() -> Unreachable(
            error = state.error.orEmpty(),
            padding = padding,
            onRetry = model::load,
            onSetup = { navigator.push(EggikuWatchSetupScreen()) },
        )
        state.loading && state.libraries.isEmpty() -> Box(
            Modifier
                .padding(padding)
                .fillMaxSize(),
            contentAlignment = Alignment.Center,
        ) { EggikuSpinningEgg(EggikuLoaderJob.LOADING, size = 64.dp) }
        else -> {
            var pulled by remember { mutableStateOf(false) }
            LaunchedEffect(state.loading) { if (!state.loading) pulled = false }
            LaunchedEffect(state.error) { if (state.error != null) context.toast(KMR.strings.watch_page_failed) }
            PullRefresh(
                refreshing = pulled,
                enabled = true,
                onRefresh = {
                    pulled = true
                    model.load()
                },
                indicatorPadding = PaddingValues(top = padding.calculateTopPadding()),
            ) { HomeRows(state, padding, onOpenOculus) }
        }
    }
}

/** No connection to the server: whatever is saved on this phone comes first */
@Composable
private fun Unreachable(error: String, padding: PaddingValues, onRetry: () -> Unit, onSetup: () -> Unit) {
    val downloads = rememberWatchDownloads(finishedOnly = true).orEmpty()
    if (downloads.isEmpty()) {
        Message(
            text = stringResource(KMR.strings.watch_load_failed, error),
            button = stringResource(KMR.strings.watch_retry),
            onClick = onRetry,
            secondary = stringResource(KMR.strings.watch_open_setup),
            onSecondary = onSetup,
            modifier = Modifier.padding(padding),
        )
        return
    }
    LazyVerticalGrid(
        columns = GridCells.Adaptive(118.dp),
        contentPadding = PaddingValues(
            start = 12.dp,
            end = 12.dp,
            top = padding.calculateTopPadding(),
            bottom = padding.calculateBottomPadding(),
        ),
        modifier = Modifier.fillMaxSize(),
    ) {
        item(span = { GridItemSpan(maxLineSpan) }) {
            Column(Modifier.padding(horizontal = 6.dp, vertical = 8.dp)) {
                WatchSectionTitle(stringResource(KMR.strings.watch_offline_title)) {
                    TextButton(onClick = onRetry) { Text(stringResource(KMR.strings.watch_retry)) }
                }
                Text(stringResource(KMR.strings.watch_offline_body), color = EggflixColors.muted, style = MaterialTheme.typography.bodyMedium)
            }
        }
        gridItems(downloads, key = { it.id }) { WatchDownloadCard(it) }
    }
}

@Composable
private fun HomeRows(state: EggikuWatchHomeModel.State, padding: PaddingValues, onOpenOculus: () -> Unit) {
    val navigator = LocalNavigator.currentOrThrow
    val context = LocalContext.current
    fun open(item: JfItem) {
        when {
            item.isEpisode || (item.type == "Movie" && item.resumeMs > 0) -> EggikuWatchPlayer.play(context, item)
            else -> navigator.push(EggikuWatchItemScreen(item.id))
        }
    }

    LazyColumn(
        contentPadding = PaddingValues(bottom = padding.calculateBottomPadding()),
        verticalArrangement = Arrangement.spacedBy(20.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        if (state.featured.isNotEmpty()) {
            item(key = "hero") {
                Hero(
                    items = state.featured,
                    onPlay = { item ->
                        if (item.isPlayable) EggikuWatchPlayer.play(context, item) else navigator.push(EggikuWatchItemScreen(item.id))
                    },
                    onInfo = { navigator.push(EggikuWatchItemScreen(it.seriesId ?: it.id)) },
                )
            }
        } else {
            item(key = "top") { Spacer(Modifier.height(padding.calculateTopPadding())) }
        }
        if (state.resume.isNotEmpty()) {
            item(key = "resume") {
                Shelf(title = stringResource(KMR.strings.watch_continue_watching)) {
                    items(state.resume, key = { it.id }) { WatchWideCard(it, 200.dp, onClick = { open(it) }) }
                }
            }
        }
        if (state.nextUp.isNotEmpty()) {
            item(key = "nextup") {
                Shelf(title = stringResource(KMR.strings.watch_next_up)) {
                    items(state.nextUp, key = { it.id }) { WatchWideCard(it, 200.dp, onClick = { open(it) }) }
                }
            }
        }
        state.serverRows.forEach { row ->
            item(key = "server-${row.key}") {
                Shelf(title = row.title) {
                    items(row.items, key = { it.id }) { item ->
                        if (item.isEpisode) {
                            WatchWideCard(item, 200.dp, onClick = { open(item) })
                        } else {
                            WatchPosterCard(item, 116.dp, onClick = { open(item) })
                        }
                    }
                }
            }
        }
        state.latest.forEach { (lib, items) ->
            item(key = "latest-${lib.id}") {
                Shelf(
                    title = stringResource(KMR.strings.watch_new_in, lib.name),
                    onMore = { navigator.push(EggikuWatchLibraryScreen(lib.id, lib.name)) },
                ) {
                    items(items, key = { it.id }) { item ->
                        if (item.isEpisode) {
                            WatchWideCard(item, 200.dp, onClick = { open(item) })
                        } else {
                            WatchPosterCard(item, 116.dp, onClick = { open(item) })
                        }
                    }
                }
            }
        }
        if (state.libraries.size > 1) {
            item(key = "libraries") {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(state.libraries, key = { it.id }) { lib ->
                        EggflixChip(lib.name, selected = false) { navigator.push(EggikuWatchLibraryScreen(lib.id, lib.name)) }
                    }
                }
            }
        }
        if (state.threeD.isNotEmpty()) {
            item(key = "oculus") { EggflixOculusCard(count = state.threeD.size, onClick = onOpenOculus) }
        }
    }
}

/**
 * The big preview at the top. Swipe for the next one; it also moves on by itself and drifts slowly,
 * unless animations are off, the phone is saving battery or running hot.
 */
@Composable
private fun Hero(items: List<JfItem>, onPlay: (JfItem) -> Unit, onInfo: (JfItem) -> Unit) {
    val jellyfin = rememberJellyfin()
    val pager = rememberPagerState { items.size }
    val motion = LocalEggikuMotion.current
    val moving = !motion.still && !motion.reduceMotion && !videoCoversApp()
    if (moving && items.size > 1) {
        LaunchedEffect(pager.settledPage, items) {
            delay(HERO_SECONDS * 1000L)
            pager.animateScrollToPage((pager.settledPage + 1) % items.size)
        }
    }
    val drift = if (moving) {
        rememberInfiniteTransition(label = "hero").animateFloat(
            initialValue = 1f,
            targetValue = 1.08f,
            animationSpec = infiniteRepeatable(tween(HERO_SECONDS * 1000, easing = LinearEasing), RepeatMode.Reverse),
            label = "drift",
        )
    } else {
        null
    }

    Box(
        Modifier
            .fillMaxWidth()
            .height(540.dp),
    ) {
        HorizontalPager(state = pager, modifier = Modifier.fillMaxSize()) { page ->
            val item = items[page]
            Box(Modifier.fillMaxSize()) {
                WatchImage(
                    jellyfin.wideUrl(item, 1280),
                    modifier = Modifier.graphicsLayer {
                        scaleX = drift?.value ?: 1f
                        scaleY = scaleX
                    },
                )
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                0f to EggflixColors.background.copy(alpha = 0.55f),
                                0.25f to Color.Transparent,
                                0.55f to EggflixColors.background.copy(alpha = 0.66f),
                                1f to EggflixColors.background,
                            ),
                        ),
                )
                Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .widthIn(max = 720.dp)
                        .padding(start = 16.dp, end = 16.dp, bottom = 28.dp),
                ) {
                    if (item.resumeMs > 0) {
                        Text(
                            stringResource(KMR.strings.watch_continue).uppercase(),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = EggflixColors.accent,
                        )
                    }
                    Text(
                        if (item.isEpisode) item.seriesName ?: item.name else item.name,
                        style = MaterialTheme.typography.headlineLarge.merge(EggflixColors.headline),
                        color = EggflixColors.text,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        item.resolution?.let {
                            EggflixBadge(it, resolutionColor(it), filled = it == "4K")
                        }
                        val facts = listOfNotNull(
                            item.episodeTag,
                            item.productionYear?.toString(),
                            formatRuntime(item.runtimeMs).takeIf { !item.isSeries },
                            item.genres.firstOrNull(),
                        )
                        Text(
                            facts.joinToString(" · "),
                            style = MaterialTheme.typography.bodyMedium,
                            color = EggflixColors.text,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 4.dp)) {
                        Row(
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .weight(1f)
                                .height(46.dp)
                                .cinemaHalo(true)
                                .clip(CircleShape)
                                .background(Brush.horizontalGradient(listOf(EggflixColors.gradientStart, EggflixColors.accent)))
                                .clickable { onPlay(item) },
                        ) {
                            Icon(Icons.Filled.PlayArrow, null, tint = EggflixColors.onAccent)
                            Text(
                                stringResource(if (item.resumeMs > 0) KMR.strings.watch_resume else KMR.strings.watch_play),
                                fontWeight = FontWeight.Bold,
                                color = EggflixColors.onAccent,
                                modifier = Modifier.padding(start = 6.dp),
                            )
                        }
                        Row(
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .weight(1f)
                                .height(46.dp)
                                .clip(CircleShape)
                                .background(EggflixColors.text.copy(alpha = 0.14f))
                                .border(1.dp, EggflixColors.text.copy(alpha = 0.25f), CircleShape)
                                .clickable { onInfo(item) },
                        ) {
                            Icon(Icons.Outlined.Info, null, tint = EggflixColors.text, modifier = Modifier.size(20.dp))
                            Text(
                                stringResource(KMR.strings.eggflix_more_info),
                                fontWeight = FontWeight.Bold,
                                color = EggflixColors.text,
                                modifier = Modifier.padding(start = 6.dp),
                            )
                        }
                    }
                }
            }
        }
        if (items.size > 1) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 10.dp),
            ) {
                repeat(items.size) { index ->
                    val on = index == pager.currentPage
                    Box(
                        Modifier
                            .size(width = if (on) 18.dp else 6.dp, height = 6.dp)
                            .background(if (on) EggflixColors.accent else EggflixColors.text.copy(alpha = 0.35f), CircleShape),
                    )
                }
            }
        }
    }
}

private const val HERO_SECONDS = 8

@Composable
private fun Shelf(
    title: String,
    onMore: (() -> Unit)? = null,
    content: LazyListScope.() -> Unit,
) {
    Column {
        WatchSectionTitle(
            title,
            Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
        ) {
            if (onMore != null) {
                TextButton(onClick = onMore) { Text(stringResource(KMR.strings.watch_see_all)) }
            }
        }
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            content = content,
        )
    }
}

@Composable
private fun Welcome(onSetup: () -> Unit, modifier: Modifier = Modifier) {
    Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .padding(24.dp)
                .widthIn(max = 480.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(EggflixColors.surface)
                .border(1.dp, EggflixColors.accent.copy(alpha = 0.18f), RoundedCornerShape(24.dp))
                .padding(24.dp),
        ) {
            Icon(Icons.Outlined.LiveTv, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(56.dp))
            Text(
                stringResource(KMR.strings.watch_welcome_title),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
            )
            Text(
                stringResource(KMR.strings.watch_welcome_body),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(4.dp))
            Button(onClick = onSetup) { Text(stringResource(KMR.strings.watch_start_setup)) }
        }
    }
}

@Composable
private fun Message(
    text: String,
    button: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    secondary: String? = null,
    onSecondary: () -> Unit = {},
) {
    Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .padding(24.dp)
                .widthIn(max = 480.dp),
        ) {
            Text(text, textAlign = TextAlign.Center)
            Button(onClick = onClick) { Text(button) }
            if (secondary != null) OutlinedButton(onClick = onSecondary) { Text(secondary) }
        }
    }
}
// KMK <--
