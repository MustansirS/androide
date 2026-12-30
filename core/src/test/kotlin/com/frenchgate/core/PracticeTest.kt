package com.frenchgate.core

import java.time.LocalDateTime
import java.time.ZoneId
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PracticeTest {
    private val zone = ZoneId.of("Europe/Paris")
    /** A Wednesday evening. */
    private val now = LocalDateTime.of(2026, 12, 30, 20, 0).atZone(zone).toInstant().toEpochMilli()
    private val words = Catalog.entries(SessionType(section = Section.VOCABULARY), Level.A1).map { it.id }

    @Test fun theClockStopsWhenNothingHappens() {
        val clock = PracticeClock()
        assertEquals(0, clock.touch(now), "not started")
        clock.start(now)
        assertEquals(12 * SECOND, clock.touch(now + 12 * SECOND))
        assertEquals(MINUTE, clock.touch(now + 612 * SECOND), "ten minutes away count as one")
        assertEquals(0, clock.touch(now + 600 * SECOND), "the phone's clock was set back")
        assertEquals(5 * SECOND, clock.stop(now + 605 * SECOND))
        assertEquals(0, clock.touch(now + 610 * SECOND), "stopped")
    }

    @Test fun activitiesAreSavedByName() {
        for (activity in Section.entries.map(::PracticeActivity) + PracticeActivity.SORTING) assertEquals(activity, PracticeActivity.named(activity.key))
        assertNull(PracticeActivity.named("something newer"))
    }

    @Test fun daysAddUp() {
        val report = PracticeReport(listOf(
            PracticeTime("2026-12-30", PracticeActivity(Section.VERBS), 10 * MINUTE, 1),
            PracticeTime("2026-12-30", PracticeActivity(Section.MIXED), 0, 2),
            PracticeTime("2026-12-30", PracticeActivity.SORTING, 90 * SECOND, 0),
            PracticeTime("2026-12-24", PracticeActivity(Section.VERBS), MINUTE, 1),
            PracticeTime("2026-12-23", PracticeActivity(Section.NOUNS), 20 * MINUTE, 4),
        ), listOf(true, false, true).map { AnswerRecord(words[0], now, it) }, zone = zone)
        val days = report.days(7, now = now)
        assertEquals("2026-12-24", days.first().date.toString())
        assertEquals(10 * MINUTE, days.last().total.time)
        val week = report.total(7, now = now)
        val before = report.total(7, 7, now)
        assertEquals(mapOf(Section.VERBS to 11 * MINUTE), week.sections, "a section without time is left out")
        assertEquals(90 * SECOND, week.sorting)
        assertEquals(4, week.exercises)
        assertEquals(67, week.percentRight)
        assertFalse(week.isEstimated)
        assertEquals(20 * MINUTE, before.time)
        assertNull(before.percentRight)
    }

    @Test fun earlierTimeIsEstimatedFromTheAnswers() {
        // Two exercises: three answers with a long pause in it, and an hour later one more.
        val answers = listOf(0, 20, 140, 3740).mapIndexed { index, second -> AnswerRecord(words[index], now - DAY + second * SECOND, true) } + AnswerRecord(words[9], now, true)
        val (yesterday, today) = PracticeReport(answers = answers, timedSince = now - 60 * MINUTE, zone = zone).days(2, now = now).map { it.total }
        assertEquals((15 + 20 + 60 + 15) * SECOND, yesterday.time)
        assertEquals(2, yesterday.exercises)
        assertTrue(yesterday.isEstimated)
        assertEquals(0, today.time, "measured since, not estimated")
        assertEquals(1, today.questions)
        assertFalse(today.isEstimated)
    }

    @Test fun wording() {
        assertEquals(listOf("0 min", "under 1 min", "1 min", "59 min", "1 h", "1 h 24 min"), listOf(0, 20, 60, 3540, 3600, 5040).map { PracticeReport.text(it * SECOND) })
        assertEquals("22 min more than in the 7 days before", PracticeReport.comparison(84 * MINUTE, 62 * MINUTE, 7))
        assertEquals("1 h less than in the 30 days before", PracticeReport.comparison(MINUTE, 61 * MINUTE, 30))
        assertEquals("As much as in the 7 days before", PracticeReport.comparison(600 * SECOND, 610 * SECOND, 7))
        assertNull(PracticeReport.comparison(MINUTE, 0, 7))
        assertEquals(listOf(5, 5, 10, 15, 45), listOf(0, 12, 21, 26, 100).map { PracticeReport.chartStep(it * MINUTE) })
    }

    @Test fun levelsForShowing() {
        val answers = List(6) { AnswerRecord(words[it], now + it, it > 1) }
        assertEquals(67, LevelReport(answers).percentRight(Section.VOCABULARY, Level.A1))
        assertNull(LevelReport(answers.take(4)).percentRight(Section.VOCABULARY, Level.A1))
        assertEquals("15% A1, 30% A2, 50% B1, 5% B2", LevelReport().mix(Section.VOCABULARY, Level.B1))
        assertEquals("98% A1, 2% A2", LevelReport().mix(Section.GRAMMAR, Level.A1))
        assertFalse("C2" in LevelReport().mix(Section.VOCABULARY, Level.C1))
    }
}
