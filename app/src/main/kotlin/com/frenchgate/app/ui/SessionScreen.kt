package com.frenchgate.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredHeight
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.frenchgate.app.AppModel
import com.frenchgate.app.Speaker
import com.frenchgate.app.art.CastMember
import com.frenchgate.app.art.Mood
import com.frenchgate.app.art.Theme
import com.frenchgate.app.art.ThemePack
import com.frenchgate.app.art.host
import com.frenchgate.core.Alternative
import com.frenchgate.core.AnswerDiff
import com.frenchgate.core.Catalog
import com.frenchgate.core.Example
import com.frenchgate.core.Examples
import com.frenchgate.core.Exercise
import com.frenchgate.core.Language
import com.frenchgate.core.Section
import com.frenchgate.core.Slang
import com.frenchgate.core.Spoken
import com.frenchgate.core.Tense
import com.frenchgate.core.Verb
import com.frenchgate.core.VerbCatalog
import com.frenchgate.core.VerbOptions
import com.frenchgate.core.Verdict
import com.frenchgate.core.alternatives
import com.frenchgate.core.answerToSay
import com.frenchgate.core.cognateKind
import com.frenchgate.core.questionToSay
import com.frenchgate.core.ArticleRule
import com.frenchgate.core.VerbLinks
import com.frenchgate.core.choices
import com.frenchgate.core.completed
import com.frenchgate.core.slang
import com.frenchgate.core.tellsCognateKind
import kotlinx.coroutines.delay

/**
 * An answered exercise, kept on screen while its feedback is read.
 * @property host kept here because the session is gone after its last answer.
 * @property isOwnAnswer the user added this wording themselves, now or earlier.
 */
private data class Answered(
    val exercise: Exercise, val host: CastMember, val typed: String, val verdict: Verdict, val isOwnAnswer: Boolean,
    val tables: List<VerbCatalog.TenseTable>, val showsWholeTense: Boolean,
) {
    /** The right answer nearest to what was typed. */
    val matched = when (verdict) {
        is Verdict.Correct -> verdict.spelling
        is Verdict.Wrong -> verdict.answer
    }

    /** Word by word, when the answer is a sentence and enough of it is right for that to help. */
    val comparison = if (!exercise.isSentence || typed.isEmpty() || isOwnAnswer || verdict is Verdict.Correct && verdict.slips.isEmpty()) null
        else AnswerDiff.compare(typed, matched, exercise.answerLanguage).takeIf { result -> result.answer.count { !it.isDifferent } * 3 >= result.answer.size }

    /** A missed word already shows all its meanings. */
    val alternatives = if (exercise.isSentence || verdict.isCorrect) exercise.alternatives(matched) else emptyList()
}

@Composable
fun SessionScreen(model: AppModel, speaker: Speaker) {
    var typed by rememberSaveable { mutableStateOf("") }
    var answered by remember { mutableStateOf<Answered?>(null) }
    val focus = remember { FocusRequester() }
    val now = answered
    val exercise = now?.exercise ?: model.session?.current
    val listener = rememberListener(model, speaker, isWanted = model.answersBySpeaking)
    val isListening = listener.phase != Listener.Phase.READY
    var heardNothing by remember { mutableStateOf(false) }
    val keyboard = LocalFocusManager.current

    fun readQuestion() {
        if (model.readsAloud) model.session?.current?.questionToSay?.let { speaker.say(it, wasAsked = false) }
    }

    fun submit(text: String) {
        // The session is gone once its last answer is in, so its options are read first.
        val session = model.session ?: return
        val current = session.current ?: return
        if (answered != null) return
        val host = host(model, current)
        val verdict = model.submit(text) ?: return
        val tables = VerbCatalog.tables(current)
        val reference = session.type.verbs.presentReference
        val isOwn = verdict is Verdict.Correct && verdict.spelling in model.ownAnswers(current)
        answered = Answered(current, host, text, verdict, isOwn,
            if (reference == VerbOptions.PresentReference.OFF) emptyList() else tables,
            reference == VerbOptions.PresentReference.ALL_PERSONS && tables.isNotEmpty())
        // A French question has been read already.
        if (model.readsAloud && current.questionToSay == null) speaker.say(current.answerToSay(verdict.takeIf { !isOwn }), wasAsked = false)
    }

    fun check(text: String) {
        if (text.isBlank()) focus.requestFocus() else submit(text)
    }

    /** Only fills in the answer box. Checking it stays up to the user, so being misheard never counts. */
    fun listen(current: Exercise) {
        keyboard.clearFocus()
        heardNothing = false
        listener.listen(hint = null) { heard ->
            val text = Spoken.written(heard.freely, current.accepted)
            if (text.isEmpty()) heardNothing = true else typed = text
        }
    }

    fun next() {
        speaker.stop()
        heardNothing = false
        if (model.session?.current == null) model.closeSession() else {
            answered = null
            typed = ""
            model.continueSession()
            readQuestion()
        }
    }

    LaunchedEffect(Unit) {
        // Only if Android closed the screen while the last answer was on it.
        if (model.session?.current == null) return@LaunchedEffect model.closeSession()
        // The screen finishes opening before it speaks.
        delay(400)
        if (answered == null) readQuestion()
    }
    DisposableEffect(Unit) { onDispose { speaker.stop() } }
    // After the last answer there is nothing left to leave.
    BackHandler { if (model.summary == null) model.leaveSession() else model.closeSession() }

    Page(null, spacing = 24.dp, bar = {
        if (model.summary == null) TextButton("Leave") { model.leaveSession() } else Spacer(Modifier.width(60.dp))
        Box(Modifier.weight(1f), Alignment.Center) {
            val total = model.session?.total ?: model.summary?.total ?: 1
            val done = model.session?.done ?: total
            MascotProgress(done, total, Modifier.size(190.dp, 44.dp).semantics { contentDescription = "$done of $total done" })
        }
        Spacer(Modifier.width(60.dp))
    }, bottom = {
        Column(Modifier.padding(24.dp, 12.dp), Arrangement.spacedBy(8.dp)) {
            if (now != null) {
                GateButton("Continue", onClick = ::next)
                if (model.canOverrule && now.typed.isNotEmpty() && now.exercise.choices.isEmpty()) GateButton("I was right", isOutlined = true) {
                    model.overruleLastMiss()
                    answered = now.copy(isOwnAnswer = true, verdict = Verdict.Correct(now.typed, emptyList()))
                }
            } else {
                if (exercise?.choices.isNullOrEmpty()) GateButton("Check", isEnabled = typed.isNotBlank() && !isListening) { check(typed) }
                GateButton("I don't know", isOutlined = true, isEnabled = !isListening) { submit("") }
            }
        }
    }) {
        if (exercise != null) {
            Question(model, speaker, exercise, now)
            if (exercise.choices.isNotEmpty()) Choices(exercise, now, ::submit)
            else if (now != null) {
                Box(Modifier.fillMaxWidth().panel(if (now.verdict.isCorrect) Theme.good else Theme.bad)) {
                    Text(now.comparison?.typed?.marked(Theme.bad, strikesOut = true) ?: AnnotatedString(now.typed.ifEmpty { " " }), Modifier.testTag("typed"), style = Theme.field, color = Theme.text)
                }
            } else {
                var isFocused by remember { mutableStateOf(false) }
                LaunchedEffect(Unit) { focus.requestFocus() }
                BasicTextField(
                    typed, { text ->
                        model.keepTime()
                        // A keyboard without a "done" key sends a new line instead.
                        if ("\n" in text) check(text.replace("\n", "")) else typed = text
                    },
                    Modifier.fillMaxWidth().focusRequester(focus).onFocusChanged { isFocused = it.isFocused }
                        .panel(if (isFocused) Theme.action else Theme.edge).testTag("answer").semantics { contentDescription = "Your answer" },
                    textStyle = Theme.field.copy(color = Theme.text), cursorBrush = SolidColor(Theme.action), maxLines = 4,
                    keyboardOptions = KeyboardOptions(KeyboardCapitalization.None, autoCorrectEnabled = false, imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions { check(typed) }, enabled = !isListening,
                ) { field ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Box(Modifier.weight(1f)) {
                            if (typed.isEmpty()) Text("Your answer", style = Theme.field, color = Theme.muted)
                            field()
                        }
                        // Large enough to tap, without making the box higher.
                        if (model.answersBySpeaking && exercise.answerLanguage == Language.FRENCH) IconButton(
                            if (isListening) Icons.stop else Icons.microphone, if (isListening) "Stop listening" else "Answer by speaking",
                            { if (isListening) listener.stop() else listen(exercise) }, Modifier.height(28.dp).wrapContentHeight(unbounded = true).testTag("microphone"))
                    }
                }
                if (isListening || heardNothing) Caption(when (listener.phase) {
                    Listener.Phase.READY -> "I heard nothing. Try again, or type it."
                    Listener.Phase.PREPARING -> "Getting ready…"
                    Listener.Phase.LISTENING -> "Listening… Tap the button when you are done."
                }, Modifier.testTag("listening"), align = TextAlign.Center)
            }
        }
        if (now != null) {
            Box {
                Feedback(now, speaker)
                if (now.verdict.isCorrect) StarBurst(now.host, Modifier.size(190.dp, 130.dp).align(Alignment.CenterStart).offset((-65).dp))
            }
            model.changedWord?.let { ChangedWord(model, it) }
            val isChoice = now.exercise.choices.isNotEmpty()
            val verb = VerbLinks.of(now.exercise, now.matched)?.takeIf { it.needsExplaining || isChoice || model.showsVerbLinks }
            if (isChoice && verb != null) VerbLinksPanel(verb)
            ArticleRule.of(now.exercise)?.let { ArticleRulePanel(it) }
            if (now.alternatives.isNotEmpty()) AlternativesPanel(now.alternatives, now.exercise.isSentence)
            ExamplesPanel(Examples.of(now.exercise.id), speaker)
            if (now.showsWholeTense) TensePanel(now.tables.filter { it.isAsked || it.tense == Tense.PRESENT }.sortedByDescending { it.isAsked })
            // Forms and examples are nearer to what was asked, so this comes after them.
            if (!isChoice && verb != null) VerbLinksPanel(verb)
            HostView(now.host, Modifier.size(130.dp), if (now.verdict.isCorrect) Mood.HAPPY else Mood.SAD)
            if (now.tables.isNotEmpty()) EveryTensePanel(now.exercise.id.substringAfterLast('/'), now.tables)
        }
    }
}

@Composable
private fun Question(model: AppModel, speaker: Speaker, exercise: Exercise, answered: Answered?) {
    // An infinitive that is still to be found stays secret.
    val verb = VerbCatalog.verb(exercise.id)?.takeIf { exercise.choices.isEmpty() && (answered != null || it.infinitive in exercise.prompt) }
    val prompt = buildAnnotatedString {
        append(exercise.prompt)
        // The verb's ending in the colour of its group.
        if (verb != null && exercise.prompt.endsWith(verb.infinitive)) addStyle(SpanStyle(verb.color), length - verb.ending.length, length)
        if (model.showsVerbLinks && !exercise.isSentence && exercise.choices.isEmpty())
            VerbLinks.of(exercise, "")?.takeIf { exercise.prompt.endsWith(it.infinitive) }?.inBrackets?.let { appendLinks(it, Theme.body) }
    }
    // The good and the evil host would give the answer away, so they wait until it is in.
    val type = model.session?.type
    val hidesHost = type != null && type.cognateKind(exercise) != null && !type.tellsCognateKind
    Box(Modifier.fillMaxWidth().padding(top = 36.dp), Alignment.TopCenter) {
        Column(Modifier.fillMaxWidth().cornerFrame(72.dp).heightIn(min = 178.dp).padding(30.dp, 24.dp), Arrangement.spacedBy(8.dp, Alignment.CenterVertically), Alignment.CenterHorizontally) {
            Text(exercise.instruction, Modifier.testTag("instruction"), style = Theme.body, color = Theme.muted, textAlign = TextAlign.Center)
            FittingText(prompt, if (exercise.prompt.length > 22) Theme.title else Theme.hero, Theme.text, Modifier.testTag("prompt"))
            exercise.detail?.let { Text(it, Modifier.testTag("detail"), style = Theme.body, color = Theme.muted, textAlign = TextAlign.Center) }
            if (verb != null) Tag("group ${verb.group}" + if (verb.baseKind == Verb.Kind.IRREGULAR) ", irregular" else "", verb.color, Modifier.testTag("verb-group"))
            if (answered == null) exercise.questionToSay?.let { SpeakerButton(speaker, it) }
        }
        // The host watches over the edge while you think.
        if (answered == null && !hidesHost) Column(Modifier.offset(y = (-36).dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.height(40.dp).clipToBounds(), Alignment.TopCenter) {
                HostView(host(model, exercise), Modifier.wrapContentHeight(Alignment.Top, unbounded = true).width(66.dp).requiredHeight(66.dp))
            }
            Box(Modifier.size(104.dp, 2.dp).background(Theme.line, RoundedCornerShape(50)))
        }
    }
}

/** A few buttons instead of a text field. A tap is the answer. */
@Composable
private fun Choices(exercise: Exercise, answered: Answered?, submit: (String) -> Unit) = Row(horizontalArrangement = Arrangement.spacedBy(if (exercise.choices.size > 3) 7.dp else 10.dp)) {
    for (choice in exercise.choices) {
        val isRight = answered != null && choice in exercise.accepted
        val isMissed = answered != null && answered.typed == choice && !isRight
        val color = if (isRight) Theme.good else if (isMissed) Theme.bad else Theme.panel
        Box(
            Modifier.weight(1f).testTag("choice-$choice").alpha(if (answered == null || isRight || isMissed) 1f else 0.4f)
                .clickable(null, null, answered == null, role = Role.Button) { submit(choice) }
                .background(color, PlateShape()).border(1.5.dp, if (isRight || isMissed) Color.Transparent else Theme.line, PlateShape())
                .heightIn(min = 64.dp).padding(horizontal = 6.dp),
            Alignment.Center,
        ) {
            FittingText(AnnotatedString(if (choice == "rien") "nothing" else choice), if (choice == "rien") Theme.heading else Theme.title, if (isRight || isMissed) Theme.onAction else Theme.text)
        }
    }
}

/** In a mixed session, each question brings the host of its own section. */
private fun host(model: AppModel, exercise: Exercise): CastMember {
    val type = model.session?.type
    type?.cognateKind(exercise)?.let { return ThemePack.current.host(it) }
    val section = type?.section ?: Section.MIXED
    return (if (section == Section.MIXED) Catalog.section(exercise.id) ?: Section.MIXED else section).host
}

private val Verb.color get() = listOf(Theme.good, Theme.action, Theme.accent)[group - 1]

/** The sentence with its differing words picked out. Words that are only in another place get a softer colour. */
private fun List<AnswerDiff.Piece>.marked(color: Color, strikesOut: Boolean = false) = buildAnnotatedString {
    for (piece in this@marked) {
        val word = piece.text.trim()
        val style = when (piece.mark) {
            AnswerDiff.Mark.SAME -> SpanStyle()
            AnswerDiff.Mark.MOVED -> SpanStyle(Theme.accent)
            AnswerDiff.Mark.DIFFERENT -> SpanStyle(color, textDecoration = if (strikesOut) TextDecoration.LineThrough else TextDecoration.Underline)
        }
        withStyle(style) { append(word) }
        append(piece.text.drop(word.length))
    }
}

@Composable
private fun Feedback(answered: Answered, speaker: Speaker) {
    val exercise = answered.exercise
    val verdict = answered.verdict
    val edge = if (verdict.isCorrect) Theme.good else Theme.bad
    Row(Modifier.fillMaxWidth().panel(edge.copy(alpha = 0.7f)), Arrangement.spacedBy(8.dp)) {
        Column(Modifier.weight(1f).testTag("feedback").semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite }, Arrangement.spacedBy(6.dp)) {
            @Composable fun answer(text: String) = Text(answered.comparison?.answer?.marked(Theme.good) ?: AnnotatedString(text), style = Theme.title, color = Theme.text)
            @Composable fun remark(text: String) = Text(text, style = Theme.body, color = Theme.muted)
            if (exercise.choices.isNotEmpty()) {
                Label(if (verdict.isCorrect) "Correct" else "Not quite", if (verdict.isCorrect) Icons.right else Icons.wrong, if (verdict.isCorrect) Theme.good else Theme.bad)
                // Of two right answers, the one that was tapped.
                val (before, link, after) = exercise.completed((verdict as? Verdict.Correct)?.spelling)
                Text(buildAnnotatedString {
                    append(before)
                    withStyle(SpanStyle(Theme.good)) { append(link.replace(' ', '\u00A0')) } // "à la" stays on one line.
                    append(after)
                }, style = Theme.title, color = Theme.text)
                if (link.isEmpty()) remark("Nothing goes in between.")
            } else when (verdict) {
                is Verdict.Correct -> {
                    Label(if (answered.isOwnAnswer) "Counted as right" else if (verdict.slips.isEmpty()) "Correct" else "Almost perfect", Icons.right, Theme.good)
                    if (answered.isOwnAnswer) remark("You added this answer, so it is accepted from now on.")
                    if (verdict.slips.isNotEmpty()) {
                        answer(verdict.spelling)
                        remark(verdict.slips.joinToString(" ") { it.explanation(exercise.isSentence) })
                    }
                }
                is Verdict.Wrong -> {
                    Label("Not quite", Icons.wrong, Theme.bad)
                    answer(if (verdict.mistake == Verdict.Mistake.DIFFERENT && !exercise.isSentence) exercise.answer else verdict.answer)
                    val comparison = answered.comparison
                    if (comparison != null && comparison.answer.any { it.mark == AnswerDiff.Mark.MOVED }) Text(
                        if ((comparison.typed + comparison.answer).any { it.isDifferent }) "Words in this colour are right, but belong in another place." else "The right words, but in another order.",
                        style = Theme.body, color = Theme.accent)
                    verdict.mistake.explanation(exercise.isSentence)?.let { remark(it) }
                }
            }
            val slang = exercise.slang(answered.matched)
            if (slang.isNotEmpty()) Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Tag("slang", Theme.accent)
                Text(slang.joinToString { "“$it”" }, style = Theme.body, color = Theme.accent)
            }
            exercise.note?.let { remark(it) }
        }
        // The user's own wording may not be good French, so it is not read back.
        SpeakerButton(speaker, exercise.answerToSay(verdict.takeIf { !answered.isOwnAnswer }))
    }
}

/** Tells that a word is now among the known ones, or no longer, and lets the user undo that. */
@Composable
private fun ChangedWord(model: AppModel, change: AppModel.WordChange) = Column(horizontalAlignment = Alignment.CenterHorizontally) {
    val isKnown = model.marks[change.id]?.isKnown == true
    val text = if (change.becameKnown) if (isKnown) "Added to the words you know." else "It stays in your practice."
    else if (isKnown) "It stays marked as known." else "This was one of the words you know. It's back in your practice now."
    Caption(text, Modifier.testTag("changed-word"), align = TextAlign.Center)
    if (isKnown != change.becameKnown) return@Column
    if (isKnown) TextButton("Keep practising", Modifier.testTag("keep-practising")) { model.removeMark(change.id) } else KeepKnownButton(model, change.id)
}

@Composable
fun KeepKnownButton(model: AppModel, id: String) = TextButton("Keep as known", Modifier.testTag("keep-known")) { model.mark(id, true) }

/** Other right answers, to learn from. */
@Composable
private fun AlternativesPanel(alternatives: List<Alternative>, isSentence: Boolean) =
    Column(Modifier.fillMaxWidth().testTag("alternatives").semantics(mergeDescendants = true) {}.panel(), Arrangement.spacedBy(10.dp)) {
        Text(if (isSentence) "Other ways to say it" else "Also right", style = Theme.heading, color = Theme.muted)
        for (other in alternatives) Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
            val slang = if (isSentence) Slang.ranges(other.text) else emptyList()
            Text(buildAnnotatedString {
                append(other.text)
                for (range in slang) addStyle(SpanStyle(Theme.accent, textDecoration = TextDecoration.Underline), range.first, range.last + 1)
            }, style = Theme.body, color = Theme.text)
            if (slang.isNotEmpty()) Tag("slang", Theme.accent, Modifier.padding(top = 2.dp)) else other.label?.let { Caption(it) }
        }
    }

/** The word just asked, in sentences. */
@Composable
private fun ExamplesPanel(examples: List<Example>, speaker: Speaker) {
    if (examples.isEmpty()) return
    Column(Modifier.fillMaxWidth().panel(), Arrangement.spacedBy(10.dp)) {
        Text("Examples", style = Theme.heading, color = Theme.muted)
        for (example in examples) Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            ExampleText(example, Modifier.weight(1f))
            SpeakerButton(speaker, example.french)
        }
    }
}

/** The whole tense that was asked for, and the présent to compare it with. */
@Composable
private fun TensePanel(tables: List<VerbCatalog.TenseTable>) =
    Column(Modifier.fillMaxWidth().testTag("present-reference").semantics(mergeDescendants = true) {}.panel(), Arrangement.spacedBy(18.dp)) {
        for (table in tables) Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(table.tense.title, style = Theme.heading, color = Theme.muted)
            TenseForms(table)
        }
    }

/** Singular on the left, plural on the right. */
@Composable
private fun TenseForms(table: VerbCatalog.TenseTable) = Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
    for (forms in table.forms.chunked(3)) Column(Modifier.weight(1f), Arrangement.spacedBy(6.dp)) {
        for (form in forms) Text(form.text, style = Theme.body, color = if (form.isAsked) Theme.action else Theme.text, fontWeight = if (form.isAsked) FontWeight.Bold else null)
    }
}

/** The same verb in every tense, for the person just asked about. A tap on a tense shows all its persons. */
@Composable
private fun EveryTensePanel(person: String, tables: List<VerbCatalog.TenseTable>) {
    var opened by remember { mutableStateOf(emptySet<Tense>()) }
    Column(Modifier.fillMaxWidth().testTag("every-tense").panel(), Arrangement.spacedBy(4.dp)) {
        Text("“$person” in every tense", style = Theme.heading, color = Theme.muted)
        Caption("Tap a tense to see everyone.", Modifier.padding(bottom = 4.dp))
        for ((index, table) in tables.withIndex()) {
            if (index > 0) Box(Modifier.fillMaxWidth().height(1.dp).background(Theme.line.copy(alpha = 0.3f)))
            val isOpen = table.tense in opened
            Column(
                Modifier.fillMaxWidth().testTag("every-${table.tense.key}").clickable(null, null, role = Role.Button) { opened = if (isOpen) opened - table.tense else opened + table.tense }
                    .then(if (Motion.isStill) Modifier else Modifier.animateContentSize()).heightIn(min = 40.dp),
                Arrangement.spacedBy(8.dp, Alignment.CenterVertically),
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Caption(table.tense.title, Modifier.alignByBaseline())
                    // The impératif has no "elle", so it shows what it has.
                    if (!isOpen) Text(table.asked?.text ?: table.forms.joinToString { it.text }, Modifier.weight(1f).alignByBaseline(), textAlign = TextAlign.End,
                        style = Theme.body, color = if (table.isAsked) Theme.action else Theme.text, fontWeight = if (table.isAsked) FontWeight.Bold else null)
                }
                if (isOpen) TenseForms(table)
            }
        }
    }
}

private fun Verdict.Slip.explanation(isSentence: Boolean) = when (this) {
    Verdict.Slip.ACCENT -> "Watch the accents."
    Verdict.Slip.TYPO -> if (isSentence) "Check the spelling." else "One letter was off."
    Verdict.Slip.ARTICLE -> "Check the article."
}

private fun Verdict.Mistake.explanation(isSentence: Boolean) = when (this) {
    Verdict.Mistake.ACCENT -> "The accents matter here."
    Verdict.Mistake.ARTICLE -> if (isSentence) "Check the article." else "Right word, but check the article."
    Verdict.Mistake.SPOKEN -> "People say it your way, but written French keeps “ne”. The Relaxed setting accepts it."
    Verdict.Mistake.DIFFERENT -> null
}
