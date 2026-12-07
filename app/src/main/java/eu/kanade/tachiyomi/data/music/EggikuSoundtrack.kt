package eu.kanade.tachiyomi.data.music

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File
import java.time.LocalDate

// KMK -->
/**
 * Eggiku series soundtracks: which songs you play while reading each series. A song counts once
 * it has played for 30 seconds in the reader. Kept on the phone only, in one small file.
 */
object EggikuSoundtrack {

    data class Song(val title: String, val artist: String, val plays: Int)

    @Serializable
    private data class Store(
        /** Series id -> song key -> plays */
        val series: Map<String, Map<String, Int>> = emptyMap(),
        /** Day (yyyy-MM-dd) -> song key -> plays, for recaps */
        val days: Map<String, Map<String, Int>> = emptyMap(),
    )

    private const val COUNT_AFTER_MS = 30_000L
    private const val CHECK_MS = 5_000L
    private const val SEP = '\t'

    private val json = Json { ignoreUnknownKeys = true }
    private var store: Store? = null
    private var file: File? = null

    private val mutableVersion = MutableStateFlow(0)

    /** Bumps whenever a play is counted, so screens can refresh */
    val version: StateFlow<Int> = mutableVersion.asStateFlow()

    /** Watches what plays while a series is open in the reader; runs until cancelled */
    suspend fun track(context: Context, mangaId: Long) {
        val app = context.applicationContext
        var key: String? = null
        var playedMs = 0L
        var counted = false
        while (true) {
            delay(CHECK_MS)
            val now = EggikuMusic.nowPlaying.value
            if (now == null || !now.isPlaying || now.title.isBlank()) continue
            val songKey = "${now.title}$SEP${now.artist}"
            if (songKey != key) {
                key = songKey
                playedMs = 0L
                counted = false
            }
            playedMs += CHECK_MS
            if (!counted && playedMs >= COUNT_AFTER_MS) {
                counted = true
                withContext(Dispatchers.IO) { record(app, mangaId, songKey) }
            }
        }
    }

    /** The series' most played songs while reading it */
    fun topForSeries(context: Context, mangaId: Long, limit: Int = 3): List<Song> =
        load(context).series[mangaId.toString()].orEmpty().toSongs(limit)

    /** The most played songs while reading between two days (inclusive) */
    fun topBetween(context: Context, from: LocalDate, to: LocalDate, limit: Int = 3): List<Song> {
        val totals = mutableMapOf<String, Int>()
        load(context).days.forEach { (day, songs) ->
            val date = runCatching { LocalDate.parse(day) }.getOrNull() ?: return@forEach
            if (date.isBefore(from) || date.isAfter(to)) return@forEach
            songs.forEach { (song, plays) -> totals[song] = (totals[song] ?: 0) + plays }
        }
        return totals.toSongs(limit)
    }

    private fun Map<String, Int>.toSongs(limit: Int): List<Song> = entries
        .sortedByDescending { it.value }
        .take(limit)
        .map { Song(it.key.substringBefore(SEP), it.key.substringAfter(SEP, ""), it.value) }

    @Synchronized
    private fun record(context: Context, mangaId: Long, songKey: String) {
        val current = load(context)
        val id = mangaId.toString()
        val day = LocalDate.now().toString()
        val seriesSongs = current.series[id].orEmpty().toMutableMap()
        seriesSongs[songKey] = (seriesSongs[songKey] ?: 0) + 1
        val daySongs = current.days[day].orEmpty().toMutableMap()
        daySongs[songKey] = (daySongs[songKey] ?: 0) + 1
        // Keep about two years of days
        val cutoff = LocalDate.now().minusDays(800).toString()
        val updated = Store(
            series = current.series + (id to seriesSongs),
            days = (current.days + (day to daySongs)).filterKeys { it >= cutoff },
        )
        store = updated
        runCatching {
            val target = storeFile(context)
            val tmp = File(target.parentFile, target.name + ".tmp")
            tmp.writeText(json.encodeToString(Store.serializer(), updated))
            tmp.renameTo(target)
        }
        mutableVersion.value++
    }

    @Synchronized
    private fun load(context: Context): Store {
        store?.let { return it }
        val loaded = runCatching {
            storeFile(context).takeIf { it.exists() }?.readText()?.let { json.decodeFromString(Store.serializer(), it) }
        }.getOrNull() ?: Store()
        store = loaded
        return loaded
    }

    private fun storeFile(context: Context): File =
        file ?: File(context.applicationContext.filesDir, "eggiku_soundtrack.json").also { file = it }
}
// KMK <--
