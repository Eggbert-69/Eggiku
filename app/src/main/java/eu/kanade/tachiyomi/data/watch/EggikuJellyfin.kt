package eu.kanade.tachiyomi.data.watch

import android.media.MediaCodecList
import android.os.Build
import android.os.SystemClock
import android.util.LruCache
import eu.kanade.tachiyomi.BuildConfig
import eu.kanade.tachiyomi.network.NetworkHelper
import eu.kanade.tachiyomi.network.await
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.add
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get
import java.io.IOException
import java.util.UUID
import java.util.concurrent.TimeUnit

// KMK -->

/**
 * Eggiku Watch: a small client for the user's own Jellyfin server. Talks to its REST API with the
 * app's OkHttp client. Only the access token is kept; passwords are sent once to sign in.
 */
class EggikuJellyfin(
    private val preferences: EggikuWatchPreferences = Injekt.get(),
) {

    class JellyfinException(val code: Int, message: String) : IOException(message)

    private val json = Json {
        ignoreUnknownKeys = true
        explicitNulls = false
        coerceInputValues = true
    }

    private val client: OkHttpClient by lazy {
        Injekt.get<NetworkHelper>().client.newBuilder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .build()
    }

    val baseUrl: String get() = preferences.serverUrl().get().trimEnd('/')
    val token: String get() = preferences.accessToken().get()
    val userId: String get() = preferences.userId().get()
    val isSignedIn: Boolean get() = baseUrl.isNotBlank() && token.isNotBlank() && userId.isNotBlank()

    val deviceId: String
        get() {
            val pref = preferences.deviceId()
            return pref.get().ifBlank { UUID.randomUUID().toString().also(pref::set) }
        }

    /** The Authorization header Jellyfin expects from apps */
    fun authHeader(withToken: Boolean = true): String {
        fun clean(s: String) = s.replace("\"", "").replace(",", " ")
        val parts = buildList {
            add("Client=\"Eggiku\"")
            add("Device=\"${clean(Build.MODEL ?: "Android")}\"")
            add("DeviceId=\"$deviceId\"")
            add("Version=\"${clean(BuildConfig.VERSION_NAME)}\"")
            if (withToken && token.isNotBlank()) add("Token=\"$token\"")
        }
        return "MediaBrowser " + parts.joinToString(", ")
    }

    // ---- low level

    private suspend fun call(
        path: String,
        base: String = baseUrl,
        method: String = "GET",
        body: String? = null,
        query: Map<String, Any?> = emptyMap(),
        withToken: Boolean = true,
    ): String = withContext(Dispatchers.IO) {
        if (base.isBlank()) throw JellyfinException(0, "No server set")
        val url = (base.trimEnd('/') + path).toHttpUrl().newBuilder().apply {
            query.forEach { (k, v) -> if (v != null) addQueryParameter(k, v.toString()) }
        }.build()
        val requestBody = body?.toRequestBody("application/json".toMediaType())
            ?: if (method == "POST") "".toRequestBody() else null
        val request = Request.Builder()
            .url(url)
            .header("Authorization", authHeader(withToken))
            .header("Accept", "application/json")
            .method(method, requestBody)
            .build()
        client.newCall(request).await().use { response ->
            val text = response.body.string()
            if (!response.isSuccessful) throw JellyfinException(response.code, "HTTP ${response.code}")
            text
        }
    }

    private suspend inline fun <reified T> get(path: String, query: Map<String, Any?> = emptyMap()): T =
        withContext(Dispatchers.Default) { json.decodeFromString<T>(call(path, query = query)) }

    // ---- connecting and signing in

    /** Checks that [url] is a Jellyfin server; returns its name and version */
    suspend fun ping(url: String): JfPublicInfo =
        json.decodeFromString(call("/System/Info/Public", base = url, withToken = false))

    suspend fun quickConnectEnabled(url: String): Boolean =
        runCatching { call("/QuickConnect/Enabled", base = url, withToken = false).trim() == "true" }.getOrDefault(false)

    suspend fun quickConnectStart(url: String): JfQuickConnect =
        json.decodeFromString(call("/QuickConnect/Initiate", base = url, method = "POST", withToken = false))

    suspend fun quickConnectCheck(url: String, secret: String): JfQuickConnect =
        json.decodeFromString(
            call("/QuickConnect/Connect", base = url, query = mapOf("secret" to secret), withToken = false),
        )

    suspend fun quickConnectFinish(url: String, secret: String): JfAuthResult =
        json.decodeFromString(
            call(
                "/Users/AuthenticateWithQuickConnect",
                base = url,
                method = "POST",
                body = buildJsonObject { put("Secret", secret) }.toString(),
                withToken = false,
            ),
        )

    suspend fun signIn(url: String, username: String, password: String): JfAuthResult =
        json.decodeFromString(
            call(
                "/Users/AuthenticateByName",
                base = url,
                method = "POST",
                body = buildJsonObject {
                    put("Username", username)
                    put("Pw", password)
                }.toString(),
                withToken = false,
            ),
        )

    /** Whether the signed-in account is one of the server's administrators */
    suspend fun isAdmin(): Boolean {
        val me = json.parseToJsonElement(call("/Users/Me")) as? JsonObject ?: return false
        val policy = me["Policy"] as? JsonObject ?: return false
        return (policy["IsAdministrator"] as? kotlinx.serialization.json.JsonPrimitive)?.content == "true"
    }

    /** Approves a Quick Connect code for the signed-in user, the same as typing it in Jellyfin's settings */
    suspend fun authorizeQuickConnect(code: String) {
        call("/QuickConnect/Authorize", method = "POST", query = mapOf("code" to code, "userId" to userId))
    }

    fun saveSession(url: String, serverName: String?, auth: JfAuthResult) {
        preferences.serverUrl().set(url.trimEnd('/'))
        preferences.serverName().set(serverName.orEmpty())
        preferences.accessToken().set(auth.accessToken)
        preferences.userId().set(auth.user.id)
        preferences.userName().set(auth.user.name)
    }

    suspend fun signOut() {
        runCatching { call("/Sessions/Logout", method = "POST") }
        preferences.accessToken().delete()
        preferences.userId().delete()
        preferences.userName().delete()
        preferences.requestsCookie().delete()
        itemCache.evictAll()
        listCache.evictAll()
    }

    // ---- browsing

    private val listFields = "Overview,ProductionYear,Genres,PrimaryImageAspectRatio,ChildCount,RecursiveItemCount,Path,Width,Height"

    // Keep recent pages warm without retaining every title and partial search for the entire session.
    private val itemCache = LruCache<String, JfItem>(512)
    private val listCache = object : LruCache<String, List<JfItem>>(1_024) {
        override fun sizeOf(key: String, value: List<JfItem>) = value.size.coerceAtLeast(1)
    }

    fun cachedItem(id: String): JfItem? = itemCache[id]
    fun cachedList(key: String): List<JfItem>? = listCache[key]

    private fun List<JfItem>.remember(key: String? = null): List<JfItem> = also { list ->
        list.forEach { itemCache.put(it.id, it) }
        if (key != null) listCache.put(key, list)
    }

    suspend fun libraries(): List<JfItem> = get<JfItems>("/UserViews", mapOf("userId" to userId)).items

    suspend fun resume(limit: Int = 12): List<JfItem> = get<JfItems>(
        "/UserItems/Resume",
        mapOf("userId" to userId, "limit" to limit, "mediaTypes" to "Video", "fields" to listFields),
    ).items.remember()

    suspend fun nextUp(limit: Int = 16, seriesId: String? = null): List<JfItem> = get<JfItems>(
        "/Shows/NextUp",
        mapOf(
            "userId" to userId,
            "limit" to limit,
            "seriesId" to seriesId,
            "fields" to listFields,
            "enableResumable" to (seriesId != null),
        ),
    ).items.remember()

    suspend fun latest(parentId: String? = null, limit: Int = 16): List<JfItem> = get<List<JfItem>>(
        "/Items/Latest",
        mapOf("userId" to userId, "parentId" to parentId, "limit" to limit, "fields" to listFields),
    ).remember()

    /**
     * The rows the server's home screen shows (Marvel, Holiday, Comedy…), in the server's order.
     * Null when the server doesn't have the Home Screen Sections plugin.
     */
    suspend fun homeSections(): List<JfHomeSection>? = try {
        get<JfHomeSections>("/HomeScreen/Sections", mapOf("UserId" to userId)).items
    } catch (e: JellyfinException) {
        if (e.code == 401) throw e
        null
    } catch (e: kotlinx.serialization.SerializationException) {
        null
    }

    suspend fun homeSection(section: JfHomeSection): List<JfItem> = get<JfItems>(
        "/HomeScreen/Section/${section.section}",
        mapOf("UserId" to userId, "AdditionalData" to section.additionalData),
    ).items.remember()

    suspend fun items(
        parentId: String?,
        startIndex: Int = 0,
        limit: Int = 60,
        sortBy: String = "SortName",
        sortOrder: String = "Ascending",
        types: String = "Movie,Series,BoxSet,Video",
        // EggFlix leaves 3D movies out of everything but the Oculus shelf
        hide3D: Boolean = false,
    ): JfItems = get<JfItems>(
        "/Items",
        mapOf(
            "userId" to userId,
            "parentId" to parentId,
            "recursive" to true,
            "is3D" to (if (hide3D) false else null),
            "includeItemTypes" to types,
            "sortBy" to sortBy,
            "sortOrder" to sortOrder,
            "startIndex" to startIndex,
            "limit" to limit,
            "fields" to listFields,
            "enableTotalRecordCount" to true,
        ),
    ).also { it.items.remember() }

    /**
     * Every 3D movie: the ones Jellyfin knows are 3D, plus ones only their name gives away
     * ("Avatar 3D", "Gravity.HSBS")
     */
    suspend fun threeD(): List<JfItem> = withContext(Dispatchers.Default) {
        fun find(extra: Map<String, Any?>) = async {
            runCatching {
                get<JfItems>(
                    "/Items",
                    mapOf(
                        "userId" to userId,
                        "recursive" to true,
                        "includeItemTypes" to "Movie,Video",
                        "sortBy" to "SortName",
                        "limit" to 300,
                        "fields" to listFields,
                    ) + extra,
                ).items
            }
        }
        val flagged = find(mapOf("is3D" to true))
        val named = find(mapOf("searchTerm" to "3D"))
        val flaggedItems = flagged.await().getOrThrow()
        (flaggedItems + named.await().getOrDefault(emptyList()).filter { it.is3D })
            .distinctBy { it.id }
            .sortedBy { it.name.lowercase() }
            .remember("3d")
    }

    /**
     * Shows and movies first, best title match on top. Episodes only show up when the episode's own
     * title matches, so typing "Rick" gives the show instead of every Rick and Morty episode.
     */
    suspend fun search(term: String): List<JfItem> = withContext(Dispatchers.Default) {
        suspend fun find(types: String, limit: Int) = get<JfItems>(
            "/Items",
            mapOf(
                "userId" to userId,
                "searchTerm" to term,
                "recursive" to true,
                "includeItemTypes" to types,
                "limit" to limit,
                "fields" to listFields,
            ),
        ).items
        val titles = async { find("Movie,Series", 40) }
        val episodes = async { runCatching { find("Episode", 60) } }
        val needle = term.trim().lowercase()
        fun rank(item: JfItem): Int {
            val name = item.name.lowercase()
            return when {
                name == needle -> 0
                name.startsWith(needle) -> 1
                name.split(' ', '-', ':', '.').any { it.startsWith(needle) } -> 2
                needle in name -> 3
                else -> 4
            }
        }
        val shows = titles.await().sortedBy(::rank)
        val namedEpisodes = episodes.await().getOrDefault(emptyList())
            .filter { needle in it.name.lowercase() }
            .sortedBy(::rank)
            .take(12)
        (shows + namedEpisodes).remember("search:${term.lowercase()}")
    }

    suspend fun item(id: String): JfItem = get<JfItem>("/Items/$id", mapOf("userId" to userId)).also { itemCache.put(id, it) }

    suspend fun seasons(seriesId: String): List<JfItem> =
        get<JfItems>("/Shows/$seriesId/Seasons", mapOf("userId" to userId, "fields" to listFields)).items.remember("seasons:$seriesId")

    suspend fun episodes(seriesId: String, seasonId: String? = null): List<JfItem> = get<JfItems>(
        "/Shows/$seriesId/Episodes",
        mapOf("userId" to userId, "seasonId" to seasonId, "fields" to "Overview,Path"),
    ).items.remember("episodes:$seriesId:$seasonId")

    /** The episode after [episode], if there is one */
    suspend fun nextEpisode(episode: JfItem): JfItem? {
        val seriesId = episode.seriesId ?: return null
        val list = get<JfItems>(
            "/Shows/$seriesId/Episodes",
            mapOf("userId" to userId, "startItemId" to episode.id, "limit" to 2, "fields" to "Overview"),
        ).items
        return list.getOrNull(1)
    }

    // KMK -->
    /** Up to [count] episodes after this one that you haven't watched, in order */
    suspend fun episodesAfter(seriesId: String, episodeId: String, count: Int): List<JfItem> = get<JfItems>(
        "/Shows/$seriesId/Episodes",
        mapOf("userId" to userId, "startItemId" to episodeId, "limit" to count + 1, "fields" to "Overview,Path"),
    ).items.filter { it.id != episodeId && it.userData?.played != true }.take(count)

    /** Small pictures for the timeline, when the server has made them for this video */
    suspend fun previews(itemId: String, sourceId: String): JfPreviews? = runCatching {
        JfPreviews.pick(itemId, sourceId, get<JfTrickplayItem>("/Items/$itemId", mapOf("userId" to userId, "fields" to "Trickplay")))
    }.getOrNull()

    fun previewUrl(previews: JfPreviews, sheet: Int): String =
        "$baseUrl/Videos/${previews.itemId}/Trickplay/${previews.info.width}/$sheet.jpg?mediaSourceId=${previews.sourceId}"

    /** Every movie and episode marked watched, most recent first */
    suspend fun watched(): List<JfItem> {
        val all = mutableListOf<JfItem>()
        while (all.size < MAX_WATCHED) {
            val page = get<JfItems>(
                "/Items",
                mapOf(
                    "userId" to userId,
                    "recursive" to true,
                    "includeItemTypes" to "Movie,Episode",
                    "filters" to "IsPlayed",
                    "sortBy" to "DatePlayed",
                    "sortOrder" to "Descending",
                    "startIndex" to all.size,
                    "limit" to WATCHED_PAGE,
                    "fields" to "Genres",
                    "enableImageTypes" to "Primary",
                    "imageTypeLimit" to 1,
                    "enableTotalRecordCount" to false,
                ),
            ).items
            all += page
            if (page.size < WATCHED_PAGE) break
        }
        return all
    }
    // KMK <--

    /** Intro and credits spots that the server (Intro Skipper) found */
    suspend fun segments(itemId: String): List<JfSegment> = runCatching {
        get<JfSegments>("/MediaSegments/$itemId", mapOf("includeSegmentTypes" to "Intro")).items +
            get<JfSegments>("/MediaSegments/$itemId", mapOf("includeSegmentTypes" to "Outro")).items
    }.getOrDefault(emptyList())

    /** When something was last watched or marked, so screens know their rows are out of date */
    @Volatile
    var changedAt = 0L
        private set

    suspend fun setPlayed(itemId: String, played: Boolean) {
        call("/UserPlayedItems/$itemId", method = if (played) "POST" else "DELETE", query = mapOf("userId" to userId))
        changedAt = SystemClock.elapsedRealtime()
    }

    fun imageUrl(itemId: String, type: String = "Primary", maxWidth: Int = 400, tag: String? = null): String =
        buildString {
            append(baseUrl).append("/Items/").append(itemId).append("/Images/").append(type)
            append("?maxWidth=").append(maxWidth).append("&quality=90")
            if (tag != null) append("&tag=").append(tag)
        }

    /** Poster for a card: the item's own, or its show's for episodes and seasons */
    fun posterUrl(item: JfItem, maxWidth: Int = 400): String? = when {
        item.imageTags["Primary"] != null && !item.isEpisode -> imageUrl(item.id, "Primary", maxWidth, item.imageTags["Primary"])
        item.seriesId != null && item.seriesPrimaryImageTag != null ->
            imageUrl(item.seriesId, "Primary", maxWidth, item.seriesPrimaryImageTag)
        item.imageTags["Primary"] != null -> imageUrl(item.id, "Primary", maxWidth, item.imageTags["Primary"])
        else -> null
    }

    /** Wide picture: an episode's own still, or a backdrop */
    fun wideUrl(item: JfItem, maxWidth: Int = 800): String? = when {
        item.isEpisode && item.imageTags["Primary"] != null -> imageUrl(item.id, "Primary", maxWidth, item.imageTags["Primary"])
        item.backdropImageTags.isNotEmpty() -> imageUrl(item.id, "Backdrop", maxWidth, item.backdropImageTags.first())
        item.parentBackdropItemId != null && item.parentBackdropImageTags.isNotEmpty() ->
            imageUrl(item.parentBackdropItemId, "Backdrop", maxWidth, item.parentBackdropImageTags.first())
        item.imageTags["Thumb"] != null -> imageUrl(item.id, "Thumb", maxWidth, item.imageTags["Thumb"])
        else -> posterUrl(item, maxWidth)
    }

    // ---- playback

    suspend fun playbackInfo(
        itemId: String,
        maxBitrate: Int,
        audioStreamIndex: Int? = null,
        subtitleStreamIndex: Int? = null,
        direct: Boolean = true,
    ): JfPlaybackInfo = withContext(Dispatchers.Default) {
        val bitrate = if (maxBitrate <= 0) ORIGINAL_BITRATE else maxBitrate
        val body = buildJsonObject {
            put("UserId", userId)
            put("MaxStreamingBitrate", bitrate)
            put("EnableDirectPlay", direct)
            put("EnableDirectStream", direct)
            put("EnableTranscoding", true)
            put("AutoOpenLiveStream", true)
            if (audioStreamIndex != null) put("AudioStreamIndex", audioStreamIndex)
            if (subtitleStreamIndex != null) put("SubtitleStreamIndex", subtitleStreamIndex)
            put("DeviceProfile", deviceProfile(bitrate))
        }
        json.decodeFromString<JfPlaybackInfo>(
            call("/Items/$itemId/PlaybackInfo", method = "POST", body = body.toString(), query = mapOf("userId" to userId)),
        )
    }

    fun directStreamUrl(itemId: String, source: JfMediaSource, playSessionId: String?): String =
        "$baseUrl/Videos/$itemId/stream?static=true&mediaSourceId=${source.id}" +
            (playSessionId?.let { "&playSessionId=$it" } ?: "")

    suspend fun reportStart(body: JsonObject) = runCatching { call("/Sessions/Playing", method = "POST", body = body.toString()) }
    suspend fun reportProgress(body: JsonObject) =
        runCatching { call("/Sessions/Playing/Progress", method = "POST", body = body.toString()) }
    suspend fun reportStopped(body: JsonObject) =
        runCatching { call("/Sessions/Playing/Stopped", method = "POST", body = body.toString()) }
            .also { changedAt = SystemClock.elapsedRealtime() }

    /** Tells the server to stop converting a video we're done with, so the PC isn't busy for nothing */
    suspend fun stopTranscoding(playSessionId: String) = runCatching {
        call("/Videos/ActiveEncodings", method = "DELETE", query = mapOf("deviceId" to deviceId, "playSessionId" to playSessionId))
    }

    /**
     * What this phone can play without the server converting it. Built from the phone's own decoders,
     * so 4K HEVC 10-bit plays as the original file on phones that can handle it.
     */
    private val decoders by lazy {
        runCatching {
            MediaCodecList(MediaCodecList.REGULAR_CODECS).codecInfos.filter { !it.isEncoder }.flatMap { it.supportedTypes.toList() }
                .map { it.lowercase() }.toSet()
        }.getOrDefault(emptySet())
    }

    private fun deviceProfile(maxBitrate: Int): JsonObject {
        val video = buildList {
            add("h264")
            if ("video/hevc" in decoders) add("hevc")
            if ("video/x-vnd.on2.vp9" in decoders) add("vp9")
            if ("video/av01" in decoders) add("av1")
            if ("video/mpeg2" in decoders) add("mpeg2video")
        }.joinToString(",")
        val audio = buildList {
            addAll(listOf("aac", "mp3", "flac", "opus", "vorbis", "alac", "pcm_s16le", "pcm_s24le"))
            if ("audio/ac3" in decoders) add("ac3")
            if ("audio/eac3" in decoders) add("eac3")
            if ("audio/vnd.dts" in decoders) add("dts")
        }.joinToString(",")
        return buildJsonObject {
            put("Name", "Eggiku")
            put("MaxStreamingBitrate", maxBitrate)
            put("MaxStaticBitrate", ORIGINAL_BITRATE)
            putJsonArray("DirectPlayProfiles") {
                add(
                    buildJsonObject {
                        put("Container", "mkv,mp4,m4v,mov,webm")
                        put("Type", "Video")
                        put("VideoCodec", video)
                        put("AudioCodec", audio)
                    },
                )
            }
            putJsonArray("TranscodingProfiles") {
                add(
                    buildJsonObject {
                        put("Container", "ts")
                        put("Type", "Video")
                        put("VideoCodec", if ("hevc" in video) "hevc,h264" else "h264")
                        put("AudioCodec", "aac,mp3" + if ("ac3" in audio) ",ac3,eac3" else "")
                        put("Protocol", "hls")
                        put("Context", "Streaming")
                        put("MaxAudioChannels", "6")
                        put("MinSegments", 1)
                        put("BreakOnNonKeyFrames", true)
                    },
                )
            }
            put("ContainerProfiles", buildJsonArray { })
            put("CodecProfiles", buildJsonArray { })
            putJsonArray("SubtitleProfiles") {
                // Text subtitles come as separate files the player draws itself; picture subtitles
                // (PGS/DVD) are drawn into the video by the server when they're turned on
                for (format in listOf("srt", "subrip", "ass", "ssa", "vtt", "webvtt")) {
                    add(
                        buildJsonObject {
                            put("Format", format)
                            put("Method", "External")
                        },
                    )
                }
                for (format in listOf("pgssub", "dvdsub", "dvbsub")) {
                    add(
                        buildJsonObject {
                            put("Format", format)
                            put("Method", "Encode")
                        },
                    )
                }
            }
        }
    }

    companion object {
        /** "Original" quality: high enough that the server never converts just for bitrate */
        const val ORIGINAL_BITRATE = 200_000_000

        // KMK -->
        private const val WATCHED_PAGE = 500
        private const val MAX_WATCHED = 10_000
        // KMK <--
    }
}
// KMK <--
