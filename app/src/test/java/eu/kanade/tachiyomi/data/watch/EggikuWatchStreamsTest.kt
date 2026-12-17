package eu.kanade.tachiyomi.data.watch

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

// KMK -->
class EggikuWatchStreamsTest {

    private val anime = listOf(
        JfMediaStream(index = 0, type = "Video"),
        JfMediaStream(index = 1, type = "Audio", language = "jpn", isDefault = true),
        JfMediaStream(index = 2, type = "Audio", language = "eng"),
        JfMediaStream(index = 3, type = "Subtitle", language = "eng", isForced = true),
        JfMediaStream(index = 4, type = "Subtitle", language = "eng", isDefault = true),
        JfMediaStream(index = 5, type = "Subtitle", language = "fre"),
    )

    @Test
    fun `remembered dub is picked when the show has it`() {
        EggikuWatchStreams.pickAudio(anime, "eng")?.index shouldBe 2
        // The player names languages with two letters
        EggikuWatchStreams.pickAudio(anime, EggikuWatchStreams.normalize("en")!!)?.index shouldBe 2
    }

    @Test
    fun `falls back to the default audio`() {
        EggikuWatchStreams.pickAudio(anime, "")?.index shouldBe 1
        EggikuWatchStreams.pickAudio(anime, "deu")?.index shouldBe 1
    }

    @Test
    fun `subtitles off, default, or by language`() {
        EggikuWatchStreams.pickSubtitle(anime, EggikuWatchStreams.SUBTITLES_OFF) shouldBe null
        EggikuWatchStreams.pickSubtitle(anime, "")?.index shouldBe 4
        // Full subtitles over signs-only ones
        EggikuWatchStreams.pickSubtitle(anime, "eng")?.index shouldBe 4
        // Older 3-letter codes match the newer ones and the player's 2-letter ones
        EggikuWatchStreams.pickSubtitle(anime, EggikuWatchStreams.normalize("fr")!!)?.index shouldBe 5
        EggikuWatchStreams.pickSubtitle(anime, "spa") shouldBe null
    }

    @Test
    fun `remembered language is one spelling`() {
        EggikuWatchStreams.rememberedLanguage(anime[5]) shouldBe "fra"
        EggikuWatchStreams.rememberedLanguage(JfMediaStream(index = 9, type = "Audio", language = "und")) shouldBe ""
        EggikuWatchStreams.normalize("ja") shouldBe "jpn"
    }
}
// KMK <--
