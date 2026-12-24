package com.frenchgate.core

/** Small differences that never change the meaning of an English answer. */
internal object EnglishVariants {
    fun all(answers: List<String>, french: String): List<Variant> {
        val order = answers.toMutableSet()
        val waiting = ArrayDeque(order)
        while (waiting.isNotEmpty() && order.size < 80) {
            val text = waiting.removeFirst()
            for (other in pointing(text, french) + future(text, french) + people(text) + droppedThat(text) + timeMoves(text)) if (order.add(other)) waiting += other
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

    private val joining = Regex("$WORD_START(and|but|that|who|if|when|because|before|after|since|until|for|by|from)$WORD_END")

    private fun timeMoves(text: String): List<String> {
        if (!text.endsWith(".") || joining.containsMatchIn(text)) return emptyList()
        val body = text.dropLast(1)
        for (time in listOf("yesterday", "today", "tomorrow", "tonight", "this morning", "this evening")) {
            val first = time.firstUpper()
            if (body.startsWith("$first ") || body.startsWith("$first,")) {
                val rest = body.drop(first.length).trimStart(',', ' ')
                return if ("," in rest) emptyList() else listOf("${rest.firstUpper()} $time.")
            }
            if (body.endsWith(" $time") && "," !in body) {
                val rest = body.dropLast(time.length + 1)
                val start = rest.pieces(' ').firstOrNull() ?: return emptyList()
                if (start !in being && !start.startsWith("I'")) return emptyList()
                return listOf("$first, ${if (start.startsWith("I") && start != "It") rest else rest.firstLower()}.")
            }
        }
        return emptyList()
    }
}
