// KMK -->
package eu.kanade.tachiyomi.ui.library

import tachiyomi.domain.chapter.model.Chapter

/** [total] is how many issues the whole series ran for, which tells same-named series apart */
internal data class ListLine(val title: String, val range: String, val numbers: List<String>, val total: Int? = null)
internal data class ListDraft(val name: String, val lines: List<ListLine>)

internal object EggikuListFormat {
    private val number = Regex("""\d{1,6}(?:\.\d{1,5})?""")
    private val prefix = Regex("""^(?:[-*•]|\d+[.)])\s+""")
    private val explicit = Regex("""(?i)(?:#|\bissue\s*|\bch(?:apter)?\.?\s*)(\d+(?:\.\d+)?)\b""")
    private val year = Regex("""\(((?:19|20)\d{2})\b""")

    fun yearOf(title: String) = year.find(title)?.groupValues?.get(1)

    fun alternateQueries(query: String): List<String> {
        val plain = query.replace(".", "").replace(Regex("""[^\p{L}\p{N}]+"""), " ").trim()
        val variants = listOf(
            query.replace(Regex("""(?i)\band\b"""), "&").replace(": ", " - "),
            query.replace("&", "and").replace(": ", " - "),
            plain,
            plain.substringAfter(" "),
        )
        return variants.distinct().filter { it.length >= 5 && it != query }.take(2)
    }

    private val divider = Regex("""[|\-:=\s]+""")
    private val columns = Regex("""(?i)(?:series|title|series title)(?:\s*\([^)]*\))?\s*\|.*[a-z].*""")
    private val yearAtEnd = Regex("""\((?:19|20)\d{2}[^)]*\)$""")
    private val issueWord = Regex("""(?i)\b(?:issues?|nos?\.?)(?![a-z])""")
    private val joiner = Regex("""(?i)\s*(?:\band\b|&)\s*""")
    private val digits = Regex("""\d{1,4}""")

    /** Drops bullets, bold marks and table borders */
    private fun tidy(raw: String): String {
        val line = raw.trim().replace("**", "").replace("__", "").replaceFirst(prefix, "").replaceFirst(Regex("^#+\\s+"), "").trim()
        return if (line.length > 1 && line.startsWith('|') && line.endsWith('|')) line.trim('|').trim() else line
    }

    fun parse(input: String): ListDraft {
        require(input.length <= 100_000)
        val all = input.lineSequence().map(::tidy).filter { it.isNotEmpty() && !it.startsWith("\u0060\u0060\u0060") && !divider.matches(it) }.toList()
        // Chatbots like to say something before and after the list
        val heading = all.indexOfFirst { it.startsWith("List:", true) }
        require(heading >= 0)
        val body = all.drop(heading + 1)
        val ranged = body.any { '|' in it }
        val rows = listOf(all[heading]) + body.filter { !columns.matches(it) && (!ranged || '|' in it || yearAtEnd.containsMatchIn(it)) }
        require(rows.size in 2..501)
        val name = rows.first().substringAfter(':').trim()
        require(name.isNotEmpty())
        var count = 0
        return ListDraft(
            name,
            rows.drop(1).map { raw ->
                val title = raw.substringBefore('|').trim()
                require(title.isNotBlank() && !title.startsWith("List:", true))
                val cells = raw.substringAfter('|', "").split('|', limit = 2)
                val range = cells.first().replace(issueWord, "").replace(joiner, ",").replace("#", "").replace('–', '-').replace('—', '-').trim()
                val total = cells.getOrNull(1)?.let { digits.find(it)?.value?.toIntOrNull() }?.takeIf { it > 0 }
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
                ListLine(title, range, numbers, total)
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

    private val oneShot = Regex("""(?i)\bone[- ]?shot\b""")
    private val numbered = Regex("""(?i)(?:#|\b(?:issue|ch(?:apter)?)\.?\s*)\d+|^\s*\d+\s*$""")

    fun singleIssue(line: ListLine, chapters: List<Chapter>): Boolean {
        val chapter = chapters.singleOrNull() ?: return false
        if (line.numbers.singleOrNull()?.toDouble() != 1.0 || (chapter.chapterNumber > 0.0 && chapter.chapterNumber != 1.0)) return false
        val label = chapter.name.replace(line.title, "", ignoreCase = true)
        if (excluded(line.title, label.replace(oneShot, ""))) return false
        if (explicit.find(label)?.groupValues?.get(1)?.toDoubleOrNull() == 1.0) return true
        return !numbered.containsMatchIn(label) && (chapter.chapterNumber != 0.0 || oneShot.containsMatchIn(label))
    }

    private val variant = Regex("""(?i)\b(?:director'?s cut|variant|preview|sketch|sampler|ashcan|reprint|facsimile)\b""")

    /** Picks one upload when a series has the same issue more than once: the one named like the rest of the run */
    fun pick(options: List<Chapter>, series: List<Chapter>): Chapter? {
        if (options.size < 2) return options.firstOrNull()
        fun shape(chapter: Chapter) = chapter.name.lowercase().replace(digits, "#")
        val shapes = series.groupingBy(::shape).eachCount()
        return options.minWithOrNull(
            compareBy<Chapter> { variant.containsMatchIn(it.name) }
                .thenByDescending { shapes[shape(it)] ?: 0 }
                .thenBy { it.name.length }
                .thenBy { it.sourceOrder }
                .thenBy { it.id },
        )
    }

    fun options(line: ListLine, chapters: List<Chapter>): List<Pair<String, List<Chapter>>> {
        if (singleIssue(line, chapters)) return listOf(line.numbers.single() to chapters)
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
