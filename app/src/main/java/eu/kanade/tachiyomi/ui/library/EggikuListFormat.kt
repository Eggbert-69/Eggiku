// KMK -->
package eu.kanade.tachiyomi.ui.library

import tachiyomi.domain.chapter.model.Chapter

internal data class ListLine(val title: String, val range: String, val numbers: List<String>)
internal data class ListDraft(val name: String, val lines: List<ListLine>)

internal object EggikuListFormat {
    private val number = Regex("""\d{1,6}(?:\.\d{1,5})?""")
    private val prefix = Regex("""^(?:[-*•]|\d+[.)])\s+""")
    private val explicit = Regex("""(?i)(?:#|\bissue\s*|\bch(?:apter)?\.?\s*)(\d+(?:\.\d+)?)\b""")
    private val year = Regex("""\(((?:19|20)\d{2})\b""")

    fun yearOf(title: String) = year.find(title)?.groupValues?.get(1)

    fun parse(input: String): ListDraft {
        require(input.length <= 100_000)
        val rows = input.lineSequence().map { it.trim().replaceFirst(prefix, "") }
            .filter { it.isNotEmpty() && !it.startsWith("\u0060\u0060\u0060") }.toList()
        require(rows.size in 2..501 && rows.first().startsWith("List:", true))
        val name = rows.first().substringAfter(':').trim()
        require(name.isNotEmpty())
        var count = 0
        return ListDraft(
            name,
            rows.drop(1).map { raw ->
                val title = raw.substringBefore('|').trim()
                require(title.isNotBlank() && !title.startsWith("List:", true))
                val range = raw.substringAfter('|', "").replace("#", "").replace('–', '-').replace('—', '-').trim()
                require('|' !in raw || range.isNotBlank())
                val numbers = if (range.isEmpty()) {
                    emptyList()
                } else {
                    range.split(',').flatMap { part ->
                        val ends = part.split('-').map { it.trim() }
                        require(ends.size <= 2 && ends.all { number.matches(it) })
                        if (ends.size == 1) {
                            count++
                            require(count <= 5000)
                            ends
                        } else {
                            val start = ends.first().toInt()
                            val end = ends.last().toInt()
                            require(start <= end)
                            count += end - start + 1
                            require(count <= 5000)
                            (start..end).map { it.toString() }
                        }
                    }
                }
                ListLine(title, range, numbers)
            },
        )
    }

    private val collection = Regex("""(?i)\b(?:tpb|trade paperback|omnibus|compilation|complete collection|collected edition|collected issues|hardcover|box set|tbd|to be determined)\b|(?:#|\b(?:issues?|chapters?)\s*#?|^\s*)\d+\s*[-–—]\s*#?\d+\b""")
    private val special = Regex("""(?i)\b(?:annuals?|specials?|one[- ]shot|tbd|to be determined)\b""")
    private val dates = Regex("""\b(?:19|20)\d{2}[-–—](?:(?:19|20)\d{2}|\d{1,2}-\d{1,2})\b""")

    fun excluded(title: String, label: String): Boolean {
        val cleaned = label.replace(title, "", ignoreCase = true).replace(dates, "").trim()
        if (collection.containsMatchIn(cleaned)) return true
        return special.findAll(cleaned).any { !title.contains(it.value, ignoreCase = true) }
    }

    fun options(line: ListLine, chapters: List<Chapter>): List<Pair<String, List<Chapter>>> {
        val byNumber = chapters.filterNot { excluded(line.title, it.name) }.groupBy {
            it.chapterNumber.takeIf { n -> n >= 0 } ?: explicit.find(it.name)?.groupValues?.get(1)?.toDoubleOrNull()
        }
        if (line.numbers.isNotEmpty()) return line.numbers.map { it to byNumber[it.toDouble()].orEmpty() }
        return byNumber.keys.filterNotNull().sorted().map { n ->
            n.toString().removeSuffix(".0") to byNumber.getValue(n)
        } + byNumber[null].orEmpty().sortedByDescending { it.sourceOrder }.map { it.name to listOf(it) }
    }
}
// KMK <--
