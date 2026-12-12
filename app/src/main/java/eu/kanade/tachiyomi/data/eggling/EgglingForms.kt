package eu.kanade.tachiyomi.data.eggling

import eu.kanade.tachiyomi.data.avatar.EggikuRankTree
import eu.kanade.tachiyomi.data.stats.EggikuReadingLog
import eu.kanade.tachiyomi.data.stats.EggikuReadingLog.DayStats
import java.time.DayOfWeek
import java.time.LocalDate

// KMK -->

/** What your Eggling thinks it is, from the rank branch you're on */
enum class EgglingSpecies(private val branch: EggikuRankTree.Branch) {
    CHICK(EggikuRankTree.Branch.CHICKEN),
    OWLET(EggikuRankTree.Branch.READER),
    ALIEN(EggikuRankTree.Branch.COSMIC),
    TURTLE(EggikuRankTree.Branch.DEEP_SEA),
    LADYBUG(EggikuRankTree.Branch.GARDEN),
    DRAGON(EggikuRankTree.Branch.SAMURAI),
    ;

    companion object {
        /** No branch picked yet: a chick */
        fun of(branch: EggikuRankTree.Branch?): EgglingSpecies = entries.firstOrNull { it.branch == branch } ?: CHICK

        fun named(name: String?): EgglingSpecies? = entries.firstOrNull { it.name == name }
    }
}

/**
 * Special looks for a grown Eggling. The first dozen come from the genre you read most ([words] found
 * in a series' genres; narrower genres first, since they win ties), the rest from how you read.
 */
enum class EgglingForm(private vararg val words: String) {
    HORROR("horror", "gore", "zombie"),
    MYSTERY("mystery", "detective", "crime", "police"),
    PSYCHOLOGICAL("psycholog", "thriller", "survival", "tragedy"),
    SCIFI("sci-fi", "sci fi", "scifi", "science fiction", "mecha", "cyberpunk", "robot"),
    SPORTS("sport"),
    HISTORICAL("historical", "history", "samurai"),
    SUPERNATURAL("supernatural", "ghost", "vampire", "monster", "demon", "mytholog"),
    SLICE_OF_LIFE("slice of life", "iyashikei", "school", "cooking", "gourmet", "food", "music"),
    ROMANCE("romance", "love", "shoujo", "shojo", "josei", "harem", "yuri", "yaoi"),
    COMEDY("comedy", "parody", "gag"),
    FANTASY("fantasy", "isekai", "adventure", "magic", "reincarnation"),
    MARTIAL_ARTS("martial", "action", "battle", "wuxia", "murim"),

    BACK_AFTER_BREAK,
    BINGE_READER,
    SERIES_HOPPER,
    RE_READER,
    STREAK_KEEPER,
    NIGHT_READER,
    EARLY_BIRD,
    WEEKEND_READER,
    SLOW_READER,
    CLIFFHANGER,
    COMPLETIONIST,
    HOARDER,
    ;

    val fromGenre: Boolean get() = words.isNotEmpty()

    fun matches(genre: String): Boolean {
        val lower = genre.lowercase()
        return words.any { it in lower }
    }

    companion object {
        fun named(name: String?): EgglingForm? = entries.firstOrNull { it.name == name }
    }
}

/** Which forms your reading has earned. Kept free of Android and the database so it can be tested */
object EgglingHabits {
    const val RECENT_DAYS = 30L
    const val WEEK_DAYS = 7L

    private const val GENRE_MIN_CHAPTERS = 5
    private const val BREAK_DAYS = 14L
    private const val BINGE_CHAPTERS = 30
    private const val NEW_SERIES = 5
    private const val STREAK_DAYS = 30
    private const val SLOW_CHAPTERS = 10
    private const val SLOW_CHAPTER_MS = 12 * 60 * 1000L
    private const val CAUGHT_UP_SERIES = 3
    private const val FINISHED_SERIES = 10
    private const val SAVED_CHAPTERS = 100

    /** Less reading than this says nothing about when you like to read */
    private const val MIN_HABIT_SECONDS = 3 * 60 * 60L

    private val nightHours = setOf(23, 0, 1, 2, 3)
    private val earlyHours = setOf(5, 6, 7)
    private val weekend = setOf(DayOfWeek.SATURDAY, DayOfWeek.SUNDAY)

    /** These are about something that just happened, so they show straight away */
    private val fleeting = listOf(EgglingForm.BACK_AFTER_BREAK, EgglingForm.BINGE_READER, EgglingForm.SERIES_HOPPER)

    data class Facts(
        val today: LocalDate,
        val days: Map<LocalDate, DayStats> = emptyMap(),
        /** Time spent on each chapter of the last [RECENT_DAYS] days, in millis */
        val chapterTimes: List<Long> = emptyList(),
        /** Series started in the last [WEEK_DAYS] days */
        val newSeries: Int = 0,
        /** Ongoing series you're up to date with and read lately */
        val caughtUp: Int = 0,
        /** Ended series you've read all of */
        val finished: Int = 0,
        /** Chapters downloaded */
        val saved: Int = 0,
        val rereading: Boolean = false,
    )

    /** The genre at least 40% of your recent chapters share, given each chapter's genres */
    fun genre(chapters: List<List<String>>): EgglingForm? {
        if (chapters.size < GENRE_MIN_CHAPTERS) return null
        val counts = EgglingForm.entries.filter { it.fromGenre }
            .associateWith { form -> chapters.count { genres -> genres.any(form::matches) } }
        return counts.maxByOrNull { it.value }?.takeIf { it.value * 10 >= chapters.size * 4 }?.key
    }

    fun met(facts: Facts): Set<EgglingForm> = buildSet {
        val today = facts.today
        val readDays = facts.days.filterValues { it.counts }.keys.filter { it <= today }.sorted()
        val recent = facts.days.filterKeys { it > today.minusDays(RECENT_DAYS) && it <= today }

        val last = readDays.lastOrNull()
        val before = readDays.getOrNull(readDays.size - 2)
        if (last != null && before != null && last >= today.minusDays(1) && before <= last.minusDays(BREAK_DAYS)) {
            add(EgglingForm.BACK_AFTER_BREAK)
        }
        if (listOf(today, today.minusDays(1)).any { (facts.days[it]?.chapters ?: 0) >= BINGE_CHAPTERS }) {
            add(EgglingForm.BINGE_READER)
        }
        if (facts.newSeries >= NEW_SERIES) add(EgglingForm.SERIES_HOPPER)
        if (facts.rereading) add(EgglingForm.RE_READER)
        if (EggikuReadingLog.streak(facts.days, today).current >= STREAK_DAYS) add(EgglingForm.STREAK_KEEPER)

        val hours = LongArray(24)
        recent.values.forEach { day ->
            day.hours.forEach { (hour, seconds) ->
                if (hour in 0..23) hours[hour] += seconds
            }
        }
        if (hours.sum() >= MIN_HABIT_SECONDS) {
            if (nightHours.sumOf { hours[it] } * 2 >= hours.sum()) add(EgglingForm.NIGHT_READER)
            if (earlyHours.sumOf { hours[it] } * 2 >= hours.sum()) add(EgglingForm.EARLY_BIRD)
        }
        val seconds = recent.values.sumOf { it.seconds }
        val weekendSeconds = recent.filterKeys { it.dayOfWeek in weekend }.values.sumOf { it.seconds }
        if (seconds >= MIN_HABIT_SECONDS && weekendSeconds * 10 >= seconds * 6) add(EgglingForm.WEEKEND_READER)

        val times = facts.chapterTimes.sorted()
        if (times.size >= SLOW_CHAPTERS && times[times.size / 2] >= SLOW_CHAPTER_MS) add(EgglingForm.SLOW_READER)
        if (facts.caughtUp >= CAUGHT_UP_SERIES) add(EgglingForm.CLIFFHANGER)
        if (facts.finished >= FINISHED_SERIES) add(EgglingForm.COMPLETIONIST)
        if (facts.saved >= SAVED_CHAPTERS) add(EgglingForm.HOARDER)
    }

    /** The form to show today: something that just happened, or else a different one that fits each day */
    fun pick(met: Set<EgglingForm>, genre: EgglingForm?, today: LocalDate): EgglingForm? {
        fleeting.firstOrNull { it in met }?.let { return it }
        val fits = listOfNotNull(genre) + met.sorted()
        if (fits.isEmpty()) return null
        return fits[today.toEpochDay().mod(fits.size)]
    }
}
// KMK <--
