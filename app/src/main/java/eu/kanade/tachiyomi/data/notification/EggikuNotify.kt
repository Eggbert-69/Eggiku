package eu.kanade.tachiyomi.data.notification

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.media.AudioManager
import android.media.RingtoneManager
import android.media.ToneGenerator
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.graphics.toArgb
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkerParameters
import coil3.asDrawable
import coil3.imageLoader
import coil3.request.ImageRequest
import eu.kanade.tachiyomi.R
import eu.kanade.tachiyomi.data.achievements.EggikuTitles
import eu.kanade.tachiyomi.source.model.SManga
import eu.kanade.tachiyomi.ui.main.MainActivity
import eu.kanade.tachiyomi.util.system.getBitmapOrNull
import eu.kanade.tachiyomi.util.system.notify
import eu.kanade.tachiyomi.util.system.workManager
import tachiyomi.core.common.Constants
import tachiyomi.core.common.i18n.stringResource
import tachiyomi.core.common.preference.Preference
import tachiyomi.core.common.preference.PreferenceStore
import tachiyomi.core.common.preference.getEnum
import tachiyomi.domain.chapter.model.Chapter
import tachiyomi.domain.manga.interactor.GetLibraryManga
import tachiyomi.domain.manga.interactor.GetManga
import tachiyomi.domain.manga.model.Manga
import tachiyomi.i18n.kmk.KMR
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.util.concurrent.TimeUnit

// KMK -->
/**
 * Eggiku notifications: the style of new-chapter alerts, theme colors, grouping, quiet hours with a
 * morning summary, per-category rules, and the extra alerts (series ended, close to a title,
 * release day). Settings → Notifications.
 */
object EggikuNotify {

    enum class Style { MINIMAL, DETAILED, BIG_PICTURE }

    enum class CategoryMode { ALL, SUMMARY, SILENT }

    enum class Sound { OFF, CHIME, PHONE }

    private val store: PreferenceStore by lazy { Injekt.get() }

    fun style() = store.getEnum("eggiku_notify_style", Style.DETAILED)
    fun matchTheme() = store.getBoolean("eggiku_notify_match_theme", true)
    fun groupUpdates() = store.getBoolean("eggiku_notify_group", false)
    fun quietHours() = store.getBoolean("eggiku_notify_quiet", false)
    fun quietStart() = store.getInt("eggiku_notify_quiet_start", 23)
    fun summaryHour() = store.getInt("eggiku_notify_summary_hour", 7)
    fun seriesEnded() = store.getBoolean("eggiku_notify_ended", true)
    fun closeToTitle() = store.getBoolean("eggiku_notify_close_title", true)
    fun releaseDay() = store.getBoolean("eggiku_notify_release_day", false)
    fun recapPicture() = store.getBoolean("eggiku_notify_recap_picture", true)
    fun celebrationSound() = store.getEnum("eggiku_notify_sound", Sound.OFF)

    /** "categoryId:MODE" for categories that aren't on Every chapter */
    private fun categoryModes() = store.getStringSet("eggiku_notify_category_modes", emptySet())
    fun categoryModesPref() = categoryModes()

    /** The theme's accent, saved while the app is open so notifications can use it */
    private fun accent() = store.getInt(Preference.appStateKey("eggiku_notify_accent"), 0)

    /** New chapters held during quiet hours: "mangaId|count" */
    private fun held() = store.getStringSet(Preference.appStateKey("eggiku_notify_held"), emptySet())
    private fun nudged() = store.getStringSet(Preference.appStateKey("eggiku_notify_nudged"), emptySet())
    private fun releaseSent() = store.getString(Preference.appStateKey("eggiku_notify_release_sent"), "")

    /** Color for every Eggiku notification: the theme's accent, or the app's own */
    fun color(context: Context): Int {
        val saved = accent().get()
        return if (matchTheme().get() && saved != 0) saved else ContextCompat.getColor(context, R.color.ic_launcher)
    }

    fun modeOf(categoryId: Long): CategoryMode {
        val entry = categoryModes().get().firstOrNull { it.substringBefore(':') == categoryId.toString() }
        return entry?.substringAfter(':')?.let { name -> CategoryMode.entries.firstOrNull { it.name == name } }
            ?: CategoryMode.ALL
    }

    fun setMode(categoryId: Long, mode: CategoryMode) {
        val others = categoryModes().get().filterNot { it.substringBefore(':') == categoryId.toString() }
        val next = if (mode == CategoryMode.ALL) others else others + "$categoryId:${mode.name}"
        categoryModes().set(next.toSet())
    }

    /** A series in several categories gets the loudest of their rules */
    private fun modeFor(categories: List<Long>?): CategoryMode {
        val modes = (categories?.takeIf { it.isNotEmpty() } ?: listOf(0L)).map(::modeOf)
        return when {
            CategoryMode.ALL in modes -> CategoryMode.ALL
            CategoryMode.SUMMARY in modes -> CategoryMode.SUMMARY
            else -> CategoryMode.SILENT
        }
    }

    data class Plan(
        val own: List<Pair<Manga, Array<Chapter>>>,
        val summaryOnly: List<Pair<Manga, Array<Chapter>>>,
    ) {
        val visible get() = own + summaryOnly
    }

    /** Splits library update results by category rule */
    fun plan(updates: List<Pair<Manga, Array<Chapter>>>, categories: Map<Long, List<Long>>): Plan {
        val byMode = updates.groupBy { modeFor(categories[it.first.id]) }
        return Plan(
            own = byMode[CategoryMode.ALL].orEmpty(),
            summaryOnly = byMode[CategoryMode.SUMMARY].orEmpty(),
        )
    }

    fun isQuietNow(now: LocalTime = LocalTime.now()): Boolean {
        if (!quietHours().get()) return false
        val start = quietStart().get()
        val end = summaryHour().get()
        val hour = now.hour
        return when {
            start == end -> false
            start < end -> hour in start until end
            else -> hour >= start || hour < end
        }
    }

    /** Keeps new chapters for the morning summary */
    fun hold(updates: List<Pair<Manga, Array<Chapter>>>) {
        val counts = held().get().mapNotNull { line ->
            val id = line.substringBefore('|').toLongOrNull() ?: return@mapNotNull null
            id to (line.substringAfter('|').toIntOrNull() ?: 0)
        }.toMap().toMutableMap()
        updates.forEach { (manga, chapters) -> counts[manga.id] = (counts[manga.id] ?: 0) + chapters.size }
        held().set(counts.map { (id, count) -> "$id|$count" }.toSet())
    }

    data class Entry(val manga: Manga, val count: Int)

    /** One notification for many series, with a strip of their covers */
    suspend fun showGrouped(context: Context, entries: List<Entry>) {
        if (entries.isEmpty()) return
        val total = entries.sumOf { it.count }
        val title = if (entries.size == 1) {
            context.stringResource(KMR.strings.notify_grouped_one, total, entries.first().manga.title)
        } else {
            context.stringResource(KMR.strings.notify_grouped, total, entries.size)
        }
        val sorted = entries.sortedByDescending { it.count }
        val line = sorted.take(GROUP_NAMES).joinToString(" · ") { "${it.manga.title} (${it.count})" } +
            if (sorted.size > GROUP_NAMES) {
                " " + context.stringResource(KMR.strings.notify_and_more, sorted.size - GROUP_NAMES)
            } else {
                ""
            }
        val strip = if (style().get() == Style.MINIMAL) null else coverStrip(context, sorted.map { it.manga })
        context.notify(Notifications.ID_NEW_CHAPTERS, Notifications.CHANNEL_NEW_CHAPTERS) {
            setSmallIcon(R.drawable.ic_komikku)
            setColor(color(context))
            setContentTitle(title)
            setContentText(line)
            if (strip != null) {
                setStyle(NotificationCompat.BigPictureStyle().bigPicture(strip).setSummaryText(line))
            } else {
                setStyle(NotificationCompat.BigTextStyle().bigText(line))
            }
            setContentIntent(openUpdates(context))
            setAutoCancel(true)
        }
    }

    /** Morning: the held summary, then the release-day heads up */
    suspend fun morning(context: Context) {
        val lines = held().get()
        held().set(emptySet())
        val getManga = Injekt.get<GetManga>()
        val entries = lines.mapNotNull { line ->
            val id = line.substringBefore('|').toLongOrNull() ?: return@mapNotNull null
            val count = line.substringAfter('|').toIntOrNull() ?: return@mapNotNull null
            getManga.await(id)?.takeIf { it.favorite }?.let { Entry(it, count) }
        }
        showGrouped(context, entries)

        val today = LocalDate.now()
        if (releaseDay().get() && releaseSent().get() != today.toString()) {
            releaseSent().set(today.toString())
            val zone = ZoneId.systemDefault()
            val start = today.atStartOfDay(zone).toInstant().toEpochMilli()
            val end = today.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
            val due = Injekt.get<GetLibraryManga>().await()
                .distinctBy { it.id }
                .filter { it.hasStarted && it.manga.nextUpdate in start until end }
                .filter { modeFor(it.categories) != CategoryMode.SILENT }
                .map { it.manga.title }
            if (due.isNotEmpty()) {
                val names = due.take(GROUP_NAMES).joinToString(", ") +
                    if (due.size > GROUP_NAMES) {
                        " " + context.stringResource(KMR.strings.notify_and_more, due.size - GROUP_NAMES)
                    } else {
                        ""
                    }
                context.notify(ID_RELEASE_DAY, Notifications.CHANNEL_COMMON) {
                    setSmallIcon(R.drawable.ic_komikku)
                    setColor(color(context))
                    setContentTitle(context.stringResource(KMR.strings.notify_release_title, names))
                    setContentText(context.stringResource(KMR.strings.notify_release_text))
                    setContentIntent(openUpdates(context))
                    setAutoCancel(true)
                }
            }
        }
    }

    private val ENDED = setOf(SManga.COMPLETED, SManga.PUBLISHING_FINISHED, SManga.CANCELLED)

    fun hasEnded(manga: Manga) = manga.status.toInt() in ENDED

    /** Series in your library that just ended, with the title you'd earn for finishing it */
    suspend fun seriesEnded(context: Context, ended: List<Manga>) {
        if (!seriesEnded().get() || ended.isEmpty()) return
        val library = Injekt.get<GetLibraryManga>().await().associateBy { it.id }
        ended.distinctBy { it.id }.take(MAX_ENDED).forEach { manga ->
            val entry = library[manga.id] ?: return@forEach
            val unread = (entry.totalChapters - entry.readCount).coerceAtLeast(0)
            val title = EggikuTitles.seriesTitleFor(context, manga.title)
            val text = buildString {
                append(context.stringResource(KMR.strings.notify_ended_text, entry.totalChapters, unread))
                if (title != null) {
                    append(' ')
                    append(context.stringResource(KMR.strings.notify_ended_title, "${title.emoji} ${title.title}"))
                }
            }
            val id = ID_ENDED_BASE + (manga.id % ID_SPREAD).toInt()
            val cover = if (style().get() == Style.MINIMAL) null else cover(context, manga)
            context.notify(id, Notifications.CHANNEL_NEW_CHAPTERS) {
                setSmallIcon(R.drawable.ic_komikku)
                setColor(color(context))
                setContentTitle(context.stringResource(KMR.strings.notify_ended, manga.title))
                setContentText(text)
                setStyle(NotificationCompat.BigTextStyle().bigText(text))
                cover?.let { setLargeIcon(it) }
                setContentIntent(NotificationReceiver.openEntryPendingActivity(context, manga.id))
                addAction(
                    R.drawable.ic_book_24dp,
                    context.stringResource(KMR.strings.notify_start_reading),
                    NotificationReceiver.openEntryPendingActivity(context, manga.id),
                )
                addAction(
                    R.drawable.ic_close_24dp,
                    context.stringResource(KMR.strings.titles_later),
                    NotificationReceiver.dismissNotificationPendingBroadcast(context, id),
                )
                setAutoCancel(true)
            }
        }
    }

    /** "3 chapters to Shadow Monarch", once per title */
    fun closeToTitles(context: Context, near: List<EggikuTitles.Near>) {
        if (!closeToTitle().get() || near.isEmpty()) return
        val sent = nudged().get()
        val fresh = near.filter { it.title.key !in sent }
        if (fresh.isEmpty()) return
        nudged().set(sent + fresh.map { it.title.key })
        val best = fresh.maxBy { it.title.rarity }
        val left = (best.total - best.read).toInt()
        context.notify(ID_CLOSE_TITLE, Notifications.CHANNEL_COMMON) {
            setSmallIcon(R.drawable.ic_komikku)
            setColor(color(context))
            setContentTitle(
                context.stringResource(KMR.strings.notify_close_title, left, "${best.title.emoji} ${best.title.name}"),
            )
            setContentText(context.stringResource(KMR.strings.notify_close_text, best.series, best.read, best.total))
            setProgress(best.total.toInt(), best.read.toInt(), false)
            setContentIntent(NotificationReceiver.openEntryPendingActivity(context, best.mangaId))
            setAutoCancel(true)
        }
    }

    /** A recap card to attach to the weekly recap */
    fun recapCard(context: Context, heading: String, big: String, lines: List<String>): Bitmap {
        val bitmap = Bitmap.createBitmap(CARD_W, CARD_H, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val accent = color(context)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        paint.shader = LinearGradient(
            0f,
            0f,
            CARD_W.toFloat(),
            CARD_H.toFloat(),
            intArrayOf(0xFF17141F.toInt(), 0xFF0B0A0E.toInt()),
            null,
            Shader.TileMode.CLAMP,
        )
        canvas.drawRect(0f, 0f, CARD_W.toFloat(), CARD_H.toFloat(), paint)
        paint.shader = null
        paint.color = accent
        paint.alpha = 60
        canvas.drawCircle(CARD_W * 0.85f, CARD_H * 0.2f, CARD_H * 0.55f, paint)
        paint.alpha = 255
        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        paint.textSize = 40f
        paint.color = 0xFFB9B3C2.toInt()
        canvas.drawText(heading.uppercase(), 64f, 96f, paint)
        paint.textSize = 150f
        paint.color = accent
        canvas.drawText(big, 60f, 260f, paint)
        paint.typeface = Typeface.DEFAULT
        paint.textSize = 46f
        paint.color = 0xFFF1EEF4.toInt()
        lines.forEachIndexed { i, text -> canvas.drawText(text, 64f, 350f + i * 64f, paint) }
        return bitmap
    }

    /** The sound picked for badges, titles and rank ups, while the app is open */
    fun playCelebration(context: Context) {
        when (celebrationSound().get()) {
            Sound.OFF -> Unit
            Sound.CHIME -> runCatching {
                val tone = ToneGenerator(AudioManager.STREAM_NOTIFICATION, TONE_VOLUME)
                tone.startTone(ToneGenerator.TONE_PROP_ACK, TONE_MILLIS)
                android.os.Handler(context.mainLooper).postDelayed({ tone.release() }, TONE_MILLIS * 2L)
            }
            Sound.PHONE -> runCatching {
                RingtoneManager.getRingtone(context, RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION))
                    ?.play()
            }
        }
    }

    private suspend fun cover(context: Context, manga: Manga): Bitmap? = runCatching {
        val request = ImageRequest.Builder(context).data(manga).build()
        context.imageLoader.execute(request).image?.asDrawable(context.resources)?.getBitmapOrNull()
    }.getOrNull()

    /** Up to six covers side by side */
    private suspend fun coverStrip(context: Context, manga: List<Manga>): Bitmap? {
        val covers = manga.take(STRIP_COVERS).mapNotNull { cover(context, it) }
        if (covers.isEmpty()) return null
        val bitmap = Bitmap.createBitmap(CARD_W, STRIP_H, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(0xFF15131A.toInt())
        val gap = 16f
        val width = (CARD_W - gap * (STRIP_COVERS + 1)) / STRIP_COVERS
        val height = STRIP_H - gap * 2
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        covers.forEachIndexed { i, cover ->
            val left = gap + i * (width + gap)
            val dest = RectF(left, gap, left + width, gap + height)
            // Crop the cover to fill its slot
            val scale = maxOf(width / cover.width, height / cover.height)
            val srcW = (width / scale).toInt().coerceAtMost(cover.width)
            val srcH = (height / scale).toInt().coerceAtMost(cover.height)
            val srcLeft = (cover.width - srcW) / 2
            val srcTop = (cover.height - srcH) / 2
            val src = Rect(srcLeft, srcTop, srcLeft + srcW, srcTop + srcH)
            canvas.drawBitmap(cover, src, dest, paint)
        }
        return bitmap
    }

    private fun openUpdates(context: Context): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            action = Constants.SHORTCUT_UPDATES
        }
        return PendingIntent.getActivity(
            context,
            ID_RELEASE_DAY,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    /** Saves the theme accent while the app is open */
    @Composable
    fun AccentSaver() {
        val primary = MaterialTheme.colorScheme.primary.toArgb()
        LaunchedEffect(primary) { accent().set(primary) }
    }

    private const val GROUP_NAMES = 4
    private const val MAX_ENDED = 3
    private const val ID_RELEASE_DAY = -2310
    private const val ID_CLOSE_TITLE = -2311
    private const val ID_ENDED_BASE = -2400
    private const val ID_SPREAD = 90L
    private const val CARD_W = 1080
    private const val CARD_H = 540
    private const val STRIP_H = 300
    private const val STRIP_COVERS = 6
    private const val TONE_VOLUME = 70
    private const val TONE_MILLIS = 160
}

/** Runs each morning at the summary time: quiet-hours summary and release-day heads up */
class EggikuMorningWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        runCatching { EggikuNotify.morning(applicationContext) }
        return Result.success()
    }

    companion object {
        private const val TAG = "EggikuMorning"

        fun setup(context: Context, replace: Boolean = false) {
            val now = LocalDateTime.now()
            var next = now.toLocalDate().atTime(EggikuNotify.summaryHour().get(), 0)
            if (!next.isAfter(now)) next = next.plusDays(1)
            val request = PeriodicWorkRequestBuilder<EggikuMorningWorker>(1, TimeUnit.DAYS)
                .setInitialDelay(Duration.between(now, next).toMinutes(), TimeUnit.MINUTES)
                .addTag(TAG)
                .build()
            context.workManager.enqueueUniquePeriodicWork(
                TAG,
                if (replace) ExistingPeriodicWorkPolicy.CANCEL_AND_REENQUEUE else ExistingPeriodicWorkPolicy.KEEP,
                request,
            )
        }
    }
}
// KMK <--
