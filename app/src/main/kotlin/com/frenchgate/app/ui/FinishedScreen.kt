package com.frenchgate.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.frenchgate.app.AppModel
import com.frenchgate.app.Speaker
import com.frenchgate.app.art.Mood
import com.frenchgate.app.art.Theme
import com.frenchgate.core.Section
import com.frenchgate.core.answerToSay
import kotlinx.coroutines.delay

@Composable
fun FinishedScreen(model: AppModel, speaker: Speaker, summary: AppModel.Summary) {
    val context = LocalContext.current
    val moves = isMoving()
    var isUp by remember { mutableStateOf(!moves) }
    val wake = remember { Animatable(if (moves) 0f else 1f) }
    val flame = remember { Animatable(if (moves) 0f else 1f) }
    LaunchedEffect(Unit) {
        if (!moves) return@LaunchedEffect
        delay(300)
        isUp = true
        wake.animateTo(1f, tween(1300))
        flame.animateTo(1f, tween(500))
    }
    BackHandler { model.closeSummary() }
    // Proud of at least half right, and sympathetic otherwise.
    val mood = if (!isUp) Mood.CALM else if (summary.correct * 2 >= summary.total) Mood.HAPPY else Mood.SAD

    Page(null, bottom = {
        Column(Modifier.padding(20.dp, 12.dp), Arrangement.spacedBy(12.dp)) {
            // The unlock was saved before this screen appeared.
            val app = summary.sentBy.takeIf { summary.unlockedMinutes != null }
            if (app != null) GateButton("Open ${app.title}") {
                model.blocked.phone.launcher(app.packageName)?.let(context::startActivity) ?: run { model.errorMessage = "${app.title} isn't installed. Your time is still unlocked." }
            }
            GateButton("Done", isOutlined = app != null) { model.closeSummary() }
        }
    }) {
        Column(Modifier.fillMaxWidth().panel(), Arrangement.spacedBy(8.dp), Alignment.CenterHorizontally) {
            if (summary.unlockedMinutes != null) Box(Modifier.fillMaxWidth().height(190.dp), Alignment.BottomEnd) {
                LivingScene(isUp, Modifier.matchParentSize())
                SectionHostView(summary.section, Modifier.size(96.dp), mood)
            } else Row(Modifier.height(170.dp), verticalAlignment = Alignment.Bottom) {
                // Practice wakes the mascot instead of raising the gate.
                if (summary.section != Section.MIXED) SectionHostView(summary.section, Modifier.size(130.dp), mood)
                SittingMascot(Modifier.weight(1f).height(170.dp), { wake.value }, { flame.value })
            }
            Text("${summary.correct} of ${summary.total}", style = Theme.hero, color = Theme.text)
            Text("right first time", style = Theme.body, color = Theme.muted)
            summary.unlockedMinutes?.let { Label("Unlocked for $it minutes", Icons.unlocked, Theme.good, Theme.body.copy(fontWeight = FontWeight.Bold), Modifier.padding(top = 8.dp)) }
        }
        val known = summary.rightIDs.count { model.marks[it]?.isKnown == true }
        val next = buildList {
            when (summary.missed.size) {
                0 -> Unit
                1 -> add("The one you missed is ready again in ten minutes.")
                else -> add("The ${summary.missed.size} you missed are ready again in ten minutes.")
            }
            if (known > 0) add("${if (known == 1) "1 word you got right is" else "$known words you got right are"} now among the words you know.")
            if (summary.rightIDs.size > known || isEmpty()) add("${if (known > 0) "Anything else" else "What"} you got right comes back after a day, then less and less often.")
        }
        Caption(if (summary.testedKnownWords) when (summary.missed.size) {
            0 -> "You still know all of these."
            else -> "${if (summary.missed.size == 1) "The one" else "The ${summary.missed.size}"} you missed will come up in your normal practice again. If it was only a slip, keep the word as known."
        } else next.joinToString(" "), Modifier.padding(horizontal = 8.dp).testTag("what-happens-next"), align = TextAlign.Center)
        if (summary.missed.isNotEmpty()) SectionLabel(if (summary.testedKnownWords) "Words you missed" else "To review")
        for (exercise in summary.missed) Row(Modifier.fillMaxWidth().panel(), Arrangement.spacedBy(8.dp)) {
            Column(Modifier.weight(1f), Arrangement.spacedBy(4.dp)) {
                Text(exercise.answer, style = Theme.heading, color = Theme.text)
                Text("${exercise.instruction}: ${exercise.prompt}", style = Theme.body, color = Theme.muted)
                if (summary.testedKnownWords) {
                    if (model.marks[exercise.id]?.isKnown == true) Text("Kept as known", Modifier.padding(vertical = 12.dp), style = Theme.body, color = Theme.good)
                    // Its text lines up with the lines above.
                    else Box(Modifier.offset((-12).dp)) { KeepKnownButton(model, exercise.id) }
                }
            }
            SpeakerButton(speaker, exercise.answerToSay())
        }
    }
}
