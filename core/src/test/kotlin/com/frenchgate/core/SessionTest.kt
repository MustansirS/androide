package com.frenchgate.core

import java.io.File
import java.nio.file.Files
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

internal const val NOW = 1_800_000_000_000L

internal fun makeEntries(count: Int, level: Level = Level.A1, section: Section = Section.VOCABULARY, strand: String = "t") = List(count) {
    Entry("$section/$level/$strand/$it", section, strand, level, Entry.Content.Translation(listOf("mot$it"), listOf("word$it"), false))
}

class SelectionTest {
    private fun pick(count: Int, entries: List<Entry>, records: Map<String, ReviewRecord> = emptyMap(), focus: SessionType.Focus = SessionType.Focus.BALANCED) =
        EntrySelector.select(count, entries, records, focus = focus, now = NOW, random = Random)

    @Test fun orderIsDueThenNewThenLeastRecentlySeen() {
        val e = makeEntries(6)
        val records = mapOf(
            e[0].id to ReviewRecord(1, NOW - 2 * DAY, NOW - 3 * DAY), e[1].id to ReviewRecord(1, NOW - DAY, NOW - 2 * DAY),
            e[2].id to ReviewRecord(3, NOW + DAY, NOW - 6 * DAY), e[3].id to ReviewRecord(3, NOW + DAY, NOW - 5 * DAY))
        for ((count, expected) in listOf(1 to listOf(0), 2 to listOf(0, 1), 4 to listOf(0, 1, 4, 5), 5 to listOf(0, 1, 4, 5, 2))) {
            assertEquals(expected.map { e[it].id }.toSet(), pick(count, e, records, SessionType.Focus.REVIEWS).map { it.id }.toSet())
        }
    }

    @Test fun smallPoolAndDuplicates() {
        val e = makeEntries(3)
        assertEquals(3, pick(10, e + e).size)
        assertTrue(pick(10, emptyList()).isEmpty())
    }

    @Test fun newMaterialComesFromTheHighestLevelFirst() =
        assertEquals(10, pick(12, makeEntries(50) + makeEntries(10, Level.B1)).count { it.level == Level.B1 })

    @Test fun strandsAndSectionsTakeTurns() {
        assertEquals(5, pick(10, makeEntries(500, strand = "big") + makeEntries(5, strand = "small")).count { it.strand == "small" })
        assertEquals(5, pick(10, makeEntries(500, Level.B1, Section.VERBS) + makeEntries(5, section = Section.NOUNS)).count { it.section == Section.NOUNS })
    }

    @Test fun missedWordsReturnSoonerThanKnownWords() {
        val known = ReviewRecord.updated(null, true, NOW)
        assertTrue(ReviewRecord.updated(null, false, NOW).due < known.due)
        val again = ReviewRecord.updated(known, true, known.due)
        assertTrue(again.due - known.due > known.due - NOW)
        assertEquals(0, ReviewRecord.updated(again, false, NOW + 9 * DAY).step)
        assertEquals(known.copy(lastSeen = NOW + 60), ReviewRecord.updated(known, true, NOW + 60), "early reviews don't advance the schedule")
    }

    @Test fun progressCountsFromTheFirstAnswer() {
        val missed = ReviewRecord.updated(null, false, NOW)
        var known = ReviewRecord.updated(null, true, NOW)
        assertEquals(LearningProgress(toRetry = 1, onTheWay = 1, learned = 0, due = 0), LearningProgress(listOf(missed, known), NOW + MINUTE))
        assertEquals(1, LearningProgress(listOf(missed, known), NOW + 11 * MINUTE).due, "the miss is ready after ten minutes")
        known = ReviewRecord.updated(known, true, NOW + DAY)
        assertFalse(known.isLearned)
        known = ReviewRecord.updated(known, true, NOW + 4 * DAY)
        assertTrue(known.isLearned)
    }
}

class SessionTest {
    private fun start(type: SessionType = SessionType(), entries: List<Entry> = makeEntries(2)) = Session.start(type, entries, NOW, Random)
    private fun Session.answer(text: String) = submit(text, now = NOW)!!.first

    @Test fun missedWordsComeBackAfterThreeOthers() {
        val words = makeEntries(6)
        val session = start(entries = words).answer("nope")
        assertEquals(listOf(1, 2, 3, 0, 4, 5).map { words[it].id }, session.queue.map { it.id })
        assertEquals(0, session.done)
        var last = session
        while (!last.isFinished) last = last.answer(last.current!!.accepted[0])
        assertEquals(5, last.firstTryCorrect)
        assertEquals(listOf(words[0].id), last.missedIDs)
    }

    @Test fun movingOnAfterAMiss() {
        val session = start(SessionType(repeatMissedWords = false)).answer("nope").answer("nope")
        assertTrue(session.isFinished)
        assertEquals(0, session.firstTryCorrect)
    }

    @Test fun acceptingAMissedSentence() {
        val session = start()
        val first = session.current!!
        val missed = session.answer("another valid answer")
        assertEquals(2, missed.queue.size)
        val accepted = missed.acceptingLastMiss(first, wasFirstTry = true)
        assertEquals(1, accepted.queue.size)
        assertEquals(1, accepted.firstTryCorrect)
    }

    @Test fun ownAnswersCount() = assertTrue(start().submit("à moi", ownAnswers = listOf("à moi"), now = NOW)!!.second.isCorrect)

    @Test fun verbFormsAreNeverForgivenAsTyposOrAccents() {
        val type = SessionType(section = Section.VERBS, checking = CheckingRules(allowTypos = true), verbs = VerbOptions(tenses = setOf(Tense.PERFECT, Tense.PRESENT)))
        val entries = Catalog.entries(type, Level.A2)
        fun answer(id: String, text: String) = start(type, entries.filter { it.id == id }).submit(text, Catalog.words, now = NOW)!!.second.isCorrect
        assertTrue(answer("verb/parler/perfect/nous", "nous avons parlé"))
        assertTrue(answer("verb/parler/perfect/nous", "avons parlé"))
        assertFalse(answer("verb/parler/perfect/nous", "nous avons parle"))
        assertFalse(answer("verb/parler/perfect/nous", "nous avons parler"))
        assertFalse(answer("verb/parler/present/tu", "tu parle"))
        assertTrue(answer("verb/acheter/present/je", "j'achete"), "no other form is spelled this way")
    }

    @Test fun savedSessionTypesLoadWithoutNewerOptions() {
        val old = """{"id":"x","name":"Mine","section":"VERBS","wordCount":7,"verbs":{"practice":["CONJUGATIONS"],"tenses":["IMPERFECT"],"kinds":["ER"]},"unknown":1}"""
        val type = json.decodeFromString<SessionType>(old)
        assertEquals(SessionType("x", "Mine", Section.VERBS, 7, verbs = VerbOptions(tenses = setOf(Tense.IMPERFECT), kinds = setOf(Verb.Kind.ER))), type)
        assertEquals(type, json.decodeFromString(json.encodeToString(type)))
    }

    @Test fun emptySessionNeverCountsAsFinished() = assertFalse(start(entries = emptyList()).isFinished)

    @Test fun direction() {
        val word = listOf(Entry(Word(Word.split("la voiture"), Word.split("car / automobile")), "Mine"))
        val toFrench = start(entries = word).current!!
        assertEquals("car / automobile", toFrench.prompt)
        assertEquals(listOf("la voiture"), toFrench.accepted)
        assertEquals(listOf("car", "automobile"), start(SessionType(direction = SessionType.Direction.FRENCH_TO_ENGLISH), word).current!!.accepted)
    }

    @Test fun resumeWithinTenMinutesAfterSaving() {
        val session = start(entries = makeEntries(3)).submit("mot0", now = NOW + 30 * SECOND)!!.first
        val restored = json.decodeFromString<Session>(json.encodeToString(session))
        assertEquals(session, restored)
        assertTrue(restored.canResume(NOW + 630 * SECOND))
        assertFalse(restored.canResume(NOW + 631 * SECOND))
        assertTrue(session.left(NOW + 1200 * SECOND).canResume(NOW + 1800 * SECOND))
    }

    @Test fun settingLimits() {
        val type = SessionType(wordCount = 0, unlockMinutes = 500).tidied()
        assertEquals(1 to 120, type.wordCount to type.unlockMinutes)
        val other = SessionType(wordCount = 99, unlockMinutes = 1).tidied()
        assertEquals(50 to 5, other.wordCount to other.unlockMinutes)
    }

    @Test fun cognates() {
        fun words(type: SessionType) = Catalog.entries(type, Level.C1).map { it.exercise(false) }
        val all = SessionType(section = Section.COGNATES)
        assertEquals(setOf(CognateKind.COGNATE, CognateKind.FALSE_FRIEND), words(all).map { all.cognateKind(it) }.toSet<CognateKind?>())
        assertFalse(all.tellsCognateKind)
        val only = Starters.cognatesOnly
        assertTrue(only.tellsCognateKind && words(only).isNotEmpty() && words(only).all { only.cognateKind(it) == CognateKind.COGNATE })
        val word = words(only)[0]
        assertNotNull(SessionType(section = Section.MIXED, mixedSections = setOf(Section.COGNATES, Section.VERBS)).cognateKind(word))
        assertNull(SessionType(section = Section.MIXED, mixedSections = setOf(Section.VOCABULARY)).cognateKind(word))
        assertNull(SessionType().cognateKind(word))
    }

    @Test fun streak() {
        val zone = java.time.ZoneId.of("Europe/Paris")
        val now = java.time.ZonedDateTime.of(2027, 1, 2, 0, 5, 0, 0, zone).toInstant().toEpochMilli()
        fun length(vararg days: String) = Streak.length(days.toSet(), now, zone)
        assertEquals(0, length())
        assertEquals(1, length("2027-01-02"))
        assertEquals(3, length("2027-01-02", "2027-01-01", "2026-12-31"))
        assertEquals(2, length("2027-01-01", "2026-12-31"), "today is still open")
        assertEquals(0, length("2026-12-31"), "yesterday was missed")
    }
}

class UnlockTest {
    private val file = File(Files.createTempDirectory("gate").toFile(), "new/unlock.json")
    private val gate = FileGate(file)

    @Test fun lockedWithoutAnUnlockOrWithADamagedFile() {
        assertFalse(gate.isUnlocked(NOW))
        gate.unlock(15, NOW)
        file.writeText("junk")
        assertFalse(gate.isUnlocked(NOW))
    }

    @Test fun expiresExactlyOnTime() {
        gate.unlock(15, NOW)
        assertTrue(FileGate(file).isUnlocked(NOW), "a fresh reader must see it at once")
        assertEquals(14 * MINUTE, gate.timeLeft(NOW + MINUTE))
        assertTrue(gate.isUnlocked(NOW + 899 * SECOND))
        assertFalse(gate.isUnlocked(NOW + 900 * SECOND))
        assertFalse(gate.isUnlocked(NOW + 30 * DAY))
    }

    @Test fun secondSessionNeverShortensTime() {
        gate.unlock(60, NOW)
        gate.unlock(5, NOW + MINUTE)
        assertEquals(59 * MINUTE, gate.timeLeft(NOW + MINUTE))
    }

    @Test fun turningTheClockBackGivesNoExtraTime() {
        gate.unlock(15, NOW)
        assertFalse(gate.isUnlocked(NOW - 60 * MINUTE))
        assertEquals(15 * MINUTE, gate.timeLeft(NOW - 5 * SECOND))
    }
}
