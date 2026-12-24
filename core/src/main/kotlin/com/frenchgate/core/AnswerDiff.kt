package com.frenchgate.core

/** Compares two sentences word by word, so the screen can show which words were off. */
object AnswerDiff {
    /** `text` includes the space after it, if there is one. */
    data class Piece(val text: String, val mark: Mark) {
        val isDifferent get() = mark == Mark.DIFFERENT
    }
    enum class Mark {
        SAME,
        /** The right word in another place. */
        MOVED,
        DIFFERENT,
    }
    class Comparison(val typed: List<Piece>, val answer: List<Piece>)

    private class Chunk(val text: String, val words: List<String>)

    fun compare(typed: String, answer: String, language: Language): Comparison {
        val mine = chunks(typed, language)
        val theirs = chunks(answer, language)
        val a = mine.flatMap { it.words }
        val b = theirs.flatMap { it.words }
        val (first, second) = common(a, b)
        val (firstMoved, secondMoved) = moved(a, b, first, second)
        fun marked(chunks: List<Chunk>, kept: Set<Int>, moved: Set<Int>): List<Piece> {
            var index = 0
            return chunks.map { chunk ->
                val range = index until index + chunk.words.size
                index += chunk.words.size
                Piece(chunk.text, if (range.all { it in kept }) Mark.SAME else if (range.all { it in kept || it in moved }) Mark.MOVED else Mark.DIFFERENT)
            }
        }
        return Comparison(marked(mine, first, firstMoved), marked(theirs, second, secondMoved))
    }

    /** How far apart two lists of words are. A word that is nearly right counts half. */
    internal fun distance(a: List<String>, b: List<String>): Double {
        val row = DoubleArray(b.size + 1) { it.toDouble() }
        for (i in a.indices) {
            var previous = row[0]
            row[0] += 1.0
            for (j in b.indices) {
                val change = if (a[i] == b[j]) 0.0 else if (areClose(a[i], b[j])) 0.5 else 1.0
                val above = row[j + 1]
                row[j + 1] = minOf(previous + change, row[j] + 1, above + 1)
                previous = above
            }
        }
        return row[b.size]
    }

    private fun areClose(a: String, b: String): Boolean {
        val shared = fold(a).commonPrefixWith(fold(b)).length
        return shared >= 2 && shared * 2 >= maxOf(a.length, b.length)
    }

    private fun chunks(text: String, language: Language): List<Chunk> {
        val result = mutableListOf<String>()
        for (word in text.pieces(' ')) {
            val chunk = StringBuilder()
            for (character in word) {
                // "l'eau" and "aimes-tu" are two words each, but "don't" is best shown whole.
                if (language == Language.FRENCH && character == '-' && chunk.isNotEmpty()) { result += chunk.toString(); chunk.clear() }
                chunk.append(character)
                if (language == Language.FRENCH && (character == '\'' || character == '\u2019')) { result += chunk.toString(); chunk.clear() }
            }
            result += "$chunk "
        }
        if (result.isNotEmpty()) result[result.lastIndex] = result.last().dropLast(1)
        return result.map { Chunk(it, Phrase.words(it, language)) }
    }

    /** Words left over in both lists, each paired with one like it. */
    private fun moved(a: List<String>, b: List<String>, keptA: Set<Int>, keptB: Set<Int>): Pair<Set<Int>, Set<Int>> {
        val first = mutableSetOf<Int>()
        val second = mutableSetOf<Int>()
        for (i in a.indices) {
            if (i in keptA) continue
            val j = b.indices.firstOrNull { it !in keptB && it !in second && a[i] == b[it] } ?: continue
            first += i
            second += j
        }
        return first to second
    }

    /** The positions, in each list, of the longest run of words they share in order. */
    private fun common(a: List<String>, b: List<String>): Pair<Set<Int>, Set<Int>> {
        val table = Array(a.size + 1) { IntArray(b.size + 1) }
        for (i in a.indices.reversed()) for (j in b.indices.reversed()) {
            table[i][j] = if (a[i] == b[j]) table[i + 1][j + 1] + 1 else maxOf(table[i + 1][j], table[i][j + 1])
        }
        var i = 0
        var j = 0
        val first = mutableSetOf<Int>()
        val second = mutableSetOf<Int>()
        while (i < a.size && j < b.size) {
            if (a[i] == b[j]) { first += i++; second += j++ } else if (table[i + 1][j] >= table[i][j + 1]) i++ else j++
        }
        return first to second
    }
}
