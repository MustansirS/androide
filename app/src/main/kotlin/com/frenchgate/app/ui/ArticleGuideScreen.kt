package com.frenchgate.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.frenchgate.app.art.Theme
import com.frenchgate.core.ArticleRules

/** Every rule about "de" or "du" and "à" or "au", to read before or after practising. */
@Composable
fun ArticleGuideScreen(back: () -> Unit) = Page(back, spacing = 14.dp) {
    var chosen by rememberSaveable { mutableIntStateOf(0) }
    PageTitle("De or du, à or au?")
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        for ((index, topic) in ArticleRules.topics.withIndex()) ChoiceButton(topic.name, index == chosen, Modifier.weight(1f)) { chosen = index }
    }
    val topic = ArticleRules.topics[chosen]
    Text(topic.summary.shown, Modifier.fillMaxWidth().testTag("guide-summary"), style = Theme.body, color = Theme.text)
    for (rule in topic.rules) ArticleRulePanel(rule)
}
