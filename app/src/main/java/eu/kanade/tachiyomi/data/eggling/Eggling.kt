package eu.kanade.tachiyomi.data.eggling

import android.net.Uri
import android.util.Base64
import eu.kanade.tachiyomi.data.avatar.EggikuRankTree
import eu.kanade.tachiyomi.data.download.DownloadManager
import eu.kanade.tachiyomi.data.shelves.EggikuShelves
import eu.kanade.tachiyomi.data.stats.EggikuReadingLog
import eu.kanade.tachiyomi.source.model.SManga
import eu.kanade.tachiyomi.ui.history.EggikuHistoryReads
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import tachiyomi.core.common.preference.PreferenceStore
import tachiyomi.core.common.util.lang.launchIO
import tachiyomi.core.common.util.lang.withIOContext
import tachiyomi.domain.manga.interactor.GetLibraryManga
import tachiyomi.domain.manga.repository.MangaRepository
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get
import java.time.Instant
import java.time.ZoneId
import kotlin.math.sqrt

// KMK -->

enum class EgglingStage {
    EGG,
    BABY,
    TEEN,
    ADULT,
    ;

    companion object {
        /** Level 0 is still an egg */
        fun of(level: Int): EgglingStage = when {
            level < 1 -> EGG
            level < 5 -> BABY
            level < ADULT_LEVEL -> TEEN
            else -> ADULT
        }

        const val ADULT_LEVEL = 10
    }
}

enum class EgglingMood { HAPPY, CONTENT, HUNGRY, GRUMPY, SLEEPING, CHEERING }

@Serializable
data class EgglingVisitor(
    val name: String,
    /** Null in codes from before Egglings had species */
    val species: String? = null,
    val form: String? = null,
    val level: Int = 1,
) {
    /** Friends on an older Eggiku get a species that at least never changes */
    val kind: EgglingSpecies
        get() = EgglingSpecies.named(species)
            ?: EgglingSpecies.entries[name.hashCode().mod(EgglingSpecies.entries.size)]
}

/** A stretch of time when the Eggling wasn't fed; chapters read in it never count */
@Serializable
data class EgglingFast(val from: Long, val to: Long)

@Serializable
data class EgglingSave(
    val name: String = "",
    /** When the egg was laid; only reading after this counts */
    val bornAt: Long = 0L,
    val readerCameo: Boolean = true,
    val pets: Int = 0,
    /** Friends' Egglings, from their codes */
    val visitors: List<EgglingVisitor> = emptyList(),
    /** "Starve the child": when it stopped eating (0 when it's eating), so its look stays the same */
    val starvedSince: Long = 0L,
    /** Earlier times it was starved */
    val fasts: List<EgglingFast> = emptyList(),
    /** Species and form as last worked out, so a starved Eggling keeps them */
    val species: String = "",
    val autoForm: String = "",
    /** Forms collected so far */
    val forms: Set<String> = emptySet(),
    /** Form you picked: blank to follow your reading, [PLAIN] for none, or one you've collected */
    val form: String = "",
) {
    val starved: Boolean get() = starvedSince > 0L

    /** Whether a chapter read at [at] fed it */
    fun ate(at: Long): Boolean =
        at >= bornAt && !(starved && at >= starvedSince) && fasts.none { at >= it.from && at < it.to }

    companion object {
        const val PLAIN = "PLAIN"
    }
}

/** Your Eggling, worked out from your save and your reading since it was laid */
data class EgglingState(
    val save: EgglingSave,
    val chaptersEaten: Int,
    val lastAteAt: Long,
) {
    val hatched: Boolean get() = chaptersEaten >= HATCH_CHAPTERS
    val chaptersToHatch: Int get() = (HATCH_CHAPTERS - chaptersEaten).coerceAtLeast(0)
    val warmth: Float get() = (chaptersEaten / HATCH_CHAPTERS.toFloat()).coerceIn(0f, 1f)
    private val xp: Int get() = (chaptersEaten - HATCH_CHAPTERS).coerceAtLeast(0)

    /** Level 1 on hatching; each level takes a few more chapters than the last */
    val level: Int get() = if (hatched) 1 + sqrt(xp / XP_STEP.toDouble()).toInt() else 0

    /** How far to the next level (or to hatching), 0..1 */
    val progress: Float
        get() {
            if (!hatched) return warmth
            val from = XP_STEP * (level - 1) * (level - 1)
            val to = XP_STEP * level * level
            return ((xp - from) / (to - from).toFloat()).coerceIn(0f, 1f)
        }

    /** Chapters to the next level */
    val chaptersToLevel: Int get() = if (hatched) (XP_STEP * level * level - xp).coerceAtLeast(0) else chaptersToHatch

    val stage: EgglingStage get() = EgglingStage.of(level)
    val grown: Boolean get() = stage == EgglingStage.ADULT

    val species: EgglingSpecies get() = EgglingSpecies.named(save.species) ?: EgglingSpecies.CHICK

    /** The form that fits your reading now */
    val autoForm: EgglingForm? get() = EgglingForm.named(save.autoForm)

    /** The form it's in: only grown Egglings have one */
    val form: EgglingForm?
        get() = when {
            !grown || save.form == EgglingSave.PLAIN -> null
            save.form in save.forms -> EgglingForm.named(save.form)
            else -> autoForm
        }

    fun mood(now: Long = System.currentTimeMillis()): EgglingMood {
        val hour = Instant.ofEpochMilli(now).atZone(ZoneId.systemDefault()).hour
        val since = now - lastAteAt
        return when {
            // Starved: frozen as it was, not getting hungrier or grumpier
            !hatched || save.starved -> EgglingMood.CONTENT
            lastAteAt > 0 && since < CHEER_MS -> EgglingMood.CHEERING
            hour in 0..5 -> EgglingMood.SLEEPING
            lastAteAt == 0L || since > 7 * DAY_MS -> EgglingMood.GRUMPY
            since > 3 * DAY_MS -> EgglingMood.HUNGRY
            since > DAY_MS -> EgglingMood.CONTENT
            else -> EgglingMood.HAPPY
        }
    }

    companion object {
        const val HATCH_CHAPTERS = 10
        private const val XP_STEP = 4
        private const val CHEER_MS = 10 * 60 * 1000L
        private const val DAY_MS = 24 * 60 * 60 * 1000L
    }
}

/** Eggiku's pet: hatches from reading, grows by what and how you read, gets hungry when you stop */
object Eggling {
    private const val MAX_FASTS = 200
    private const val DAY_MS = 24 * 60 * 60 * 1000L

    /** A series you're caught up on only counts while you've read it lately */
    private const val CAUGHT_UP_DAYS = 14
    private val ended = setOf(SManga.COMPLETED, SManga.PUBLISHING_FINISHED)

    private val store: PreferenceStore by lazy { Injekt.get() }
    private val json = Json { ignoreUnknownKeys = true }
    private val lock = Any()
    private fun pref() = store.getString("eggiku_eggling", "")

    private val mutableState = MutableStateFlow<EgglingState?>(null)
    val state: StateFlow<EgglingState?> = mutableState.asStateFlow()

    fun save(): EgglingSave {
        val text = pref().get().takeIf { it.isNotBlank() } ?: return EgglingSave()
        return runCatching { json.decodeFromString(EgglingSave.serializer(), text) }.getOrDefault(EgglingSave())
    }

    private fun write(save: EgglingSave) {
        pref().set(json.encodeToString(EgglingSave.serializer(), save))
    }

    /** Changes the save (name, form, visitors…) */
    fun update(block: (EgglingSave) -> EgglingSave): EgglingSave = synchronized(lock) {
        val current = save()
        val next = block(current)
        if (next != current) write(next)
        mutableState.update { it?.copy(save = next) }
        next
    }

    /**
     * "Starve the child": while on, chapters you read don't feed it, so it keeps its look (stage,
     * level, form). Turning it off feeds it again from then on; chapters read while starved never count.
     */
    fun setStarved(starved: Boolean) {
        val now = System.currentTimeMillis()
        update { save ->
            when {
                starved && !save.starved -> save.copy(starvedSince = now)
                !starved && save.starved -> save.copy(
                    starvedSince = 0L,
                    fasts = (save.fasts + EgglingFast(save.starvedSince, now)).takeLast(MAX_FASTS),
                )
                else -> save
            }
        }
        launchIO {
            runCatching { refresh() }
            EgglingWidgetBridge.update()
        }
    }

    /** A new egg: everything starts again from your next chapter. Forms you've collected stay yours */
    fun startOver() {
        val fresh = update {
            it.copy(bornAt = System.currentTimeMillis(), pets = 0, fasts = emptyList(), autoForm = "", form = "")
        }
        mutableState.value = EgglingState(fresh, 0, 0L)
    }

    /** Recounts from your reading history */
    suspend fun refresh(): EgglingState = withIOContext {
        val started = update { if (it.bornAt == 0L) it.copy(bornAt = System.currentTimeMillis()) else it }
        val reads = runCatching { EggikuHistoryReads.load() }.getOrNull()
        val lines = reads?.bySeries?.values?.flatten().orEmpty()
        val eaten = lines.filter { started.ate(it.at) }
        val hatched = eaten.size >= EgglingState.HATCH_CHAPTERS
        val frozen = started.starved && started.species.isNotEmpty()

        val save = if (frozen) {
            started
        } else {
            val species = runCatching { EgglingSpecies.of(EggikuRankTree.state().shownBranch()) }
                .getOrDefault(EgglingSpecies.CHICK)
            val today = EggikuReadingLog.today()
            val genre = if (hatched) recentGenre(eaten) else null
            val met = if (hatched) EgglingHabits.met(facts(lines)) else emptySet()
            val form = EgglingHabits.pick(met, genre, today)
            update {
                it.copy(
                    species = species.name,
                    autoForm = form?.name.orEmpty(),
                    forms = it.forms + (met + listOfNotNull(genre)).map(EgglingForm::name),
                )
            }
        }
        val state = EgglingState(save, eaten.size, eaten.maxOfOrNull { it.at } ?: 0L)
        mutableState.value = state
        state
    }

    private suspend fun recentGenre(eaten: List<EggikuHistoryReads.ReadLine>): EgglingForm? {
        val since = System.currentTimeMillis() - EgglingHabits.RECENT_DAYS * DAY_MS
        val mangaRepository = Injekt.get<MangaRepository>()
        val chapters = eaten.filter { it.at >= since }.groupBy { it.mangaId }.flatMap { (mangaId, read) ->
            val genres = runCatching { mangaRepository.getMangaById(mangaId).genre }.getOrNull().orEmpty()
            read.map { genres }
        }
        return EgglingHabits.genre(chapters)
    }

    /** How you've been reading, from history, the reading log, your library and downloads */
    private suspend fun facts(lines: List<EggikuHistoryReads.ReadLine>): EgglingHabits.Facts {
        val now = System.currentTimeMillis()
        val today = EggikuReadingLog.today()
        val days = runCatching { EggikuReadingLog.all() }.getOrDefault(emptyMap())
        val weekStart = now - EgglingHabits.WEEK_DAYS * DAY_MS
        val (thisWeek, earlier) = days.entries.partition { it.key > today.minusDays(EgglingHabits.WEEK_DAYS) }
        val known = earlier.flatMap { it.value.series.keys }.toSet() +
            lines.filter { it.at < weekStart }.map { it.mangaId }
        val library = runCatching { Injekt.get<GetLibraryManga>().await() }.getOrDefault(emptyList())
        val allRead = library.filter { it.totalChapters > 0 && it.hasStarted && it.unreadCount == 0L }
        return EgglingHabits.Facts(
            today = today,
            days = days,
            chapterTimes = lines.filter { it.at >= now - EgglingHabits.RECENT_DAYS * DAY_MS && it.timeMs > 0 }
                .map { it.timeMs },
            // Right after installing everything looks new, so wait until there's something to compare with
            newSeries = if (known.isEmpty()) 0 else (thisWeek.flatMap { it.value.series.keys }.toSet() - known).size,
            caughtUp = allRead.count {
                it.manga.status.toInt() == SManga.ONGOING && it.lastRead >= now - CAUGHT_UP_DAYS * DAY_MS
            },
            finished = allRead.count { it.manga.status.toInt() in ended },
            saved = runCatching { Injekt.get<DownloadManager>().getDownloadCount() }.getOrDefault(0),
            rereading = runCatching { EggikuShelves.store().rereads.values.any { it.active } }.getOrDefault(false),
        )
    }
}

/** "You finished a chapter": the reader's little visit, and the widget */
object EgglingEvents {
    private val mutableAte = MutableSharedFlow<Unit>(extraBufferCapacity = 4)
    val ate: SharedFlow<Unit> = mutableAte.asSharedFlow()

    fun chapterEaten() {
        // Starved: no "Nom!" and nothing changes
        if (Eggling.save().starved) return
        mutableAte.tryEmit(Unit)
        launchIO {
            // Give the history a moment to save
            delay(2_000)
            runCatching { Eggling.refresh() }
            EgglingWidgetBridge.update()
        }
    }
}

/** Share codes: "EGL1-" and the Eggling's look, or an eggiku://eggling link (its QR code) */
object EgglingCodec {
    private const val PREFIX = "EGL1-"
    private const val LINK = "eggiku://eggling?c="
    private val json = Json { ignoreUnknownKeys = true }
    private const val FLAGS = Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING

    fun encode(state: EgglingState, fallbackName: String): String {
        val visitor = EgglingVisitor(
            name = state.save.name.ifBlank { fallbackName }.take(24),
            species = state.species.name,
            form = state.form?.name,
            level = state.level,
        )
        val body = json.encodeToString(EgglingVisitor.serializer(), visitor).toByteArray(Charsets.UTF_8)
        return PREFIX + Base64.encodeToString(body, FLAGS)
    }

    fun link(state: EgglingState, fallbackName: String): String = LINK + encode(state, fallbackName)

    fun decode(text: String): EgglingVisitor? {
        val trimmed = text.trim()
        if (trimmed.startsWith("eggiku://")) {
            val code = runCatching { Uri.parse(trimmed).getQueryParameter("c") }.getOrNull() ?: return null
            return decode(code)
        }
        val start = trimmed.indexOf(PREFIX)
        if (start < 0) return null
        val body = trimmed.substring(start + PREFIX.length).takeWhile { it.isLetterOrDigit() || it == '-' || it == '_' }
        return runCatching {
            val bytes = Base64.decode(body, FLAGS)
            json.decodeFromString(EgglingVisitor.serializer(), String(bytes, Charsets.UTF_8))
        }.getOrNull()
    }
}
// KMK <--
