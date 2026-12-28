package com.bspblueprint.aihelper.ui

import android.os.Build
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.bspblueprint.aihelper.Hub
import com.bspblueprint.aihelper.VoiceState
import com.bspblueprint.aihelper.voice.GoogleWay
import com.bspblueprint.aihelper.voice.Packs
import com.bspblueprint.aihelper.voice.TamilFiles
import com.bspblueprint.aihelper.voice.TamilVoice
import com.bspblueprint.aihelper.voice.TamilVoices
import com.bspblueprint.aihelper.voice.Tongue
import com.bspblueprint.aihelper.voice.VoiceFiles
import java.util.Locale

private const val TRY = "Hello. This is how I sound on your phone. Ask me anything, and I will read the answer to you."

/** The voice that reads answers aloud: the phone's own, in English and Tamil. */
@Composable
internal fun VoicePage(hub: Hub) {
    Section("Reading aloud") {
        var speak by remember { mutableStateOf(hub.store.speak) }
        ToggleRow("Read every answer aloud", "Answers to spoken questions are always read aloud.", speak) { speak = it; hub.store.speak = it }
        hub.speakerNote?.let { InfoRow("Voice", it, problem = true) }
    }
    val here = hub.tongues
    Section("English voice") {
        if (here == null) InfoRow("Starting the voice…")
        else if (Tongue.English in here) InfoRow("The phone's own voice", "On this phone") { TextButton(onClick = { hub.speak(TRY) }, modifier = Modifier.semantics { contentDescription = "Play the English voice" }) { Text("Play") } }
        else InfoRow("English", "Not on this phone", problem = true) { TextButton(onClick = { hub.getVoices() }) { Text("Get it") } }
    }
    TamilVoiceSection(hub.tamilVoices, hub.tamilVoice, here?.let { Tongue.Tamil in it }, { hub.chooseTamil(it) }, { if (it != null) hub.tryTamil(it) else hub.speak(Hub.TRY_TAMIL) }) { hub.getVoices() }
    Section { ActionRow("Get more voices", "Opens Android's voice downloads") { hub.getVoices() } }
}

/** Who reads Tamil: each speaker once, with a button to hear them. [here] is whether Tamil can be read on this phone, or null while that isn't known. [onPlay] gets null for a phone that doesn't list its voices. */
@Composable
internal fun TamilVoiceSection(voices: List<TamilVoice>, inUse: String?, here: Boolean?, onPick: (TamilVoice) -> Unit, onPlay: (TamilVoice?) -> Unit, onGet: () -> Unit) =
    Section("Tamil voice", if (voices.any { it.online }) "A voice that needs internet sends what it reads to its maker, for example Google. To read without internet, tap Get more voices." else null) {
        val titles = TamilVoices.titles(voices)
        val usable = voices.count { it.here || it.online }
        voices.forEach { v ->
            val title = titles.getValue(v.name)
            val about = if (v.online) "Needs internet" else if (v.here) "On this phone" else "Not downloaded"
            val button = @Composable {
                if (v.here || v.online) TextButton(onClick = { onPlay(v) }, modifier = Modifier.semantics { contentDescription = "Play $title" }) { Text("Play") }
                else TextButton(onClick = onGet) { Text("Get it") }
            }
            // with only one there is nothing to pick, unless it sends out what it reads
            if (usable == 1 && voices.size == 1 && !v.online) InfoRow(title, about, end = button)
            else PickRow(title, about, v.name == inUse, v.here || v.online, { onPick(v) }, button)
        }
        if (voices.isEmpty()) when (here) {
            null -> InfoRow("Starting the voice…")
            true -> InfoRow("The phone's own voice", "On this phone") { TextButton(onClick = { onPlay(null) }, modifier = Modifier.semantics { contentDescription = "Play the Tamil voice" }) { Text("Play") } }
            false -> InfoRow("Tamil", "Not on this phone", problem = true) { TextButton(onClick = onGet) { Text("Get it") } }
        }
    }

/** Turning spoken questions into text. */
@Composable
internal fun SpeechPage(hub: Hub) {
    LaunchedEffect(Unit) { hub.google.look() }
    GoogleSection(hub.google.way, hub.useGoogle, hub.google.packs, hub.google.hears, hub.google.getting, hub.google.last, hub.google.refused, { hub.chooseGoogle(it) }) { if (Build.VERSION.SDK_INT >= 33) hub.google.download("en") }
    Section("Thunai's own speech to text", if (hub.google.way != GoogleWay.None && hub.useGoogle) "It works on this phone, without internet. It hears whenever Google's can't." else "Your words are turned into text on this phone, without internet.") {
        val size = mb(VoiceFiles.parakeet.bytes)
        when (val v = hub.voice) {
            VoiceState.Off -> FreeRow { RowText("English", "For the microphone and the live chat"); Button(onClick = { hub.enableVoice() }) { Text("Download ($size)") } }
            VoiceState.Loading -> InfoRow("English", "Starting…")
            VoiceState.Ready -> InfoRow("English", if (hub.oldListener) "On this phone, in the older and slower form" else "On this phone, for the microphone and the live chat") {
                DeleteButton("Delete English", "This frees $size. The microphone and the live chat then don't work until you download it again.") { hub.deleteListener() }
            }
            else -> FreeRow { RowText("English", null); Fetch(v, onRetry = { hub.enableVoice() }) }
        }
        hub.newListener?.let { FreeRow { RowText("Faster English", "It takes over once it is downloaded ($size, over Wi-Fi)."); Fetch(it, onRetry = { hub.getNewListener() }, onNow = { hub.getNewListener() }) } }
        val d = hub.tamilDownload
        if (hub.tamilReady) InfoRow("Tamil", "On this phone, for the live chat") {
            DeleteButton("Delete Tamil", "This frees ${mb(TamilFiles.bytes)}. The live chat then hears only English until you download it again.", !hub.callOn) { hub.deleteTamil() }
        } else FreeRow {
            RowText("Tamil", if (d == null) "For the live chat" else "Downloading: ${d.percent}%" + if (d.paused) " (waiting for the network)" else if (d.checking) " (checking the file)" else "")
            if (d == null) Button(onClick = { hub.downloadTamil() }) { Text("Download (${mb(TamilFiles.bytes)})") }
            else { LinearProgressIndicator(progress = { d.percent / 100f }, modifier = Modifier.fillMaxWidth()); TextButton(onClick = { hub.deleteTamil() }) { Text("Cancel") } }
        }
        hub.tamilProblem?.let { InfoRow("Tamil", it, problem = true) }
    }
    Section("Tamil in the live chat") {
        InfoRow("Speak Tamil, English or both", "Thunai hears which one it is. The button next to End fixes the language.")
        InfoRow("Memory", "Up to 500 MB, only while the live chat is open")
    }
}

/** Who turns speech into text: Google's, where the phone has one that suits, or only Thunai's own. */
@Composable
internal fun GoogleSection(way: GoogleWay, on: Boolean, packs: Packs?, hears: Boolean, getting: Int?, last: String?, refused: Boolean, onPick: (Boolean) -> Unit, onGet: () -> Unit) {
    if (way == GoogleWay.None) {
        if (refused) Section("Who hears you") { InfoRow("Thunai's own speech to text", "Google's on this phone can use the internet. So that your voice stays here, Thunai doesn't use it.") }
        return
    }
    val online = way == GoogleWay.Online
    Section("Who hears you", if (online && on) "With internet, what you say goes to Google while Thunai listens. Without internet, Thunai's own speech to text hears you, and nothing is sent." else null) {
        PickRow("Google for English, Thunai for Tamil", if (online) "Google usually gets more English words right. It needs internet: your English goes to Google." else "Google usually gets more English words right. It works on this phone: your voice stays here.", on, onPick = { onPick(true) })
        PickRow("Only Thunai's own", "Always on this phone", !on, onPick = { onPick(false) })
        if (!online && on) {
            val here = packs?.of("en"); val better = packs?.better("en")
            when {
                packs == null -> InfoRow("Google's English", "Looking for it…")
                getting != null -> FreeRow { RowText("Google's English", "Downloading: $getting%"); LinearProgressIndicator(progress = { getting / 100f }, modifier = Modifier.fillMaxWidth()) }
                here == null && hears -> InfoRow("Google's English", "On this phone")
                here == null && better == null -> InfoRow("Google's English", "Not available on this phone. Thunai's own speech to text hears you.", problem = true)
                else -> InfoRow("Google's English" + (here ?: better)?.let { " (${country(it)})" }, if (here != null) "On this phone" + (better?.let { ". English (${country(it)}) can be downloaded." } ?: "") else "Not on this phone yet. Until then, Thunai's own hears you.", problem = here == null) {
                    if (better != null) TextButton(onClick = onGet, modifier = Modifier.semantics { contentDescription = "Download Google's English" }) { Text("Get it") }
                }
            }
        }
        if (on) InfoRow("Tamil", if (online) "Thunai's own hears it, on this phone. In the live chat, tap Auto until it shows \u0BA4\u0BAE\u0BBF\u0BB4\u0BCD." else "Thunai's own hears it, on this phone.")
        if (on && last != null) InfoRow("Last time", last)
    }
}

/** "en-IN" as people say it. */
private fun country(tag: String) = Locale.forLanguageTag(tag).getDisplayCountry(Locale.ENGLISH).ifEmpty { tag }

/** How a download stands. [onNow] starts it again without waiting for Wi-Fi. */
@Composable
private fun Fetch(s: VoiceState, onRetry: () -> Unit, onNow: (() -> Unit)? = null) {
    when (s) {
        is VoiceState.Downloading -> {
            Text("Downloading: ${s.percent}%" + if (s.paused) " (waiting for the network)" else "", style = MaterialTheme.typography.labelMedium)
            LinearProgressIndicator(progress = { s.percent / 100f }, modifier = Modifier.fillMaxWidth())
            if (s.paused && onNow != null) TextButton(onClick = onNow) { Text("Download now") }
        }
        is VoiceState.Unpacking -> {
            Text("Unpacking: ${s.percent}%. Keep the app open.", style = MaterialTheme.typography.labelMedium)
            LinearProgressIndicator(progress = { s.percent / 100f }, modifier = Modifier.fillMaxWidth())
        }
        is VoiceState.Problem -> { Text(s.message, color = MaterialTheme.colorScheme.error); Button(onClick = onRetry) { Text("Try again") } }
        else -> Text("Starting…")
    }
}
