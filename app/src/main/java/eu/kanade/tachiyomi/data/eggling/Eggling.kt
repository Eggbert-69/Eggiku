package eu.kanade.tachiyomi.data.eggling

import android.net.Uri
import android.util.Base64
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
import tachiyomi.domain.manga.repository.MangaRepository
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get
import java.time.Instant
import java.time.ZoneId
import kotlin.math.sqrt

// KMK -->

/** What your Eggling grows into depends on what you feed it: the genres you read */
enum class EgglingTrait(val color: Long, private val words: List<String>) {
    SPOOKY(
        0xFF9B7BFF,
        listOf("horror", "thriller", "psycholog", "supernatural", "mystery", "gore", "ghost", "tragedy", "survival"),
    ),
    FLUFFY(0xFFFF8FB8, listOf("romance", "shoujo", "shojo", "josei", "love", "yuri", "boys", "drama", "harem")),
    SPIKY(0xFFFF8A3D, listOf("action", "shounen", "shonen", "martial", "sport", "adventure", "battle", "mecha")),
    SLEEPY(0xFF7FD6B0, listOf("slice of life", "comedy", "iyashikei", "school", "cooking", "gourmet", "music")),
    MAGIC(
        0xFF6FA8FF,
        listOf("fantasy", "isekai", "magic", "sci-fi", "science", "reincarnation", "demon", "mytholog", "historical"),
    ),
    ;

    fun matches(genre: String): Boolean {
        val lower = genre.lowercase()
        return words.any { it in lower }
    }
}

enum class EgglingStage { EGG, BABY, TEEN, ADULT }

enum class EgglingMood { HAPPY, CONTENT, HUNGRY, GRUMPY, SLEEPING, CHEERING }

/** Outfits you unlock by levelling up */
enum class EgglingOutfit(val level: Int, val onHead: Boolean) {
    BOW(2, true),
    SCARF(4, false),
    HEADPHONES(6, true),
    WIZARD_HAT(8, true),
    CROWN(10, true),
}

/** Little extras it wears to match your theme */
enum class EgglingProp(val onHead: Boolean) {
    BEANIE(true),
    LANTERN(false),
    SUNGLASSES(false),
    UMBRELLA(true),
    BLOSSOM(true),
    FOX_EARS(true),
    HEADBAND(true),
    BUBBLES(false),
}

@Serializable
data class EgglingVisitor(
    val name: String,
    val primary: String? = null,
    val secondary: String? = null,
    val level: Int = 1,
    val outfit: String = "",
)

/** A stretch of time when the Eggling wasn't fed; chapters read in it never count */
@Serializable
data class EgglingFast(val from: Long, val to: Long)

@Serializable
data class EgglingSave(
    val name: String = "",
    /** When the egg was laid; only reading after this counts */
    val bornAt: Long = 0L,
    val outfit: String = "",
    val themeOutfits: Boolean = true,
    val readerCameo: Boolean = true,
    val pets: Int = 0,
    /** Friends' Egglings, from their codes */
    val visitors: List<EgglingVisitor> = emptyList(),
    /** "Starve the child": when it stopped eating (0 when it's eating), so its look stays the same */
    val starvedSince: Long = 0L,
    /** Earlier times it was starved */
    val fasts: List<EgglingFast> = emptyList(),
) {
    val starved: Boolean get() = starvedSince > 0L

    /** Whether a chapter read at [at] fed it */
    fun ate(at: Long): Boolean =
        at >= bornAt && !(starved && at >= starvedSince) && fasts.none { at >= it.from && at < it.to }
}

/** Your Eggling, worked out from your save and your reading since it was laid */
data class EgglingState(
    val save: EgglingSave,
    val chaptersEaten: Int,
    val lastAteAt: Long,
    val traits: Map<EgglingTrait, Int>,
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

    val stage: EgglingStage
        get() = when {
            !hatched -> EgglingStage.EGG
            level < 5 -> EgglingStage.BABY
            level < 10 -> EgglingStage.TEEN
            else -> EgglingStage.ADULT
        }

    private val ranked = traits.entries.filter { it.value > 0 }.sortedByDescending { it.value }
    val primary: EgglingTrait? = ranked.getOrNull(0)?.key
    val secondary: EgglingTrait? = ranked.getOrNull(1)?.takeIf { it.value * 10 >= ranked[0].value * 4 }?.key

    val outfit: EgglingOutfit? get() = EgglingOutfit.entries.firstOrNull { it.name == save.outfit && level >= it.level }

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

/** Eggiku's pet: hatches from reading, grows by genre, gets hungry when you stop */
object Eggling {
    private const val MAX_FASTS = 200
    private val store: PreferenceStore by lazy { Injekt.get() }
    private val json = Json { ignoreUnknownKeys = true }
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

    /** Changes the save (name, outfit, visitors…) */
    fun update(block: (EgglingSave) -> EgglingSave) {
        val next = block(save())
        write(next)
        mutableState.update { it?.copy(save = next) }
    }

    /**
     * "Starve the child": while on, chapters you read don't feed it, so it keeps its look (stage,
     * level, colors). Turning it off feeds it again from then on; chapters read while starved never count.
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

    /** A new egg: everything starts again from your next chapter */
    fun startOver() {
        val fresh = save().copy(bornAt = System.currentTimeMillis(), outfit = "", pets = 0, fasts = emptyList())
        write(fresh)
        mutableState.value = EgglingState(fresh, 0, 0L, emptyMap())
    }

    /** Recounts from your reading history */
    suspend fun refresh(): EgglingState = withIOContext {
        var save = save()
        if (save.bornAt == 0L) {
            save = save.copy(bornAt = System.currentTimeMillis())
            write(save)
        }
        val reads = runCatching { EggikuHistoryReads.load() }.getOrNull()
        val lines = reads?.bySeries?.values?.flatten().orEmpty().filter { save.ate(it.at) }
        val mangaRepository = Injekt.get<MangaRepository>()
        val traits = mutableMapOf<EgglingTrait, Int>()
        lines.groupBy { it.mangaId }.forEach { (mangaId, chapters) ->
            val genres = runCatching { mangaRepository.getMangaById(mangaId).genre }.getOrNull().orEmpty()
            EgglingTrait.entries.forEach { trait ->
                if (genres.any(trait::matches)) traits[trait] = (traits[trait] ?: 0) + chapters.size
            }
        }
        val state = EgglingState(save, lines.size, lines.maxOfOrNull { it.at } ?: 0L, traits)
        mutableState.value = state
        state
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
            primary = state.primary?.name,
            secondary = state.secondary?.name,
            level = state.level,
            outfit = state.outfit?.name.orEmpty(),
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
