package com.frenchgate.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SpokenTest {
    @Test fun soundsTheSame() {
        for ((heard, expected) in listOf(
            "ils parle" to "Ils parlent.", "tu parle" to "tu parles", "j' écris" to "j'écris", "j'écrit" to "j'écris", "elle est allé" to "Elle est allée.",
            "ou est la gare" to "Où est la gare ?", "nous avons manger" to "Nous avons mangé.", "vous parlé" to "vous parlez", "les cheveu" to "les cheveux",
            "est ce que tu aime lire" to "Est-ce que tu aimes lire ?", "c'est bon" to "ses bon", "ils parlaient" to "il parlait", "ils ont" to "Ils ont.",
            "je mange du pin" to "Je mange du pain.", "vingt" to "vin")) {
            assertTrue(Spoken.matches(heard, expected), "$heard: ${Spoken.sound(heard)}, $expected: ${Spoken.sound(expected)}")
        }
    }

    @Test fun answersAreWrittenAsTheySound() {
        assertEquals("ils parlent", Spoken.written("ils parle", listOf("ils parlent")))
        assertEquals("J'écris.", Spoken.written("j' écrit", listOf("J'écris.")))
        // A mistake stays in the box as it was said.
        assertEquals("la livre", Spoken.written("la livre", listOf("le livre", "un livre")))
        assertEquals("j'ai un chat", Spoken.written("j' ai un chat", listOf("J'ai un chien.")))
        assertEquals("", Spoken.written(" … ", listOf("un")))
    }

    @Test fun soundsDifferent() {
        for ((heard, expected) in listOf(
            "la livre" to "le livre", "les livres" to "le livre", "un" to "une", "petit" to "petite", "ils sont" to "ils ont", "il parle" to "il parlait",
            "nous parlons" to "nous parlions", "je parle" to "j'ai parlé", "elle aime le café" to "Elle n'aime pas le café.", "poisson" to "poison",
            "vent" to "vont", "dessert" to "désert", "tu" to "tout", "je veux" to "je vais", "souvent" to "sous", "grand" to "grande", "l'ami" to "les amis",
            "je suis allé au marché" to "Je vais au marché.", "un chien" to "un chat")) {
            assertFalse(Spoken.matches(heard, expected), "$heard: ${Spoken.sound(heard)}")
        }
    }

    /** Saying everything as asked must score 20 of 20, and saying nothing 0. */
    @Test fun lines() {
        assertEquals(20, Spoken.lines.size)
        assertEquals(4, Spoken.lines.count { it.isTrick })
        for (line in Spoken.lines) {
            assertTrue(line.isUnderstood(line.say), line.say)
            assertFalse(line.isUnderstood(" "), line.say)
        }
        assertFalse(Spoken.lines.first { it.isTrick }.isUnderstood("le livre"), "a trick that slips through")
    }

    /** No word may lose all its sound, or anything would match it. */
    @Test fun everyWordHasASound() {
        for (word in Catalog.wordsToSort.flatMap { Spoken.words(it.answers(Language.FRENCH)[0]) }) assertTrue(Spoken.sound(word).isNotEmpty(), word)
    }
}
