package com.frenchgate.core

/** Reads the built-in exercise lists. A line starting with `#` begins a topic. */
internal object ContentParser {
    class Line(val topic: String, val instruction: String, val fields: List<String>)

    /**
     * `# Topic :: instruction`, then `level | question with ___ | English | answer / answer | note`.
     * An answer starting with `!` needs its accents, because leaving them out makes another word.
     */
    fun drills(text: String, section: Section): List<Entry> = lines(text).map { line ->
        val fields = line.fields
        val strict = fields[3].startsWith("!")
        val accepted = Word.split(if (strict) fields[3].drop(1) else fields[3])
        val id = "${section.key}/${line.topic}/${fields[1]}"
        Entry(id, section, line.topic, level(fields[0]), Entry.Content.Drill(Exercise(
            id = id, instruction = line.instruction, prompt = fields[1], detail = fields[2].ifEmpty { null },
            answer = accepted.joinToString(" / "), accepted = accepted, answerLanguage = Language.FRENCH,
            note = fields.getOrNull(4), precision = if (strict) Exercise.Precision.ACCENTS else Exercise.Precision.FORM,
            // A whole sentence is checked like one: inner punctuation and hyphens are ignored.
            isSentence = accepted[0].endsWith(".") || accepted[0].endsWith("?"),
        )))
    }

    /** `# Topic`, then `level | French | English | note | skills`. In sentences, `[a;b]` offers a choice. */
    fun translations(text: String, section: Section, areSentences: Boolean = false): List<Entry> = lines(text).map { line ->
        val fields = line.fields
        val french = Word.split(fields[1]).flatMap(::expand)
        val english = Word.split(fields[2]).flatMap(::expand)
        val id = "${if (areSentences) "sentence" else "word"}/${french[0]}"
        val content = Entry.Content.Translation(french, english, areSentences)
        val note = fields.getOrNull(3)?.ifEmpty { null }
        val plain = Entry(id, section, line.topic, level(fields[0]), content, note)
        if (fields.size <= 4) return@map plain
        val skills = skills(fields[4])
        // New sentences take turns between grammar points rather than themes.
        plain.copy(skills = skills, strand = skills.firstOrNull() ?: line.topic)
    }

    /** Every version of a sentence, the first choices first. */
    fun expand(text: String): List<String> {
        val open = text.indexOf('[')
        val close = if (open < 0) -1 else text.indexOf(']', open)
        if (close < 0) return listOf(text.pieces(' ').joinToString(" "))
        return text.substring(open + 1, close).split(';').flatMap { expand(text.take(open) + it + text.drop(close + 1)) }
    }

    fun skills(list: String): List<String> = list.split(", ").filter { it.isNotEmpty() }

    fun level(name: String): Level = checkNotNull(Level.named(name)) { "Unknown level in built-in content: $name" }

    fun lines(text: String): List<Line> {
        var topic = ""
        var instruction = ""
        return text.split('\n').mapNotNull { raw ->
            val line = raw.trim()
            if (line.startsWith("#")) {
                val parts = line.drop(1).split("::").map { it.trim() }
                topic = parts[0]
                instruction = parts.getOrElse(1) { "" }
                null
            } else if (line.isEmpty()) null
            else Line(topic, instruction, line.split('|').map { it.trim() })
        }
    }
}

/** Reads words pasted one per line as `french = english`. */
object PasteParser {
    enum class Problem {
        MISSING_EQUALS, TOO_MANY_EQUALS, MISSING_FRENCH, MISSING_ENGLISH,
        /** The same French word is already in the list, or earlier in the paste. */
        DUPLICATE,
    }

    /** `number` is the line's number in the pasted text, starting at 1. */
    data class Line(val number: Int, val text: String, val french: List<String>, val english: List<String>, val problem: Problem?) {
        val word: Word? get() = if (problem == null) Word(french, english) else null
    }

    private val lineBreak = Regex("\r\n|[\n\r\u000B\u000C\u0085\u2028\u2029]")

    /** One result per non-blank line, good or bad, for the preview. */
    fun parse(text: String, existing: List<Word> = emptyList()): List<Line> {
        val known = existing.flatMap { it.french }.map(Phrase::tidy).toMutableSet()
        return text.split(lineBreak).mapIndexedNotNull { index, raw ->
            val line = raw.trim()
            if (line.isEmpty()) return@mapIndexedNotNull null
            val sides = line.split('=')
            val french = usable(sides[0])
            val english = if (sides.size > 1) usable(sides[1]) else emptyList()
            val problem = when {
                sides.size < 2 -> Problem.MISSING_EQUALS
                sides.size > 2 -> Problem.TOO_MANY_EQUALS
                french.isEmpty() -> Problem.MISSING_FRENCH
                english.isEmpty() -> Problem.MISSING_ENGLISH
                french.map(Phrase::tidy).any { it in known } -> Problem.DUPLICATE
                else -> null
            }
            if (problem == null) known += french.map(Phrase::tidy)
            Line(index + 1, line, french, english, problem)
        }
    }

    private fun usable(side: String) = Word.split(side).filter { Phrase.tidy(it).isNotEmpty() }
}
