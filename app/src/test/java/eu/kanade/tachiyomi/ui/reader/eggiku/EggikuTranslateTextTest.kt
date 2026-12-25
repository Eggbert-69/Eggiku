package eu.kanade.tachiyomi.ui.reader.eggiku

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class EggikuTranslateTextTest {

    @Test
    fun `reads a normal answer`() {
        EggikuGemini.readAnswer("""[{"id":"p0.0","text":"Hi"},{"id":"[p0.1]","text":" Bye "}]""") shouldBe
            mapOf("p0.0" to "Hi", "p0.1" to "Bye")
    }

    @Test
    fun `an answer cut off partway keeps the lines that arrived`() {
        EggikuGemini.readAnswer("""[{"id":"p0.0","text":"Hi"},{"id":"p0.1","text":"Wait \"here\""},{"id":"p0.2","te""") shouldBe
            mapOf("p0.0" to "Hi", "p0.1" to "Wait \"here\"")
    }

    @Test
    fun `an answer that isn't a list gives nothing`() {
        EggikuGemini.readAnswer("Sorry, I can't do that") shouldBe emptyMap()
    }

    @Test
    fun `each reader only counts its own writing`() {
        ownLetters("ko", "안녕하세요 hello") shouldBe 5
        ownLetters("ko", "おはよう") shouldBe 0
        ownLetters("ja", "今日はいい天気") shouldBe 7
        // Only shared characters: that's Chinese
        ownLetters("ja", "今天天气很好") shouldBe 0
        ownLetters("zh", "今天天气很好") shouldBe 6
        ownLetters("zh", "今日はいい天気") shouldBe 0
    }
}
