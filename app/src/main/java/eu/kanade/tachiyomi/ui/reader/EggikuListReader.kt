// KMK -->
package eu.kanade.tachiyomi.ui.reader

import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import eu.kanade.presentation.reader.EggikuUpNextCard
import eu.kanade.presentation.reader.UpNext
import eu.kanade.tachiyomi.data.music.EggikuMusic
import eu.kanade.tachiyomi.data.music.EggikuMusicPreferences
import eu.kanade.tachiyomi.ui.library.EggikuLists
import eu.kanade.tachiyomi.ui.reader.model.ReaderChapter
import eu.kanade.tachiyomi.ui.reader.viewer.pager.PagerViewer
import eu.kanade.tachiyomi.ui.reader.viewer.webtoon.WebtoonViewer
import tachiyomi.data.Queue
import tachiyomi.presentation.core.util.collectAsState
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get

/** Reading lists in the reader: opening one, and the Up next card at the end of each issue */
internal class EggikuListReader(private val activity: ReaderActivity) {
    val requested get() = activity.intent.hasExtra(EggikuLists.ISSUE)

    suspend fun open(): Queue? = activity.viewModel.eggikuOpenList(
        activity.intent.getLongExtra(EggikuLists.LIST, 0),
        activity.intent.getLongExtra(EggikuLists.ISSUE, 0),
    )

    @Composable
    fun Overlay(state: ReaderViewModel.State, modifier: Modifier) {
        val run = activity.viewModel.listRun ?: return
        val next = state.viewerChapters?.nextChapter
        val ended by run.ended.collectAsState()
        val upNext = remember(next) {
            next?.let(run::entryOf)?.let { entry ->
                UpNext(
                    key = entry.row.issueId,
                    series = entry.row.title,
                    issue = entry.row.label,
                    manga = entry.series.manga,
                    position = entry.index + 1,
                    total = run.rows.size,
                    skipped = run.skippedBefore(entry),
                )
            }
        }
        val music = remember { Injekt.get<EggikuMusicPreferences>() }
        val playerStays by music.alwaysShowPlayer().collectAsState()
        val playerSpot by music.capsulePosition().collectAsState()
        val playing by EggikuMusic.nowPlaying.collectAsState()
        val raised = playerStays && playing != null && !playerSpot.startsWith("TOP")
        EggikuUpNextCard(
            next = upNext,
            visible = !state.menuVisible && ended != null && ended?.chapter === state.viewerChapters?.currChapter,
            onOpen = { still -> next?.let { goTo(it, still) } },
            floating = raised,
            calm = !EggikuLists.canPrefetch(),
            modifier = modifier.navigationBarsPadding().padding(bottom = if (raised) 92.dp else 0.dp),
        )
    }

    /** Turns to the next issue the way a finger would */
    private fun goTo(chapter: ReaderChapter, still: Boolean) {
        val page = chapter.pages?.firstOrNull()
        val viewer = activity.viewModel.state.value.viewer
        when {
            page == null -> activity.eggikuNextIssue()
            viewer is PagerViewer -> viewer.moveToPage(page)
            viewer is WebtoonViewer && !still -> viewer.eggikuGlideTo(page)
            else -> viewer?.moveToPage(page)
        }
    }
}
// KMK <--
