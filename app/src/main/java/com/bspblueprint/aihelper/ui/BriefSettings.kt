package com.bspblueprint.aihelper.ui

import android.Manifest
import android.app.ActivityManager
import android.app.TimePickerDialog
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.text.format.DateFormat
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.bspblueprint.aihelper.Hub
import com.bspblueprint.aihelper.Morning
import com.bspblueprint.aihelper.phone.DayBrief
import com.bspblueprint.aihelper.phone.DayCalendar
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Calendar

/** "7:30 AM", or "07:30" on a phone with a 24-hour clock. */
internal fun clockText(context: Context, minutes: Int): String =
    DateFormat.format(if (DateFormat.is24HourFormat(context)) "HH:mm" else "h:mm a", Calendar.getInstance().apply { set(Calendar.HOUR_OF_DAY, minutes / 60); set(Calendar.MINUTE, minutes % 60) }).toString().uppercase()

/** Phones whose own battery settings stop what an app has planned, unless its owner allows it. */
private val holdsBack = Build.MANUFACTURER.lowercase() in setOf("realme", "oppo", "oneplus")

/** The morning brief: whether it comes, when, in which language, and what stands in its way. */
@Composable
internal fun BriefPage(hub: Hub) {
    val context = LocalContext.current; val store = hub.store
    var on by remember { mutableStateOf(store.brief) }
    var at by remember { mutableIntStateOf(store.briefAt) }
    var tamil by remember { mutableStateOf(store.briefInTamil) }
    // what was allowed can change behind this page, in Android's settings
    var look by remember { mutableIntStateOf(0) }
    @Suppress("DEPRECATION") val life = androidx.compose.ui.platform.LocalLifecycleOwner.current.lifecycle
    DisposableEffect(life) { val o = LifecycleEventObserver { _, e -> if (e == Lifecycle.Event.ON_RESUME) look++ }; life.addObserver(o); onDispose { life.removeObserver(o) } }
    val days = remember { DayCalendar(context) }
    val seesCalendar = remember(look) { days.allowed() }
    val canShow = remember(look) { Morning.canShow(context) }
    val heldBack = remember(look) { Build.VERSION.SDK_INT >= 28 && context.getSystemService(ActivityManager::class.java).isBackgroundRestricted }
    // Android stops asking after two noes; its own page is left then
    var asked by remember { mutableStateOf(false) }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { asked = true; look++ }
    fun allow() = ask.launch(listOfNotNull(Manifest.permission.READ_CALENDAR, if (Build.VERSION.SDK_INT >= 33) Manifest.permission.POST_NOTIFICATIONS else null).toTypedArray())
    fun open(intent: Intent) = runCatching { context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
    fun openApp() = open(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null)))

    Section(note = "A notification with your day, from this phone's calendar. Tap it, and Thunai reads it aloud. You can also ask \u201cWhat's my day?\u201d at any time.") {
        ToggleRow("Brief me each morning", null, on) { on = it; Morning.choose(context, on = it); if (it && !(seesCalendar && canShow)) allow() }
        InfoRow("Time", clockText(context, at)) { TextButton(onClick = { TimePickerDialog(context, { _, h, m -> at = h * 60 + m; Morning.choose(context, at = at) }, at / 60, at % 60, DateFormat.is24HourFormat(context)).show() }) { Text("Change time") } }
        FreeRow { RowText("Language", null); Choices(listOf(false to "English", true to "தமிழ்"), tamil) { tamil = it; store.briefInTamil = it } }
    }
    if (on && (!seesCalendar || !canShow || heldBack || holdsBack)) Section("To make it work") {
        if (!seesCalendar) { InfoRow("Calendar", "Thunai may not read the calendar yet.", problem = true); if (asked) ActionRow("Open Thunai's App info") { openApp() } else ActionRow("Allow the calendar") { allow() } }
        if (!canShow) { InfoRow("Notifications", "They are off for Thunai.", problem = true); ActionRow("Turn them on") { open(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)) } }
        if (heldBack || holdsBack) {
            InfoRow(if (heldBack) "This phone stops Thunai in the background" else "This phone may hold it back", "In the phone's settings, look for Battery, App battery management, Thunai. Allow auto-launch and background activity.", problem = heldBack)
            ActionRow("Open Thunai's App info") { openApp() }
        }
    }
    if (seesCalendar) {
        var text by remember { mutableStateOf("") }
        LaunchedEffect(look, tamil) { text = withContext(Dispatchers.IO) { val now = hub.phone.now(); val today = DayBrief.today(now); DayBrief.say(days.read(today, now.zone.toZoneId()), today, now, tamil) } }
        Section("What it would say now") {
            FreeRow { Text(text) }
            if (on && canShow) ActionRow("Show me the notification") { Thread { Morning.show(context.applicationContext) }.start() }
        }
    }
    Section {
        MoreRow("When it comes, and privacy") {
            Note(if (Build.VERSION.SDK_INT < 31) "It comes at the minute you pick." else "It comes within a minute or two of the time you pick. If Android is saving battery, it can be later, or come when you pick the phone up.")
            Note("The calendar is read when the brief comes, and again when you tap it, on this phone only: nothing of it is sent, and the AI model doesn't see it. On a locked phone, Android shows the events only if your lock screen shows private notifications.")
        }
    }
}
