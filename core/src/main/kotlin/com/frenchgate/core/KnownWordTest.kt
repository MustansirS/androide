package com.frenchgate.core

import kotlin.random.Random

/** The kinds of word one can sort, for choosing what to be tested on. */
enum class WordKind(val title: String) { NOUNS("Nouns"), VERBS("Verbs"), ADJECTIVES("Adjectives"), OTHER("Other") }

/** Topics whose single words are adjectives, once nouns and verbs are taken out, except for a few. */
private val adjectiveTopics = setOf(
    "Describing things", "Clothes and shopping", "Feelings", "Environment", "Relationships and character", "Ideas and arguments",
    "Shades of meaning", "Body and health")
private val longAdjectives = setOf("bon marché", "bien élevé")
private val notAdjectives = setOf("davantage", "néanmoins", "d'emblée", "nonobstant")

val Entry.wordKind: WordKind
    get() {
        val french = answers(Language.FRENCH)[0]
        val words = french.pieces(' ')
        // An expression such as "l'échapper belle" only looks like a noun.
        val isNoun = facts?.let { it.gender != null } ?: (section == Section.NOUNS || french.startsWith("l'") || words.size > 1 && words[0] in listOf("le", "la", "les", "un", "une", "des"))
        return when {
            isNoun -> WordKind.NOUNS
            section == Section.VERBS || answers(Language.ENGLISH)[0].startsWith("to ") -> WordKind.VERBS
            topic in adjectiveTopics && (words.size == 1 || french in longAdjectives) && french !in notAdjectives -> WordKind.ADJECTIVES
            else -> WordKind.OTHER
        }
    }

/** A test of words the user has marked as known. Each is asked once, and a miss takes the mark away. */
object KnownWordTest {
    internal const val ID = "0E9B3C52-61D4-4C0B-8E5E-7A4C2F6D1B90"

    /**
     * @param kinds which kinds to ask; empty means all of them.
     * @param levels words of which levels to ask; empty means all of them.
     * @param topic what the words are about; `null` means anything.
     */
    fun type(kinds: Set<WordKind>, count: Int, direction: SessionType.Direction, topic: String? = null, levels: Set<Level> = emptySet()) = SessionType(
        ID, "Words you know", wordCount = count, direction = direction, repeatMissedWords = false, unlocksApps = false,
        topics = (kinds.map { it.name } + levels.map { it.name } + listOfNotNull(topic)).toSet().ifEmpty { null })

    /** Whether a word is of the chosen kinds, levels and topic. */
    fun asks(word: Entry, type: SessionType): Boolean {
        val (kinds, others) = type.topics.orEmpty().partition { name -> WordKind.entries.any { it.name == name } }
        val (levels, topics) = others.partition { Level.named(it) != null }
        return (kinds.isEmpty() || word.wordKind.name in kinds) && (levels.isEmpty() || (word.level ?: Level.A1).name in levels) && (topics.isEmpty() || word.facts?.topics.orEmpty().any { it in topics })
    }

    /** The words that have gone longest without a question come first, so that tests work through all of them. */
    fun entries(type: SessionType, marks: Map<String, WordMark>, random: Random): List<Entry> =
        inOrder(type, marks).take(type.wordCount).shuffled(random)

    /** Every known word of the chosen kinds, levels and topic, the one longest without a question first. */
    fun inOrder(type: SessionType, marks: Map<String, WordMark>): List<Entry> =
        marks.entries.filter { it.value.isKnown }.sortedWith(compareBy({ it.value.checkDue }, { it.key }))
            .mapNotNull { Catalog.wordToKnow(it.key) }
            .filter { asks(it, type) }
}

val SessionType.testsKnownWords get() = id == KnownWordTest.ID
