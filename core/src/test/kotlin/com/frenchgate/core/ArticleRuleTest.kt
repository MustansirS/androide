package com.frenchgate.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ArticleRuleTest {
    private val questions = ArticleRules.entries.map { it.exercise(true) }
    private fun question(start: String) = questions.first { it.prompt.startsWith(start) }
    private fun sentence(exercise: Exercise, answer: String? = null) = exercise.completed(answer).toList().joinToString("")

    @Test fun everyQuestionHasItsRuleAndItsAnswers() {
        assertTrue(questions.size > 100)
        for (exercise in questions) {
            assertNotNull(ArticleRule.of(exercise), exercise.id)
            assertTrue(exercise.choices.containsAll(exercise.accepted), exercise.id)
            assertNull(VerbLinks.of(exercise, exercise.answer), "only one explanation at a time")
            assertEquals(exercise.answerToSay(), sentence(exercise))
        }
        for (rule in ArticleRules.topics.flatMap { it.rules }) assertTrue(rule.example.english.isNotEmpty() && rule.contrast.english.isNotEmpty(), rule.title)
        assertEquals(questions.size, Catalog.entries(Starters.deOrDu, Level.C1).size)
    }

    @Test fun choicesGiveNothingAway() {
        assertEquals(listOf("d'", "de l'", "des"), question("Veux-tu un verre").choices)
        assertEquals(listOf("de", "du", "de la", "des"), question("Je veux ___ lait").choices)
        assertEquals(listOf("à", "à l'", "aux"), question("Je vais ___ école").choices)
        assertEquals("Veux-tu un verre d'eau ?", sentence(question("Veux-tu un verre")))
        assertEquals("Tu as des bonnes idées.", sentence(question("Tu as ___ bonnes"), "des"))
    }
}
