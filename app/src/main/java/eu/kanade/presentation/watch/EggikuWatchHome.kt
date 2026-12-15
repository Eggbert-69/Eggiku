package eu.kanade.presentation.watch

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.LiveTv
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import cafe.adriel.voyager.core.model.StateScreenModel
import cafe.adriel.voyager.core.model.screenModelScope
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import eu.kanade.presentation.components.AppBar
import eu.kanade.presentation.components.AppBarActions
import eu.kanade.tachiyomi.data.watch.EggikuJellyfin
import eu.kanade.tachiyomi.data.watch.EggikuWatchPlayer
import eu.kanade.tachiyomi.data.watch.EggikuWatchPreferences
import eu.kanade.tachiyomi.data.watch.JfItem
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import tachiyomi.i18n.kmk.KMR
import tachiyomi.presentation.core.components.material.Scaffold
import tachiyomi.presentation.core.components.material.glass
import tachiyomi.presentation.core.i18n.stringResource
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get
import tachiyomi.presentation.core.util.collectAsState as collectPrefAsState

// KMK -->

class EggikuWatchHomeModel(
    private val jellyfin: EggikuJellyfin = Injekt.get(),
) : StateScreenModel<EggikuWatchHomeModel.State>(State()) {

    @Immutable
    data class State(
        val loading: Boolean = true,
        val error: String? = null,
        val resume: List<JfItem> = emptyList(),
        val nextUp: List<JfItem> = emptyList(),
        val libraries: List<JfItem> = emptyList(),
        val latest: List<Pair<JfItem, List<JfItem>>> = emptyList(),
        /** The server's own home rows (Marvel, Holiday, Comedy…), when it has them */
        val serverRows: List<ServerRow> = emptyList(),
    )

    @Immutable
    data class ServerRow(val key: String, val title: String, val items: List<JfItem>)

    fun load() {
        if (!jellyfin.isSignedIn) return
        mutableState.update { it.copy(loading = true, error = null) }
        screenModelScope.launch {
            runCatching {
                val resume = async { jellyfin.resume() }
                val nextUp = async { jellyfin.nextUp() }
                val sections = async { jellyfin.homeSections() }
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
                State(
                    loading = false,
                    resume = resume.await(),
                    nextUp = nextUp.await(),
                    libraries = libraries,
                    latest = latest.map { it.await() }.filter { it.second.isNotEmpty() },
                    serverRows = serverRows.map { it.await() }.filter { it.items.isNotEmpty() }.distinctBy { it.key },
                )
            }
                .onSuccess { new -> mutableState.value = new }
                .onFailure { e ->
                    val code = (e as? EggikuJellyfin.JellyfinException)?.code
                    mutableState.update {
                        it.copy(loading = false, error = if (code == 401) SIGNED_OUT else e.message ?: e.javaClass.simpleName)
                    }
                }
        }
    }

    companion object {
        const val SIGNED_OUT = "401"
        private val VIDEO_TYPES = setOf("movies", "tvshows", "boxsets", "homevideos", "mixed", "musicvideos")

        // Rows the Watch tab already draws itself, or can't play (live TV)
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

/** The Watch tab: what you're watching, what's next, and what's new on Eggflix */
@Composable
fun EggikuWatchHome(model: EggikuWatchHomeModel) {
    val navigator = LocalNavigator.currentOrThrow
    val preferences = remember { Injekt.get<EggikuWatchPreferences>() }
    val token by preferences.accessToken().collectPrefAsState()
    val serverName by preferences.serverName().collectPrefAsState()
    val state by model.state.collectAsState()
    val playing by EggikuWatchPlayer.now.collectAsState()
    var showSettings by remember { mutableStateOf(false) }
    val signedIn = token.isNotBlank()

    // Fresh rows when you come back from a video
    LaunchedEffect(token, playing == null) { if (signedIn) model.load() }

    Scaffold(
        topBar = { scrollBehavior ->
            AppBar(
                title = stringResource(KMR.strings.watch_tab),
                subtitle = if (signedIn) stringResource(KMR.strings.watch_connected_chip, serverName.ifBlank { "Eggflix" }) else null,
                actions = {
                    if (signedIn) {
                        AppBarActions(
                            persistentListOf(
                                AppBar.Action(
                                    title = stringResource(KMR.strings.watch_search),
                                    icon = Icons.Outlined.Search,
                                    onClick = { navigator.push(EggikuWatchSearchScreen()) },
                                ),
                                AppBar.Action(
                                    title = stringResource(KMR.strings.watch_downloads),
                                    icon = Icons.Outlined.Download,
                                    onClick = { navigator.push(EggikuWatchDownloadsScreen()) },
                                ),
                                AppBar.Action(
                                    title = stringResource(KMR.strings.watch_refresh),
                                    icon = Icons.Outlined.Refresh,
                                    onClick = model::load,
                                ),
                                AppBar.Action(
                                    title = stringResource(KMR.strings.watch_settings),
                                    icon = Icons.Outlined.Settings,
                                    onClick = { showSettings = true },
                                ),
                            ),
                        )
                    }
                },
                scrollBehavior = scrollBehavior,
            )
        },
    ) { padding ->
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
            state.error != null -> Message(
                text = stringResource(KMR.strings.watch_load_failed, state.error.orEmpty()),
                button = stringResource(KMR.strings.watch_retry),
                onClick = model::load,
                secondary = stringResource(KMR.strings.watch_open_setup),
                onSecondary = { navigator.push(EggikuWatchSetupScreen()) },
                modifier = Modifier.padding(padding),
            )
            state.loading && state.libraries.isEmpty() -> Box(
                Modifier
                    .padding(padding)
                    .fillMaxSize(),
                contentAlignment = Alignment.Center,
            ) { CircularProgressIndicator() }
            else -> HomeRows(state, padding)
        }
    }

    if (showSettings) EggikuWatchSettingsDialog(onDismiss = { showSettings = false })
}

@Composable
private fun HomeRows(state: EggikuWatchHomeModel.State, padding: PaddingValues) {
    val navigator = LocalNavigator.currentOrThrow
    val context = LocalContext.current
    val jellyfin = rememberJellyfin()
    fun open(item: JfItem) {
        when {
            item.isEpisode || (item.type == "Movie" && item.resumeMs > 0) -> EggikuWatchPlayer.play(context, item)
            else -> navigator.push(EggikuWatchItemScreen(item.id))
        }
    }

    LazyColumn(
        contentPadding = PaddingValues(
            top = padding.calculateTopPadding() + 4.dp,
            bottom = padding.calculateBottomPadding() + 24.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(20.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        // A search bar right at the top: one tap and the keyboard is up
        item(key = "search") {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .padding(horizontal = 16.dp)
                    .widthIn(max = 720.dp)
                    .fillMaxWidth()
                    .height(48.dp)
                    .glass(shape = CircleShape)
                    .clip(CircleShape)
                    .clickable { navigator.push(EggikuWatchSearchScreen()) }
                    .padding(horizontal = 16.dp),
            ) {
                Icon(Icons.Outlined.Search, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(
                    stringResource(KMR.strings.watch_search_hint),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 12.dp),
                )
            }
        }
        // The thing you were last watching, big
        state.resume.firstOrNull()?.let { hero ->
            item(key = "hero") {
                Box(
                    Modifier
                        .padding(horizontal = 16.dp)
                        .widthIn(max = 720.dp)
                        .fillMaxWidth()
                        .aspectRatio(16f / 9f)
                        .clip(RoundedCornerShape(20.dp))
                        .clickable { EggikuWatchPlayer.play(context, hero) },
                ) {
                    WatchImage(jellyfin.wideUrl(hero, 1000))
                    if (hero.is3D) {
                        Watch3DLabel(
                            Modifier
                                .align(Alignment.TopEnd)
                                .size(width = 150.dp, height = 110.dp),
                        )
                    }
                    Box(
                        Modifier
                            .fillMaxSize()
                            .background(WatchScrim),
                    )
                    Column(
                        Modifier
                            .align(Alignment.BottomStart)
                            .padding(16.dp),
                    ) {
                        Text(
                            stringResource(KMR.strings.watch_continue),
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.White.copy(alpha = 0.8f),
                        )
                        Text(
                            if (hero.isEpisode) hero.seriesName ?: hero.name else hero.name,
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (hero.isEpisode) {
                            Text(
                                listOfNotNull(hero.episodeTag, hero.name).joinToString(" · "),
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.8f),
                                maxLines = 1,
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 8.dp)) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(40.dp)
                                    .background(MaterialTheme.colorScheme.primary, CircleShape),
                            ) { Icon(Icons.Filled.PlayArrow, null, tint = MaterialTheme.colorScheme.onPrimary) }
                            val left = (hero.runtimeMs - hero.resumeMs).takeIf { hero.runtimeMs > 0 }
                            left?.let { formatRuntime(it) }?.let {
                                Text(
                                    stringResource(KMR.strings.watch_left, it),
                                    color = Color.White,
                                    style = MaterialTheme.typography.labelLarge,
                                    modifier = Modifier.padding(start = 10.dp),
                                )
                            }
                        }
                    }
                    ProgressLine(hero.progress, Modifier.align(Alignment.BottomCenter))
                }
            }
        }
        if (state.resume.size > 1) {
            item(key = "resume") {
                Row(title = stringResource(KMR.strings.watch_continue_watching)) {
                    items(state.resume.drop(1), key = { it.id }) { WatchWideCard(it, 220.dp, onClick = { open(it) }) }
                }
            }
        }
        if (state.nextUp.isNotEmpty()) {
            item(key = "nextup") {
                Row(title = stringResource(KMR.strings.watch_next_up)) {
                    items(state.nextUp, key = { it.id }) { WatchWideCard(it, 220.dp, onClick = { open(it) }) }
                }
            }
        }
        if (state.libraries.isNotEmpty()) {
            item(key = "libraries") {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(state.libraries, key = { it.id }) { lib ->
                        FilterChip(
                            selected = false,
                            onClick = { navigator.push(EggikuWatchLibraryScreen(lib.id, lib.name)) },
                            label = { Text(lib.name) },
                        )
                    }
                }
            }
        }
        state.serverRows.forEach { row ->
            item(key = "server-${row.key}") {
                Row(title = row.title) {
                    items(row.items, key = { it.id }) { item ->
                        if (item.isEpisode) {
                            WatchWideCard(item, 220.dp, onClick = { open(item) })
                        } else {
                            WatchPosterCard(item, 120.dp, onClick = { open(item) })
                        }
                    }
                }
            }
        }
        state.latest.forEach { (lib, items) ->
            item(key = "latest-${lib.id}") {
                Row(
                    title = stringResource(KMR.strings.watch_new_in, lib.name),
                    onMore = { navigator.push(EggikuWatchLibraryScreen(lib.id, lib.name)) },
                ) {
                    items(items, key = { it.id }) { item ->
                        if (item.isEpisode) {
                            WatchWideCard(item, 220.dp, onClick = { open(item) })
                        } else {
                            WatchPosterCard(item, 120.dp, onClick = { open(item) })
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Row(
    title: String,
    onMore: (() -> Unit)? = null,
    content: androidx.compose.foundation.lazy.LazyListScope.() -> Unit,
) {
    Column {
        WatchSectionTitle(
            title,
            Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
        ) {
            if (onMore != null) {
                androidx.compose.material3.TextButton(onClick = onMore) { Text(stringResource(KMR.strings.watch_see_all)) }
            }
        }
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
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
                .glass(shape = RoundedCornerShape(24.dp))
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
