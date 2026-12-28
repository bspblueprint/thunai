package com.bspblueprint.aihelper.ui

import com.bspblueprint.aihelper.voice.GoogleWay
import android.os.Build
import android.app.Activity
import android.os.SystemClock
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.bspblueprint.aihelper.Hub
import com.bspblueprint.aihelper.ModelState
import com.bspblueprint.aihelper.R
import com.bspblueprint.aihelper.voice.Speaks
import com.bspblueprint.aihelper.voice.TamilFiles
import com.bspblueprint.aihelper.web.PlanCard
import com.bspblueprint.aihelper.web.ReviewCard
import com.bspblueprint.aihelper.web.StockCard
import kotlinx.coroutines.delay

/** The same red in the light and in the dark, as on the phone's own call screen. */
internal val EndRed = Color(0xFFC93B33)

/** The live voice chat: a character that listens, thinks and speaks, with what was said under it. */
@Composable
fun CallScreen(hub: Hub) {
    var asked by remember { mutableStateOf(false) }
    val screen = LocalContext.current as? Activity
    // without the bubble it goes on as well, with only a notification to see
    val onAway: () -> Unit = { if (hub.bubbleAllowed) screen?.moveTaskToBack(true) else hub.offerBubble(true) }
    CallView(hub.callPhase, hub.callHeard, hub.callReply, { hub.micLevel }, { hub.interrupt() }, { hub.endCall() }, speaks = if (hub.tamilReady) hub.speaks else Speaks.English, onSpeaks = { if (hub.tamilReady) hub.nextSpeaks() else asked = !asked }, onAway = onAway, title = hub.practice?.let { "English practice" + (if (it.isEmpty()) "" else ": $it") + if (hub.hearsOnline) " · Google hears you, online" else "" } ?: liveTitle(hub), by = hub.heardBy, who = hub.character, lively = hub.lively) {
        // called with the assistant button before they were there
        if (hub.model == ModelState.Loading) LoadingBar(hub.loadPart)
        HearsNote(hub)
        GoogleEnglishOffer(hub)
        val d = hub.tamilDownload
        val small = MaterialTheme.typography.bodySmall
        hub.messages.lastOrNull()?.status?.let { s -> Column(Modifier.fillMaxWidth().heightIn(max = 300.dp).verticalScroll(remember(s) { ScrollState(0) })) { StatusView(s) } }
        hub.messages.lastOrNull()?.table?.let { t -> Column(Modifier.fillMaxWidth().heightIn(max = 300.dp).verticalScroll(remember(t) { ScrollState(0) })) { TableView(t) } }
        hub.batteryWarning.level?.let { Text("Battery is at $it%. Please charge your phone.", style = small, color = MaterialTheme.colorScheme.error, textAlign = TextAlign.Center) }
        // what was just said about a company, to look at
        val cards = hub.messages.lastOrNull()?.cards.orEmpty()
        val plan = hub.messages.lastOrNull()?.plan; val review = hub.messages.lastOrNull()?.review
        if (cards.isNotEmpty() || plan != null || review != null) StockCards(cards, plan, review)
        // a plan takes longer than other answers
        else if (hub.checkingWhat.isNotEmpty()) Text(hub.checkingWhat, style = small, color = MaterialTheme.colorScheme.onSurfaceVariant)
        when {
            d != null -> Text("Downloading Tamil: ${d.percent}%" + if (d.paused) ", waiting for the network" else "", style = small, color = MaterialTheme.colorScheme.onSurfaceVariant)
            hub.tamilProblem != null -> Text(hub.tamilProblem.orEmpty(), style = small, color = MaterialTheme.colorScheme.error, textAlign = TextAlign.Center)
            asked && !hub.tamilReady -> Text("To speak Tamil here, download it once.", style = small, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (d == null && !hub.tamilReady && (asked || hub.tamilProblem != null)) TextButton(onClick = { hub.downloadTamil() }) { Text("Download Tamil (${mb(TamilFiles.bytes)})") }
        // there isn't room for both
        if (cards.isEmpty() && plan == null && review == null && hub.messages.lastOrNull()?.table == null && hub.offersBubble && !hub.bubbleAllowed) BubbleOffer(hub)
    }
}

internal const val SAY_AGAIN = "The internet broke off. Please say that again."

/** Where the words are turned into text. */
internal fun liveTitle(hub: Hub) = if (hub.hearsOnline) "Live chat · Google hears you, online" else "Live chat · offline"

/** What has to be known about Google's app while that listens. */
@Composable
internal fun HearsNote(hub: Hub) {
    val small = MaterialTheme.typography.bodySmall
    if (hub.sayAgain) Text(SAY_AGAIN, style = small, color = MaterialTheme.colorScheme.error, textAlign = TextAlign.Center)
    // it has to know the language before it listens
    else if (hub.hearsOnline && hub.tamilReady && hub.speaks == Speaks.Auto) Text("Google hears English now. For Tamil, tap Auto once.", style = small, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
}

/** On a phone where Google's English can be had and isn't there yet: it is what keeps Google's from hearing. */
@Composable
internal fun GoogleEnglishOffer(hub: Hub) {
    val g = hub.google
    if (!hub.useGoogle || g.way != GoogleWay.OnPhone || g.hears || Build.VERSION.SDK_INT < 33) return
    val percent = g.getting
    if (percent != null) Text("Downloading Google's English: $percent%", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    else if (g.packs?.let { it.of("en") == null && it.better("en") != null } == true) TextButton(onClick = { g.download("en") }) { Text("Get Google's English") }
}

/** [speaks] is the language that is picked, for the button next to End. [still] shows [who] without its movements. With [lively] on it also shows what it feels about the words. */
@Composable
internal fun CallView(phase: Hub.CallPhase, heard: String, reply: String, level: () -> Float, onInterrupt: () -> Unit, onEnd: () -> Unit, still: Face? = null, speaks: Speaks = Speaks.Auto, onSpeaks: () -> Unit = {}, onAway: (() -> Unit)? = {}, title: String = "Live chat · offline", by: String? = null, who: Puppet = Puppet.Robot, lively: Boolean = true, note: @Composable () -> Unit = {}) {
    val type = MaterialTheme.typography
    // the words of the last question stay on the screen until new ones come
    val before = remember(phase) { heard }
    val newWords = phase == Hub.CallPhase.Listening && heard.isNotEmpty() && heard != before
    val voice = phase == Hub.CallPhase.Listening && still == null && hearsAVoice(level)
    val mood = when (phase) {
        Hub.CallPhase.Listening -> if (newWords || voice) Mood.Attentive else Mood.Idle
        Hub.CallPhase.Hearing, Hub.CallPhase.Thinking -> Mood.Thinking
        Hub.CallPhase.Speaking -> Mood.Speaking
    }
    val feeling = remember(reply, heard) { feelingOf(reply, heard) }
    // A Surface, not a plain box: this screen lies over the rest of the app, and only a Surface gives text without a
    // colour of its own the theme's colour. Without one that text is black, which can't be read on the dark theme.
    Surface(Modifier.fillMaxSize().clickable(remember { MutableInteractionSource() }, null) {}, color = MaterialTheme.colorScheme.background) {
        Column(Modifier.fillMaxSize().safeDrawingPadding().padding(horizontal = 24.dp, vertical = 16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(title, style = type.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            // the character takes the room that is left, up to a size that suits a large phone
            Box(Modifier.weight(1f).fillMaxWidth().padding(vertical = 16.dp), contentAlignment = Alignment.Center) {
                val canStop = phase == Hub.CallPhase.Speaking || phase == Hub.CallPhase.Thinking
                LiveCharacter(
                    who, mood, level,
                    Modifier.sizeIn(maxWidth = 280.dp, maxHeight = 308.dp).aspectRatio(200f / 220f)
                        .clickable(remember { MutableInteractionSource() }, null, enabled = canStop, onClickLabel = "Stop and listen", onClick = onInterrupt)
                        .semantics { contentDescription = "Thunai" },
                    still, feeling, lively, greets = true,
                )
            }
            Text(
                when (phase) {
                    Hub.CallPhase.Listening -> if (newWords) "Listening…" else "Go ahead, I'm listening"
                    Hub.CallPhase.Hearing -> "Getting your words…"
                    Hub.CallPhase.Thinking -> "Thinking…"
                    Hub.CallPhase.Speaking -> "Tap me to cut in"
                },
                style = type.titleMedium, textAlign = TextAlign.Center,
            )
            // a place of its own, so that the robot doesn't move when the words come; larger text gets more of it
            Column(Modifier.weight((0.6f * LocalDensity.current.fontScale).coerceIn(0.6f, 1.1f)).fillMaxWidth().padding(vertical = 16.dp).verticalScroll(rememberScrollState()), Arrangement.spacedBy(8.dp), Alignment.CenterHorizontally) {
                if (heard.isNotEmpty()) Text("You: $heard", style = type.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
                if (heard.isNotEmpty() && by != null) Text(by, style = type.labelSmall, color = MaterialTheme.colorScheme.outline, textAlign = TextAlign.Center)
                if (reply.isNotEmpty()) Text(reply.replace(Regex("```[\\s\\S]*?(```|$)"), "[command on screen]").takeLast(220), style = type.bodyLarge, textAlign = TextAlign.Center, maxLines = 4, overflow = TextOverflow.Ellipsis)
            }
            note()
            Box(Modifier.fillMaxWidth().padding(top = 4.dp), contentAlignment = Alignment.Center) {
                Surface(onClick = onEnd, shape = CircleShape, color = EndRed, contentColor = Color.White, modifier = Modifier.size(64.dp)) {
                    Box(contentAlignment = Alignment.Center) { Icon(painterResource(R.drawable.ic_close), contentDescription = "End live chat", modifier = Modifier.size(28.dp)) }
                }
                Surface(onClick = onSpeaks, shape = CircleShape, color = MaterialTheme.colorScheme.secondaryContainer, modifier = Modifier.align(Alignment.CenterStart).heightIn(min = 48.dp).semantics { contentDescription = "I speak: ${speaks.label}. Tap to change" }) {
                    Box(Modifier.heightIn(min = 48.dp).padding(horizontal = 18.dp), contentAlignment = Alignment.Center) { Text(speaks.label, style = type.labelLarge) }
                }
                if (onAway != null) Surface(onClick = onAway, shape = CircleShape, color = MaterialTheme.colorScheme.secondaryContainer, modifier = Modifier.align(Alignment.CenterEnd).size(48.dp)) {
                    Box(contentAlignment = Alignment.Center) { Icon(painterResource(R.drawable.ic_minimize), contentDescription = "Talk in other apps", modifier = Modifier.size(22.dp)) }
                }
            }
            Spacer(Modifier.height(6.dp))
            Text("End", style = type.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** Companies' numbers in the live chat. They scroll in a part of the screen, so that the robot and the End button stay. */
@Composable
internal fun StockCards(cards: List<StockCard>, plan: PlanCard? = null, review: ReviewCard? = null) {
    Column(Modifier.fillMaxWidth().heightIn(max = 300.dp).verticalScroll(remember(cards, plan, review) { ScrollState(0) }), Arrangement.spacedBy(10.dp)) { cards.forEach { StockView(it) }; plan?.let { PlanView(it) }; review?.let { ReviewView(it) } }
}

/** True from the first sound of a voice, which is before its first words have been made out. */
@Composable
internal fun hearsAVoice(level: () -> Float): Boolean {
    val now by rememberUpdatedState(level)
    var speaks by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        val loudness = Loudness()
        while (true) { speaks = loudness.speaks(now(), SystemClock.uptimeMillis()); delay(100) }
    }
    return speaks
}
