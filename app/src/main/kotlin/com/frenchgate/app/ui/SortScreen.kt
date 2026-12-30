package com.frenchgate.app.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import com.frenchgate.app.AppModel
import com.frenchgate.app.Speaker
import com.frenchgate.app.art.Theme
import com.frenchgate.core.Catalog
import com.frenchgate.core.Entry
import com.frenchgate.core.Examples
import com.frenchgate.core.KnownWordTest
import com.frenchgate.core.Language
import com.frenchgate.core.LearningWords
import com.frenchgate.core.Level
import com.frenchgate.core.PracticeActivity
import com.frenchgate.core.SessionType
import com.frenchgate.core.WordKind
import com.frenchgate.core.WordList
import com.frenchgate.core.facts
import com.frenchgate.core.wordKind
import kotlin.math.abs
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/** Moves a card with the finger, and off the screen once the user has decided. */
private class Swipe(private val scope: CoroutineScope, private val moves: Boolean) {
    /** In dp. */
    val offset = Animatable(Offset.Zero, Offset.VectorConverter)
    var isLeaving by mutableStateOf(false)
        private set

    fun leave(isRight: Boolean, then: () -> Unit) {
        if (isLeaving) return
        isLeaving = true
        scope.launch {
            offset.animateTo(Offset(if (isRight) 600f else -600f, offset.value.y), if (moves) tween(200) else snap())
            then()
            offset.snapTo(Offset.Zero)
            isLeaving = false
        }
    }

    fun drag(change: Offset) {
        if (!isLeaving) scope.launch { offset.snapTo(offset.value + change) }
    }

    fun drop(speed: Float, decide: (Boolean) -> Unit) {
        // A quick flick counts too, as long as it is clearly sideways.
        val far = offset.value.x
        val end = if (abs(far + speed * 0.2f) > abs(far)) far + speed * 0.2f else far
        if (abs(end) > 130 && abs(far) > 30 && end * far > 0) decide(end > 0)
        else if (!isLeaving) scope.launch { offset.animateTo(Offset.Zero, if (moves) spring(0.8f, 400f) else snap()) }
    }
}

@Composable
private fun rememberSwipe(): Swipe {
    val scope = rememberCoroutineScope()
    val moves = isMoving()
    return remember(moves) { Swipe(scope, moves) }
}

/** Reads each new word aloud, measures the time, and brings everything up to date at the end. */
@Composable
private fun ReadAloud(word: Entry?, model: AppModel, speaker: Speaker) {
    LaunchedEffect(word?.id) {
        model.keepTime()
        word?.let { if (model.readsAloud) speaker.say(it.answers(Language.FRENCH)[0], wasAsked = false) }
    }
    DisposableEffect(Unit) {
        model.startTiming(PracticeActivity.SORTING)
        onDispose {
            speaker.stop()
            model.stopSorting()
            model.refresh()
        }
    }
}

/** Swipe right on words you know and left on words you don't. */
@Composable
fun SortScreen(model: AppModel, speaker: Speaker, open: (Screen) -> Unit, back: () -> Unit) {
    var word by remember { mutableStateOf(model.nextWordToSort()) }
    var history by remember { mutableStateOf(emptyList<Pair<Entry, Boolean>>()) }
    var levelChange by remember { mutableStateOf<String?>(null) }
    val swipe = rememberSwipe()
    ReadAloud(word, model, speaker)

    fun sort(isKnown: Boolean) {
        val sorted = word ?: return
        swipe.leave(isKnown) {
            val before = model.sortLevel
            model.mark(sorted.id, isKnown)
            history = history + (sorted to isKnown)
            val after = model.sortLevel
            if (after != before) levelChange = if (after > before) "You know most of these, so here come $after words too" else "Back to $after words"
            else if (history.size % 4 == 0) levelChange = null
            word = model.nextWordToSort()
        }
    }

    model.finishedLevel?.let { FinishedLevel(it, open) { model.finishedLevel = null } }
    Page(back, scrolls = false, bar = {
        IconButton(Icons.undo, "Undo", {
            val (last) = history.last()
            history = history.dropLast(1)
            model.removeMark(last.id)
            levelChange = null
            word = last
        }, isEnabled = history.isNotEmpty() && !swipe.isLeaving)
    }) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("Do you know it?", style = Theme.title, color = Theme.text)
            Caption(model.sortOnly?.let { "Only $it words. Tap $it again for all levels" } ?: levelChange ?: word?.level?.let { "Level $it" } ?: "", Modifier.testTag("sort-level"), align = TextAlign.Center)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for (level in Catalog.levels) ChoiceButton(level.name, level == model.sortOnly, Modifier.weight(1f).semantics { contentDescription = "Only $level words" }) {
                // Choosing the chosen level again goes back to all levels.
                if (!swipe.isLeaving) {
                    model.sortOnly = if (level == model.sortOnly) null else level
                    levelChange = null
                    word = model.nextWordToSort()
                }
            }
        }
        Box(Modifier.weight(1f), Alignment.Center) {
            val current = word
            if (current != null) Card(model, current, speaker, swipe, "I know it", "I don't", decide = ::sort) else AllDone("You've sorted every word there is.")
        }
        val known = history.count { it.second }
        // The card stays where it is when this gets shorter.
        Text(if (history.isEmpty()) "Swipe right if you know it, left if you don't. Stop whenever you like." else "This time: $known known, ${history.size - known} to learn",
            Modifier.testTag("tally"), style = Theme.caption, color = Theme.muted, textAlign = TextAlign.Center, minLines = if (history.isEmpty()) 2 else 1)
        if (word != null) Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            GateButton("I don't", Modifier.weight(1f), isOutlined = true) { sort(false) }
            GateButton("I know it", Modifier.weight(1f)) { sort(true) }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            LinkRow("Known", sizeOf(model.knownWords), Modifier.weight(1f).testTag("known-words")) { open(Screen.KnownWords) }
            LinkRow("Learning", sizeOf(model.learningWords), Modifier.weight(1f).testTag("learning-words")) { open(Screen.Learning(null)) }
        }
    }
}

/** Goes through the known words of [type], one card at a time: does the user still remember them? */
@Composable
fun RecallScreen(model: AppModel, speaker: Speaker, type: SessionType, back: () -> Unit) {
    // Set once, as forgotten words leave the list of known ones.
    val words = remember { model.wordsToRecall(type) }
    var history by remember { mutableStateOf(emptyList<AppModel.Recalled>()) }
    val word = words.getOrNull(history.size)
    val swipe = rememberSwipe()
    ReadAloud(word, model, speaker)

    fun recall(remembers: Boolean) {
        val current = words.getOrNull(history.size) ?: return
        swipe.leave(remembers) { history = history + model.recall(current, remembers) }
    }

    Page(back, scrolls = false, bar = {
        IconButton(Icons.undo, "Undo", {
            model.undo(history.last())
            history = history.dropLast(1)
        }, isEnabled = history.isNotEmpty() && !swipe.isLeaving)
    }) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("Do you remember it?", style = Theme.title, color = Theme.text)
            Caption(if (word == null) "" else "${history.size + 1} of ${words.size}", Modifier.testTag("recall-place"), align = TextAlign.Center)
        }
        Box(Modifier.weight(1f), Alignment.Center) {
            if (word != null) Card(model, word, speaker, swipe, "I remember", "I forgot", asksFirst = true, ::recall) else AllDone("Those were all of them.")
        }
        val remembered = history.count { it.remembers }
        Text(if (history.isEmpty()) "Swipe right if you remember it, left if you forgot it. Stop whenever you like." else "This time: $remembered remembered, ${history.size - remembered} forgotten",
            Modifier.testTag("tally"), style = Theme.caption, color = Theme.muted, textAlign = TextAlign.Center, minLines = 2)
        if (word != null) Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            GateButton("I forgot", Modifier.weight(1f), isOutlined = true) { recall(false) }
            GateButton("I remember", Modifier.weight(1f)) { recall(true) }
        }
    }
}

@Composable
private fun AllDone(text: String) = Column(horizontalAlignment = Alignment.CenterHorizontally) {
    SittingMascot(Modifier.fillMaxWidth().height(170.dp), flame = { 1f })
    Text(text, style = Theme.body, color = Theme.muted)
}

@Composable
private fun FinishedLevel(finished: AppModel.FinishedLevel, open: (Screen) -> Unit, close: () -> Unit) = AlertDialog(
    close, containerColor = Theme.panel,
    title = { Text("No more ${finished.level} words to sort", style = Theme.heading, color = Theme.text) },
    text = { Text(finished.note, style = Theme.body, color = Theme.muted) },
    confirmButton = { TextButton("OK", onClick = close) },
    dismissButton = if (finished.isLearningSome) { { TextButton("Show them") { close(); open(Screen.Learning(finished.level)) } } } else null,
)

/** Makes everything smaller, rather than cutting it off, when there is too little height. */
private fun Modifier.shrinkToFit() = layout { content, limits ->
    val whole = content.measure(limits.copy(maxHeight = Constraints.Infinity))
    val scale = if (whole.height > limits.maxHeight) limits.maxHeight.toFloat() / whole.height else 1f
    layout(whole.width, minOf(whole.height, limits.maxHeight)) {
        whole.placeWithLayer(0, 0) {
            scaleX = scale
            scaleY = scale
            transformOrigin = TransformOrigin(0.5f, 0f)
        }
    }
}

@Composable
private fun Card(model: AppModel, word: Entry, speaker: Speaker, swipe: Swipe, right: String, left: String, asksFirst: Boolean = false, decide: (Boolean) -> Unit) {
    // With asksFirst, the meaning and the example show only after a tap.
    var isShown by remember(word.id) { mutableStateOf(!asksFirst) }
    val offset = { swipe.offset.value }
    val currentDecide by rememberUpdatedState(decide)
    Box(
        Modifier.fillMaxWidth().testTag("sort-card")
            .graphicsLayer {
                translationX = offset().x * density
                translationY = offset().y * density * 0.3f
                rotationZ = offset().x / 22
            }
            .pointerInput(swipe) {
                val speed = VelocityTracker()
                detectDragGestures(
                    onDragStart = { speed.resetTracking() },
                    onDragEnd = { swipe.drop(speed.calculateVelocity().x / density, currentDecide) },
                    onDragCancel = { swipe.drop(0f, currentDecide) },
                ) { change, amount ->
                    // The card moves under the finger, so the finger's own path is put back together from its steps.
                    speed.addPosition(change.uptimeMillis, change.position + Offset(offset().x * density, offset().y * density * 0.3f))
                    change.consume()
                    swipe.drag(amount / density)
                }
            }
            .pointerInput(word.id) { detectTapGestures { isShown = true } }
            .background(Theme.panel, PlateShape()).cornerFrame(72.dp).heightIn(min = 270.dp).padding(horizontal = 30.dp),
        Alignment.Center,
    ) {
        Column(Modifier.shrinkToFit(), horizontalAlignment = Alignment.CenterHorizontally) {
            WordFace(model, word, speaker, if (isShown) null else { { isShown = true } })
            // The shorter one, so that the card fits on a small screen.
            Examples.of(word.id).minByOrNull { it.french.length }?.let { ExampleText(it, Modifier.padding(bottom = 24.dp).hiddenUnless(isShown), TextAlign.Center) }
        }
        for (isKnown in listOf(true, false)) Text(
            if (isKnown) right else left,
            Modifier.align(if (isKnown) Alignment.TopStart else Alignment.TopEnd).padding(vertical = 14.dp)
                .graphicsLayer { alpha = ((if (isKnown) offset().x else -offset().x) / 110).coerceIn(0f, 1f) }
                .clearAndSetSemantics {}
                .background(if (isKnown) Theme.good else Theme.bad, RoundedCornerShape(50)).padding(12.dp, 6.dp),
            style = Theme.heading, color = Theme.onAction)
    }
}

/** It keeps its place, so that nothing moves when it appears. */
private fun Modifier.hiddenUnless(isShown: Boolean) = if (isShown) this else alpha(0f).clearAndSetSemantics {}

/** A word with its meaning and a speaker button. While there is a [show], it stands in for the meaning. */
@Composable
private fun WordFace(model: AppModel, word: Entry, speaker: Speaker, show: (() -> Unit)? = null) = Column(Modifier.padding(vertical = 20.dp), Arrangement.spacedBy(8.dp), Alignment.CenterHorizontally) {
    val french = word.answers(Language.FRENCH)[0]
    FittingText(verbWithLinks(french, model.showsVerbLinks, Theme.body), if (french.length > 16) Theme.title else Theme.hero, Theme.text, Modifier.testTag("word"))
    Box(contentAlignment = Alignment.Center) {
        Text(word.meaning, Modifier.hiddenUnless(show == null).testTag("meaning"), style = Theme.body, color = Theme.action, textAlign = TextAlign.Center)
        if (show != null) Caption("Tap to see the meaning", Modifier.clickable(null, null, role = Role.Button, onClick = show), align = TextAlign.Center)
    }
    SpeakerButton(speaker, french)
}

private val Entry.meaning get() = answers(Language.ENGLISH).take(2).joinToString(" / ")

private fun sizeOf(words: List<Entry>) = if (words.size == 1) "1 word" else "${words.size} words"

/** The words still to learn, of all levels or of one. */
@Composable
fun LearningWordsScreen(model: AppModel, start: Level?, back: () -> Unit) {
    // `null` means every level.
    var level by rememberSaveable { mutableStateOf(start) }
    val all = model.learningWords
    val words = all.filter { level == null || (it.level ?: Level.A1) == level }
    val type = LearningWords.type(level)
    val count = minOf(words.size, type.wordCount)
    ListPage("Words you're learning", if (all.isEmpty()) "Words you say you don't know, or meet in an exercise without knowing them yet, are listed here."
        else "You said you don't know these, or met them in an exercise. Get one right first time, and it joins the words you know.",
        words, { it.id }, back, if (all.isEmpty()) null else { {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    for (one in Catalog.levels) ChoiceButton(one.name, one == level, Modifier.weight(1f).semantics { contentDescription = "Only $one words" }) { level = if (one == level) null else one }
                }
                GateButton(if (model.canResume(type)) "Resume the exercise" else when {
                    count == 0 -> "No such words"
                    count == 1 -> "Practise this word"
                    words.size > count -> "Practise $count of these words"
                    else -> "Practise these $count words"
                }, Modifier.testTag("practise"), isEnabled = count > 0) { model.startSession(type) }
                SectionLabel(sizeOf(words))
            }
        } }) { word -> ListRow(verbWithLinks(word.answers(Language.FRENCH)[0], model.showsVerbLinks, Theme.caption), word.meaning, "I know it now", Examples.of(word.id).firstOrNull()) { model.mark(word.id, true) } }
}

/** Every word marked as known, in the order and groups the user likes. */
@Composable
fun KnownWordsScreen(model: AppModel, open: (Screen) -> Unit, back: () -> Unit) {
    val all = model.knownWords
    // Empty means every kind.
    var kinds by rememberSaveable { mutableStateOf(emptySet<WordKind>()) }
    // Empty means every level.
    var levels by rememberSaveable { mutableStateOf(emptySet<Level>()) }
    // `null` means anything.
    var topic by rememberSaveable { mutableStateOf<String?>(null) }
    val chosen = KnownWordTest.type(kinds, 0, SessionType.Direction.MIXED, topic, levels)
    val words = all.filter { KnownWordTest.asks(it, chosen) }
    // A title before each group, then its words. A word can be in several groups, so a row is known by both.
    val rows = WordList.arrange(words, model.knownWordsOrder, model.knownWordsGrouping).flatMap { group ->
        listOf(group to null).filter { group.title.isNotEmpty() } + group.words.map { group to it }
    }
    ListPage("Words you know", if (all.isEmpty()) "Words you mark as known or get right first time are listed here."
        else "These stay out of the widget and your exercises. Now and then one comes back as a check, and if you miss it, it returns to normal practice. Verbs you know are still conjugated.",
        rows, { (group, word) -> "${group.title}/${word?.id}" }, back, if (all.isEmpty()) null else { { TestPanel(model, open, all, words.size, kinds, levels, topic, { kinds = it }, { levels = it }) { topic = it } } }) { (group, word) ->
        if (word == null) return@ListPage Text("${group.title} (${group.words.size})", Modifier.fillMaxWidth().padding(top = 10.dp).semantics { heading() }.testTag("group"), style = Theme.heading, color = Theme.text)
        val french = word.answers(Language.FRENCH)[0]
        ListRow(verbWithLinks(french, model.showsVerbLinks, Theme.caption), word.meaning, "Undo", Examples.of(word.id).firstOrNull()) { model.removeMark(word.id) }
    }
}

/** Choosing a kind, a level or a topic narrows down both the test and the list below it. */
@Composable
private fun TestPanel(
    model: AppModel, open: (Screen) -> Unit, all: List<Entry>, chosen: Int, kinds: Set<WordKind>, levels: Set<Level>, topic: String?,
    choose: (Set<WordKind>) -> Unit, chooseLevels: (Set<Level>) -> Unit, chooseTopic: (String?) -> Unit,
) = Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
    var count by rememberSaveable { mutableStateOf(10) }
    var direction by rememberSaveable { mutableStateOf(SessionType.Direction.ENGLISH_TO_FRENCH) }
    val type = KnownWordTest.type(kinds, count, direction, topic, levels)
    val size = minOf(count, chosen)
    Column(Modifier.fillMaxWidth().panel(), Arrangement.spacedBy(10.dp), Alignment.CenterHorizontally) {
        SectionLabel("Test yourself")
        for (row in (listOf(null) + WordKind.entries).chunked(2)) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for (kind in row) {
                if (kind == null) ChoiceButton("All ${all.size}", kinds.isEmpty(), Modifier.weight(1f)) { choose(emptySet()) }
                else ChoiceButton("${kind.title} ${all.count { it.wordKind == kind }}", kind in kinds, Modifier.weight(1f).testTag("kind-$kind")) { choose(if (kind in kinds) kinds - kind else kinds + kind) }
            }
            if (row.size == 1) Spacer(Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for (level in Catalog.levels) ChoiceButton(level.name, level in levels, Modifier.weight(1f).semantics { contentDescription = "Level $level" }) {
                chooseLevels(if (level in levels) levels - level else levels + level)
            }
        }
        Column {
            val topics = all.flatMap { it.facts?.topics.orEmpty() }.groupingBy { it }.eachCount()
            // The chosen one stays, even once its last word is gone.
            ChoiceRow("Topic", topic, listOf(null to "Any topic") + WordList.topics.filter { it in topics || it == topic }.map { it to "$it (${topics[it] ?: 0})" }, Modifier.testTag("topic"), chooseTopic)
            ChoiceRow("Questions", count, listOf(10, 20, 50).map { it to "Up to $it words" }) { count = it }
            ChoiceRow("Translate", direction, listOf(
                SessionType.Direction.ENGLISH_TO_FRENCH to "Into French", SessionType.Direction.FRENCH_TO_ENGLISH to "Into English", SessionType.Direction.MIXED to "Both ways",
            )) { direction = it }
        }
        Caption("A word you miss is no longer marked as known, unless you choose to keep it.", align = TextAlign.Center)
        GateButton(if (model.canResume(type)) "Resume the test" else if (chosen == 0) "No such words" else "Test me on $size ${if (size == 1) "word" else "words"}",
            Modifier.fillMaxWidth().testTag("start-test"), isEnabled = chosen > 0) { model.startSession(type) }
        GateButton(if (chosen == 1) "Go through 1 word" else "Go through all $chosen words", Modifier.testTag("recall"), isOutlined = true, isEnabled = chosen > 0) { open(Screen.Recall(type)) }
        Caption("Going through them is like sorting: swipe right if you still remember a word. What you forgot goes back to your practice.", align = TextAlign.Center)
    }
    Column(Modifier.fillMaxWidth().panel()) {
        SectionLabel(if (chosen == 1) "1 word" else "$chosen words")
        ChoiceRow("Order", model.knownWordsOrder, WordList.Order.entries.map { it to it.title }, Modifier.testTag("order")) { model.knownWordsOrder = it }
        ChoiceRow("Groups", model.knownWordsGrouping, WordList.Grouping.entries.map { it to it.title }, Modifier.testTag("grouping")) { model.knownWordsGrouping = it }
    }
}

/** One word, opened by tapping a widget on the lock screen. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WordSheet(model: AppModel, speaker: Speaker, word: Entry) {
    fun choose(isKnown: Boolean) {
        model.mark(word.id, isKnown)
        model.refresh()
        model.openedWord = null
    }
    ModalBottomSheet({ model.openedWord = null }, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), containerColor = Theme.background) {
        LaunchedEffect(word.id) { if (model.readsAloud) speaker.say(word.answers(Language.FRENCH)[0], wasAsked = false) }
        DisposableEffect(Unit) { onDispose { speaker.stop() } }
        Column(Modifier.padding(24.dp), Arrangement.spacedBy(16.dp)) {
            Box(Modifier.fillMaxWidth().cornerFrame(72.dp).heightIn(min = 200.dp).padding(horizontal = 30.dp), Alignment.Center) { WordFace(model, word, speaker) }
            GateButton("I know this") { choose(true) }
            GateButton("Keep showing me", isOutlined = true) { choose(false) }
        }
    }
}
