package com.frenchgate.core

/**
 * A word at work in a sentence.
 * The French is in three parts, with the word in the middle.
 */
data class Example(val before: String, val word: String, val after: String, val english: String) {
    val french get() = before + word + after
}

/** Two sentences for every single word the app asks. */
object Examples {
    /** Nothing for exercises that don't ask for a single word. */
    fun of(id: String): List<Example> = lines[id].orEmpty().split('|').drop(1).chunked(2).map { (french, english) ->
        val (before, word, after) = french.split('*')
        Example(before, word, after, english)
    }

    /** Each line: `word's id|French with the word between stars|English|French|English`. */
    internal val lines: Map<String, String> by lazy {
        Content.text("examples.tsv").lineSequence().filter { it.isNotEmpty() && !it.startsWith("#") }.associateBy { it.substringBefore('|') }
    }
}
