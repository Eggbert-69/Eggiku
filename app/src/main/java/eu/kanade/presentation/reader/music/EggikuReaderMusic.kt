package eu.kanade.presentation.reader.music

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import eu.kanade.presentation.music.EggikuMusicUi
import eu.kanade.tachiyomi.data.music.EggikuMusic
import eu.kanade.tachiyomi.data.music.EggikuMusicPreferences
import eu.kanade.tachiyomi.data.music.EggikuSoundtrack
import eu.kanade.tachiyomi.ui.reader.eggiku.EggikuPageTint
import eu.kanade.tachiyomi.util.system.toast
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import tachiyomi.domain.category.interactor.GetCategories
import tachiyomi.i18n.kmk.KMR
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get
import tachiyomi.presentation.core.util.collectAsState as collectPrefAsState

// KMK -->

/** Eggiku: shared between the reader's mini player and the music button in its bottom bar */
@Stable
class EggikuReaderMusicState {
    /** Whether the player (capsule or note) is meant to be on screen */
    var shown by mutableStateOf(false)

    /** The series' reading playlist, or its category's (only read when the button is tapped) */
    var playlistLink: String? = null

    /** The music-note button in the reader menu */
    fun onMusicButton(context: Context, scope: CoroutineScope) {
        val preferences = Injekt.get<EggikuMusicPreferences>()
        val playing = EggikuMusic.nowPlaying.value
        val link = playlistLink
        when {
            playing?.isPlaying != true && link != null -> {
                shown = true
                preferences.miniPlayerCollapsed().set(false)
                scope.launch {
                    if (!EggikuMusic.openPlaylist(context, link)) context.toast(KMR.strings.music_playlist_open_failed)
                }
            }
            !EggikuMusic.isAccessGranted(context) -> {
                context.toast(KMR.strings.music_needs_access)
            }
            playing != null -> {
                shown = true
                preferences.miniPlayerCollapsed().set(false)
            }
            else -> context.toast(KMR.strings.music_nothing_playing)
        }
    }
}

@Composable
fun rememberEggikuReaderMusicState() = remember { EggikuReaderMusicState() }

/** True while the mini player (capsule or note) is on screen; the menu's music button is redundant then */
@Composable
fun EggikuReaderMusicState.playerOnScreen(): Boolean {
    val preferences = remember { Injekt.get<EggikuMusicPreferences>() }
    val miniPlayer by preferences.miniPlayer().collectPrefAsState()
    val nowPlaying by EggikuMusic.nowPlaying.collectAsState()
    return miniPlayer && shown && nowPlaying != null
}

/**
 * Eggiku: decides when the reader's mini player shows up.
 * - On its own for a few seconds when you start reading with music playing, or when the series'
 *   playlist auto-starts. Not again on every new chapter.
 * - Then it follows the reader menu: shows when the menu opens, hides when it closes.
 */
@Composable
fun EggikuReaderMusic(
    state: EggikuReaderMusicState,
    menuVisible: Boolean,
    mangaId: Long?,
    chapterId: Long?,
    modifier: Modifier = Modifier,
    /** False when the reader menu shows the song itself (Aurora, Floating Islands) */
    showPlayer: Boolean = true,
) {
    val context = LocalContext.current
    val preferences = remember { Injekt.get<EggikuMusicPreferences>() }

    // Work out the playlist: the series' own wins over its category's
    val seriesLink by remember(mangaId) {
        mangaId?.let { preferences.seriesPlaylist(it).changes() } ?: kotlinx.coroutines.flow.flowOf("")
    }.collectAsState("")
    val categoryNames by remember(mangaId) {
        mangaId?.let { id -> Injekt.get<GetCategories>().subscribe(id).map { list -> list.map { it.name } } }
            ?: kotlinx.coroutines.flow.flowOf(emptyList())
    }.collectAsState(emptyList())
    val categoryEntries by preferences.categoryPlaylists().collectPrefAsState()
    val link = remember(seriesLink, categoryNames, categoryEntries) {
        seriesLink.ifBlank {
            val map = EggikuMusicPreferences.parseCategoryPlaylists(categoryEntries)
            categoryNames.firstNotNullOfOrNull { map[it] }.orEmpty()
        }.takeIf { it.isNotBlank() }
    }
    state.playlistLink = link

    // Popping up on its own only lasts a moment, unless the menu is open
    val menuNow by rememberUpdatedState(menuVisible)
    var peek by remember { mutableStateOf(0) }
    LaunchedEffect(peek) {
        if (peek == 0) return@LaunchedEffect
        // The player no longer pops up over the page by itself: it shows with the reader menu (or always,
        // with "Always show"), so reading isn't interrupted every time a song or chapter starts
        if (menuNow) state.shown = true
    }

    // Auto-start once per reading session
    var autoStarted by rememberSaveable(mangaId) { mutableStateOf(false) }
    LaunchedEffect(mangaId, link) {
        if (autoStarted || mangaId == null || link == null) return@LaunchedEffect
        if (!preferences.seriesAutoStart(mangaId).get()) return@LaunchedEffect
        autoStarted = true
        peek++
        if (EggikuMusic.nowPlaying.value?.isPlaying == true) return@LaunchedEffect
        EggikuMusic.openPlaylist(context, link)
    }

    // Starting to read with music already playing shows the player once, not on every chapter
    var announced by rememberSaveable(mangaId) { mutableStateOf(false) }
    LaunchedEffect(chapterId) {
        if (chapterId == null || announced) return@LaunchedEffect
        delay(400) // let the media session report in
        if (EggikuMusic.nowPlaying.value?.isPlaying == true) {
            announced = true
            if (!autoStarted) peek++
        }
    }

    // After that, follow the reader menu (or stay put, if it's kept on screen)
    val alwaysShow by preferences.alwaysShowPlayer().collectPrefAsState()
    var lastMenu by remember { mutableStateOf(menuVisible) }
    LaunchedEffect(menuVisible, alwaysShow) {
        if (alwaysShow) {
            state.shown = true
            return@LaunchedEffect
        }
        if (menuVisible != lastMenu) {
            lastMenu = menuVisible
            state.shown = menuVisible
        }
    }

    // Series soundtracks: count the songs played while this series is open
    LaunchedEffect(mangaId) {
        if (mangaId != null) EggikuSoundtrack.track(context, mangaId)
    }

    if (showPlayer) EggikuReaderMusicPlayer(state = state, atTop = false, modifier = modifier)
}

/**
 * The reader's player itself, drawn in the top or bottom spot depending on where it was placed.
 * [EggikuReaderMusic] handles when it shows; this only draws it.
 */
@Composable
fun EggikuReaderMusicPlayer(
    state: EggikuReaderMusicState,
    atTop: Boolean,
    modifier: Modifier = Modifier,
) {
    val preferences = remember { Injekt.get<EggikuMusicPreferences>() }
    val miniPlayer by preferences.miniPlayer().collectPrefAsState()
    val bounce by preferences.bounceWhenSettling().collectPrefAsState()
    val collapsed by preferences.miniPlayerCollapsed().collectPrefAsState()
    val position by preferences.capsulePosition().collectPrefAsState()
    val nowPlaying by EggikuMusic.nowPlaying.collectAsState()
    val pageTint by EggikuPageTint.color.collectAsState()

    if (!miniPlayer || position.startsWith("TOP") != atTop) return

    val animation = rememberMiniPlayerAnimationSettings(bounce)
    val form = when {
        !state.shown -> MiniPlayerForm.HIDDEN
        collapsed -> MiniPlayerForm.COLLAPSED
        else -> MiniPlayerForm.EXPANDED
    }
    EggikuMiniPlayer(
        nowPlaying = nowPlaying,
        form = form,
        playlistName = null,
        animation = animation,
        onCollapse = { preferences.miniPlayerCollapsed().set(true) },
        onExpand = { preferences.miniPlayerCollapsed().set(false) },
        modifier = modifier,
        position = position,
        tintFallback = pageTint?.let { Color(it) },
        onOpenPlayer = { EggikuMusicUi.bigPlayerOpen.value = true },
        onMove = { preferences.capsulePosition().set(it) },
    )
}

// KMK <--
