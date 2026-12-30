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

    private fun pickAt(level: Level, entries: List<Entry>) = EntrySelector.select(10, entries, emptyMap(), level = level, now = NOW, random = Random)

    @Test fun newMaterialIsAMixOfLevels() {
        var harder = 0
        for (section in Section.withContent) {
            val verbs = if (section == Section.VERBS) VerbOptions(practice = setOf(VerbOptions.Practice.CONJUGATIONS)) else VerbOptions()
            val pool = Catalog.entries(SessionType(section = section, verbs = verbs), Level.B1, looksAhead = true)
            val sessions = List(30) { pickAt(Level.B1, pool).map(EntrySelector::difficulty) }
            assertTrue(sessions.all { picked -> picked.count { it > Level.B1 } <= 1 }, "at most one in ten is harder")
            val counts = sessions.flatten().groupingBy { it }.eachCount()
            assertTrue(counts.getValue(Level.B1) in 90..200, "$section: $counts")
            assertTrue(counts.getValue(Level.A1) > 15 && counts.getValue(Level.A2) > 35, "$section: $counts")
            harder += counts[Level.B2] ?: 0
        }
        assertTrue(harder > 20, "$harder")
    }

    @Test fun theMostUsefulVerbsComeUpOften() {
        val pool = Catalog.entries(SessionType(section = Section.VERBS, verbs = VerbOptions(practice = setOf(VerbOptions.Practice.CONJUGATIONS))), Level.B1, looksAhead = true)
        val verbs = List(30) { pickAt(Level.B1, pool) }.flatten().map { VerbCatalog.verb(it.id)!!.infinitive }
        assertTrue(verbs.count { it in setOf("être", "avoir", "aller", "faire") } in 20..75, "about one in seven")
        // Harder verbs come in the tenses of the user's own level.
        assertTrue(pool.all { entry -> Tense.entries.first { it.key == entry.id.split("/")[2] }.level <= Level.B1 })
    }

    @Test fun harderMaterialStaysRareWhenNothingElseIsLeft() {
        val picked = pickAt(Level.A1, makeEntries(4) + makeEntries(50, Level.A2))
        assertEquals(1, picked.count { it.level == Level.A2 })
        assertEquals(5, picked.size)
    }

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
        assertEquals(LearningProgress(toRetry = 1, onTheWay = 1, learned = 3, due = 0), LearningProgress(listOf(missed, known), NOW + MINUTE).plusKnown(3))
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

class EnglishAnswerTest {
    private fun all(english: String, french: String = "") = EnglishVariants.all(listOf(english), french).map { it.text }.toSet()
    private fun isRight(answer: String, exercise: Exercise, strictness: CheckingRules.Strictness) =
        Session(SessionType(checking = CheckingRules().with(strictness)), 1, listOf(exercise), 0).submit(answer, now = NOW)!!.second.isCorrect

    @Test fun phrasesMove() {
        assertEquals(
            setOf("In my free time, I write poetry.", "I write poetry in my free time.", "During my free time, I write poetry.", "I write poetry during my free time."),
            all("In my free time, I write poetry.", "J'écris de la poésie pendant mon temps libre."))
        assertTrue("The sea was calm after the storm." in all("After the storm, the sea was calm."))
        assertTrue("Next month, my cousin is having a baby." in all("My cousin is having a baby next month."))
        assertTrue("I'll be on vacation in a month." in all("In a month, I'll be on vacation."))
        for (alone in listOf("I don't work every day.", "I remember last night.", "It's tomorrow.", "I slept better than I did last night.", "Tomorrow is Monday.",
            "He left yesterday because he was ill.", "What are you doing tonight?", "In the class, it was noisy, but fun.")) assertEquals(setOf(alone), all(alone))
        assertEquals(setOf("We talked for thirty minutes.", "We've talked for thirty minutes."), all("We talked for thirty minutes.", "Nous avons parlé pendant trente minutes."))
        assertEquals(setOf("I sleep in the morning.", "In the morning, I sleep."), all("I sleep in the morning.", "Je dors le matin."))
    }

    @Test fun pairs() {
        // French, English, and what else is right.
        for ((french, english, others) in listOf(
            Triple("J'ai fini.", "I finished.", setOf("I've finished.")),
            Triple("Il est parti.", "He has left.", setOf("He left.", "He's left.")),
            Triple("Elle a perdu ses clés.", "She's lost her keys.", setOf("She lost her keys.", "She has lost her keys.")),
            Triple("Je n'ai pas vu ton chien.", "I didn't see your dog.", setOf("I haven't seen your dog.")),
            Triple("As-tu vu mon chien ?", "Did you see my dog?", setOf("Have you seen my dog?")),
            Triple("Il vient d'arriver.", "He just arrived.", setOf("He has just arrived.", "He's just arrived.")),
            Triple("Qu'as-tu fait ?", "What did you do?", setOf("What have you done?")),
            Triple("Je mange une pomme.", "I'm eating an apple.", setOf("I eat an apple.")),
            Triple("Elle ne travaille pas.", "She doesn't work.", setOf("She's not working.")),
            Triple("Que mange-t-il ?", "What is he eating?", setOf("What does he eat?")),
            Triple("Les enfants jouent dehors.", "The children play outside.", setOf("The children are playing outside.")),
            Triple("Tu dois partir.", "You must leave.", setOf("You have to leave.")),
            Triple("Elle doit partir.", "She's got to leave.", setOf("She must leave.", "She has to leave.", "She has got to leave.")),
            Triple("Est-ce que je dois attendre ?", "Do I have to wait?", setOf("Must I wait?")),
        )) assertEquals(others + english, all(english, french), french)
        for ((french, english) in listOf(
            "Je finissais." to "I finished.",
            "J'ai fini en 2020." to "I finished in 2020.",
            "Je savais." to "I knew.",
            "Il est cassé." to "It's broken.",
            "Je mange maintenant." to "I'm eating now.",
            "Je mange tous les jours." to "I eat every day.",
            "Demain je mangerai ici." to "I'm eating here.",
            "J'ai lu un livre." to "I like books.",
            "Que fait ton père ?" to "What does your father do?",
            "Attends ici." to "You wait here.",
            "Tu ne dois pas partir." to "You must not leave.",
            "Il a dû partir." to "He must have left.",
        )) assertEquals(setOf(english), all(english, french), french)
    }

    @Test fun hisOrHer() {
        for ((french, english, other) in listOf(
            Triple("Je lui donne mon adresse.", "I gave him my address.", "I gave her my address."), Triple("Son discours était long.", "Her speech was long.", "His speech was long."),
            Triple("Demande-lui son nom.", "Ask her her name.", "Ask him his name."), Triple("Il porte son sac.", "He carried her bag.", "He carried his bag."),
            Triple("Peux-tu l'entendre ?", "Can you hear her?", "Can you hear him?"),
        )) assertEquals(setOf(english, other), all(english, french), french)
        for ((french, english) in listOf(
            "Il porte son sac." to "He carried his bag.", "Elle vend sa maison." to "She sold her house.", "Je danse avec lui." to "I danced with him.",
            "Dis-lui que c'est bon." to "Tell him he can go.", "J'aime le son du piano." to "I love his piano.", "Je danse avec elle." to "I danced with her.",
        )) assertEquals(setOf(english), all(english, french), french)
    }

    @Test fun shortFormsAreListedOnce() {
        val exercise = Entry("sentence/x", Section.SENTENCES, "", Level.A1, Entry.Content.Translation(listOf("Qui a gagné ?"), listOf("Who won?"), true)).exercise(false)
        assertEquals(listOf("Who has won?"), exercise.alternatives("Who won?").map { it.text })
    }

    @Test fun poetryInMyFreeTime() {
        val exercise = SentenceContent.entries.first { it.id == "sentence/t6309482" }.exercise(false)
        val dog = Entry("sentence/x", Section.SENTENCES, "", Level.A1, Entry.Content.Translation(listOf("Le chien mord l'homme."), listOf("The dog bites the man."), true)).exercise(false)
        for (strictness in CheckingRules.Strictness.entries) {
            for (answer in listOf("I write poetry during my free time.", "I write poetry in my free time", "during my free time I write poetry")) assertTrue(isRight(answer, exercise, strictness), answer)
            for (answer in listOf("Poetry writes I in my free time.", "I write poetry in your free time.", "I read poetry in my free time.", "I write poetry for my free time."))
                assertFalse(isRight(answer, exercise, strictness), answer)
            assertFalse(isRight("The man bites the dog.", dog, strictness))
        }
    }

    @Test fun movedWordsAreNotMistakes() {
        val diff = AnswerDiff.compare("I write poems during my free time", "In my free time, I write poetry.", Language.ENGLISH)
        fun List<AnswerDiff.Piece>.with(mark: AnswerDiff.Mark) = filter { it.mark == mark }.map { it.text }
        assertEquals(listOf("poems ", "during "), diff.typed.with(AnswerDiff.Mark.DIFFERENT))
        assertEquals(listOf("I ", "write "), diff.typed.with(AnswerDiff.Mark.MOVED))
        assertEquals(listOf("I ", "write "), diff.answer.with(AnswerDiff.Mark.MOVED))
        assertEquals(listOf("In ", "poetry."), diff.answer.with(AnswerDiff.Mark.DIFFERENT))
    }
}
