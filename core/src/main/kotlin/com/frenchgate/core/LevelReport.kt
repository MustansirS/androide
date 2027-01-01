package com.frenchgate.core

import kotlin.math.pow
import kotlin.math.roundToInt

/**
 * How well questions of each level go the first time they are asked, and so how much of each level to ask next.
 * Every section is judged on its own: someone can be B1 in vocabulary and A2 in conjugations.
 */
class LevelReport(answers: List<AnswerRecord> = emptyList()) {
    /** Later answers to the same question say how well it was remembered, not how hard its level is. */
    private val latest = byLevel(answers.sortedBy { it.date }).mapValues { (_, all) -> all.takeLast(WINDOW) }
    /** How the latest different questions went when they last came up, which also counts what was learned since the first time. */
    private val current = byLevel(answers.sortedByDescending { it.date }).mapValues { (_, all) -> all.take(WINDOW) }

    /** Whether the first answer to each question was right. */
    private fun byLevel(answers: List<AnswerRecord>): Map<Pair<Section, Level>, List<Boolean>> =
        answers.distinctBy { it.exerciseID }.mapNotNull { answer -> place(answer.exerciseID)?.let { it to answer.correct } }.groupBy({ it.first }, { it.second })

    /** Whether it is time for the level above `own`. `null` at the highest level. */
    fun advice(own: Level): LevelAdvice? {
        val next = Catalog.levels.firstOrNull { it > own } ?: return null
        return LevelAdvice(own, next, Section.withContent.mapNotNull { section -> current[section to own]?.let { results -> LevelAdvice.Result(section, results.count { it }, results.size) } })
    }

    /** From 0 to 1. */
    internal fun score(section: Section, level: Level): Double {
        val results = latest[section to level] ?: emptyList()
        return (results.count { it } + STARTING_SCORE * STARTING_WEIGHT) / (results.size + STARTING_WEIGHT)
    }

    /** How many in 100 were right, for showing to the user. `null` after too few answers. */
    fun percentRight(section: Section, level: Level): Int? =
        latest[section to level]?.takeIf { it.size >= 5 }?.let { results -> (results.count { it } * 100.0 / results.size).roundToInt() }

    /** "15% A1, 30% A2, 50% B1, 5% B2" */
    fun mix(section: Section, own: Level): String {
        val shares = shares(section, own).filterKeys { it <= Catalog.levels.last() }
        val all = shares.values.sum()
        return shares.entries.map { (level, share) -> level to (share / all * 100).roundToInt() }.filter { it.second > 0 }.joinToString { (level, percent) -> "$percent% $level" }
    }

    /**
     * The share of new questions for each level up to the one above `own`. They add up to 1.
     * The aim is that most answers are right, but not all: easier levels fade as they go well, and return if they don't.
     */
    internal fun shares(section: Section, own: Level): Map<Level, Double> {
        val limits = Limits.of(section)
        val below = Level.entries.filter { it < own }
        // The nearest level matters most, each one further down half as much.
        fun nearness(level: Level) = 0.5.pow(own.ordinal - level.ordinal)
        val easierScore = if (below.isEmpty()) STARTING_SCORE else below.sumOf { nearness(it) * score(section, it) } / below.sumOf(::nearness)
        val ownScore = score(section, own)

        // Someone who struggles at their own level needs more of the easier ones, even when those go well.
        val easier = if (below.isEmpty()) 0.0
            else minOf(between(easierScore, 0.5 to 0.6, 0.75 to 0.45, 0.9 to limits.leastEasier) + maxOf(0.0, 0.7 - ownScore), 0.7)
        val harder = between(minOf(ownScore, easierScore), 0.6 to 0.0, 0.75 to limits.usualHarder, 0.9 to limits.mostHarder)

        // Of the easier levels, the ones that go badly get more.
        fun need(level: Level) = nearness(level) * (1.1 - score(section, level))
        val needs = below.sumOf(::need)
        return buildMap {
            for (level in below) put(level, easier * need(level) / needs)
            put(own, 1 - easier - harder)
            Level.entries.getOrNull(own.ordinal + 1)?.let { put(it, harder) }
        }
    }

    /** @property leastEasier however well the easier levels go. */
    private class Limits(val leastEasier: Double, val usualHarder: Double, val mostHarder: Double) {
        companion object {
            fun of(section: Section) = when (section) {
                // One unknown word is easy to pick up.
                Section.VOCABULARY, Section.COGNATES -> Limits(0.15, 0.05, 0.15)
                // The commonest verbs are the most irregular, so knowing some of their forms says little about the others.
                Section.VERBS -> Limits(0.3, 0.05, 0.1)
                // One question can need several things not learned yet.
                Section.GRAMMAR, Section.SENTENCES -> Limits(0.15, 0.02, 0.04)
                Section.NOUNS, Section.PREPOSITIONS, Section.ADVERBS, Section.MIXED -> Limits(0.15, 0.05, 0.1)
            }
        }
    }

    private companion object {
        /** Only the latest questions of a level count, because people improve. */
        const val WINDOW = 20
        /** Every level starts from this score, so a few answers cannot swing it. */
        const val STARTING_SCORE = 0.75
        const val STARTING_WEIGHT = 4.0

        /** Goes in straight lines from point to point, and stays level beyond them. */
        fun between(x: Double, a: Pair<Double, Double>, b: Pair<Double, Double>, c: Pair<Double, Double>): Double {
            val (from, to) = if (x < b.first) a to b else b to c
            val way = ((x - from.first) / (to.first - from.first)).coerceIn(0.0, 1.0)
            return from.second + (to.second - from.second) * way
        }
    }
}
