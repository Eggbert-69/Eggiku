package eu.kanade.presentation.watch

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Sort
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import cafe.adriel.voyager.core.model.rememberScreenModel
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import eu.kanade.presentation.components.AppBar
import eu.kanade.presentation.components.EggikuLoaderJob
import eu.kanade.presentation.components.EggikuSpinningEgg
import eu.kanade.presentation.util.Screen
import eu.kanade.tachiyomi.data.watch.EggikuWatchPlayer
import eu.kanade.tachiyomi.data.watch.EggikuWatchPreferences
import eu.kanade.tachiyomi.data.watch.EggikuWatchStreams
import eu.kanade.tachiyomi.data.watch.JfItem
import eu.kanade.tachiyomi.data.watch.JfMediaStream
import eu.kanade.tachiyomi.data.watch.SeerrMedia
import eu.kanade.tachiyomi.data.watch.SeerrResult
import eu.kanade.tachiyomi.util.system.toast
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import tachiyomi.i18n.kmk.KMR
import tachiyomi.presentation.core.components.material.PullRefresh
import tachiyomi.presentation.core.components.material.Scaffold
import tachiyomi.presentation.core.components.material.glass
import tachiyomi.presentation.core.i18n.stringResource
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get
import tachiyomi.presentation.core.util.collectAsState as collectPrefAsState

// KMK -->

/** A movie or show page: play, resume, seasons and episodes */
class EggikuWatchItemScreen(private val itemId: String) : Screen() {

    // KMK -->
    // Opened from EggFlix, so it keeps EggFlix's look
    @Composable
    override fun Content() {
        EggflixTheme { Body() }
    }

    @Composable
    private fun Body() {
        // KMK <--
        val navigator = LocalNavigator.currentOrThrow
        val context = LocalContext.current
        val jellyfin = rememberJellyfin()
        val scope = rememberCoroutineScope()
        // Draw straight away from what the list already knew, then refresh in the background
        var item by remember { mutableStateOf(jellyfin.cachedItem(itemId)) }
        var error by remember { mutableStateOf<String?>(null) }
        var seasons by remember { mutableStateOf(jellyfin.cachedList("seasons:$itemId").orEmpty()) }
        var season by remember { mutableStateOf<String?>(null) }
        var episodes by remember { mutableStateOf<List<JfItem>>(emptyList()) }
        var next by remember { mutableStateOf<JfItem?>(null) }
        var children by remember { mutableStateOf<List<JfItem>>(emptyList()) }
        var reloadKey by remember(itemId) { mutableStateOf(0) }
        var seasonsLoaded by remember(itemId) { mutableStateOf(false) }

        // Fetch on first display and after playback closes. An activity recreated in landscape
        // can wait until the movie no longer covers this screen.
        LaunchedEffect(itemId) {
            EggikuWatchPlayer.mode.collect { mode ->
                if (mode == EggikuWatchPlayer.Mode.HIDDEN || (mode == EggikuWatchPlayer.Mode.MINI && reloadKey == 0)) {
                    reloadKey++
                }
            }
        }
        val request = reloadKey
        LaunchedEffect(itemId, request) {
            if (request == 0) return@LaunchedEffect
            error = null
            runCatching {
                val loaded = jellyfin.item(itemId)
                item = loaded
                when {
                    loaded.isSeries -> {
                        seasons = jellyfin.seasons(loaded.id)
                        val resume = runCatching { jellyfin.nextUp(limit = 1, seriesId = loaded.id).firstOrNull() }
                        ensureActive()
                        next = resume.getOrNull()
                        if (season == null) {
                            season = next?.seasonId ?: seasons.firstOrNull { it.userData?.played != true }?.id ?: seasons.firstOrNull()?.id
                        }
                        seasonsLoaded = true
                    }
                    loaded.isFolder -> children = jellyfin.items(loaded.id, limit = 200).items
                    else -> Unit
                }
            }.onFailure {
                ensureActive()
                error = it.message
            }
        }
        val selected = season
        val ready = seasonsLoaded || selected != null
        LaunchedEffect(selected, ready, request) {
            // Without a season id Jellyfin returns the entire series. Only do that for seasonless shows.
            if (!ready) return@LaunchedEffect
            val show = item?.takeIf { it.isSeries } ?: return@LaunchedEffect
            episodes = jellyfin.cachedList("episodes:${show.id}:$selected").orEmpty()
            val result = runCatching { jellyfin.episodes(show.id, selected) }
            ensureActive()
            result.onSuccess { episodes = it }
        }

        Scaffold(
            topBar = { scrollBehavior ->
                AppBar(title = item?.name.orEmpty(), navigateUp = navigator::pop, scrollBehavior = scrollBehavior)
            },
        ) { padding ->
            val shown = item
            if (shown == null) {
                Box(
                    Modifier
                        .padding(padding)
                        .fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    if (error != null) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(24.dp)) {
                            Text(stringResource(KMR.strings.watch_load_failed, error.orEmpty()), textAlign = TextAlign.Center)
                            TextButton(onClick = { reloadKey++ }) { Text(stringResource(KMR.strings.watch_retry)) }
                        }
                    } else {
                        EggikuSpinningEgg(EggikuLoaderJob.LOADING, size = 64.dp)
                    }
                }
                return@Scaffold
            }
            if (shown.isFolder) {
                PosterGrid(children, padding) { navigator.push(EggikuWatchItemScreen(it.id)) }
                return@Scaffold
            }
            LazyColumn(
                contentPadding = PaddingValues(bottom = padding.calculateBottomPadding() + 24.dp),
                modifier = Modifier.padding(top = padding.calculateTopPadding()),
            ) {
                item(key = "header") {
                    Header(
                        item = shown,
                        next = next,
                        // KMK -->
                        playTarget = if (shown.isSeries) next ?: episodes.firstOrNull() else shown,
                        // KMK <--
                        onPlay = { fromStart ->
                            val target = if (shown.isSeries) next ?: episodes.firstOrNull() else shown
                            if (target != null) EggikuWatchPlayer.play(context, target, fromStart = fromStart)
                        },
                        onToggleWatched = {
                            scope.launch {
                                runCatching { jellyfin.setPlayed(shown.id, shown.userData?.played != true) }
                                    .onFailure { context.toast(KMR.strings.watch_mark_failed) }
                                reloadKey++
                            }
                        },
                    )
                }
                if (shown.isSeries && seasons.isNotEmpty()) {
                    item(key = "seasons") {
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            items(seasons, key = { it.id }) { s ->
                                FilterChip(selected = s.id == season, onClick = { season = s.id }, label = { Text(s.name) })
                            }
                        }
                    }
                    items(episodes, key = { it.id }) { ep ->
                        EpisodeRow(
                            episode = ep,
                            isNext = ep.id == next?.id,
                            onClick = { EggikuWatchPlayer.play(context, ep) },
                            onToggleWatched = {
                                scope.launch {
                                    runCatching { jellyfin.setPlayed(ep.id, ep.userData?.played != true) }
                                        .onFailure { context.toast(KMR.strings.watch_mark_failed) }
                                    reloadKey++
                                }
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun Header(
    item: JfItem,
    next: JfItem?,
    // KMK -->
    playTarget: JfItem?,
    // KMK <--
    onPlay: (fromStart: Boolean) -> Unit,
    onToggleWatched: () -> Unit,
) {
    val jellyfin = rememberJellyfin()
    Column {
        Box(
            Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f),
        ) {
            WatchImage(jellyfin.wideUrl(item, 1200))
            Box(
                Modifier
                    .fillMaxSize()
                    .background(WatchScrim),
            )
            Row(
                verticalAlignment = Alignment.Bottom,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(16.dp),
            ) {
                Box(
                    Modifier
                        .width(84.dp)
                        .aspectRatio(2f / 3f)
                        .clip(RoundedCornerShape(10.dp)),
                ) {
                    WatchImage(jellyfin.posterUrl(item, 240))
                    if (item.is3D) Watch3DLabel()
                }
                Column(Modifier.padding(start = 12.dp)) {
                    Text(
                        item.name,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    val facts = listOfNotNull(
                        item.productionYear?.toString(),
                        item.officialRating,
                        formatRuntime(item.runtimeMs).takeIf { !item.isSeries },
                        item.communityRating?.let { "★ %.1f".format(it) },
                    ).joinToString(" · ")
                    Text(facts, style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.8f))
                }
            }
        }
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(16.dp),
        ) {
            val resuming = !item.isSeries && item.resumeMs > 0
            Button(onClick = { onPlay(false) }) {
                Icon(Icons.Filled.PlayArrow, null)
                Text(
                    when {
                        item.isSeries && next != null -> stringResource(KMR.strings.watch_play_episode, next.episodeTag ?: next.name)
                        resuming -> stringResource(KMR.strings.watch_resume)
                        else -> stringResource(KMR.strings.watch_play)
                    },
                    modifier = Modifier.padding(start = 4.dp),
                )
            }
            if (resuming) {
                OutlinedButton(onClick = { onPlay(true) }) {
                    Icon(Icons.Filled.Replay, null)
                    Text(stringResource(KMR.strings.watch_from_start), modifier = Modifier.padding(start = 4.dp))
                }
            }
            // KMK -->
            if (item.isPlayable) WatchDownloadButton(item)
            // KMK <--
            IconButton(onClick = onToggleWatched) {
                Icon(
                    if (item.userData?.played == true) Icons.Filled.CheckCircle else Icons.Outlined.CheckCircle,
                    stringResource(KMR.strings.watch_mark_watched),
                    tint = if (item.userData?.played == true) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        // KMK -->
        if (playTarget != null && playTarget.isPlayable) StreamPickers(playTarget)
        // KMK <--
        if (item.genres.isNotEmpty()) {
            Text(
                item.genres.take(4).joinToString(" · "),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(horizontal = 16.dp),
            )
        }
        item.overview?.let {
            Text(
                it,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            )
        }
    }
}

// KMK -->
/**
 * Audio and Subtitles for what Play starts, chosen before it starts. The pick is kept as a language,
 * so choosing the dub or turning subtitles off here carries over to every other show and movie.
 */
@Composable
private fun StreamPickers(target: JfItem) {
    val jellyfin = rememberJellyfin()
    val preferences = remember { Injekt.get<EggikuWatchPreferences>() }
    // Lists only carry a short version of each episode; the streams come with the full one
    val full by produceState(target.takeIf { it.mediaSources.isNotEmpty() }, target.id) {
        if (value == null) value = runCatching { jellyfin.item(target.id) }.getOrNull()
    }
    val streams = full?.mediaSources?.firstOrNull()?.mediaStreams.orEmpty()
    val audio = EggikuWatchStreams.audio(streams)
    val subtitles = EggikuWatchStreams.subtitles(streams)
    if (audio.isEmpty() && subtitles.isEmpty()) return
    val audioLanguage by preferences.audioLanguage().collectPrefAsState()
    val subtitleChoice by preferences.subtitleChoice().collectPrefAsState()
    val pickedAudio = EggikuWatchStreams.pickAudio(streams, audioLanguage)
    val pickedSubtitle = EggikuWatchStreams.pickSubtitle(streams, subtitleChoice)
    val off = stringResource(KMR.strings.watch_subtitles_off)

    Column(Modifier.padding(horizontal = 16.dp)) {
        EggikuWatchStreams.video(streams)?.let { video ->
            StreamRow(stringResource(KMR.strings.watch_video), streamLabel(video), options = emptyList())
        }
        if (audio.isNotEmpty()) {
            StreamRow(
                label = stringResource(KMR.strings.watch_audio),
                current = pickedAudio?.let(::streamLabel).orEmpty(),
                options = audio.map { stream ->
                    streamLabel(stream) to { preferences.audioLanguage().set(EggikuWatchStreams.rememberedLanguage(stream)) }
                },
            )
        }
        if (subtitles.isNotEmpty()) {
            StreamRow(
                label = stringResource(KMR.strings.watch_subtitles),
                current = pickedSubtitle?.let(::streamLabel) ?: off,
                options = listOf(off to { preferences.subtitleChoice().set(EggikuWatchStreams.SUBTITLES_OFF) }) +
                    subtitles.map { stream ->
                        streamLabel(stream) to {
                            preferences.subtitleChoice().set(EggikuWatchStreams.rememberedLanguage(stream))
                        }
                    },
            )
        }
        Text(
            stringResource(KMR.strings.watch_streams_remembered),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(bottom = 4.dp),
        )
    }
}

private fun streamLabel(stream: JfMediaStream): String =
    stream.displayTitle ?: listOfNotNull(stream.language, stream.codec?.uppercase()).joinToString(" - ").ifEmpty { "#${stream.index}" }

/** "Audio:  Japanese - AAC - Stereo ▾"; a row without options is just shown */
@Composable
private fun StreamRow(label: String, current: String, options: List<Pair<String, () -> Unit>>) {
    var open by remember { mutableStateOf(false) }
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        Text(
            "$label:",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(76.dp),
        )
        if (options.isEmpty()) {
            Text(
                current,
                style = MaterialTheme.typography.bodySmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(vertical = 10.dp),
            )
            return@Row
        }
        Box {
            TextButton(onClick = { open = true }) {
                Text(current, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                Icon(Icons.Filled.ArrowDropDown, null)
            }
            DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
                options.forEach { (text, onPick) ->
                    DropdownMenuItem(
                        text = { Text(text) },
                        trailingIcon = if (text == current) {
                            { Icon(Icons.Filled.Check, null, tint = MaterialTheme.colorScheme.primary) }
                        } else {
                            null
                        },
                        onClick = {
                            onPick()
                            open = false
                        },
                    )
                }
            }
        }
    }
}
// KMK <--

@Composable
private fun EpisodeRow(episode: JfItem, isNext: Boolean, onClick: () -> Unit, onToggleWatched: () -> Unit) {
    val jellyfin = rememberJellyfin()
    val watched = episode.userData?.played == true
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .then(
                if (isNext) Modifier.background(MaterialTheme.colorScheme.primary.copy(alpha = 0.10f)) else Modifier,
            )
            .padding(horizontal = 16.dp, vertical = 8.dp),
    ) {
        Box(
            Modifier
                .width(132.dp)
                .aspectRatio(16f / 9f)
                .clip(RoundedCornerShape(8.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerHighest),
        ) {
            WatchImage(jellyfin.wideUrl(episode, 300))
            ProgressLine(episode.progress.takeIf { it in 0.01f..0.99f }, Modifier.align(Alignment.BottomCenter))
        }
        Column(
            Modifier
                .weight(1f)
                .padding(start = 12.dp),
        ) {
            Text(
                listOfNotNull(episode.indexNumber?.let { "$it." }, episode.name).joinToString(" "),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = if (isNext) FontWeight.Bold else FontWeight.Medium,
                color = if (watched) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            formatRuntime(episode.runtimeMs)?.let {
                Text(it, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        // KMK -->
        WatchDownloadButton(episode)
        // KMK <--
        IconButton(onClick = onToggleWatched) {
            Icon(
                if (watched) Icons.Filled.CheckCircle else Icons.Outlined.CheckCircle,
                stringResource(KMR.strings.watch_mark_watched),
                tint = if (watched) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun PosterGrid(
    items: List<JfItem>,
    padding: PaddingValues,
    footer: (@Composable () -> Unit)? = null,
    onEnd: () -> Unit = {},
    // KMK -->
    grid: LazyGridState = rememberLazyGridState(),
    extra: (androidx.compose.foundation.lazy.grid.LazyGridScope.() -> Unit)? = null,
    // KMK <--
    onClick: (JfItem) -> Unit,
) {
    LazyVerticalGrid(
        // KMK -->
        state = grid,
        // KMK <--
        columns = GridCells.Adaptive(112.dp),
        contentPadding = PaddingValues(
            start = 12.dp,
            end = 12.dp,
            top = padding.calculateTopPadding() + 8.dp,
            bottom = padding.calculateBottomPadding() + 24.dp,
        ),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        items(items, key = { it.id }) { item ->
            if (item.id == items.lastOrNull()?.id) LaunchedEffect(Unit) { onEnd() }
            WatchPosterCard(item, null, onClick = { onClick(item) })
        }
        // KMK -->
        extra?.invoke(this)
        // KMK <--
        if (footer != null) item(span = { GridItemSpan(maxLineSpan) }) { footer() }
    }
}

/** Everything in one library, sorted how you like, loaded a page at a time */
class EggikuWatchLibraryScreen(private val libraryId: String, private val name: String) : Screen() {

    // KMK -->
    // Opened from EggFlix, so it keeps EggFlix's look
    @Composable
    override fun Content() {
        EggflixTheme { Body() }
    }

    @Composable
    private fun Body() {
        // KMK <--
        val navigator = LocalNavigator.currentOrThrow
        val jellyfin = rememberJellyfin()
        val model = rememberScreenModel { WatchPagesModel() }
        var sort by rememberSaveable { mutableStateOf(Sort.NAME) }
        var sortMenu by remember { mutableStateOf(false) }
        val pages = rememberWatchPages(model.lists, libraryId, sort) { offset ->
            jellyfin.items(libraryId, startIndex = offset, sortBy = sort.by, sortOrder = sort.order, hide3D = true)
        }

        Scaffold(
            topBar = { scrollBehavior ->
                AppBar(
                    title = name,
                    navigateUp = navigator::pop,
                    actions = {
                        IconButton(onClick = { navigator.push(EggikuWatchSearchScreen()) }) {
                            Icon(Icons.Outlined.Search, stringResource(KMR.strings.watch_search))
                        }
                        Box {
                            IconButton(onClick = { sortMenu = true }) {
                                Icon(Icons.Outlined.Sort, stringResource(KMR.strings.watch_sort))
                            }
                            DropdownMenu(expanded = sortMenu, onDismissRequest = { sortMenu = false }) {
                                Sort.entries.forEach { option ->
                                    DropdownMenuItem(
                                        text = { Text(stringResource(option.label)) },
                                        onClick = {
                                            sort = option
                                            sortMenu = false
                                        },
                                    )
                                }
                            }
                        }
                    },
                    scrollBehavior = scrollBehavior,
                )
            },
        ) { padding ->
            PullRefresh(
                refreshing = pages.refreshing,
                enabled = true,
                onRefresh = pages::refresh,
                indicatorPadding = padding,
            ) {
                PosterGrid(
                    items = pages.items,
                    padding = padding,
                    grid = pages.grid,
                    footer = when {
                        pages.failed -> {
                            { PagesFailed(pages::retry) }
                        }
                        pages.loading && !pages.refreshing -> {
                            {
                                Box(
                                    Modifier
                                        .fillMaxWidth()
                                        .padding(16.dp),
                                    contentAlignment = Alignment.Center,
                                ) { EggikuSpinningEgg(EggikuLoaderJob.LOADING, size = 40.dp) }
                            }
                        }
                        else -> null
                    },
                    onEnd = pages::loadMore,
                    onClick = { navigator.push(EggikuWatchItemScreen(it.id)) },
                )
            }
        }
    }

    private enum class Sort(val by: String, val order: String, val label: dev.icerock.moko.resources.StringResource) {
        NAME("SortName", "Ascending", KMR.strings.watch_sort_name),
        ADDED("DateCreated,SortName", "Descending", KMR.strings.watch_sort_added),
        YEAR("ProductionYear,SortName", "Descending", KMR.strings.watch_sort_year),
        RATING("CommunityRating,SortName", "Descending", KMR.strings.watch_sort_rating),
    }
}

/** Search across movies, shows and episodes */
class EggikuWatchSearchScreen : Screen() {

    // KMK -->
    // Opened from EggFlix, so it keeps EggFlix's look
    @Composable
    override fun Content() {
        EggflixTheme { Body() }
    }

    @Composable
    private fun Body() {
        // KMK <--
        val navigator = LocalNavigator.currentOrThrow
        val context = LocalContext.current
        val jellyfin = rememberJellyfin()
        // Kept while a title is open on top, so going back lands on the same results
        var query by rememberSaveable { mutableStateOf("") }
        var results by remember { mutableStateOf(jellyfin.cachedList("search:${query.trim().lowercase()}").orEmpty()) }
        val grid = rememberLazyGridState()
        var searching by remember { mutableStateOf(false) }
        val focus = remember { FocusRequester() }
        val keyboard = LocalSoftwareKeyboardController.current

        // The keyboard comes up as soon as search opens, but not when coming back to results
        LaunchedEffect(Unit) {
            if (query.isNotBlank()) return@LaunchedEffect
            focus.requestFocus()
            keyboard?.show()
        }

        LaunchedEffect(query) {
            searching = false
            val term = query.trim()
            if (term.length < 2) {
                results = emptyList()
                return@LaunchedEffect
            }
            // Searched this before? Show it instantly
            jellyfin.cachedList("search:${term.lowercase()}")?.let {
                results = it
                return@LaunchedEffect
            }
            delay(200)
            searching = true
            val matches = runCatching { jellyfin.search(term) }.getOrDefault(emptyList())
            ensureActive()
            results = matches
            searching = false
        }

        // KMK -->
        // Things that aren't on the server yet, so they can be asked for. Only when the server has Seerr.
        val requests = rememberRequests()
        var canRequest by remember { mutableStateOf(false) }
        var askable by remember { mutableStateOf<List<SeerrResult>>(emptyList()) }
        val statuses = remember { mutableStateMapOf<String, Int>() }
        var opened by remember { mutableStateOf<SeerrResult?>(null) }
        LaunchedEffect(Unit) { canRequest = requests.isAvailable() }
        LaunchedEffect(query, canRequest) {
            val term = query.trim()
            if (!canRequest || term.length < 2) {
                askable = emptyList()
                return@LaunchedEffect
            }
            delay(450)
            val matches = runCatching { requests.search(term) }.getOrDefault(emptyList())
            ensureActive()
            askable = matches
                .filter { it.status != SeerrMedia.AVAILABLE }
        }
        opened?.let { result ->
            WatchRequestDialog(
                result = result,
                status = statuses[result.key] ?: result.status,
                onStatus = { statuses[result.key] = it },
                onDismiss = { opened = null },
            )
        }
        // KMK <--

        Scaffold(
            topBar = { scrollBehavior ->
                AppBar(title = stringResource(KMR.strings.watch_search), navigateUp = navigator::pop, scrollBehavior = scrollBehavior)
            },
        ) { padding ->
            Column(Modifier.padding(top = padding.calculateTopPadding())) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    singleLine = true,
                    leadingIcon = { Icon(Icons.Outlined.Search, null) },
                    placeholder = { Text(stringResource(KMR.strings.watch_search_hint)) },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { keyboard?.hide() }),
                    modifier = Modifier
                        .focusRequester(focus)
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                )
                if (searching) {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height(4.dp),
                    ) { androidx.compose.material3.LinearProgressIndicator(Modifier.fillMaxWidth()) }
                }
                PosterGrid(
                    items = results,
                    grid = grid,
                    padding = PaddingValues(bottom = padding.calculateBottomPadding()),
                    // KMK -->
                    extra = {
                        if (askable.isNotEmpty()) {
                            item(span = { GridItemSpan(maxLineSpan) }, key = "request-title") {
                                Column(Modifier.padding(top = if (results.isEmpty()) 0.dp else 12.dp)) {
                                    WatchSectionTitle(stringResource(KMR.strings.watch_request_section))
                                    Text(
                                        stringResource(KMR.strings.watch_request_hint),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                            items(askable, key = { "request-${it.key}" }) { result ->
                                WatchRequestCard(
                                    result = result,
                                    status = statuses[result.key] ?: result.status,
                                    onClick = { opened = result },
                                )
                            }
                        }
                    },
                    // KMK <--
                    onClick = {
                        if (it.isEpisode) EggikuWatchPlayer.play(context, it) else navigator.push(EggikuWatchItemScreen(it.id))
                    },
                )
            }
        }
    }
}

/** Watch settings: quality, intros, autoplay, picture-in-picture and the account */
@Composable
fun EggikuWatchSettingsDialog(onDismiss: () -> Unit) {
    val navigator = LocalNavigator.currentOrThrow
    val preferences = remember { Injekt.get<EggikuWatchPreferences>() }
    val jellyfin = rememberJellyfin()
    val scope = rememberCoroutineScope()
    val autoSkip by preferences.autoSkipIntro().collectPrefAsState()
    val autoPlay by preferences.autoPlayNext().collectPrefAsState()
    val pip by preferences.pictureInPicture().collectPrefAsState()
    val server by preferences.serverUrl().collectPrefAsState()
    val user by preferences.userName().collectPrefAsState()
    val bitrate by preferences.maxBitrate().collectPrefAsState()

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            modifier = Modifier.padding(12.dp).widthIn(max = 560.dp).fillMaxWidth(),
            shape = RoundedCornerShape(28.dp),
            color = EggflixColors.background,
        ) {
            Column(modifier = Modifier.padding(horizontal = 18.dp, vertical = 12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        stringResource(KMR.strings.fx_settings),
                        style = MaterialTheme.typography.headlineSmall,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(onClick = onDismiss) { Text(stringResource(KMR.strings.watch_done)) }
                }
                Column(
                    Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    val launch by preferences.startInEggflix().collectPrefAsState()
                    Surface(color = EggflixColors.surface, shape = RoundedCornerShape(20.dp)) {
                        Box(Modifier.padding(horizontal = 14.dp, vertical = 6.dp)) {
                            SwitchRow(stringResource(KMR.strings.fx_launch), launch) { preferences.startInEggflix().set(it) }
                        }
                    }
                    // KMK -->
                    OutlinedButton(
                        onClick = {
                            onDismiss()
                            navigator.push(EggikuWatchStatsScreen())
                        },
                    ) { Text(stringResource(KMR.strings.watch_stats)) }
                    // KMK <--
                    CinemaSettings(preferences)
                    Text(stringResource(KMR.strings.fx_playback), style = MaterialTheme.typography.titleMedium)
                    Text(
                        stringResource(KMR.strings.watch_signed_in_as, user, server),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .fillMaxWidth()
                            .glass(shape = RoundedCornerShape(12.dp))
                            .padding(10.dp),
                    )
                    SwitchRow(stringResource(KMR.strings.watch_auto_skip_intro), autoSkip) { preferences.autoSkipIntro().set(it) }
                    SwitchRow(stringResource(KMR.strings.watch_autoplay_next), autoPlay) { preferences.autoPlayNext().set(it) }
                    SwitchRow(stringResource(KMR.strings.watch_pip_setting), pip) { preferences.pictureInPicture().set(it) }
                    val wifiOnly by preferences.downloadOnWifiOnly().collectPrefAsState()
                    SwitchRow(stringResource(KMR.strings.watch_wifi_downloads), wifiOnly) { preferences.downloadOnWifiOnly().set(it) }
                    // KMK -->
                    if (LocalPretendPlus.current) {
                        val keepNext by preferences.keepNextDownloaded().collectPrefAsState()
                        val removeWatched by preferences.removeWatchedDownloads().collectPrefAsState()
                        Text(stringResource(KMR.strings.watch_keep_next), modifier = Modifier.padding(top = 4.dp))
                        Text(
                            stringResource(KMR.strings.watch_keep_next_hint),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            (0..3).forEach { count ->
                                EggflixChip(
                                    label = if (count == 0) stringResource(KMR.strings.watch_keep_next_off) else count.toString(),
                                    selected = keepNext == count,
                                    onClick = { preferences.keepNextDownloaded().set(count) },
                                )
                            }
                        }
                        SwitchRow(stringResource(KMR.strings.watch_remove_watched), removeWatched) { preferences.removeWatchedDownloads().set(it) }
                    }
                    // KMK <--
                    Text(
                        stringResource(
                            KMR.strings.watch_quality_now,
                            if (bitrate <= 0) stringResource(KMR.strings.watch_quality_original) else "${bitrate / 1_000_000.0} Mbps",
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(vertical = 4.dp),
                    )
                    // KMK -->
                    val admin by produceState(
                        eu.kanade.tachiyomi.data.watch.EggikuMissionControl.admin().get(),
                    ) { value = eu.kanade.tachiyomi.data.watch.EggikuMissionControl.refreshAdmin() }
                    if (admin || eu.kanade.tachiyomi.data.watch.EggikuMissionControl.isPaired) {
                        OutlinedButton(
                            onClick = {
                                onDismiss()
                                navigator.push(EggikuMissionControlScreen())
                            },
                        ) { Text(stringResource(KMR.strings.mc_open_server)) }
                    }
                    // KMK <--
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = {
                                onDismiss()
                                navigator.push(EggikuWatchSetupScreen())
                            },
                        ) { Text(stringResource(KMR.strings.watch_open_setup)) }
                        TextButton(
                            onClick = {
                                scope.launch {
                                    EggikuWatchPlayer.close()
                                    jellyfin.signOut()
                                    onDismiss()
                                }
                            },
                        ) { Text(stringResource(KMR.strings.watch_sign_out), color = MaterialTheme.colorScheme.error) }
                    }
                }
            }
        }
    }
}

@Composable
internal fun SwitchRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onChange(!checked) }
            .padding(vertical = 4.dp),
    ) {
        Text(label, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onChange, modifier = Modifier.size(width = 52.dp, height = 32.dp))
    }
}
// KMK <--
