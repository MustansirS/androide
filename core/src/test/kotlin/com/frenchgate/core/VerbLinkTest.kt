package com.frenchgate.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class VerbLinkTest {
    private val everything = VerbLinks.entries(Verb.Kind.entries.toSet(), Level.C1)

    @Test fun everyQuestionFitsItsVerb() {
        assertTrue(everything.size > 150)
        assertEquals(everything.size, everything.map { it.id }.toSet().size)
        assertEquals(VerbLinks.all.size, VerbLinks.all.map { it.infinitive }.toSet().size)
        for (entry in everything) {
            val exercise = entry.exercise(true)
            assertNotNull(VerbLinks.of(exercise, exercise.answer), entry.id)
            assertTrue(exercise.answer in exercise.choices, entry.id)
            assertEquals(Section.VERBS, Catalog.section(entry.id))
            assertEquals(entry.skills, Catalog.skills(entry.id))
        }
    }

    @Test fun bracketsAndMeanings() {
        for ((verb, text) in mapOf("penser" to "(– / à / de)", "commencer" to "(à / par)", "jouer" to "(à / de)", "essayer" to "(de)", "écouter" to null))
            assertEquals(text, VerbLinks.of(verb)!!.inBrackets, verb)
        assertNull(VerbLinks.of("manger"))
        assertEquals("assister", VerbLinks.of("assister à")?.infinitive)
        for (verb in listOf("penser", "permettre", "manquer")) assertTrue(VerbLinks.of(verb)!!.needsExplaining, verb)
        for (verb in listOf("essayer", "écouter", "aider")) assertFalse(VerbLinks.of(verb)!!.needsExplaining, verb)
    }

    @Test fun verbsAreFoundInSentences() {
        for ((text, verb) in mapOf(
            "Tu penses à quoi ?" to "penser", "Elle tient beaucoup à lui." to "tenir", "Il vient d'arriver." to "venir", "Nous jouons au tennis." to "jouer",
            "Je pense que oui." to null, "Il a fait une demande de visa." to null, "J'essaie de dormir." to null, "Nous servons des boissons." to null,
        )) assertEquals(verb, VerbLinks.inSentence(text)?.infinitive, text)
    }

    @Test fun theSentenceIsCompleted() {
        fun completed(start: String) = everything.map { it.exercise(true) }.first { it.prompt.startsWith(start) }.completed().toList().joinToString("")
        assertEquals("J'écoute la radio.", completed("J'écoute"))
        assertEquals("Je viens de manger.", completed("Je viens"))
        assertEquals(setOf(VerbLinks.INSTRUCTION), Catalog.entries(Starters.verbLinks, Level.A2).map { it.topic }.toSet())
    }
}
