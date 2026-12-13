package eu.kanade.presentation.manga.components

// KMK -->
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import eu.kanade.presentation.util.formatChapterNumber
import eu.kanade.presentation.util.toDurationString
import eu.kanade.tachiyomi.data.cache.ChapterCache
import eu.kanade.tachiyomi.data.download.DownloadManager
import eu.kanade.tachiyomi.data.download.model.Download
import eu.kanade.tachiyomi.ui.manga.ChapterList
import tachiyomi.core.common.util.lang.withIOContext
import tachiyomi.domain.chapter.model.Chapter
import tachiyomi.domain.manga.model.Manga
import tachiyomi.domain.source.service.SourceManager
import tachiyomi.i18n.MR
import tachiyomi.i18n.kmk.KMR
import tachiyomi.presentation.core.components.material.glassLite
import tachiyomi.presentation.core.i18n.stringResource
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get
import kotlin.time.Duration.Companion.milliseconds

private val volumeLabel = Regex("""\b(?:vol(?:ume)?\.?\s*|v(?=\d))([0-9]+(?:\.[0-9]+)?)(?!\d)""", RegexOption.IGNORE_CASE)

private fun Chapter.volume(): String? = volumeLabel.find(name)?.groupValues?.get(1)?.toBigDecimalOrNull()
    ?.stripTrailingZeros()?.toPlainString()

internal data class SeriesChapterSection(
    val volume: String?,
    val entries: List<ChapterList>,
    val fullyRead: Boolean,
    val readTime: Long,
)

// Keep contiguous runs so date/source sorting and the positions of missing-chapter warnings still apply.
internal fun seriesChapterSections(
    visible: List<ChapterList>,
    all: List<ChapterList.Item>,
    readTimes: Map<Long, Long>,
): List<SeriesChapterSection> {
    val volumeById = all.associate { it.id to it.chapter.volume() }
    val allByVolume = all.filterNot { volumeById[it.id] == null }.groupBy { volumeById[it.id] }
    val sections = mutableListOf<SeriesChapterSection>()
    var start = 0
    while (start < visible.size) {
        val volume = (visible[start] as? ChapterList.Item)?.let { volumeById[it.id] }
        var end = start + 1
        while (end < visible.size) {
            val next = (visible[end] as? ChapterList.Item)?.let { volumeById[it.id] }
            if (next != volume) break
            end++
        }
        val entries = visible.subList(start, end)
        val volumeChapters = allByVolume[volume].orEmpty()
        sections += SeriesChapterSection(
            volume = volume,
            entries = entries,
            fullyRead = volumeChapters.isNotEmpty() && volumeChapters.all { it.chapter.read },
            // Time for the chapters under this header, so split volumes don't count twice
            readTime = entries.sumOf { entry -> (entry as? ChapterList.Item)?.let { readTimes[it.id] } ?: 0L },
        )
        start = end
    }
    return sections
}

@Composable
internal fun SeriesVolumeHeader(
    volume: String,
    fullyRead: Boolean,
    readTime: Long,
    expanded: Boolean,
    onToggle: (() -> Unit)?,
) {
    val context = LocalContext.current
    val state = stringResource(if (expanded) KMR.strings.series_volume_expanded else KMR.strings.series_volume_collapsed)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 4.dp)
            .glassLite(RoundedCornerShape(20.dp))
            .then(
                if (onToggle != null) {
                    Modifier.clickable(onClick = onToggle).semantics { stateDescription = state }
                } else {
                    Modifier
                },
            )
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = stringResource(KMR.strings.series_volume, volume),
            style = MaterialTheme.typography.titleSmall,
            modifier = Modifier.weight(1f),
        )
        if (fullyRead) {
            val complete = stringResource(KMR.strings.series_volume_read)
            val time = readTime.takeIf { it > 0 }?.milliseconds?.toDurationString(context, "")
            Text(
                text = listOfNotNull(complete, time).joinToString(" · "),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.weight(1f, fill = false),
            )
        }
        if (onToggle != null) {
            Icon(if (expanded) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore, contentDescription = null)
        }
    }
}

@Composable
internal fun Chapter.seriesDisplayTitle(manga: Manga): String {
    return if (manga.displayMode == Manga.CHAPTER_DISPLAY_NUMBER) {
        stringResource(MR.strings.display_mode_chapter, formatChapterNumber(chapterNumber))
    } else {
        name
    }
}

@Composable
internal fun rememberSeriesChapterPageCount(item: ChapterList.Item, manga: Manga): Int? {
    val chapter = item.chapter
    val downloadState = item.downloadState
    val pageCount by produceState<Int?>(null, chapter.id, chapter.lastPageRead, downloadState, manga) {
        value = withIOContext {
            val cached = runCatching { Injekt.get<ChapterCache>().getPageListFromCache(chapter).size }
                .getOrNull()?.takeIf { it > chapter.lastPageRead }
            cached ?: if (downloadState == Download.State.DOWNLOADED) {
                runCatching {
                    val source = Injekt.get<SourceManager>().getOrStub(manga.source)
                    Injekt.get<DownloadManager>().buildPageList(source, manga, chapter).size
                }.getOrNull()
            } else {
                null
            }
        }
    }
    return pageCount?.takeIf { it > chapter.lastPageRead }
}
// KMK <--
