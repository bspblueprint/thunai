package com.bspblueprint.aihelper.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.bspblueprint.aihelper.HelpExamples

/** What can be asked, with examples. [onPick] gets the one that was tapped; nothing is sent from here. */
@Composable
internal fun HelpPage(onPick: (String) -> Unit) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Note("Tap an example to put it in the text box. Change it as you like, then send it.")
        for (g in HelpExamples.groups) Section(g.title) {
            for (e in g.examples) ActionRow(e.text, e.about) { onPick(e.text) }
        }
    }
}
