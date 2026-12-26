package com.bspblueprint.aihelper.ui

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.bspblueprint.aihelper.Assistant
import com.bspblueprint.aihelper.Hub
import com.bspblueprint.aihelper.Hurdle
import com.bspblueprint.aihelper.ModelState
import com.bspblueprint.aihelper.VoiceState
import com.bspblueprint.aihelper.voice.Speaks
import com.bspblueprint.aihelper.voice.VoiceFiles

/** The live chat over the lock screen. It shows only what is said in it, and closes with it. */
@Composable
fun LockedScreen(hub: Hub, onUnlock: () -> Unit, onClose: () -> Unit) {
    // what needs an unlocked phone was asked: Android asks for the code
    LaunchedEffect(hub.forUnlocked) { if (hub.forUnlocked != null) onUnlock() }
    var began by remember { mutableStateOf(false) }
    LaunchedEffect(hub.callOn) { if (hub.callOn) began = true else if (began) onClose() }
    val hurdle = hub.assistant.hurdle
    if (hurdle != null) return Message(hurdleText(hub, hurdle, locked = true)) { Button(onClick = onUnlock) { Text("Unlock") }; TextButton(onClick = onClose) { Text("Close") } }
    // before it begins, nothing of a live chat that was on earlier may show
    if (!hub.callOn || !hub.locked) return Message("One moment…") {}
    CallView(
        hub.callPhase, hub.callHeard, hub.callReply, { hub.micLevel }, { hub.interrupt() }, { hub.endCall() },
        speaks = if (hub.tamilReady) hub.speaks else Speaks.English, onSpeaks = { if (hub.tamilReady) hub.nextSpeaks() }, onAway = null,
    ) {
        if (hub.model == ModelState.Loading) LoadingBar(hub.loadPart)
        Text("The phone is locked. Ask general questions, or unlock it for your chats, notes, apps and alarms.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
        TextButton(onClick = onUnlock) { Text("Unlock") }
    }
}

/** Why it can't be talked to. The way out of it is a button. */
internal fun hurdleText(hub: Hub, h: Hurdle, locked: Boolean = false): String = when (h) {
    Hurdle.Microphone -> if (locked) "I can't hear you, because Thunai may not use the microphone. Unlock the phone to allow it." else "I can't hear you, because Thunai may not use the microphone."
    Hurdle.Speech -> when (val v = hub.voice) {
        is VoiceState.Downloading -> "I can't understand speech yet. That part is being downloaded: ${v.percent}%." + if (v.paused) " It waits for the network." else ""
        is VoiceState.Unpacking -> "I can't understand speech yet. That part is being unpacked: ${v.percent}%."
        is VoiceState.Problem -> v.message
        else -> "I can't understand speech yet. That part isn't on this phone (${mb(VoiceFiles.parakeet.bytes)})."
    }
    Hurdle.Models -> (hub.model as? ModelState.Problem)?.message ?: "I can't answer yet, because the models aren't on this phone." + if (hub.downloads.isNotEmpty()) " They are being downloaded." else ""
}

/** After the assistant button, when the live chat couldn't begin. */
@Composable
internal fun HurdleScreen(hub: Hub) {
    val a = hub.assistant; val context = LocalContext.current
    val close = { a.hurdle = null }
    BackHandler { close() }
    val now = a.now()
    Message(if (now == null) "Ready." else hurdleText(hub, now)) {
        when (now) {
            null -> Button(onClick = { a.talk() }) { Text("Start talking") }
            Hurdle.Microphone -> Button(onClick = { runCatching { context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}"))) } }) { Text("Allow it under Permissions") }
            Hurdle.Speech -> when (val v = hub.voice) {
                is VoiceState.Downloading -> LinearProgressIndicator(progress = { v.percent / 100f }, modifier = Modifier.fillMaxWidth())
                VoiceState.Off, is VoiceState.Problem -> Button(onClick = { hub.enableVoice() }) { Text("Download it") }
                else -> {}
            }
            // the chat has the download, and what else can be done
            Hurdle.Models -> Button(onClick = close) { Text("Show me") }
        }
        TextButton(onClick = close) { Text("Close") }
    }
}

@Composable
private fun Message(text: String, buttons: @Composable () -> Unit) {
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(Modifier.fillMaxSize().safeDrawingPadding().verticalScroll(rememberScrollState()).padding(24.dp), Arrangement.spacedBy(16.dp, Alignment.CenterVertically), Alignment.CenterHorizontally) {
            RobotHead(88.dp)
            Text(text, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
            buttons()
        }
    }
}

/** In the chat, after the first live chat, and never again. */
@Composable
internal fun AssistantOffer(hub: Hub, onShow: () -> Unit) {
    var was by remember { mutableStateOf(false) }
    LaunchedEffect(hub.callOn) { if (hub.callOn) was = true else if (was) { was = false; hub.assistant.offerOnce() } }
    if (hub.assistant.offered) OfferView({ hub.assistant.offerAnswered() }) { hub.assistant.offerAnswered(); onShow() }
}

@Composable
internal fun OfferView(onNo: () -> Unit, onShow: () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)) {
        Text("Holding the power button can open Thunai, already listening.", style = MaterialTheme.typography.bodyMedium)
        Row { TextButton(onClick = onShow) { Text("Show me how") }; TextButton(onClick = onNo) { Text("No, thanks") } }
    }
}

@Composable
internal fun AssistantPage(hub: Hub) { val context = LocalContext.current; AssistantView(hub.assistant.chosen) { Assistant.openChoice(context) } }

@Composable
internal fun AssistantView(chosen: Boolean, onChoose: () -> Unit) {
    Card {
        Text(if (chosen) "Thunai is this phone's assistant" else "Thunai isn't this phone's assistant", fontWeight = FontWeight.Medium)
        Note(if (chosen) "Hold the power button, or swipe up from a lower corner: Thunai opens and listens." else "Once it is, holding the power button or swiping up from a lower corner opens Thunai, and it listens at once.")
        if (chosen) OutlinedButton(onClick = onChoose) { Text("Change it in Android's settings") } else Button(onClick = onChoose) { Text("Choose Thunai in Android's settings") }
        Note(if (chosen) "The assistant you had before no longer opens this way. To go back, choose it there again." else "On Android's page, tap the default assistant app and pick Thunai. The assistant you have now, such as Gemini, then no longer opens this way. You can go back on the same page at any time.")
    }
    Heading("If the button still does something else")
    Card {
        Column { Text("Pixel", style = MaterialTheme.typography.bodyMedium); Note("Settings, System, Gestures, Press and hold power button: pick Digital assistant. The corner swipe is under Navigation mode, in the settings of Gesture navigation.") }
        Column { Text("Realme", style = MaterialTheme.typography.bodyMedium); Note("Settings, Convenience tools: switch on the row that wakes the assistant with the power button. If that still opens Google's, use the corner swipe.") }
        Column { Text("Android says it's a restricted setting", style = MaterialTheme.typography.bodyMedium); Note("Open Thunai's App info, tap the three dots, then Allow restricted settings, and choose it again.") }
    }
    Heading("Good to know")
    Card {
        Note("Nothing listens or runs for this while it waits, so it uses no battery. The microphone is on only while the live chat is open.")
        Note("While the phone is locked, it answers general questions and sums, the time and the date. Your chats, notes, apps, alarms and live prices wait until you unlock it. It stops after 40 seconds without a word.")
        Note("Android can show an assistant what is on the screen. Thunai doesn't look at it. You can also switch that off on Android's page.")
    }
}
