package com.bspblueprint.aihelper.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.bspblueprint.aihelper.R

// Every page of Settings is made of these: sections, each with a heading, its rows on one card, and at most one short note under it.

/** A part of a page. Whatever stands directly in [rows] is a row, with a thin line between it and the next. */
@Composable
internal fun Section(title: String? = null, note: String? = null, rows: @Composable () -> Unit) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        title?.let { Text(it, Modifier.padding(start = 16.dp, top = 8.dp).semantics { heading() }, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary) }
        Surface(Modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.surfaceVariant, contentColor = MaterialTheme.colorScheme.onSurface, shape = MaterialTheme.shapes.large) { Lined(rows) }
        note?.let { Text(it, Modifier.padding(horizontal = 16.dp), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
    }
}

/** The rows under each other, with a line above each but the first. */
@Composable
private fun Lined(rows: @Composable () -> Unit) {
    val line = MaterialTheme.colorScheme.outlineVariant
    val at = remember { mutableStateOf(emptyList<Int>()) }
    Layout(rows, Modifier.fillMaxWidth().drawWithContent {
        drawContent()
        at.value.forEach { y -> drawLine(line, Offset(16.dp.toPx(), y.toFloat()), Offset(size.width - 16.dp.toPx(), y.toFloat()), 1.dp.toPx()) }
    }) { children, limits ->
        val placed = children.map { it.measure(limits.copy(minHeight = 0)) }.filter { it.height > 0 }
        val tops = placed.runningFold(0) { y, p -> y + p.height }
        layout(limits.maxWidth, tops.last()) { placed.forEachIndexed { i, p -> p.place(0, tops[i]) }; at.value = tops.drop(1).dropLast(1) }
    }
}

/** What a row says: its name, and in a second line what it is set to or what it does. */
@Composable
internal fun RowText(title: String, about: String?, modifier: Modifier = Modifier, color: Color = Color.Unspecified, problem: Boolean = false) {
    Column(modifier) {
        Text(title, style = MaterialTheme.typography.bodyLarge, color = color)
        about?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = if (problem) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant) }
    }
}

/** A row that only tells something, with room for a button at its [end]. */
@Composable
internal fun InfoRow(title: String, about: String? = null, problem: Boolean = false, end: @Composable () -> Unit = {}) {
    Row(Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        RowText(title, about, Modifier.weight(1f).padding(end = 8.dp), problem = problem); end()
    }
}

/** A row that does something when it is tapped. [danger] is for what can't be undone. */
@Composable
internal fun ActionRow(title: String, about: String? = null, enabled: Boolean = true, danger: Boolean = false, onClick: () -> Unit) {
    val color = if (danger) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
    Row(Modifier.fillMaxWidth().clickable(enabled = enabled, role = Role.Button, onClick = onClick).heightIn(min = 56.dp).padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        RowText(title, about, color = if (enabled) color else color.copy(alpha = 0.4f))
    }
}

/** A row that deletes something, after asking once more. */
@Composable
internal fun DeleteRow(title: String, about: String, ask: String, enabled: Boolean = true, onYes: () -> Unit) {
    var asking by rememberSaveable { mutableStateOf(false) }
    ActionRow(title, about, enabled, danger = true) { asking = true }
    if (asking) AskFirst(title, ask, { asking = false }, onYes)
}

/** The same as a button at the end of a row. */
@Composable
internal fun DeleteButton(what: String, ask: String, enabled: Boolean = true, onYes: () -> Unit) {
    var asking by rememberSaveable { mutableStateOf(false) }
    TextButton(onClick = { asking = true }, enabled = enabled, modifier = Modifier.semantics { contentDescription = what }) { Text("Delete", color = MaterialTheme.colorScheme.error.copy(alpha = if (enabled) 1f else 0.4f)) }
    if (asking) AskFirst(what, ask, { asking = false }, onYes)
}

@Composable
private fun AskFirst(title: String, ask: String, close: () -> Unit, onYes: () -> Unit) = AlertDialog(
    onDismissRequest = close, title = { Text("$title?") }, text = { Text(ask) },
    confirmButton = { TextButton(onClick = { close(); onYes() }) { Text("Delete", color = MaterialTheme.colorScheme.error) } },
    dismissButton = { TextButton(onClick = close) { Text("Cancel") } },
)

@Composable
internal fun ToggleRow(title: String, about: String? = null, on: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().toggleable(on, role = Role.Switch, onValueChange = onChange).heightIn(min = 56.dp).padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        RowText(title, about, Modifier.weight(1f).padding(end = 16.dp)); Switch(checked = on, onCheckedChange = null)
    }
}

/** One of several choices, with room for a button at its [end]. */
@Composable
internal fun PickRow(title: String, about: String? = null, picked: Boolean, enabled: Boolean = true, onPick: () -> Unit, end: (@Composable () -> Unit)? = null) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Row(Modifier.weight(1f).selectable(picked, enabled = enabled, role = Role.RadioButton, onClick = onPick).heightIn(min = 56.dp).padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            RadioButton(selected = picked, onClick = null, enabled = enabled); RowText(title, about, Modifier.padding(start = 16.dp))
        }
        end?.let { Box(Modifier.padding(end = 8.dp)) { it() } }
    }
}

/** A row that opens to show [more], for what few people look for. */
@Composable
internal fun MoreRow(title: String, about: String? = null, more: @Composable ColumnScope.() -> Unit) {
    var open by rememberSaveable { mutableStateOf(false) }
    Column {
        Row(Modifier.fillMaxWidth().clickable(role = Role.Button, onClickLabel = if (open) "Close" else "Open") { open = !open }.heightIn(min = 56.dp).padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            RowText(title, about, Modifier.weight(1f).padding(end = 16.dp))
            Icon(painterResource(R.drawable.ic_next), contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp).rotate(if (open) -90f else 90f))
        }
        AnimatedVisibility(open) { Column(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 14.dp), Arrangement.spacedBy(10.dp), content = more) }
    }
}

/** Anything else that stands among the rows, such as a download with its button. */
@Composable
internal fun FreeRow(content: @Composable ColumnScope.() -> Unit) = Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp), Arrangement.spacedBy(8.dp), content = content)
