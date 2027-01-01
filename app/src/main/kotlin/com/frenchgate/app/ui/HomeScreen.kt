package com.frenchgate.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.frenchgate.app.AppModel
import com.frenchgate.app.art.Theme
import com.frenchgate.core.Catalog
import com.frenchgate.core.LearningProgress
import com.frenchgate.core.SECOND
import com.frenchgate.core.Section
import com.frenchgate.core.SkillScore
import kotlinx.coroutines.delay

@Composable
fun HomeScreen(model: AppModel, isServiceOn: Boolean, open: (Screen) -> Unit) = Page(
    null, bar = { IconButton(Icons.settings, "Settings", { open(Screen.Settings) }) },
) {
    PageTitle("French Gate")
    if (model.blockingOn) {
        LockStatus(model)
        if (!isServiceOn) LinkRow("Finish setting up blocking", "You can still open ${model.blocked.names} freely", Modifier.testTag("setup")) { open(Screen.Setup) }
    } else LivingScene(true, Modifier.fillMaxWidth().height(170.dp))
    SectionLabel("Your level")
    LevelPicker(model)
    model.levelAdvice?.let { if (model.suggestsNextLevel) NextLevelPanel(model, it, canPostpone = true) }
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Stat(model.progress.practised, "Practised", Modifier.weight(1f))
        Stat(model.streak, "Day streak", Modifier.weight(1f).testTag("practice")) { open(Screen.Practice) }
    }
    if (model.progress.practised > 0) ProgressPanel(model.progress)
    val weak = model.skills.skills(SkillScore.Standing.WEAK)
    LinkRow("Your skills", if (weak.isEmpty()) "What you know well, and what needs work" else "To work on: ${weak.take(2).joinToString { it.skill }}", Modifier.testTag("skills")) { open(Screen.Skills) }
    val known = model.knownWords.size
    LinkRow("Sort words", if (known == 0) "Clear out the words you already know" else "$known marked as known", Modifier.testTag("sort")) { open(Screen.Sort) }
    SectionLabel("Sections")
    for (section in Section.entries) LinkRow(
        section.title, section.summary, Modifier.testTag("section-${section.key}"),
        start = { SectionHostView(section, Modifier.size(58.dp), isPortrait = true) },
    ) { open(Screen.OfSection(section)) }
}

@Composable
private fun LevelPicker(model: AppModel) = Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
    for (level in Catalog.levels) {
        ChoiceButton(level.name, level == model.level, Modifier.weight(1f).semantics { contentDescription = "Level $level" }) { model.level = level }
    }
}

@Composable
private fun LockStatus(model: AppModel) {
    // Counts down each second; the unlock itself is a saved end time.
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    val left = model.unlock?.timeLeft(now) ?: 0
    val isUnlocked = left > 0
    LaunchedEffect(model.unlock) {
        while (true) {
            now = System.currentTimeMillis()
            if ((model.unlock?.timeLeft(now) ?: 0) <= 0) break
            delay(SECOND)
        }
    }
    Column(Modifier.fillMaxWidth().panel(), Arrangement.spacedBy(14.dp), Alignment.CenterHorizontally) {
        LivingScene(isUnlocked, Modifier.fillMaxWidth().height(170.dp))
        Column(Modifier.testTag("lock-status").clearAndSetSemantics { contentDescription = "${model.blocked.names} ${model.blocked.verb} ${if (isUnlocked) "unlocked" else "locked"}" },
            Arrangement.spacedBy(2.dp), Alignment.CenterHorizontally) {
            Label(if (isUnlocked) "Unlocked" else "Locked", if (isUnlocked) Icons.unlocked else Icons.locked, if (isUnlocked) Theme.good else Theme.bad, Theme.title)
            Caption(model.blocked.names, align = TextAlign.Center)
        }
        val type = model.unlockType
        if (isUnlocked) {
            val seconds = (left + SECOND - 1) / SECOND
            Text("%d:%02d".format(seconds / 60, seconds % 60), Modifier.semantics { contentDescription = "Time left: ${seconds / 60} minutes and ${seconds % 60} seconds" },
                style = Theme.readout, color = Theme.text)
        } else if (type != null) {
            GateButton("Unlock for ${type.unlockMinutes} minutes") { model.startSession(type) }
            Caption("${type.section.title} · ${type.name}")
        }
    }
}

/** Everything practised so far, split by how well it is known. */
@Composable
private fun ProgressPanel(progress: LearningProgress) {
    val parts = listOf(Triple(progress.toRetry, "To retry", Theme.bad), Triple(progress.onTheWay, "On the way", Theme.accent), Triple(progress.learned, "Learned", Theme.good))
    Column(Modifier.fillMaxWidth().testTag("progress").panel(), Arrangement.spacedBy(12.dp)) {
        Row(Modifier.fillMaxWidth().height(8.dp), Arrangement.spacedBy(3.dp)) {
            for ((count, _, color) in parts) if (count > 0) Box(Modifier.weight(count.toFloat()).height(8.dp).background(color, RoundedCornerShape(50)))
        }
        Row {
            for ((count, name, color) in parts) Column(Modifier.weight(1f).semantics(mergeDescendants = true) {}) {
                Text("$count", style = Theme.title, color = color)
                Caption(name)
            }
        }
        val ready = when (progress.due) {
            0 -> "Nothing needs reviewing right now."
            1 -> "1 is ready to review and will come up first."
            else -> "${progress.due} are ready to review and will come up first."
        }
        Caption("$ready Something is learned once you get it right three times, spread over at least four days. A single word is learned as soon as you get it right first time.")
    }
}

@Composable
private fun Stat(value: Int, label: String, modifier: Modifier, open: (() -> Unit)? = null) = Column(
    modifier.then(if (open == null) Modifier else Modifier.clickable(null, null, role = Role.Button, onClick = open)).semantics(mergeDescendants = true) {}.panel(), Arrangement.spacedBy(2.dp),
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text("$value", Modifier.weight(1f), style = Theme.readout, color = Theme.text)
        if (open != null) Icon(Icons.forward, Theme.action)
    }
    Caption(label)
}

val Section.summary
    get() = when (this) {
        Section.VOCABULARY -> "Words by theme"
        Section.VERBS -> "Infinitives, participles, every tense"
        Section.NOUNS -> "Gender, plurals, meanings"
        Section.PREPOSITIONS -> "Place, time, à and de"
        Section.ADVERBS -> "Meanings, forming, placing"
        Section.COGNATES -> "Helpful and treacherous lookalikes"
        Section.GRAMMAR -> "Articles, pronouns, negation and more"
        Section.SENTENCES -> "Translate whole sentences"
        Section.MIXED -> "Combine any sections"
    }
