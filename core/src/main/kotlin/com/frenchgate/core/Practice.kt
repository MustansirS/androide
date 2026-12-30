package com.frenchgate.core

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.abs
import kotlin.math.roundToInt

/** What practice time counts for: a section, or `null` for going through words to say which ones are known. */
data class PracticeActivity(val section: Section?) {
    val key get() = section?.key ?: "sorting"

    companion object {
        val SORTING = PracticeActivity(null)
        fun named(key: String): PracticeActivity? = if (key == SORTING.key) SORTING else Section.entries.firstOrNull { it.key == key }?.let(::PracticeActivity)
    }
}

/** Measures practice from one sign of life to the next, so a phone that is put down stops counting after a minute. */
class PracticeClock {
    private var last: Long? = null

    fun start(now: Long) {
        last = now
    }

    /** The user did something. Returns the time since they last did. */
    fun touch(now: Long): Long {
        val before = last ?: return 0
        last = now
        return (now - before).coerceIn(0, PATIENCE)
    }

    fun stop(now: Long): Long = touch(now).also { last = null }

    internal companion object {
        const val PATIENCE = MINUTE
    }
}

/**
 * The time spent on one activity on one day, as it is saved.
 * @property time in milliseconds, like all times here.
 * @property exercises how many were finished.
 */
data class PracticeTime(val day: String, val activity: PracticeActivity, val time: Long, val exercises: Int)

/**
 * How much was practised, day by day.
 * @param timedSince when time began to be measured. Before that, it is estimated from when answers were given.
 */
class PracticeReport(times: List<PracticeTime> = emptyList(), answers: List<AnswerRecord> = emptyList(), timedSince: Long = 0, private val zone: ZoneId = ZoneId.systemDefault()) {
    /**
     * One day, or several added up.
     * @property sorting kept apart, because it is not an exercise.
     * @property right on the first try.
     * @property isEstimated whether any of it is from before time was measured.
     */
    data class Total(
        val sections: Map<Section, Long> = emptyMap(), val sorting: Long = 0, val exercises: Int = 0, val questions: Int = 0, val right: Int = 0, val isEstimated: Boolean = false,
    ) {
        val time get() = sections.values.sum()
        val percentRight get() = if (questions == 0) null else (right * 100.0 / questions).roundToInt()

        operator fun plus(other: Total) = Total(
            (sections.keys + other.sections.keys).associateWith { (sections[it] ?: 0) + (other.sections[it] ?: 0) },
            sorting + other.sorting, exercises + other.exercises, questions + other.questions, right + other.right, isEstimated || other.isEstimated)

        internal companion object {
            fun of(time: Long, section: Section) = Total(if (time > 0) mapOf(section to time) else emptyMap())
        }
    }

    data class Day(val date: LocalDate, val total: Total)

    private val totals = mutableMapOf<String, Total>()

    init {
        fun add(day: String, total: Total) { totals[day] = (totals[day] ?: Total()) + total }
        for (saved in times) add(saved.day, (saved.activity.section?.let { Total.of(saved.time, it) } ?: Total(sorting = saved.time)).copy(exercises = saved.exercises))
        var earlier: Long? = null
        for (answer in answers.sortedBy { it.date }) {
            var total = Total(questions = 1, right = if (answer.correct) 1 else 0)
            if (answer.date < timedSince) {
                val gap = earlier?.let { answer.date - it } ?: Long.MAX_VALUE
                earlier = answer.date
                val isNew = gap > EXERCISE_GAP
                total = (total + Total.of(if (isNew) FIRST_QUESTION else minOf(gap, PracticeClock.PATIENCE), Catalog.section(answer.exerciseID) ?: Section.MIXED))
                    .copy(exercises = if (isNew) 1 else 0, isEstimated = true)
            }
            add(Streak.dayKey(answer.date, zone), total)
        }
    }

    /** The latest days, today last. `skipping` leaves out as many of the newest. */
    fun days(count: Int, skipping: Int = 0, now: Long): List<Day> {
        val today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
        return (count - 1 downTo 0).map { back -> today.minusDays((back + skipping).toLong()).let { Day(it, totals[Streak.dayKey(it)] ?: Total()) } }
    }

    fun total(count: Int, skipping: Int = 0, now: Long): Total = days(count, skipping, now).fold(Total()) { sum, day -> sum + day.total }

    companion object {
        /** Answers further apart than this belong to different exercises. */
        private const val EXERCISE_GAP = 3 * MINUTE
        /** How long the first question of an exercise is taken to have lasted. */
        private const val FIRST_QUESTION = 15 * SECOND

        private fun minutes(time: Long) = (time / MINUTE.toDouble()).roundToInt()

        /** "1 h 24 min" */
        fun text(time: Long): String {
            val minutes = minutes(time)
            return when {
                minutes == 0 -> if (time > 0) "under 1 min" else "0 min"
                minutes < 60 -> "$minutes min"
                minutes % 60 == 0 -> "${minutes / 60} h"
                else -> "${minutes / 60} h ${minutes % 60} min"
            }
        }

        /** "22 min more than in the 7 days before", or `null` if there is nothing to compare with. */
        fun comparison(time: Long, before: Long, days: Int): String? {
            if (before <= 0) return null
            val difference = minutes(time) - minutes(before)
            return if (difference == 0) "As much as in the $days days before"
            else "${text(abs(difference) * MINUTE)} ${if (difference > 0) "more" else "less"} than in the $days days before"
        }

        /** The distance in minutes between the two lines above the bottom of a chart, so that the longest bar fits well. */
        fun chartStep(longest: Long): Int =
            listOf(5, 10, 15, 20, 30, 45, 60, 90, 120, 180, 240).firstOrNull { it * 2.5 >= longest / MINUTE.toDouble() } ?: 480
    }
}
