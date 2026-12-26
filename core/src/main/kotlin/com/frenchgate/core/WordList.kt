package com.frenchgate.core

enum class Gender { MASCULINE, FEMININE, BOTH }

/** What a list needs to know about a word besides its meaning. */
class WordFacts(
    /** What the word is about, such as "Food and drink". The main one comes first. */
    val topics: List<String>,
    /** Only nouns have one. A plural has the gender of its singular. */
    val gender: Gender?,
    /** Only for a word taught in the plural, whether or not the app teaches the singular too. */
    internal val singular: String?,
)

private val Entry.shown get() = answers(Language.FRENCH)[0]

/** `null` for the user's own words. */
val Entry.facts: WordFacts? get() = WordList.facts[shown]

/** Puts words in order and in groups. */
object WordList {
    enum class Order(val title: String) { NEWEST("Newest first"), ALPHABETICAL("A to Z") }
    enum class Grouping(val title: String) { NONE("Not grouped"), GENDER("By gender"), TOPIC("By topic") }

    /** The title is empty if the words aren't grouped. */
    class Group(val title: String, val words: List<Entry>)

    /** @param words newest first. */
    fun arrange(words: List<Entry>, order: Order, by: Grouping): List<Group> {
        val sorted = pluralsBesideSingulars(if (order == Order.NEWEST) words else words.map { it to sortKey(it) }
            .sortedWith(compareBy({ it.second[0] }, { it.second[1] }, { it.second[2] })).map { it.first })
        // A word with several topics stands under each of them.
        val groups = sorted.flatMap { word -> titles(word, by).map { it to word } }.groupBy({ it.first }, { it.second })
        val titles = when (by) {
            Grouping.NONE -> listOf("")
            Grouping.GENDER -> listOf("Masculine nouns", "Feminine nouns", "Nouns that can be both", "Other words")
            Grouping.TOPIC -> topics + OWN_WORDS
        }
        return titles.mapNotNull { title -> groups[title]?.let { Group(title, it) } }
    }

    private fun titles(word: Entry, by: Grouping) = when (by) {
        Grouping.NONE -> listOf("")
        Grouping.TOPIC -> word.facts?.topics ?: listOf(OWN_WORDS)
        Grouping.GENDER -> listOf(when (word.facts?.gender) {
            Gender.MASCULINE -> "Masculine nouns"
            Gender.FEMININE -> "Feminine nouns"
            Gender.BOTH -> "Nouns that can be both"
            null -> "Other words"
        })
    }

    private const val OWN_WORDS = "Your own words"

    private fun pluralsBesideSingulars(words: List<Entry>): List<Entry> {
        val present = words.map { it.shown }.toSet()
        val plurals = words.filter { it.facts?.singular in present }.groupBy { it.facts?.singular }
        if (plurals.isEmpty()) return words
        val moved = plurals.values.flatten().map { it.id }.toSet()
        return words.filter { it.id !in moved }.flatMap { listOf(it) + plurals[it.shown].orEmpty() }
    }

    /** As in a dictionary: accents, articles and the "se" of reflexive verbs don't count, and a plural is found under its singular. */
    internal fun sortKey(word: Entry): List<String> {
        val plain = fold(word.facts?.singular ?: word.shown).lowercase().replace("œ", "oe")
        val start = listOf("l'", "s'", "le ", "la ", "les ", "un ", "une ", "se ").firstOrNull(plain::startsWith).orEmpty()
        return listOf(plain.drop(start.length), if (word.facts?.singular == null) "0" else "1", word.shown)
    }

    /** By the word as it is shown. Each line: `French|topic;topic|gender|singular`. */
    internal val facts: Map<String, WordFacts> by lazy {
        Content.text("words.tsv").lineSequence().filter { it.isNotEmpty() && !it.startsWith("#") }.map { it.split('|') }.associate { fields ->
            val gender = when (fields.getOrNull(2)) { "m" -> Gender.MASCULINE; "f" -> Gender.FEMININE; "mf" -> Gender.BOTH; else -> null }
            fields[0] to WordFacts(fields[1].split(';'), gender, fields.getOrNull(3))
        }
    }

    /** Every topic in alphabetical order. */
    val topics: List<String> by lazy { facts.values.flatMap { it.topics }.distinct().sorted() }
}
