package com.frenchgate.app

import android.content.Intent
import android.database.sqlite.SQLiteDatabase
import android.graphics.Bitmap
import android.widget.FrameLayout
import android.widget.RemoteViews
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.click
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasStateDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeRight
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import com.frenchgate.app.art.Look
import com.frenchgate.app.art.ThemeID
import com.frenchgate.app.ui.Motion
import com.frenchgate.app.widget.WidgetArt
import com.frenchgate.core.ArticleRule
import com.frenchgate.core.Catalog
import com.frenchgate.core.Language
import com.frenchgate.core.Level
import com.frenchgate.core.Spoken
import com.frenchgate.core.Tense
import com.frenchgate.core.WordDeck
import com.frenchgate.core.WordList
import com.frenchgate.core.WordMark
import com.frenchgate.core.WhatsNew
import com.frenchgate.core.WordSorter
import com.frenchgate.core.alternatives
import com.frenchgate.core.choices
import com.frenchgate.core.facts
import com.frenchgate.core.wordKind
import com.frenchgate.core.AnswerRecord
import com.frenchgate.core.PracticeActivity
import com.frenchgate.core.PracticeTime
import com.frenchgate.core.SECOND
import com.frenchgate.core.Section
import com.frenchgate.core.SessionType
import com.frenchgate.core.Streak
import java.time.LocalDate
import java.io.File
import java.util.UUID
import kotlin.math.ceil
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test

/** Each test starts with its own empty storage, as if the app had just been installed. */
class AppTest {
    @get:Rule val rule = createEmptyComposeRule()
    private val app = InstrumentationRegistry.getInstrumentation().targetContext.applicationContext as App
    private val run = "test-" + UUID.randomUUID()
    private var screen: ActivityScenario<MainActivity>? = null
    private val model get() = app.model

    @Before fun setUp() {
        Motion.isStill = true
        app.phoneApps = FakeApps
        InstrumentationRegistry.getInstrumentation().runOnMainSync { app.useTestStorage(run) }
        set("readAnswersAloud", false)
    }

    private object FakeApps : PhoneApps {
        val apps = listOf(BlockedApp("maps", "Maps"), BlockedApp("com.instagram.android", "Instagram"), BlockedApp("tiktok", "TikTok"), BlockedApp("com.google.android.youtube", "YouTube"))
        override fun all() = apps
        override fun title(packageName: String) = apps.firstOrNull { it.packageName == packageName }?.title
        override fun picture(packageName: String): Bitmap? = null
        override fun launcher(packageName: String): Intent? = null
        override fun neverBlocked() = emptySet<String>()
        override fun home(): String? = null
    }

    @After fun tearDown() {
        screen?.close()
        File(app.filesDir, run).deleteRecursively()
        app.deleteSharedPreferences(run)
    }

    private fun set(name: String, value: Any) {
        val settings = app.storage.value.settings.edit()
        if (value is Boolean) settings.putBoolean(name, value) else settings.putString(name, value as String)
        settings.commit()
    }

    /** As if the app had been closed and forgotten by Android, if it was open. */
    private fun launch(intent: Intent = MainActivity.open(app)) {
        screen?.close()
        InstrumentationRegistry.getInstrumentation().runOnMainSync { app.useTestStorage(run) }
        screen = ActivityScenario.launch(intent)
        rule.waitForIdle()
    }

    private fun tag(name: String) = rule.onNodeWithTag(name)
    private fun text(name: String, substring: Boolean = false) = rule.onNodeWithText(name, substring)
    private fun exists(tag: String) = rule.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()
    private fun says(text: String) = rule.onAllNodesWithText(text, substring = true).fetchSemanticsNodes().isNotEmpty()
    private fun SemanticsNodeInteraction.press() { performScrollTo().performClick() }
    /** These press the button itself, not its place on the screen, which moves when the keyboard slides in. */
    private fun skip() { text("I don't know").performSemanticsAction(SemanticsActions.OnClick) }
    private fun next() { text("Continue").performSemanticsAction(SemanticsActions.OnClick) }
    private fun back() = rule.onNodeWithContentDescription("Back").performClick()
    private fun open(section: String) = tag("section-$section").press()
    private fun start(session: String) = tag("session-$session").press()
    private fun expectStatus(word: String) = rule.onNode(hasTestTag("lock-status") and hasContentDescription("Instagram and YouTube are $word")).assertExists()

    private fun answer(wrongly: Boolean = false, change: (String) -> String = { it }) {
        val exercise = model.session!!.current!!
        tag("prompt").assertTextContains(exercise.prompt)
        if (exercise.choices.isNotEmpty()) {
            tag("choice-" + if (wrongly) exercise.choices.first { it != exercise.accepted[0] } else exercise.accepted[0]).press()
            return text("Continue").assertExists().let {}
        }
        tag("answer").performTextInput(if (wrongly) "zut" else change(exercise.accepted[0]))
        tag("answer").performImeAction()
        text("Continue").assertExists()
    }

    private fun finishSession() {
        repeat(40) {
            answer()
            next()
            if (model.summary != null) return text("right first time").assertExists().let {}
        }
        error("The session never finished")
    }

    private val takesPictures = InstrumentationRegistry.getArguments().getString("pictures") == "true"

    /** Kept only when asked for, with `-e pictures true`. */
    private fun picture(name: String) {
        if (!takesPictures) return
        rule.waitForIdle()
        // The screen shows what Compose has drawn a moment later.
        Thread.sleep(350)
        save(InstrumentationRegistry.getInstrumentation().uiAutomation.takeScreenshot(), name)
    }

    private fun save(picture: Bitmap, name: String) =
        File(app.getExternalFilesDir("pictures"), "$name.png").outputStream().use { picture.compress(Bitmap.CompressFormat.PNG, 100, it) }

    @Test fun whatsNew() {
        launch()
        expectNoNews()
        set("seenVersion", "1.0.0")
        set("blockingOn", false)
        launch()
        tag("whats-new").assertExists()
        text("Version ${WhatsNew.version}").assertExists()
        picture("whats-new")
        text("Continue").performClick()
        rule.waitUntil(5_000) { !exists("whats-new") }
        launch()
        expectNoNews()
        rule.onNodeWithContentDescription("Settings").performClick()
        tag("whats-new-link").press()
        text(WhatsNew.releases[0].changes[0].title).assertExists()
        picture("whats-new-again")
        back()
        back()

        // It waits for the end of an exercise.
        set("seenVersion", "1.0.0")
        set("blockingOn", true)
        launch(MainActivity.unlock(app, "com.instagram.android"))
        tag("prompt").assertExists()
        expectNoNews()
        text("Leave").performClick()
        tag("whats-new").assertExists()
    }

    private fun expectNoNews() = tag("whats-new").assertDoesNotExist()

    @Test fun deOrDu() {
        set("blockingOn", false)
        set("level", "A2")
        launch()
        open("grammar")
        tag("article-guide").press()
        text("Some of something").assertExists()
        picture("guide-de")
        text("À, au or aux?").press()
        text("To the, at the").assertExists()
        picture("guide-a")
        back()

        start("De or du, à or au?")
        tag("article-rule").assertDoesNotExist()
        picture("article-choices")
        for (wrongly in listOf(false, true)) {
            val rule = ArticleRule.of(model.session!!.current!!)!!
            answer(wrongly)
            tag("article-rule").assertTextContains(rule.title)
            tag("verb-links").assertDoesNotExist()
            picture(if (wrongly) "article-wrong" else "article-right")
            next()
        }
    }

    @Test fun whatFollowsAVerb() {
        set("blockingOn", false)
        set("level", "C1")
        launch()
        open("verbs")
        start("À, de or nothing?")
        text("Check").assertDoesNotExist()
        tag("verb-links").assertDoesNotExist()
        picture("choices")
        answer()
        tag("verb-links").assertExists()
        tag("feedback").assertTextContains("Correct")
        picture("choice-right")
        next()
        answer(wrongly = true)
        tag("feedback").assertTextContains("Not quite")
        text("I was right").assertDoesNotExist()
        picture("choice-wrong")
        next()
        text("Leave").performClick()
        back()

        // Brackets show only once they are switched on.
        rule.onNodeWithContentDescription("Settings").performClick()
        text("Show à and de after verbs").performScrollTo().assertIsOff().performClick().assertIsOn()
        picture("verb-setting")
        back()
        open("verbs")
        start("Conjugations")
        // About one verb in three takes something. Right answers bring new verbs, while wrong ones come back.
        for (i in 0 until 40) {
            if (rule.onAllNodes(hasTestTag("prompt") and hasText("(", substring = true)).fetchSemanticsNodes().isNotEmpty()) break
            answer()
            next()
            if (model.summary != null) {
                text("Done").performClick()
                start("Conjugations")
            }
        }
        tag("prompt").assertTextContains("(", substring = true)
        picture("brackets")
        skip()
        tag("verb-links").performScrollTo()
        picture("explained")
    }

    @Test fun leavingEarnsNothingAndFinishingUnlocksAcrossRestart() {
        launch()
        expectStatus("locked")
        picture("home-locked")
        open("vocabulary")
        picture("section")
        start("Quick 5")
        picture("question")
        skip()
        picture("missed")
        next()
        answer()
        assertEquals("the word in two sentences", 2, rule.onAllNodesWithTag("example").fetchSemanticsNodes().size)
        // Right first time, so the word is known from now on, unless the user would rather practise it.
        tag("changed-word").assertTextContains("Added to the words you know.")
        picture("correct")
        tag("keep-practising").press()
        tag("changed-word").assertTextContains("It stays in your practice.")
        next()
        text("Leave").performClick()
        tag("session-Quick 5").assertExists("back in the same section")
        back()
        expectStatus("locked")

        // The unfinished session survives the app being closed.
        launch()
        expectStatus("locked")
        open("vocabulary")
        tag("session-Quick 5").assertTextContains("Resume")
        start("Quick 5")
        finishSession()
        text("4 of 5").assertExists()
        text("Unlocked for 15 minutes").assertExists()
        text("Open", substring = true).assertDoesNotExist()
        tag("what-happens-next").assertTextContains("3 words you got right are now among the words you know. Anything else", substring = true)
        picture("finished")

        launch()
        expectStatus("unlocked")
        // Progress shows from the first day: five practised, one of them missed.
        assertEquals(listOf(5, 1, 1, 3), model.progress.run { listOf(practised, toRetry, onTheWay, learned) })
        tag("progress").performScrollTo()
        picture("home-unlocked")
    }

    @Test fun sentencesCanBeOverruled() {
        set("blockingOn", false)
        launch()
        assertTrue(!exists("lock-status"))
        picture("home-learning")
        open("sentences")
        start("Into French")
        answer(wrongly = true)
        picture("sentence")
        text("I was right").performClick()
        text("I was right").assertDoesNotExist()
        text("Counted as right").assertExists()
        next()
        finishSession()
        text("5 of 5").assertExists()
        text("Open", substring = true).assertDoesNotExist()

        // The answer is remembered, and can be taken back in Settings.
        text("Done").performClick()
        back()
        rule.onNodeWithContentDescription("Settings").performClick()
        tag("own-answers").press()
        picture("own-answers")
        rule.onNode(hasClickLabel("Remove zut")).performClick()
        text("zut").assertDoesNotExist()
        back()
        assertTrue(!exists("own-answers"))
    }

    private fun hasClickLabel(label: String) = SemanticsMatcher("does “$label”") {
        it.config.getOrNull(SemanticsActions.OnClick)?.label == label
    }

    @Test fun feedbackOnSentences() {
        set("blockingOn", false)
        set("level", "A2")
        launch()
        open("sentences")
        start("Into French")
        // A doubled letter in a long word is a slip, not a mistake.
        answer { right ->
            val word = right.split(Regex("[^\\p{L}]")).maxBy { it.length }
            right.replaceFirst(word, word.take(2) + word.drop(1))
        }
        text("Almost perfect").assertExists()
        var sawAlternatives = exists("alternatives")
        picture("almost")
        next()

        // One word too many is a mistake, and the nearest right answer is shown.
        val expected = model.session!!.current!!.accepted[0]
        answer { "zut $it" }
        text("Not quite").assertExists()
        assertTrue(says(expected))
        sawAlternatives = sawAlternatives || exists("alternatives")
        picture("marked")
        // The last word put first is right, but in another place.
        var sawMoved = false
        repeat(6) {
            if (sawAlternatives && sawMoved) return@repeat
            next()
            if (model.session == null) return@repeat
            answer { right -> right.split(" ").let { listOf("zut", it.last()) + it.dropLast(1) }.joinToString(" ") }
            sawAlternatives = sawAlternatives || exists("alternatives")
            if (!sawMoved && says("belong in another place")) {
                sawMoved = true
                picture("moved")
            }
        }
        assertTrue("no word was marked as being in another place", sawMoved)
        assertTrue("none of the sentences showed another way to say it", sawAlternatives)
        // The last sentence may have no other wording.
        if (exists("alternatives")) tag("alternatives").performScrollTo()
        picture("alternatives")
    }

    @Test fun settings() {
        set("readAnswersAloud", true)
        launch()
        expectStatus("locked")
        rule.onNodeWithContentDescription("Settings").performClick()
        text("Read French aloud").assertIsOn()
        for (blocking in listOf(false, true)) {
            text("Block Instagram and YouTube").press()
            back()
            assertEquals(blocking, exists("lock-status"))
            rule.onNodeWithContentDescription("Settings").performClick()
        }
        picture("settings")
        text("Read French aloud").press()
        text("Read French aloud").assertIsOff()
        text("Tatoeba").performScrollTo()
        picture("settings-end")
        launch()
        assertTrue(!model.readsAloud && model.blockingOn)
        tag("setup").press()
        text("Set up blocking").assertExists()
        picture("setup")
    }

    @Test fun practiceDoesNotUnlock() {
        launch()
        tag("skills").press()
        text("Your skills").assertExists()
        picture("no-skills-yet")
        back()
        open("vocabulary")
        start("Practice")
        finishSession()
        picture("practice-finished")
        text("Done").performClick()
        back()
        expectStatus("locked")
        assertNull(model.unlock)
    }

    @Test fun levelAndTenseControls() {
        launch()
        rule.onNodeWithContentDescription("Level B1").press()
        open("verbs")
        text("Level B1").assertExists()
        picture("verbs")
        text("New exercise").press()
        for (kind in listOf("ER", "IR")) {
            tag("kind-$kind").press()
            tag("kind-$kind").assertIsOff()
        }
        picture("editor-groups")
        text("Match my level (B1)").press()
        picture("editor-tenses")
        for (tense in Tense.entries) if (tense.level <= Level.B1 && tense != Tense.IMPERFECT) tag("tense-${tense.key}").press()
        // The name comes last: while the keyboard slides in, a tap on a switch can miss.
        tag("name").performScrollTo().performTextInput("Imparfait")
        text("Save").performClick()

        start("Imparfait")
        for (number in 1..3) {
            tag("instruction").assertTextContains("Imparfait")
            // Only the group that was left on.
            tag("verb-group").assertTextContains("group 3", substring = true)
            answer(wrongly = number == 1)
            assertTrue("after a miss and after a hit", exists("present-reference"))
            if (number < 3) picture("conjugation-$number")
            if (number == 2) {
                val conditional = tag("every-${Tense.CONDITIONAL.key}")
                fun length() = conditional.fetchSemanticsNode().config[SemanticsProperties.Text].size
                val short = length()
                conditional.press()
                val hasOnePerson = says("pleuvoir") || says("falloir")
                assertTrue("all persons are listed", hasOnePerson || length() > short)
                picture("every-tense")
            }
            next()
        }
        text("Leave").performClick()
        picture("sessions")

        // The présent can be switched off.
        rule.onNodeWithContentDescription("Edit Imparfait").press()
        text("Show conjugations").press()
        text("Off").performClick()
        tag("strictness").press()
        picture("strictness")
        text("Strict").performClick()
        text("Save").performClick()
        assertEquals(true, model.sessionTypes.first { it.name == "Imparfait" }.checking.strictAccents)
        start("Imparfait")
        answer()
        assertTrue(!exists("present-reference") && !exists("every-tense"))
        next()
        text("Leave").performClick()

        // The level and the new session are still there after a restart.
        launch()
        rule.onNodeWithContentDescription("Level B1").assertIsSelected()
        open("verbs")
        rule.onNodeWithContentDescription("Edit Imparfait").press()
        text("Delete exercise").press()
        text("Delete").performClick()
        assertTrue(!exists("session-Imparfait") && exists("session-Conjugations"))
    }

    @Test fun weakSpotsAreFoundAndPractised() {
        launch()
        open("nouns")
        start("Le or la?")
        // Miss six words, each once: a missed word keeps coming back until it is answered.
        val missed = mutableSetOf<String>()
        while (missed.size < 6) {
            if (missed.add(model.session!!.current!!.id)) skip() else answer()
            next()
        }
        text("Leave").performClick()
        back()
        tag("skills").press()
        text("Needs work").assertExists()
        assertTrue(model.skills.standing("Nouns: Gender").name == "WEAK")
        picture("skills")
        text("Practise my weak spots").performClick()
        answer()
    }

    @Test fun practiceTime() {
        fun time() = tag("practice-time").fetchSemanticsNode().config[SemanticsProperties.Text].first().text
        launch()
        tag("practice").press()
        assertEquals("0 min", time())
        picture("practice-empty")
        back()

        // One question, and the time it took.
        open("nouns")
        start("Le or la?")
        answer()
        next()
        text("Leave").performClick()
        back()
        tag("practice").press()
        assertTrue(time(), time() in listOf("under 1 min", "1 min"))
        rule.onAllNodesWithTag("day")[6].press()
        tag("day-details").assertTextContains("100% right first time. Nouns", substring = true)
        back()

        // Two months of it.
        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            model.level = Level.B1
            app.storage.value.progress.change { addSamplePractice() }
        }
        launch()
        tag("practice").press()
        val week = time()
        picture("practice-1")
        text("30 days").performClick()
        assertNotEquals(week, time())
        assertEquals(30, rule.onAllNodesWithTag("day").fetchSemanticsNodes().size)
        picture("practice-2-month")
        tag("levels-verbs").press()
        tag("mix").performScrollTo().assertTextContains("Verbs: new questions are now ", substring = true)
        picture("practice-3-levels")
        tag("totals-all").performScrollTo().assert(hasContentDescription(" right of ", substring = true))
        picture("practice-4-totals")
    }

    @Test fun nextLevel() {
        set("blockingOn", false)
        launch()
        tag("next-level").assertDoesNotExist()
        InstrumentationRegistry.getInstrumentation().runOnMainSync { app.storage.value.progress.change { addSamplePractice() } }
        launch()
        tag("next-level").assertTextContains("You are ready for A2")
        picture("next-level-home")
        text("Not yet").press()
        tag("next-level").assertDoesNotExist()

        // The page with the progress still offers it.
        tag("practice").press()
        text("Move up to A2").performScrollTo()
        picture("next-level-page")
        text("Move up to A2").performClick()
        assertEquals(Level.A2, model.level)
        text("Move up to A2").assertDoesNotExist()
        tag("next-level").assertExists()
    }

    @Test fun eitherGenderIsRight() {
        launch()
        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            model.startSession(SessionType(section = Section.VOCABULARY, topics = setOf("Describing things")))
        }
        var seen = 0
        while (seen < 2 && model.summary == null) {
            val exercise = model.session!!.current!!
            val feminine = exercise.alternatives(exercise.accepted[0], isRight = false).firstOrNull()?.text
            // The feminine whenever there is one, and then a mistake. Any other word is answered rightly, or it would keep coming back.
            val isMistake = seen == 1 && feminine != null
            answer(isMistake) { feminine ?: it }
            if (feminine != null) {
                tag("feedback").assertTextContains(if (isMistake) "Not quite" else "Correct")
                tag("alternatives").performScrollTo().assertTextContains(if (isMistake) "feminine" else "masculine")
                picture(if (isMistake) "gender-wrong" else "gender-right")
                seen++
            }
            next()
        }
        assertEquals(2, seen)
    }

    private fun Progress.addSamplePractice() {
        val now = System.currentTimeMillis()
        val sections = Section.withContent
        for (back in 0 until 60) {
            if (back % 7 == 3) continue
            val day = Streak.dayKey(LocalDate.now().minusDays(back.toLong()))
            sections.forEachIndexed { index, section ->
                if ((index + back) % 3 != 0 && section != Section.ADVERBS)
                    add(PracticeTime(day, PracticeActivity(section), (70L - back) * (sections.size - index) * (3 + back % 4) * SECOND / 3, index % 2))
            }
            add(PracticeTime(day, PracticeActivity.SORTING, 50 * SECOND, 0))
        }
        sections.forEachIndexed { index, section ->
            if (section != Section.ADVERBS) for (level in Catalog.levels.take(if (index < 2) 4 else 3))
                Catalog.entries(SessionType(section = section), level).filter { Catalog.level(it.id) == level }.take(20).forEachIndexed { number, entry ->
                    add(AnswerRecord(entry.id, now - number * 40_000 * SECOND, (number * 7 + index) % 20 < 21 - level.rank * 3 - index % 3))
                }
        }
    }

    @Test fun speakerNeverGivesTheAnswerAway() {
        set("blockingOn", false)
        launch()
        open("sentences")
        start("Into French")
        assertTrue(!exists("speak"))
        answer()
        assertTrue(exists("speak"))
        next()
        text("Leave").performClick()
        start("Into English")
        assertTrue("the French is already on screen", exists("speak"))
        picture("speaker-question")
    }

    @Test fun mixedSession() {
        set("level", "A2")
        launch()
        open("mixed")
        picture("mixed")
        start("A bit of everything")
        finishSession()
        text("10 of 10").assertExists()
    }

    @Test fun cognateHostsWaitForTheAnswer() {
        launch()
        open("cognates")
        picture("cognates")
        start("Cognates and faux amis")
        picture("cognate-question")
        answer()
        picture("cognate-answer")
    }

    @Test fun sortingWords() {
        launch()
        tag("sort").press()
        // The word in a sentence, on its card.
        tag("example").assertExists()
        picture("sort")
        fun word() = tag("word").fetchSemanticsNode().config[SemanticsProperties.Text].joinToString()
        // One swipe each way, then the buttons.
        val first = word()
        tag("sort-card").performTouchInput { swipeRight() }
        text("This time: 1 known, 0 to learn").assertExists()
        val second = word()
        assertNotEquals(first, second)
        // Only one: none for the word just sorted.
        tag("example").assertExists()
        picture("sort-next")
        tag("sort-card").performTouchInput { swipeLeft() }
        text("This time: 1 known, 1 to learn").assertExists()
        rule.onNodeWithContentDescription("Undo").performClick()
        text("This time: 1 known, 0 to learn").assertExists()
        assertEquals("the last word comes back", second, word())
        for (count in 2..8) {
            text("I know it").performClick()
            text("This time: $count known, 0 to learn").assertExists()
        }
        tag("sort-level").assertTextContains("You know most of these, so here come A2 words too")
        picture("sort-harder")

        // The list shows them all, and any can be undone.
        tag("known-words").performClick()
        picture("known-words")
        rule.onNode(hasScrollToNodeAction()).performScrollToNode(hasClickLabel("Undo $second"))
        rule.onNode(hasClickLabel("Undo $second")).performClick()
        text(second).assertDoesNotExist()
        back()
        tag("known-words").assertTextContains("7 words")
        launch()
        tag("sort").assertTextContains("7 marked as known")
    }

    @Test fun sortingOneLevel() {
        launch()
        val c1 = WordSorter.unsorted(Level.C1, emptyMap(), emptyMap())
        InstrumentationRegistry.getInstrumentation().runOnMainSync { for (word in c1.drop(1)) model.mark(word.id, true) }
        tag("sort").press()
        fun choice(level: String) = rule.onNodeWithContentDescription("Only $level words")
        for (level in Catalog.levels) choice(level.name).assertIsNotSelected()
        tag("sort-level").assertTextContains("Level A1")
        choice("B1").performClick()
        choice("B1").assertIsSelected()
        tag("sort-level").assertTextContains("Only B1 words. Tap B1 again for all levels")
        picture("sort-level-b1")
        // It is still chosen the next time.
        launch()
        tag("sort").press()
        choice("B1").assertIsSelected()
        choice("B1").performClick()
        choice("B1").assertIsNotSelected()

        // The last word of a level, and then the level again.
        choice("C1").performClick()
        tag("word").assertTextContains(c1[0].answers(Language.FRENCH)[0])
        text("I know it").performClick()
        for (again in listOf(false, true)) {
            if (again) choice("C1").performClick()
            text("No more C1 words to sort").assertExists()
            text("You already know all the words in our word bank that you should probably know at this level.").assertExists()
            if (again) picture("sort-level-done")
            text("OK").performClick()
            text("No more C1 words to sort").assertDoesNotExist()
            choice("C1").assertIsNotSelected()
            // Words of other levels go on.
            tag("word").assertExists()
        }
    }

    @Test fun marksFromTheFirstVersionAreKept() {
        val file = File(app.filesDir, "$run/old.db")
        SQLiteDatabase.openOrCreateDatabase(file, null).use {
            it.execSQL("CREATE TABLE mark (id TEXT PRIMARY KEY, known INTEGER NOT NULL, date INTEGER NOT NULL, check_due INTEGER NOT NULL)")
            it.execSQL("INSERT INTO mark VALUES ('a', 1, 5, 6), ('b', 0, 7, 8)")
            it.version = 1
        }
        Progress(app, file).use { saved ->
            val old = mapOf("a" to WordMark(true, 5, 6), "b" to WordMark(false, 7, 8))
            assertEquals(old, saved.marks())
            val new = WordMark(true, 9, 10, fromPractice = true)
            saved.save("c", new)
            assertEquals(old + ("c" to new), saved.marks())
        }
    }

    @Test fun aWordStandsUnderEachOfItsTopics() {
        launch()
        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            for (word in listOf("le poisson", "la mère")) model.mark("word/$word", true)
            model.knownWordsGrouping = WordList.Grouping.TOPIC
        }
        tag("sort").press()
        tag("known-words").performClick()
        val list = rule.onNode(hasScrollToNodeAction())
        text("2 words").assertExists()
        for (title in listOf("Animals (1)", "Food and drink (1)", "People and family (1)")) {
            list.performScrollToNode(hasText(title))
            text(title).assertExists()
        }
        picture("test-two-topics")
        list.performScrollToNode(hasText("le poisson"))
        rule.onAllNodesWithText("Undo")[0].performClick()
        text("1 word").assertExists()
        assertEquals(listOf("word/la mère"), model.knownWords.map { it.id })
    }

    @Test fun wordsStillToLearn() {
        launch()
        val c1 = WordSorter.unsorted(Level.C1, emptyMap(), emptyMap())
        InstrumentationRegistry.getInstrumentation().runOnMainSync { for (word in c1.drop(1)) model.mark(word.id, true) }
        tag("sort").press()
        text("I don't").performClick()
        text("This time: 0 known, 1 to learn").assertExists()
        rule.onNodeWithContentDescription("Only C1 words").performClick()
        text("I don't").performClick()
        text("You've sorted all the C1 words in our word bank. You are still learning 1 of them.").assertExists()
        picture("learning-message")
        text("Show them").performClick()

        // Only that level's, then all of them.
        val choice = rule.onNodeWithContentDescription("Only C1 words")
        choice.assertIsSelected()
        tag("practise").assertTextContains("Practise this word")
        rule.onNode(hasClickLabel("I know it now ${c1[0].answers(Language.FRENCH)[0]}")).assertExists()
        choice.performClick()
        tag("practise").assertTextContains("Practise these 2 words")
        picture("learning-list")
        tag("practise").performClick()
        repeat(2) {
            answer()
            next()
        }
        text("2 of 2").assertExists()
        tag("what-happens-next").assertTextContains("2 words you got right are now among the words you know", substring = true)
        text("Done").performClick()
        assertEquals(0, model.learningWords.size)
        back()

        // Another one, known after all.
        tag("learning-words").assertTextContains("0 words")
        text("I don't").performClick()
        tag("learning-words").assertTextContains("1 word")
        picture("learning-sort")
        tag("learning-words").performClick()
        val last = model.learningWords.single().answers(Language.FRENCH)[0]
        rule.onNode(hasClickLabel("I know it now $last")).performClick()
        tag("practise").assertDoesNotExist()
        assertEquals(0, model.learningWords.size)
    }

    @Test fun goingThroughKnownWords() {
        launch()
        tag("sort").press()
        repeat(3) { text("I know it").performClick() }
        text("This time: 3 known, 0 to learn").assertExists()
        val second = model.knownWords[1]
        tag("known-words").performClick()
        tag("recall").performScrollTo().assertTextContains("Go through all 3 words")
        picture("recall-choose")
        // Only the chosen kind.
        val kind = second.wordKind
        tag("kind-$kind").press()
        val size = model.knownWords.count { it.wordKind == kind }
        tag("recall").performScrollTo().assertTextContains(if (size == 1) "Go through 1 word" else "Go through all $size words")
        text("All 3").press()
        tag("recall").press()

        fun word() = tag("word").fetchSemanticsNode().config[SemanticsProperties.Text].joinToString()
        text("Do you remember it?").assertExists()
        tag("recall-place").assertTextContains("1 of 3")
        picture("recall-card")
        // The meaning waits for a tap.
        text("Tap to see the meaning").assertExists()
        tag("meaning").assertDoesNotExist()
        tag("sort-card").performTouchInput { click(Offset(centerX, height * 0.9f)) }
        tag("meaning").assertExists()
        text("Tap to see the meaning").assertDoesNotExist()
        picture("recall-shown")
        tag("sort-card").performTouchInput { swipeRight() }
        text("This time: 1 remembered, 0 forgotten").assertExists()
        tag("recall-place").assertTextContains("2 of 3")
        text("Tap to see the meaning").assertExists()
        val forgotten = word()
        assertEquals("in the order they were marked", second.answers(Language.FRENCH)[0], forgotten)
        val before = model.marks
        tag("sort-card").performTouchInput { swipeLeft() }
        text("This time: 1 remembered, 1 forgotten").assertExists()
        assertEquals(false, model.marks[second.id]?.isKnown)
        rule.onNodeWithContentDescription("Undo").performClick()
        text("This time: 1 remembered, 0 forgotten").assertExists()
        assertEquals(forgotten, word())
        assertEquals(before, model.marks)
        text("I forgot").performClick()
        text("I remember").performClick()
        text("Those were all of them.").assertExists()
        picture("recall-done")
        back()
        tag("recall").performScrollTo().assertTextContains("Go through all 2 words")
        assertTrue(second !in model.knownWords)
    }

    @Test fun knownWordsTest() {
        launch()
        tag("sort").press()
        repeat(12) { text("I know it").performClick() }
        tag("known-words").performClick()
        tag("start-test").assertTextContains("Test me on 10 words")
        picture("test-choose")
        // Choosing a kind narrows down the test and the list.
        val kind = model.knownWords[0].wordKind
        val size = minOf(10, model.knownWords.count { it.wordKind == kind })
        tag("kind-$kind").performClick()
        tag("kind-$kind").assertIsSelected()
        tag("start-test").assertTextContains("Test me on $size ${if (size == 1) "word" else "words"}")
        picture("test-kind")
        text("All 12").performClick()
        // So does choosing one or more levels.
        val easy = model.knownWords.count { it.level == Level.A1 }
        fun level(name: String) = rule.onNodeWithContentDescription("Level $name")
        level("C1").performClick()
        level("C1").assertIsSelected()
        tag("start-test").assertTextContains("No such words")
        level("A1").performClick()
        tag("start-test").assertTextContains("Test me on ${minOf(10, easy)} words")
        tag("recall").assertTextContains("Go through all $easy words")
        picture("test-level")
        level("A1").performClick()
        level("C1").performClick()
        tag("start-test").assertTextContains("Test me on 10 words")
        // So does choosing a topic.
        val topic = model.knownWords[0].facts!!.topics[0]
        val about = model.knownWords.count { topic in it.facts!!.topics }
        tag("topic").press()
        picture("test-topics")
        text("$topic ($about)").press()
        tag("start-test").assertTextContains("Test me on ${minOf(10, about)} ${if (about == 1) "word" else "words"}")
        tag("topic").press()
        text("Any topic").press()

        // The list can be put in order and split up, and stays that way.
        tag("order").press()
        text("A to Z").press()
        for (grouping in listOf(WordList.Grouping.GENDER, WordList.Grouping.TOPIC)) {
            tag("grouping").press()
            text(grouping.title).press()
            val groups = WordList.arrange(model.knownWords, WordList.Order.ALPHABETICAL, grouping)
            rule.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("${groups[0].title} (${groups[0].words.size})"))
            picture("test-$grouping")
            rule.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("${groups.last().title} (${groups.last().words.size})"))
            rule.onNode(hasScrollToNodeAction()).performScrollToNode(hasTestTag("grouping"))
        }
        launch()
        tag("sort").press()
        tag("known-words").performClick()
        tag("order").performScrollTo().assert(hasStateDescription("A to Z"))
        tag("start-test").press()

        // Two misses stay missed, and one is undone at once.
        answer(wrongly = true)
        tag("changed-word").assertTextContains("back in your practice", substring = true)
        picture("test-miss")
        tag("keep-known").press()
        text("It stays marked as known.").assertExists()
        next()
        repeat(9) {
            answer(wrongly = it < 2)
            next()
        }
        text("7 of 10").assertExists()
        text("Words you missed").assertExists()
        assertEquals(10, model.knownWords.size)
        picture("test-finished")
        // Another can be undone at the end.
        rule.onAllNodesWithTag("keep-known").onFirst().press()
        assertEquals(2, rule.onAllNodesWithText("Kept as known").fetchSemanticsNodes().size)
        text("Done").performClick()
        assertEquals(11, model.knownWords.size)
    }

    /** Android's home screen refuses some kinds of view, and shows an error in their place. */
    @Test fun widgetLoads() {
        val short = WordDeck.Card("a", "ici", "here")
        val long = WordDeck.Card("b", "la salle de bain", "bathroom")
        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            RemoteViews(app.packageName, R.layout.word_widget).apply(app, FrameLayout(app))
            for (theme in ThemeID.entries) {
                model.useTheme(theme)
                for ((width, height) in listOf(170 to 170, 150 to 270, 350 to 170, 350 to 80, 110 to 110)) {
                    val picture = WidgetArt(app, width.toDouble(), height.toDouble()).draw(if (width == 170) short else long, isAwake = width != 350, showsTick = true)
                    assertEquals(ceil(width * app.resources.displayMetrics.density).toInt(), picture.width)
                    if (takesPictures) save(picture, "widget-$theme-$width-$height")
                }
            }
        }
    }

    @Test fun wordOpensFromTheLockScreenWidget() {
        launch(MainActivity.word(app, "word/le tapis"))
        text("le tapis").assertExists()
        picture("word-sheet")
        text("I know this").performClick()
        text("Keep showing me").assertDoesNotExist()
        assertEquals(1, model.knownWords.size)
    }

    private class Silence(seconds: Int) : Sound {
        private var left = seconds * VoskEars.RATE
        override fun read(buffer: ShortArray) = minOf(left, buffer.size).also { left -= it; buffer.fill(0) }
        override fun close() = Unit
    }

    /** With made-up ears that hear every trick only when they listen freely. */
    @Test fun speakingTest() {
        InstrumentationRegistry.getInstrumentation().uiAutomation.grantRuntimePermission(app.packageName, android.Manifest.permission.RECORD_AUDIO)
        val (ears, microphone) = app.ears to app.microphone
        app.microphone = { Silence(1) }
        app.ears = object : Ears {
            override fun prepare() = Unit
            override fun listen(sound: Sound, hint: String?, isStopped: () -> Boolean) = Heard(Spoken.lines.first { it.expected == hint }.say.lowercase(), hint!!)
        }
        try {
            launch()
            rule.onNodeWithContentDescription("Settings").performClick()
            tag("speaking-test").press()
            for ((index, line) in Spoken.lines.withIndex()) {
                text("${index + 1} of 20").assertExists()
                tag("say").assertTextContains(line.say)
                text("Speak").performClick()
                rule.waitUntil(5000) { says("Next") }
                if (line.isTrick) {
                    text("This one is a trick", substring = true).assertExists()
                    picture("speaking-trick")
                }
                text("Next").performClick()
            }
            text("Listening freely: 20 of 20").assertExists()
            text("Knowing the answer: 16 of 20").assertExists()
            picture("speaking-results")
            text("Copy the results").performClick()
            assertEquals(0, model.streak)
        } finally {
            app.ears = ears
            app.microphone = microphone
        }
    }

    /** The real thing: its library and French model load, and silence is not taken for words. */
    @Test fun earsHearNothingInSilence() {
        val ears = VoskEars(app)
        assertEquals(Heard("", ""), ears.listen(Silence(2), "le chat") { false })
        assertEquals(Heard("", ""), ears.listen(Silence(2), null) { false })
    }

    @Test fun answeringBySpeaking() {
        InstrumentationRegistry.getInstrumentation().uiAutomation.grantRuntimePermission(app.packageName, android.Manifest.permission.RECORD_AUDIO)
        val (ears, microphone) = app.ears to app.microphone
        var says = ""
        app.microphone = { Silence(1) }
        app.ears = object : Ears {
            override fun prepare() = Unit
            override fun listen(sound: Sound, hint: String?, isStopped: () -> Boolean): Heard {
                assertNull("the answer must stay secret", hint)
                while (says == "wait" && !isStopped()) Thread.sleep(20)
                return Heard(says.replace("wait", "zut alors"), "")
            }
        }
        set("blockingOn", false)
        try {
            launch()
            open("sentences")
            start("Into French")
            assertTrue("off until it is turned on", !exists("microphone"))
            text("Leave").performClick()
            back()
            rule.onNodeWithContentDescription("Settings").performClick()
            text("Answer by speaking").press()
            assertTrue(model.answersBySpeaking)
            picture("speaking-setting")
            back()

            open("sentences")
            start("Into French")
            picture("speaking-button")
            tag("microphone").performClick()
            rule.waitUntil(5000) { says("I heard nothing") }
            // It listens until it is stopped, and nothing else can be pressed meanwhile.
            says = "wait"
            tag("microphone").performClick()
            rule.waitUntil(5000) { says("Listening…") }
            text("I don't know").assertIsNotEnabled()
            picture("speaking-listening")
            tag("microphone").performClick()
            rule.waitUntil(5000) { says("zut alors") }
            assertNull("nothing is checked until the user says so", model.session!!.answeredIDs.firstOrNull())
            picture("speaking-heard")
            // A second try replaces the first, and is written like the right answer it sounds like.
            val right = model.session!!.current!!.accepted[0]
            says = right.lowercase().trimEnd('.', '!', '?', ' ')
            tag("microphone").performClick()
            rule.waitUntil(5000) { says(right) }
            text("Check").performClick()
            text("I was right").assertDoesNotExist()
            next()
            // Typing still works as before.
            answer()
            next()
            text("Leave").performClick()
            start("Into English")
            assertTrue("the answer is in English", !exists("microphone"))
        } finally {
            app.ears = ears
            app.microphone = microphone
        }
    }

    @Test fun switchingThemes() {
        launch()
        assertEquals("until another is chosen", "Transhumans", com.frenchgate.app.art.Theme.look.name)
        // Ends on Cyberpunk, so that the restart has something to remember.
        for (id in listOf(ThemeID.MEDIEVAL, ThemeID.OLYMPUS, ThemeID.ECLIPSE, ThemeID.TRANSHUMANS, ThemeID.CAT_KING, ThemeID.CYBERPUNK)) {
            rule.onNodeWithContentDescription("Settings").performClick()
            tag("themes").press()
            tag("theme-$id").press()
            tag("theme-$id").assertIsSelected()
            picture("theme-$id-1")
            text("Preview").performScrollTo()
            text("Open the gate").press()
            picture("theme-$id-open")
            text("Happy").press()
            text("Another button").performScrollTo()
            picture("theme-$id-2")
            back()
            back()
            picture("theme-$id-3")
            open("verbs")
            start("Conjugations")
            picture("theme-$id-4")
            skip()
            picture("theme-$id-5")
            next()
            text("Leave").performClick()
            back()
        }
        launch()
        assertEquals("Cyberpunk", com.frenchgate.app.art.Theme.look.name)
    }

    @Test fun choosingAppsToBlock() {
        launch()
        expectStatus("locked")
        rule.onNodeWithContentDescription("Settings").performClick()
        tag("blocked-apps").press()
        rule.waitUntil(5000) { exists("block-tiktok") }
        tag("block-com.instagram.android").assertIsOn()
        tag("block-tiktok").assertIsOff().performClick()
        tag("block-tiktok").assertIsOn()
        picture("blocked-apps")
        assertEquals("Instagram, TikTok and YouTube", model.blocked.names)
        tag("block-maps").performClick()
        assertEquals("Instagram, Maps and 2 more apps", model.blocked.names)
        for (name in listOf("maps", "com.instagram.android", "com.google.android.youtube")) tag("block-$name").performClick()
        // The last one stays.
        tag("block-tiktok").performClick()
        text("Keep at least one app here", substring = true).assertExists()
        text("OK").performClick()
        tag("block-tiktok").assertIsOn()
        back()
        text("Block TikTok").assertExists()
        picture("blocked-settings")

        // Still so after a restart, and TikTok now leads to an exercise.
        launch(MainActivity.unlock(app, "tiktok"))
        finishSession()
        text("Open TikTok").assertExists()
        text("Done").performClick()
        rule.onNode(hasTestTag("lock-status") and hasContentDescription("TikTok is unlocked")).assertExists()
    }

    /** What this phone really has. */
    @Test fun phoneListsItsApps() {
        val apps = InstalledApps(app)
        val names = apps.all().map { it.packageName }
        assertTrue("$names", names.isNotEmpty())
        for (never in listOf(app.packageName, "com.android.settings", apps.home())) assertTrue("$never can't be blocked", never !in names)
        assertTrue(apps.title(names[0]) != null && apps.picture(names[0]) != null && apps.launcher(names[0]) != null)
        assertNull(apps.title("not.installed"))
    }

    @Test fun blockedAppStartsTheChosenSession() {
        launch(MainActivity.unlock(app, "com.google.android.youtube"))
        tag("prompt").assertExists()
        assertEquals(model.unlockType, model.session?.type)
        skip()
        // Coming here again carries on with the same session.
        val before = model.session
        InstrumentationRegistry.getInstrumentation().runOnMainSync { model.startUnlockSession(BlockedApp("com.instagram.android", "Instagram")) }
        assertEquals(before, model.session)
        next()
        finishSession()
        // Only the way back to the app that was opened last.
        text("Open Instagram").assertExists()
        text("Open YouTube").assertDoesNotExist()
        picture("finished-instagram")
        text("Done").performClick()
        // Once there is time left, it leads nowhere in particular.
        InstrumentationRegistry.getInstrumentation().runOnMainSync { model.startUnlockSession() }
        expectStatus("unlocked")
    }

    /** Every theme must be readable: 4.5 to 1 is the accepted minimum for text. */
    @Test fun themesAreReadable() {
        fun check(name: String, a: Color, b: Color) {
            val (dark, light) = listOf(a.luminance(), b.luminance()).sorted()
            assertTrue(name, (light + 0.05) / (dark + 0.05) >= 4.5)
        }
        for (look in ThemeID.entries.map(Look::named)) {
            val backs = mapOf("background" to look.background, "backgroundEnd" to look.backgroundEnd, "panel" to look.panel)
            val signals = mapOf("action" to look.action, "good" to look.good, "bad" to look.bad, "accent" to look.accent)
            for ((name, color) in signals + mapOf("text" to look.text, "muted" to look.muted)) for ((place, back) in backs) check("${look.name}: $name on $place", color, back)
            for ((name, color) in signals) check("${look.name}: onAction on $name", look.onAction, color)
        }
    }
}
