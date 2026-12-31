package com.frenchgate.core

/**
 * Another right answer, shown once the user has given theirs.
 * @property label when to say it this way, if that differs.
 */
data class Alternative(val text: String, val label: String?)

/** Finds French slang in a sentence, so the app can point it out. */
object Slang {
    /** Where the slang words and phrases are, in order. */
    fun ranges(text: String): List<IntRange> = slang.findAll(text).map { it.range }.toList()

    fun words(text: String): List<String> = slang.findAll(text).map { it.value.lowercase() }.toList()

    internal fun isSlang(text: String) = slang.containsMatchIn(text)

    /** Relaxed words that anyone might use, but not in a formal letter. */
    internal fun isCasual(text: String) = casual.containsMatchIn(text)

    private val slang = expression(
        "boss(?:e|es|ent|é|er)", "boulots?", "bagnoles?", "fric", "godasses?", "mecs?", "gars", "gosses?", "nanas?", "jules", "potes?", "flics?",
        "crevée?s?", "trucs?", "bouquins?", "hosto", "trouille", "costards?", "fringues", "planquée?s?", "virée?s?", "virer", "marrée?s?",
        "éclatée?s?", "s['’]éclater?", "l['’]éclate", "à la bourre", "boule à z", "ras[- ]le[- ]bol", "le pied", "grouille[sz]?(?:-(?:toi|vous))?",
        "fiche[sz]? le camp",
        // "Un type" is a guy, but "un type de pain" is a kind of bread.
        "types?(?! d(?:e|es|u)$END| d['’])",
        // Pinching a bag is slang. What a bee does is not.
        "piqué(?= (?:tout |toute )?(?:mon|ma|mes|ton|ta|tes|son|sa|ses|notre|nos|votre|vos|leurs?|la|le|les|un|une)$END)", "piqué(?= l['’])",
    )

    private val casual = expression(
        "dico", "marre", "ordi", "appart", "expo", "pub", "sympas?", "super", "chouettes?", "marrante?s?", "rigol(?:er|o|os|ote)", "bluffante?s?", "barbante?s?", "gamine?s?",
    )

    private fun expression(vararg patterns: String) = Regex("$START(?:${patterns.joinToString("|")})$END", RegexOption.IGNORE_CASE)
}

internal val Exercise.isTranslatedSentence get() = isSentence && id.startsWith("sentence/")

/** The slang in the French sentence on screen: the question itself, or the right answer to it. */
fun Exercise.slang(answer: String): List<String> =
    if (isTranslatedSentence) Slang.words(if (answerLanguage == Language.FRENCH) answer else prompt) else emptyList()

/** Every accepted wording, with the ones from the sentence lists first. */
internal val Exercise.variants: List<Variant>
    get() {
        if (!isTranslatedSentence) return accepted.map { Variant(it, Variant.Style.STANDARD) }
        if (answerLanguage != Language.FRENCH) return EnglishVariants.all(accepted, prompt)
        val person = detail?.let { hint -> listOf("tu", "vous").firstOrNull { "“$it”" in hint } }
        return SentenceVariants.french(accepted, prompt, person)
    }

/**
 * A few other ways to say it that are worth seeing next to `matched`, the best first.
 * @param isRight a missed word already shows all its translations, so only its other genders are left to tell.
 */
fun Exercise.alternatives(matched: String, isRight: Boolean = true, limit: Int = 4): List<Alternative> {
    if (isTranslatedSentence && answerLanguage == Language.FRENCH) {
        val other = SentenceVariants.otherGender(matched, variants.filter { it.style <= Variant.Style.CASUAL }.map { it.text })
        return otherWordings(matched, if (other == null) limit else limit - 1) + listOfNotNull(other)
    }
    if (isTranslatedSentence) return others(matched, variants.map { it.text }, limit)
    if (id.startsWith("word/")) {
        val genders = if (answerLanguage == Language.FRENCH) WordGender.others(matched, accepted) else emptyList()
        return if (isRight) genders + others(matched, accepted - WordGender.withOthers(listOf(matched)).toSet(), limit) else genders
    }
    if (!isRight || choices.isNotEmpty()) return emptyList()
    if (id.startsWith("verb/")) return VerbCatalog.otherForms(matched, this)
    // When every accepted answer is shown to someone who missed it, they are all worth seeing.
    return if (answer == accepted.joinToString(" / ")) others(matched, accepted, limit) else emptyList()
}

private fun Exercise.others(matched: String, texts: List<String>, limit: Int): List<Alternative> {
    val shown = mutableSetOf(alike(matched, answerLanguage))
    return texts.filter { shown.add(alike(it, answerLanguage)) }.take(limit).map { Alternative(it, null) }
}

private fun Exercise.otherWordings(matched: String, limit: Int): List<Alternative> {
    val shown = mutableSetOf(alike(matched, answerLanguage))
    val person = personIn(matched)
    val curated = accepted.toSet()
    val words = Phrase.words(matched, Language.FRENCH)
    val usable = variants.filter { it.style <= Variant.Style.CASUAL }
    val (same, different) = usable.partition { person == null || personIn(it.text).let { other -> other == person || other == null } }
    // Different words teach the most, so they come before a different word order. Slang comes after plain words.
    val synonyms = same.filter { it.text in curated }.sortedBy { Slang.isSlang(it.text) }
    fun byCloseness(list: List<Variant>) = list.map { it to AnswerDiff.distance(words, Phrase.words(it.text, Language.FRENCH)) }
        .sortedWith(compareBy({ it.first.style }, { it.second })).map { it.first }
    val forms = byCloseness(same.filter { it.text !in curated })
    val others = byCloseness(different)

    val result = mutableListOf<Variant>()
    val slangShown = mutableSetOf<String>()
    fun take(count: Int, list: List<Variant>) {
        var left = count
        for (variant in list) {
            if (left <= 0 || result.size >= limit) return
            // Each slang word is shown once.
            val slang = Slang.words(variant.text)
            if (slang.any { it in slangShown } || !shown.add(alike(variant.text, Language.FRENCH))) continue
            slangShown += slang
            result += variant
            left--
        }
    }
    take(limit - 2, synonyms)
    take(if (others.isEmpty()) 2 else 1, forms)
    take(1, others)
    take(limit, synonyms + forms)
    return result.map { variant ->
        val other = personIn(variant.text)
        Alternative(variant.text, when {
            Slang.isSlang(variant.text) -> "slang"
            variant.style == Variant.Style.CASUAL || Slang.isCasual(variant.text) && !Slang.isCasual(matched) -> "casual"
            person == null || other == null || other == person -> null
            other == "vous" -> "polite, or to several people"
            else -> "to someone you know well"
        })
    }
}

private val saysTu = setOf("tu", "te", "t'", "toi", "ton", "ta", "tes")

/** Whom a sentence speaks to: "tu", "vous", or `null` if it does not say. */
internal fun personIn(text: String): String? {
    val words = Phrase.words(text, Language.FRENCH)
    if (words.any { it in saysTu } || "t'" in text || "T'" in text) return "tu"
    val saysVous = words.any { it == "vous" || it == "votre" || it == "vos" || it.endsWith("ez") && it != "chez" && it != "assez" && it != "nez" }
    return if (saysVous) "vous" else null
}

/** The same for wordings too alike to list both: "fatigué" and "fatiguée", "ça" and "cela", "he has" and "he's". */
private val has = Regex("\\b(it|he|she|that|there|what|where|who) has\\b")
private fun alike(text: String, language: Language): String = Phrase.words(text, language).joinToString(" ") { word ->
    if (language != Language.FRENCH) return@joinToString word
    if (word == "ça" || word == "cela" || word == "ceci") return@joinToString "ca"
    var plain = fold(word)
    while (plain.length > 3 && plain.last() in "esx") plain = plain.dropLast(1)
    plain
}.let { if (language == Language.ENGLISH) it.replace(has, "$1 is") else it } // "He's left" is read as "he is left".

/** Words that exist, so that using the wrong one is not mistaken for a typo. */
internal object KnownWords {
    val french: Set<String> by lazy { collect(Language.FRENCH) + FormIndex.allForms }
    val english: Set<String> by lazy { collect(Language.ENGLISH) }

    private fun collect(language: Language): Set<String> = buildSet {
        for (entry in SentenceContent.entries + Catalog.words) for (text in entry.answers(language)) addAll(text.lowercase().pieces { !it.isLetter() })
    }
}

private val inBrackets = Regex("\\([^)]*\\)")
private val afterApostrophe = Regex("' +")
private val spaces = Regex(" +")
private val beforeStop = Regex(" ([.,])")

/** The French to read aloud before an answer is given. `null` when hearing it would give the answer away. */
val Exercise.questionToSay: String? get() = if (answerLanguage == Language.ENGLISH) Word.split(prompt).firstOrNull() else null

/**
 * The French to read aloud afterwards, as a whole phrase: "le chien" rather than "le".
 * @param verdict a right answer is read back as given, when there were several to choose from.
 */
fun Exercise.answerToSay(verdict: Verdict? = null): String {
    questionToSay?.let { return it }
    if ("___" !in prompt || "→" in prompt) {
        // Verb forms are read with their pronoun, even if it was left out.
        if (!id.startsWith("word/") && !id.startsWith("sentence/")) return accepted[0]
        return when {
            verdict is Verdict.Correct -> verdict.spelling
            verdict is Verdict.Wrong && (verdict.mistake != Verdict.Mistake.DIFFERENT || isSentence) -> verdict.answer
            else -> accepted[0]
        }
    }
    // Some gaps are rightly left empty, which the answer "rien" stands for.
    val filler = if (choices.isNotEmpty() && accepted[0] == "rien") "" else accepted[0]
    return prompt.replace(inBrackets, "").replace("___", filler).replace(afterApostrophe, "'").replace(spaces, " ").replace(beforeStop, "$1").trim()
}
