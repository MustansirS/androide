package com.frenchgate.app.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.frenchgate.app.art.Theme

/** Rows of options on one plate, with a title above and an explanation below. */
@Composable
fun FormGroup(title: String? = null, footer: String? = null, footerIsBad: Boolean = false, rows: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxWidth(), Arrangement.spacedBy(6.dp)) {
        title?.let { SectionLabel(it) }
        Column(
            Modifier.fillMaxWidth().background(Theme.panel, PlateShape()).border(1.5.dp, Theme.line.copy(alpha = 0.55f), PlateShape()).padding(horizontal = 16.dp, vertical = 6.dp),
            content = rows,
        )
        footer?.let { Caption(it, Modifier.padding(horizontal = 16.dp), if (footerIsBad) Theme.bad else Theme.muted) }
    }
}

@Composable
private fun RowLabel(title: String, details: String?, modifier: Modifier) = Column(modifier, Arrangement.spacedBy(2.dp)) {
    Text(title, style = Theme.body, color = Theme.text)
    details?.let { Caption(it) }
}

private fun Modifier.formRow() = fillMaxWidth().heightIn(min = 52.dp).padding(vertical = 4.dp)

@Composable
fun ToggleRow(title: String, isOn: Boolean, modifier: Modifier = Modifier, details: String? = null, onChange: (Boolean) -> Unit) =
    Row(modifier.toggleable(isOn, role = Role.Switch, onValueChange = onChange).formRow(), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
        RowLabel(title, details, Modifier.weight(1f))
        Switch(isOn, null, colors = SwitchDefaults.colors(
            checkedTrackColor = Theme.good, checkedThumbColor = Theme.onAction,
            uncheckedTrackColor = Theme.background, uncheckedThumbColor = Theme.muted, uncheckedBorderColor = Theme.muted))
    }

@Composable
fun StepperRow(title: String, value: Int, range: IntRange, step: Int = 1, onChange: (Int) -> Unit) =
    Row(Modifier.formRow(), verticalAlignment = Alignment.CenterVertically) {
        RowLabel(title, null, Modifier.weight(1f))
        IconButton(Icons.less, "Fewer", { onChange((value - step).coerceIn(range)) }, isEnabled = value > range.first)
        IconButton(Icons.more, "More", { onChange((value + step).coerceIn(range)) }, isEnabled = value < range.last)
    }

@Composable
fun <T> ChoiceRow(title: String, chosen: T, choices: List<Pair<T, String>>, modifier: Modifier = Modifier, onChange: (T) -> Unit) {
    var isOpen by remember { mutableStateOf(false) }
    val name = choices.firstOrNull { it.first == chosen }?.second ?: ""
    Row(modifier.clickable(role = Role.DropdownList) { isOpen = true }.semantics(mergeDescendants = true) { stateDescription = name }.formRow(),
        Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
        Text(title, style = Theme.body, color = Theme.text)
        Box(Modifier.weight(1f), Alignment.CenterEnd) {
            Text(name, style = Theme.body, color = Theme.action, textAlign = TextAlign.End)
            DropdownMenu(isOpen, { isOpen = false }, containerColor = Theme.panel, border = BorderStroke(1.dp, Theme.line)) {
                for ((choice, label) in choices) DropdownMenuItem(
                    { Text(label, style = Theme.body, color = if (choice == chosen) Theme.action else Theme.text) },
                    { isOpen = false; onChange(choice) },
                    leadingIcon = { if (choice == chosen) Icon(Icons.right, Theme.action) })
            }
        }
    }
}

@Composable
fun FormLink(title: String, value: String = "", modifier: Modifier = Modifier, onClick: () -> Unit) =
    Row(modifier.clickable(role = Role.Button, onClick = onClick).formRow(), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
        Text(title, Modifier.weight(1f), style = Theme.body, color = Theme.text)
        Text(value, style = Theme.body, color = Theme.muted)
        Icon(Icons.forward, Theme.action)
    }
