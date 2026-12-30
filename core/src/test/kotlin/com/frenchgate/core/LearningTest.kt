package com.frenchgate.core

import java.nio.file.Files
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ExampleTest {
    @Test fun everyWordHasTwoExamplesThatContainIt() {
        val words = (Catalog.wordsToSort + Catalog.words).map { it.id }.toSet()
        assertEquals(words, Examples.lines.keys)
        val seen = mutableSetOf<String>()
        for (id in words) {
            val examples = Examples.of(id)
            assertEquals(2, examples.size, id)
            assertEquals(4, Examples.lines.getValue(id).count { it == '*' }, "one marked word in each sentence of $id")
            for (example in examples) {
                assertTrue(example.word.isNotEmpty() && example.english.isNotEmpty(), id)
                assertTrue(seen.add(example.french), "used twice: ${example.french}")
            }
        }
    }

    @Test fun onlySingleWordsHaveExamples() {
        assertEquals(Example("Où est le ", "savon", " ?", "Where's the soap?"), Examples.of("word/le savon")[0])
        assertEquals(2, Examples.of("verb/avoir/meaning").size)
        assertEquals(emptyList(), Examples.of("verb/avoir/present/je") + Examples.of("sentence/t607731"))
    }
}

class SkillTest {
    private fun report(vararg results: Pair<String, List<Boolean>>): SkillReport {
        var time = NOW - 100 * SECOND
        return SkillReport(results.flatMap { (id, outcomes) -> outcomes.map { AnswerRecord(id, time++, it) } }) { listOf(it.substringBefore('/')) }
    }

    private fun entries(count: Int, skill: String) = List(count) {
        Entry("$skill/$it", Section.GRAMMAR, skill, Level.A1, Entry.Content.Translation(listOf("a$it"), listOf("b$it"), false), skills = listOf(skill))
    }

    private fun results(count: Int, isRight: Boolean) = List(count) { isRight }

    @Test fun standings() {
        val r = report("weak/1" to listOf(true, false, false, true, false, false), "strong/1" to results(12, true),
            "few/1" to results(2, false), "learning/1" to listOf(true, true, true, false, true, true, true))
        assertEquals(listOf("WEAK", "STRONG", "UNKNOWN", "LEARNING", "UNKNOWN"), listOf("weak", "strong", "few", "learning", "never").map { r.standing(it).name })
    }

    @Test fun recentAnswersCountMore() {
        assertTrue(report("x/1" to results(8, false) + results(14, true)).scores.getValue("x").score > 0.75)
        assertEquals(SkillScore.Standing.WEAK, report("x/1" to results(14, true) + results(8, false)).standing("x"))
    }

    @Test fun sessionSharesItsPlaces() {
        val due = entries(20, "reviewed")
        val records = due.associate { it.id to ReviewRecord(1, NOW - MINUTE, NOW - DAY) }
        val skills = report("weak/x" to results(6, false))
        fun counts(focus: SessionType.Focus) = EntrySelector.select(10, due + entries(50, "weak") + entries(50, "fresh"), records, skills, focus, now = NOW, random = Random)
            .groupingBy { it.skills[0] }.eachCount()
        val balanced = counts(SessionType.Focus.BALANCED)
        assertEquals(5, balanced["reviewed"])
        assertTrue(balanced.getValue("weak") >= 3)
        assertTrue(counts(SessionType.Focus.WEAK_SPOTS).getValue("weak") >= 8)
        assertEquals(mapOf("reviewed" to 10), counts(SessionType.Focus.REVIEWS))
        assertEquals(2, counts(SessionType.Focus.NEW_MATERIAL)["reviewed"])
    }

    @Test fun strongSkillsWaitAndShortSourcesAreFilled() {
        val picked = EntrySelector.select(10, entries(50, "strong") + entries(8, "fresh"), emptyMap(), report("strong/x" to results(15, true)), now = NOW, random = Random)
        assertEquals(10, picked.size)
        assertEquals(8, picked.count { it.skills == listOf("fresh") })
    }

    @Test fun missingAFormBringsUpItsRelatives() {
        val missed = listOf("nous", "je", "vous").flatMap { p -> listOf("finir", "choisir").map { AnswerRecord("verb/$it/imperfect/$p", NOW - SECOND, false) } }
        val skills = SkillReport(missed)
        val relatives = setOf("Imparfait", "Regular -ir verbs")
        for (skill in relatives) assertEquals(SkillScore.Standing.WEAK, skills.standing(skill))
        val type = SessionType(section = Section.VERBS, focus = SessionType.Focus.WEAK_SPOTS)
        val picked = EntrySelector.select(10, Catalog.entries(type, Level.A2), emptyMap(), skills, type.focus, now = NOW, random = Random)
        assertTrue(picked.count { it.skills.any(relatives::contains) } >= 8)
    }

    /** Plays a learner who can't do regular -er verbs through several real sessions, as the app would. */
    @Test fun sessionsAdaptToWhatGoesWrong() {
        val entries = Catalog.entries(SessionType(section = Section.VERBS), Level.A2)
        fun isHard(entry: Entry) = "Regular -er verbs" in entry.skills
        val records = mutableMapOf<String, ReviewRecord>()
        val answers = mutableListOf<AnswerRecord>()
        val missed = mutableSetOf<String>()
        val shares = mutableListOf<Int>()
        var returned = 0
        for (round in 0 until 8) {
            val now = NOW + round * 20 * MINUTE
            val session = EntrySelector.select(10, entries, records, SkillReport(answers), level = Level.A2, levels = LevelReport(answers), now = now, random = Random)
            shares += session.count(::isHard)
            returned += session.count { it.id in missed }
            for (entry in session) {
                records[entry.id] = ReviewRecord.updated(records[entry.id], !isHard(entry), now)
                answers += AnswerRecord(entry.id, now, !isHard(entry))
                if (isHard(entry)) missed += entry.id
            }
        }
        assertEquals(SkillScore.Standing.WEAK, SkillReport(answers).standing("Regular -er verbs"))
        assertTrue(shares.takeLast(4).average() > 5.5, "well above their usual share: $shares")
        assertTrue(returned > 7, "missed exercises come back: $returned")
    }
}

class WordTest {
    private fun ids(level: Level) = Catalog.wordsToKnow.filter { it.level == level }.map { it.id }
    /** Marks in the order given, a second apart. */
    private fun marks(list: List<Pair<String, Boolean>>) = list.withIndex().associate { (index, mark) -> mark.first to WordMark(mark.second, NOW + index * SECOND) }
    private fun marks(ids: List<String>, isKnown: Boolean) = marks(ids.map { it to isKnown })
    private fun select(count: Int, entries: List<Entry>, marks: Map<String, WordMark>, now: Long) = EntrySelector.select(count, entries, emptyMap(), marks = marks, now = now, random = Random)
    private fun deck(old: WordDeck?, level: Level, records: Map<String, ReviewRecord> = emptyMap(), marks: Map<String, WordMark> = emptyMap(), now: Long = NOW) =
        DeckBuilder.refreshed(old, level, records, marks, now, Random)

    @Test fun knownWordsStayOutOfSessions() {
        val words = Catalog.builtIn(Section.VOCABULARY).filter { it.level == Level.A1 }
        val known = marks(words.dropLast(12).map { it.id }, true)
        repeat(20) {
            val chosen = select(10, words, known, NOW + DAY)
            assertTrue(chosen.size == 10 && chosen.none { it.id in known })
        }
        assertEquals(10, select(10, words, marks(words.map { it.id }, true), NOW).size, "better than no session")
        assertEquals(5, select(5, words.take(5), marks(words.take(5).map { it.id }, false), NOW).size, "not known is practised as usual")
    }

    @Test fun oneCheckQuestionAtATimeOnceItIsDue() {
        val words = Catalog.builtIn(Section.VOCABULARY)
        val known = marks(words.take(100).map { it.id }, true)
        fun checks(days: Int) = select(10, words, known, NOW + days * DAY).map { it.id }.filter { it in known }
        assertEquals(emptyList(), checks(13))
        assertEquals(listOf(words[0].id), checks(15), "the one that has waited longest")
    }

    @Test fun checkKeepsOrRemovesTheMark() {
        val mark = WordMark(true, NOW)
        val later = NOW + 15 * DAY
        assertNull(WordMark.updated(mark, true, false, later))
        assertEquals(WordMark(true, NOW, later + 60 * DAY), WordMark.updated(mark, true, true, later))
        val unknown = WordMark(false, NOW)
        assertEquals(unknown, WordMark.updated(unknown, true, false, later))
        assertNull(WordMark.updated(null, true, false, later))
    }

    @Test fun rightFirstTimeMakesAWordKnown() {
        val learned = WordMark.updated(null, true, true, NOW)!!
        assertEquals(WordMark(true, NOW, NOW + 14 * DAY, fromPractice = true), learned)
        assertEquals(learned, WordMark.updated(WordMark(false, NOW - MINUTE), true, true, NOW))
        assertNull(WordMark.updated(null, false, true, NOW), "sentences, genders and conjugations are only practised")
        assertNull(WordMark.updated(learned, true, false, NOW + MINUTE))
        // Practice must not make the word sort harder.
        assertEquals(Level.A2, WordSorter.level(Level.A2, ids(Level.A2).take(20).associateWith { learned }))
    }

    @Test fun kindsOfWord() {
        for ((french, expected) in listOf(
            "la maison" to WordKind.NOUNS, "l'école" to WordKind.NOUNS, "manger" to WordKind.VERBS, "se garer" to WordKind.VERBS, "avoir faim" to WordKind.VERBS,
            "cher" to WordKind.ADJECTIVES, "léger" to WordKind.ADJECTIVES, "bon marché" to WordKind.ADJECTIVES, "malade" to WordKind.ADJECTIVES,
            "hier" to WordKind.OTHER, "au revoir" to WordKind.OTHER, "néanmoins" to WordKind.OTHER, "tout le monde" to WordKind.OTHER,
        )) assertEquals(expected, Catalog.wordsToSort.first { it.answers(Language.FRENCH)[0] == french }.wordKind, french)
    }

    @Test fun knownWordTestAsksEachWordOfTheChosenKindsInTurn() {
        val words = Catalog.wordsToSort
        var marks = words.withIndex().associate { (index, word) -> word.id to WordMark(index % 2 == 0, NOW + index * SECOND) }
        val kinds = setOf(WordKind.VERBS, WordKind.ADJECTIVES)
        val type = KnownWordTest.type(kinds, 20, SessionType.Direction.MIXED)
        assertTrue(type.testsKnownWords && !type.unlocksApps && !type.repeatMissedWords)
        val chosen = KnownWordTest.entries(type, marks, Random)
        assertEquals(20, chosen.size)
        assertTrue(chosen.all { marks[it.id]!!.isKnown && it.wordKind in kinds })
        // Those just asked wait until all the others have had a turn.
        marks = marks + chosen.associate { it.id to WordMark.updated(marks[it.id], true, true, NOW + DAY)!! }
        assertTrue(KnownWordTest.entries(type, marks, Random).none { it in chosen })
        val few = mapOf(words[0].id to WordMark(true, NOW), words[1].id to WordMark(false, NOW))
        assertEquals(listOf(words[0]), KnownWordTest.entries(KnownWordTest.type(emptySet(), 50, SessionType.Direction.MIXED), few, Random))
    }

    @Test fun rememberingAndForgettingAKnownWord() {
        val mark = WordMark(true, NOW)
        val now = NOW + DAY
        assertEquals(WordMark(true, NOW, now + 60 * DAY), WordMark.recalled(mark, true, now))
        assertEquals(WordMark(false, now, fromPractice = true), WordMark.recalled(mark, false, now))
        val b1 = ids(Level.B1)
        val known = b1.take(3).withIndex().associate { (index, id) -> id to WordMark(true, NOW + index * SECOND) }
        val type = KnownWordTest.type(emptySet(), 1, SessionType.Direction.MIXED)
        assertEquals(b1.take(3), KnownWordTest.inOrder(type, known).map { it.id }, "all of them, whatever the size of a test")
        // Of some levels, alone or with a kind.
        val (a1, a2) = listOf(ids(Level.A1)[0], ids(Level.A2)[0])
        fun of(kinds: Set<WordKind>, vararg levels: Level) = KnownWordTest.inOrder(
            KnownWordTest.type(kinds, 10, SessionType.Direction.MIXED, levels = levels.toSet()), marks(listOf(a1, a2, b1[0]), true)).map { it.id }
        assertEquals(listOf(a1, b1[0]), of(emptySet(), Level.A1, Level.B1))
        assertEquals(listOf(a2), of(setOf(Catalog.wordToKnow(a2)!!.wordKind), Level.A2))
        assertEquals(emptyList(), of(emptySet(), Level.C1))
        val later = known + (b1[0] to WordMark.recalled(known[b1[0]], true, now)!!)
        assertEquals(listOf(b1[1], b1[2], b1[0]), KnownWordTest.inOrder(type, later).map { it.id }, "the ones just remembered come last")
        val up = marks(ids(Level.A2).take(8).map { it to true })
        assertEquals(Level.B1, WordSorter.level(Level.A2, up + b1.take(20).associateWith { WordMark.recalled(mark, false, now)!! }), "forgetting doesn't lower the word sort")
    }

    @Test fun sortGetsHarderAndEasier() {
        val a2 = ids(Level.A2)
        fun level(start: Level, list: List<Pair<String, Boolean>>) = WordSorter.level(start, marks(list))
        val seven = a2.take(7).map { it to true }
        assertEquals(Level.A2, level(Level.A2, emptyList()))
        assertEquals(Level.A2, level(Level.A2, seven), "too early to tell")
        val up = seven + (a2[7] to false)
        assertEquals(Level.B1, level(Level.A2, up))
        assertEquals(Level.A2, level(Level.A2, up + ids(Level.B1).take(8).map { it to false }))
        assertEquals(Level.A2, level(Level.A2, a2.take(20).map { it to false }), "never below the user's own level")
        assertEquals(Level.C1, level(Level.C1, ids(Level.C1).take(20).map { it to true }))
    }

    @Test fun sortOffersEachWordOnceUntilNoneAreLeft() {
        val marks = mutableMapOf<String, WordMark>()
        val levels = mutableListOf<Level>()
        val practised = ids(Level.A1)[0]
        val records = mapOf(practised to ReviewRecord(0, NOW, NOW))
        while (true) {
            // Working the level out from thousands of marks each time would be slow, and it stops changing.
            val level = if (marks.size < 60) WordSorter.level(Level.B1, marks) else Level.C1
            val word = WordSorter.next(level, marks, records, Random) ?: break
            assertNull(marks.put(word.id, WordMark(true, NOW + marks.size)))
            levels += word.level!!
        }
        assertEquals(Catalog.wordsToSort.size - 1, marks.size)
        assertFalse(practised in marks)
        assertEquals(List(8) { Level.B1 } + List(8) { Level.B2 } + Level.C1, levels.take(33).filterIndexed { index, _ -> index % 2 == 0 })
        assertTrue(levels.take(15).filterIndexed { index, _ -> index % 2 == 1 }.all { it < Level.B1 }, "every second word is from an easier level")
    }

    @Test fun oneLevelCanBeSortedOnItsOwn() {
        val a1 = Catalog.wordsToSort.filter { (it.level ?: Level.A1) == Level.A1 }.map { it.id }
        val some = marks(listOf(a1[0] to true, a1[1] to false))
        assertEquals(a1.drop(3), WordSorter.unsorted(Level.A1, some, mapOf(a1[2] to ReviewRecord(0, NOW, NOW))).map { it.id })
        assertEquals(Catalog.wordsToSort.size, Catalog.levels.sumOf { WordSorter.unsorted(it, emptyMap(), emptyMap()).size })

        val known = marks(a1.map { it to true })
        assertEquals("You already know all the words in our word bank that you should probably know at this level.", WordSorter.finishedNote(Level.A1, known, emptyMap()))
        val most = known + some.filterValues { !it.isKnown }
        assertEquals(emptyList(), WordSorter.unsorted(Level.A1, most, emptyMap()))
        assertEquals("You've sorted all the A1 words in our word bank. You are still learning 1 of them.", WordSorter.finishedNote(Level.A1, most, emptyMap()))
    }

    @Test fun wordsStillToLearn() {
        val a1 = ids(Level.A1)
        val b1 = ids(Level.B1)
        // Said not to be known, known, practised, learned, and said not to be known at another level.
        val some = marks(listOf(a1[0] to false, a1[1] to true, b1[0] to false))
        val records = mapOf(a1[2] to ReviewRecord(0, NOW, NOW + DAY), a1[3] to ReviewRecord(5, NOW, NOW + DAY), a1[1] to ReviewRecord(1, NOW, NOW + DAY))
        assertEquals(listOf(a1[2], b1[0], a1[0]), LearningWords.list(null, some, records).map { it.id }, "the latest first")
        assertEquals(listOf(a1[2], a1[0]), LearningWords.list(Level.A1, some, records).map { it.id })
        val type = LearningWords.type(Level.A1)
        assertTrue(type.practisesLearningWords && !type.unlocksApps && !type.testsKnownWords)
        assertEquals(setOf(a1[0], a1[2]), LearningWords.entries(type, some, records, Random).map { it.id }.toSet())
        assertEquals(listOf(a1[0]), LearningWords.entries(type.copy(wordCount = 1), some, records, Random).map { it.id }, "not practised yet")
    }

    @Test fun exercisesMakeRoomForWordsSaidNotToBeKnown() {
        val words = Catalog.entries(SessionType(), Level.B1)
        // Easy words, a few of which can also turn up as part of the usual mix.
        val unknown = marks(words.filter { it.level == Level.A1 }.take(20).map { it.id }, false)
        fun picked(records: Map<String, ReviewRecord>) =
            EntrySelector.select(10, words, records, marks = unknown, now = NOW + DAY, random = Random).map { it.id }.filter { it in unknown }
        assertTrue(picked(emptyMap()).containsAll(unknown.entries.sortedBy { it.value.date }.take(5).map { it.key }), "half, the longest waiting first")
        val due = words.filter { it.level == Level.B1 }.take(10).associate { it.id to ReviewRecord(1, NOW, NOW) }
        assertTrue(picked(due).size in 3..5, "reviews keep their half")
    }

    @Test fun widgetTurns() {
        val turn = WordTurn(4, NOW)
        assertEquals(turn, turn.advanced(NOW + 9 * MINUTE))
        assertEquals(WordTurn(6, NOW + 20 * MINUTE), turn.advanced(NOW + 25 * MINUTE))
        assertEquals(turn, turn.advanced(NOW - DAY), "a clock turned back changes nothing")
        assertEquals(7, turn.tapped(NOW + 25 * MINUTE).position, "a tap moves on from the word on screen")
        val once = turn.tapped(NOW + MINUTE)
        assertEquals(once, once.tapped(NOW + MINUTE + 600), "a double tap counts once")
        assertEquals("b", WordTurn(5, NOW).card(WordDeck(listOf("a", "b").map { WordDeck.Card(it, it, it) }, 1, NOW))?.id)
        assertNull(turn.card(WordDeck(emptyList(), 1, NOW)))
    }

    @Test fun deckLeavesOutLearnedWordsAndIncludesShakyOnes() {
        val words = ids(Level.A1)
        val records = words.take(30).associateWith { ReviewRecord(5, NOW, NOW) } + words.subList(30, 35).associateWith { ReviewRecord(0, NOW, NOW) }
        val cards = deck(null, Level.A2, records)!!.cards
        val chosen = cards.map { it.id }.toSet()
        assertEquals(40, chosen.size)
        assertTrue(words.take(30).none { it in chosen } && chosen.containsAll(words.subList(30, 35)))
        assertTrue(cards.none { "/" in it.french || it.english.isEmpty() })
        assertEquals(40, deck(null, Level.C1, Catalog.wordsToKnow.associate { it.id to ReviewRecord(6, NOW, NOW) })!!.cards.size, "every word learned")
    }

    @Test fun deckIsKeptUntilItNoLongerFits() {
        val deck = deck(null, Level.A1)!!
        val first = deck.cards[0].id
        assertNull(deck(deck, Level.A1, now = NOW + 60 * MINUTE))
        assertNotNull(deck(deck, Level.B1))
        assertNotNull(deck(deck, Level.A1, now = NOW + DAY + 1))
        assertNotNull(deck(deck, Level.A1, mapOf(first to ReviewRecord(3, NOW, NOW))))
        assertNull(deck(deck, Level.A1, marks = mapOf(first to WordMark(false, NOW + 1)), now = NOW + 2), "“Keep showing me” must not shuffle the word away")
        val unknown = marks(ids(Level.C1).take(6), false).mapValues { it.value.copy(date = NOW + 1) } + ("verb/avoir/meaning" to WordMark(false, NOW + 1))
        assertTrue(deck(deck, Level.A1, marks = unknown, now = NOW + 2)!!.cards.map { it.id }.containsAll(unknown.keys))
        val higher = deck(deck, Level.A1, marks = marks(ids(Level.A1).take(8), true))!!
        assertTrue(higher.level == 2 && higher.cards.all { Catalog.wordToKnow(it.id)?.level == Level.A2 }, "goes above the level once most words are known")
    }

    @Test fun widgetDropsAWordStraightAway() {
        val store = WordDeckStore(Files.createTempDirectory("deck").toFile())
        assertNull(store.deck)
        store.save(WordTurn(3, NOW))
        assertEquals(WordTurn(3, NOW), store.turn)
        store.save(WordDeck(listOf("a", "b").map { WordDeck.Card(it, it, it) }, 1, NOW))
        store.markKnown("a", NOW)
        assertEquals(listOf("b"), store.currentDeck?.cards?.map { it.id })
        store.markKnown("b", NOW)
        assertEquals(2, store.currentDeck?.cards?.size, "an empty widget would help nobody")
        store.clearKnown()
        assertEquals(emptyMap(), store.known)
    }

    @Test fun gapsAreReadAsWholePhrases() {
        val type = VerbOptions(VerbOptions.Practice.entries.toSet())
        val all = Section.withContent.flatMap { Catalog.entries(SessionType(section = it, verbs = type), Level.C1) }.map { it.exercise(true) }
        for ((prompt, spoken) in mapOf(
            "___ chien" to "le chien", "___ ami" to "un ami", "J'habite ___ Paris." to "J'habite à Paris.",
            "Nous allons ___ école. (to the)" to "Nous allons à l'école.", "Tu veux ___ manger ?" to "Tu veux manger ?",
            "Si nous étions riches, nous ___. (voyager)" to "Si nous étions riches, nous voyagerions.", "lent → ___" to "lentement", "je + craindre" to "je crains",
        )) assertEquals(spoken, all.first { it.prompt == prompt }.answerToSay())
        assertTrue(all.all { it.questionToSay == null }, "the answer is never spoken early")
    }
}
