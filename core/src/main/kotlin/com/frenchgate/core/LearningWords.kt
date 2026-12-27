package com.frenchgate.core

import kotlin.random.Random

/** The words the user is still learning: said not to be known, or met in an exercise, and neither known nor learned since. */
object LearningWords {
    internal const val ID = "5D0C1F7A-93B2-4E58-A6C4-2B7E81D3F046"

    /**
     * Practice of these words only.
     * @param level whose words to ask; `null` means every level.
     */
    fun type(level: Level?) = SessionType(
        ID, "Words you're learning", direction = SessionType.Direction.MIXED, unlocksApps = false, topics = level?.let { setOf(it.name) })

    /** The latest first. */
    fun list(level: Level?, marks: Map<String, WordMark>, records: Map<String, ReviewRecord>): List<Entry> = Catalog.wordsToSort.filter {
        (it.id in marks || it.id in records) && marks[it.id]?.isKnown != true && records[it.id]?.isLearned != true && (level == null || (it.level ?: Level.A1) == level)
    }.sortedWith(compareByDescending<Entry> { maxOf(marks[it.id]?.date ?: 0L, records[it.id]?.lastSeen ?: 0L) }.thenByDescending { it.id })

    /** Those not practised for longest come first, so that every word gets its turn. */
    fun entries(type: SessionType, marks: Map<String, WordMark>, records: Map<String, ReviewRecord>, random: Random): List<Entry> =
        list(type.topics?.firstOrNull()?.let(Level::named), marks, records)
            .sortedWith(compareBy({ records[it.id]?.lastSeen ?: 0L }, { it.id })).take(type.wordCount).shuffled(random)
}

val SessionType.practisesLearningWords get() = id == LearningWords.ID
