package com.frenchgate.core

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.Locale
import kotlin.math.abs

/** Counts days in a row with a finished session. Days are stored as "2026-12-23", so travelling cannot shift a day already earned. */
object Streak {
    fun dayKey(date: LocalDate): String = String.format(Locale.ROOT, "%04d-%02d-%02d", date.year, date.monthValue, date.dayOfMonth)

    fun dayKey(now: Long, zone: ZoneId = ZoneId.systemDefault()): String = dayKey(Instant.ofEpochMilli(now).atZone(zone).toLocalDate())

    /** Today not being done yet does not break the streak; missing all of yesterday does. */
    fun length(days: Set<String>, now: Long, zone: ZoneId = ZoneId.systemDefault()): Int {
        var day = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
        if (dayKey(day) !in days) day = day.minusDays(1)
        var count = 0
        while (dayKey(day) in days) {
            count++
            day = day.minusDays(1)
        }
        return count
    }
}

/** An unlock stored as a fixed end time, so it needs no running timer. */
@Serializable
data class Unlock(val start: Long, val end: Long) {
    /** Zero once expired. Also zero if the clock was turned back to before the unlock began, with a minute's grace for ordinary clock corrections. */
    fun timeLeft(now: Long): Long = if (now < start - MINUTE) 0 else minOf(end - now, end - start).coerceAtLeast(0)
}

/** Keeps the unlock in one small file, written in full before `unlock` returns. */
class FileGate(private val file: File) {
    /** A missing or unreadable file means locked. */
    fun currentUnlock(): Unlock? = readJson(file)

    /** Must have saved the unlock by the time it returns, because opening Instagram immediately asks whether it is unlocked. */
    fun unlock(minutes: Int, now: Long): Unlock {
        val allowed = minutes.coerceIn(SessionType.unlockMinutesRange)
        // A second session never shortens time already earned.
        val new = Unlock(now, now + maxOf(allowed * MINUTE, timeLeft(now)))
        writeJson(file, new)
        return new
    }

    fun timeLeft(now: Long): Long = currentUnlock()?.timeLeft(now) ?: 0
    fun isUnlocked(now: Long): Boolean = timeLeft(now) > 0
}

val json = Json {
    ignoreUnknownKeys = true
    coerceInputValues = true
}

inline fun <reified T> readJson(file: File): T? = runCatching { json.decodeFromString<T>(file.readText()) }.getOrNull()

/** Writes a file so that it is never left half written. */
inline fun <reified T> writeJson(file: File, value: T) {
    file.parentFile?.mkdirs()
    val draft = File.createTempFile(file.name, ".new", file.parentFile)
    try {
        draft.writeText(json.encodeToString(value))
        check(draft.renameTo(file)) { "Could not save ${file.name}" }
    } finally {
        draft.delete()
    }
}

/** One first attempt at an exercise, kept so that skills can be scored. */
@Serializable
data class AnswerRecord(val exerciseID: String, val date: Long, val correct: Boolean)

/**
 * How well the user knows one skill, such as "Imparfait" or "Regular -ir verbs".
 * @property score from 0 to 1, where recent answers count more.
 */
data class SkillScore(val skill: String, val score: Double, val answers: Int) {
    enum class Standing { WEAK, LEARNING, STRONG, UNKNOWN }

    /** Too few answers say nothing either way. */
    val standing
        get() = when {
            answers < 5 -> Standing.UNKNOWN
            score < 0.7 -> Standing.WEAK
            score >= 0.88 && answers >= 10 -> Standing.STRONG
            else -> Standing.LEARNING
        }
}

class SkillReport internal constructor(answers: List<AnswerRecord>, skills: (String) -> List<String>) {
    constructor(answers: List<AnswerRecord> = emptyList()) : this(answers, Catalog::skills)

    private class Tally(var right: Double = 0.0, var weight: Double = 0.0, var count: Int = 0)

    val scores: Map<String, SkillScore>

    init {
        val tally = mutableMapOf<String, Tally>()
        for (answer in answers.sortedBy { it.date }) {
            val weight = if (answer.exerciseID.startsWith("sentence/")) SENTENCE_WEIGHT else 1.0
            for (skill in skills(answer.exerciseID)) {
                val t = tally.getOrPut(skill) { Tally() }
                t.right = t.right * FADING + if (answer.correct) weight else 0.0
                t.weight = t.weight * FADING + weight
                t.count++
            }
        }
        scores = tally.mapValues { (skill, t) -> SkillScore(skill, (t.right + STARTING_SCORE * STARTING_WEIGHT) / (t.weight + STARTING_WEIGHT), t.count) }
    }

    fun standing(skill: String) = scores[skill]?.standing ?: SkillScore.Standing.UNKNOWN

    /** Weakest first. */
    fun skills(standing: SkillScore.Standing): List<SkillScore> =
        scores.values.filter { it.standing == standing }.sortedWith(compareBy({ it.score }, { it.skill }))

    private companion object {
        /** Each further answer makes the earlier ones count this much less. */
        const val FADING = 0.9
        /** Every skill starts from a mild assumption, so one answer cannot swing it. */
        const val STARTING_SCORE = 0.75
        const val STARTING_WEIGHT = 2.0
        /** A sentence uses several skills at once, so it says less about each. */
        const val SENTENCE_WEIGHT = 0.5
    }
}

/** What the app remembers about one word. No record means the word is new. */
@Serializable
data class ReviewRecord(val step: Int, val due: Long, val lastSeen: Long) {
    val isLearned get() = step >= LEARNED_STEP

    companion object {
        /** Days until the next review after reaching each step. A miss returns to step 0. */
        internal val intervalsInDays = listOf(0, 1, 3, 7, 14, 30, 60)
        internal const val RETRY_DELAY = 10 * MINUTE
        private const val LEARNED_STEP = 3

        /** The record after a session. `correct` means right on the first try. */
        fun updated(old: ReviewRecord?, correct: Boolean, now: Long): ReviewRecord {
            if (!correct) return ReviewRecord(0, now + RETRY_DELAY, now)
            // Seen early to fill a session: that is no evidence of longer memory, so keep the schedule.
            if (old != null && old.due > now) return old.copy(lastSeen = now)
            val step = minOf((old?.step ?: 0) + 1, intervalsInDays.lastIndex)
            return ReviewRecord(step, now + intervalsInDays[step] * DAY, now)
        }
    }
}

/**
 * Where everything practised so far stands, for showing to the user.
 * @property toRetry missed last time.
 * @property onTheWay right at least once since the last miss, but not yet often enough to be learned.
 * @property due ready to be asked again now.
 */
data class LearningProgress(val toRetry: Int, val onTheWay: Int, val learned: Int, val due: Int) {
    constructor(records: Collection<ReviewRecord>, now: Long) : this(
        toRetry = records.count { !it.isLearned && it.step == 0 },
        onTheWay = records.count { !it.isLearned && it.step > 0 },
        learned = records.count { it.isLearned },
        due = records.count { it.due <= now },
    )

    /** With this many more that were practised and are now words the user knows. They count as learned and are never due. */
    fun plusKnown(count: Int) = copy(learned = learned + count)

    val practised get() = toRetry + onTheWay + learned
}

/**
 * What the user says about a word, kept apart from what practice shows.
 * @property isKnown `false` means the user said they don't know it.
 * @property checkDue when a known word may come back as a check question.
 * @property fromPractice whether the mark comes from practice or from going through the known words, rather than from sorting.
 */
@Serializable
data class WordMark(val isKnown: Boolean, val date: Long, val checkDue: Long = date + FIRST_CHECK, val fromPractice: Boolean = false) {
    companion object {
        internal const val FIRST_CHECK = 14 * DAY
        internal const val LATER_CHECKS = 60 * DAY

        /**
         * The mark after an exercise was asked in a session. `correct` means right on the first try: that makes a word known.
         * A miss removes a "known" mark.
         * @param isWord whether the exercise asks for a single word. Nothing else can become known.
         */
        fun updated(old: WordMark?, isWord: Boolean, correct: Boolean, now: Long): WordMark? = when {
            old?.isKnown != true -> if (isWord && correct) WordMark(true, now, fromPractice = true) else old
            correct -> old.copy(checkDue = now + LATER_CHECKS)
            else -> null
        }

        /**
         * The mark after the user looked at a known word again and said whether they still remember it.
         * Forgetting one doesn't make the word sort easier.
         */
        fun recalled(old: WordMark?, remembers: Boolean, now: Long): WordMark? =
            if (remembers) updated(old, true, true, now) else WordMark(false, now, fromPractice = true)
    }
}

/** The words shown by the widget. It knows nothing about progress, so looking or turning can't change any. */
@Serializable
data class WordDeck(
    val cards: List<Card>,
    /** The level it was made for, and when, so the app can tell that it needs a new one. */
    val level: Int, val made: Long,
) {
    @Serializable
    data class Card(val id: String, val french: String, val english: String)

    /** The deck without words marked as known since it was made. If that is all of them, the old words stay. */
    fun without(known: Collection<String>): WordDeck {
        val left = cards.filter { it.id !in known }
        return if (left.isEmpty()) this else copy(cards = left)
    }
}

/** Where the widget is in its deck. Words change by themselves, worked out from the time. */
@Serializable
data class WordTurn(val position: Int = 0, val since: Long) {
    /** The turn as it stands at a later time: a new word every ten minutes. */
    fun advanced(now: Long): WordTurn {
        val steps = (maxOf(0, now - since) / INTERVAL).toInt()
        return if (steps > 0) WordTurn(position + steps, since + steps * INTERVAL) else this
    }

    /** A tap moves on to the next word, unless the word only just changed: that is a double tap. */
    fun tapped(now: Long): WordTurn {
        val current = advanced(now)
        return if (abs(now - current.since) < SECOND) current else WordTurn(current.position + 1, now)
    }

    fun card(deck: WordDeck): WordDeck.Card? = if (deck.cards.isEmpty()) null else deck.cards[position.mod(deck.cards.size)]

    companion object {
        const val INTERVAL = 10 * MINUTE
    }
}

/** A few small files shared by the app and its widgets. */
class WordDeckStore(private val folder: File) {
    private fun file(name: String) = File(folder, "$name.json")

    val deck: WordDeck? get() = readJson(file("deck"))
    val turn: WordTurn? get() = readJson(file("turn"))
    /** Words marked as known on the widget, and when, until the app has taken them over. */
    val known: Map<String, Long> get() = readJson(file("known")) ?: emptyMap()
    /** What the widget should show right now. */
    val currentDeck: WordDeck? get() = deck?.without(known.keys)

    fun markKnown(id: String, now: Long) = writeJson(file("known"), mapOf(id to now) + known)
    fun clearKnown() { file("known").delete() }
    fun save(deck: WordDeck) = writeJson(file("deck"), deck)
    fun save(turn: WordTurn) = writeJson(file("turn"), turn)
}
