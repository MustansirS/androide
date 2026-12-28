package com.frenchgate.core

/** A text with some of its words picked out. In [source], those stand between stars. */
class MarkedText internal constructor(source: String) {
    data class Piece(val text: String, val isMarked: Boolean)

    val pieces = source.split('*').mapIndexed { index, text -> Piece(text, index % 2 == 1) }.filter { it.text.isNotEmpty() }
    val text get() = pieces.joinToString("") { it.text }
}

/**
 * One reason why "de" or "à" stands alone or joins an article.
 * @property contrast nearly the same, but another rule is at work.
 */
class ArticleRule internal constructor(val topic: String, val title: String, val text: MarkedText) {
    class Example(val french: MarkedText, val english: String)

    lateinit var example: Example
        internal set
    lateinit var contrast: Example
        internal set

    companion object {
        /** The rule that decides this question, or `null` for questions about something else. */
        fun of(exercise: Exercise): ArticleRule? = ArticleRules.byQuestion[exercise.id]
    }
}

/** "De" or "du", "à" or "au"? */
object ArticleRules {
    /** @property summary the idea in short. */
    class Topic(val name: String, val summary: MarkedText) {
        internal val all = mutableListOf<ArticleRule>()
        val rules: List<ArticleRule> get() = all
    }

    private val topicList = mutableListOf<Topic>()
    private val entryList = mutableListOf<Entry>()
    val topics: List<Topic> get() = topicList
    internal val entries: List<Entry> get() = entryList
    internal val byQuestion = mutableMapOf<String, ArticleRule>()

    init {
        // See the top of the file for what its lines mean.
        var instruction = ""
        for (line in Content.text("article_rules.tsv").lines()) {
            if (line.isEmpty() || line.startsWith("#")) continue
            val fields = line.drop(2).split('|')
            when (line[0]) {
                '@' -> {
                    topicList += Topic(fields[0], MarkedText(fields[2]))
                    instruction = fields[1]
                }
                '=' -> topicList.last().let { it.all += ArticleRule(it.name, fields[0], MarkedText(fields[1])) }
                '+' -> topicList.last().all.last().example = ArticleRule.Example(MarkedText(fields[0]), fields[1])
                '-' -> topicList.last().all.last().contrast = ArticleRule.Example(MarkedText(fields[0]), fields[1])
                else -> {
                    val topic = topicList.last()
                    val id = "grammar/${topic.name}/${fields[1]}"
                    byQuestion[id] = topic.all.last()
                    entryList += Entry(id, Section.GRAMMAR, topic.name, ContentParser.level(fields[0]), Entry.Content.Drill(Exercise(
                        id = id, instruction = instruction, prompt = fields[1], detail = fields[2], answer = fields[3], accepted = Word.split(fields[3]),
                        answerLanguage = Language.FRENCH, precision = Exercise.Precision.ACCENTS,
                    )))
                }
            }
        }
    }

    /** The answers to tap. Before a vowel there are others, so that they give nothing away. */
    internal fun choices(exercise: Exercise): List<String> {
        val isDe = when (exercise.instruction.substringBefore(',')) { "Just de" -> true; "Just à" -> false; else -> return emptyList() }
        val next = exercise.prompt.substringAfter("___ ").firstOrNull() ?: return emptyList()
        val isVowel = fold(next.toString()).lowercase() in listOf("a", "e", "i", "o", "u", "h")
        return if (isDe) if (isVowel) listOf("d'", "de l'", "des") else listOf("de", "du", "de la", "des")
        else if (isVowel) listOf("à", "à l'", "aux") else listOf("à", "au", "à la", "aux")
    }
}

/** Whether the question is about "à", "de" or nothing after a verb. */
internal val Exercise.asksForVerbLink get() = "___" in prompt && instruction.startsWith("À, de")

/** The answers to tap instead of typing one. Usually there are none. */
val Exercise.choices get() = if (asksForVerbLink) listOf("à", "de", "rien") else ArticleRules.choices(this)

/**
 * The whole sentence, with the word that went into the gap in the middle. Only for questions with choices.
 * @param answer which one, if there are several right ones.
 */
fun Exercise.completed(answer: String? = null): Triple<String, String, String> {
    val (before, after) = prompt.replace(Regex(" *\\([^)]*\\)"), "").split("___")
    val link = answer?.takeIf { it in accepted } ?: accepted[0]
    if (link == "rien") return Triple(before, "", after.trimStart())
    return Triple(before, link, if (link.endsWith("'")) after.trimStart() else after)
}
