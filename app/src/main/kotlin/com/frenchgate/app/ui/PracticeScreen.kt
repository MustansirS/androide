package com.frenchgate.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.frenchgate.app.AppModel
import com.frenchgate.app.art.Theme
import com.frenchgate.core.AnswerTotals
import com.frenchgate.core.Catalog
import com.frenchgate.core.Level
import com.frenchgate.core.LevelAdvice
import com.frenchgate.core.LevelReport
import com.frenchgate.core.MINUTE
import com.frenchgate.core.PracticeReport
import com.frenchgate.core.Section
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

/** How much was practised lately, on what, and how each level is going. */
@Composable
fun PracticeScreen(model: AppModel, back: () -> Unit) = Page(back, spacing = 12.dp) {
    val report = remember { model.practiceReport() }
    val now = remember { System.currentTimeMillis() }
    var days by rememberSaveable { mutableIntStateOf(7) }
    val total = report.total(days, now = now)
    PageTitle("Your progress")
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        for (count in listOf(7, 30)) ChoiceButton("$count days", count == days, Modifier.weight(1f)) { days = count }
    }
    Overview(days, total, report.total(days, days, now))
    SectionLabel("Time per day")
    DayChart(report.days(days, now = now))
    SectionLabel("Time per section")
    SectionChart(total)
    model.levelAdvice?.let {
        SectionLabel("Your next level")
        NextLevelPanel(model, it)
    }
    SectionLabel("How each level is going")
    LevelTable(model.levels, model.level)
    SectionLabel("Questions answered")
    TotalsTable(remember { model.answerTotals() }, model.level)
}

@Composable
private fun Overview(days: Int, total: PracticeReport.Total, before: PracticeReport.Total) = Column(Modifier.fillMaxWidth().panel(), Arrangement.spacedBy(14.dp)) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Caption("Practised in the last $days days" + if (total.isEstimated) ", roughly" else "")
        Text(PracticeReport.text(total.time), Modifier.testTag("practice-time"), style = Theme.hero, color = Theme.text)
        PracticeReport.comparison(total.time, before.time, days)?.let { Caption(it) }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        @Composable fun figure(value: String, name: String, earlier: String?) = Column(Modifier.weight(1f).semantics(mergeDescendants = true) {}) {
            Text(value, style = Theme.title, color = Theme.text)
            Caption(name)
            if (earlier != null) Caption("before: $earlier")
        }
        figure("${total.exercises}", if (total.exercises == 1) "exercise" else "exercises", before.exercises.takeIf { it > 0 }?.toString())
        figure("${total.questions}", if (total.questions == 1) "question" else "questions", before.questions.takeIf { it > 0 }?.toString())
        figure(total.percentRight?.let { "$it%" } ?: "–", "right first time", before.percentRight?.let { "$it%" })
    }
    if (total.isEstimated || before.isEstimated) Caption("Time from before version 1.3.0 is estimated from when you answered.")
}

private val CHART = 120.dp
private val AXIS = 28.dp
private val fullDate = DateTimeFormatter.ofPattern("EEEE d MMMM", Locale.ENGLISH)

@Composable
private fun DayChart(days: List<PracticeReport.Day>) = Column(Modifier.fillMaxWidth().panel(), Arrangement.spacedBy(8.dp)) {
    var chosen by remember(days.size) { mutableStateOf<LocalDate?>(null) }
    val longest = days.maxOf { it.total.time }
    val step = PracticeReport.chartStep(longest)
    val top = maxOf(longest / MINUTE.toFloat(), step * 2f)
    Caption("Minutes")
    Box(Modifier.fillMaxWidth()) {
        for (minutes in listOf(0, step, step * 2)) Row(
            Modifier.fillMaxWidth().height(16.dp).offset(y = CHART * (1 - minutes / top) - 8.dp).clearAndSetSemantics {}, verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("$minutes", Modifier.width(AXIS), style = Theme.caption, color = Theme.muted, maxLines = 1, softWrap = false)
            Box(Modifier.weight(1f).height(1.dp).background(Theme.text.copy(alpha = 0.16f)))
        }
        Row(Modifier.fillMaxWidth().padding(start = AXIS)) {
            days.forEachIndexed { index, (date, total) ->
                val isLast = index == days.lastIndex
                val choose = { chosen = if (chosen == date) null else date }
                Column(
                    Modifier.weight(1f).testTag("day").clickable(null, null, onClick = choose).clearAndSetSemantics {
                        contentDescription = "${date.format(fullDate)}: ${PracticeReport.text(total.time)}"
                        role = Role.Button
                        onClick { choose(); true }
                    },
                    Arrangement.spacedBy(6.dp), Alignment.CenterHorizontally,
                ) {
                    Box(Modifier.fillMaxWidth().height(CHART).padding(horizontal = 1.dp), Alignment.BottomCenter) {
                        // The shortest time still shows.
                        if (total.time > 0) Box(Modifier.widthIn(max = 22.dp).fillMaxWidth().height(maxOf(CHART * (total.time / MINUTE.toFloat() / top), 2.dp))
                            .alpha(if (chosen == null || chosen == date) 1f else 0.4f).background(Theme.accent, RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp)))
                    }
                    // A month has room for one label a week.
                    val label = if (days.size <= 7) date.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.ENGLISH) else if ((days.lastIndex - index) % 7 == 0) "${date.dayOfMonth}" else ""
                    Text(label, Modifier.wrapContentWidth(unbounded = true), style = Theme.caption, color = if (isLast) Theme.text else Theme.muted, fontWeight = if (isLast) FontWeight.Bold else null, softWrap = false)
                }
            }
        }
    }
    Text(details(days.firstOrNull { it.date == chosen }), Modifier.testTag("day-details"), style = Theme.caption, color = Theme.muted, minLines = 2)
}

private fun details(day: PracticeReport.Day?): String {
    val (date, total) = day ?: return "Tap a day to see more."
    val name = date.format(fullDate)
    if (total.time == 0L && total.questions == 0 && total.sorting == 0L) return "$name: no practice."
    val parts = listOfNotNull((if (total.isEstimated) "about " else "") + PracticeReport.text(total.time), if (total.exercises == 0) null else if (total.exercises == 1) "1 exercise" else "${total.exercises} exercises",
        total.percentRight?.let { "$it% right first time" })
    val sections = total.sections.entries.sortedByDescending { it.value }.take(3).joinToString { "${it.key.title} ${PracticeReport.text(it.value)}" }
    return "$name: ${parts.joinToString()}." + if (sections.isEmpty()) "" else " $sections."
}

/** Fits beside a chart. */
private val Section.shortTitle get() = if (this == Section.COGNATES) "Cognates" else title
private val NAMES = 104.dp

@Composable
private fun SectionChart(total: PracticeReport.Total) = Column(Modifier.fillMaxWidth().panel(), Arrangement.spacedBy(8.dp)) {
    // Every section is there, so that a neglected one shows. Mixed exercises count for the sections of their questions.
    val rows = (Section.withContent + listOfNotNull(Section.MIXED.takeIf { it in total.sections })).map { it to (total.sections[it] ?: 0L) }.sortedByDescending { it.second }
    val longest = maxOf(rows.first().second, 1L)
    for ((section, time) in rows) Row(Modifier.clearAndSetSemantics { contentDescription = "${section.title}: ${PracticeReport.text(time)}" }, verticalAlignment = Alignment.CenterVertically) {
        Text(section.shortTitle, Modifier.width(NAMES), style = Theme.body, color = Theme.text, maxLines = 1, softWrap = false)
        Box(Modifier.weight(1f)) {
            if (time > 0) Box(Modifier.fillMaxWidth(maxOf(time / longest.toFloat(), 0.01f)).height(12.dp).background(Theme.accent, RoundedCornerShape(topEnd = 4.dp, bottomEnd = 4.dp)))
        }
        Caption(PracticeReport.text(time), Modifier.width(84.dp), Theme.text, TextAlign.End)
    }
    if (total.sorting > 0) {
        Box(Modifier.fillMaxWidth().height(1.dp).background(Theme.text.copy(alpha = 0.16f)))
        Row(Modifier.semantics(mergeDescendants = true) {}, verticalAlignment = Alignment.CenterVertically) {
            Text("Sorting", Modifier.width(NAMES), style = Theme.body, color = Theme.text)
            Caption("not in the total", Modifier.weight(1f))
            Caption(PracticeReport.text(total.sorting), Modifier.width(84.dp), Theme.text, TextAlign.End)
        }
    }
}

/**
 * Whether it is time to move up, and what is still missing if not.
 * @param canPostpone on the home screen, where it comes up by itself.
 */
@Composable
fun NextLevelPanel(model: AppModel, advice: LevelAdvice, canPostpone: Boolean = false) = Column(Modifier.fillMaxWidth().panel(), Arrangement.spacedBy(10.dp)) {
    Column(Modifier.testTag("next-level").semantics(mergeDescendants = true) {}, Arrangement.spacedBy(4.dp)) {
        Text(advice.title, style = Theme.heading, color = Theme.text)
        Text(advice.text, style = Theme.body, color = Theme.text)
        if (advice.isReady) {
            val few = advice.hardlyPractised.joinToString { it.title }
            Caption((if (few.isEmpty()) "" else "You have hardly practised this at ${advice.level}: $few. ") + "Easier questions keep coming back after you move up, and you can always go back.")
        }
    }
    if (advice.isReady) {
        GateButton("Move up to ${advice.next}") { model.level = advice.next }
        if (canPostpone) GateButton("Not yet", isOutlined = true) { model.postponeNextLevel() }
    }
}

@Composable
private fun LevelNames(own: Level) = Row(Modifier.padding(top = 6.dp, bottom = 4.dp).clearAndSetSemantics {}, Arrangement.spacedBy(3.dp)) {
    Spacer(Modifier.width(NAMES))
    for (level in Catalog.levels) Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
        Text("$level", style = Theme.heading, color = Theme.text)
        if (level == own) Box(Modifier.width(22.dp).height(3.dp).background(Theme.accent))
    }
}

@Composable
private fun TotalsTable(totals: AnswerTotals, own: Level) = Column(Modifier.fillMaxWidth().panel(), Arrangement.spacedBy(8.dp)) {
    Caption("How many you got right, out of all you ever answered. A question counts each time it comes up, but only your first try.")
    LevelNames(own)
    for (section in Section.withContent + null) {
        if (section == null) Box(Modifier.fillMaxWidth().height(1.dp).background(Theme.text.copy(alpha = 0.16f)))
        val counts = Catalog.levels.map { it to totals.count(section, it) }
        val spoken = counts.filter { it.second.all > 0 }.map { (level, count) -> "$level ${count.right} right of ${count.all}" }.ifEmpty { listOf("none yet") }.joinToString()
        Row(Modifier.testTag("totals-${section?.key ?: "all"}").clearAndSetSemantics { contentDescription = "${section?.title ?: "All sections"}: $spoken" }, Arrangement.spacedBy(3.dp), Alignment.CenterVertically) {
            Text(section?.shortTitle ?: "All", Modifier.width(NAMES), style = Theme.body, color = Theme.text, maxLines = 1, softWrap = false)
            for ((_, count) in counts) Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                if (count.all == 0) Caption("–") else {
                    Text("${count.right}", style = Theme.caption, color = Theme.text, fontWeight = FontWeight.Bold, maxLines = 1)
                    // Numbers in the thousands are wider than their column, but there is room between them.
                    Text("of ${count.all}", Modifier.wrapContentWidth(unbounded = true), style = Theme.caption, color = Theme.muted, softWrap = false)
                }
            }
        }
    }
}

@Composable
private fun LevelTable(levels: LevelReport, own: Level) = Column(Modifier.fillMaxWidth().panel(), Arrangement.spacedBy(3.dp)) {
    var chosen by remember { mutableStateOf<Section?>(null) }
    Caption("How many in 100 you get right the first time. Your level is underlined.")
    LevelNames(own)
    for (section in Section.withContent) {
        val percents = Catalog.levels.map { levels.percentRight(section, it) }
        val spoken = Catalog.levels.zip(percents).mapNotNull { (level, percent) -> percent?.let { "$level $it percent" } }.ifEmpty { listOf("too few answers") }.joinToString()
        val choose = { chosen = if (chosen == section) null else section }
        Row(
            Modifier.testTag("levels-${section.key}").clickable(null, null, onClick = choose).clearAndSetSemantics {
                contentDescription = "${section.title}: $spoken"
                role = Role.Button
                onClick { choose(); true }
            },
            Arrangement.spacedBy(3.dp), Alignment.CenterVertically,
        ) {
            Text(section.shortTitle, Modifier.width(NAMES), style = Theme.body, color = Theme.text, maxLines = 1, softWrap = false)
            for (percent in percents) Cell(percent, Modifier.weight(1f).height(30.dp))
        }
    }
    Text(chosen?.let { "${it.title}: new questions are now ${levels.mix(it, own)}." } ?: "Tap a section to see which mix of levels it gives you. A dash means too few answers yet.",
        Modifier.padding(top = 7.dp).testTag("mix"), style = Theme.caption, color = Theme.muted, minLines = 2)
}

@Composable
private fun Cell(percent: Int?, modifier: Modifier) {
    if (percent == null) return Box(modifier, Alignment.Center) { Caption("–") }
    // Half right or less is the palest.
    val fill = Theme.accent.copy(alpha = 0.1f + 0.8f * ((percent - 50) / 50f).coerceAtLeast(0f))
    val ground = fill.compositeOver(Theme.panel).luminance()
    // Whichever of the two text colours stands out more.
    val ink = listOf(Theme.onAction, Theme.text).maxBy { maxOf(it.luminance() + 0.05f, ground + 0.05f) / minOf(it.luminance() + 0.05f, ground + 0.05f) }
    Box(modifier.background(fill, RoundedCornerShape(3.dp)), Alignment.Center) { Text("$percent", style = Theme.caption, color = ink, fontWeight = FontWeight.Bold) }
}
