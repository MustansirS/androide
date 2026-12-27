package com.frenchgate.core

/**
 * What follows a verb: "à", "de" or nothing, and what that does to its meaning.
 */
class VerbLinks internal constructor(val infinitive: String, val uses: List<Use>, val tip: String?) {
    /** @property isLink "à", "de" and the like, as opposed to the words around it. */
    data class Piece(val text: String, val isLink: Boolean)

    /**
     * One way to go on after the verb.
     * @property pieces such as "penser ", "à", " quelqu'un".
     */
    data class Use(val pieces: List<Piece>, val meaning: String) {
        val text get() = pieces.joinToString("") { it.text }
        internal val links get() = pieces.filter { it.isLink }.map { if (it.text == "d'") "de" else it.text }
    }

    /** The linking words, each once. A dash stands for nothing, for a verb that can also do without. */
    internal val links: List<String> = uses.flatMap { it.links }.distinct().let { words ->
        if (words.isNotEmpty() && uses.any { it.links.isEmpty() }) listOf("–") + words else words
    }

    /** To put after the verb, as in "(à / de)". `null` when nothing ever goes in between. */
    val inBrackets get() = if (links.isEmpty()) null else "(${links.joinToString(" / ")})"

    /** Whether what follows changes the meaning, or the verb takes two linking words at once. */
    val needsExplaining get() = uses.size > 1 || links.size > 1

    private class Question(val verb: Verb, val entry: Entry)

    companion object {
        const val INSTRUCTION = "À, de or nothing?"
        /** Shared with the same exercises among the prepositions. */
        internal const val SKILL = "Prepositions: Verbs with à or de"

        /** For a verb as the app shows it. "Assister à" is found under "assister". */
        fun of(french: String): VerbLinks? =
            byInfinitive[french] ?: listOf(" à", " de").firstOrNull(french::endsWith)?.let { byInfinitive[french.removeSuffix(it)] }

        /**
         * The verb that an exercise is about. In a sentence, only one that needs explaining and is followed by one of its linking words.
         * @param answer the right answer nearest to the user's.
         */
        fun of(exercise: Exercise, answer: String): VerbLinks? {
            if (exercise.isTranslatedSentence) return inSentence(if (exercise.answerLanguage == Language.FRENCH) answer else exercise.prompt)
            val parts = exercise.id.split('/')
            if (parts[0] == "verb" || parts[0] == "word") return of(parts[1])
            return if (exercise.choices.isEmpty()) null else inSentence(exercise.answerToSay())
        }

        internal fun inSentence(french: String): VerbLinks? {
            val words = Spoken.words(french)
            for ((index, word) in words.withIndex()) {
                val verbs = byForm[word] ?: continue
                if (index > 0 && words[index - 1] in nounMarkers) continue
                val next = words.drop(index + 1).firstOrNull { it !in between } ?: continue
                verbs.firstOrNull { (contracted[next] ?: next) in it.links }?.let { return it }
            }
            return null
        }

        private val contracted = mapOf("au" to "à", "aux" to "à", "du" to "de", "d" to "de")
        /** After one of these, "demande" and "manque" are nouns. */
        private val nounMarkers = setOf("le", "la", "l", "les", "un", "une", "des", "du", "au", "aux", "ce", "cette", "ces",
            "mon", "ma", "mes", "ton", "ta", "tes", "son", "sa", "ses", "notre", "nos", "votre", "vos", "leur", "leurs")
        private val between = setOf("pas", "plus", "jamais", "souvent", "toujours", "encore", "déjà", "beaucoup", "bien", "trop", "tout", "vraiment",
            "moi", "toi", "lui", "nous", "vous", "leur")

        private val byForm: Map<String, List<VerbLinks>> by lazy {
            val result = mutableMapOf<String, MutableList<VerbLinks>>()
            for (verb in all) if (verb.needsExplaining && verb.infinitive.none { it in " '" }) {
                val conjugated = Verb(verb.infinitive, emptyList(), Level.A1, false)
                for (form in conjugated.allForms + listOf("e", "s", "es").map { conjugated.pastParticiple + it }) result.getOrPut(form) { mutableListOf() } += verb
            }
            result
        }

        internal val all get() = parsed.first
        private val byInfinitive by lazy { all.associateBy { it.infinitive } }

        internal fun entries(kinds: Set<Verb.Kind>, level: Level): List<Entry> =
            parsed.second.filter { it.entry.level!! <= level && it.verb.belongs(kinds) }.map { it.entry }

        /** "Avoir besoin" goes with "avoir". Verbs that the app doesn't conjugate are sorted by their ending. */
        private fun plainVerb(infinitive: String): Verb {
            val words = infinitive.split(' ')
            return Verb(if (words[0] == "se") "${words[0]} ${words[1]}" else words[0], emptyList(), Level.A1, false)
        }

        /** See the top of the file for what its lines mean. */
        private val parsed: Pair<List<VerbLinks>, List<Question>> by lazy {
            val verbs = mutableListOf<VerbLinks>()
            val questions = mutableListOf<Question>()
            for (line in Content.text("verb_links.tsv").lines()) when {
                line.isEmpty() || line.startsWith("#") -> {}
                line.startsWith("! ") -> verbs.removeAt(verbs.size - 1).let { verbs += VerbLinks(it.infinitive, it.uses, line.drop(2)) }
                line.startsWith("> ") -> {
                    val (level, prompt, english, answer) = line.drop(2).split('|')
                    val infinitive = verbs.last().infinitive
                    val id = "verb/$infinitive/link/$prompt"
                    questions += Question(plainVerb(infinitive), Entry(id, Section.VERBS, INSTRUCTION, ContentParser.level(level), Entry.Content.Drill(Exercise(
                        id = id, instruction = INSTRUCTION, prompt = prompt, detail = english, answer = answer, accepted = listOf(answer),
                        answerLanguage = Language.FRENCH, precision = Exercise.Precision.FORM,
                    )), skills = listOf(SKILL)))
                }
                else -> {
                    val fields = line.split('|')
                    verbs += VerbLinks(fields[0], fields.drop(1).map { field ->
                        val (pattern, meaning) = field.split('=')
                        Use(pattern.split('*').mapIndexed { index, text -> Piece(text, index % 2 == 1) }.filter { it.text.isNotEmpty() }, meaning)
                    }, null)
                }
            }
            verbs to questions
        }
    }
}

/** The answers to tap instead of typing one. Usually there are none. */
val Exercise.choices get() = if ("___" in prompt && instruction.startsWith("À, de")) listOf("à", "de", "rien") else emptyList()

/** The whole sentence, with the word that went into the gap in the middle. Only for questions with choices. */
val Exercise.completed: Triple<String, String, String>
    get() {
        val (before, after) = prompt.replace(Regex(" *\\([^)]*\\)"), "").split("___")
        return if (accepted[0] == "rien") Triple(before, "", after.trim()) else Triple(before, accepted[0], after)
    }
