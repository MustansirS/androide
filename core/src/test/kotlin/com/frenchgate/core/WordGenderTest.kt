package com.frenchgate.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class WordGenderTest {
    private fun word(id: String) = Catalog.words.first { it.id == id }.exercise(true)

    @Test fun eitherGenderIsRightAndTheOthersAreShown() {
        val old = word("word/vieux")
        assertEquals("vieux", old.answer, "still the one to learn")
        for (form in listOf("vieux", "vieille", "vieil")) assertEquals(Verdict.Correct(form, emptyList()), AnswerChecker(CheckingRules()).check(form, old.accepted, Language.FRENCH))
        assertEquals(listOf(Alternative("vieux", "masculine"), Alternative("vieil", "masculine, before a vowel sound")), old.alternatives("vieille"))
        assertEquals(listOf("vieille", "vieil"), old.alternatives("vieux", isRight = false).map { it.text }, "also after a mistake")
        assertEquals(listOf("aigu"), word("word/aigu").alternatives("aigüe").map { it.text })
    }

    @Test fun everyLineIsUsed() {
        val taught = Catalog.words.flatMap { it.answers(Language.FRENCH) }.toSet()
        for (word in WordGender.words) assertTrue(WordGender.withOthers(listOf(word)).any { it in taught }, word)
    }

    @Test fun sentences() {
        fun label(french: String, english: String, other: String) = Entry("sentence/x", Section.SENTENCES, "", Level.A1, Entry.Content.Translation(listOf(french), listOf(english), true))
            .exercise(true).alternatives(french).firstOrNull { it.text == other }?.label
        assertEquals("if a woman is speaking", label("Je suis fatigué.", "I'm tired.", "Je suis fatiguée."))
        assertEquals("if you are all women", label("Nous sommes fatigués.", "We are tired.", "Nous sommes fatiguées."))
        assertEquals(null, label("On est fatigué.", "One is tired.", "On est fatiguées."), "nobody in particular")
    }
}
