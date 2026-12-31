package com.frenchgate.core

import kotlinx.serialization.Serializable

@Serializable
data class VerbOptions(
    val practice: Set<Practice> = setOf(Practice.CONJUGATIONS),
    /** `null` follows the user's level. A chosen set wins over the level. */
    val tenses: Set<Tense>? = null,
    val kinds: Set<Verb.Kind> = Verb.Kind.entries.toSet(),
    val presentReference: PresentReference = PresentReference.ALL_PERSONS,
) {
    @Serializable
    enum class Practice(val title: String, val level: Level) {
        INFINITIVES("Infinitives", Level.A1), PAST_PARTICIPLES("Past participles", Level.A2),
        PRESENT_PARTICIPLES("Present participles", Level.B1), CONJUGATIONS("Conjugations", Level.A1),
        LINKS(VerbLinks.INSTRUCTION, Level.A1),
    }

    /** How much of the verb to show once a conjugation has been answered. */
    @Serializable
    enum class PresentReference(val title: String) { ALL_PERSONS("All persons"), SAME_PERSON("Same person"), OFF("Off") }

    fun activeTenses(level: Level): List<Tense> = Tense.entries.filter { tenses?.contains(it) ?: (it.level <= level) }
}

object VerbCatalog {
    /** `*` marks verbs that use être in compound tenses. Reflexive verbs always do. */
    val verbs: List<Verb> = run {
        var level = Level.A1
        val seen = mutableMapOf<Level, StringBuilder>()
        for (line in Content.text("verbs.txt").pieces('\n')) {
            if (line.startsWith("# ")) level = ContentParser.level(line.drop(2)) else seen.getOrPut(level) { StringBuilder() }.appendLine(line)
        }
        seen.flatMap { (level, text) ->
            PasteParser.parse(text.toString()).mapNotNull { it.word }.map {
                val name = it.french[0]
                Verb(name.replace("*", ""), it.english, level, name.endsWith("*"))
            }
        }
    }

    private val byInfinitive = verbs.associateBy { it.infinitive }

    /** The verb a question is about, or `null` for anything but a verb question. */
    fun verb(exerciseID: String): Verb? {
        val parts = exerciseID.pieces('/')
        return if (parts.size >= 3 && parts[0] == "verb") byInfinitive[parts[1]] else null
    }

    /** Forms that differ from `matched` only in their last word: "je suis allée" for "je suis allé", or "je paye" for "je paie". */
    internal fun otherForms(matched: String, exercise: Exercise): List<Alternative> {
        val verb = verb(exercise.id) ?: return emptyList()
        val pronoun = Pronoun.entries.firstOrNull { it.text == exercise.id.substringAfterLast('/') } ?: return emptyList()
        fun split(text: String) = text.lastIndexOf(' ').let { text.take(it + 1) to text.drop(it + 1) }
        val (start, last) = split(matched)
        val forms = Verb.agreements(verb.forms.pastParticiple, pronoun)
        val labels = when (pronoun) {
            Pronoun.JE -> listOf("if you are a man", "if you are a woman")
            Pronoun.TU -> listOf("to a man", "to a woman")
            Pronoun.NOUS -> listOf("if there is a man among you", "if you are all women")
            Pronoun.VOUS -> listOf("to a man", "to a woman", "to several people", "to several women")
            Pronoun.ON -> listOf(null, null, "when on means we", "when on means we, all women")
            Pronoun.IL, Pronoun.ELLE, Pronoun.ILS, Pronoun.ELLES -> listOf(null)
        }
        val agrees = verb.usesEtre && last in forms
        return exercise.accepted.map(::split).filter { it.first == start && it.second != last && !last.endsWith("'" + it.second) }
            .map { (_, other) -> Alternative(start + other, if (agrees) labels.getOrNull(forms.indexOf(other)) else null) }
            .filter { !agrees || it.label != null }
    }

    /** How many verbs these options draw on. */
    fun verbCount(options: VerbOptions, level: Level) = verbs.count { it.level <= level && it.belongs(options.kinds) }

    /** Read from the id, because there are far too many conjugations to list them all. */
    internal fun skills(exerciseID: String): List<String> {
        val parts = exerciseID.pieces('/')
        if (parts.getOrNull(2) == "link") return listOf(VerbLinks.SKILL)
        val verb = parts.getOrNull(1)?.let { byInfinitive[it] }
        if (parts.size < 3 || verb == null) return emptyList()
        return when (parts[2]) {
            "meaning" -> listOf("Verb meanings")
            "past-participle" -> listOf("Past participles", verb.kind.skill)
            "present-participle" -> listOf("Present participles", verb.kind.skill)
            else -> {
                val tense = Tense.of(parts[2]) ?: return emptyList()
                val choosesEtre = tense.auxiliaryTense != null && verb.usesEtre && !verb.isReflexive
                listOf(tense.title, verb.kind.skill) + (if (choosesEtre) listOf("Verbs with être") else emptyList())
            }
        }
    }

    /** @property isAsked the person the question asked for. */
    data class Form(val text: String, val isAsked: Boolean)

    /**
     * @property forms singular then plural. The impératif has three, and a verb like "falloir" has one.
     * @property isAsked the tense the question asked for.
     */
    data class TenseTable(val tense: Tense, val forms: List<Form>, val isAsked: Boolean) {
        val asked get() = forms.firstOrNull { it.isAsked }
        val isImperative get() = tense == Tense.IMPERATIVE
    }

    /** The verb of a conjugation exercise in every tense, in the order they are learned. Empty for other exercises. */
    fun tables(exercise: Exercise): List<TenseTable> {
        val parts = exercise.id.pieces('/')
        if (parts.size != 4 || parts[0] != "verb") return emptyList()
        val askedTense = Tense.of(parts[2]) ?: return emptyList()
        val asked = Pronoun.entries.firstOrNull { it.text == parts[3] } ?: return emptyList()
        val verb = byInfinitive[parts[1]] ?: return emptyList()
        return Tense.entries.mapNotNull { tense ->
            val forms = listOf(Pronoun.JE, Pronoun.TU, Pronoun.IL, Pronoun.NOUS, Pronoun.VOUS, Pronoun.ILS).mapNotNull { usual ->
                val isAsked = usual.row == asked.row
                verb.conjugate(tense, if (isAsked) asked else usual)?.let { Form(it.shown, isAsked) }
            }
            if (forms.isEmpty()) null else TenseTable(tense, forms, tense == askedTense)
        }
    }

    /** Asked more often than other verbs at every level, because so much else is built on them. */
    private val essential = setOf("être", "avoir", "aller", "faire")
    /** Next to 1 for all other verbs, so about one new question in seven. */
    internal const val ESSENTIAL_SHARE = 0.17
    internal fun isEssential(entry: Entry) = "/link/" !in entry.id && verb(entry.id)?.infinitive in essential

    private val common = setOf("pouvoir", "vouloir", "devoir", "savoir", "venir", "prendre", "dire", "voir", "mettre")

    /** How much likelier a new question about this verb is than one about any other verb of its level. */
    internal fun weight(verb: Verb) = if (verb.infinitive in common) 4.0 else 1.0

    /**
     * @param level decides which tenses there are.
     * @param limit the level of the hardest verbs.
     */
    internal fun entries(options: VerbOptions, level: Level, limit: Level = level): List<Entry> {
        val tenses = options.activeTenses(level)
        val links = if (VerbOptions.Practice.LINKS in options.practice) VerbLinks.entries(options.kinds, limit) else emptyList()
        return verbs.filter { it.level <= limit && it.belongs(options.kinds) }.flatMap { verb ->
            buildList {
                if (VerbOptions.Practice.INFINITIVES in options.practice) add(infinitive(verb))
                if (VerbOptions.Practice.PAST_PARTICIPLES in options.practice) add(participle(verb, "past", verb.pastParticiple, Level.A2))
                val present = verb.presentParticiple
                if (VerbOptions.Practice.PRESENT_PARTICIPLES in options.practice && present != null) add(participle(verb, "present", present, Level.B1))
                if (VerbOptions.Practice.CONJUGATIONS in options.practice) for (tense in tenses) addAll(conjugations(verb, tense, options.tenses != null))
            }
        } + links
    }

    internal fun infinitive(verb: Verb): Entry {
        val id = "verb/${verb.infinitive}/meaning"
        return Entry(id, Section.VERBS, "Infinitives", verb.level, Entry.Content.Translation(listOf(verb.infinitive), verb.english, false), skills = skills(id))
    }

    private fun participle(verb: Verb, name: String, form: String, level: Level): Entry {
        val id = "verb/${verb.infinitive}/$name-participle"
        // A participle on its own is given without the reflexive pronoun: lavé, not "se lavé".
        val shown = if (name == "present" && verb.isReflexive) Verb.join("se", form) else form
        return Entry(id, Section.VERBS, "${name.firstUpper()} participles", maxOf(verb.level, level), Entry.Content.Drill(Exercise(
            id = id, instruction = "Give the $name participle", prompt = verb.infinitive, detail = verb.english.joinToString(" / "),
            answer = shown, accepted = listOf(shown, form).distinct(), answerLanguage = Language.FRENCH, precision = precision(form, verb),
        )), skills = skills(id))
    }

    private fun conjugations(verb: Verb, tense: Tense, tenseIsChosen: Boolean): List<Entry> {
        // Il and elle only differ when the participle agrees. Otherwise pick one per verb and tense, for variety.
        val agrees = tense.auxiliaryTense != null && verb.usesEtre
        val pick = (verb.infinitive + tense.key).sumOf { it.code }
        val third = if (agrees) listOf(Pronoun.IL, Pronoun.ELLE, Pronoun.ILS, Pronoun.ELLES)
        else listOf(listOf(Pronoun.IL, Pronoun.ELLE, Pronoun.ON)[pick % 3], listOf(Pronoun.ILS, Pronoun.ELLES)[pick % 2])
        val pronouns = if (verb.forms.isImpersonal) listOf(Pronoun.IL) else listOf(Pronoun.JE, Pronoun.TU, Pronoun.NOUS, Pronoun.VOUS) + third

        return pronouns.mapNotNull { pronoun ->
            val form = verb.conjugate(tense, pronoun) ?: return@mapNotNull null
            val id = "verb/${verb.infinitive}/${tense.key}/${pronoun.text}"
            Entry(id, Section.VERBS, tense.title, if (tenseIsChosen) verb.level else maxOf(verb.level, tense.level), Entry.Content.Drill(Exercise(
                id = id, instruction = tense.title, prompt = "${pronoun.text} + ${verb.infinitive}", detail = verb.english.joinToString(" / "),
                answer = form.shown, accepted = form.accepted, answerLanguage = Language.FRENCH, precision = precision(form.accepted.last(), verb),
            )), skills = skills(id))
        }
    }

    private fun precision(answer: String, verb: Verb): Exercise.Precision {
        val last = answer.pieces(' ', '\'').lastOrNull() ?: answer
        val plain = fold(last)
        return if (plain != last && plain in verb.allForms) Exercise.Precision.ACCENTS else Exercise.Precision.FORM
    }
}
