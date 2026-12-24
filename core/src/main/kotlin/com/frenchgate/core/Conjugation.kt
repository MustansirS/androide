package com.frenchgate.core

import kotlinx.serialization.Serializable

@Serializable
enum class Tense(val key: String, val title: String, val example: String, val level: Level) {
    PRESENT("present", "Présent", "je parle", Level.A1),
    NEAR_FUTURE("nearFuture", "Futur proche", "je vais parler", Level.A1),
    IMPERATIVE("imperative", "Impératif", "parle !", Level.A1),
    PERFECT("perfect", "Passé composé", "j'ai parlé", Level.A2),
    IMPERFECT("imperfect", "Imparfait", "je parlais", Level.A2),
    FUTURE("future", "Futur simple", "je parlerai", Level.A2),
    RECENT_PAST("recentPast", "Passé récent", "je viens de parler", Level.A2),
    CONDITIONAL("conditional", "Conditionnel présent", "je parlerais", Level.B1),
    SUBJUNCTIVE("subjunctive", "Subjonctif présent", "que je parle", Level.B1),
    PLUPERFECT("pluperfect", "Plus-que-parfait", "j'avais parlé", Level.B1),
    FUTURE_PERFECT("futurePerfect", "Futur antérieur", "j'aurai parlé", Level.B2),
    PAST_CONDITIONAL("pastConditional", "Conditionnel passé", "j'aurais parlé", Level.B2),
    PAST_SUBJUNCTIVE("pastSubjunctive", "Subjonctif passé", "que j'aie parlé", Level.B2),
    SIMPLE_PAST("simplePast", "Passé simple", "je parlai", Level.C1);

    /** The tense of avoir or être in a compound tense. */
    internal val auxiliaryTense: Tense?
        get() = when (this) {
            PERFECT -> PRESENT
            PLUPERFECT -> IMPERFECT
            FUTURE_PERFECT -> FUTURE
            PAST_CONDITIONAL -> CONDITIONAL
            PAST_SUBJUNCTIVE -> SUBJUNCTIVE
            else -> null
        }

    internal val takesQue get() = this == SUBJUNCTIVE || this == PAST_SUBJUNCTIVE

    companion object {
        fun of(key: String) = entries.firstOrNull { it.key == key }
    }
}

/** `row` is the position in a six-form table. */
enum class Pronoun(val text: String, internal val row: Int) {
    JE("je", 0), TU("tu", 1), IL("il", 2), ELLE("elle", 2), ON("on", 2), NOUS("nous", 3), VOUS("vous", 4), ILS("ils", 5), ELLES("elles", 5);

    internal val reflexive get() = listOf("me", "te", "se", "nous", "vous", "se")[row]
}

/**
 * @property infinitive with its reflexive pronoun, as in "se laver".
 */
class Verb internal constructor(val infinitive: String, val english: List<String>, val level: Level, usesEtre: Boolean) {
    @Serializable
    enum class Kind(
        val title: String,
        /** How French schools sort verbs. Reflexive verbs come from all three groups. */
        val group: Int?, val groupName: String, val examples: String,
    ) {
        ER("Regular -er", 1, "Group 1: -er", "parler, manger"),
        IR("Regular -ir", 2, "Group 2: -ir", "finir, choisir"),
        RE("Regular -re", 3, "Group 3: regular -re", "vendre, attendre"),
        IRREGULAR("Irregular", 3, "Group 3: irregular", "être, avoir, prendre, dormir"),
        REFLEXIVE("Reflexive", null, "Reflexive", "se laver, se souvenir");

        internal val skill get() = "$title verbs"
    }

    internal val isReflexive = infinitive.startsWith("se ") || infinitive.startsWith("s'")
    internal val bare = if (isReflexive) infinitive.drop(if (infinitive.startsWith("se ")) 3 else 2) else infinitive
    internal val usesEtre = usesEtre || isReflexive
    internal val forms: VerbForms
    val kind: Kind
    /** The same without its reflexive pronoun, so never `REFLEXIVE`: "se laver" goes like "laver". */
    val baseKind: Kind

    init {
        val (forms, kind) = VerbForms.make(bare)
        this.forms = forms
        this.kind = if (isReflexive) Kind.REFLEXIVE else kind
        baseKind = kind
    }

    val pastParticiple get() = forms.pastParticiple
    val presentParticiple get() = forms.presentParticiple
    val group get() = baseKind.group ?: 3

    /** The part of the infinitive that shows its group: "er", "ir", "oir" or "re". */
    val ending get() = infinitive.takeLast(if (infinitive.endsWith("oir")) 3 else 2)

    /** Reflexive verbs follow the chosen groups too, unless reflexive verbs are all that was chosen. */
    internal fun belongs(kinds: Set<Kind>): Boolean =
        if (!isReflexive) kind in kinds else Kind.REFLEXIVE in kinds && (baseKind in kinds || kinds == setOf(Kind.REFLEXIVE))

    /** `null` when the verb has no such form, as with the imperative of pouvoir. */
    fun conjugate(tense: Tense, pronoun: Pronoun): Conjugated? {
        val row = pronoun.row
        if (forms.isImpersonal && pronoun != Pronoun.IL) return null
        val reflexive = if (isReflexive) pronoun.reflexive else null

        if (tense == Tense.IMPERATIVE) {
            val index = mapOf(1 to 0, 3 to 1, 4 to 2)[row] ?: return null
            val form = forms.imperative?.get(index) ?: return null
            if (!isReflexive) return Conjugated(form, listOf(form))
            val tail = listOf("-toi", "-nous", "-vous")[index]
            return Conjugated(form + tail, listOf(form + tail, form + tail.replace("-", " ")))
        }

        // Each version is what follows the subject; the first is the one to show.
        val versions: List<String>
        var shown: String? = null
        val auxiliaryTense = tense.auxiliaryTense
        if (auxiliaryTense != null) {
            val auxiliary = VerbForms.make(if (usesEtre) "être" else "avoir").first.simple(auxiliaryTense)!![row]
            val start = join(reflexive, auxiliary)
            if (usesEtre) {
                versions = agreements(forms.pastParticiple, pronoun).map { "$start $it" }
                if (versions.size > 1) {
                    val plural = when (pronoun) { Pronoun.VOUS -> "(s)"; Pronoun.NOUS -> "s"; else -> "" }
                    shown = "$start ${forms.pastParticiple}(e)$plural"
                }
            } else versions = listOf("$start ${forms.pastParticiple}")
        } else if (tense == Tense.NEAR_FUTURE || tense == Tense.RECENT_PAST) {
            val isNear = tense == Tense.NEAR_FUTURE
            val helper = VerbForms.make(if (isNear) "aller" else "venir").first.present[row]
            val ending = join(reflexive, bare)
            versions = listOf(if (isNear) "$helper $ending" else join("$helper de", ending))
        } else {
            val form = forms.simple(tense)?.get(row) ?: return null
            // "je paie" and "je paye" are both correct.
            val other = if (bare.endsWith("ayer")) form.replace(bare.dropLast(3) + "i", bare.dropLast(3) + "y") else form
            versions = listOf(form, other).distinct().map { join(reflexive, it) }
        }

        fun clause(version: String) = join(pronoun.text, version, elides = pronoun == Pronoun.JE)
        fun full(version: String) = if (tense.takesQue) join("que", clause(version)) else clause(version)
        return Conjugated(full(shown ?: versions[0]), versions.map(::full) + (if (tense.takesQue) versions.map(::clause) else emptyList()) + versions)
    }

    /** Every spelling the verb can take, used to tell a slip from a different form. */
    internal val allForms: Set<String> by lazy {
        (Tense.entries.flatMap { forms.simple(it) ?: emptyList() } + (forms.imperative ?: emptyList()) +
            listOfNotNull(bare, forms.pastParticiple, forms.presentParticiple)).toSet()
    }

    internal companion object {
        private fun agreements(m: String, pronoun: Pronoun): List<String> {
            val f = m + "e"
            val ms = if (m.endsWith("s")) m else m + "s"
            val fs = f + "s"
            return when (pronoun) {
                Pronoun.JE, Pronoun.TU -> listOf(m, f)
                Pronoun.IL -> listOf(m)
                Pronoun.ELLE -> listOf(f)
                Pronoun.ON, Pronoun.VOUS -> listOf(m, f, ms, fs)
                Pronoun.NOUS -> listOf(ms, fs)
                Pronoun.ILS -> listOf(ms)
                Pronoun.ELLES -> listOf(fs)
            }
        }

        private val elidable = setOf("je", "me", "te", "se", "que", "de")

        /** Joins two words, turning "je ai" into "j'ai". */
        fun join(first: String?, second: String, elides: Boolean = true): String {
            if (first == null) return second
            // Every verb here that starts with h has a silent one.
            val startsWithVowel = second.isEmpty() || fold(second.take(1)).lowercase() in "aeiouhyœ"
            return if (elides && startsWithVowel && first.pieces(' ').lastOrNull() in elidable) first.dropLast(1) + "'" + second else "$first $second"
        }
    }
}

data class Conjugated(val shown: String, val accepted: List<String>)

/** The building blocks of one verb's forms. */
internal data class VerbForms(
    val present: List<String>,
    val imperfect: List<String>,
    val futureStem: String,
    val subjunctive: List<String>,
    val imperative: List<String>?,
    val pastParticiple: String,
    val presentParticiple: String?,
    val simplePast: List<String>,
    val isImpersonal: Boolean = false,
) {
    fun simple(tense: Tense): List<String>? = when (tense) {
        Tense.PRESENT -> present
        Tense.IMPERFECT -> imperfect
        Tense.FUTURE -> listOf("ai", "as", "a", "ons", "ez", "ont").map { futureStem + it }
        Tense.CONDITIONAL -> listOf("ais", "ais", "ait", "ions", "iez", "aient").map { futureStem + it }
        Tense.SUBJUNCTIVE -> subjunctive
        Tense.SIMPLE_PAST -> simplePast
        else -> null
    }

    fun prefixed(prefix: String) = copy(
        present = present.map { prefix + it }, imperfect = imperfect.map { prefix + it }, futureStem = prefix + futureStem,
        subjunctive = subjunctive.map { prefix + it }, imperative = imperative?.map { prefix + it },
        pastParticiple = prefix + pastParticiple, presentParticiple = presentParticiple?.let { prefix + it },
        simplePast = simplePast.map { prefix + it },
    )

    companion object {
        fun make(verb: String): Pair<VerbForms, Verb.Kind> {
            IrregularVerbs.forms(verb)?.let { return it to Verb.Kind.IRREGULAR }
            val stem = verb.dropLast(2)
            if (verb.endsWith("er")) return regularER(verb, stem) to Verb.Kind.ER
            if (verb.endsWith("ir")) {
                return derive(listOf("is", "is", "it", "issons", "issez", "issent").map { stem + it }, verb, stem + "i", stem, "i") to Verb.Kind.IR
            }
            return derive(listOf("s", "s", if (stem.endsWith("d")) "" else "t", "ons", "ez", "ent").map { stem + it },
                verb.dropLast(1), stem + "u", stem, "i") to Verb.Kind.RE
        }

        private fun regularER(verb: String, stem: String): VerbForms {
            val last = stem.last()
            val before = stem.dropLast(1).lastOrNull()
            val isConsonant = last !in "aeiouyéèêâîôû"
            // The stem when the ending is silent: j'achète, j'appelle, je nettoie.
            var strong = stem
            var futureStem = verb
            if (stem in listOf("appel", "rappel", "jet", "rejet")) {
                strong = stem + last
                futureStem = strong + "er"
            } else if (isConsonant && before == 'e') {
                strong = stem.dropLast(2) + "è" + last
                futureStem = strong + "er"
            } else if (isConsonant && before == 'é') {
                strong = stem.dropLast(2) + "è" + last
            } else if (last == 'y') {
                strong = stem.dropLast(1) + "i"
                futureStem = strong + "er"
            }
            if (stem.endsWith("envoy")) futureStem = stem.dropLast(3) + "verr"
            // Keeps the soft sound before a and o: nous mangeons, nous commençons.
            val soft = when (last) { 'g' -> stem + "e"; 'c' -> stem.dropLast(1) + "ç"; else -> stem }
            return derive(listOf(strong + "e", strong + "es", strong + "e", soft + "ons", stem + "ez", strong + "ent"), futureStem, stem + "é", stem, "a")
        }

        /** Everything that follows from the present tense in the usual way. */
        fun derive(
            present: List<String>, futureStem: String, participle: String, pastStem: String, pastType: String, subjunctive: List<String>? = null,
        ): VerbForms {
            val nous = present[3].dropLast(3)
            val ils = present[5].dropLast(3)
            // Before i, "mange" and "commenç" go back to "mang" and "commenc".
            val beforeI = if (nous.endsWith("ge")) nous.dropLast(1) else nous.replace("ç", "c")
            val imperfect = listOf(nous + "ais", nous + "ais", nous + "ait", beforeI + "ions", beforeI + "iez", nous + "aient")
            val tu = present[1]
            val command = if (tu.endsWith("es") || tu == "vas") tu.dropLast(1) else tu
            val endings = when (pastType) {
                "a" -> listOf("ai", "as", "a", "âmes", "âtes", "èrent")
                "i" -> listOf("is", "is", "it", "îmes", "îtes", "irent")
                "u" -> listOf("us", "us", "ut", "ûmes", "ûtes", "urent")
                else -> listOf("ins", "ins", "int", "înmes", "întes", "inrent")
            }
            val simplePast = endings.map { (if (pastType == "a") nous else pastStem) + it }.toMutableList()
            if (pastType == "a") simplePast[5] = pastStem + "èrent"
            return VerbForms(
                present = present, imperfect = imperfect, futureStem = futureStem,
                subjunctive = subjunctive ?: listOf(ils + "e", ils + "es", ils + "e", imperfect[3], imperfect[4], ils + "ent"),
                imperative = listOf(command, present[3], present[4]),
                pastParticiple = participle, presentParticiple = nous + "ant", simplePast = simplePast,
            )
        }
    }
}

internal object IrregularVerbs {
    /** Verbs that follow another one behind a prefix. */
    private val families = mapOf(
        "devenir" to "venir", "revenir" to "venir", "souvenir" to "venir", "prévenir" to "venir",
        "obtenir" to "tenir", "maintenir" to "tenir", "soutenir" to "tenir", "appartenir" to "tenir",
        "apprendre" to "prendre", "comprendre" to "prendre", "surprendre" to "prendre", "entreprendre" to "prendre",
        "permettre" to "mettre", "promettre" to "mettre", "admettre" to "mettre",
        "découvrir" to "ouvrir", "revoir" to "voir", "relire" to "lire", "décrire" to "écrire",
        "reconnaître" to "connaître", "sourire" to "rire", "poursuivre" to "suivre", "rejoindre" to "joindre",
        "parcourir" to "courir", "survivre" to "vivre", "ressentir" to "sentir",
    )

    /** infinitive | present | future stem | past participle | passé simple stem:type | subjunctive if unusual */
    private val parsed: Map<String, VerbForms> = buildMap {
        for (line in Content.text("irregular_verbs.txt").pieces('\n')) {
            val parts = line.split('|').map { it.trim() }
            val past = parts[4].split(':')
            val forms = VerbForms.derive(parts[1].pieces(' '), parts[2], parts[3], past[0], past[1], parts.getOrNull(5)?.pieces(' '))
            put(parts[0], when (parts[0]) {
                "être" -> forms.copy(
                    imperfect = listOf("étais", "étais", "était", "étions", "étiez", "étaient"),
                    imperative = listOf("sois", "soyons", "soyez"), presentParticiple = "étant")
                "avoir" -> forms.copy(imperative = listOf("aie", "ayons", "ayez"), presentParticiple = "ayant")
                "savoir" -> forms.copy(imperative = listOf("sache", "sachons", "sachez"), presentParticiple = "sachant")
                "vouloir" -> forms.copy(imperative = listOf("veuille", "veuillons", "veuillez"))
                "pouvoir", "devoir", "valoir" -> forms.copy(imperative = null)
                else -> forms
            })
        }
        put("falloir", impersonal("faut", "fallait", "faudr", "faille", "fallu", "fallut"))
        put("pleuvoir", impersonal("pleut", "pleuvait", "pleuvr", "pleuve", "plu", "plut"))
        for ((verb, base) in families) put(verb, getValue(base).prefixed(verb.dropLast(base.length)))
    }

    fun forms(verb: String): VerbForms? = parsed[verb]

    private fun impersonal(present: String, imperfect: String, future: String, subjunctive: String, participle: String, past: String): VerbForms {
        fun all(form: String) = List(6) { form }
        return VerbForms(all(present), all(imperfect), future, all(subjunctive), null, participle, null, all(past), isImpersonal = true)
    }
}
