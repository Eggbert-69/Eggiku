package eu.kanade.tachiyomi.data.watch

import java.util.Locale

// KMK -->

/**
 * Which audio and subtitle streams a video starts with. The choice is remembered as a language
 * ("jpn", "eng"...) rather than a stream, so picking the dub or turning subtitles off once
 * carries over to every other show and movie.
 */
object EggikuWatchStreams {

    /** Remembered subtitle choice meaning "no subtitles" */
    const val SUBTITLES_OFF = "off"

    fun video(streams: List<JfMediaStream>) = streams.firstOrNull { it.type == "Video" }

    fun audio(streams: List<JfMediaStream>) = streams.filter { it.type == "Audio" }

    fun subtitles(streams: List<JfMediaStream>) = streams.filter { it.type == "Subtitle" }

    /** The audio stream to start with: the remembered language if this video has it, else its default */
    fun pickAudio(streams: List<JfMediaStream>, language: String): JfMediaStream? {
        val audio = audio(streams)
        if (language.isNotEmpty()) audio.firstOrNull { sameLanguage(it.language, language) }?.let { return it }
        return audio.firstOrNull { it.isDefault } ?: audio.firstOrNull()
    }

    /**
     * The subtitle stream to start with, or null for none. [choice] is "" (the video's own default),
     * [SUBTITLES_OFF], or a language. Full subtitles are preferred over forced (signs-only) ones.
     */
    fun pickSubtitle(streams: List<JfMediaStream>, choice: String): JfMediaStream? {
        val subtitles = subtitles(streams)
        return when (choice) {
            SUBTITLES_OFF -> null
            "" -> subtitles.firstOrNull { it.isDefault } ?: subtitles.firstOrNull { it.isForced }
            else -> subtitles.filter { sameLanguage(it.language, choice) }.let { matching ->
                matching.firstOrNull { !it.isForced } ?: matching.firstOrNull()
            }
        }
    }

    /** What to remember after picking [stream]: its language, or "" (the default) when it has none */
    fun rememberedLanguage(stream: JfMediaStream?): String = normalize(stream?.language).orEmpty()

    fun sameLanguage(a: String?, b: String?): Boolean {
        val x = normalize(a) ?: return false
        return x == normalize(b)
    }

    /**
     * One spelling per language: ISO 639-2/T, lower case. Jellyfin uses 3-letter codes (sometimes
     * the older bibliographic ones like "fre"), the player 2-letter ones ("fr").
     */
    fun normalize(code: String?): String? {
        val c = code?.trim()?.lowercase()?.takeIf { it.isNotEmpty() && it != "und" && it != "unknown" } ?: return null
        BIBLIOGRAPHIC[c]?.let { return it }
        val base = c.substringBefore('-').substringBefore('_')
        BIBLIOGRAPHIC[base]?.let { return it }
        return runCatching { Locale.forLanguageTag(base).isO3Language }.getOrNull()?.takeIf { it.isNotEmpty() } ?: base
    }

    private val BIBLIOGRAPHIC = mapOf(
        "alb" to "sqi", "arm" to "hye", "baq" to "eus", "bur" to "mya", "chi" to "zho", "cze" to "ces",
        "dut" to "nld", "fre" to "fra", "geo" to "kat", "ger" to "deu", "gre" to "ell", "ice" to "isl",
        "mac" to "mkd", "mao" to "mri", "may" to "msa", "per" to "fas", "rum" to "ron", "slo" to "slk",
        "tib" to "bod", "wel" to "cym",
    )
}
// KMK <--
