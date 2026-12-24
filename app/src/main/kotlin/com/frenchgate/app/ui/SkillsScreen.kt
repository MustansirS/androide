package com.frenchgate.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.frenchgate.app.AppModel
import com.frenchgate.app.art.Theme
import com.frenchgate.core.SkillScore
import com.frenchgate.core.SkillScore.Standing
import com.frenchgate.core.Starters
import kotlin.math.roundToInt

/** What the user knows well and what needs work. */
@Composable
fun SkillsScreen(model: AppModel, back: () -> Unit) = Page(back, spacing = 12.dp) {
    val skills = model.skills
    PageTitle("Your skills")
    if (skills.skills(Standing.WEAK).isEmpty()) {
        SittingMascot(Modifier.fillMaxWidth().height(130.dp), wake = { 0f })
        Text("No weak spots found yet. A skill is judged after five answers.", style = Theme.body, color = Theme.muted, textAlign = TextAlign.Center)
    } else GateButton("Practise my weak spots") { model.startSession(Starters.weakSpots) }
    Group("Needs work", skills.skills(Standing.WEAK), Theme.bad)
    Group("Getting there", skills.skills(Standing.LEARNING), Theme.accent)
    Group("Strong", skills.skills(Standing.STRONG).reversed(), Theme.good)
    Group("Too early to tell", skills.skills(Standing.UNKNOWN), Theme.muted)
}

@Composable
private fun Group(title: String, scores: List<SkillScore>, color: Color) {
    if (scores.isEmpty()) return
    SectionLabel(title)
    for (score in scores) SkillRow(score, color)
}

@Composable
private fun SkillRow(score: SkillScore, color: Color) {
    val isJudged = score.standing != Standing.UNKNOWN
    val value = if (isJudged) "${(score.score * 100).roundToInt()} percent" else "too few answers to judge"
    Column(Modifier.fillMaxWidth().clearAndSetSemantics { contentDescription = "${score.skill}: $value" }.panel(), Arrangement.spacedBy(8.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(score.skill, Modifier.weight(1f).alignByBaseline(), style = Theme.body, color = Theme.text)
            Caption(if (score.answers == 1) "1 answer" else "${score.answers} answers", Modifier.alignByBaseline())
        }
        if (isJudged) Box(Modifier.fillMaxWidth().height(6.dp).background(Theme.line.copy(alpha = 0.25f), RoundedCornerShape(50))) {
            Box(Modifier.fillMaxWidth(score.score.toFloat()).height(6.dp).background(color, RoundedCornerShape(50)))
        }
    }
}
