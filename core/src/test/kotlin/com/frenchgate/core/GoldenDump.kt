package com.frenchgate.core

import java.util.Locale

/**
 * Writes out everything the app knows and decides, in the same words as the iPhone app does,
 * so that the two can be compared line by line. See PLAN.md.
 */
object GoldenDump {
    fun write(line: (String) -> Unit) {
        fun l(a: Collection<String>) = a.joinToString("¦")
        fun p(vararg parts: String) = line(parts.joinToString("|"))
        fun isParticiple(id: String) = id.endsWith("participle")
        fun name(l: Language) = l.name.lowercase()
        fun ex(e: Exercise) = listOf(
            e.id, e.instruction, e.prompt, e.detail ?: "-", if (isParticiple(e.id)) "~" else e.answer,
            l(if (isParticiple(e.id)) e.accepted.sorted() else e.accepted), name(e.answerLanguage), e.note ?: "-", e.precision.name.lowercase(), "${e.isSentence}").joinToString("|")
        fun v(v: Verdict) = when (v) {
            is Verdict.Correct -> "ok ${v.spelling} ${v.slips.joinToString(",") { it.name.lowercase() }}"
            is Verdict.Wrong -> "no ${v.answer} ${v.mistake.name.lowercase()}"
        }
        fun pieces(x: List<AnswerDiff.Piece>) = x.joinToString("¦") { listOf("", "~", "*")[it.mark.ordinal] + it.text }

        val entries = Section.withContent.flatMap(Catalog::builtIn)
        for (level in Catalog.levels) for (section in Section.withContent) p("topics", section.key, level.name, l(Catalog.topics(section, level)))
        val all = VerbOptions(VerbOptions.Practice.entries.toSet(), Tense.entries.toSet())
        val verbEntries = VerbCatalog.entries(all, Level.C1)
        // The iPhone's order of verb groups in this list.
        val kinds = listOf(Verb.Kind.ER, Verb.Kind.IR, Verb.Kind.RE, Verb.Kind.IRREGULAR, Verb.Kind.REFLEXIVE)
        for (level in Catalog.levels) {
            p("verbs", level.name, "${VerbCatalog.entries(VerbOptions(), level).size}")
            for (kind in kinds) p("kind", kind.title, "${VerbCatalog.verbCount(VerbOptions(kinds = setOf(kind)), level)}")
            p("kind", "er+", "${VerbCatalog.verbCount(VerbOptions(kinds = setOf(Verb.Kind.ER, Verb.Kind.REFLEXIVE)), level)}")
        }
        for (e in entries + verbEntries) {
            p("entry", e.id, e.section.key, e.topic, e.level!!.name, l(e.skills), e.strand, e.hint ?: "-", ex(e.exercise(true)), ex(e.exercise(false)))
            p("by", l(Catalog.skills(e.id)), Catalog.section(e.id)?.key ?: "-", when (Catalog.cognateKind(e.id)) { CognateKind.COGNATE -> "cognate"; CognateKind.FALSE_FRIEND -> "falseFriend"; null -> "-" })
        }
        p("know", l(Catalog.wordsToKnow.map { it.id })); p("sort", l(Catalog.wordsToSort.map { it.id })); p("words", l(Catalog.words.map { it.id }))
        for (verb in VerbCatalog.verbs) {
            p("verb", verb.infinitive, verb.kind.title, "${verb.group}", verb.ending, l(verb.allForms.sorted()))
            for (tense in Tense.entries) for (pronoun in Pronoun.entries) verb.conjugate(tense, pronoun)?.let { p("conj", tense.title, pronoun.text, it.shown, l(it.accepted)) }
        }
        for (e in verbEntries.filterIndexed { index, _ -> index % 7 == 0 }) {
            for (t in VerbCatalog.tables(e.exercise(true))) p("table", t.tense.title, "${t.isAsked}", l(t.forms.map { (if (it.isAsked) "*" else "") + it.text }))
        }
        // Answers with something changed in them, always in the same way.
        fun changed(s: String, n: Int): List<String> {
            val i = n % s.length
            val w = s.pieces(' ')
            val j = n % w.size
            return listOf(
                s, fold(s), s.uppercase(), s.removeRange(i, i + 1), if (i + 1 < s.length) s.take(i) + s[i + 1] + s[i] + s.drop(i + 2) else s,
                s.replaceRange(i, i + 1, "o"), w.filterIndexed { index, _ -> index != j }.joinToString(" "), w.mapIndexed { index, word -> if (index == j) word + "s" else word }.joinToString(" "),
                s.replace("'", "\u2019").replace("-", " "), "  $s !", "")
        }
        var n = 0
        for (e in entries + verbEntries.filterIndexed { index, _ -> index % 5 == 0 }) for (toFrench in listOf(true, false)) {
            val x = e.exercise(toFrench)
            n++
            val variants = x.variants
            if (x.isTranslatedSentence) p("variants", x.id, variants.joinToString("¦") { "${it.style.ordinal}${it.text}" })
            p("say", x.questionToSay ?: "-", if (isParticiple(e.id)) "~" else x.answerToSay(), l(x.slang(x.accepted[0])))
            for (m in listOf(variants[0], variants[n % variants.size])) p("alt", m.text, x.alternatives(m.text).joinToString("¦") { "${it.text}(${it.label ?: ""})" })
            val base = variants[(n * 3) % variants.size].text
            if (isParticiple(e.id)) continue
            changed(base, n * 7).forEachIndexed { k, typed ->
                val strictness = CheckingRules.Strictness.entries[(n + k) % 3]
                val type = SessionType(checking = CheckingRules(requireArticle = (n + k) % 4 != 0).with(strictness))
                val verdict = Session(type, 1, listOf(x), 0).submit(typed, if (k == 3 && n % 10 == 0) Catalog.words else emptyList(), now = 0)!!.second
                p("check", strictness.name.lowercase(), typed, v(verdict))
                if (x.isSentence && verdict is Verdict.Wrong) AnswerDiff.compare(typed, verdict.answer, x.answerLanguage).let { p("diff", pieces(it.typed), pieces(it.answer)) }
            }
        }
        val paste = "le chien = dog / hound\n\nchat\nle chien=dog\n= cat\nx = \na=b=c\r\nl’eau = water\nL'EAU = the water\n / = b\nun (note) = one"
        for (line in PasteParser.parse(paste)) p("paste", "${line.number}", line.text, l(line.french), l(line.english), when (line.problem) {
            null -> "-"
            PasteParser.Problem.MISSING_EQUALS -> "missingEquals"
            PasteParser.Problem.TOO_MANY_EQUALS -> "tooManyEquals"
            PasteParser.Problem.MISSING_FRENCH -> "missingFrench"
            PasteParser.Problem.MISSING_ENGLISH -> "missingEnglish"
            PasteParser.Problem.DUPLICATE -> "duplicate"
        })
        val everything = entries + verbEntries
        val answers = List(4000) { AnswerRecord(everything[(it * 7919) % everything.size].id, it * SECOND, (it * it) % 7 < 3) }
        for (s in SkillReport(answers).scores.values.sortedBy { it.skill }) p("skill", s.skill, String.format(Locale.ROOT, "%.9f", s.score), "${s.answers}", s.standing.name.lowercase())
        for (k in 1..7) for (count in listOf(5, 20, 60, 200)) {
            val marks = buildMap { for (i in 0 until count) put(Catalog.wordsToSort[(i * 37 * k) % Catalog.wordsToSort.size].id, WordMark(i % k != 0, i * SECOND)) }
            for (level in Catalog.levels) p("level", level.name, WordSorter.level(level, marks).name)
        }
    }
}
