package com.frenchgate.app

import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.frenchgate.app.art.Look
import com.frenchgate.app.art.Theme
import com.frenchgate.app.art.ThemeID
import com.frenchgate.core.AnswerRecord
import com.frenchgate.core.AnswerTotals
import com.frenchgate.core.Catalog
import com.frenchgate.core.DeckBuilder
import com.frenchgate.core.Entry
import com.frenchgate.core.EntrySelector
import com.frenchgate.core.Exercise
import com.frenchgate.core.KnownWordTest
import com.frenchgate.core.LearningProgress
import com.frenchgate.core.Level
import com.frenchgate.core.LevelReport
import com.frenchgate.core.MINUTE
import com.frenchgate.core.PracticeActivity
import com.frenchgate.core.PracticeClock
import com.frenchgate.core.PracticeReport
import com.frenchgate.core.PracticeTime
import com.frenchgate.core.ReviewRecord
import com.frenchgate.core.Section
import com.frenchgate.core.Session
import com.frenchgate.core.SessionType
import com.frenchgate.core.SkillReport
import com.frenchgate.core.Streak
import com.frenchgate.core.Unlock
import com.frenchgate.core.Verdict
import com.frenchgate.core.WhatsNew
import com.frenchgate.core.WordMark
import com.frenchgate.core.WordSorter
import com.frenchgate.core.WordTurn
import com.frenchgate.core.readJson
import com.frenchgate.core.LearningWords
import com.frenchgate.core.practisesLearningWords
import com.frenchgate.core.testsKnownWords
import com.frenchgate.core.writeJson
import com.frenchgate.core.WordList
import kotlin.random.Random

/** What the model needs from the phone, so that tests can do without. */
interface Phone {
    fun redrawWidgets() = Unit
    /** Replaces any earlier notice, so earning more time moves it. `null` cancels it. */
    fun scheduleTimeUpNotice(unlock: Unlock?) = Unit
}

/** Connects the rules in the core module to saved data and the screens. Used on the main thread only. */
class AppModel(private val storage: Storage, val blocked: BlockedApps, private val phone: Phone, private val clock: () -> Long = System::currentTimeMillis) {
    /**
     * @property unlockedMinutes `null` when the session was practice only.
     * @property testedKnownWords whether this was a test of words marked as known.
     * @property rightIDs what was right on the first try.
     */
    data class Summary(val correct: Int, val total: Int, val missed: List<Exercise>, val section: Section, val unlockedMinutes: Int?, val testedKnownWords: Boolean = false, val rightIDs: Set<String> = emptySet(),
        /** The blocked app that led to this session, if one did. */
        val sentBy: BlockedApp? = null)

    /** A word that the last answer added to the known words, or took away from them. The user may undo either. */
    data class WordChange(val id: String, val becameKnown: Boolean)

    private class Miss(val exercise: Exercise, val typed: String, val wasFirstTry: Boolean, val earlierRecord: ReviewRecord?, val answer: Long?)

    private val settings = storage.settings
    private val saved = storage.progress

    var session by mutableStateOf(readJson<Session>(storage.sessionFile))
        private set
    /** Stays true after the last answer until the user has read the feedback. */
    var isInSession by mutableStateOf(false)
        private set
    var summary by mutableStateOf<Summary?>(null)
        private set
    private var sentBy: BlockedApp? = null
    var unlock by mutableStateOf<Unlock?>(null)
        private set
    private var records by mutableStateOf(saved.reviews())
    var marks by mutableStateOf(saved.marks())
        private set
    var progress by mutableStateOf(LearningProgress(emptyList(), 0))
        private set
    /** A word opened from a widget on the lock screen. */
    var openedWord by mutableStateOf<Entry?>(null)
    /** What changed since the version used before. Empty once the user has seen it. */
    var news by mutableStateOf(WhatsNew.since(settings.getString(Storage.SEEN_VERSION, null) ?: WhatsNew.FIRST_VERSION))
        private set
    var changedWord by mutableStateOf<WordChange?>(null)
        private set
    /** Answers the user has added with "I was right", newest first. */
    var ownAnswers by mutableStateOf(saved.ownAnswers())
        private set
    var streak by mutableStateOf(0)
        private set
    var skills by mutableStateOf(SkillReport())
        private set
    /** How each level goes, which decides the mix of levels. */
    var levels by mutableStateOf(LevelReport())
        private set
    private val practiceClock = PracticeClock()
    /** What the time counts for now. Kept while the app is in the background. */
    private var timedActivity: PracticeActivity? = null
    /** Measured but not saved yet. */
    private var unsavedTime = 0L
    private val timedSince = settings.getLong(TIMED_SINCE, 0).takeIf { it > 0 } ?: clock().also { settings.edit().putLong(TIMED_SINCE, it).apply() }
    var sessionTypes by mutableStateOf(saved.sessionTypes())
        private set
    private var chosenUnlockType by mutableStateOf(settings.getString(UNLOCK_TYPE, null))
    private var lastMiss by mutableStateOf<Miss?>(null)
    var errorMessage by mutableStateOf<String?>(null)

    private var blockingState by mutableStateOf(settings.getBoolean(BLOCKING, true))
    /** When off, French Gate is purely a learning app and never blocks anything. */
    var blockingOn
        get() = blockingState
        set(on) {
            blockingState = on
            settings.edit().putBoolean(BLOCKING, on).apply()
            updateTimeUpNotice()
        }

    private var noticeState by mutableStateOf(settings.getBoolean(NOTICE, false))
    var timeUpNoticeOn
        get() = noticeState
        set(on) {
            noticeState = on
            settings.edit().putBoolean(NOTICE, on).apply()
            updateTimeUpNotice()
        }

    private var readsState by mutableStateOf(settings.getBoolean(READS, true))
    /** On unless the user turns it off; the speaker button is always there. */
    var readsAloud
        get() = readsState
        set(on) {
            readsState = on
            settings.edit().putBoolean(READS, on).apply()
        }

    fun readNews() {
        settings.edit().putString(Storage.SEEN_VERSION, WhatsNew.version).apply()
        news = emptyList()
    }

    private var speakingState by mutableStateOf(settings.getBoolean(SPEAKS, false))
    /** Shows a microphone button wherever the answer is in French. */
    var answersBySpeaking
        get() = speakingState
        set(on) {
            speakingState = on
            settings.edit().putBoolean(SPEAKS, on).apply()
        }

    private var linksState by mutableStateOf(settings.getBoolean(VERB_LINKS, false))
    /** Shows what a verb takes in brackets after it, as in "penser (à / de)". */
    var showsVerbLinks
        get() = linksState
        set(on) {
            linksState = on
            settings.edit().putBoolean(VERB_LINKS, on).apply()
        }

    private var orderState by mutableStateOf(WordList.Order.entries.firstOrNull { it.name == settings.getString(ORDER, null) } ?: WordList.Order.NEWEST)
    /** How the list of known words is sorted and split up. */
    var knownWordsOrder
        get() = orderState
        set(new) {
            orderState = new
            settings.edit().putString(ORDER, new.name).apply()
        }

    private var groupingState by mutableStateOf(WordList.Grouping.entries.firstOrNull { it.name == settings.getString(GROUPING, null) } ?: WordList.Grouping.NONE)
    var knownWordsGrouping
        get() = groupingState
        set(new) {
            groupingState = new
            settings.edit().putString(GROUPING, new.name).apply()
        }

    private var levelState by mutableStateOf(Level.named(settings.getString(LEVEL, null) ?: "") ?: Level.A1)
    /** The difficulty of the whole app. */
    var level
        get() = levelState
        set(new) {
            if (new == levelState) return
            levelState = new
            settings.edit().putString(LEVEL, new.name).apply()
            notYet = 0
            // An unfinished session was built for the old level.
            discardSession()
            updateWidget()
        }

    /** Whether it is time for the next level. `null` at the highest one. */
    val levelAdvice get() = levels.advice(level)

    private var notYetState by mutableLongStateOf(settings.getLong(NOT_YET, 0))
    /** When the user last put the next level off. */
    private var notYet
        get() = notYetState
        set(time) {
            notYetState = time
            settings.edit().putLong(NOT_YET, time).apply()
        }

    /** Whether to bring up the next level without being asked. Not for two weeks after "Not yet". */
    val suggestsNextLevel get() = levelAdvice?.isReady == true && clock() - notYet > TWO_WEEKS

    fun postponeNextLevel() { notYet = clock() }

    private var sortOnlyState by mutableStateOf(Level.named(settings.getString(SORT_ONLY, null) ?: ""))
    /** The one level whose words the user wants to sort. `null` leaves the choice to [WordSorter]. */
    var sortOnly
        get() = sortOnlyState
        set(new) {
            sortOnlyState = new
            settings.edit().putString(SORT_ONLY, new?.name).apply()
        }

    class FinishedLevel(val level: Level, val note: String, val isLearningSome: Boolean)

    /** Set when the chosen level has no words left to sort. */
    var finishedLevel by mutableStateOf<FinishedLevel?>(null)

    init {
        Theme.look = Look.saved(settings.getString(THEME, null))
        refresh()
    }

    /** Call whenever the app comes to the front. */
    fun refresh() {
        val now = clock()
        blocked.refresh()
        unlock = storage.gate.currentUnlock()
        takeOverWidgetMarks()
        // Words marked as known are counted on their own.
        val (known, practised) = records.entries.partition { marks[it.key]?.isKnown == true }
        progress = LearningProgress(practised.map { it.value }, now).plusKnown(known.size)
        updateWidget()
        val answers = saved.recentAnswers()
        skills = SkillReport(answers)
        levels = LevelReport(answers)
        streak = Streak.length(saved.studyDays(), now)
    }

    /** Gives the widget new words when the old ones no longer fit. */
    private fun updateWidget() {
        val now = clock()
        val deck = DeckBuilder.refreshed(storage.widget.deck, level, records, marks, now, Random) ?: return
        // The widget is an extra, so a failure here is not worth interrupting the user for.
        runCatching {
            storage.widget.save(deck)
            storage.widget.save(WordTurn(since = now))
        }
        phone.redrawWidgets()
    }

    // Theme

    fun useTheme(id: ThemeID) {
        Theme.look = Look.named(id)
        settings.edit().putString(THEME, id.name).apply()
        phone.redrawWidgets()
    }

    // Words marked as known

    val knownWords: List<Entry>
        get() = marks.entries.filter { it.value.isKnown }.sortedWith(compareByDescending<Map.Entry<String, WordMark>> { it.value.date }.thenByDescending { it.key })
            .mapNotNull { Catalog.wordToKnow(it.key) }

    /** Said not to be known, or met in an exercise, and not known since. The latest first. */
    val learningWords: List<Entry> get() = LearningWords.list(null, marks, records)

    /** Where the word sort is now; the widget uses the same level. */
    val sortLevel get() = WordSorter.level(level, marks)

    /** Once the chosen level has none left, it is no longer chosen, and words come as if it never had been. */
    fun nextWordToSort(): Entry? {
        sortOnly?.let { only ->
            WordSorter.unsorted(only, marks, records).randomOrNull()?.let { return it }
            finishedLevel = FinishedLevel(only, WordSorter.finishedNote(only, marks, records), LearningWords.list(only, marks, records).isNotEmpty())
            sortOnly = null
        }
        return WordSorter.next(sortLevel, marks, records, Random)
    }

    fun mark(id: String, isKnown: Boolean) = save { setMark(id, WordMark(isKnown, clock())) }

    /** Back to normal practice, as if it had never been marked. */
    fun removeMark(id: String) = save { setMark(id, null) }

    /** What the user said about a known word, and how things were before. */
    class Recalled(val word: Entry, val remembers: Boolean, internal val mark: WordMark?, internal val record: ReviewRecord?)

    fun wordsToRecall(type: SessionType): List<Entry> = KnownWordTest.inOrder(type, marks)

    /** A forgotten word returns to practice and to the widget. */
    fun recall(word: Entry, remembers: Boolean): Recalled {
        val before = Recalled(word, remembers, marks[word.id], records[word.id])
        val now = clock()
        save {
            setMark(word.id, WordMark.recalled(before.mark, remembers, now))
            if (!remembers && before.record != null) setRecord(word.id, ReviewRecord.updated(before.record, false, now))
        }
        return before
    }

    fun undo(recalled: Recalled) {
        save {
            setMark(recalled.word.id, recalled.mark)
            recalled.record?.let { setRecord(recalled.word.id, it) }
        }
    }

    fun openWord(id: String?) {
        openedWord = id?.let(Catalog::wordToKnow)
    }

    private fun setMark(id: String, mark: WordMark?) {
        if (marks[id] == mark) return
        saved.save(id, mark)
        marks = if (mark == null) marks - id else marks + (id to mark)
    }

    /** "I know this" on the widget waits in its own file, so that it works at once, even while the app is closed. */
    private fun takeOverWidgetMarks() {
        val waiting = storage.widget.known
        if (waiting.isEmpty()) return
        if (save { waiting.forEach { (id, date) -> if (Catalog.wordToKnow(id) != null) setMark(id, WordMark(true, date)) } }) storage.widget.clearKnown()
    }

    private fun updateTimeUpNotice() = phone.scheduleTimeUpNotice(if (timeUpNoticeOn && blockingOn) unlock else null)

    // Session types

    val unlockTypes get() = sessionTypes.filter { it.unlocksApps }
    /** The session used when a blocked app sends the user here. */
    val unlockType get() = unlockTypes.firstOrNull { it.id == chosenUnlockType } ?: unlockTypes.firstOrNull()

    fun types(section: Section) = sessionTypes.filter { it.section == section }

    fun useForUnlocking(id: String) {
        chosenUnlockType = id
        settings.edit().putString(UNLOCK_TYPE, id).apply()
    }

    /** How many different exercises a session can draw on at the current level. */
    fun exerciseCount(type: SessionType) = Catalog.entries(type, level).size

    fun saveType(type: SessionType) {
        save { save(type) }
        sessionTypes = saved.sessionTypes()
    }

    fun deleteType(id: String) {
        save { deleteType(id) }
        if (session?.type?.id == id) discardSession()
        sessionTypes = saved.sessionTypes()
    }

    // Running a session

    fun canResume(type: SessionType) = session?.let { it.type == type && it.canResume(clock()) } ?: false

    /** Resumes this session if it was left within the last 10 minutes, or begins a new one. */
    fun startSession(type: SessionType) {
        summary = null
        lastMiss = null
        changedWord = null
        sentBy = null
        if (!canResume(type)) {
            val entries = if (type.testsKnownWords) KnownWordTest.entries(type, marks, Random)
                else if (type.practisesLearningWords) LearningWords.entries(type, marks, records, Random)
                else EntrySelector.select(type.wordCount, Catalog.entries(type, level, looksAhead = true), records, skills, type.focus, marks, level, levels, clock(), Random)
            if (entries.isEmpty()) {
                errorMessage = if (type.testsKnownWords) "None of the words you know are of this kind." else "This exercise has no questions at level $level. Edit it to include more."
                return
            }
            session = Session.start(type, entries, clock(), Random)
            saveSession()
        }
        isInSession = true
        timeCurrentQuestion()
    }

    /** Where a blocked app sends the user. Carries on with a session that already earns time. */
    fun startUnlockSession(from: BlockedApp? = null) {
        refresh()
        val now = clock()
        if (!blockingOn || (unlock?.timeLeft(now) ?: 0) > 0) return
        val current = session
        if (current != null && current.type.unlocksApps && !current.isFinished && (isInSession || current.canResume(now))) {
            summary = null
            isInSession = true
            timeCurrentQuestion()
        } else {
            unlockType?.let(::startSession) ?: run { errorMessage = "None of your exercises unlock your apps. Edit one and turn on unlocking." }
        }
        if (isInSession) sentBy = from
    }

    fun submit(answer: String): Verdict? {
        val current = session ?: return null
        val exercise = current.current ?: return null
        val now = clock()
        val isFirstTry = exercise.id !in current.answeredIDs
        val (next, verdict) = current.submit(answer, Catalog.words, ownAnswers(exercise), now) ?: return null
        val earlier = records[exercise.id]
        changedWord = null
        var row: Long? = null
        if (isFirstTry) save {
            setRecord(exercise.id, ReviewRecord.updated(earlier, verdict.isCorrect, now))
            val mark = WordMark.updated(marks[exercise.id], Catalog.wordToKnow(exercise.id) != null, verdict.isCorrect, now)
            val isKnown = mark?.isKnown == true
            if (isKnown != (marks[exercise.id]?.isKnown == true)) changedWord = WordChange(exercise.id, isKnown)
            setMark(exercise.id, mark)
            row = add(AnswerRecord(exercise.id, now, verdict.isCorrect))
        }
        keepTime()
        lastMiss = if (verdict.isCorrect) null else Miss(exercise, answer, isFirstTry, earlier, row)
        advance(next)
        return verdict
    }

    /** No list holds every correct translation, so the user can overrule the app on a sentence. */
    val canOverrule get() = lastMiss?.exercise?.isSentence == true && session != null

    fun overruleLastMiss() {
        val miss = lastMiss?.takeIf { canOverrule } ?: return
        val current = session ?: return
        val text = miss.typed.trim().split(Regex("\\s+")).joinToString(" ")
        save {
            if (miss.wasFirstTry) setRecord(miss.exercise.id, ReviewRecord.updated(miss.earlierRecord, true, clock()))
            miss.answer?.let(::countAsRight)
            if (text.isNotEmpty() && text !in ownAnswers(miss.exercise)) addOwnAnswer(miss.exercise, text)
        }
        ownAnswers = saved.ownAnswers()
        lastMiss = null
        advance(current.acceptingLastMiss(miss.exercise, miss.wasFirstTry))
    }

    fun ownAnswers(exercise: Exercise): List<String> =
        ownAnswers.filter { it.exerciseID == exercise.id && it.language == exercise.answerLanguage }.map { it.text }

    fun removeOwnAnswer(answer: OwnAnswer) {
        save { remove(answer) }
        ownAnswers = saved.ownAnswers()
    }

    private fun advance(next: Session) {
        session = next
        saveSession()
        // Unlock straight away, so closing the app on the last answer cannot lose it.
        if (next.isFinished) finishSession()
    }

    /** Called once the user has read the feedback, and moves on to the next question. */
    fun continueSession() = timeCurrentQuestion()

    /** Called once the user has read the feedback on the last answer. */
    fun closeSession() {
        stopTiming()
        if (session?.isFinished == true) finishSession() // Saving the unlock failed; try again.
        if (summary != null) isInSession = false
    }

    /** Leaving early earns nothing, but the session can be resumed for 10 minutes. */
    fun leaveSession() {
        stopTiming()
        isInSession = false
        session = session?.left(clock())
        saveSession()
        refresh()
    }

    fun wentToBackground() {
        updateWidget()
        unsavedTime += practiceClock.stop(clock())
        saveTime()
        if (!isInSession || session?.isFinished != false) return
        session = session?.left(clock())
        saveSession()
    }

    fun returnedToFront() {
        if (isInSession && session?.let { !it.isFinished && !it.canResume(clock()) } == true) {
            isInSession = false
            timedActivity = null
        }
        if (timedActivity != null) practiceClock.start(clock())
        refresh()
    }

    /** Unlocks only if every exercise is done. The unlock is saved before this returns. */
    private fun finishSession() {
        val finished = session?.takeIf { it.isFinished } ?: return
        val now = clock()
        val earnsTime = blockingOn && finished.type.unlocksApps
        if (earnsTime) {
            unlock = runCatching { storage.gate.unlock(finished.type.unlockMinutes, now) }.getOrElse {
                errorMessage = "The unlock could not be saved. Please try again."
                return
            }
            updateTimeUpNotice()
        }
        save {
            addStudyDay(Streak.dayKey(now))
            add(PracticeTime(Streak.dayKey(now), PracticeActivity(finished.type.section), 0, 1))
        }
        summary = Summary(finished.firstTryCorrect, finished.total, finished.missed, finished.type.section, if (earnsTime) finished.type.unlockMinutes else null, finished.type.testsKnownWords,
            finished.answeredIDs - finished.missed.map { it.id }.toSet(), sentBy)
        discardSession()
        refresh()
    }

    fun closeSummary() {
        summary = null
    }

    // Practice time

    fun answerTotals() = AnswerTotals(saved.allAnswers())

    /** What the page with the statistics shows about time. */
    fun practiceReport() = PracticeReport(saved.practice(), saved.recentAnswers(), timedSince)

    fun startTiming(activity: PracticeActivity) {
        stopTiming()
        timedActivity = activity
        practiceClock.start(clock())
    }

    /** Call at any sign that the user is busy, such as a letter typed. */
    fun keepTime() {
        unsavedTime += practiceClock.touch(clock())
    }

    /** An exercise may already have begun when the sorting screen goes away. */
    fun stopSorting() {
        if (timedActivity == PracticeActivity.SORTING) stopTiming()
    }

    private fun stopTiming() {
        unsavedTime += practiceClock.stop(clock())
        saveTime()
        timedActivity = null
    }

    private fun timeCurrentQuestion() {
        val current = session ?: return
        val exercise = current.current ?: return
        startTiming(PracticeActivity(Catalog.section(exercise.id) ?: current.type.section))
    }

    private fun saveTime() {
        val time = unsavedTime
        unsavedTime = 0
        timedActivity?.let { if (time > 0) save { add(PracticeTime(Streak.dayKey(clock()), it, time, 0)) } }
    }

    // Saving

    private fun setRecord(id: String, record: ReviewRecord) {
        saved.save(id, record)
        records = records + (id to record)
    }

    /** Saves all of it or none of it, and tells the user if that failed. */
    private fun save(work: Progress.() -> Unit): Boolean = runCatching { saved.change(work) }.onFailure {
        Log.e("FrenchGate", "Saving failed", it)
        errorMessage = "Your progress could not be saved."
        records = saved.reviews()
        marks = saved.marks()
    }.isSuccess

    private fun saveSession() {
        session?.let { runCatching { writeJson(storage.sessionFile, it) } }
    }

    private fun discardSession() {
        session = null
        storage.sessionFile.delete()
    }

    companion object {
        const val BLOCKING = "blockingOn"
        private const val NOTICE = "timeUpNotice"
        private const val READS = "readAnswersAloud"
        private const val SPEAKS = "answersBySpeaking"
        private const val VERB_LINKS = "showsVerbLinks"
        private const val THEME = "theme"
        private const val LEVEL = "level"
        private const val SORT_ONLY = "sortOnlyLevel"
        private const val ORDER = "knownWordsOrder"
        private const val GROUPING = "knownWordsGrouping"
        private const val UNLOCK_TYPE = "unlockSessionType"
        private const val TIMED_SINCE = "timedSince"
        private const val NOT_YET = "nextLevelNotYet"
        private const val TWO_WEEKS = 14 * 24 * 60 * MINUTE
    }
}
