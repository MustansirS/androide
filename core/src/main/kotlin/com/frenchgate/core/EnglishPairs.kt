package com.frenchgate.core

/**
 * Pairs of English forms that translate the same French one: "I finished" and "I've finished", "I eat" and "I'm eating", "must" and "have to", "his" and "her".
 * Only simple sentences are changed, and only when the French allows both.
 */
internal object EnglishPairs {
    fun all(text: String, french: String): List<String> =
        hasDone(text, french) + did(text, french) + isDoing(text, french) + does(text, french) + mustOrHaveTo(text, french) + shortened(text) + hisOrHer(text, french)

    // Verbs

    /**
     * @property isAction something one can be in the middle of doing, so that "I eat" and "I'm eating" are both natural.
     * @property isState something one knows, feels or wants: "I knew" is not "I've known".
     */
    private class Verb(val base: String, val third: String, val ing: String, val past: String, val participle: String, val isAction: Boolean, val isState: Boolean)

    private val verbs = Content.text("english_verbs.tsv").pieces('\n').filter { !it.startsWith("#") }.map { line ->
        val part = line.split('\t')
        Verb(part[0], part[1], part[2], part[3], part[4], part.last() == "action", part.last() == "state")
    }
    private fun index(form: (Verb) -> String): Map<String, Verb> = verbs.reversed().associateBy(form)
    private val byBase = index { it.base }
    private val byThird = index { it.third }
    private val byIng = index { it.ing }
    private val byPast = index { it.past }
    private val byParticiple = index { it.participle }

    // Subjects

    private val someone = "(?:(?:some|every|any|no)(?:one|body|thing)|no one)"
    private val who = "(I|you|he|she|it|we|they|who|what|$someone|(?:the|this|that|these|those|my|your|his|her|our|their) (?!(?:I|you|he|she|it|we|they)\\b)[\\p{L}\\d-]+|this|that)"
    private val pronoun = "(I|you|he|she|it|we|they|$someone)"
    private val asking = "((?:what|where|why|who) )?"

    /** "I", "you", "we" and "they" go with "have" and "do", and so do several people or things. */
    private fun isPlural(subject: String): Boolean {
        val words = subject.lowercase().split(' ')
        if (words.size != 2 || words[0] == "no") return subject.lowercase() in listOf("i", "you", "we", "they")
        return words[0] in listOf("these", "those") || words[1] in listOf("people", "police", "children", "men", "women") ||
            words[1].endsWith("s") && listOf("ss", "us", "is").none { words[1].endsWith(it) }
    }
    private fun have(subject: String) = if (isPlural(subject)) "have" else "has"
    private fun be(subject: String) = if (subject.uppercase() == "I") "am" else if (isPlural(subject)) "are" else "is"
    /** "I have", shortened where people usually do. */
    private fun shortHave(subject: String) = if (subject.lowercase() in listOf("i", "you", "we", "they")) "$subject've" else "$subject ${have(subject)}"
    private fun shortBe(subject: String) = when (subject.lowercase()) {
        "i" -> "$subject'm"
        "you", "we", "they" -> "$subject're"
        "he", "she", "it", "who", "what" -> "$subject's"
        else -> "$subject ${be(subject)}"
    }

    // "I finished" and "I've finished"

    private val adverb = "( (?:just|already|never|always|finally|also|still|only|really))?"
    private val rest = "(\\b[^,;]*[.?!])\$"
    /** "J'ai fini", "il est parti", and "il vient de partir". */
    private val perfect = pattern("(?<!\\p{L})(?:ai|as|a|avons|avez|ont|suis|es|est|sommes|[êÊ]tes|sont)(?:[ -][\\p{L}']+){0,4}?[ -](?:\\p{L}+')?\\p{L}*(?:é|i|u|is|it|rt|nt)(?:e|s|es)?(?!\\p{L})|(?<!\\p{L})(?:vien(?:s|t|nent)|ven(?:ons|ez)) (?:juste )?d(?:e |')(?:\\p{L}+ |l')?\\p{L}+(?:er|ir|re)(?!\\p{L})")
    private val withAvoir = pattern("(?<!\\p{L})(?:a(?!\\p{L})|vient (?:juste )?d[e'])")
    private val clause = pattern("\\b(?:and|but|or|if|when|because|while|until|since|what|where|how|why|whether|which|who|than|although|though|was|were|had|could|couldn't|that (?:I|you|he|she|it|we|they|the)|I|he|she|we|they)\\b")
    /** "I've seen him yesterday" is wrong. */
    private val pastTime = pattern("\\b(?:yesterday|ago|last|then|at|during|before|after|once|first|earlier|(?:in|on) (?:\\d+|[A-Z][a-z]+)|this (?:morning|afternoon)|that (?:day|night|year))\\b", ignoresCase = false)
    private val upToNow = pattern("\\b(?:yet|so far|recently|lately|for|now)\\b")

    private val hasDonePattern = pattern("^$who('ve|'s| have| has)( not|n't)?$adverb (\\w+)$rest")
    private val askingHasDone = pattern("^$asking(?:have|has)(n't)? $pronoun$adverb (\\w+)$rest")
    private val didNot = pattern("^$who (?:didn't|did not)$adverb (\\w+)$rest")
    private val didPattern = pattern("^$who$adverb (\\w+)$rest")
    private val askingDid = pattern("^${asking}did(n't)? $pronoun$adverb (\\w+)$rest")

    private fun hasDone(text: String, french: String): List<String> {
        if (!has(perfect, french)) return emptyList()
        groups(hasDonePattern, text)?.let { p ->
            val verb = byParticiple[p[5]]
            if (verb != null && !has(clause, p[6]) && !has(upToNow, p[6])) {
                // "It's broken" is not "it broke".
                if (p[2] == "'s" && !has(withAvoir, french)) return emptyList()
                return listOf(if (p[3].isEmpty()) "${p[1]}${p[4]} ${verb.past}${p[6]}" else "${p[1]} didn't${p[4]} ${verb.base}${p[6]}")
            }
        }
        groups(askingHasDone, text)?.let { p ->
            val verb = byParticiple[p[5]]
            if (verb != null && !has(clause, p[6]) && !has(upToNow, p[6])) return listOf("${p[1]}did${p[2]} ${p[3]}${p[4]} ${verb.base}${p[6]}".startingLike(text))
        }
        return emptyList()
    }

    private fun did(text: String, french: String): List<String> {
        if (!has(perfect, french)) return emptyList()
        fun Verb?.fits(rest: String) = this != null && !isState && !has(clause, rest) && !has(pastTime, rest)
        groups(didNot, text)?.let { p ->
            val verb = byBase[p[3]]
            if (verb.fits(p[4])) return listOf("${p[1]} ${have(p[1])}n't${p[2]} ${verb!!.participle}${p[4]}")
        }
        groups(askingDid, text)?.let { p ->
            val verb = byBase[p[5]]
            if (verb.fits(p[6])) return listOf("${p[1]}${have(p[3])}${p[2]} ${p[3]}${p[4]} ${verb!!.participle}${p[6]}".startingLike(text))
        }
        groups(didPattern, text)?.let { p ->
            val verb = byPast[p[3]]
            if (verb.fits(p[4]) && !isHelper(verb!!, p[1], p[4])) return listOf("${shortHave(p[1])}${p[2]} ${verb.participle}${p[4]}")
        }
        return emptyList()
    }
    private val doingSomething = pattern("^ (?:it|that|this|the|my|your|his|her|our|their|a|an|nothing|everything|something)\\b(?! \\w+\\?)")
    private val doingThat = pattern("^ (?:it|that|this)[.?!]\$")
    /** In "What did you see?" and "It did happen", "did" is only a helper. */
    private fun isHelper(verb: Verb, subject: String, rest: String) =
        verb.base == "do" && !has(if (subject.lowercase() in listOf("who", "what")) doingThat else doingSomething, rest)

    private val shortenedHas = pattern("^(he|she|it|who|what|that|there) has$adverb (\\w+)\\b")
    private val shortenedBeen = pattern("^(he|she|it|who|what|that|there)'s$adverb (been|got)\\b")

    /** "He has left" and "he's left". */
    private fun shortened(text: String): List<String> {
        groups(shortenedHas, text)?.let { p -> if (p[3] == "been" || p[3] == "got" || p[3] in byParticiple) return listOf(p[1] + "'s" + text.drop(p[1].length + 4)) }
        groups(shortenedBeen, text)?.let { p -> return listOf(p[1] + " has" + text.drop(p[1].length + 2)) }
        return emptyList()
    }

    // "I eat" and "I'm eating"

    private val during = "( (?:still|also|only|really))?"
    /** The French present can be either. "Je vais manger" and "je mangerai" are about later, and "attends" on its own is an order. */
    private val notPresent = pattern("en train d|depuis|(?<!\\p{L})ir(?:ai|as|a|ons|ez|ont|ions)(?!\\p{L})|\\p{L}(?:rai|ras|rons|ront)(?!\\p{L})|(?<!\\p{L})(?:vais|vas|va|allons|allez|vont) (?:\\p{L}+ )?(?:[mtsl]')?\\p{L}+(?:er|ir|re)(?!\\p{L})")
    private val speaksToYou = pattern("(?<!\\p{L})(?:(?:tu|vous|toi|on)(?!\\p{L})|t')")
    /** "I'm eating now" is not "I eat now", and "I eat every day" is not "I'm eating every day". */
    private val onlyNow = pattern("\\b(?:now|right|moment|today|tonight|tomorrow|next|soon|later|this (?:morning|afternoon|evening|week|month|year)|in (?:\\d+|an?|\\w+ minutes))\\b")
    private val onlyUsually = pattern("\\b(?:every|each|often|usually|sometimes|always|never|ever|rarely|seldom|well|fast|times?|(?:a|per) (?:day|week|month|year)|on \\w+days?|in the (?:morning|evening|afternoon|summer|winter)|at night)\\b")
    private val goingToDo = pattern("^ to (?!the |my |your |his |her |our |their |a |bed\\b|school\\b|work\\b|church\\b|town\\b)[a-z]")

    private val isDoingPattern = pattern("^$who(?:'m|'re|'s| am| is| are)( not|n't)?$during (\\w+ing)$rest")
    private val askingIsDoing = pattern("^$asking(?:am|is|are)(n't)? $pronoun( (?:also|only|really))? (\\w+ing)$rest")
    private val doesNot = pattern("^$who (?:don't|do not|doesn't|does not)$during (\\w+)$rest")
    private val doesPattern = pattern("^$who$during (\\w+)$rest")
    private val askingDoes = pattern("^$asking(?:do|does)(n't)? $pronoun$during (\\w+)$rest")

    private fun isDoing(text: String, french: String): List<String> {
        if (has(notPresent, french)) return emptyList()
        fun Verb?.fits(rest: String) = this != null && isAction && !has(clause, rest) && !has(onlyNow, rest) && !(base == "go" && has(goingToDo, rest))
        groups(isDoingPattern, text)?.let { p ->
            val verb = byIng[p[4]]
            if (verb.fits(p[5])) return listOf(
                if (p[2].isNotEmpty()) "${p[1]} ${if (isPlural(p[1])) "don't" else "doesn't"}${p[3]} ${verb!!.base}${p[5]}"
                else "${p[1]}${p[3]} ${if (isPlural(p[1])) verb!!.base else verb!!.third}${p[5]}")
        }
        groups(askingIsDoing, text)?.let { p ->
            val verb = byIng[p[5]]
            if (verb.fits(p[6])) return listOf("${p[1]}${if (isPlural(p[3])) "do" else "does"}${p[2]} ${p[3]}${p[4]} ${verb!!.base}${p[6]}".startingLike(text))
        }
        return emptyList()
    }

    private fun does(text: String, french: String): List<String> {
        // "I read a book" may be about the past.
        if (has(notPresent, french) || has(perfect, french) || text.startsWith("You ") && !has(speaksToYou, french)) return emptyList()
        fun Verb?.fits(rest: String) = this != null && isAction && !has(clause, rest) && !has(onlyUsually, rest)
        groups(doesNot, text)?.let { p ->
            val verb = byBase[p[3]]
            if (verb.fits(p[4])) return listOf("${shortBe(p[1])} not${p[2]} ${verb!!.ing}${p[4]}")
        }
        groups(askingDoes, text)?.let { p ->
            val verb = byBase[p[5]]
            if (verb.fits(p[6])) {
                // Nobody says "amn't I", and "Why don't we go?" is a proposal.
                if (p[2].isNotEmpty() && p[3].lowercase() in listOf("i", "we")) return emptyList()
                return listOf("${p[1]}${be(p[3])}${p[2]} ${p[3]}${p[4]} ${verb!!.ing}${p[6]}".startingLike(text))
            }
        }
        groups(doesPattern, text)?.let { p ->
            val verb = if (isPlural(p[1])) byBase[p[3]] else byThird[p[3]]
            if (verb.fits(p[4]) && !isHelper(verb!!, p[1], p[4])) return listOf("${shortBe(p[1])}${p[2]} ${verb.ing}${p[4]}")
        }
        return emptyList()
    }

    // "Must" and "have to"

    private val obliged = pattern("(?<!\\p{L})(?:dois|doit|doivent|devons|devez|faut)(?!\\p{L})")
    private val must = pattern("(^|\\b(?:think|that|if|when|because|but) )$who must (?!not\\b|have\\b|never\\b|always\\b|also\\b|only\\b|really\\b|all\\b|first\\b|be \\w+ing\\b)")
    private val haveTo = pattern("(^|\\b(?:think|that|if|when|because|but) )$who(?: have to| has to| have got to| has got to|'ve got to|'s got to) (?!have\\b)")
    private val mustAsking = pattern("^${asking}must $pronoun ")
    private val haveToAsking = pattern("^$asking(?:do|does) $pronoun have to ")

    private fun mustOrHaveTo(text: String, french: String): List<String> {
        if (!has(obliged, french)) return emptyList()
        groups(must, text)?.let { p -> return listOf(text.replaceFirst(p[0], "${p[1]}${p[2]} ${have(p[2])} to ")) }
        groups(haveTo, text)?.let { p ->
            val plain = text.replaceFirst(p[0], "${p[1]}${p[2]} ${have(p[2])} to ")
            return listOf(text.replaceFirst(p[0], "${p[1]}${p[2]} must ")) + if (plain == text) emptyList() else listOf(plain)
        }
        groups(mustAsking, text)?.let { p -> return listOf(text.replaceFirst(p[0], "${p[1]}${if (isPlural(p[2])) "do" else "does"} ${p[2]} have to ").startingLike(text)) }
        groups(haveToAsking, text)?.let { p -> return listOf(text.replaceFirst(p[0], "${p[1]}must ${p[2]} ").startingLike(text)) }
        return emptyList()
    }

    // "His" and "her"

    /** "Son", "sa" and "ses" don't tell whose, but not "le son", the sound. */
    private val owned = pattern("(?<!\\p{L})(?<!(?:le|du|un) )(?:son|sa|ses) \\p{L}")
    /** "Lui" before a verb is "him" or "her", and so is "l'" before an infinitive. After "avec" or "que", "lui" is only "him". */
    private val toSomeone = pattern("-lui(?!\\p{L})|(?<!\\p{L})(?:je|tu|il|elle|on|nous|vous|ils|elles|ne|le|la|les|qui|pouvait|peut|vais|va) lui \\p{L}|(?<!\\p{L})l'\\p{L}+(?:er|ir|re)(?!\\p{L})|à son égard")
    private val aMan = pattern("(?<!\\p{L})il(?!\\p{L})(?! (?:faut|y a)(?!\\p{L}))")
    private val aWoman = pattern("(?<!\\p{L})elle(?!\\p{L})")
    private val gendered = pattern("\\b(?:his|him|her)\\b")
    private val ownsNothing = pattern("^(?:\$|[.,?!;]| (?:to|for|a|an|the|that|this|some|any|my|your|his|her|our|their|how|why|what|when|where|if|yes|no|up|down|back|in|on|at|as|with|out|about|not|(?!morning|evening)\\p{L}+ing)\\b)")
    private val otherPerson = pattern("\\b(?:he|she|himself|herself|hers)\\b|\\bof his\\b")

    /** "Je lui ai donné mon adresse" is "I gave him" or "I gave her my address". */
    private fun hisOrHer(text: String, french: String): List<String> {
        val receives = has(toSomeone, french)
        if (!receives && !has(owned, french)) return emptyList()
        val words = gendered.findAll(text).toList()
        val isWoman = words.firstOrNull()?.value?.lowercase() == "her"
        if (words.isEmpty() || words.any { (it.value.lowercase() == "her") != isWoman }) return emptyList()
        val man = has(aMan, french)
        val woman = has(aWoman, french)
        if (receives) {
            // In "tell him he's right" the other words would have to change too.
            if (!man && !woman && has(otherPerson, text)) return emptyList()
        } else if (if (isWoman) woman else man) return emptyList() // "Il a pris son sac" is most likely about his own.
        var result = ""
        var end = 0
        for (word in words) {
            val isObject = if (isWoman) has(ownsNothing, text.substring(word.range.last + 1)) else word.value.lowercase() == "him"
            if (isObject && !receives) return emptyList()
            val other = if (!isWoman) "her" else if (isObject) "him" else "his"
            result += text.substring(end, word.range.first) + if (word.value.first().isUpperCase()) other.firstUpper() else other
            end = word.range.last + 1
        }
        return listOf(result + text.substring(end))
    }

    // Patterns

    private fun pattern(text: String, ignoresCase: Boolean = true) = if (ignoresCase) Regex(text, RegexOption.IGNORE_CASE) else Regex(text)
    private fun has(pattern: Regex, text: String) = pattern.containsMatchIn(text)
    /** What a pattern found, whole and in parts, or `null` if it isn't there. */
    private fun groups(pattern: Regex, text: String): List<String>? = pattern.find(text)?.groupValues
    /** With a capital at the start if `text` has one. "I" in the middle keeps its own. */
    private fun String.startingLike(text: String) = if (text.first().isUpperCase()) firstUpper() else this
}
