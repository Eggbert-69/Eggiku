package eu.kanade.tachiyomi.data.watch

import eu.kanade.tachiyomi.network.NetworkHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get
import java.io.IOException
import java.util.concurrent.TimeUnit

// KMK -->

/**
 * Eggiku Watch: asking for movies and shows that aren't on the server yet. Talks to the Seerr app
 * the server runs behind `<server>/seerr`. Signing in is automatic: Seerr starts a Jellyfin Quick
 * Connect and the app approves the code with the Jellyfin account it's already signed in with,
 * so nobody types a password. Only Seerr's sign-in cookie is kept.
 */
class EggikuRequests(
    private val jellyfin: EggikuJellyfin = Injekt.get(),
    private val preferences: EggikuWatchPreferences = Injekt.get(),
) {

    class RequestsException(val code: Int, message: String) : IOException(message)

    private val json = Json {
        ignoreUnknownKeys = true
        explicitNulls = false
        coerceInputValues = true
    }

    private val client: OkHttpClient by lazy {
        Injekt.get<NetworkHelper>().client.newBuilder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .build()
    }

    private val signInLock = Mutex()

    private val base: String get() = jellyfin.baseUrl + "/seerr/api/v1"

    private suspend fun call(
        path: String,
        method: String = "GET",
        body: String? = null,
        query: Map<String, Any?> = emptyMap(),
        cookie: String? = preferences.requestsCookie().get(),
        onCookie: (String) -> Unit = {},
    ): String = withContext(Dispatchers.IO) {
        if (jellyfin.baseUrl.isBlank()) throw RequestsException(0, "No server set")
        val url = (base + path).toHttpUrl().newBuilder().apply {
            query.forEach { (k, v) -> if (v != null) addQueryParameter(k, v.toString()) }
        }.build()
        val requestBody = body?.toRequestBody("application/json".toMediaType())
            ?: if (method == "POST") "{}".toRequestBody("application/json".toMediaType()) else null
        val request = Request.Builder()
            .url(url)
            .header("Accept", "application/json")
            .apply { if (!cookie.isNullOrBlank()) header("Cookie", cookie) }
            .method(method, requestBody)
            .build()
        client.newCall(request).execute().use { response ->
            response.headers("Set-Cookie")
                .map { it.substringBefore(';') }
                .firstOrNull { it.startsWith("connect.sid=") }
                ?.let(onCookie)
            val text = response.body.string()
            if (!response.isSuccessful) throw RequestsException(response.code, "HTTP ${response.code}")
            text
        }
    }

    /** True when the server has Seerr set up behind /seerr */
    suspend fun isAvailable(): Boolean = runCatching {
        json.decodeFromString<SeerrPublicSettings>(call("/settings/public", cookie = null)).initialized
    }.getOrDefault(false)

    /** Signs in to Seerr through Jellyfin Quick Connect, approved with this app's own Jellyfin sign-in */
    private suspend fun signIn() = signInLock.withLock {
        val start = json.decodeFromString<SeerrQuickConnect>(
            call("/auth/jellyfin/quickconnect/initiate", method = "POST", cookie = null),
        )
        jellyfin.authorizeQuickConnect(start.code)
        var cookie: String? = null
        call(
            "/auth/jellyfin/quickconnect/authenticate",
            method = "POST",
            body = buildJsonObject { put("secret", start.secret) }.toString(),
            cookie = null,
            onCookie = { cookie = it },
        )
        preferences.requestsCookie().set(cookie ?: throw RequestsException(0, "No sign-in cookie"))
    }

    /** Runs [block], signing in first if there's no cookie yet or the old one ran out */
    private suspend fun <T> signedIn(block: suspend () -> T): T {
        if (preferences.requestsCookie().get().isBlank()) signIn()
        return try {
            block()
        } catch (e: RequestsException) {
            if (e.code != 401 && e.code != 403) throw e
            preferences.requestsCookie().delete()
            signIn()
            block()
        }
    }

    /** Movies and shows matching [term], with whether they're already asked for or on their way */
    suspend fun search(term: String): List<SeerrResult> = signedIn {
        json.decodeFromString<SeerrSearch>(call("/search", query = mapOf("query" to term, "page" to 1)))
            .results
            .filter { it.mediaType == SeerrResult.MOVIE || it.mediaType == SeerrResult.TV }
    }

    /** Asks for a movie, or every season of a show. Returns the media's new status. */
    suspend fun request(result: SeerrResult): Int = signedIn {
        try {
            val body = buildJsonObject {
                put("mediaType", result.mediaType)
                put("mediaId", result.id)
                if (result.mediaType == SeerrResult.TV) put("seasons", "all")
            }
            json.decodeFromString<SeerrRequestResult>(call("/request", method = "POST", body = body.toString()))
                .let { if (it.status == SeerrRequestResult.APPROVED) SeerrMedia.PROCESSING else SeerrMedia.PENDING }
        } catch (e: RequestsException) {
            // Someone already asked for it. (Every season already asked for comes back as a 202, read above as pending.)
            if (e.code == 409) SeerrMedia.PENDING else throw e
        }
    }

    companion object {
        fun posterUrl(path: String?): String? = path?.let { "https://image.tmdb.org/t/p/w342$it" }
    }
}

@Serializable
data class SeerrPublicSettings(val initialized: Boolean = false)

@Serializable
data class SeerrQuickConnect(val code: String, val secret: String)

@Serializable
data class SeerrSearch(val results: List<SeerrResult> = emptyList())

@Serializable
data class SeerrResult(
    val id: Int,
    val mediaType: String = "",
    val title: String? = null,
    val name: String? = null,
    val releaseDate: String? = null,
    val firstAirDate: String? = null,
    val posterPath: String? = null,
    val overview: String? = null,
    val mediaInfo: SeerrMedia? = null,
) {
    val displayName: String get() = title ?: name ?: ""
    val year: String? get() = (releaseDate ?: firstAirDate)?.take(4)?.takeIf { it.length == 4 }
    val status: Int get() = mediaInfo?.status ?: SeerrMedia.UNKNOWN
    val key: String get() = "$mediaType:$id"

    companion object {
        const val MOVIE = "movie"
        const val TV = "tv"
    }
}

@Serializable
data class SeerrMedia(val status: Int = UNKNOWN) {
    companion object {
        const val UNKNOWN = 1
        const val PENDING = 2
        const val PROCESSING = 3
        const val PARTIALLY_AVAILABLE = 4
        const val AVAILABLE = 5
    }
}

@Serializable
data class SeerrRequestResult(@SerialName("status") val status: Int = 1) {
    companion object {
        const val APPROVED = 2
    }
}
// KMK <--
