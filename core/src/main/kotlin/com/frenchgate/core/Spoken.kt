package com.frenchgate.core

/** Compares something said with what was expected, by sound: "parle" and "parlent" can't be told apart by ear. */
object Spoken {
    /** @param expected what the app listens for. In a trick it differs from what is said, and the app should notice. */
    class Line(val say: String, val expected: String = say) {
        val isTrick get() = say != expected
        /** Whether the app got it right, given what it heard. Hearing nothing at all is never right. */
        fun isUnderstood(heard: String) = heard.isNotBlank() && matches(heard, expected) != isTrick
    }

    /** For trying out how well a phone understands its user. */
    val lines = listOf(
        Line("bonjour"), Line("le chat"), Line("la maison"), Line("une pomme"), Line("la livre", "le livre"),
        Line("les cheveux"), Line("beaucoup"), Line("nous parlons"), Line("ils ont"), Line("un chien", "un chat"),
        Line("j'écris"), Line("Je voudrais un café."), Line("Il fait froid ce matin."), Line("Je suis allé au marché.", "Je vais au marché."), Line("Où est la gare ?"),
        Line("Elle n'aime pas le fromage."), Line("Nous avons mangé au restaurant hier soir."), Line("Elle aime le café.", "Elle n'aime pas le café."),
        Line("Je ne comprends pas la question."), Line("Est-ce que tu aimes lire ?"),
    )

    fun matches(heard: String, expected: String) = sound(heard) == sound(expected)

    /**
     * What to put in the answer box. Whatever sounds like a right answer is written like it: nobody can hear that "parlent" ends in "ent".
     * The iPhone also spells out numbers here; Vosk already does.
     */
    fun written(heard: String, accepted: List<String>): String {
        val text = heard.replace("' ", "'").trim()
        if (text.none { it.isLetterOrDigit() }) return ""
        return accepted.firstOrNull { matches(text, it) } ?: text
    }

    fun words(text: String): List<String> = text.lowercase().pieces { !it.isLetterOrDigit() }

    /** Roughly how a text sounds. Only good for comparing: digits stand for sounds that take several letters to write. */
    internal fun sound(text: String) = words(text).joinToString("", transform = ::soundOfWord)

    private val special = mapOf("est" to "é", "et" to "é", "es" to "é", "c" to "s", "eu" to "u") + listOf("les", "des", "mes", "tes", "ses", "ces").associateWith { it.take(1).replace('c', 's') + "é" }
    private val soundedEr = setOf("hiver", "amer", "cher", "fier", "mer", "fer", "ver", "hier", "enfer")

    private const val VOWEL = "[aeiouéèê]"
    private const val NASAL = "(?![aeiouéèênm])"
    private val rules = listOf(
        "ch" to "7", "ph" to "f", "h" to "", "œu" to "eu", "œ" to "é", "[âà]" to "a", "[îï]" to "i", "[ôö]" to "o", "[ûùü]" to "u",
        "ç" to "ss", "qu?" to "k", "gn" to "6", "g(?=[eéèêiy])" to "j", "gu(?=[eéèêi])" to "g", "je(?=[ao])" to "j",
        "tion" to "ssion", "c(?=[eéèêiy])" to "ss", "c" to "k", "y" to "i", "(?<=$VOWEL)s(?=$VOWEL)" to "z",
        "ez$" to "é", "(?<=.)[sx]$" to "",
        "oin$NASAL" to "w3", "ien$NASAL" to "i3", "(ain|aim|ein|in|im|un|um)$NASAL" to "3", "(an|am|en|em)$NASAL" to "1", "(on|om)$NASAL" to "4",
        "eau|au" to "o", "et$" to "é", "ai|ei|è|ê" to "é", "oi" to "wa", "ou" to "8", "eu" to "2",
        "([a-z])\\1" to "$1", "ée$" to "é", "(?<=..)e$|(?<=.)[tdgpz]+$" to "",
    ).map { (pattern, sound) -> Regex(pattern) to sound }

    private fun soundOfWord(word: String): String {
        special[word]?.let { return it }
        var result = word
        // "-ent" is silent in "ils parlent", but not in "souvent".
        if (word.endsWith("ent") && FormIndex.has(word, 5)) result = word.dropLast(2)
        if (word.length > 3 && word.endsWith("er") && word !in soundedEr) result = word.dropLast(2) + "é"
        for ((pattern, sound) in rules) result = result.replace(pattern, sound)
        return result
    }
}
