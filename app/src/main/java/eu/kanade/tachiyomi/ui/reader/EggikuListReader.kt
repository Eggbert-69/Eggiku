// KMK -->
package eu.kanade.tachiyomi.ui.reader

import android.content.Intent
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.lifecycleScope
import eu.kanade.tachiyomi.ui.library.EggikuCategoryLock
import eu.kanade.tachiyomi.ui.library.EggikuLists
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import tachiyomi.data.Queue
import tachiyomi.i18n.kmk.KMR
import tachiyomi.presentation.core.i18n.stringResource

internal class EggikuListReader(private val activity: ReaderActivity) {
    private val list = activity.intent.getLongExtra(EggikuLists.LIST, 0)
    private val issue = activity.intent.getLongExtra(EggikuLists.ISSUE, 0)
    private var rows by mutableStateOf(emptyList<Queue>())
    private var index by mutableStateOf(-1)
    private var leaving = false
    private var missing by mutableStateOf<Int?>(null)
    private var direction = 1
    private val active get() = rows.getOrNull(index)
    private fun neighbor(step: Int, start: Int = index): Int? {
        if (start < 0) return null
        var i = start + step
        while (i in rows.indices) {
            val row = rows[i]
            if (row.chapter_id != null || row.finished == 0L) return i
            i += step
        }
        return null
    }

    val next get() = neighbor(1) != null
    val previous get() = neighbor(-1) != null

    suspend fun attach(): Boolean {
        if (issue == 0L) return true
        val record = EggikuLists.lists.first().find { it.id == list } ?: return false
        if (record.category_id?.let { EggikuCategoryLock.isHidden(it) } == true) return false
        rows = EggikuLists.queue(list).first()
        index = rows.indexOfFirst { it.issueId == issue }
        val current = active ?: return false
        if (current.chapter_id != activity.intent.getLongExtra("chapter", -1) || current.manga_id != activity.intent.getLongExtra("manga", -1)) return false
        activity.viewModel.listIssue = issue
        if (record.ahead > 0 && EggikuLists.canPrefetch()) {
            activity.lifecycleScope.launch(Dispatchers.IO) {
                val upcoming = rows.drop(index + 1).filter { it.chapter_id != null && it.finished == 0L }.take(record.ahead.toInt())
                EggikuLists.download(upcoming, true)
            }
        }
        return true
    }

    fun step(forward: Boolean): Boolean {
        if (leaving || missing != null) return true
        direction = if (forward) 1 else -1
        val target = neighbor(direction) ?: return false
        open(target)
        return true
    }

    private fun open(target: Int) {
        val row = rows[target]
        if (row.chapter_id == null || row.manga_id == null) {
            missing = target
            return
        }
        leaving = true
        val intent = EggikuLists.intent(activity, list, row)
        intent.flags = Intent.FLAG_ACTIVITY_NO_ANIMATION
        // ReaderActivity is singleTask. Retire it before launching the new manga/source.
        if (direction < 0) intent.putExtra("page", Int.MAX_VALUE)
        activity.finish()
        activity.startActivity(intent)
    }

    @Composable
    fun Overlay(state: ReaderViewModel.State, modifier: Modifier) {
        val upcoming = neighbor(1)?.let { rows[it] }
        if (upcoming != null && state.totalPages > 0 && state.currentPage >= state.totalPages && !state.menuVisible) {
            Surface(onClick = { step(true) }, modifier = modifier, shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.94f)) {
                Text(stringResource(KMR.strings.eggiku_rl_up_next, stringResource(KMR.strings.eggiku_rl_issue, upcoming.title, upcoming.label)), Modifier.padding(14.dp))
            }
        }
        missing?.let { pos ->
            val row = rows[pos]
            AlertDialog(onDismissRequest = { missing = null }, title = { Text(stringResource(KMR.strings.eggiku_rl_issue, row.title, row.label)) }, text = { Text(stringResource(KMR.strings.eggiku_rl_skip_note)) }, confirmButton = {
                TextButton(onClick = {
                    EggikuLists.repair.value = list to row.issueId
                    activity.finish()
                }) { Text(stringResource(KMR.strings.eggiku_rl_repair)) }
            }, dismissButton = {
                TextButton(onClick = {
                    activity.lifecycleScope.launch {
                        if (!activity.viewModel.incognitoMode) EggikuLists.db.await { readingQueries.skipIssue(row.issueId) }
                        missing = null
                        val target = neighbor(direction, pos)
                        if (target == null) activity.finish() else open(target)
                    }
                }) { Text(stringResource(KMR.strings.eggiku_rl_skip)) }
            })
        }
    }
}
// KMK <--
