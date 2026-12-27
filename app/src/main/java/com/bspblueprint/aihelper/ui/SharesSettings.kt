package com.bspblueprint.aihelper.ui

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.bspblueprint.aihelper.Hub
import com.bspblueprint.aihelper.TapeState
import com.bspblueprint.aihelper.web.TypedShares

/** What helps with questions about shares. */
@Composable
internal fun SharesPage(hub: Hub) {
    TapeSection(hub.tape, hub.tapeSeesMine, hub.tapeLink::connect, hub.tapeLink::again, hub.tapeLink::stop, hub.tapeLink::disconnect)
    OwnSharesSection(hub.typedShares, hub.tapeSeesMine) { hub.keepShares(it) }
}

/** The owner's account at Tickertape, for questions about which shares to buy, and about those they own if they choose so. */
@Composable
internal fun TapeSection(state: TapeState, mine: Boolean, connect: (mine: Boolean) -> Unit, again: () -> Unit, stop: () -> Unit, disconnect: () -> Unit) =
    Section("Tickertape", "You sign in on Tickertape's own page, so Thunai never sees your password, and it can't place orders. You can also end the access in Tickertape.") {
        when (state) {
            TapeState.On -> {
                InfoRow(if (mine) "Connected, with your stocks" else "Connected, without your stocks", if (mine) "Ask \u201creview my portfolio\u201d or \u201csort my stocks by P/E\u201d. It can also read your watchlist and saved screens." else "Thunai searches and sorts companies. Ask \u201ctop IT stocks by ROE\u201d.")
                if (!mine) ActionRow("Let it read my stocks too") { connect(true) }
                ActionRow("Disconnect", onClick = disconnect)
            }
            TapeState.Signing, TapeState.Interrupted -> {
                if (state == TapeState.Signing) InfoRow("Waiting for you to sign in…", "Sign in on Tickertape's page in your browser, allow Thunai, then come back.")
                else InfoRow("Not connected yet", "Android closed Thunai while you were signing in. Go back to your browser and reload the page there. If that doesn't help, open the sign-in page again.", problem = true)
                ActionRow("Open the sign-in page again", onClick = again)
                ActionRow("Cancel", onClick = stop)
            }
            else -> {
                (state as? TapeState.Problem)?.let { InfoRow("Couldn't connect", it.message, problem = true) }
                FreeRow {
                    RowText("Not connected", "With your account, Thunai chooses among 500 companies and sorts shares as you ask. Without it, it chooses among about 25 well-known ones. \u201cWith my stocks\u201d also lets it read your watchlist and saved screens.")
                    Button(onClick = { connect(true) }) { Text("Connect, with my stocks") }
                    TextButton(onClick = { connect(false) }) { Text("Connect, without my stocks") }
                }
            }
        }
    }

/** For those who don't want to connect an account, or whose broker isn't linked there. */
@Composable
internal fun OwnSharesSection(kept: String, fromTape: Boolean, save: (String) -> Unit) =
    Section("Shares you own", if (fromTape) "Tickertape already tells Thunai what you own. This list is used only when Tickertape doesn't answer." else "It stays on this phone, locked.") {
        FreeRow {
            var text by remember(kept) { mutableStateOf(kept) }; val read = remember(text) { TypedShares.read(text) }
            RowText("Your own list", "One on each line: name, how many, and the price you paid. You can also paste your broker's list.")
            OutlinedTextField(text, { text = it }, Modifier.fillMaxWidth(), placeholder = { Text("ITC 10 at 400\nInfosys 5 at 1,500") }, minLines = 3, maxLines = 10)
            if (text.isNotBlank()) Note("${read.all.size} understood" + if (read.unread.isEmpty()) "" else ". Not understood: ${read.unread.take(3).joinToString("; ") { it.take(40) }}")
            Row {
                TextButton(onClick = { save(text) }, enabled = text.trim() != kept && read.all.isNotEmpty()) { Text("Save") }
                if (kept.isNotEmpty()) DeleteButton("Delete your list", "Thunai then no longer knows what you own" + if (fromTape) ", except from Tickertape." else ".") { save("") }
            }
        }
    }
