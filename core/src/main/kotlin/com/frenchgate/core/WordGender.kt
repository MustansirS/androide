package com.frenchgate.core

/**
 * The forms of an adjective, or of a word for a person, such as "vieux", "vieille" and "vieil".
 * Most English words don't tell which one is meant, so each is a right answer.
 */
internal object WordGender {
    /** @property spellings the usual one first. */
    private class Form(val spellings: List<String>, val label: String)

    private val byWord: Map<String, List<Form>> by lazy {
        buildMap {
            for (line in Content.text("genders.tsv").pieces('\n')) {
                if (line.startsWith("#")) continue
                val fields = line.split('|')
                val forms = listOfNotNull(
                    Form(Word.split(fields[0]), "masculine"),
                    Form(Word.split(fields[1]), "feminine" + (fields.getOrNull(3)?.let { ", $it" } ?: "")),
                    fields.getOrNull(2)?.takeIf { it.isNotEmpty() }?.let { Form(listOf(it), "masculine, before a vowel sound") },
                )
                for (form in forms) for (word in form.spellings) put(word, forms)
            }
        }
    }

    val words: Set<String> get() = byWord.keys

    /** The words themselves, and then their other forms. */
    fun withOthers(french: List<String>): List<String> = (french + french.flatMap { word -> byWord[word].orEmpty().flatMap { it.spellings } }).distinct()

    fun others(matched: String, accepted: List<String>): List<Alternative> =
        if (matched !in accepted) emptyList() else byWord[matched].orEmpty().filter { matched !in it.spellings }.map { Alternative(it.spellings[0], it.label) }

    fun feminine(word: String): List<String> = byWord[word]?.takeIf { word in it[0].spellings }?.get(1)?.spellings ?: emptyList()
}
