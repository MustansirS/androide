package com.frenchgate.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class WordListTest {
    private val Entry.french get() = answers(Language.FRENCH)[0]
    private fun words(vararg french: String) = french.map { word -> Catalog.wordsToSort.first { it.french == word } }
    private fun arranged(words: List<Entry>, order: WordList.Order, by: WordList.Grouping) =
        WordList.arrange(words, order, by).flatMap { group -> listOf("# ${group.title}").filter { it != "# " } + group.words.map { it.french } }

    @Test fun everyWordHasATopicAndEveryNounAGender() {
        assertEquals(Catalog.wordsToSort.map { it.french }.toSet(), WordList.facts.keys)
        assertEquals(21, WordList.topics.size)
        for (word in Catalog.wordsToSort) {
            val facts = word.facts!!
            assertTrue(facts.topics.size in 1..3 && facts.topics.distinct() == facts.topics, word.french)
            assertEquals(word.wordKind == WordKind.NOUNS, facts.gender != null, word.french)
            if (word.french.startsWith("le ")) assertEquals(Gender.MASCULINE, facts.gender, word.french)
            if (word.french.startsWith("la ")) assertEquals(Gender.FEMININE, facts.gender, word.french)
            assertEquals(word.french.startsWith("les "), facts.singular != null, word.french)
            // Otherwise the two could never stand side by side.
            WordList.facts[facts.singular]?.let { assertEquals(it.topics to it.gender, facts.topics to facts.gender, word.french) }
        }
    }

    @Test fun order() {
        val some = words("les cheveux", "se laver", "la voiture", "l'œil", "manger", "l'été", "le cheveu", "les chaussures")
        assertEquals(listOf("les chaussures", "le cheveu", "les cheveux", "l'été", "se laver", "manger", "l'œil", "la voiture"), arranged(some, WordList.Order.ALPHABETICAL, WordList.Grouping.NONE))
        assertEquals(listOf("se laver", "la voiture", "l'œil", "manger", "l'été", "le cheveu", "les cheveux", "les chaussures"), arranged(some, WordList.Order.NEWEST, WordList.Grouping.NONE))
        assertEquals(listOf("les cheveux", "manger"), arranged(words("les cheveux", "manger"), WordList.Order.NEWEST, WordList.Grouping.NONE), "no singular to stand beside")
    }

    @Test fun groups() {
        val some = words("les vacances", "l'eau", "manger", "le pain", "l'élève", "l'échapper belle")
        assertEquals(listOf("# Masculine nouns", "le pain", "# Feminine nouns", "l'eau", "les vacances", "# Nouns that can be both", "l'élève", "# Other words", "l'échapper belle", "manger"),
            arranged(some, WordList.Order.ALPHABETICAL, WordList.Grouping.GENDER))
        assertEquals(listOf("# Arts and leisure", "les vacances", "# Everyday actions", "manger", "# Food and drink", "l'eau", "manger", "le pain", "# Sayings", "l'échapper belle", "# School and work", "l'élève", "# Town and travel", "les vacances"),
            arranged(some, WordList.Order.NEWEST, WordList.Grouping.TOPIC))
    }

    @Test fun askingOnlyOneTopic() {
        fun asked(kinds: Set<WordKind>) = KnownWordTest.type(kinds, 50, SessionType.Direction.MIXED, "Food and drink").let { type -> words("manger", "le pain", "parler").map { KnownWordTest.asks(it, type) } }
        assertEquals(listOf(true, false, false), asked(setOf(WordKind.VERBS)))
        assertEquals(listOf(true, true, false), asked(emptySet()))
    }
}
