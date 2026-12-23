package com.stonecode.simplehomescreen.domain

import java.text.Normalizer

/**
 * Finds apps by name as the user types.
 *
 * Results come back best first: an exact name, then names with a word that starts with what was
 * typed, then initials ("gm" for Google Maps), then names that merely contain it. Among equally
 * good matches the app opened most often wins, so the same few letters keep finding the same app.
 * Near misses such as "spotfy" are tried only when nothing else matches.
 */
internal class AppSearch<T>(
    apps: List<T> = emptyList(),
    label: (T) -> String,
    uses: (T) -> Int = { 0 },
) {
    private class Entry<T>(val app: T, val name: Name, val uses: Int)

    private val entries = apps.map { Entry(it, Name(label(it)), uses(it)) }

    fun find(query: String): List<T> {
        val typed = query.normalized().split(NOT_A_LETTER).filter { it.isNotEmpty() }
        if (typed.isEmpty()) return emptyList()
        return rank { it.match(typed) }.ifEmpty { rank { it.nearMiss(typed.joinToString("")) } }
    }

    private fun rank(match: (Name) -> Match?): List<T> = entries
        .mapNotNull { entry -> match(entry.name)?.let { it to entry } }
        .sortedWith(
            compareBy<Pair<Match, Entry<T>>> { (match, _) -> match.quality }
                .thenByDescending { (_, entry) -> entry.uses }
                .thenBy { (match, _) -> !match.atStart },
        )
        .map { (_, entry) -> entry.app }

    private enum class Quality { EXACT, WORD_START, INITIALS, CONTAINS, NEAR_MISS }

    private class Match(val quality: Quality, val atStart: Boolean = false)

    private class Name(label: String) {
        private val words = label.replace(CAMEL_CASE, " ").normalized().split(NOT_A_LETTER).filter { it.isNotEmpty() }
        private val joined = words.joinToString("")
        private val initials = words.joinToString("") { it.take(1) }

        fun match(typed: List<String>): Match? {
            val text = typed.joinToString("")
            return when {
                joined == text -> Match(Quality.EXACT)
                joined.startsWith(text) -> Match(Quality.WORD_START, atStart = true)
                typed.all { part -> words.any { it.startsWith(part) } } -> Match(Quality.WORD_START)
                text.length < 2 -> null
                initials.startsWith(text) -> Match(Quality.INITIALS)
                joined.contains(text) -> Match(Quality.CONTAINS)
                else -> null
            }
        }

        fun nearMiss(text: String): Match? {
            val allowed = when {
                text.length >= 7 -> 2
                text.length >= 4 -> 1
                else -> return null
            }
            val close = words.indices.any { from -> typosAtStart(text, words.drop(from).joinToString("")) <= allowed }
            return if (close) Match(Quality.NEAR_MISS) else null
        }
    }

    private companion object {
        val NOT_A_LETTER = Regex("[^\\p{L}\\p{N}]+")
        val CAMEL_CASE = Regex("(?<=\\p{Ll})(?=\\p{Lu})")
        val ACCENTS = Regex("\\p{Mn}+")

        fun String.normalized(): String =
            Normalizer.normalize(this, Normalizer.Form.NFD).replace(ACCENTS, "").lowercase()

        /**
         * How many typos turn [typed] into the start of [name]: a wrong, missing or extra letter,
         * or two swapped ones.
         */
        fun typosAtStart(typed: String, name: String): Int {
            val rows = Array(typed.length + 1) { IntArray(name.length + 1) }
            for (i in 0..typed.length) rows[i][0] = i
            for (j in 0..name.length) rows[0][j] = j
            for (i in 1..typed.length) {
                for (j in 1..name.length) {
                    val change = if (typed[i - 1] == name[j - 1]) 0 else 1
                    rows[i][j] = minOf(rows[i - 1][j] + 1, rows[i][j - 1] + 1, rows[i - 1][j - 1] + change)
                    if (i > 1 && j > 1 && typed[i - 1] == name[j - 2] && typed[i - 2] == name[j - 1]) {
                        rows[i][j] = minOf(rows[i][j], rows[i - 2][j - 2] + 1)
                    }
                }
            }
            return rows[typed.length].min()
        }
    }
}
