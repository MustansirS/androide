package com.frenchgate.app.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.testTag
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
import com.frenchgate.core.Level
import com.frenchgate.core.SessionType
import com.frenchgate.core.WordKind
import com.frenchgate.core.WordList
import com.frenchgate.core.facts
import com.frenchgate.core.wordKind
import kotlin.math.abs
import kotlinx.coroutines.launch

/** Swipe right on words you know and left on words you don't. */
@Composable
fun SortScreen(model: AppModel, speaker: Speaker, open: (Screen) -> Unit, back: () -> Unit) {
    var word by remember { mutableStateOf(model.nextWordToSort()) }
    var history by remember { mutableStateOf(emptyList<Pair<Entry, Boolean>>()) }
    var levelChange by remember { mutableStateOf<String?>(null) }
    var isLeaving by remember { mutableStateOf(false) }
    // In dp.
    val offset = remember { Animatable(Offset.Zero, Offset.VectorConverter) }
    val scope = rememberCoroutineScope()
    val moves = isMoving()

    LaunchedEffect(word?.id) { word?.let { if (model.readsAloud) speaker.say(it.answers(Language.FRENCH)[0], wasAsked = false) } }
    DisposableEffect(Unit) {
        onDispose {
            speaker.stop()
            model.refresh()
        }
    }

    fun sort(isKnown: Boolean) {
        val sorted = word ?: return
        if (isLeaving) return
        isLeaving = true
        scope.launch {
            offset.animateTo(Offset(if (isKnown) 600f else -600f, offset.value.y), if (moves) tween(200) else snap())
            val before = model.sortLevel
            model.mark(sorted.id, isKnown)
            history = history + (sorted to isKnown)
            val after = model.sortLevel
            if (after != before) levelChange = if (after > before) "You know most of these, so here come $after words too" else "Back to $after words"
            else if (history.size % 4 == 0) levelChange = null
            word = model.nextWordToSort()
            offset.snapTo(Offset.Zero)
            isLeaving = false
        }
    }

    model.finishedLevel?.let { (level, note) -> FinishedLevel(level, note) { model.finishedLevel = null } }
    Page(back, scrolls = false, bar = {
        IconButton(Icons.undo, "Undo", {
            val (last) = history.last()
            history = history.dropLast(1)
            model.removeMark(last.id)
            levelChange = null
            word = last
        }, isEnabled = history.isNotEmpty() && !isLeaving)
    }) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("Do you know it?", style = Theme.title, color = Theme.text)
            Caption(model.sortOnly?.let { "Only $it words. Tap $it again for all levels" } ?: levelChange ?: word?.level?.let { "Level $it" } ?: "", Modifier.testTag("sort-level"), align = TextAlign.Center)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for (level in Catalog.levels) ChoiceButton(level.name, level == model.sortOnly, Modifier.weight(1f).semantics { contentDescription = "Only $level words" }) {
                // Choosing the chosen level again goes back to all levels.
                if (!isLeaving) {
                    model.sortOnly = if (level == model.sortOnly) null else level
                    levelChange = null
                    word = model.nextWordToSort()
                }
            }
        }
        Box(Modifier.weight(1f), Alignment.Center) {
            val current = word
            if (current != null) Card(current, speaker, { offset.value }, drag = { change ->
                if (!isLeaving) scope.launch { offset.snapTo(offset.value + change) }
            }, drop = { speed ->
                // A quick flick counts too, as long as it is clearly sideways.
                val far = offset.value.x
                val end = if (abs(far + speed * 0.2f) > abs(far)) far + speed * 0.2f else far
                if (abs(end) > 130 && abs(far) > 30 && end * far > 0) sort(end > 0)
                else if (!isLeaving) scope.launch { offset.animateTo(Offset.Zero, if (moves) spring(0.8f, 400f) else snap()) }
            }) else Column(horizontalAlignment = Alignment.CenterHorizontally) {
                SittingMascot(Modifier.fillMaxWidth().height(170.dp), flame = { 1f })
                Text("You've sorted every word there is.", style = Theme.body, color = Theme.muted)
            }
        }
        val known = history.count { it.second }
        // The card stays where it is when this gets shorter.
        Text(if (history.isEmpty()) "Swipe right if you know it, left if you don't. Stop whenever you like." else "This time: $known known, ${history.size - known} to learn",
            Modifier.testTag("tally"), style = Theme.caption, color = Theme.muted, textAlign = TextAlign.Center, minLines = if (history.isEmpty()) 2 else 1)
        if (word != null) Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            GateButton("I don't", Modifier.weight(1f), isOutlined = true) { sort(false) }
            GateButton("I know it", Modifier.weight(1f)) { sort(true) }
        }
        LinkRow("Words you know", if (model.knownWords.isEmpty()) "None marked yet" else "${model.knownWords.size} marked as known. Test yourself", Modifier.testTag("known-words")) { open(Screen.KnownWords) }
    }
}

@Composable
private fun FinishedLevel(level: Level, note: String, close: () -> Unit) = AlertDialog(
    close, containerColor = Theme.panel,
    title = { Text("No more $level words to sort", style = Theme.heading, color = Theme.text) },
    text = { Text(note, style = Theme.body, color = Theme.muted) },
    confirmButton = { TextButton("OK", onClick = close) },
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
private fun Card(word: Entry, speaker: Speaker, offset: () -> Offset, drag: (Offset) -> Unit, drop: (Float) -> Unit) {
    val currentDrag by rememberUpdatedState(drag)
    val currentDrop by rememberUpdatedState(drop)
    Box(
        Modifier.fillMaxWidth().testTag("sort-card")
            .graphicsLayer {
                translationX = offset().x * density
                translationY = offset().y * density * 0.3f
                rotationZ = offset().x / 22
            }
            .pointerInput(Unit) {
                val speed = VelocityTracker()
                detectDragGestures(
                    onDragStart = { speed.resetTracking() },
                    onDragEnd = { currentDrop(speed.calculateVelocity().x / density) },
                    onDragCancel = { currentDrop(0f) },
                ) { change, amount ->
                    // The card moves under the finger, so the finger's own path is put back together from its steps.
                    speed.addPosition(change.uptimeMillis, change.position + Offset(offset().x * density, offset().y * density * 0.3f))
                    change.consume()
                    currentDrag(amount / density)
                }
            }
            .background(Theme.panel, PlateShape()).cornerFrame(72.dp).heightIn(min = 270.dp).padding(horizontal = 30.dp),
        Alignment.Center,
    ) {
        Column(Modifier.shrinkToFit(), horizontalAlignment = Alignment.CenterHorizontally) {
            WordFace(word, speaker)
            // The shorter one, so that the card fits on a small screen.
            Examples.of(word.id).minByOrNull { it.french.length }?.let { ExampleText(it, Modifier.padding(bottom = 24.dp), TextAlign.Center) }
        }
        for (isKnown in listOf(true, false)) Text(
            if (isKnown) "I know it" else "I don't",
            Modifier.align(if (isKnown) Alignment.TopStart else Alignment.TopEnd).padding(vertical = 14.dp)
                .graphicsLayer { alpha = ((if (isKnown) offset().x else -offset().x) / 110).coerceIn(0f, 1f) }
                .clearAndSetSemantics {}
                .background(if (isKnown) Theme.good else Theme.bad, RoundedCornerShape(50)).padding(12.dp, 6.dp),
            style = Theme.heading, color = Theme.onAction)
    }
}

/** A word with its meaning and a speaker button. */
@Composable
private fun WordFace(word: Entry, speaker: Speaker) = Column(Modifier.padding(vertical = 20.dp), Arrangement.spacedBy(8.dp), Alignment.CenterHorizontally) {
    val french = word.answers(Language.FRENCH)[0]
    FittingText(AnnotatedString(french), if (french.length > 16) Theme.title else Theme.hero, Theme.text, Modifier.testTag("word"))
    Text(word.meaning, style = Theme.body, color = Theme.action, textAlign = TextAlign.Center)
    SpeakerButton(speaker, french)
}

private val Entry.meaning get() = answers(Language.ENGLISH).take(2).joinToString(" / ")

/** Every word marked as known, in the order and groups the user likes. */
@Composable
fun KnownWordsScreen(model: AppModel, back: () -> Unit) {
    val all = model.knownWords
    // Empty means every kind.
    var kinds by rememberSaveable { mutableStateOf(emptySet<WordKind>()) }
    // `null` means anything.
    var topic by rememberSaveable { mutableStateOf<String?>(null) }
    val chosen = KnownWordTest.type(kinds, 0, SessionType.Direction.MIXED, topic)
    val words = all.filter { KnownWordTest.asks(it, chosen) }
    // A title before each group, then its words. A word can be in several groups, so a row is known by both.
    val rows = WordList.arrange(words, model.knownWordsOrder, model.knownWordsGrouping).flatMap { group ->
        listOf(group to null).filter { group.title.isNotEmpty() } + group.words.map { group to it }
    }
    ListPage("Words you know", if (all.isEmpty()) "Words you mark as known or get right first time are listed here."
        else "These stay out of the widget and your exercises. Now and then one comes back as a check, and if you miss it, it returns to normal practice. Verbs you know are still conjugated.",
        rows, { (group, word) -> "${group.title}/${word?.id}" }, back, if (all.isEmpty()) null else { { TestPanel(model, all, words.size, kinds, topic, { kinds = it }) { topic = it } } }) { (group, word) ->
        if (word == null) return@ListPage Text("${group.title} (${group.words.size})", Modifier.fillMaxWidth().padding(top = 10.dp).semantics { heading() }.testTag("group"), style = Theme.heading, color = Theme.text)
        val french = word.answers(Language.FRENCH)[0]
        ListRow(french, word.meaning, "Undo", Examples.of(word.id).firstOrNull()) { model.removeMark(word.id) }
    }
}

/** Choosing a kind or a topic narrows down both the test and the list below it. */
@Composable
private fun TestPanel(
    model: AppModel, all: List<Entry>, chosen: Int, kinds: Set<WordKind>, topic: String?, choose: (Set<WordKind>) -> Unit, chooseTopic: (String?) -> Unit,
) = Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
    var count by rememberSaveable { mutableStateOf(10) }
    var direction by rememberSaveable { mutableStateOf(SessionType.Direction.ENGLISH_TO_FRENCH) }
    val type = KnownWordTest.type(kinds, count, direction, topic)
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
            Box(Modifier.fillMaxWidth().cornerFrame(72.dp).heightIn(min = 200.dp).padding(horizontal = 30.dp), Alignment.Center) { WordFace(word, speaker) }
            GateButton("I know this") { choose(true) }
            GateButton("Keep showing me", isOutlined = true) { choose(false) }
        }
    }
}
