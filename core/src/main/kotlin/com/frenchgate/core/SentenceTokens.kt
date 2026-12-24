package com.frenchgate.core

/** A French sentence cut into pieces that can be moved: "N'aimes-tu pas ?" is `n' aimes -tu pas ?`. */
internal class SentenceTokens(val words: List<String>) {
    /** Shortens or restores "je", "ne", "que" and so on where `applies` says so, to suit the word after each. */
    fun refitted(applies: (Int, String) -> Boolean): SentenceTokens {
        val result = words.toMutableList()
        for (index in result.indices) if (applies(index, result[index])) fit(result, index)
        return SentenceTokens(result)
    }

    val text: String
        get() {
            val result = StringBuilder()
            for (word in words) {
                val sticks = result.isEmpty() || result.endsWith("'") || word.startsWith("-") || word == "." || word == "," || word == "…"
                if (!sticks) result.append(' ')
                if ((word == "-il" || word == "-elle" || word == "-on") && result.isNotEmpty() && result.last() in "aeéc") result.append("-t")
                result.append(word)
            }
            return result.toString().firstUpper()
        }

    companion object {
        private val subjects = listOf("je", "tu", "il", "elle", "on", "nous", "vous", "ils", "elles", "ce")
        private val whole = setOf("aujourd'hui", "quelqu'un", "quelqu'une", "presqu'île")

        fun of(text: String): SentenceTokens {
            val words = mutableListOf<String>()
            for (chunk in text.replace('\u2019', '\'').pieces(' ')) {
                var rest = chunk
                val ending = mutableListOf<String>()
                while (rest.length > 1 && rest.last() in ".,?!;:…") {
                    ending.add(0, rest.last().toString())
                    rest = rest.dropLast(1)
                }
                words += cut(rest)
                words += ending
            }
            // The first word only has a capital because it comes first, unless it is a name.
            val first = words.firstOrNull()?.lowercase()
            if (first != null && (isGrammarWord(first) || words.getOrNull(1)?.startsWith("-") == true)) words[0] = first
            return SentenceTokens(words)
        }

        private fun cut(chunk: String): List<String> {
            val result = mutableListOf<String>()
            var rest = chunk
            while (rest.lowercase() !in whole) {
                val mark = rest.indexOf('\'')
                if (mark < 0 || mark == rest.lastIndex) break
                result += rest.take(mark + 1)
                rest = rest.drop(mark + 1)
            }
            // Only a subject placed after its verb is cut off; "grand-mère" and "donne-moi" stay whole.
            for (subject in subjects) {
                if (!rest.lowercase().endsWith("-$subject")) continue
                val verb = rest.dropLast(subject.length + 1)
                return result + listOf(verb.removeSuffix("-t"), "-$subject")
            }
            return result + rest
        }

        /** Words that are never names, so they lose their capital away from the start. */
        fun isGrammarWord(word: String) = word in grammarWords || word.endsWith("'")

        private val grammarWords = """
            je tu il elle on nous vous ils elles ce ça cela ceci le la les un une des du de ne me te se lui leur y en est
            mon ma mes ton ta tes son sa ses notre nos votre vos leurs cet cette ces
            où quand comment pourquoi combien que quel quelle quels quelles qui à avec pour depuis dans sur chez
            hier demain aujourd'hui maintenant personne rien tout tous toutes si il
            chaque quelque quelques quelqu'un quelqu'une plusieurs certains certaines même parce lorsque puisque peut-être
            """.pieces { it.isWhitespace() }.toSet()

        private val soundedH = listOf("hai", "hau", "hur", "heu", "hon", "hor", "huit", "hero", "hollan", "hongr", "hamster", "handicap", "haricot", "hasard")

        fun startsWithVowel(word: String): Boolean {
            val folded = fold(word).lowercase()
            val first = folded.firstOrNull() ?: return false
            if (first == 'h') return soundedH.none { folded.startsWith(it) } || folded.startsWith("heure")
            if (first == 'y') return folded == "y"
            if (folded.startsWith("oui") || folded.startsWith("onz")) return false
            return first in "aeiouœ"
        }

        private val shortened = mapOf(
            "je" to "j'", "me" to "m'", "te" to "t'", "se" to "s'", "ne" to "n'", "le" to "l'", "la" to "l'", "de" to "d'",
            "que" to "qu'", "lorsque" to "lorsqu'", "puisque" to "puisqu'")
        private val lengthened = shortened.filterKeys { it != "la" }.entries.associate { it.value to it.key }

        private fun fit(words: MutableList<String>, index: Int) {
            val next = words.getOrNull(index + 1) ?: return
            val word = words[index].lowercase()
            if (word == "ce" || word == "c'") {
                words[index] = if (next.isNotEmpty() && next.first() in "eéê") "c'" else "ce"
            } else if (startsWithVowel(next) && word in shortened) {
                words[index] = shortened.getValue(word)
            } else if (!startsWithVowel(next) && word != "l'" && word in lengthened) {
                words[index] = lengthened.getValue(word)
            }
        }
    }
}

/** Which verb, tense and person a written form can be. */
internal object FormIndex {
    data class Reading(val verb: String, val tense: Tense, val row: Int)

    /** Common in the sentences, but not taught as verbs of their own. */
    private val extra = """
        adorer détester mentir fumer jouer voler blesser porter prouver plaisanter vérifier trahir piquer tirer coûter
        rouler skier peindre éteindre rejeter mériter bouger emprunter nager danser chanter crier pleurer rire sourire
        tourner garder arrêter
        """.pieces { it.isWhitespace() }

    private val tables: Map<String, VerbForms> = buildMap {
        for (verb in VerbCatalog.verbs) if (verb.bare !in this) put(verb.bare, verb.forms)
        for (verb in extra) if (verb !in this) put(verb, VerbForms.make(verb).first)
    }

    /** The passé simple is left out: it is bookish, and looks like the présent of many verbs. */
    private val tenses = listOf(Tense.PRESENT, Tense.IMPERFECT, Tense.FUTURE, Tense.CONDITIONAL, Tense.SUBJUNCTIVE)

    val readings: Map<String, List<Reading>> = buildMap<String, MutableList<Reading>> {
        for ((verb, forms) in tables) for (tense in tenses) forms.simple(tense)?.forEachIndexed { row, form ->
            if (form.isNotEmpty() && (!forms.isImpersonal || row == 2)) getOrPut(form) { mutableListOf() } += Reading(verb, tense, row)
        }
    }

    fun form(verb: String, tense: Tense, row: Int): String? = tables[verb]?.simple(tense)?.get(row)

    val infinitives = tables.keys
    val participles = tables.values.map { it.pastParticiple }.toSet()
    /** Every form of every verb, so that a typo is not confused with another form. */
    val allForms: Set<String> = buildSet {
        for (verb in VerbCatalog.verbs) {
            addAll(verb.allForms)
            for (ending in listOf("e", "s", "es")) add(verb.pastParticiple + ending)
        }
    }

    fun has(form: String, row: Int) = readings[form.lowercase()]?.any { it.row == row } == true
    fun isForm(form: String, verb: String) = readings[form]?.any { it.verb == verb } == true

    /** The same verb and tense for another person, or `null` when more than one is possible. */
    fun move(form: String, from: Int, to: Int, afterQue: Boolean): String? {
        val all = (readings[form.lowercase()] ?: emptyList()).filter { it.row == from }
        fun results(readings: List<Reading>) = readings.mapNotNull { form(it.verb, it.tense, to) }.toSet()
        results(all).singleOrNull()?.let { return it }
        // "tu parles" is also a subjunctive, but only after "que".
        return if (afterQue) null else results(all.filter { it.tense != Tense.SUBJUNCTIVE }).singleOrNull()
    }
}
