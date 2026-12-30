package com.frenchgate.core

import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class LevelReportTest {
    /** First answers to as many questions of one level, of which this many are right. */
    private fun answers(section: Section, level: Level, right: Int, count: Int = 20): List<AnswerRecord> {
        val verbs = if (section == Section.VERBS) VerbOptions(practice = setOf(VerbOptions.Practice.CONJUGATIONS)) else VerbOptions()
        return Catalog.entries(SessionType(section = section, verbs = verbs), level).filter { EntrySelector.difficulty(it) == level }
            .take(count).mapIndexed { index, entry -> AnswerRecord(entry.id, NOW + index * 1000, index < right) }
    }

    private fun basics(section: Section, right: Int) = answers(section, Level.A1, right) + answers(section, Level.A2, right)
    private fun easier(report: LevelReport, section: Section = Section.VOCABULARY) = report.shares(section, Level.B1).filterKeys { it < Level.B1 }.values.sum()

    @Test fun theUsualMixUntilThereAreAnswers() {
        val shares = LevelReport().shares(Section.VOCABULARY, Level.B1)
        for ((level, share) in listOf(Level.A1 to 0.15, Level.A2 to 0.3, Level.B1 to 0.5, Level.B2 to 0.05)) assertEquals(share, shares.getValue(level), 0.001)
        for (section in Section.withContent) for (level in Catalog.levels) assertEquals(1.0, LevelReport().shares(section, level).values.sum(), 0.001)
    }

    @Test fun easierLevelsFadeAsTheyGoWell() {
        val good = LevelReport(basics(Section.VOCABULARY, 19))
        assertEquals(0.15, easier(good), 0.001)
        assertEquals(0.45, easier(good, Section.NOUNS), 0.001, "each section on its own")
        assertEquals(0.3, easier(LevelReport(basics(Section.VERBS, 20)), Section.VERBS), 0.001, "easy verbs stay longest")
        val bad = LevelReport(basics(Section.VOCABULARY, 6))
        assertEquals(0.6, easier(bad), 0.001)
        assertEquals(0.0, bad.shares(Section.VOCABULARY, Level.B1).getValue(Level.B2), 0.001)
        // A few answers change little.
        assertEquals(0.51, easier(LevelReport(answers(Section.VOCABULARY, Level.A2, 0, 1))), 0.03)
    }

    @Test fun theLevelThatGoesBadlyGetsMore() {
        val shares = LevelReport(answers(Section.NOUNS, Level.A1, 20) + answers(Section.NOUNS, Level.A2, 8)).shares(Section.NOUNS, Level.B1)
        assertTrue(shares.getValue(Level.A2) > shares.getValue(Level.A1) * 5)
    }

    @Test fun harderQuestionsAreForThoseWhoAreReady() {
        fun harder(section: Section, right: Int) =
            LevelReport(basics(section, 20) + answers(section, Level.B1, right)).shares(section, Level.B1).getValue(Level.B2)
        assertEquals(0.15, harder(Section.VOCABULARY, 20), 0.001)
        assertEquals(0.04, harder(Section.GRAMMAR, 20), 0.001)
        assertEquals(0.0, harder(Section.VOCABULARY, 8), 0.001)
        // Struggling at one's own level brings back easier questions.
        assertTrue(easier(LevelReport(basics(Section.VOCABULARY, 20) + answers(Section.VOCABULARY, Level.B1, 6))) > 0.4)
    }

    @Test fun onlyTheFirstAnswerAndTheLatestQuestionsCount() {
        fun score(answers: List<AnswerRecord>) = LevelReport(answers).score(Section.VOCABULARY, Level.A2)
        val missed = answers(Section.VOCABULARY, Level.A2, 0, 10)
        assertEquals(score(missed), score(missed.map { it.copy(date = NOW + DAY, correct = true) } + missed))
        assertEquals(score(answers(Section.VOCABULARY, Level.A2, 20)), score(answers(Section.VOCABULARY, Level.A2, 20, 40).map { it.copy(correct = !it.correct) }))
    }

    @Test fun whatFollowsAVerbHasItsOwnLevel() {
        for (entry in VerbLinks.entries(emptySet(), Level.C1)) assertEquals(EntrySelector.difficulty(entry), Catalog.level(entry.id))
        assertEquals(Level.A1, Catalog.level("verb/avoir/subjunctive/je"))
    }

    @Test fun exercisesFollowTheReport() {
        val pool = Catalog.entries(SessionType(section = Section.VOCABULARY), Level.B1, looksAhead = true)
        fun picked(answers: List<AnswerRecord>) = LevelReport(answers).let { report ->
            List(30) { EntrySelector.select(10, pool, emptyMap(), level = Level.B1, levels = report, now = NOW, random = Random) }.flatten().map(EntrySelector::difficulty)
        }
        val good = picked(basics(Section.VOCABULARY, 20) + answers(Section.VOCABULARY, Level.B1, 20))
        assertTrue(good.count { it == Level.B1 } in 170..250, "$good")
        assertTrue(good.count { it == Level.B2 } > 15, "$good")
        val bad = picked(basics(Section.VOCABULARY, 5))
        assertEquals(0, bad.count { it == Level.B2 })
        assertTrue(bad.count { it < Level.B1 } > 140, "$bad")
    }
}
