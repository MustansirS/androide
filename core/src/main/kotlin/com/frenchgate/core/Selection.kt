package com.frenchgate.core

import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.ln
import kotlin.random.Random

object EntrySelector {
    /**
     * Shares the session between due reviews, weak skills and new material, as `focus` says.
     * If one of them runs short, the others fill its places, then the least recently seen.
     * Words the user marked as known stay out, except for one check question now and then,
     * or when nothing else is left. Words they said they don't know get up to half of what reviews and weak skills leave.
     * The chosen entries come back in random order. A small pool gives a shorter session.
     * @param level the user's own. New material is a mix around it.
     * @param levels how well each level goes, which decides the mix. It also limits what is above the user's level, reviews included.
     */
    fun select(
        count: Int, entries: List<Entry>, records: Map<String, ReviewRecord>, skills: SkillReport = SkillReport(),
        focus: SessionType.Focus = SessionType.Focus.BALANCED, marks: Map<String, WordMark> = emptyMap(), level: Level = Level.C2,
        levels: LevelReport = LevelReport(), now: Long, random: Random,
    ): List<Entry> {
        val everything = entries.distinctBy { it.id }
        val (marked, pool) = everything.partition { marks[it.id]?.isKnown == true }
        val known = marked.sortedBy { marks.getValue(it.id).checkDue }
        val checks = known.filter { marks.getValue(it.id).checkDue <= now }

        val (seen, unseen) = pool.partition { it.id in records }
        fun record(entry: Entry) = records.getValue(entry.id)
        val due = seen.filter { record(it).due <= now }.sortedBy { record(it).due }
        val early = seen.filter { record(it).due > now }.sortedBy { record(it).lastSeen }

        // Weak skills take turns, weakest first. Fresh examples come before ones already seen.
        val weak = roundRobin(skills.skills(SkillScore.Standing.WEAK).map { (skill) ->
            inOrder(unseen.filter { skill in it.skills }, level, levels, random) + early.filter { skill in it.skills }
        })
        // What is already strong can wait: its reviews keep it alive.
        val (strong, other) = unseen.partition { entry -> entry.skills.firstOrNull()?.let { skills.standing(it) == SkillScore.Standing.STRONG } ?: false }
        val new = inOrder(other, level, levels, random) + inOrder(strong, level, levels, random)

        // What the user said they don't know, the longest waiting first.
        val asked = unseen.filter { it.id in marks }.sortedBy { marks.getValue(it.id).date }

        val chosen = mutableListOf<Entry>()
        val taken = mutableSetOf<String>()
        val above = Level.entries.getOrNull(level.ordinal + 1)
        var harder = ceil(count * (pool.map { it.section }.distinct().maxOfOrNull { levels.shares(it, level)[above] ?: 0.0 } ?: 0.0)).toInt()
        fun take(limit: Int, source: List<Entry>) {
            var left = minOf(limit, count - chosen.size)
            for (entry in source) {
                if (left <= 0) return
                if (entry.id in taken) continue
                if (difficulty(entry) > level && harder-- <= 0) continue
                taken += entry.id
                chosen += entry
                left--
            }
        }
        val dueShare = ceil(count * focus.due).toInt()
        val weakShare = ceil(count * focus.weak).toInt()
        take(1, checks)
        take(dueShare, due)
        take(weakShare, weak)
        take((count - chosen.size + 1) / 2, asked)
        take(count - dueShare - weakShare, new)
        for (source in listOf(due, weak, new, early, known)) take(count, source)
        return chosen.shuffled(random)
    }

    /**
     * A verb counts by its own level, even in a harder tense: "que j'aie" is still practice of "avoir".
     * What follows a verb has a level of its own: "tenir" is easy, "tenir à" less so.
     * The user's own words have no level and always fit.
     */
    internal fun difficulty(entry: Entry): Level {
        val verb = if ("/link/" in entry.id) null else VerbCatalog.verb(entry.id)
        return verb?.level ?: entry.level ?: Level.A1
    }

    /**
     * A mix of levels, taking turns between sections and strands,
     * so 5,000 conjugations cannot crowd out 80 participles.
     */
    private fun inOrder(entries: List<Entry>, level: Level, report: LevelReport, random: Random): List<Entry> =
        takeTurns(entries.groupBy { it.section }.values.map { section ->
            val shares = report.shares(section.first().section, level)
            // The essential verbs have a share of their own, because every level brings new tenses of them.
            val (essential, other) = section.partition(VerbCatalog::isEssential)
            val parts = other.groupBy { if (it.level == null) level else difficulty(it) }.toSortedMap().map { (level, part) ->
                // A level with no share still comes last, for when nothing else is left.
                maxOf(shares[level] ?: 0.0, 1e-9) to inTurns(part, random)
            }
            if (parts.isEmpty()) inTurns(essential, random)
            else mixed(if (essential.isEmpty()) parts else parts + (parts.sumOf { it.first } * VerbCatalog.ESSENTIAL_SHARE to inTurns(essential, random)), random)
        }, random)

    /** In random order, but with every strand in turn. */
    private fun inTurns(entries: List<Entry>, random: Random) = takeTurns(entries.groupBy { it.strand }.values.map { shuffled(it, random) }, random)

    /** Draws each next one from a part picked by its share. */
    private fun mixed(parts: List<Pair<Double, List<Entry>>>, random: Random): List<Entry> {
        class Part(val weight: Double, val entries: Iterator<Entry>)
        val left = parts.map { (share, entries) -> Part(share, entries.iterator()) }.toMutableList()
        return buildList {
            while (left.isNotEmpty()) {
                var place = random.nextDouble() * left.sumOf { it.weight }
                val part = left.firstOrNull { place -= it.weight; place < 0 } ?: left.last()
                add(part.entries.next())
                if (!part.entries.hasNext()) left -= part
            }
        }
    }

    /** In random order, with the most useful verbs more often near the front. */
    private fun shuffled(entries: List<Entry>, random: Random): List<Entry> {
        if (entries.first().section != Section.VERBS) return entries.shuffled(random)
        return entries.map { it to -ln(random.nextDouble()) / (VerbCatalog.verb(it.id)?.let(VerbCatalog::weight) ?: 1.0) }.sortedBy { it.second }.map { it.first }
    }

    private fun takeTurns(groups: List<List<Entry>>, random: Random) = roundRobin(groups.shuffled(random))

    private fun roundRobin(groups: List<List<Entry>>): List<Entry> =
        (0 until (groups.maxOfOrNull { it.size } ?: 0)).flatMap { turn -> groups.mapNotNull { it.getOrNull(turn) } }
}

/** Offers words to sort into known and not known. */
object WordSorter {
    /** How many answers at a level decide whether it is too easy, and how many of them count as most or few. */
    private const val WINDOW = 8
    private const val MOST = 6
    private const val FEW = 2

    /**
     * The level to show now: the user's own, then harder while they know most words, and back down if they know few.
     * Words known from practice don't count: the ones missed there leave no mark, so it would only ever go up.
     */
    fun level(start: Level, marks: Map<String, WordMark>): Level {
        class Answer(val level: Level, val id: String, val mark: WordMark)
        val answers = marks.filterValues { !it.fromPractice }.mapNotNull { (id, mark) -> Catalog.wordToKnow(id)?.level?.let { Answer(it, id, mark) } }
            .sortedWith(compareBy({ it.mark.date }, { it.id }))
        val top = Catalog.levels.last()
        var level = minOf(start, top)
        var recent = emptyList<Boolean>()
        for (answer in answers) {
            if (answer.level != level) continue
            recent = (recent + answer.mark.isKnown).takeLast(WINDOW)
            if (recent.size < WINDOW) continue
            val known = recent.count { it }
            if (known >= MOST && level < top) {
                level = Level.entries[level.ordinal + 1]
                recent = emptyList()
            } else if (known <= FEW && level > start) {
                level = Level.entries[level.ordinal - 1]
                recent = emptyList()
            }
        }
        return level
    }

    /**
     * A word not yet sorted or practised. Every second one comes from the easier levels, while they last.
     * When a level runs out, harder words come first, then easier ones.
     */
    fun next(level: Level, marks: Map<String, WordMark>, records: Map<String, ReviewRecord>, random: Random): Entry? {
        val left = Catalog.wordsToSort.filter { it.id !in marks && it.id !in records }.groupBy { it.level ?: Level.A1 }
        val easier = left.filterKeys { it < level }.values.flatten()
        if (marks.size % 2 != 0 && easier.isNotEmpty()) return easier.random(random)
        val (above, below) = left.keys.sorted().partition { it >= level }
        return (above + below.reversed()).firstOrNull()?.let { left.getValue(it).random(random) }
    }

    /** The words of one level not yet sorted or practised, for a user who chose that level. */
    fun unsorted(level: Level, marks: Map<String, WordMark>, records: Map<String, ReviewRecord>): List<Entry> =
        Catalog.wordsToSort.filter { (it.level ?: Level.A1) == level && it.id !in marks && it.id !in records }

    /** Why a level has nothing left to sort. Only someone who knows all its words is told so. */
    fun finishedNote(level: Level, marks: Map<String, WordMark>, records: Map<String, ReviewRecord>): String {
        val toLearn = LearningWords.list(level, marks, records).size
        return if (toLearn == 0) "You already know all the words in our word bank that you should probably know at this level."
        else "You've sorted all the $level words in our word bank. You are still learning $toLearn of them."
    }
}

/** Picks words for the widget that the user doesn't know well yet. */
object DeckBuilder {
    internal const val SIZE = 40

    /**
     * A new deck, or `null` if the old one still fits: same level, made today, with nothing learned or marked since.
     * @param level the user's own. The deck goes above it once they know most of its words.
     */
    fun refreshed(old: WordDeck?, level: Level, records: Map<String, ReviewRecord>, marks: Map<String, WordMark> = emptyMap(), now: Long, random: Random): WordDeck? {
        val current = WordSorter.level(level, marks)
        fun isDone(id: String) = records[id]?.isLearned == true || marks[id]?.isKnown == true
        if (old != null && old.cards.isNotEmpty() && old.level == current.rank && abs(now - old.made) < DAY && old.cards.none { isDone(it.id) } &&
            marks.none { (id, mark) -> !mark.isKnown && mark.date > old.made && old.cards.none { it.id == id } }) return null

        val words = Catalog.wordsToKnow
        fun Entry.fits() = (this.level ?: Level.A1) <= current
        // Practised but shaky, the least known first; then what the user said they don't know;
        // then never seen, from the highest level down.
        val shaky = words.filter { !isDone(it.id) && it.id in records && (it.fits() || it.id in marks) }.shuffled(random).sortedBy { records.getValue(it.id).step }
        val unknown = Catalog.wordsToSort.filter { marks[it.id]?.isKnown == false && it.id !in records }.shuffled(random)
        val unseen = words.filter { it.fits() && it.id !in marks && it.id !in records }.shuffled(random).sortedByDescending { it.level ?: Level.A1 }
        val fresh = unknown + unseen
        val sure = shaky.take(maxOf(SIZE / 2, SIZE - fresh.size))
        // Someone who knows every word still gets a widget.
        val chosen = (sure + fresh.take((SIZE - sure.size).coerceAtLeast(0))).ifEmpty { words.shuffled(random).take(SIZE) }
        return WordDeck(chosen.shuffled(random).map {
            WordDeck.Card(it.id, it.answers(Language.FRENCH)[0], it.answers(Language.ENGLISH).take(2).joinToString(" / "))
        }, current.rank, now)
    }
}
