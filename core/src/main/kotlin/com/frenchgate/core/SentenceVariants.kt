package com.frenchgate.core

/** Another correct way to give an answer, worked out from the ones written in the sentence lists. */
data class Variant(val text: String, val style: Style) {
    enum class Style {
        STANDARD,
        /** Correct in everyday French: "Tu habites où ?" */
        CASUAL,
        /** Heard all the time but not written, such as "J'aime pas". Only the relaxed setting accepts it. */
        SPOKEN,
    }
}

/**
 * Turns each accepted answer into the other forms that say the same thing.
 * Every rule either produces correct French or nothing at all: when unsure, it gives up.
 */
internal object SentenceVariants {
    private const val LIMIT = 400
    private val clitics = setOf("ne", "n'", "me", "m'", "te", "t'", "se", "s'", "le", "la", "l'", "les", "lui", "leur", "y", "en", "nous", "vous")
    private val rows = mapOf("je" to 0, "j'" to 0, "tu" to 1, "il" to 2, "elle" to 2, "on" to 2, "nous" to 3, "vous" to 4, "ils" to 5, "elles" to 5)
    private val saysWillPattern = Regex("${WORD_START}(will|won't|going to)$WORD_END|'ll$WORD_END")

    /**
     * @param english the sentence in English, which tells "on" for "we" from "on" for "people".
     * @param person "tu" or "vous" when the question asks for that one.
     */
    fun french(answers: List<String>, english: String, person: String?): List<Variant> {
        val found = mutableMapOf<String, Variant.Style>()
        val order = mutableListOf<String>()
        fun add(text: String, style: Variant.Style) {
            if (text in found) return
            found[text] = style
            order += text
        }
        for (answer in answers) add(answer, Variant.Style.STANDARD)

        // "I", "we" and "you" cannot be told from the English word for the speaker's sex.
        val saysWe = english.lowercase().pieces { !it.isLetter() }.any { it == "we" || it == "us" || it == "our" || it == "let" }
        val saysWill = saysWillPattern.containsMatchIn(english)
        var next = 0
        while (next < order.size && order.size < LIMIT) {
            val text = order[next++]
            val style = found.getValue(text)
            val tokens = SentenceTokens.of(text)
            for (form in questionForms(tokens) + whereForms(tokens)) add(form.text, maxOf(style, form.style))
            val moved = mutableListOf(weToOn(tokens), swapThat(tokens))
            if (saysWe) moved += onToWe(tokens)
            if (person == null) { moved += tuToVous(tokens); moved += vousToTu(tokens) }
            moved += otherAgreements(tokens, saysWe) + timeMoves(tokens) + swapTag(tokens)
            if (saysWill) { moved += goingToWill(tokens); moved += willToGoing(tokens) }
            for (other in moved) if (other != null) add(other.text, style)
        }
        for (text in order.toList()) for (form in withoutNe(SentenceTokens.of(text))) add(form.text, Variant.Style.SPOKEN)
        return order.map { Variant(it, found.getValue(it)) }
    }

    // Questions

    /**
     * A question taken apart: "Où ne vas-tu pas ?" is où + tu + ne + vas + pas.
     * `verb` is `null` when the subject is a noun and it is not clear where the verb starts.
     */
    private class Question(val asking: List<String>, val subject: List<String>, val clitics: List<String>, val verb: String?, val rest: List<String>)

    private val shortAsking = setOf("où", "quand", "comment", "pourquoi", "combien")
    private val longAsking = setOf("quel", "quelle", "quels", "quelles", "combien", "à", "avec", "pour", "depuis", "de", "d'", "dans", "chez", "sur")
    private val tags = listOf(listOf("n'", "est", "-ce", "pas"), listOf("hein"), listOf("pas", "vrai"))
    private val que = setOf("que", "qu'")
    private val ne = setOf("ne", "n'")

    private fun question(tokens: SentenceTokens): Question? {
        if (tokens.words.lastOrNull() != "?") return null
        val words = tokens.words.dropLast(1)
        if ("," in words || "?" in words || words.size <= 1 || (words[0] == "comment" && "fait" in words && "se" in words)) return null

        val est = words.indices.firstOrNull { words[it] == "est" && words.getOrNull(it + 1) == "-ce" && words.getOrNull(it + 2) in que }
        if (est != null) {
            val asking = words.take(est)
            if (!(asking.isEmpty() || asking == listOf("qu'") || asking[0] in shortAsking || asking[0] in longAsking)) return null
            val says = words.drop(est + 3)
            if (says.isEmpty()) return null
            // A noun subject can still move as a whole.
            return statement(says, asking) ?: if (says.any { it.startsWith("-") }) null else Question(asking, says, emptyList(), null, emptyList())
        }

        val inversions = words.indices.filter { words[it].startsWith("-") && words[it].length > 2 }
        if (inversions.size == 1 && inversions[0] > 0) {
            val index = inversions[0]
            val subject = words[index].drop(1)
            val verb = words[index - 1]
            var start = index - 1
            while (start > 0 && words[start - 1] in clitics) start--
            val before = words.take(start)
            val pronouns = words.subList(start, index - 1)
            val rest = words.drop(index + 1)
            fun made(asking: List<String>, subject: List<String>) = Question(asking, subject, pronouns, verb, rest)
            if (subject == "ce") return if (before.isEmpty() && verb == "est") made(emptyList(), listOf("ce")) else null
            if (subject == "je" && verb == "puis") return Question(before, listOf("je"), pronouns, "peux", rest)
            val row = rows[subject] ?: return null
            if (verb in FormIndex.readings && !FormIndex.has(verb, row)) return null
            val isThird = row == 2 || row == 5
            if (before.isEmpty() || before.size == 1 && (before[0] in que || before[0] in shortAsking)) return made(before, listOf(subject))
            if (!isThird) return if (before[0] in longAsking) made(before, listOf(subject)) else null
            if (before[0] in setOf("où", "quand", "comment", "pourquoi")) return made(before.take(1), before.drop(1))
            // "À quelle heure le train part-il ?": no telling where the noun starts.
            if (before[0] in longAsking || before[0] == "qui" || before[0] == "que") return null
            if (before[0].lowercase() in setOf("et", "mais", "ou", "alors", "donc", "par")) return null
            return made(emptyList(), before)
        }
        if (inversions.isNotEmpty()) return null
        return if (words[0] in shortAsking) statement(words.drop(1), words.take(1)) else statement(words, emptyList())
    }

    /** "tu ne le veux pas": a pronoun, the small words before the verb, the verb, and the rest. */
    private fun statement(words: List<String>, asking: List<String>): Question? {
        val first = words.firstOrNull() ?: return null
        val subject = when (first) { "j'" -> "je"; "c'" -> "ce"; else -> first }
        val row = rows[subject]
        if (row == null && subject !in setOf("ce", "ça", "cela")) return null
        val pronouns = words.drop(1).takeWhile { it in clitics }
        if (words.size <= pronouns.size + 1) return null
        val verb = words[pronouns.size + 1]
        val rest = words.drop(pronouns.size + 2)
        if ("quoi" in rest || "quand" in rest || words.last() in shortAsking) return null
        if (row != null) {
            if (!FormIndex.has(verb, row)) return null
        } else if (subject == "ce" && verb != "est" && verb != "était") return null
        if (asksLater(verb, rest)) return null
        return Question(asking, listOf(subject), pronouns, verb, rest)
    }

    private val telling = setOf("savoir", "dire", "montrer", "comprendre", "expliquer", "demander", "rappeler", "souvenir", "se souvenir", "connaître", "voir", "regarder")
    private val askedLater = setOf("où", "combien", "comment", "qui", "quel", "quelle", "quels", "quelles")

    /**
     * "Tu étais où hier ?" keeps its question word after the verb, so nothing else may ask as well.
     * In "Tu sais où il est ?" the question word belongs to what is known.
     */
    private fun asksLater(verb: String, rest: List<String>): Boolean {
        fun tells(word: String) = word in telling || FormIndex.readings[word]?.any { it.verb in telling } == true
        val index = rest.indexOfFirst { it in askedLater }
        if (index < 0 || tells(verb) || rest.take(index).any(::tells)) return false
        if (rest[index] != "où" && rest[index] != "qui" || index == 0 || index >= rest.size - 1) return true
        // Otherwise it points back at a noun: "la maison où", "quelqu'un qui".
        return rest[index - 1] in FormIndex.infinitives || rest[index - 1] in FormIndex.participles
    }

    private val keptInQuestions = setOf("le", "la", "l'", "de", "d'")

    private fun questionForms(tokens: SentenceTokens): List<Variant> {
        val q = question(tokens) ?: return emptyList()
        val says = q.subject + q.clitics + listOfNotNull(q.verb) + q.rest
        val result = mutableListOf<Variant>()
        fun add(words: List<String>, style: Variant.Style = Variant.Style.STANDARD) {
            result += Variant(SentenceTokens(words + "?").refitted { _, word -> word !in keptInQuestions }.text, style)
        }
        if (q.asking.firstOrNull() in que && q.clitics.any { it in ne }) return emptyList()
        val isWhat = q.asking.size == 1 && q.asking[0] in que
        val subject = q.subject.singleOrNull() ?: ""
        val isHowAreYou = q.asking == listOf("comment") && q.verb != null && FormIndex.isForm(q.verb, "aller") && q.rest.isEmpty()

        if (!isHowAreYou) add((if (isWhat) listOf("qu'") else q.asking) + listOf("est", "-ce", "que") + says)
        if (q.asking.isEmpty()) {
            add(says)
        } else if (isWhat) {
            if (q.verb != null && q.rest.size <= 1 && q.rest.all { it in FormIndex.infinitives } && subject in rows && subject != "il") add(says + "quoi", Variant.Style.CASUAL)
        } else {
            // "Quand tu pars" sounds like the start of a longer sentence.
            if (q.asking != listOf("quand") && (q.verb == null || subject in rows)) add(q.asking + says, Variant.Style.CASUAL)
            if (q.asking != listOf("pourquoi") && q.verb != null && subject in rows && q.rest.size <= 1 && q.clitics.none { it.startsWith("n") && it != "nous" }) {
                add(says + q.asking, Variant.Style.CASUAL)
            }
        }

        // The verb first. "Je" only allows it with a few verbs.
        val verb = q.verb ?: return result
        if (subject == "ce") {
            if (q.asking.isEmpty() && verb == "est") add(q.clitics + listOf(verb, "-ce") + q.rest)
        } else if (subject == "je") {
            if (verb == "peux") add(q.asking + q.clitics + listOf("puis", "-je") + q.rest)
            if (verb in setOf("dois", "ai", "suis", "vais") && (!isWhat || q.clitics.isEmpty())) add(q.asking + q.clitics + listOf(verb, "-je") + q.rest)
        } else if (subject in rows) {
            add((if (isWhat) listOf("que") else q.asking) + q.clitics + listOf(verb, "-$subject") + q.rest)
        }
        return result
    }

    private val nounStarts = clitics - setOf("le", "la", "les", "l'", "leur")

    /** "Où est la gare ?", "Où se trouve la gare ?" and "La gare est où ?" */
    private fun whereForms(tokens: SentenceTokens): List<Variant> {
        val words = tokens.words
        if (words.size <= 3 || words[0] != "où" || words.last() != "?" || "," in words || words.any { it.startsWith("-") }) return emptyList()
        val start = if (words[1] == "se") 3 else 2
        val verb = words[start - 1]
        val isOne = verb == "est" || verb == "trouve"
        if (!(isOne || verb == "sont" || verb == "trouvent") || !(words[1] == "se" || words[1] == "est" || words[1] == "sont")) return emptyList()
        val noun = words.subList(start, words.size - 1)
        val first = noun.firstOrNull() ?: return emptyList()
        if (first in nounStarts || first in setOf("passé", "passée", "passés", "passées", "tout", "toutes", "tous") ||
            noun.any { it in setOf("maintenant", "présent", "moment", "que", "qui", "dont") }) return emptyList()
        val to = if (isOne) "est" else "sont"
        return listOf(
            Variant(SentenceTokens(listOf("où", to) + noun + "?").text, Variant.Style.STANDARD),
            Variant(SentenceTokens(listOf("où", "se", if (isOne) "trouve" else "trouvent") + noun + "?").text, Variant.Style.STANDARD),
            Variant(SentenceTokens(noun + listOf(to, "où", "?")).text, Variant.Style.CASUAL),
        )
    }

    // The future

    private val going = listOf("vais", "vas", "va", "allons", "allez", "vont")
    private val afterVerb = setOf("pas", "jamais", "rien", "plus", "encore", "toujours", "bientôt", "tous", "toutes", "tout", "vraiment", "sûrement", "certainement", "probablement", "aussi", "peut-être", "juste")
    private val mayFollowQue = setOf("quand", "lorsque", "lorsqu'", "si", "s'", "dès", "fois", "aussitôt", "après")
    private val fitted = setOf("ne", "n'", "me", "m'", "te", "t'", "se", "s'", "je", "j'", "que", "qu'")

    private fun refit(words: List<String>) = SentenceTokens(words).refitted { _, word -> word.lowercase() in fitted }

    /** "Je ne vais pas te le dire" and "Je ne te le dirai pas". */
    private fun goingToWill(tokens: SentenceTokens): SentenceTokens? {
        val words = tokens.words
        val verb = words.indexOfFirst { it in going }
        if (verb <= 0 || words.drop(verb + 1).any { it in going }) return null
        var index = verb + 1
        while (index < words.size && words[index] in afterVerb) index++
        val adverbs = words.subList(verb + 1, index)
        val start = index
        while (index < words.size && words[index] in clitics) index++
        if (index >= words.size || words[index] !in FormIndex.infinitives || ("rien" in adverbs && start == index && words[index] != "faire" && words[index] != "dire")) return null
        val form = FormIndex.form(words[index], Tense.FUTURE, going.indexOf(words[verb])) ?: return null
        return refit(words.take(verb) + words.subList(start, index) + form + adverbs + words.drop(index + 1))
    }

    private fun willToGoing(tokens: SentenceTokens): SentenceTokens? {
        val words = tokens.words
        fun isFuture(word: String) = FormIndex.readings[word]?.any { it.tense == Tense.FUTURE } == true
        val verb = words.indexOfFirst(::isFuture)
        if (words.any { it in mayFollowQue } || verb <= 0 || words.drop(verb + 1).any(::isFuture) || words.getOrNull(verb + 1)?.startsWith("-") == true) return null
        val reading = FormIndex.readings.getValue(words[verb]).filter { it.tense == Tense.FUTURE }.distinct().singleOrNull() ?: return null
        if (reading.verb == "aller") return null
        var start = verb
        while (start > 1 && words[start - 1] in clitics && words[start - 1] !in ne) {
            val word = words[start - 1]
            if ((word == "nous" || word == "vous") && words[start - 2] !in clitics && reading.row == rows[word]) break
            start--
        }
        var end = verb + 1
        while (end < words.size && words[end] in afterVerb && !(words[end] in setOf("tout", "tous", "toutes") && end + 2 < words.size)) end++
        // "Il aura fini" looks at the end of something, which "il va avoir fini" does not.
        if (reading.verb == "avoir" && end < words.size && words[end] in FormIndex.participles) return null
        val pronouns = words.subList(start, verb).map { when (it) { "n'" -> "ne"; "j'" -> "je"; else -> it } }
        // "Ce sera" becomes "ça va être".
        val before = words.take(start).mapIndexed { index, word -> if (index == start - 1 && word == "ce") "ça" else word }
        return refit(before + going[reading.row] + words.subList(verb + 1, end) + pronouns + reading.verb + words.drop(end))
    }

    /** "…, n'est-ce pas ?" and "…, hein ?" */
    private fun swapTag(tokens: SentenceTokens): List<SentenceTokens> {
        val comma = tokens.words.lastIndexOf(",")
        if (tokens.words.lastOrNull() != "?" || comma < 0) return emptyList()
        val tag = tokens.words.drop(comma + 1).dropLast(1)
        if (tag !in tags) return emptyList()
        return tags.filter { it != tag }.map { SentenceTokens(tokens.words.take(comma + 1) + it + "?") }
    }

    // Persons

    /** Whether the verb after the subject at `subject` is in a clause where the subjunctive is possible. */
    private fun followsQue(words: List<String>, subject: Int): Boolean {
        if (subject <= 0 || words[subject - 1].lowercase() !in que) return false
        return subject == 1 || words[subject - 2] !in setOf("-ce", "parce", "ce")
    }

    /** Where the verb of the subject at `index` is. */
    private fun verbIndex(words: List<String>, index: Int, row: Int): Int? =
        words.indices.firstOrNull { it > index && words[it] !in clitics }?.takeIf { FormIndex.has(words[it], row) }

    private fun tuToVous(tokens: SentenceTokens): SentenceTokens? {
        val words = tokens.words.toMutableList()
        if (hasCommand(words)) return null
        var hasSubject = false
        for (index in words.indices) {
            val word = words[index].lowercase()
            when {
                word == "tu" -> {
                    val verb = verbIndex(tokens.words, index, 1) ?: return null
                    val form = FormIndex.move(words[verb], 1, 4, followsQue(words, index)) ?: return null
                    words[index] = "vous"; words[verb] = form; hasSubject = true
                }
                word == "-tu" -> {
                    if (index == 0) return null
                    val form = FormIndex.move(words[index - 1], 1, 4, false) ?: return null
                    words[index - 1] = form; words[index] = "-vous"; hasSubject = true
                }
                word == "te" || word == "t'" || word == "toi" -> words[index] = "vous"
                word == "toi-même" -> words[index] = "vous-même"
                word == "ton" || word == "ta" -> words[index] = "votre"
                word == "tes" -> words[index] = "vos"
                word.startsWith("tien") || "-toi" in word || "-t'" in word -> return null
            }
        }
        return if (hasSubject) refit(words) else null
    }

    private val commandEndings = listOf("-moi", "-toi", "-le", "-la", "-les", "-lui", "-leur", "-y", "-en", "-nous")

    /** "Appelle-moi quand tu arriveras" has a second verb to change, with no subject to find it by. */
    private fun hasCommand(words: List<String>): Boolean {
        if (words.any { word ->
                val verb = word.substringBefore('-').lowercase()
                (!word.startsWith("-") || word != "-nous") && commandEndings.any { word.endsWith(it) && word.length > it.length } ||
                    verb.endsWith("ez") && verb !in setOf("chez", "assez", "nez") && !FormIndex.has(verb, 4)
            }) return true
        return words.indices.any { index ->
            if (index != 0 && words[index - 1] != ",") return@any false
            val word = words[index].lowercase()
            val next = words.getOrNull(index + 1) ?: ""
            if (index == 0 && !SentenceTokens.isGrammarWord(word) && !next.startsWith("-")) return@any true
            word in ne && words.none { it.startsWith("-") } ||
                !next.startsWith("-") && word !in clitics && (FormIndex.has(word, 0) || FormIndex.has(word, 4))
        }
    }

    private val beforeStrong = setOf("avec", "pour", "de", "à", "chez", "sans", "sur", "contre", "après", "derrière", "devant", "vers")
    private val plural = setOf(
        "votre", "tous", "toutes", "ensemble", "vous-même", "vous-mêmes", "chacun", "êtes", "étiez", "serez", "seriez", "soyez", "vôtre", "entre", "deux", "trois",
        "être", "été", "air", "sentez", "semblez", "devenir", "même")

    /** Gives up on "votre", which needs the gender of the noun, and on être, whose adjectives may be plural. */
    private fun vousToTu(tokens: SentenceTokens): SentenceTokens? {
        val words = tokens.words.toMutableList()
        if (hasCommand(words)) return null
        if (words.any { word ->
                val one = word.dropLast(1)
                word.endsWith("s") && (one.endsWith("é") || one.endsWith("ée") || one in feminine || one in masculine || one in FormIndex.participles)
            }) return null
        if (words.any { it.lowercase() in plural || "-vous" in it && it != "-vous" }) return null
        var hasSubject = false
        val done = mutableSetOf<Int>()
        for (index in words.indices) {
            if (index in done) continue
            when (tokens.words[index].lowercase()) {
                "vous" -> {
                    val verb = verbIndex(tokens.words, index, 4)
                    if (verb != null) {
                        val form = FormIndex.move(words[verb], 4, 1, followsQue(words, index)) ?: return null
                        words[index] = "tu"; words[verb] = form; hasSubject = true
                        if (words[index + 1] == "vous") { words[index + 1] = "te"; done += index + 1 }
                    } else if (index > 0 && words[index - 1] in beforeStrong) {
                        words[index] = "toi"
                    } else if (index + 1 < words.size && (words[index + 1] in FormIndex.infinitives || words[index + 1] in FormIndex.readings)) {
                        words[index] = "te"
                    } else return null
                }
                "-vous" -> {
                    if (index == 0 || words.last() != "?") return null
                    val form = FormIndex.move(words[index - 1], 4, 1, false) ?: return null
                    words[index - 1] = form; words[index] = "-tu"; hasSubject = true
                    var start = index - 1
                    while (start > 0 && words[start - 1] in clitics) start--
                    for (clitic in start until index - 1) if (words[clitic] == "vous") { words[clitic] = "te"; done += clitic }
                }
                "vos" -> words[index] = "tes"
            }
        }
        // An imperative such as "Donnez-moi" has no subject to change.
        if (!hasSubject || words.any { FormIndex.has(it.substringBefore('-'), 4) }) return null
        return refit(words)
    }

    private val fittedForOn = setOf("que", "ne", "se", "me", "te", "lorsque", "puisque", "n'", "s'", "m'", "t'")
    private val fittedForWe = setOf("qu'", "n'", "ne", "lorsqu'", "puisqu'", "me", "m'", "te", "t'")

    private fun weToOn(tokens: SentenceTokens): SentenceTokens? {
        val words = tokens.words.toMutableList()
        val done = mutableSetOf<Int>()
        val verbs = mutableSetOf<Int>()
        for (index in words.indices) {
            if (index in done) continue
            if (words[index].lowercase() != "nous") {
                if (words[index] == "-nous" || words[index].startsWith("nous-")) return null
                continue
            }
            val verb = verbIndex(tokens.words, index, 3) ?: continue
            val form = FormIndex.move(words[verb], 3, 2, followsQue(words, index)) ?: return null
            words[index] = "on"; words[verb] = form
            verbs += verb
            if (words[index + 1] == "nous") { words[index + 1] = "se"; done += index + 1 }
        }
        // "Nous pouvons nous y rendre": the second "nous" would have to change as well.
        if (verbs.isEmpty() || words.indices.any { words[it] == "nous" && !(it > 0 && words[it - 1] in beforeStrong) }) return null
        // "Nous nous sommes assis et avons chanté" has a second verb without its own "nous".
        if (words.indices.any { it !in verbs && FormIndex.has(words[it], 3) }) return null
        return SentenceTokens(words).refitted { index, _ -> words[index] in fittedForOn }
    }

    private fun onToWe(tokens: SentenceTokens): SentenceTokens? {
        val words = tokens.words.toMutableList()
        if ("-on" in words || words.indices.any { words[it].lowercase() == "on" && words.indexOf(words[it]).let { first -> first > 0 && words[first - 1] == "l'" } }) return null
        var changed = false
        for (index in words.indices) {
            if (words[index].lowercase() != "on") continue
            val verb = verbIndex(tokens.words, index, 2) ?: return null
            val form = FormIndex.move(words[verb], 2, 3, followsQue(words, index)) ?: return null
            // "On est prêt" would need its adjective changed too.
            if (FormIndex.isForm(words[verb], "être")) return null
            words[index] = "nous"; words[verb] = form; changed = true
            for (clitic in index + 1 until verb) if (words[clitic] == "se" || words[clitic] == "s'") words[clitic] = "nous"
        }
        // "On peut se parler", "on doit obéir à ses parents" and "on nous a dit": those words would have to change as well.
        if (!changed || words.any { it in setOf("se", "s'", "son", "sa", "ses", "soi") } || "nous" in tokens.words) return null
        return SentenceTokens(words).refitted { index, _ -> words[index] in fittedForWe }
    }

    // Words

    private fun swapThat(tokens: SentenceTokens): SentenceTokens? {
        val words = tokens.words.toMutableList()
        val index = words.indexOfFirst { it.lowercase() == "ça" || it.lowercase() == "cela" }
        if (index < 0) return null
        val isShort = words[index].lowercase() == "ça"
        val next = words.getOrNull(index + 1) ?: ""
        val before = words.getOrNull(index - 1)?.lowercase()
        // "Cela est-il… ?" has no form with "ça", and "ça est" is "c'est".
        if (words.any { it.startsWith("-") && it != "-ce" && rows[it.drop(1)] == 2 }) return null
        if (before != "tout" && (next == "est" || next == "était")) return null
        // "Ça va", "ça y est", "ça alors" and "comme ça" are set phrases.
        if (isShort && (next in setOf("va", "y", "alors", "marche", "roule") || before in setOf("comme", "comment", "avec"))) return null
        words[index] = if (isShort) "cela" else "ça"
        return SentenceTokens(words)
    }

    private val alwaysPlain = setOf("rappelé", "demandé", "dit", "imaginé", "plu", "rendu", "ri", "lavé", "brossé", "cassé", "coupé", "permis", "promis", "fait", "parlé")

    /** Adjectives that describe people, masculine then feminine. Participles that agree are added below. */
    private val feminine: Map<String, String> = buildMap {
        val list = """
            prêt prête, content contente, heureux heureuse, sûr sûre, certain certaine, seul seule, grand grande, petit petite,
            jaloux jalouse, sérieux sérieuse, nerveux nerveuse, curieux curieuse, furieux furieuse, amoureux amoureuse, courageux courageuse,
            ravi ravie, désolé désolée, fatigué fatiguée, occupé occupée, énervé énervée, inquiet inquiète, vieux vieille, bon bonne, gentil gentille,
            surpris surprise, impatient impatiente, intelligent intelligente, patient patiente, endormi endormie, perdu perdue, déçu déçue, épuisé épuisée,
            fier fière, intéressé intéressée, concentré concentrée, préoccupé préoccupée, marié mariée, né née, assis assise, têtu têtue,
            excité excitée, étonné étonnée, blessé blessée, choqué choquée, disposé disposée, organisé organisée, convaincu convaincue, invité invitée,
            obligé obligée, habitué habituée, effrayé effrayée, impressionné impressionnée, amusant amusante, génial géniale, méchant méchante,
            américain américaine, français française, étudiant étudiante, allemand allemande, anglais anglaise, canadien canadienne, végétarien végétarienne
            """
        for (pair in list.split(",")) {
            val (man, woman) = pair.pieces { it.isWhitespace() }
            put(man, woman)
        }
        for (verb in VerbCatalog.verbs) if (verb.usesEtre && verb.pastParticiple !in alwaysPlain) put(verb.pastParticiple, verb.pastParticiple + "e")
    }
    private val masculine: Map<String, String> = feminine.entries.associate { it.value to it.key }
    private val between = setOf("très", "si", "trop", "pas", "vraiment", "un", "peu", "bien", "toujours", "plus", "aussi", "assez", "déjà", "encore", "jamais", "presque", "tellement", "du", "à", "complètement", "extrêmement", "mal", "enfin", "juste", "tôt", "tard", "souvent")
    private val etre = mapOf(
        "suis" to setOf(0), "étais" to setOf(0, 1), "serai" to setOf(0), "serais" to setOf(0, 1), "sois" to setOf(0, 1), "es" to setOf(1), "seras" to setOf(1),
        "sommes" to setOf(3), "étions" to setOf(3), "serons" to setOf(3), "serions" to setOf(3), "soyons" to setOf(3),
        "êtes" to setOf(4), "étiez" to setOf(4), "serez" to setOf(4), "seriez" to setOf(4), "soyez" to setOf(4))

    private val etreWithOn = setOf("est", "était", "sera", "serait", "soit")

    /** The word that describes whoever speaks or is spoken to, and who that is: 0 for je, 1 for tu, 3 for nous or on, 4 for vous. */
    private fun description(words: List<String>, saysWe: Boolean): Pair<Int, Int>? {
        val targets = mutableListOf<Pair<Int, Int>>()
        for (index in words.indices) {
            val isOn = saysWe && words[index] in etreWithOn
            val allowed = etre[words[index]]
            if (!isOn && allowed == null) continue
            var cursor = index + 1
            var subject = words.getOrNull(cursor)?.takeIf { it.startsWith("-") }?.drop(1)?.takeIf { it in rows }
            if (subject != null) cursor++ else {
                var before = index - 1
                while (before > 0 && words[before] in clitics && !((words[before] == "vous" || words[before] == "nous") && words[before - 1] !in clitics)) before--
                subject = words.getOrNull(before) ?: continue
            }
            val person = rows[subject] ?: continue
            if (if (isOn) subject != "on" else person !in allowed!!) continue
            // "Un" only belongs to "un peu". Otherwise a noun follows, which has a gender of its own.
            while (cursor < words.size && words[cursor] in between && (words[cursor] != "un" || words.getOrNull(cursor + 1) == "peu")) cursor++
            if (cursor < words.size) targets += cursor to if (isOn) 3 else person
        }
        // One description at a time: two of them would have to change together.
        return targets.singleOrNull()
    }

    /** The person speaking or spoken to may be a man or a woman, and "vous" may be several people. */
    private fun otherAgreements(tokens: SentenceTokens, saysWe: Boolean): List<SentenceTokens> {
        val words = tokens.words
        val (position, row) = description(words, saysWe) ?: return emptyList()
        val word = words[position]
        val after = words.getOrNull(position + 1) ?: ""
        if (after == "et" || after == "ou" || after in feminine || after in masculine) return emptyList()

        val singular = listOf(word, word.dropLast(1)).firstOrNull { it in feminine || it in masculine && (word == it || word.endsWith("s")) } ?: return emptyList()
        val man = if (singular in feminine) singular else masculine.getValue(singular)
        val woman = feminine[man] ?: return emptyList()
        val men = if (man.endsWith("s") || man.endsWith("x")) man else if (man.endsWith("al")) man.dropLast(2) + "aux" else man + "s"
        val options = when (row) { 4 -> listOf(man, woman, men, woman + "s"); 3 -> listOf(men, woman + "s"); else -> listOf(man, woman) }
        return options.filter { it != word }.map { SentenceTokens(words.toMutableList().apply { this[position] = it }) }
    }

    /** Of the wordings, one that differs from `matched` only in whether it is about men or women, and when to use it. */
    fun otherGender(matched: String, texts: List<String>): Alternative? {
        val words = SentenceTokens.of(matched).words
        for (text in texts) {
            val others = SentenceTokens.of(text).words
            if (others.size != words.size) continue
            val changed = words.indices.filter { words[it] != others[it] }
            if (changed.isEmpty()) continue
            val isFeminine = changed.all { isFeminineForm(others[it], words[it]) }
            if (!isFeminine && !changed.all { isFeminineForm(words[it], others[it]) }) continue
            val target = description(words, saysWe = true)?.takeIf { changed == listOf(it.first) }
            val isPlural = target != null && others[target.first].endsWith(if (isFeminine) "es" else "s")
            return Alternative(text, when {
                target?.second == 0 -> if (isFeminine) "if a woman is speaking" else "if a man is speaking"
                target?.second == 3 -> if (isFeminine) "if you are all women" else "if there is a man among you"
                target?.second == 4 && isPlural -> if (isFeminine) "to several women" else "to several people"
                target != null -> if (isFeminine) "to a woman" else "to a man"
                else -> if (isFeminine) "feminine" else "masculine"
            })
        }
        return null
    }

    private fun isFeminineForm(word: String, other: String): Boolean {
        // "J'aie" is another mood of "j'ai".
        if (other == "ai") return false
        if (word == other + "e" || feminine[other] == word || word in WordGender.feminine(other)) return true
        // Several people: "allés" and "allées", "heureux" and "heureuses".
        if (!word.endsWith("es")) return false
        return word == other + "es" && other.last() in "sx" || other.endsWith("s") && isFeminineForm(word.dropLast(1), other.dropLast(1)) ||
            other.endsWith("x") && feminine[other] == word.dropLast(1)
    }

    /** The longest first, so that "hier soir" is found before "hier". */
    private val times = listOf("hier", "demain", "aujourd'hui", "maintenant", "ce matin", "ce soir", "hier soir", "cet après-midi", "cette nuit", "cette semaine")
        .map { it.split(' ') }.sortedByDescending { it.size }
    private val joining = setOf(",", "que", "qu'", "qui", "où", "si", "s'il", "et", "mais", "parce", "quand", "car", "donc", "comme", ";", ":", "dont")
    private val beforeTime = setOf("depuis", "de", "d'", "à", "pour", "dès", "avant", "après", "jusqu'")

    /** "Hier, j'ai mangé." and "J'ai mangé hier." Only in sentences with a single, simple clause. */
    private fun timeMoves(tokens: SentenceTokens): List<SentenceTokens> {
        val end = tokens.words.lastOrNull()
        if (end != "." && end != "!") return emptyList()
        val words = tokens.words.dropLast(1).mapIndexed { index, word -> if (index == 0) word.lowercase() else word }
        fun isSimple(words: List<String>): Boolean {
            val first = words.firstOrNull() ?: return false
            return (first in rows || first == "ce" || first == "c'") && words.none { it in joining }
        }
        // "Je n'oublierai jamais cette nuit" is about the night itself.
        if (words.any { it == "oublier" || FormIndex.isForm(it, "oublier") }) return emptyList()
        for (time in times) {
            if (words.size <= time.size + 1) continue
            if (words.take(time.size) == time) {
                val rest = words.drop(time.size).let { if (it.first() == ",") it.drop(1) else it }
                return if (isSimple(rest)) listOf(SentenceTokens(rest + time + end)) else emptyList()
            }
            if (words.takeLast(time.size) == time) {
                val rest = words.dropLast(time.size).let { if (it.last() == ",") it.dropLast(1) else it }
                if (rest.isEmpty() || rest.last() in beforeTime) return emptyList()
                return if (isSimple(rest)) listOf(SentenceTokens(time + "," + rest + end)) else emptyList()
            }
        }
        return emptyList()
    }

    // Spoken French

    private val negatives = setOf("pas", "jamais", "rien", "plus", "personne", "aucun", "aucune")

    /** "J'aime pas", "t'as", "y a". */
    private fun withoutNe(tokens: SentenceTokens): List<SentenceTokens> {
        var words = tokens.words
        var isChanged = false
        // Without "pas" or the like, "ne" may be all that makes it negative. It also stays after "cela" and in "ne veux-tu pas".
        if (words.count { it.lowercase() in ne } > words.count { it.lowercase() in negatives } ||
            words.any { it.lowercase() == "cela" || it.startsWith("-") && it.drop(1) in rows }) return dropLetters(tokens)
        while (true) {
            val index = words.indexOfFirst { it.lowercase() in ne }
            if (index < 0) break
            // "Ne pas fumer" and "N'est-ce pas" keep it.
            if (index == 0 || index + 1 >= words.size || words[index + 1] == "pas" || words[index - 1] == "," || words.getOrNull(index + 2) == "-ce") {
                return if (isChanged) emptyList() else dropLetters(tokens)
            }
            isChanged = true
            words = SentenceTokens(words.filterIndexed { other, _ -> other != index }).refitted { other, _ -> other == index - 1 }.words
        }
        val result = SentenceTokens(words)
        return (if (isChanged) listOf(result) else emptyList()) + dropLetters(result)
    }

    private fun dropLetters(tokens: SentenceTokens): List<SentenceTokens> {
        val words = tokens.words.toMutableList()
        var isChanged = false
        for (index in 0 until words.size - 1) {
            if (words[index].lowercase() == "tu" && SentenceTokens.startsWithVowel(words[index + 1])) {
                words[index] = "t'"
                isChanged = true
            }
        }
        val thereIs = (0 until words.size - 2).firstOrNull { words[it].lowercase() == "il" && words[it + 1] == "y" && (words[it + 2].startsWith("a") || words[it + 2] == "en") }
        if (thereIs == 0 && words.size > 3 && words[3] !in FormIndex.participles) {
            words.removeAt(0)
            isChanged = true
        }
        return if (isChanged) listOf(SentenceTokens(words)) else emptyList()
    }
}
