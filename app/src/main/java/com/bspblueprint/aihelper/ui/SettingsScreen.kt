package com.bspblueprint.aihelper.ui

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import com.bspblueprint.aihelper.PartShare
import com.bspblueprint.aihelper.speedText
import com.bspblueprint.aihelper.timeText
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bspblueprint.aihelper.BuildConfig
import com.bspblueprint.aihelper.Hub
import com.bspblueprint.aihelper.ModelState
import com.bspblueprint.aihelper.R
import com.bspblueprint.aihelper.SelfTest
import com.bspblueprint.aihelper.TapeState
import com.bspblueprint.aihelper.VoiceState
import com.bspblueprint.aihelper.llm.ModelChoice
import com.bspblueprint.aihelper.llm.Models
import com.bspblueprint.aihelper.llm.Tensor
import com.bspblueprint.aihelper.update.Release
import com.bspblueprint.aihelper.update.UpdateState
import com.bspblueprint.aihelper.voice.TamilFiles

/** The pages of Settings, in the order of the list. */
enum class SettingsPart(val title: String, val icon: Int) {
    Models("Models", R.drawable.ic_chip),
    Voice("Voice", R.drawable.ic_voice),
    Speech("Speech to text", R.drawable.ic_mic),
    Assistant("Assistant button", R.drawable.ic_assistant),
    Internet("Internet", R.drawable.ic_globe),
    Shares("Shares", R.drawable.ic_shares),
    Brief("Morning brief", R.drawable.ic_day),
    Puppet("Live character", R.drawable.ic_face),
    Look("Appearance", R.drawable.ic_look),
    Advanced("Advanced", R.drawable.ic_tune),
    About("About", R.drawable.ic_info),
}

/** The list of pages, or one of them. */
@Composable
internal fun SettingsScreen(hub: Hub, part: SettingsPart?, open: (SettingsPart?) -> Unit) {
    // each page starts at its top
    key(part) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            when (part) {
                null -> SettingsList(hub, open)
                SettingsPart.Models -> ModelsPage(hub)
                SettingsPart.Voice -> VoicePage(hub)
                SettingsPart.Speech -> SpeechPage(hub)
                SettingsPart.Assistant -> AssistantPage(hub)
                SettingsPart.Internet -> InternetPage(hub)
                SettingsPart.Shares -> SharesPage(hub)
                SettingsPart.Brief -> BriefPage(hub)
                SettingsPart.Puppet -> CharacterPage(hub)
                SettingsPart.Look -> LookPage(hub)
                SettingsPart.Advanced -> AdvancedPage(hub)
                SettingsPart.About -> AboutPage(hub)
            }
            Spacer(Modifier.height(20.dp))
        }
    }
}

/** What each page is set to now, so that most questions are answered without opening it. */
private fun summary(hub: Hub, part: SettingsPart, context: Context): String = when (part) {
    SettingsPart.Models -> hub.downloads.filterKeys { it != TamilFiles.KEY }.values.takeIf { it.isNotEmpty() }?.let { d -> "Downloading ${d.sumOf { it.done } * 100 / d.sumOf { it.total }.coerceAtLeast(1)}%" } ?: when (hub.model) {
        ModelState.Missing -> "Not downloaded"
        ModelState.Loading -> "Loading…"
        ModelState.Ready -> "${hub.big.short}, ready"
        is ModelState.Problem -> "Needs attention"
    }
    SettingsPart.Voice -> hub.tongues?.let { t -> if (t.isEmpty()) "Needs attention" else "Reads " + t.joinToString(" and ") { it.title } } ?: "Starting…"
    SettingsPart.Speech -> when (val v = hub.voice) {
        VoiceState.Ready -> (if (hub.tamilReady) "Hears English and Tamil" else "Hears English") + (if (hub.sendsVoice) ", with Google when online" else "") + (hub.tamilDownload?.let { ". Downloading Tamil ${it.percent}%" } ?: "")
        VoiceState.Off -> "Not downloaded"
        is VoiceState.Downloading -> "Downloading ${v.percent}%"
        is VoiceState.Problem -> "Needs attention"
        else -> "Starting…"
    }
    SettingsPart.Assistant -> if (hub.assistant.chosen) "Opens Thunai, listening" else "Doesn't open Thunai"
    SettingsPart.Internet -> if (hub.store.useWeb) "Weather, prices and news" else "Off"
    SettingsPart.Shares -> when (hub.tape) { TapeState.On -> "Tickertape is connected"; TapeState.Signing -> "Waiting for you to sign in"; TapeState.Interrupted -> "Needs attention"; is TapeState.Problem -> "Needs attention"; else -> "Tickertape isn't connected" }
    SettingsPart.Brief -> if (hub.store.brief) "Each day at " + clockText(context, hub.store.briefAt) else "Off"
    SettingsPart.Puppet -> hub.character.title
    SettingsPart.Look -> looks.first { it.first == hub.theme }.second
    SettingsPart.Advanced -> "Self-test, speed and processor"
    SettingsPart.About -> newer(hub)?.let { "Version $it is ready" } ?: "Version ${BuildConfig.VERSION_NAME}"
}

/** The name of a newer version that can be downloaded or installed. */
private fun newer(hub: Hub): String? = when (val s = hub.updater.state) { is UpdateState.Found -> s.release.name; is UpdateState.Ready -> s.release.name; is UpdateState.Asking -> s.release.name; else -> null }

@Composable
private fun SettingsList(hub: Hub, open: (SettingsPart?) -> Unit) {
    val context = LocalContext.current
    listOf(
        listOf(SettingsPart.Models, SettingsPart.Voice, SettingsPart.Speech, SettingsPart.Assistant),
        listOf(SettingsPart.Internet, SettingsPart.Shares, SettingsPart.Brief),
        listOf(SettingsPart.Puppet, SettingsPart.Look, SettingsPart.Advanced, SettingsPart.About),
    ).forEach { group -> Section { group.forEach { p -> PartRow(p, summary(hub, p, context), news = p == SettingsPart.About && newer(hub) != null) { open(p) } } } }
}

/** [news] is for something new behind it: a new version of the app. */
@Composable
internal fun PartRow(part: SettingsPart, summary: String, news: Boolean = false, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick, role = Role.Button).heightIn(min = 64.dp).padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(36.dp).clip(RoundedCornerShape(10.dp)).background(MaterialTheme.colorScheme.background), contentAlignment = Alignment.Center) {
            Icon(painterResource(part.icon), contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
        }
        Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
            Text(part.title, style = MaterialTheme.typography.bodyLarge)
            Text(summary, style = MaterialTheme.typography.bodyMedium, color = if (news) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant, fontWeight = if (news) FontWeight.Medium else null)
        }
        if (news) Box(Modifier.padding(end = 10.dp).size(8.dp).clip(CircleShape).background(MaterialTheme.colorScheme.tertiary))
        Icon(painterResource(R.drawable.ic_next), contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
    }
}

// ---------------- the pieces of a page ----------------

@Composable
internal fun Card(content: @Composable ColumnScope.() -> Unit) {
    Surface(color = MaterialTheme.colorScheme.surfaceVariant, contentColor = MaterialTheme.colorScheme.onSurface, shape = MaterialTheme.shapes.large, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 14.dp), verticalArrangement = Arrangement.spacedBy(8.dp), content = content)
    }
}

/** A heading above a list. The pages of Settings have theirs in [Section]. */
@Composable
internal fun Heading(text: String) =
    Text(text, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(start = 16.dp, top = 4.dp))

/** A line of explanation. */
@Composable
internal fun Note(text: String) = Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

@Composable
internal fun SwitchRow(title: String, on: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().toggleable(on, role = Role.Switch, onValueChange = onChange).heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(title, Modifier.weight(1f).padding(end = 12.dp)); Switch(checked = on, onCheckedChange = null)
    }
}

/** Radio buttons side by side. One that doesn't fit, on a narrow screen or with large text, moves whole to the next line. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun <T> Choices(options: List<Pair<T, String>>, selected: T, onPick: (T) -> Unit) {
    FlowRow(Modifier.fillMaxWidth()) {
        options.forEach { (value, label) ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                RadioButton(selected = selected == value, onClick = { onPick(value) }); Text(label, Modifier.padding(end = 8.dp))
            }
        }
    }
}

// ---------------- the pages ----------------

@Composable
private fun ModelsPage(hub: Hub) {
    val free = hub.model != ModelState.Loading && !hub.busy
    // one that is only there for a phone on which the first doesn't work shows when it is needed
    val big = if (Tensor.here) Models.all.filter { it == Models.all.first() || it == hub.big || it.id in hub.haveModels } else Models.all
    Section("On this phone", "Thunai's AI works without internet.") {
        big.forEach { m ->
            val here = m.id in hub.haveModels
            if (big.size > 1) PickRow(m.name, "${mb(m.bytes)}. ${m.job}", hub.big == m, here && free, { hub.pick(m) }) else InfoRow(m.name, "${mb(m.bytes)}. ${m.job}")
            if (m != hub.big && !here) FreeRow { ModelDownload(hub, listOf(m), " and use") }
        }
        when (val s = hub.model) {
            ModelState.Missing -> FreeRow { ModelDownload(hub) }
            ModelState.Loading -> FreeRow { LoadingBar(hub.loadPart) }
            is ModelState.Problem -> FreeRow { Text(s.message, color = MaterialTheme.colorScheme.error) }
            ModelState.Ready -> {}
        }
        hub.pickProblem?.let { FreeRow { Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error) } }
    }
    // on a Pixel 9 there is a choice; everywhere else the processor answers
    if (Tensor.here && Models.GEMMA_LITE.id in hub.haveModels) {
        val now = free && !hub.callOn
        Section("Gemma 4 runs on") {
            PickRow("Graphics chip", "Fastest", hub.useChip, now, { if (!hub.useChip) hub.chooseChip(true) })
            PickRow("Processor", "Slower. Pick it if other apps get slow while Thunai answers.", !hub.useChip, now, { if (hub.useChip) hub.chooseChip(false) })
            hub.chipProblem?.let { InfoRow("The processor answers for now", "The graphics chip was picked, but: $it.", problem = true); ActionRow("Try the graphics chip again", enabled = now) { hub.chooseChip(true) } }
        }
    }
    Section("Memory") {
        var keep by remember { mutableStateOf(hub.store.keepReady) }
        ToggleRow("Keep the model loaded", "Thunai is ready at once when you come back, but it uses memory while you are in other apps.", keep) { keep = it; hub.chooseKeepReady(it) }
    }
    val spare = big.filter { it != hub.big && it.id in hub.haveModels }
    val all = hub.model is ModelState.Ready || hub.model is ModelState.Problem
    if (all || spare.isNotEmpty() || hub.oldModelBytes > 0) Section("Storage") {
        if (hub.oldModelBytes > 0) DeleteRow("Delete old models", "Frees ${mb(hub.oldModelBytes)}. Thunai no longer uses them.", "They came with an earlier version, such as Qwen3.5 or Llama. This frees ${mb(hub.oldModelBytes)}.") { hub.deleteOldModels() }
        spare.forEach { m -> DeleteRow("Delete ${m.name}", "Frees ${mb(m.bytes)}. It isn't in use.", "To use it later, you would have to download it again.", free) { hub.delete(m) } }
        if (all) mb(hub.inUse.sumOf { it.bytes }).let { size -> DeleteRow(if (spare.isEmpty()) "Delete the model" else "Delete all models", "Frees $size", "Thunai can't answer until you download ${hub.big.name} again ($size). Your chats and notes stay.", !hub.busy) { hub.deleteModels() } }
    }
}

/** What few people need: checking this phone, and its processor. */
@Composable
private fun AdvancedPage(hub: Hub) {
    Section("Self-test", "Your chats and notes are left out, and nothing is sent unless you share it.") {
        ActionRow("Run the self-test", if (hub.model == ModelState.Missing) "It needs the model first." else "Thunai answers ${SelfTest.QUESTIONS.size} fixed questions and writes a report.", hub.canSelfTest) { hub.selfTest.open = true; hub.startSelfTest() }
        if (hub.selfTest.hasReport) ActionRow("Open the last report") { hub.selfTest.open = true }
    }
    val context = LocalContext.current
    var warns by remember { mutableStateOf(hub.store.warnBattery) }
    val silent = remember { !context.getSystemService(android.app.NotificationManager::class.java).areNotificationsEnabled() }
    Section("Battery") {
        ToggleRow("Remind me to charge", "Once, when the battery falls below 10%." + if (silent) " Notifications are off for Thunai, so it shows only while Thunai is open." else "", warns) { warns = it; hub.batteryWarning.choose(it) }
    }
    val lite = hub.big == Models.GEMMA_LITE
    var threads by remember { mutableStateOf(hub.store.threads) }
    // for llama.cpp only: how Google's engine works on a Pixel 9 is fixed
    if (!lite) Section("Processor") {
        FreeRow {
            RowText("Cores for answers", "Auto is the fastest on this phone. Try 2 if it gets hot.")
            Choices(listOf(0, 2, 4, 6).map { it to if (it == 0) "Auto" else "$it" }, threads) { threads = it; hub.setThreads(it) }
        }
        val now = hub.measuring; val m = hub.measured
        if (m != null) InfoRow("Speed", "Reads %.1f and writes %.1f tokens a second. Before tuning: %.1f and %.1f.".format(m.now.read, m.now.write, m.before.read, m.before.write))
        if (now != null) FreeRow { RowText("Measuring the speed…", null); LinearProgressIndicator(progress = { now }, modifier = Modifier.fillMaxWidth()) }
        else if (threads == 0) ActionRow(if (m == null) "Measure the speed" else "Measure again", if (m == null) "Finds the fastest setting. Thunai also does this once by itself." else null, hub.model == ModelState.Ready && !hub.busy) { hub.measureSpeed() }
    }
    Section("Details") {
        if (Tensor.here && lite) InfoRow("Answers with", hub.way().name)
        hub.loadedInMs?.let { InfoRow("Last start", "%.1f seconds".format(it / 1000f) + (hub.memoryUsed?.let { m -> ", ${mb(m)} of memory" } ?: "")) }
        hub.spokeAfter?.let { InfoRow("First spoken word", "%.1f seconds after the question".format(it)) }
        MoreRow("Processor features") { Text(remember { hub.systemInfo() }, fontFamily = FontFamily.Monospace, fontSize = 11.sp) }
    }
}

/** The button that downloads the [wanted] models, or how that stands. */
@Composable
internal fun ModelDownload(hub: Hub, wanted: List<ModelChoice> = hub.inUse, also: String = "") {
    hub.downloadProblem?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error) }
    val missing = wanted.filter { it.id !in hub.haveModels }
    val askNotice = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
    if (missing.any { hub.downloads[it.id] == null }) Button(onClick = {
        // the notification shows how far it is; the download works without it too
        if (Build.VERSION.SDK_INT >= 33) askNotice.launch(Manifest.permission.POST_NOTIFICATIONS)
        hub.download(missing)
    }) { Text("Download$also" + " (${mb(missing.sumOf { it.bytes })})") }
    missing.forEach { m ->
        hub.downloads[m.id]?.let { dl ->
            Text("${m.name}: ${dl.percent}% of ${mb(dl.total.takeIf { it > 0 } ?: m.bytes)}" + if (dl.paused) " (waiting for the network)" else if (dl.checking) " (checking the file)" else "", style = MaterialTheme.typography.labelMedium)
            if (dl.parts.isEmpty()) LinearProgressIndicator(progress = { dl.percent / 100f }, modifier = Modifier.fillMaxWidth()) else PartsBar(dl.parts)
            if (dl.speed > 0 && !dl.checking) Note(listOf(speedText(dl.speed), timeText(dl.total - dl.done, dl.speed), "${dl.parts.count { it.done < it.length }} connections").filter { it.isNotEmpty() }.joinToString(" · "))
        }
    }
    if (missing.any { hub.downloads[it.id] != null }) TextButton(onClick = { hub.cancelDownload(missing) }) { Text("Cancel") }
}

/** Every part of a download fills up in its own place. */
@Composable
internal fun PartsBar(parts: List<PartShare>) {
    val fill = MaterialTheme.colorScheme.primary; val track = MaterialTheme.colorScheme.secondaryContainer
    Canvas(Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp))) {
        drawRect(track)
        parts.forEach { drawRect(fill, Offset(it.start * size.width, 0f), Size(it.done * size.width, size.height)) }
    }
}

@Composable
private fun InternetPage(hub: Hub) {
    Section {
        var web by remember { mutableStateOf(hub.store.useWeb) }
        ToggleRow("Look things up online", "Weather, prices, money rates, news and facts. Every answer names its source.", web) { web = it; hub.store.useWeb = it }
    }
    Section("Privacy", "No cloud AI is used. As with any website, the services Thunai looks things up at see your internet address." + if (hub.tamilVoices.any { it.name == hub.tamilVoice && it.online }) " The Tamil voice you picked needs internet: what it reads aloud is sent to its maker." else "") {
        InfoRow("Never sent", if (hub.sendsVoice) "Your chats, notes, logs and location" else "Your chats, notes, voice, logs and location")
        if (hub.sendsVoice) InfoRow("Your voice", "Goes to Google while Thunai listens and there is internet. To keep it on this phone, pick \u201cOnly Thunai's own\u201d under Speech to text.")
        MoreRow("What is sent", "Only the search words of that question") { SOURCES.forEach { (what, where) -> Column { Text(what, style = MaterialTheme.typography.bodyMedium); Note(where) } } }
    }
}

private val SOURCES = listOf("Facts" to "Wikipedia", "News" to "Google News", "Weather" to "Open-Meteo, the town's name only", "Market prices" to "Yahoo Finance, the name of the index, metal or company", "Which shares to buy" to "Screener.in or your Tickertape account, Yahoo Finance and Google News: the names of the companies, never your amount", "Shares you own" to "The same services: the names of the companies, never how many you have or what you paid", "Sorting shares" to "Your Tickertape account: the filters, or the names of the companies, never your question", "Money rates" to "Frankfurter, the two currencies only")

private val looks = listOf("system" to "Same as phone", "light" to "Light", "dark" to "Dark")

@Composable
private fun LookPage(hub: Hub) = Section("Theme") { looks.forEach { (id, name) -> PickRow(name, picked = hub.theme == id, onPick = { hub.chooseTheme(id) }) } }

@Composable
private fun AboutPage(hub: Hub) {
    val context = LocalContext.current
    // a version that waits to be installed may have been overtaken by a newer one
    LaunchedEffect(Unit) { hub.updater.checkQuietly(60 * 1000L) }
    if (BuildConfig.TRIAL) Section("Test version", "New versions come to Thunai itself, so uninstall this one when you have tried it.") {
        InfoRow("Thunai ${BuildConfig.VERSION_NAME}", "Installed beside Thunai, with its own chats and models")
        if (Tensor.here) ActionRow("Speed test") { hub.compareAgain() }
    } else {
        val u = hub.updater
        UpdateSection(u.state, u.allowed(), { u.check() }, { u.install(it) }) { context.startActivity(u.allowIntent().addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
    }
    Section { MoreRow("Open-source licences", "What Thunai is made with") { MADE_WITH.forEach { (what, licence) -> Column { Text(what, style = MaterialTheme.typography.bodyMedium); Note(licence) } } } }
}

/** The version of the app, and a newer one. What was downloaded can be installed again and again until it is. */
@Composable
internal fun UpdateSection(state: UpdateState, allowed: Boolean, check: () -> Unit, install: (Release) -> Unit, allow: () -> Unit) = Section("App updates") {
    InfoRow("Version ${BuildConfig.VERSION_NAME}", when (state) { UpdateState.Checking -> "Checking for a newer one…"; UpdateState.Newest -> "This is the newest version"; else -> "Installed" })
    /** A version, what is to know about it, and its button. */
    @Composable fun offer(r: Release, about: String, button: String, here: Boolean = true) = FreeRow {
        RowText("Version ${r.name}", about)
        if (allowed || !here) Button(onClick = { install(r) }) { Text(button) }
        else { Note("Android wants you to allow Thunai to install updates first."); Button(onClick = allow) { Text("Allow installing updates") } }
    }
    when (state) {
        UpdateState.Idle, UpdateState.Newest -> ActionRow("Check for a new version", onClick = check)
        UpdateState.Checking -> {}
        is UpdateState.Found -> offer(state.release, "Ready to download" + if (state.release.size > 0) ", ${mb(state.release.size)}" else "", "Download and install", here = false)
        is UpdateState.Getting -> FreeRow { RowText("Version ${state.release.name}", "Downloading: ${state.percent}%"); LinearProgressIndicator(progress = { state.percent / 100f }, modifier = Modifier.fillMaxWidth()) }
        is UpdateState.Ready -> offer(state.release, state.note ?: "Downloaded. Android asks you before it installs.", "Install")
        is UpdateState.Asking -> offer(state.release, "Downloaded. Android asks whether to install it.", "Ask again")
        is UpdateState.Problem -> { InfoRow("Not updated", state.message, problem = true); ActionRow("Try again", onClick = check) }
    }
}

private val MADE_WITH = listOf(
    "llama.cpp" to "MIT", "LiteRT-LM, by Google, on Pixel 9 phones" to "Apache-2.0", "KleidiAI" to "Apache-2.0, BSD-3-Clause", "Gemma 4 E2B, by Google" to "Apache-2.0",
    "sherpa-onnx" to "Apache-2.0", "Parakeet 110M, by NVIDIA and Suno" to "CC-BY-4.0", "IndicConformer Tamil, by AI4Bharat" to "MIT", "Silero VAD" to "MIT", "Whisper" to "MIT",
    "PdfBox-Android" to "Apache-2.0", "Apache Commons Compress" to "Apache-2.0",
)
