package com.bspblueprint.aihelper.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.bspblueprint.aihelper.notes.Kept
import com.bspblueprint.aihelper.notes.NoteDates
import com.bspblueprint.aihelper.notes.NoteKeeper
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** How notes come about, above their list. */
@Composable
internal fun RememberedCard(any: Boolean, onAdd: () -> Unit) = Card {
    Text("Say or type \u201cRemember that my exam is on 2 February\u201d, and ask weeks later: \u201cWhen is my exam?\u201d", style = MaterialTheme.typography.bodyMedium)
    Note(
        (if (any) "Tap a note to change it. " else "") + "Notes stay on this phone when Thunai is updated, and are gone when it is uninstalled. They don't ring: for that, say \u201cremind me\u201d. " +
            "Don't put passwords or PINs in them. A chat in which you said something keeps those words until you delete the chat.",
    )
    TextButton(onClick = onAdd) { Text("Add a note") }
}

/** One note: its words, the day they mean, and when it was saved. */
@Composable
internal fun RememberedRow(k: Kept, onOpen: () -> Unit, onDelete: () -> Unit) {
    val today = LocalDate.now()
    Row(Modifier.fillMaxWidth().clickable(role = Role.Button, onClickLabel = "Change", onClick = onOpen).heightIn(min = 56.dp).padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(k.text)
            NoteKeeper.daysOf(k, today).let { if (it.isNotEmpty()) Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary) }
            Note("Saved on " + NoteDates.short(Instant.ofEpochMilli(k.saved).atZone(ZoneId.systemDefault()).toLocalDate(), false))
        }
        TextButton(onClick = onDelete, modifier = Modifier.semantics { contentDescription = "Delete ${k.text}" }) { Text("Delete") }
    }
}

/** Writes a new note, or changes [k]. [onSave] says what is wrong, or null when it is saved. */
@Composable
internal fun NoteDialog(k: Kept?, onSave: (String) -> String?, onClose: () -> Unit) {
    var text by rememberSaveable(k?.id) { mutableStateOf(k?.text.orEmpty()) }
    var problem by rememberSaveable(k?.id) { mutableStateOf<String?>(null) }
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(if (k == null) "New note" else "Change the note") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(text, { text = it; problem = null }, Modifier.fillMaxWidth(), placeholder = { Text("The spare key is with Ravi") }, minLines = 2, maxLines = 6)
                problem?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = { TextButton(onClick = { problem = onSave(text); if (problem == null) onClose() }) { Text("Save") } },
        dismissButton = { TextButton(onClick = onClose) { Text("Cancel") } },
    )
}

/** Nothing is deleted at one tap. */
@Composable
internal fun ForgetDialog(k: Kept, onDelete: () -> Unit, onClose: () -> Unit) = AlertDialog(
    onDismissRequest = onClose,
    title = { Text("Delete this note?") },
    text = { Text(k.text + "\n\nIt can't be brought back.") },
    confirmButton = { TextButton(onClick = { onDelete(); onClose() }) { Text("Delete") } },
    dismissButton = { TextButton(onClick = onClose) { Text("Cancel") } },
)
