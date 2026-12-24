package com.frenchgate.core

import java.text.Normalizer

/** Splits like Swift does: empty pieces are left out. */
internal fun String.pieces(vararg separators: Char): List<String> = split(*separators).filter { it.isNotEmpty() }

internal fun String.pieces(isSeparator: (Char) -> Boolean): List<String> {
    val result = mutableListOf<String>()
    var start = 0
    for (index in indices) {
        if (isSeparator(this[index])) {
            if (index > start) result += substring(start, index)
            start = index + 1
        }
    }
    if (start < length) result += substring(start)
    return result
}

internal fun String.firstUpper(): String = take(1).uppercase() + drop(1)
internal fun String.firstLower(): String = take(1).lowercase() + drop(1)

private val marks = Regex("\\p{Mn}+")

/** Without accents. Most text has none, so that is checked first. */
internal fun fold(text: String): String =
    if (text.all { it.code < 0xC0 }) text
    else Normalizer.normalize(Normalizer.normalize(text, Normalizer.Form.NFD).replace(marks, ""), Normalizer.Form.NFC)

/**
 * Pieces for regular expressions. `\b` and `\w` mean different things on Android and on a computer
 * where accents are concerned, so they are spelled out.
 */
internal const val LETTER = "[\\p{L}\\p{N}_]"
internal const val START = "(?<!$LETTER)"
internal const val END = "(?!$LETTER)"
/** A boundary that does not see one inside "I'm" or "don't". */
internal const val WORD_START = "(?<!$LETTER)(?<!\\p{L}['’])"
internal const val WORD_END = "(?!$LETTER)(?!['’]\\p{L})"

/** Reads the built-in lists, which are the same files the iPhone app was made from. */
internal object Content {
    fun text(name: String): String =
        checkNotNull(Content::class.java.getResourceAsStream("/content/$name")) { "Built-in content is missing: $name" }
            .use { it.readBytes().toString(Charsets.UTF_8) }
}
