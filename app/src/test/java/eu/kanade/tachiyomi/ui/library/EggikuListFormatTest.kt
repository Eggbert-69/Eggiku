// KMK -->
package eu.kanade.tachiyomi.ui.library

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test
import tachiyomi.domain.chapter.model.Chapter

class EggikuListFormatTest {
    @Test
    fun repeatedRunsAndZero() {
        val order = EggikuListFormat.parse(
            """
            List: Import test
            Secret Wars (2015) | 1-2
            Civil War II (2016) | 0
            Secret Wars (2015) | 3
            """.trimIndent(),
        )
        order.lines.map { it.title }.distinct().size shouldBe 2
        order.lines.flatMap { it.numbers } shouldBe listOf("1", "2", "0", "3")
        EggikuListFormat.yearOf(order.lines.last().title) shouldBe "2015"
    }

    @Test
    fun rejectsMalformedAndOversizedImports() {
        for (line in listOf("A | 2-1", "A | 1-999999", "A |", "A | bad", "| 1")) {
            runCatching { EggikuListFormat.parse("List: Test\n$line") }.isFailure shouldBe true
        }
    }

    @Test
    fun readsWhatChatbotsActuallySend() {
        val fence = "\u0060\u0060\u0060"
        val order = EggikuListFormat.parse(
            """
            Sure! Here's your reading order:
            $fence
            **List: Infinity (2013)**
            | Series | Issues | Total |
            |---|---|---|
            | Avengers (2012) | #14–17 | 44 |
            2. New Avengers (2013) | issues 7 and 8 | 33 issues
            - Infinity (2013) | 1
            Thanos Rising (2013)
            $fence
            Let me know if you'd like the epilogue too!
            """.trimIndent(),
        )
        order.name shouldBe "Infinity (2013)"
        order.lines.map { it.title } shouldBe listOf("Avengers (2012)", "New Avengers (2013)", "Infinity (2013)", "Thanos Rising (2013)")
        order.lines.map { it.numbers } shouldBe listOf(listOf("14", "15", "16", "17"), listOf("7", "8"), listOf("1"), emptyList())
        order.lines.map { it.total } shouldBe listOf(44, 33, null, null)
    }

    @Test
    fun ambiguityAndGapsStayVisible() {
        val line = EggikuListFormat.parse("List: Test\nA | #0–2,3.1").lines.single()
        val chapters = listOf(0.0, 1.0, 1.0, 3.1).map { Chapter.create().copy(chapterNumber = it) }
        EggikuListFormat.options(line, chapters).map { it.second.size } shouldBe listOf(1, 2, 0, 1)
    }

    @Test
    fun wholeSeriesOrdersNumerically() {
        val line = EggikuListFormat.parse("List: Test\nA").lines.single()
        val chapters = listOf(10.0, 2.0, 1.0).map { Chapter.create().copy(chapterNumber = it) }
        EggikuListFormat.options(line, chapters).map { it.first } shouldBe listOf("1", "2", "10")
    }
}
// KMK <--
