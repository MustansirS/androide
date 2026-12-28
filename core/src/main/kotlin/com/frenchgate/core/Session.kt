package com.frenchgate.core

import kotlinx.serialization.Serializable
import kotlin.random.Random

/**
 * One run through a set of exercises. It can be saved and resumed. Every change gives a new copy.
 * @property missed exercises missed at least once, in the order they were first missed.
 */
@Serializable
data class Session(
    val type: SessionType,
    val total: Int,
    val queue: List<Exercise>,
    val lastActive: Long,
    val missed: List<Exercise> = emptyList(),
    val answeredIDs: Set<String> = emptySet(),
) {
    val missedIDs get() = missed.map { it.id }
    val current get() = queue.firstOrNull()
    /** Only a finished session may unlock anything. A session with no exercises never counts. */
    val isFinished get() = total > 0 && queue.isEmpty()
    val done get() = total - queue.size
    val firstTryCorrect get() = (answeredIDs - missedIDs.toSet()).size

    fun canResume(now: Long): Boolean = !isFinished && total > 0 && now - lastActive in -MINUTE..RESUME_WINDOW

    /** Call when the user leaves, so the resume window counts from that moment. */
    fun left(now: Long) = copy(lastActive = now)

    /**
     * Checks an answer to the current exercise and moves on.
     * @param vocabulary every word the user could meet, so a typo that spells a different one is refused.
     * @param ownAnswers what the user has said is right for this exercise before.
     */
    fun submit(answer: String, vocabulary: List<Entry> = emptyList(), ownAnswers: List<String> = emptyList(), now: Long): Pair<Session, Verdict>? {
        val exercise = current ?: return null
        val verdict = check(exercise, answer, vocabulary, ownAnswers)
        val rest = queue.drop(1).toMutableList()
        if (!verdict.isCorrect && type.repeatMissedWords) rest.add(minOf(REPEAT_GAP, rest.size), exercise)
        return copy(
            queue = rest, answeredIDs = answeredIDs + exercise.id, lastActive = now,
            missed = if (verdict.isCorrect || exercise.id in missedIDs) missed else missed + exercise,
        ) to verdict
    }

    private fun check(exercise: Exercise, answer: String, vocabulary: List<Entry>, ownAnswers: List<String>): Verdict {
        var rules = type.checking
        if (exercise.precision != Exercise.Precision.NORMAL) rules = rules.copy(allowTypos = false)
        if (exercise.precision == Exercise.Precision.ACCENTS) rules = rules.copy(strictAccents = true)
        val isRelaxed = rules.strictness == CheckingRules.Strictness.RELAXED
        val others = if (rules.allowTypos) vocabulary.filter { it.id != exercise.id }.flatMap { it.answers(exercise.answerLanguage) } else emptyList()
        val checker = AnswerChecker(rules)
        val (spoken, written) = exercise.variants.partition { it.style == Variant.Style.SPOKEN && !isRelaxed }
        fun check(accepted: List<String>) = checker.check(
            answer, accepted, exercise.answerLanguage, isSentence = exercise.isSentence,
            isExact = exercise.precision != Exercise.Precision.NORMAL, otherAnswers = others)
        val verdict = check(written.map { it.text } + ownAnswers)
        if (verdict is Verdict.Wrong && verdict.mistake == Verdict.Mistake.DIFFERENT && spoken.isNotEmpty() && check(spoken.map { it.text }).isCorrect) {
            return verdict.copy(mistake = Verdict.Mistake.SPOKEN)
        }
        return verdict
    }

    /** The user's own ruling on a sentence the app marked wrong: a valid translation it did not know. */
    fun acceptingLastMiss(exercise: Exercise, wasFirstTry: Boolean): Session {
        val again = queue.indexOfFirst { it.id == exercise.id }
        return copy(
            queue = if (again < 0) queue else queue.filterIndexed { index, _ -> index != again },
            missed = if (wasFirstTry) missed.filter { it.id != exercise.id } else missed,
        )
    }

    companion object {
        const val RESUME_WINDOW = 10 * MINUTE
        /** A missed exercise returns after this many others, or at the end if fewer remain. */
        internal const val REPEAT_GAP = 3

        fun start(type: SessionType, entries: List<Entry>, now: Long, random: Random): Session {
            val queue = entries.map {
                it.exercise(toFrench = when (type.direction) {
                    SessionType.Direction.ENGLISH_TO_FRENCH -> true
                    SessionType.Direction.FRENCH_TO_ENGLISH -> false
                    SessionType.Direction.MIXED -> random.nextBoolean()
                })
            }
            return Session(type, queue.size, queue, now)
        }
    }
}

/** The sessions the app starts with. All of them can be changed or deleted. */
object Starters {
    val verbLinks get() = SessionType(name = VerbLinks.INSTRUCTION, section = Section.VERBS, verbs = VerbOptions(setOf(VerbOptions.Practice.LINKS)))

    val deOrDu get() = SessionType(name = "De or du, à or au?", section = Section.GRAMMAR, topics = ArticleRules.topics.map { it.name }.toSet())

    val cognatesOnly get() = SessionType(
        name = "Cognates only", section = Section.COGNATES, direction = SessionType.Direction.FRENCH_TO_ENGLISH, topics = setOf(CognateContent.COGNATE_TOPIC))

    /** Always the same session, so it can be started from the progress screen. */
    val weakSpots = SessionType(
        id = "5B0C1F6E-7C1D-4E57-9A59-2F1D0C8E7A11", name = "My weak spots", section = Section.MIXED,
        direction = SessionType.Direction.MIXED, focus = SessionType.Focus.WEAK_SPOTS)

    val all: List<SessionType>
        get() {
            val toEnglish = SessionType.Direction.FRENCH_TO_ENGLISH
            return listOf(
                SessionType(),
                SessionType(name = "Quick 5", wordCount = 5),
                SessionType(name = "Hard 20", wordCount = 20, direction = SessionType.Direction.MIXED, checking = CheckingRules(strictAccents = true)),
                SessionType(name = "Practice", unlocksApps = false),
                SessionType(name = "Conjugations", section = Section.VERBS),
                SessionType(name = "Infinitives", section = Section.VERBS, verbs = VerbOptions(setOf(VerbOptions.Practice.INFINITIVES))),
                SessionType(name = "Participles", section = Section.VERBS, verbs = VerbOptions(setOf(VerbOptions.Practice.PAST_PARTICIPLES, VerbOptions.Practice.PRESENT_PARTICIPLES))),
                verbLinks,
                SessionType(name = "All about nouns", section = Section.NOUNS),
                SessionType(name = "Le or la?", section = Section.NOUNS, topics = setOf(NounContent.GENDER_TOPIC)),
                SessionType(name = "All prepositions", section = Section.PREPOSITIONS),
                SessionType(name = "All adverbs", section = Section.ADVERBS),
                SessionType(name = "Cognates and faux amis", section = Section.COGNATES, direction = toEnglish),
                cognatesOnly,
                SessionType(name = "Faux amis only", section = Section.COGNATES, direction = toEnglish, topics = setOf(CognateContent.FALSE_FRIEND_TOPIC)),
                SessionType(name = "All grammar", section = Section.GRAMMAR),
                deOrDu,
                SessionType(name = "Into French", section = Section.SENTENCES, wordCount = 5),
                SessionType(name = "Into English", section = Section.SENTENCES, wordCount = 5, direction = toEnglish),
                SessionType(name = "A bit of everything", section = Section.MIXED, direction = SessionType.Direction.MIXED),
                weakSpots,
            )
        }
}

/** Whether a word is a cognate or a false friend, if this session practises them. */
fun SessionType.cognateKind(exercise: Exercise): CognateKind? =
    if (section == Section.COGNATES || section == Section.MIXED && Section.COGNATES in mixedSections) Catalog.cognateKind(exercise.id) else null

/** Whether the user already knows which of the two is coming, because the session has only one of them. */
val SessionType.tellsCognateKind get() = section == Section.COGNATES && topics?.size == 1
