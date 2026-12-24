package com.frenchgate.core

sealed interface Verdict {
    /** Something forgiven, which the screen should still point out. */
    enum class Slip { ACCENT, TYPO, ARTICLE }
    enum class Mistake {
        ACCENT, ARTICLE, DIFFERENT,
        /** Fine when speaking, but not in writing: "J'aime pas". */
        SPOKEN,
    }

    /** `spelling` is the correct form of the answer that was matched. */
    data class Correct(val spelling: String, val slips: List<Slip>) : Verdict
    /** `answer` is the correct form closest to what was typed. */
    data class Wrong(val answer: String, val mistake: Mistake) : Verdict

    val isCorrect get() = this is Correct
}

class AnswerChecker(private val rules: CheckingRules = CheckingRules()) {
    private class Grade(val rank: Int, val verdict: Verdict)

    /**
     * @param isExact the exact form is the point of the question, so slips are not forgiven.
     * @param otherAnswers answers of every *other* word in the user's lists, in the same language.
     * A typo that lands on one of these is never forgiven.
     */
    fun check(
        typed: String, accepted: List<String>, language: Language,
        isSentence: Boolean = false, isExact: Boolean = false, otherAnswers: List<String> = emptyList(),
    ): Verdict {
        val input = Phrase(typed, language, isSentence)
        var best: Grade? = null
        for (answer in accepted) {
            val candidate = grade(input, answer, language, isSentence, isExact, otherAnswers)
            if (best == null || candidate.rank < best.rank) best = candidate
            if (best.rank == 0) break
        }
        val verdict = best?.verdict ?: return Verdict.Wrong("", Verdict.Mistake.DIFFERENT)
        if (isSentence && verdict is Verdict.Wrong && verdict.mistake == Verdict.Mistake.DIFFERENT) {
            return Verdict.Wrong(closest(typed, accepted, language), Verdict.Mistake.DIFFERENT)
        }
        return verdict
    }

    /** The accepted answer that needs the fewest changes, or the first if nothing is close. */
    private fun closest(typed: String, accepted: List<String>, language: Language): String {
        val words = Phrase.words(typed, language)
        val ranked = accepted.map { answer ->
            val wanted = Phrase.words(answer, language)
            Triple(answer, AnswerDiff.distance(words, wanted), wanted.size)
        }
        val best = ranked.minByOrNull { it.second }
        return if (best != null && best.second < maxOf(best.third, words.size) * 0.8) best.first else accepted.firstOrNull() ?: ""
    }

    private fun grade(input: Phrase, answer: String, language: Language, isSentence: Boolean, isExact: Boolean, others: List<String>): Grade {
        val expected = Phrase(answer, language, isSentence)
        val different = Grade(12, Verdict.Wrong(answer, Verdict.Mistake.DIFFERENT))
        if (input.body.isEmpty()) return different

        // Accents are only ever strict for French; "cafe" is fine in English.
        val strictAccents = rules.strictAccents && language == Language.FRENCH
        val slips = mutableListOf<Verdict.Slip>()

        if (input.body != expected.body) {
            if (matches(input.body, expected.body, true)) {
                if (strictAccents) return Grade(11, Verdict.Wrong(answer, Verdict.Mistake.ACCENT))
                slips += Verdict.Slip.ACCENT
            } else if (isSentence && !isExact && rules.strictness != CheckingRules.Strictness.STRICT) {
                slips += slip(input, expected, language) ?: return different
            } else if (fold(input.body) == fold(expected.body) && (strictAccents || !rules.allowTypos)) {
                // Right letters, but an accent that is wrong or does not belong.
                return Grade(11, Verdict.Wrong(answer, Verdict.Mistake.ACCENT))
            } else if (rules.allowTypos && isForgivableTypo(input, expected, !strictAccents, language, others)) {
                slips += Verdict.Slip.TYPO
            } else return different
        }

        if (language == Language.FRENCH && input.article != expected.article) {
            if (rules.requireArticle) return Grade(10, Verdict.Wrong(answer, Verdict.Mistake.ARTICLE))
            slips += Verdict.Slip.ARTICLE
        }
        return Grade(slips.size, Verdict.Correct(answer, slips))
    }

    private fun isForgivableTypo(input: Phrase, expected: Phrase, forgivingAccents: Boolean, language: Language, others: List<String>): Boolean {
        val typedWords = input.words
        val expectedWords = expected.words
        if (typedWords.size != expectedWords.size) return false
        val (typed, wanted) = typedWords.zip(expectedWords).filter { !matches(it.first, it.second, forgivingAccents) }.singleOrNull() ?: return false
        if (wanted.count { it.isLetter() } < 5 || !isOneEditApart(typed, wanted, forgivingAccents)) return false
        val landings = listOf(fold(input.body), fold(typed))
        return others.none { fold(Phrase(it, language).body) in landings }
    }

    /** What to forgive in a sentence: wrong accents, a missing space, or a mistyped word (two when relaxed). */
    private fun slip(input: Phrase, expected: Phrase, language: Language): Verdict.Slip? {
        val typed = fold(input.body)
        val wanted = fold(expected.body)
        if (typed == wanted) return Verdict.Slip.ACCENT
        if (typed.filter { it.isLetter() } == wanted.filter { it.isLetter() }) return Verdict.Slip.TYPO
        if (input.words.size != expected.words.size) return null
        val differing = input.words.zip(expected.words).filter { fold(it.first) != fold(it.second) }
        if (differing.size > (if (rules.strictness == CheckingRules.Strictness.RELAXED) 2 else 1)) return null
        val known = if (language == Language.FRENCH) KnownWords.french else KnownWords.english
        val areTypos = differing.all { (mine, right) ->
            if (right.length < 4 || mine in known) return@all false
            val a = fold(mine)
            val b = fold(right)
            // "chiens" for "chien" is grammar, not a slip of the finger.
            val endings = if (language == Language.FRENCH) listOf("e", "s", "x", "es") else listOf("s", "d", "ed", "es")
            if (endings.any { a + it == b || b + it == a }) return@all false
            isOneEditApart(a, b, false) || isSwap(a, b)
        }
        return if (areTypos) Verdict.Slip.TYPO else null
    }

    private companion object {
        /** Two neighbouring letters the wrong way round. */
        fun isSwap(a: String, b: String): Boolean {
            if (a.length != b.length) return false
            val off = a.indices.filter { a[it] != b[it] }
            return off.size == 2 && off[1] == off[0] + 1 && a[off[0]] == b[off[1]] && a[off[1]] == b[off[0]]
        }

        /** With `forgivingAccents`, a plain letter matches its accented form, but not the reverse. */
        fun matches(typed: Char, wanted: Char, forgivingAccents: Boolean) =
            typed == wanted || forgivingAccents && typed.toString() == fold(wanted.toString())

        fun matches(typed: String, wanted: String, forgivingAccents: Boolean) =
            typed.length == wanted.length && typed.indices.all { matches(typed[it], wanted[it], forgivingAccents) }

        fun isOneEditApart(typed: String, wanted: String, forgivingAccents: Boolean): Boolean {
            if (kotlin.math.abs(typed.length - wanted.length) > 1) return false
            val shorter = minOf(typed.length, wanted.length)
            val start = (0 until shorter).firstOrNull { !matches(typed[it], wanted[it], forgivingAccents) } ?: shorter
            // Skip the odd letter on whichever side is longer, or on both; the rest must match.
            val typedTail = typed.drop(start + if (typed.length >= wanted.length) 1 else 0)
            val wantedTail = wanted.drop(start + if (wanted.length >= typed.length) 1 else 0)
            return matches(typedTail, wantedTail, forgivingAccents)
        }
    }
}

/** Text tidied for comparison, with any leading article separated from the rest. */
internal class Phrase(text: String, language: Language, isSentence: Boolean = false) {
    val article: String?
    val body: String

    /** "aujourd'hui" and "pomme de terre" are split at apostrophes and spaces. */
    val words: List<String> get() = body.pieces(' ', '\'')

    init {
        val tidy = tidy(text).let { if (isSentence) loosen(it, language) else it }
        val opener = (if (language == Language.FRENCH) frenchOpeners else englishOpeners).firstOrNull { tidy.startsWith(it) && tidy.length > it.length }
        article = opener?.trim()
        body = tidy.drop(opener?.length ?: 0)
    }

    companion object {
        // Longest first, so "de la" is tried before "de". In English these are all optional.
        private val frenchOpeners = listOf("de la ", "de l'", "les ", "des ", "une ", "le ", "la ", "un ", "du ", "l'")
        private val englishOpeners = listOf("the ", "an ", "a ", "to ")

        /** The words of a sentence as they are compared, so "don't" is "do" and "not". */
        fun words(text: String, language: Language): List<String> = loosen(tidy(text), language).pieces(' ', '\'')

        private val numbers: Map<Language, Map<String, String>> = run {
            val values = ((2..20) + (30..90 step 10)).map { it.toString() }
            fun table(names: String) = values.zip(names.split(",")).toMap()
            mapOf(
                Language.FRENCH to table("deux,trois,quatre,cinq,six,sept,huit,neuf,dix,onze,douze,treize,quatorze,quinze,seize,dix sept,dix huit,dix neuf,vingt,trente,quarante,cinquante,soixante,soixante dix,quatre vingts,quatre vingt dix"),
                Language.ENGLISH to table("two,three,four,five,six,seven,eight,nine,ten,eleven,twelve,thirteen,fourteen,fifteen,sixteen,seventeen,eighteen,nineteen,twenty,thirty,forty,fifty,sixty,seventy,eighty,ninety"),
            )
        }

        private const val PUNCTUATION = "-,;:!?.\"«»"
        private val contractions = listOf(
            "can't" to "can not", "cannot" to "can not", "won't" to "will not", "n't" to " not", "let's" to "let us",
            "'re" to " are", "'ve" to " have", "'ll" to " will", "i'm" to "i am",
        )
        // "it's" can only mean "it is" here; "she's" can also mean "she has", so both sides are treated alike.
        private val shortIs = Regex("$START(it|he|she|that|there|what|where|who)'s$END")
        private val shortWould = Regex("$START(i|you|he|she|it|we|they)'d$END")

        /** In a sentence, inner punctuation, hyphens and English contractions make no difference. */
        private fun loosen(tidy: String, language: Language): String {
            var result = tidy.map { if (it in PUNCTUATION) ' ' else it }.joinToString("")
            if (language == Language.ENGLISH) {
                for ((short, long) in contractions) result = result.replace(short, long)
                result = result.replace(shortIs, "$1 is").replace(shortWould, "$1 would")
            }
            val names = numbers.getValue(language)
            return result.pieces(' ').joinToString(" ") { names[it] ?: it }
        }

        private val notes = Regex("\\([^)]*\\)")
        private val looseApostrophe = Regex(" ?' ?")
        private const val APOSTROPHES = "\u2019\u2018\u02BC\u2032`\u00B4"

        fun tidy(text: String): String {
            var result = java.text.Normalizer.normalize(text, java.text.Normalizer.Form.NFC).lowercase()
            // A note such as "you (plural)" helps the reader and is not part of the answer.
            if ('(' in result) {
                val withoutNotes = result.replace(notes, " ")
                if (withoutNotes.any { it.isLetter() }) result = withoutNotes
            }
            result = result.map { if (it in APOSTROPHES) '\'' else it }.joinToString("")
            result = result.replace("œ", "oe").replace("æ", "ae")
            result = result.pieces { it.isWhitespace() }.joinToString(" ")
            if ('\'' in result) result = result.replace(looseApostrophe, "'")
            return result.trimEnd(' ', '.', '!', '?', ',', ';', ':', '…')
        }
    }
}
