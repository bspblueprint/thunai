package com.bspblueprint.aihelper.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.bspblueprint.aihelper.daily.DailyList
import com.bspblueprint.aihelper.daily.ListTalk
import com.bspblueprint.aihelper.daily.Lists

/** The user's lists, to look at and tick off in a shop. They are the same that "add milk to my shopping list" fills. */
@Composable
internal fun ListsPage(lists: Lists) {
    Column(Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Note("You can also say \u201cAdd milk to my shopping list\u201d or \u201cWhat's on my list?\u201d. Lists stay on this phone.")
        // the shopping list is there from the beginning
        val shown = lists.all.ifEmpty { listOf(DailyList(ListTalk.SHOPPING, emptyList())) }
        for (l in shown) key(l.name) { OneList(lists, l) }
    }
}

@Composable
private fun OneList(lists: Lists, l: DailyList) {
    var sure by remember { mutableStateOf(false) }
    Card {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(l.name, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
            if (l.items.any { it.done }) TextButton(onClick = { lists.clear(l.name, onlyDone = true) }) { Text("Remove ticked") }
            else if (lists.find(l.name) != null) TextButton(onClick = { if (l.items.isEmpty()) lists.delete(l.name) else sure = true }) { Text("Delete list") }
        }
        // what is still open comes first; the place in the list tells which one was tapped
        for ((i, item) in l.items.withIndex().sortedBy { it.value.done }) key(i, item.text) {
            Row(Modifier.fillMaxWidth().toggleable(item.done, role = Role.Checkbox) { lists.tick(l.name, i, it) }.heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked = item.done, onCheckedChange = null)
                Text(
                    item.text, Modifier.padding(start = 12.dp), textDecoration = if (item.done) TextDecoration.LineThrough else null,
                    color = if (item.done) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                )
            }
        }
        var new by rememberSaveable { mutableStateOf("") }
        val add = { val items = new.split(',').map { it.trim() }.filter { it.isNotEmpty() }; if (items.isNotEmpty()) lists.add(l.name, items); new = "" }
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                new, { new = it.take(200) }, Modifier.weight(1f), singleLine = true, placeholder = { Text("Add something") },
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done), keyboardActions = KeyboardActions(onDone = { add() }),
            )
            TextButton(onClick = add, enabled = new.isNotBlank()) { Text("Add") }
        }
    }
    if (sure) AlertDialog(
        onDismissRequest = { sure = false }, title = { Text("Delete this list?") }, text = { Text("${l.name}, with ${if (l.items.size == 1) "1 thing" else "${l.items.size} things"} on it.") },
        confirmButton = { TextButton(onClick = { sure = false; lists.delete(l.name) }) { Text("Delete") } }, dismissButton = { TextButton(onClick = { sure = false }) { Text("Keep") } },
    )
}

/** One line of why, before Android's own question about the contacts. */
@Composable
internal fun ContactsWhy(why: String, onAnswer: (Boolean) -> Unit) = AlertDialog(
    onDismissRequest = { onAnswer(false) }, title = { Text("Contacts") }, text = { Text(why) },
    confirmButton = { TextButton(onClick = { onAnswer(true) }) { Text("Continue") } }, dismissButton = { TextButton(onClick = { onAnswer(false) }) { Text("Not now") } },
)
