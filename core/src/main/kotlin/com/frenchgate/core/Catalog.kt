package com.frenchgate.core

internal object VocabularyContent {
    /** `# topic @ level`, then one word per line. Bracketed notes are hints, not part of the answer. */
    val entries: List<Entry> by lazy {
        val result = mutableListOf<Entry>()
        var topic = ""
        var level = Level.A2
        val lines = StringBuilder()
        fun close() {
            PasteParser.parse(lines.toString()).mapNotNull { it.word }.mapTo(result) {
                Entry("word/${it.french[0]}", Section.VOCABULARY, topic, level, Entry.Content.Translation(it.french, it.english, false))
            }
            lines.clear()
        }
        for (line in Content.text("vocabulary.txt").pieces('\n')) {
            if (!line.startsWith("# ")) { lines.appendLine(line); continue }
            close()
            val parts = line.drop(2).split('@').map { it.trim() }
            topic = parts[0]
            level = ContentParser.level(parts[1])
        }
        close()
        result
    }
}

internal object NounContent {
    const val GENDER_TOPIC = "Gender"
    private const val PLURAL_TOPIC = "Plurals"
    private const val MEANING_TOPIC = "Meanings"

    /** level | noun | gender | English | plural, if it breaks the usual rules */
    val entries: List<Entry> by lazy {
        ContentParser.lines(Content.text("nouns.txt")).flatMap { line ->
            val fields = line.fields
            val level = ContentParser.level(fields[0])
            val noun = fields[1]
            val isFeminine = fields[2] == "f"
            val english = Word.split(fields[3])
            val plural = fields.getOrNull(4) ?: plural(noun)
            val gloss = english.joinToString(" / ")
            val silentStart = fold(noun.take(1)) in "aeiouhyœ"
            val article = if (isFeminine) "la" else "le"
            val definite = if (silentStart) "l'$noun" else "$article $noun"
            val indefinite = if (isFeminine) "une" else "un"

            fun drill(topic: String, instruction: String, prompt: String, answer: String, accepted: List<String>, note: String?): Entry {
                val id = "nouns/$topic/$noun"
                return Entry(id, Section.NOUNS, topic, level, Entry.Content.Drill(Exercise(
                    id = id, instruction = instruction, prompt = prompt, detail = gloss, answer = answer, accepted = accepted,
                    answerLanguage = Language.FRENCH, note = note, precision = Exercise.Precision.FORM)))
            }
            listOf(
                // L' hides the gender, so those nouns ask for un or une instead.
                if (silentStart) drill(GENDER_TOPIC, "Un or une?", "___ $noun", indefinite, listOf(indefinite, "$indefinite $noun"), "$indefinite $noun, $definite")
                else drill(GENDER_TOPIC, "Le or la?", "___ $noun", article, listOf(article, definite, indefinite, "$indefinite $noun"), "$definite, $indefinite $noun"),
                drill(PLURAL_TOPIC, "Make it plural", "$indefinite $noun", "des $plural", listOf("des $plural", plural, "les $plural"), null),
                // Shares its id with the same word in Vocabulary, so progress counts in both.
                Entry("word/$definite", Section.NOUNS, MEANING_TOPIC, level, Entry.Content.Translation(listOf(definite), english, false)),
            )
        }
    }

    fun plural(noun: String): String = when {
        noun.last() in "sxz" -> noun
        noun.endsWith("al") -> noun.dropLast(1) + "ux"
        noun.endsWith("au") || noun.endsWith("eu") -> noun + "x"
        else -> noun + "s"
    }
}

/** Whether a French word means what it looks like in English. */
enum class CognateKind { COGNATE, FALSE_FRIEND }

internal object CognateContent {
    const val COGNATE_TOPIC = "Cognates"
    const val FALSE_FRIEND_TOPIC = "Faux amis"
    val entries by lazy { ContentParser.translations(Content.text("cognates.txt"), Section.COGNATES) }
}

internal object SentenceContent {
    /** Everything in Sentences: written for the app, then the Tatoeba ones. */
    val entries by lazy { ContentParser.translations(Content.text("written_sentences.txt"), Section.SENTENCES, areSentences = true) + TatoebaContent.entries }
}

/** About two thousand sentences from tatoeba.org (CC BY 2.0 FR), chosen by a script in the iPhone project. */
object TatoebaContent {
    /** The licence asks for this to be shown in the app. */
    const val CREDIT = "Most sentences come from Tatoeba, written and translated by its volunteers, under the CC BY 2.0 FR licence. Some were given extra accepted answers."
    const val WEBSITE = "https://tatoeba.org"
    const val LICENCE = "https://creativecommons.org/licenses/by/2.0/fr/"

    /** Each line: Tatoeba number, level, topic, French, English, skills, and "tu" or "vous" when only that one is accepted. */
    internal val entries: List<Entry> by lazy {
        val corrections = corrections()
        Content.text("sentences.tsv").pieces('\n').map { line ->
            val fields = line.split('\t')
            val skills = ContentParser.skills(fields[5])
            val person = fields[6].ifEmpty { null }
            var french = Word.split(fields[3])
            var english = Word.split(fields[4])
            corrections[fields[0]]?.let {
                french = it.french(french, person)
                english = english + it.english.filter { text -> text !in english }
            }
            Entry("sentence/t${fields[0]}", Section.SENTENCES, fields[2], ContentParser.level(fields[1]),
                Entry.Content.Translation(french, english, true), skills = skills, strand = skills.firstOrNull() ?: fields[2],
                hint = person?.let { "Use “$it”" })
        }
    }

    /** Answers written for this app, and mistakes taken out of the originals. */
    private class Correction {
        val first = mutableListOf<String>()
        val french = mutableListOf<String>()
        val english = mutableListOf<String>()
        val removed = mutableSetOf<String>()

        fun french(list: List<String>, person: String?): List<String> {
            fun fits(text: String) = person == null || personIn(text).let { it == null || it == person }
            return (first.filter(::fits) + list + french.filter(::fits)).filter { it !in removed }.distinct()
        }
    }

    /** Each line: `Tatoeba number|more French|more English|French to take out`. "^" puts an answer first. */
    private fun corrections(): Map<String, Correction> {
        val result = mutableMapOf<String, Correction>()
        for (line in Content.text("more_answers.tsv").pieces('\n')) {
            if (line.startsWith("#")) continue
            val fields = line.split('|')
            fun field(index: Int) = fields.getOrNull(index)?.let { Word.split(it).flatMap(ContentParser::expand) } ?: emptyList()
            val correction = result.getOrPut(fields[0]) { Correction() }
            val (first, rest) = field(1).partition { it.startsWith("^") }
            correction.first += first.map { it.drop(1) }
            correction.french += rest
            correction.english += field(2)
            correction.removed += field(3)
        }
        return result
    }
}

/** Everything the app can ask, before progress is taken into account. */
object Catalog {
    /** The highest level with content of its own in every section. */
    val levels = listOf(Level.A1, Level.A2, Level.B1, Level.B2, Level.C1)

    /**
     * What a session can draw on.
     * @param ownWords words from the user's own lists; they belong to Vocabulary.
     * @param looksAhead also what the next level adds, for the rare harder question. Verbs keep the tenses of `level`.
     */
    fun entries(type: SessionType, level: Level, ownWords: List<Entry> = emptyList(), looksAhead: Boolean = false): List<Entry> {
        val limit = if (looksAhead) levels.firstOrNull { it > level } ?: level else level
        if (type.section == Section.MIXED) {
            return Section.withContent.filter { it in type.mixedSections }.flatMap { entries(it, type.verbs, level, limit, ownWords) }
        }
        val all = entries(type.section, type.verbs, level, limit, ownWords)
        // Verbs have their own, finer controls.
        val topics = type.topics
        return if (type.section == Section.VERBS || topics == null) all else all.filter { it.topic in topics }
    }

    /** Topics with something to offer at this level, in a sensible order. */
    fun topics(section: Section, level: Level): List<String> = upTo(level, builtIn(section)).map { it.topic }.distinct()

    private fun entries(section: Section, verbs: VerbOptions, level: Level, limit: Level, ownWords: List<Entry>): List<Entry> =
        if (section == Section.VERBS) VerbCatalog.entries(verbs, level, limit)
        else upTo(limit, builtIn(section)) + (if (section == Section.VOCABULARY) ownWords else emptyList())

    private fun upTo(level: Level, entries: List<Entry>) = entries.filter { (it.level ?: Level.A1) <= level }

    private val prepositions by lazy { ContentParser.drills(Content.text("prepositions.txt"), Section.PREPOSITIONS) }
    private val adverbs by lazy {
        ContentParser.translations(Content.text("adverbs.txt"), Section.ADVERBS) + ContentParser.drills(Content.text("adverb_drills.txt"), Section.ADVERBS)
    }
    private val grammar by lazy { ContentParser.drills(Content.text("grammar.txt"), Section.GRAMMAR) + ArticleRules.entries }

    internal fun builtIn(section: Section): List<Entry> = when (section) {
        Section.VOCABULARY -> VocabularyContent.entries
        Section.NOUNS -> NounContent.entries
        Section.PREPOSITIONS -> prepositions
        Section.ADVERBS -> adverbs
        Section.COGNATES -> CognateContent.entries
        Section.GRAMMAR -> grammar
        Section.SENTENCES -> SentenceContent.entries
        Section.VERBS, Section.MIXED -> emptyList()
    }

    /** A word taught in two sections belongs to the first. */
    private val byID: Map<String, Entry> by lazy { firstByID(Section.withContent.flatMap(::builtIn)) }

    private fun firstByID(entries: List<Entry>): Map<String, Entry> = buildMap { for (entry in entries) if (entry.id !in this) put(entry.id, entry) }

    /** The skills behind any built-in exercise, whatever the current level or options. */
    internal fun skills(exerciseID: String): List<String> =
        if (exerciseID.startsWith("verb/")) VerbCatalog.skills(exerciseID) else byID[exerciseID]?.skills ?: emptyList()

    /** Where a built-in exercise comes from. */
    fun section(exerciseID: String): Section? = if (exerciseID.startsWith("verb/")) Section.VERBS else byID[exerciseID]?.section

    /** How hard a built-in exercise is. See `EntrySelector.difficulty`. */
    internal fun level(exerciseID: String): Level? = when {
        "/link/" in exerciseID -> VerbLinks.level(exerciseID)
        exerciseID.startsWith("verb/") -> VerbCatalog.verb(exerciseID)?.level
        else -> byID[exerciseID]?.let { it.level ?: Level.A1 }
    }

    private val cognateKinds by lazy {
        firstByID(CognateContent.entries).mapValues { if (it.value.topic == CognateContent.FALSE_FRIEND_TOPIC) CognateKind.FALSE_FRIEND else CognateKind.COGNATE }
    }

    /** Only for words taught in Cognates and faux amis, even if another section has them too. */
    fun cognateKind(exerciseID: String): CognateKind? = cognateKinds[exerciseID]

    /** The words that the widget shows, each once. */
    val wordsToKnow: List<Entry> by lazy { (VocabularyContent.entries + NounContent.entries).filter { it.isTranslation }.distinctBy { it.id } }

    /** What the word sort shows: the same words, and verbs by their infinitive. */
    val wordsToSort: List<Entry> by lazy {
        val taught = wordsToKnow.flatMap { it.answers(Language.FRENCH) }.toSet()
        wordsToKnow + VerbCatalog.verbs.filter { it.infinitive !in taught }.map(VerbCatalog::infinitive)
    }

    fun wordToKnow(id: String): Entry? = sortable[id]
    private val sortable by lazy { firstByID(wordsToSort) }

    /** Every word on its own, so that a forgiven typo never spells a different one. */
    val words: List<Entry> by lazy {
        listOf(Section.VOCABULARY, Section.NOUNS, Section.COGNATES, Section.ADVERBS).flatMap(::builtIn).filter { it.isTranslation } +
            VerbCatalog.verbs.map(VerbCatalog::infinitive)
    }

    /** Reads everything ahead of time, so the first exercise does not have to wait for it. */
    fun warmUp() {
        byID.size
        sortable.size
        words.size
        KnownWords.french.size
        KnownWords.english.size
    }
}
