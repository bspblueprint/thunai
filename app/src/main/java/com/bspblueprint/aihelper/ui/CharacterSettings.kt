package com.bspblueprint.aihelper.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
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
import com.bspblueprint.aihelper.Hub

/** One thing the character can be seen doing on its page of Settings. */
internal class Act(val says: String, val mood: Mood, val feeling: Feeling = Feeling.None)

/** What a tap on the large picture goes through, in this order. The last ones only when it shows feelings. */
internal val ACTS = listOf(
    Act("Resting", Mood.Idle), Act("Listening", Mood.Attentive), Act("Thinking", Mood.Thinking), Act("Speaking", Mood.Speaking),
    Act("Hello", Mood.Idle, Feeling.Hello), Act("Happy", Mood.Speaking, Feeling.Happy), Act("Laughing", Mood.Speaking, Feeling.Laughing),
    Act("Asking you", Mood.Speaking, Feeling.Curious), Act("Surprised", Mood.Speaking, Feeling.Surprised), Act("Sorry", Mood.Speaking, Feeling.Sorry),
)
private const val PLAIN_ACTS = 4

@Composable
internal fun CharacterPage(hub: Hub) = CharacterChoices(hub.character, { hub.chooseCharacter(it) }, hub.lively, { hub.chooseLively(it) })

@Composable
internal fun CharacterChoices(picked: Puppet, onPick: (Puppet) -> Unit, lively: Boolean, onLively: (Boolean) -> Unit) {
    var tapped by rememberSaveable { mutableStateOf(0) }
    val act = ACTS[tapped % if (lively) ACTS.size else PLAIN_ACTS]
    Section {
        FreeRow {
            Column(
                Modifier.fillMaxWidth().clickable(role = Role.Button, onClickLabel = "Show the next expression") { tapped++ },
                Arrangement.spacedBy(6.dp), Alignment.CenterHorizontally,
            ) {
                LiveCharacter(picked, act.mood, { 0.2f }, Modifier.fillMaxWidth().height(180.dp).semantics { contentDescription = picked.title }, feeling = act.feeling, lively = lively)
                Text(act.says, style = MaterialTheme.typography.titleSmall)
                Text("Tap to see another", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
    Section("Character", "It is the one you see in the live chat and in the floating bubble.") {
        Puppet.entries.forEach { c ->
            PickRow(c.title, c.about, picked == c, onPick = { onPick(c) }) {
                // the picture picks it too
                Box(Modifier.clickable(onClickLabel = "Pick ${c.title}") { onPick(c) }) { TalkingHead(c, Mood.Idle, { 0f }, 52.dp, still = Face()) }
            }
        }
    }
    Section("Expressions") {
        ToggleRow("Show feelings", "It looks happy, puzzled or sorry with what is said, waves, winks and dozes off. Off shows only listening, thinking and speaking.", lively, onLively)
    }
}
