package com.frenchgate.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.frenchgate.app.AppModel
import com.frenchgate.app.art.Theme
import com.frenchgate.app.art.ThemePack
import com.frenchgate.core.Catalog
import com.frenchgate.core.CheckingRules
import com.frenchgate.core.Level
import com.frenchgate.core.Section
import com.frenchgate.core.SessionType
import com.frenchgate.core.Tense
import com.frenchgate.core.Verb
import com.frenchgate.core.VerbCatalog
import com.frenchgate.core.VerbOptions
import com.frenchgate.core.json

/** One section's saved sessions. */
@Composable
fun SectionScreen(model: AppModel, section: Section, open: (Screen) -> Unit, back: () -> Unit) = Page(back) {
    val greeting = ThemePack.current.host(section)
    Column(Modifier.fillMaxWidth().cornerFrame(56.dp).padding(24.dp, 18.dp), Arrangement.spacedBy(10.dp), Alignment.CenterHorizontally) {
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
            SectionHostView(section, Modifier.size(112.dp))
            Column(Modifier.weight(1f), Arrangement.spacedBy(4.dp)) {
                FittingText(AnnotatedString(section.title), Theme.hero.takeIf { section.title.length < 16 } ?: Theme.title, Theme.text, Modifier.semantics { heading() }, align = TextAlign.Start)
                Text("Level ${model.level}", style = Theme.body, color = Theme.muted)
            }
        }
        Column(Modifier.semantics(mergeDescendants = true) {}, Arrangement.spacedBy(2.dp), Alignment.CenterHorizontally) {
            Text("« ${greeting.french} »", style = Theme.body.copy(fontStyle = FontStyle.Italic), color = Theme.action, textAlign = TextAlign.Center)
            Caption(greeting.english, align = TextAlign.Center)
        }
    }
    if (section == Section.GRAMMAR) LinkRow("De or du, à or au?", "The rules, with examples", Modifier.testTag("article-guide")) { open(Screen.ArticleGuide) }
    for (type in model.types(section)) SessionRow(model, type) { open(Screen.Editor(type)) }
    GateButton("New exercise", isOutlined = true) {
        open(Screen.Editor(SessionType(name = "", section = section,
            direction = if (section == Section.COGNATES) SessionType.Direction.FRENCH_TO_ENGLISH else SessionType.Direction.ENGLISH_TO_FRENCH)))
    }
}

@Composable
private fun SessionRow(model: AppModel, type: SessionType, edit: () -> Unit) {
    val resumes = model.canResume(type)
    Row(Modifier.fillMaxWidth().panel(if (resumes) Theme.action else Theme.edge), verticalAlignment = Alignment.CenterVertically) {
        Row(Modifier.weight(1f).testTag("session-${type.name}").clickable(null, null, role = Role.Button) { model.startSession(type) },
            Arrangement.spacedBy(14.dp), Alignment.CenterVertically) {
            // The shield carries the length; practice shields are plain.
            Box(Modifier.size(40.dp, 48.dp).background(if (type.unlocksApps) Theme.accent else Color.Transparent, ShieldShape).border(1.5.dp, Theme.accent, ShieldShape)
                .padding(bottom = 6.dp).semantics { contentDescription = "${type.wordCount} questions" }, Alignment.Center) {
                Text("${type.wordCount}", style = Theme.heading, color = if (type.unlocksApps) Theme.onAction else Theme.accent)
            }
            Column(Modifier.weight(1f), Arrangement.spacedBy(2.dp)) {
                Text(type.name, style = Theme.heading, color = Theme.text)
                Caption(details(model, type))
            }
            Text(if (resumes) "Resume" else "Start", style = Theme.heading, color = Theme.action)
        }
        IconButton(Icons.options, "Edit ${type.name}", edit, color = Theme.muted)
    }
}

private fun details(model: AppModel, type: SessionType): String {
    val parts = mutableListOf<String>()
    val topics = type.topics
    if (type.section == Section.VERBS) {
        if (VerbOptions.Practice.CONJUGATIONS in type.verbs.practice) {
            val tenses = type.verbs.activeTenses(model.level)
            parts += if (tenses.size == 1) tenses[0].title else "${tenses.size} tenses"
        }
        groups(type.verbs.kinds)?.let(parts::add)
    } else if (topics != null) parts += topics.singleOrNull() ?: "${topics.size} topics"
    if (model.blockingOn) parts += if (type.unlocksApps) "unlocks ${type.unlockMinutes} min" else "practice only"
    return if (parts.isEmpty()) "${type.wordCount} questions" else parts.joinToString(" · ")
}

/** Named only when some verbs are left out. */
private fun groups(kinds: Set<Verb.Kind>): String? {
    if ((Verb.Kind.entries - kinds - Verb.Kind.REFLEXIVE).isEmpty()) return null
    if (kinds == setOf(Verb.Kind.REFLEXIVE)) return "reflexive"
    val numbers = kinds.mapNotNull { it.group }.distinct().sorted()
    return if (numbers.isEmpty()) null else (if (numbers.size == 1) "group " else "groups ") + numbers.joinToString(" and ")
}

/** Every option of one saved session. */
@Composable
fun SessionEditor(model: AppModel, original: SessionType, close: () -> Unit) {
    val saver = Saver<SessionType, String>({ json.encodeToString(it) }, { json.decodeFromString(it) })
    var type by rememberSaveable(stateSaver = saver) { mutableStateOf(original) }
    var isDeleting by remember { mutableStateOf(false) }
    val isNew = model.sessionTypes.none { it.id == type.id }
    val available = remember(type, model.level) { model.exerciseCount(type) }
    Page(close, spacing = 14.dp, bar = {
        TextButton("Save", isEnabled = available > 0 && type.name.isNotBlank()) {
            model.saveType(type.copy(name = type.name.trim()).tidied())
            close()
        }
    }) {
        PageTitle(if (isNew) "New exercise" else "Edit exercise")
        FormGroup(
            footer = if (available == 0) "Nothing matches these choices at level ${model.level}." else "$available questions to draw from at level ${model.level}.",
            footerIsBad = available == 0,
        ) {
            BasicTextField(type.name, { type = type.copy(name = it) }, Modifier.fillMaxWidth().padding(vertical = 14.dp).testTag("name"), singleLine = true,
                textStyle = Theme.body.copy(color = Theme.text), cursorBrush = SolidColor(Theme.action),
                keyboardOptions = KeyboardOptions(KeyboardCapitalization.Sentences)) { field ->
                if (type.name.isEmpty()) Text("Name", style = Theme.body, color = Theme.muted)
                field()
            }
            StepperRow("Questions: ${type.wordCount}", type.wordCount, SessionType.wordCountRange) { type = type.copy(wordCount = it) }
            ChoiceRow("Lean towards", type.focus, SessionType.Focus.entries.map { it to it.title }) { type = type.copy(focus = it) }
        }
        if (type.section == Section.MIXED) FormGroup("Sections to combine") {
            for (section in Section.withContent) ToggleRow(section.title, section in type.mixedSections) { type = type.copy(mixedSections = type.mixedSections.with(section, it)) }
        }
        if (type.section == Section.VERBS || type.section == Section.MIXED && Section.VERBS in type.mixedSections) {
            VerbControls(type.verbs, model.level) { type = type.copy(verbs = it) }
        } else if (type.section != Section.MIXED) FormGroup("Topics") {
            val names = Catalog.topics(type.section, model.level)
            val chosen = type.topics
            ToggleRow("All topics", chosen == null) { type = type.copy(topics = if (it) null else names.toSet()) }
            if (chosen != null) for (name in names) ToggleRow(name, name in chosen) { type = type.copy(topics = chosen.with(name, it)) }
        }
        FormGroup("Answers", "${type.checking.strictness.explanation} Verb and grammar forms must always be exact.") {
            ChoiceRow("Checking", type.checking.strictness, CheckingRules.Strictness.entries.map { it to it.title }, Modifier.testTag("strictness")) { type = type.copy(checking = type.checking.with(it)) }
            ChoiceRow("Translate", type.direction, listOf(
                SessionType.Direction.ENGLISH_TO_FRENCH to "Into French", SessionType.Direction.FRENCH_TO_ENGLISH to "Into English", SessionType.Direction.MIXED to "Both ways",
            )) { type = type.copy(direction = it) }
            ToggleRow("Articles must be right", type.checking.requireArticle) { type = type.copy(checking = type.checking.copy(requireArticle = it)) }
            ToggleRow("Repeat misses until right", type.repeatMissedWords) { type = type.copy(repeatMissedWords = it) }
        }
        FormGroup("Unlocking") {
            ToggleRow("Unlocks ${model.blocked.names}", type.unlocksApps) { type = type.copy(unlocksApps = it) }
            if (type.unlocksApps) StepperRow("For ${type.unlockMinutes} minutes", type.unlockMinutes, SessionType.unlockMinutesRange, 5) { type = type.copy(unlockMinutes = it) }
        }
        if (!isNew) GateButton("Delete exercise", isOutlined = true) { isDeleting = true }
    }
    if (isDeleting) AlertDialog(
        { isDeleting = false }, containerColor = Theme.panel,
        title = { Text("Delete ${type.name}?", style = Theme.heading, color = Theme.text) },
        text = { Text("What you have learned is kept.", style = Theme.body, color = Theme.muted) },
        confirmButton = { TextButton("Delete") { model.deleteType(type.id); isDeleting = false; close() } },
        dismissButton = { TextButton("Cancel") { isDeleting = false } },
    )
}

@Composable
private fun VerbControls(verbs: VerbOptions, level: Level, change: (VerbOptions) -> Unit) {
    FormGroup("What to practise") {
        for (practice in VerbOptions.Practice.entries) ToggleRow(practice.title, practice in verbs.practice) { change(verbs.copy(practice = verbs.practice.with(practice, it))) }
    }
    val count = VerbCatalog.verbCount(verbs, level)
    FormGroup("Verb groups", "$count ${if (count == 1) "verb" else "verbs"} at level $level. Reflexive verbs come from the groups you choose, or from all of them if you choose nothing else.") {
        for (kind in listOf(Verb.Kind.ER, Verb.Kind.IR, Verb.Kind.IRREGULAR, Verb.Kind.RE, Verb.Kind.REFLEXIVE)) {
            ToggleRow(kind.groupName, kind in verbs.kinds, Modifier.testTag("kind-${kind.name}"), kind.examples) { change(verbs.copy(kinds = verbs.kinds.with(kind, it))) }
        }
    }
    if (VerbOptions.Practice.CONJUGATIONS !in verbs.practice) return
    val chosen = verbs.tenses
    FormGroup("Tenses", if (chosen == null) verbs.activeTenses(level).joinToString { it.title } else null) {
        ToggleRow("Match my level ($level)", chosen == null) { change(verbs.copy(tenses = if (it) null else verbs.activeTenses(level).toSet())) }
        if (chosen != null) for (tense in Tense.entries) {
            ToggleRow(tense.title, tense in chosen, Modifier.testTag("tense-${tense.key}"), "${tense.level} · ${tense.example}") { change(verbs.copy(tenses = chosen.with(tense, it))) }
        }
    }
    FormGroup("After each answer", when (verbs.presentReference) {
        VerbOptions.PresentReference.ALL_PERSONS -> "The whole tense next to the présent, then every other tense."
        VerbOptions.PresentReference.SAME_PERSON -> "Every tense, for the person you were asked about."
        VerbOptions.PresentReference.OFF -> null
    }) {
        ChoiceRow("Show conjugations", verbs.presentReference, VerbOptions.PresentReference.entries.map { it to it.title }) { change(verbs.copy(presentReference = it)) }
    }
}

private fun <T> Set<T>.with(element: T, isIn: Boolean) = if (isIn) this + element else this - element

private val CheckingRules.Strictness.explanation
    get() = when (this) {
        CheckingRules.Strictness.RELAXED -> "Small typos and missing accents are forgiven, and so is casual French such as “J'aime pas”."
        CheckingRules.Strictness.NORMAL -> "Missing accents are forgiven, and so is a small typo in a sentence. Both are pointed out."
        CheckingRules.Strictness.STRICT -> "Spelling and accents must be right. Any correct wording still counts."
    }
