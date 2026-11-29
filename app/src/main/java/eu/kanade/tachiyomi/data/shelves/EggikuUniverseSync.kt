package eu.kanade.tachiyomi.data.shelves

import android.content.Context
import androidx.core.content.ContextCompat
import eu.kanade.domain.manga.interactor.UpdateManga
import eu.kanade.tachiyomi.R
import eu.kanade.tachiyomi.data.download.EggikuCoolEgg
import eu.kanade.tachiyomi.data.duplicates.EggikuDuplicates
import eu.kanade.tachiyomi.data.notification.Notifications
import eu.kanade.tachiyomi.network.GET
import eu.kanade.tachiyomi.network.NetworkHelper
import eu.kanade.tachiyomi.network.POST
import eu.kanade.tachiyomi.network.awaitSuccess
import eu.kanade.tachiyomi.network.jsonMime
import eu.kanade.tachiyomi.source.CatalogueSource
import eu.kanade.tachiyomi.source.model.SManga
import eu.kanade.tachiyomi.ui.main.EggikuOpen
import eu.kanade.tachiyomi.util.system.notify
import exh.log.xLogE
import exh.source.MERGED_SOURCE_ID
import kotlinx.coroutines.delay
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject
import mihon.domain.manga.model.toDomainManga
import okhttp3.RequestBody.Companion.toRequestBody
import tachiyomi.core.common.i18n.pluralStringResource
import tachiyomi.core.common.preference.Preference
import tachiyomi.core.common.preference.PreferenceStore
import tachiyomi.core.common.util.lang.withIOContext
import tachiyomi.domain.category.interactor.CreateCategoryWithName
import tachiyomi.domain.category.interactor.GetCategories
import tachiyomi.domain.category.interactor.SetMangaCategories
import tachiyomi.domain.manga.interactor.GetLibraryManga
import tachiyomi.domain.manga.interactor.GetManga
import tachiyomi.domain.manga.interactor.NetworkToLocalManga
import tachiyomi.domain.manga.model.Manga
import tachiyomi.domain.source.service.SourceManager
import tachiyomi.domain.track.interactor.GetTracks
import tachiyomi.i18n.kmk.KMR
import tachiyomi.source.local.isLocal
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get
import java.util.concurrent.TimeUnit

// KMK -->

/**
 * Eggiku Universe, done for you. Each series in the library is looked up on MangaUpdates (which
 * knows webtoon spin-offs best) and AniList, using your tracker for either if you have one and
 * every alternate title otherwise. Official sequels, prequels, spin-offs and side stories get
 * linked up. Ones already in the library are linked; the rest are searched for in the series' own
 * source and then your most-used sources, and added to the library in their own "Universe"
 * category so your categories are never touched. Anything that can't be found anywhere is listed
 * on the series page with a button to search for it yourself.
 */
object EggikuUniverseSync {

    private const val ANILIST_URL = "https://graphql.anilist.co"
    private const val MU_URL = "https://api.mangaupdates.com/v1"
    private const val ANILIST_TRACKER_ID = 2L
    private const val MAL_TRACKER_ID = 1L
    private const val MU_TRACKER_ID = 7L
    private const val CATEGORY_NAME = "Universe"
    private const val ID_ADDED = -1923

    /** Series looked up per daily run, and how long until a series is looked up again */
    private const val PER_RUN = 20
    private val RECHECK_MS = TimeUnit.DAYS.toMillis(14)

    /** Go easy on AniList, MangaUpdates and sources */
    private const val REQUEST_GAP_MS = 1_500L

    /** Related series looked up in detail per series, and other sources searched for each */
    private const val MAX_RELATED = 10
    private const val MAX_OTHER_SOURCES = 4

    private val json = Json { ignoreUnknownKeys = true }
    private val preferenceStore: PreferenceStore by lazy { Injekt.get() }

    fun enabled() = preferenceStore.getBoolean("eggiku_universe_auto", true)

    /** Series id -> when it was last looked up */
    private fun checkedPref() = preferenceStore.getString(Preference.appStateKey("eggiku_universe_checked"), "")

    private fun lastRun() = preferenceStore.getLong(Preference.appStateKey("eggiku_universe_last_run"), 0L)

    @Serializable
    private data class Checked(val at: Map<Long, Long> = emptyMap())

    /** An official relation of a series. [reversed] means the series is the spin-off of this one */
    private data class Related(
        val kind: EggikuShelves.Kind,
        val titles: List<String>,
        val reversed: Boolean = false,
    )

    /** What a check did, for the "Linked 2, added 1, couldn't find 1" message */
    data class Outcome(
        val found: Int = 0,
        val linked: Int = 0,
        val added: List<String> = emptyList(),
        val missing: Int = 0,
        val lookedUp: Boolean = true,
    ) {
        operator fun plus(other: Outcome) = Outcome(
            found = found + other.found,
            linked = linked + other.linked,
            added = added + other.added,
            missing = missing + other.missing,
            lookedUp = lookedUp || other.lookedUp,
        )
    }

    /** Daily run over the library; [force] checks everything due right now */
    suspend fun run(context: Context, force: Boolean = false): Int = withIOContext {
        if (!enabled().get() && !force) return@withIOContext 0
        val now = System.currentTimeMillis()
        if (!force && now - lastRun().get() < TimeUnit.HOURS.toMillis(20)) return@withIOContext 0
        // Network lookups and adding series can wait for a cool phone
        if (!force && EggikuCoolEgg.current(context) != EggikuCoolEgg.Heat.COOL) return@withIOContext 0
        lastRun().set(now)

        val checked = loadChecked()
        val library = Injekt.get<GetLibraryManga>().await().distinctBy { it.id }
        val todo = library
            .filter { !it.manga.isLocal() && it.manga.source != MERGED_SOURCE_ID }
            .filter { force || now - (checked[it.id] ?: 0L) > RECHECK_MS }
            .sortedByDescending { it.lastRead }
            .take(PER_RUN)

        var total = Outcome(lookedUp = false)
        for (series in todo) {
            checked[series.id] = now
            total += checkSeries(series.manga)
        }
        saveChecked(checked)
        notifyAdded(context, total.added)
        total.added.size
    }

    /** Checks one series right away (the button on the series page) */
    suspend fun checkNow(context: Context, mangaId: Long): Outcome = withIOContext {
        val manga = Injekt.get<GetManga>().await(mangaId) ?: return@withIOContext Outcome(lookedUp = false)
        if (manga.isLocal() || manga.source == MERGED_SOURCE_ID) return@withIOContext Outcome(lookedUp = false)
        val outcome = checkSeries(manga)
        val checked = loadChecked()
        checked[mangaId] = System.currentTimeMillis()
        saveChecked(checked)
        notifyAdded(context, outcome.added)
        outcome
    }

    private fun loadChecked(): MutableMap<Long, Long> = try {
        json.decodeFromString<Checked>(checkedPref().get().ifBlank { "{}" }).at.toMutableMap()
    } catch (_: Exception) {
        mutableMapOf()
    }

    private fun saveChecked(checked: Map<Long, Long>) = checkedPref().set(json.encodeToString(Checked(checked)))

    private suspend fun checkSeries(series: Manga): Outcome {
        val related = try {
            relationsFor(series)
        } catch (e: Exception) {
            xLogE("Eggiku universe: lookup failed for ${series.title}", e)
            null
        } ?: return Outcome(lookedUp = false)

        val library = Injekt.get<GetLibraryManga>().await().distinctBy { it.id }
        val byTitle = HashMap<String, Long>()
        library.forEach { byTitle[key(it.manga.title)] = it.id }
        val sourceIds = rankedSources(series, library.map { it.manga.source })

        var linked = 0
        val added = mutableListOf<String>()
        val missing = mutableListOf<EggikuShelves.Missing>()
        for (relation in related) {
            val keys = relation.titles.map(::key).filter { it.length >= 3 }
            val existing = keys.firstNotNullOfOrNull { byTitle[it] }
                ?: library.firstOrNull { item -> relation.titles.any { looseMatch(it, item.manga.title) } }?.id
            if (existing == series.id) continue
            val otherId = existing ?: addFromSources(sourceIds, relation)?.also { newId ->
                keys.forEach { k -> byTitle[k] = newId }
                added += relation.titles.first()
            }
            if (otherId == null) {
                missing += EggikuShelves.Missing(relation.titles.first(), relation.kind.name, relation.titles.take(6))
                continue
            }
            if (otherId !in EggikuShelves.universe(series.id)) {
                if (relation.reversed) {
                    EggikuShelves.link(otherId, series.id, EggikuShelves.Kind.SPINOFF)
                } else {
                    EggikuShelves.link(series.id, otherId, relation.kind)
                }
                linked++
            }
        }
        EggikuShelves.update { store ->
            store.copy(
                missing = if (missing.isEmpty()) store.missing - series.id else store.missing + (series.id to missing),
            )
        }
        return Outcome(found = related.size, linked = linked, added = added, missing = missing.size)
    }

    /** Official relations, MangaUpdates first; null when the series couldn't be found on either */
    private suspend fun relationsFor(series: Manga): List<Related>? {
        val tracks = Injekt.get<GetTracks>().await(series.id)
        val fromMu = try {
            muRelations(series, tracks.firstOrNull { it.trackerId == MU_TRACKER_ID }?.remoteId)
        } catch (e: Exception) {
            xLogE("Eggiku universe: MangaUpdates failed for ${series.title}", e)
            null
        }
        val fromAniList = try {
            aniListRelations(
                series,
                anilistId = tracks.firstOrNull { it.trackerId == ANILIST_TRACKER_ID }?.remoteId,
                malId = tracks.firstOrNull { it.trackerId == MAL_TRACKER_ID }?.remoteId,
            )
        } catch (e: Exception) {
            xLogE("Eggiku universe: AniList failed for ${series.title}", e)
            null
        }
        if (fromMu == null && fromAniList == null) return null
        // Merge, dropping AniList entries MangaUpdates already has
        val merged = fromMu.orEmpty().toMutableList()
        fromAniList.orEmpty().forEach { candidate ->
            val dup = merged.any { have -> have.titles.any { a -> candidate.titles.any { b -> key(a) == key(b) } } }
            if (!dup) merged += candidate
        }
        return merged
    }

    // ---- MangaUpdates ----

    private suspend fun muRelations(series: Manga, trackedId: Long?): List<Related>? {
        val id = trackedId ?: muSearch(series.title) ?: return null
        delay(REQUEST_GAP_MS)
        val details = muSeries(id) ?: return null
        val related = (details["related_series"] as? JsonArray).orEmpty()
        val out = mutableListOf<Related>()
        for (entry in related) {
            if (out.size >= MAX_RELATED) break
            val obj = entry as? JsonObject ?: continue
            val (kind, reversed) = when (obj["relation_type"]?.jsonPrimitive?.contentOrNull?.lowercase()) {
                "spin-off", "spin off", "spinoff" -> EggikuShelves.Kind.SPINOFF to false
                "sequel" -> EggikuShelves.Kind.SEQUEL to false
                "prequel" -> EggikuShelves.Kind.PREQUEL to false
                "side story" -> EggikuShelves.Kind.SIDE_STORY to false
                "main story" -> EggikuShelves.Kind.SPINOFF to true
                else -> continue
            }
            val name = obj["related_series_name"]?.jsonPrimitive?.contentOrNull ?: continue
            val relatedId = obj["related_series_id"]?.jsonPrimitive?.longOrNull
            // The related entry's own alternate titles make finding it in sources much likelier
            val alternates = if (relatedId != null) {
                delay(REQUEST_GAP_MS)
                try {
                    muSeries(relatedId)?.let(::muTitles).orEmpty()
                } catch (_: Exception) {
                    emptyList()
                }
            } else {
                emptyList()
            }
            out += Related(kind, (listOf(name) + alternates).distinctBy(::key), reversed)
        }
        return out
    }

    /** Best MangaUpdates match for a title: the one whose title or matched alternate title is the same */
    private suspend fun muSearch(title: String): Long? {
        val payload = buildJsonObject {
            put("search", title)
            put("perpage", 10)
        }
        val body = client().newCall(POST("$MU_URL/series/search", body = payload.toString().toRequestBody(jsonMime)))
            .awaitSuccess()
            .use { it.body.string() }
        val results = json.parseToJsonElement(body).jsonObject["results"]?.jsonArray.orEmpty()
        val wanted = key(title)
        val match = results.firstOrNull { result ->
            val obj = result.jsonObject
            val record = obj["record"]?.jsonObject
            key(record?.get("title")?.jsonPrimitive?.contentOrNull.orEmpty()) == wanted ||
                key(obj["hit_title"]?.jsonPrimitive?.contentOrNull.orEmpty()) == wanted
        } ?: return null
        return match.jsonObject["record"]?.jsonObject?.get("series_id")?.jsonPrimitive?.longOrNull
    }

    private suspend fun muSeries(id: Long): JsonObject? {
        val body = client().newCall(GET("$MU_URL/series/$id")).awaitSuccess().use { it.body.string() }
        return json.parseToJsonElement(body) as? JsonObject
    }

    private fun muTitles(series: JsonObject): List<String> {
        val main = series["title"]?.jsonPrimitive?.contentOrNull
        val associated = (series["associated"] as? JsonArray).orEmpty()
            .mapNotNull { (it as? JsonObject)?.get("title")?.jsonPrimitive?.contentOrNull }
        return (listOfNotNull(main) + associated).filter { it.isNotBlank() }
    }

    // ---- AniList ----

    private suspend fun aniListRelations(series: Manga, anilistId: Long?, malId: Long?): List<Related>? {
        val media = when {
            anilistId != null -> aniListQuery(byId = anilistId)
            malId != null -> aniListQuery(byMalId = malId)
            else -> aniListQuery(search = series.title)
                // A title search must really be this series, not just something with a similar name
                ?.takeIf { media -> aniListTitles(media).any { key(it) == key(series.title) } }
        } ?: return null
        delay(REQUEST_GAP_MS)
        val edges = media["relations"]?.jsonObject?.get("edges")?.jsonArray ?: return emptyList()
        return edges.mapNotNull { edge ->
            val obj = edge.jsonObject
            val titles = aniListNode(obj) ?: return@mapNotNull null
            when (obj["relationType"]?.jsonPrimitive?.contentOrNull) {
                "SEQUEL" -> Related(EggikuShelves.Kind.SEQUEL, titles)
                "PREQUEL" -> Related(EggikuShelves.Kind.PREQUEL, titles)
                "SPIN_OFF" -> Related(EggikuShelves.Kind.SPINOFF, titles)
                "SIDE_STORY" -> Related(EggikuShelves.Kind.SIDE_STORY, titles)
                "PARENT" -> Related(EggikuShelves.Kind.SPINOFF, titles, reversed = true)
                else -> null
            }
        }
    }

    private fun aniListNode(edge: JsonObject): List<String>? {
        val node = edge["node"]?.jsonObject ?: return null
        if (node["type"]?.jsonPrimitive?.contentOrNull != "MANGA") return null
        if (node["format"]?.jsonPrimitive?.contentOrNull == "NOVEL") return null
        return aniListTitles(node).takeIf { it.isNotEmpty() }
    }

    private suspend fun aniListQuery(byId: Long? = null, byMalId: Long? = null, search: String? = null): JsonObject? {
        val filter = when {
            byId != null -> "id: \$id"
            byMalId != null -> "idMal: \$id"
            else -> "search: \$search"
        }
        val variablesDecl = if (search != null) "\$search: String" else "\$id: Int"
        val query = """
            query ($variablesDecl) {
              Media($filter, type: MANGA) {
                title { romaji english native }
                synonyms
                relations {
                  edges {
                    relationType
                    node { type format title { romaji english native } synonyms }
                  }
                }
              }
            }
        """.trimIndent()
        val payload = buildJsonObject {
            put("query", query)
            putJsonObject("variables") {
                if (search != null) put("search", search) else put("id", (byId ?: byMalId)!!.toInt())
            }
        }
        val body = client().newCall(POST(ANILIST_URL, body = payload.toString().toRequestBody(jsonMime)))
            .awaitSuccess()
            .use { it.body.string() }
        return json.parseToJsonElement(body).jsonObject["data"]?.jsonObject?.get("Media") as? JsonObject
    }

    private fun aniListTitles(media: JsonObject): List<String> {
        val title = media["title"]?.jsonObject
        val main = listOf("english", "romaji", "native").mapNotNull { title?.get(it)?.jsonPrimitive?.contentOrNull }
        val synonyms = (media["synonyms"] as? JsonArray)?.mapNotNull { it.jsonPrimitive.contentOrNull }.orEmpty()
        return (main + synonyms).filter { it.isNotBlank() }.distinct()
    }

    // ---- Finding and adding ----

    private fun client() = Injekt.get<NetworkHelper>().client

    private fun key(title: String) = EggikuDuplicates.normalize(title)

    /**
     * Same series under a slightly different name: one title holds the other and they're close in
     * length ("Viral Hit" / "Viral Hit (Official)"), so short words don't match long titles.
     */
    private fun looseMatch(a: String, b: String): Boolean {
        val x = key(a)
        val y = key(b)
        if (x.isEmpty() || y.isEmpty()) return false
        if (x == y) return true
        val (short, long) = if (x.length <= y.length) x to y else y to x
        return short.length >= 6 && long.contains(short) && short.length.toFloat() / long.length >= 0.7f
    }

    /** The series' own source first, then the sources you have the most library series from */
    private fun rankedSources(series: Manga, librarySources: List<Long>): List<Long> {
        val others = librarySources
            .filter { it != series.source && it != MERGED_SOURCE_ID }
            .groupingBy { it }
            .eachCount()
            .entries
            .sortedByDescending { it.value }
            .map { it.key }
            .take(MAX_OTHER_SOURCES)
        return listOf(series.source) + others
    }

    private suspend fun addFromSources(sourceIds: List<Long>, relation: Related): Long? {
        val sourceManager = Injekt.get<SourceManager>()
        for (sourceId in sourceIds) {
            val source = sourceManager.get(sourceId) as? CatalogueSource ?: continue
            for (title in relation.titles.take(3)) {
                val results = try {
                    source.getSearchManga(1, title, source.getFilterList()).mangas
                } catch (_: Exception) {
                    null
                }
                delay(REQUEST_GAP_MS)
                if (results.isNullOrEmpty()) continue
                val top = results.take(20)
                val match = top.firstOrNull { result -> relation.titles.any { key(it) == key(result.title) } }
                    ?: top.firstOrNull { result -> relation.titles.any { looseMatch(it, result.title) } }
                    ?: continue
                return addToLibrary(match, source.id)
            }
        }
        return null
    }

    private suspend fun addToLibrary(sManga: SManga, sourceId: Long): Long {
        val manga = Injekt.get<NetworkToLocalManga>().invoke(sManga.toDomainManga(sourceId), updateInfo = false)
        if (manga.favorite) return manga.id
        Injekt.get<UpdateManga>().awaitUpdateFavorite(manga.id, true)
        val categoryId = universeCategoryId() ?: return manga.id
        Injekt.get<SetMangaCategories>().await(manga.id, listOf(categoryId))
        return manga.id
    }

    private suspend fun universeCategoryId(): Long? {
        val getCategories = Injekt.get<GetCategories>()
        getCategories.await().firstOrNull { it.name == CATEGORY_NAME }?.let { return it.id }
        Injekt.get<CreateCategoryWithName>().await(CATEGORY_NAME)
        return getCategories.await().firstOrNull { it.name == CATEGORY_NAME }?.id
    }

    private fun notifyAdded(context: Context, added: List<String>) {
        if (added.isEmpty()) return
        context.notify(ID_ADDED, Notifications.CHANNEL_COMMON) {
            setSmallIcon(R.drawable.ic_komikku)
            setColor(ContextCompat.getColor(context, R.color.ic_launcher))
            setContentTitle(context.pluralStringResource(KMR.plurals.universe_added_title, added.size, added.size))
            setContentText(added.take(3).joinToString())
            setContentIntent(EggikuOpen.pendingIntent(context, ID_ADDED, EggikuOpen.SHELVES, EggikuOpen.SHELF_SPINOFFS))
            setAutoCancel(true)
        }
    }
}
// KMK <--
