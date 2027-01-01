package com.frenchgate.core

/** Whether the user is ready for the next level, judged by their latest answers at their own. */
data class LevelAdvice(val level: Level, val next: Level, val sections: List<Result>) {
    /** How the latest different questions of one section went, at most 20 of them. */
    data class Result(val section: Section, val right: Int, val count: Int) {
        internal val percent get() = percentOf(right, count)
    }

    val right get() = sections.sumOf { it.right }
    val count get() = sections.sumOf { it.count }
    internal val percent get() = percentOf(right, count)
    /** The worst section that keeps the user at this level, if one does. */
    internal val behind get() = sections.filter { it.count >= SECTION_QUESTIONS && it.percent < SECTION_PERCENT }.minByOrNull { it.percent }

    val isReady get() = count >= NEEDED_QUESTIONS && percent >= NEEDED_PERCENT && behind == null

    val title get() = when {
        isReady -> "You are ready for $next"
        count < NEEDED_QUESTIONS -> "Too early to say"
        percent >= NEEDED_PERCENT -> "Almost ready for $next"
        else -> "$level is right for you now"
    }

    val text: String get() {
        if (count < NEEDED_QUESTIONS) return "$count of the $NEEDED_QUESTIONS different $level questions needed to tell whether you are ready for $next. No section counts for more than 20."
        val score = "You got $right of your latest $count $level questions right, or $percent%."
        if (percent < NEEDED_PERCENT) return "$score From $NEEDED_PERCENT%, it is time for $next."
        val behind = behind ?: return score
        return "$score Only ${behind.section.title} is still behind, with ${behind.right} of ${behind.count}. It needs $SECTION_PERCENT%."
    }

    /** Sections that say nothing yet, because too few of their questions at this level were answered. */
    val hardlyPractised get() = Section.withContent.filter { section -> (sections.firstOrNull { it.section == section }?.count ?: 0) < SECTION_QUESTIONS }

    private companion object {
        /** Two sections at the very least, because no section counts for more than 20. */
        const val NEEDED_QUESTIONS = 40
        const val NEEDED_PERCENT = 85
        /** One weak section should not be left behind, but a few answers don't make it weak. */
        const val SECTION_QUESTIONS = 10
        const val SECTION_PERCENT = 70
    }
}

/** Rounded down, so that 84.9 is not shown as the 85 it takes. */
private fun percentOf(right: Int, count: Int) = if (count == 0) 0 else right * 100 / count

/** Every answer ever given, counted by section and level. Only the first try in each exercise is one. */
class AnswerTotals(answers: List<AnswerRecord> = emptyList()) {
    data class Count(val right: Int = 0, val all: Int = 0)

    private val counts: Map<Pair<Section, Level>, Count> = answers.mapNotNull { answer -> place(answer.exerciseID)?.let { it to answer.correct } }
        .groupBy({ it.first }, { it.second }).mapValues { (_, results) -> Count(results.count { it }, results.size) }

    /** @param section `null` for all of them together. */
    fun count(section: Section?, level: Level): Count =
        if (section != null) counts[section to level] ?: Count()
        else counts.filterKeys { it.second == level }.values.let { all -> Count(all.sumOf { it.right }, all.sumOf { it.all }) }
}

/** Where a question belongs. `null` if it no longer exists. */
internal fun place(exerciseID: String): Pair<Section, Level>? =
    Catalog.section(exerciseID)?.let { section -> Catalog.level(exerciseID)?.let { section to it } }
