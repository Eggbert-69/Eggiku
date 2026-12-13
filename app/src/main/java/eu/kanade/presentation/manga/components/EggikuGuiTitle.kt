package eu.kanade.presentation.manga.components

// KMK -->
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableFloatState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import eu.kanade.presentation.components.EggikuSpoilerShield
import eu.kanade.presentation.components.EggikuSpoilerText
import eu.kanade.presentation.util.toDurationString
import eu.kanade.tachiyomi.data.rating.EggikuRatings
import eu.kanade.tachiyomi.source.model.SManga
import eu.kanade.tachiyomi.ui.manga.ChapterList
import eu.kanade.tachiyomi.util.chapter.eggikuLastReadChapterId
import eu.kanade.tachiyomi.util.chapter.eggikuResume
import tachiyomi.core.common.util.lang.withIOContext
import tachiyomi.domain.chapter.model.Chapter
import tachiyomi.domain.manga.model.Manga
import tachiyomi.domain.manga.model.asMangaCover
import tachiyomi.i18n.MR
import tachiyomi.i18n.kmk.KMR
import tachiyomi.presentation.core.components.material.EggikuGui
import tachiyomi.presentation.core.components.material.glass
import tachiyomi.presentation.core.components.material.glassLite
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.collectAsState
import kotlin.time.Duration.Companion.milliseconds
import tachiyomi.domain.manga.model.MangaCover as MangaCoverModel

@Composable
private fun statusText(status: Long): String? = when (status) {
    SManga.ONGOING.toLong() -> stringResource(MR.strings.ongoing)
    SManga.COMPLETED.toLong() -> stringResource(MR.strings.completed)
    SManga.LICENSED.toLong() -> stringResource(MR.strings.licensed)
    SManga.PUBLISHING_FINISHED.toLong() -> stringResource(MR.strings.publishing_finished)
    SManga.CANCELLED.toLong() -> stringResource(MR.strings.cancelled)
    SManga.ON_HIATUS.toLong() -> stringResource(MR.strings.on_hiatus)
    else -> null
}

@Composable
fun EggikuGuiTitleHero(
    gui: EggikuGui,
    manga: Manga,
    sourceName: String,
    chapters: List<ChapterList.Item>,
    chapterReadTimes: Map<Long, Long>,
    selectionActive: Boolean,
    coverRatio: MutableFloatState,
    appBarPadding: Dp,
    onContinue: () -> Unit,
    onCoverClick: () -> Unit,
    onSourceClick: () -> Unit,
    onCoverLoaded: (MangaCoverModel) -> Unit,
) {
    val cover = remember(manga) { manga.asMangaCover() }
    val glowTarget = cover.vibrantCoverColor?.let { Color(it) } ?: MaterialTheme.colorScheme.primary
    val glow by animateColorAsState(glowTarget, label = "titleGlow")
    val aurora = gui == EggikuGui.AURORA
    val context = LocalContext.current
    val ratings by EggikuRatings.pref().collectAsState()
    val stars = remember(ratings, manga.id) { EggikuRatings.parse(ratings)[manga.id] ?: 0 }
    val read = remember(chapters) { chapters.count { it.chapter.read } }
    val readTime = remember(chapterReadTimes) { chapterReadTimes.values.sum() }
    val resume by produceState<Chapter?>(null, manga.id, manga.chapterFlags, chapters, chapterReadTimes) {
        val ids = chapters.mapTo(mutableSetOf(manga.id)) { it.chapter.mangaId }
        val lastRead = withIOContext { eggikuLastReadChapterId(ids) }
        value = chapters.eggikuResume(manga, lastRead)
    }
    val started = read > 0 || resume?.lastPageRead?.let { it > 0 } == true || readTime > 0
    val metadata = listOfNotNull(statusText(manga.status), sourceName.takeIf { it.isNotBlank() }).joinToString(" · ")
    val stats = listOf(
        (if (readTime > 0) readTime.milliseconds.toDurationString(context, "—") else "—") to
            stringResource(KMR.strings.gui_stat_read_time),
        "$read/${chapters.size}" to stringResource(KMR.strings.gui_stat_chapters),
        (if (stars > 0) "★ $stars" else "—") to stringResource(KMR.strings.gui_stat_rating),
    )
    val colors = MaterialTheme.colorScheme

    Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(appBarPadding + if (aurora) 360.dp else 230.dp)
                .clip(RoundedCornerShape(bottomStart = 34.dp, bottomEnd = 34.dp))
                .background(
                    Brush.verticalGradient(
                        listOf(glow.copy(alpha = if (aurora) 0.7f else 0.35f), Color.Transparent),
                    ),
                ),
        ) {
            if (aurora) {
                AsyncImage(
                    model = cover,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    alpha = 0.45f,
                    modifier = Modifier.matchParentSize().blur(42.dp),
                )
                Box(
                    Modifier.matchParentSize().background(
                        Brush.verticalGradient(listOf(Color.Transparent, colors.background)),
                    ),
                )
            }
        }

        Column(
            modifier = Modifier
                .widthIn(max = 600.dp)
                .fillMaxWidth()
                .padding(start = 16.dp, end = 16.dp, top = appBarPadding + 12.dp, bottom = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            val coverContent: @Composable (Modifier) -> Unit = { modifier ->
                val shape = RoundedCornerShape(if (aurora) 24.dp else 20.dp)
                MangaCover.Book(
                    data = cover,
                    contentDescription = manga.title,
                    shape = shape,
                    modifier = modifier.eggikuCoverSpot().shadow(16.dp, shape),
                    onClick = onCoverClick,
                    onCoverLoaded = { loaded, result ->
                        val image = result.result.image
                        coverRatio.floatValue = image.height.toFloat() / image.width
                        onCoverLoaded(loaded)
                    },
                    size = MangaCover.Size.Big,
                )
            }
            if (aurora) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    coverContent(Modifier.width(164.dp))
                    SeriesHeading(manga, metadata, centered = true, onSourceClick = onSourceClick)
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    coverContent(Modifier.width(128.dp))
                    Column(Modifier.weight(1f)) {
                        SeriesHeading(manga, metadata, centered = false, onSourceClick = onSourceClick)
                    }
                }
            }

            if (chapters.isNotEmpty()) {
                SeriesResumeCard(
                    chapter = resume,
                    manga = manga,
                    progress = read.toFloat() / chapters.size,
                    started = started,
                    aurora = aurora,
                    selectionActive = selectionActive,
                    onContinue = onContinue,
                )
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min),
            ) {
                stats.forEach { (value, label) ->
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .glassLite(RoundedCornerShape(20.dp))
                            .padding(horizontal = 6.dp, vertical = 10.dp),
                    ) {
                        Text(label, style = MaterialTheme.typography.labelSmall, textAlign = TextAlign.Center)
                        Text(
                            text = value,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SeriesHeading(manga: Manga, metadata: String, centered: Boolean, onSourceClick: () -> Unit) {
    val alignment = if (centered) Alignment.CenterHorizontally else Alignment.Start
    val textAlign = if (centered) TextAlign.Center else TextAlign.Start
    Column(horizontalAlignment = alignment, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = manga.title,
            style = if (centered) MaterialTheme.typography.headlineMedium else MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.ExtraBold,
            textAlign = textAlign,
        )
        manga.author?.takeIf { it.isNotBlank() }?.let {
            Text(it, style = MaterialTheme.typography.bodyMedium, textAlign = textAlign)
        }
        if (metadata.isNotBlank()) {
            Text(
                text = metadata,
                style = MaterialTheme.typography.labelMedium,
                textAlign = textAlign,
                modifier = Modifier.clickable(onClick = onSourceClick).padding(vertical = 8.dp),
            )
        }
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.horizontalScroll(rememberScrollState()),
        ) {
            manga.genre.orEmpty().take(3).forEach { genre ->
                Text(
                    text = genre,
                    style = MaterialTheme.typography.labelSmall,
                    modifier = Modifier.glassLite(RoundedCornerShape(10.dp)).padding(horizontal = 9.dp, vertical = 4.dp),
                )
            }
        }
    }
}

@Composable
private fun SeriesResumeCard(
    chapter: Chapter?,
    manga: Manga,
    progress: Float,
    started: Boolean,
    aurora: Boolean,
    selectionActive: Boolean,
    onContinue: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .glass(RoundedCornerShape(if (aurora) 30.dp else 26.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (chapter != null) {
            val spoilerShield by remember { EggikuSpoilerShield.pref() }.collectAsState()
            Text(stringResource(KMR.strings.series_up_next), style = MaterialTheme.typography.labelMedium)
            EggikuSpoilerText(
                text = chapter.seriesDisplayTitle(manga),
                shielded = spoilerShield,
                style = MaterialTheme.typography.titleMedium,
            )
            if (chapter.lastPageRead > 0) {
                Text(
                    text = stringResource(MR.strings.chapter_progress, chapter.lastPageRead + 1),
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
        LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth())
        if (chapter != null && !selectionActive) {
            Button(
                onClick = onContinue,
                modifier = Modifier.fillMaxWidth(),
                colors = if (aurora) {
                    ButtonDefaults.buttonColors(containerColor = colors.onBackground, contentColor = colors.background)
                } else {
                    ButtonDefaults.buttonColors()
                },
            ) {
                Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                Text(
                    text = stringResource(if (started) MR.strings.action_resume else MR.strings.action_start),
                    modifier = Modifier.padding(start = 8.dp),
                )
            }
        }
    }
}
// KMK <--
