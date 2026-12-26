package com.bspblueprint.aihelper.ui

import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import com.bspblueprint.aihelper.Hub
import com.bspblueprint.aihelper.TapeState

/** What helps with questions about shares. */
@Composable
internal fun SharesPage(hub: Hub) {
    TapeSection(hub.tape, { hub.connectTape() }, { hub.stopTape() }, { hub.disconnectTape() })
}

/** The owner's account at Tickertape, for questions about which shares to buy. */
@Composable
internal fun TapeSection(state: TapeState, connect: () -> Unit, stop: () -> Unit, disconnect: () -> Unit) =
    Section("Tickertape", "You sign in on Tickertape's own page, so Thunai never sees your password. It asks only for market data: it can't see your portfolio or place orders. You can also end the access in Tickertape.") {
        when (state) {
            TapeState.On -> InfoRow("Connected", "Thunai searches the 500 biggest companies.") { TextButton(onClick = disconnect) { Text("Disconnect") } }
            TapeState.Signing -> InfoRow("Waiting for you to sign in…", "Sign in on Tickertape's page in your browser, allow Thunai, then come back.") { TextButton(onClick = stop) { Text("Cancel") } }
            else -> {
                (state as? TapeState.Problem)?.let { InfoRow("Couldn't connect", it.message, problem = true) }
                FreeRow { RowText("Not connected", "With your account, Thunai chooses among 500 companies. Without it, among about 25 well-known ones."); Button(onClick = connect) { Text("Connect Tickertape") } }
            }
        }
    }
