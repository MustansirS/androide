package com.frenchgate.core

/** Small differences that never change the meaning of an English answer. */
internal object EnglishVariants {
    fun all(answers: List<String>, french: String): List<Variant> {
        val order = answers.toMutableSet()
        val waiting = ArrayDeque(order)
        while (waiting.isNotEmpty() && order.size < 80) {
            val text = waiting.removeFirst()
            for (other in pointing(text, french) + future(text, french) + people(text) + droppedThat(text) + moves(text) + duringOrIn(text, french) +
                EnglishPairs.all(text, french)) if (order.add(other)) waiting += other
        }
        return order.map { Variant(it, Variant.Style.STANDARD) }
    }

    private val pointsAt = Regex("^(C'|Ce n'|Ça |Cela )")
    private val pointingStart = Regex("^(It|This|That)('s| is| isn't| was| wasn't| will| would)$WORD_END")

    /** "C'est" can be "it is", "this is" or "that is". */
    private fun pointing(text: String, french: String): List<String> {
        if (!pointsAt.containsMatchIn(french)) return emptyList()
        val match = pointingStart.find(text) ?: return emptyList()
        val (word, said) = match.destructured
        val verb = if (said == "'s") " is" else said
        return listOf("It", "This", "That").filter { it != word }.map { it + verb + text.drop(match.range.last + 1) }
    }

    private val being = mapOf("I" to "am", "You" to "are", "He" to "is", "She" to "is", "It" to "is", "We" to "are", "They" to "are")
    private val isGoing = Regex("$WORD_START([Vv]ais|[Vv]as|[Vv]a|[Aa]llons|[Aa]llez|[Vv]ont)(-$LETTER+)? ([a-zéè']+ )?$LETTER+(er|ir|re)$WORD_END")
    private val goingTo = Regex("$WORD_START(I|[Yy]ou|[Hh]e|[Ss]he|[Ii]t|[Ww]e|[Tt]hey)('m| am|'s| is|'re| are) (not )?going to ")
    private val askingGoingTo = Regex("^(Am|Is|Are) (I|you|he|she|it|we|they) going to ")
    private val will = Regex("^(I|You|He|She|It|We|They)('ll| will) (not )?")

    /** "Je vais manger" can be "I'm going to eat" or "I'll eat". */
    private fun future(text: String, french: String): List<String> {
        if (!isGoing.containsMatchIn(french)) return emptyList()
        fun replacing(match: MatchResult, with: String) = listOf(text.replaceRange(match.range, with))
        goingTo.find(text)?.let { return replacing(it, "${it.groupValues[1]} will ${it.groupValues[3]}") }
        askingGoingTo.find(text)?.let { return replacing(it, "Will ${it.groupValues[2]} ") }
        will.find(text)?.let { return replacing(it, "${it.groupValues[1]} ${being[it.groupValues[1]]} ${it.groupValues[3]}going to ") }
        return emptyList()
    }

    private val persons = listOf("someone" to "somebody", "everyone" to "everybody", "anyone" to "anybody", "no one" to "nobody").flatMap { (one, body) ->
        listOf(one to body, body to one, one.firstUpper() to body.firstUpper(), body.firstUpper() to one.firstUpper())
    }

    private fun people(text: String): List<String> =
        persons.firstOrNull { it.first in text }?.let { (from, to) -> listOf(text.replace(from, to)) } ?: emptyList()

    private const val THINKING = "think|thinks|thought|know|knows|knew|hope|hopes|believe|bet|suppose|guess|wish|sure|glad|afraid"
    private val withThat = Regex("$WORD_START($THINKING|sorry|happy|said|say) that (?=(I|you|he|she|it|we|they|there|the|my|your|his|her)$WORD_END)")
    private val withoutThat = Regex("$WORD_START($THINKING|said) (?=(I|he|she|we|they)$WORD_END)")

    /** "I think that he…" and "I think he…" */
    private fun droppedThat(text: String): List<String> {
        val without = text.replace(withThat, "$1 ")
        if (without != text) return listOf(without)
        val with = text.replace(withoutThat, "$1 that ")
        return if (with == text) emptyList() else listOf(with)
    }

    // Phrases of time and place

    private const val WHOSE = "(?:my|your|his|her|our|their)"
    private const val UNIT = "(?:minute|hour|day|week|month|year)s?"
    private const val COUNT = "(?:an?|one|two|three|four|five|six|seven|eight|nine|ten|a few|\\d+)"
    private const val WEEKDAY = "(?:Mon|Tues|Wednes|Thurs|Fri|Satur|Sun)day"
    private const val SEASON = "(?:spring|summer|autumn|fall|winter)"
    /** When something happens. */
    private const val MOMENT = "(?:yesterday|today|tomorrow|tonight|right now|at the moment" +
        "|(?:last|next|this|every) (?:morning|afternoon|evening|night|week|weekend|month|year|$SEASON|$WEEKDAY)" +
        "|at (?:night|noon|midnight)|(?:in|during) the (?:morning|afternoon|evening|night|day|$SEASON)" +
        "|(?:in|during) $WHOSE (?:free|spare) time|in $COUNT $UNIT|$COUNT $UNIT ago|on ${WEEKDAY}s?)"
    /** Any other phrase that a comma sets apart: "After the storm, …" */
    private const val SETTING = "(?:in|on|at|during|after|before|with|without|because of|despite) (?:an?|the|this|that|these|those|$WHOSE) [^,]{1,40}"
    private const val SUBJECT = "(?:(?:I|you|he|she|it|we|they|there)(?:'\\w+)?|the|this|that|these|those|$WHOSE) "

    private val opening = pattern("^(?:($MOMENT),? |($SETTING), )($SUBJECT[^,]+)\\.$")
    private val closing = pattern("^($SUBJECT[^,]+) ($MOMENT)\\.$")
    private val joining = pattern("\\b(?:and|but|that|who|if|when|because|before|after|since|until|for|by|from|than)\\b")
    /** Words that need what follows: "I remember last night", "It is tomorrow". */
    private val unfinished = pattern("(?:\\b(?:am|is|are|was|were|be|been|remember|like|love|hate|prefer|enjoy|enjoyed|spend|spent|about|of|think|thought|suppose|only|not)|'s|'m|'re)$")
    private val denial = pattern("\\bnot\\b|n't\\b")

    /** "In my free time, I write poetry" and "I write poetry in my free time". Only the simplest sentences: in others a phrase may belong to one half. */
    private fun moves(text: String): List<String> {
        opening.find(text)?.let {
            val rest = it.groupValues[3]
            if (!joining.containsMatchIn(rest)) return listOf("${rest.firstUpper()} ${it.groupValues[1].ifEmpty { it.groupValues[2] }.firstLower()}.")
        }
        if (joining.containsMatchIn(text)) return emptyList()
        val (rest, phrase) = closing.find(text)?.destructured ?: return emptyList()
        // "I don't work every day" is not "Every day, I don't work".
        if (unfinished.containsMatchIn(rest) || phrase.startsWith("every") && denial.containsMatchIn(rest)) return emptyList()
        return listOf("${phrase.firstUpper()}, ${if (rest.startsWith("I ") || rest.startsWith("I'")) rest else rest.firstLower()}.")
    }

    private val inOrDuring = pattern("\\b(in|during) (?=(?:$WHOSE (?:free|spare) time|the (?:morning|afternoon|evening|night|day|$SEASON))(?:[.,?!]| and ))")
    private val lasting = pattern("\\b(?:pendant|durant) (?!que\\b|qu')")

    /** "Pendant mon temps libre" can be "during" or "in my free time". For a length of time it is neither: "for an hour". */
    private fun duringOrIn(text: String, french: String): List<String> {
        if (!lasting.containsMatchIn(french)) return emptyList()
        val found = inOrDuring.find(text)?.groups?.get(1) ?: return emptyList()
        val other = if (found.value.lowercase() == "in") "during" else "in"
        return listOf(text.replaceRange(found.range, if (found.value.first().isUpperCase()) other.firstUpper() else other))
    }

    private fun pattern(text: String) = Regex(text, RegexOption.IGNORE_CASE)
}
