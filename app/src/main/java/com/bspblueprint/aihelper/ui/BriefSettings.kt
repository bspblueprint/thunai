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
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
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

    Card {
        SwitchRow("Brief me each morning", on) { on = it; Morning.choose(context, on = it); if (it && !(seesCalendar && canShow)) allow() }
        Note("A notification with your day, from this phone's calendar. Tap it, and Thunai reads it aloud; it never speaks by itself. You can also ask \u201cWhat's my day?\u201d at any time.")
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(clockText(context, at), Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
            OutlinedButton(onClick = { TimePickerDialog(context, { _, h, m -> at = h * 60 + m; Morning.choose(context, at = at) }, at / 60, at % 60, DateFormat.is24HourFormat(context)).show() }) { Text("Change time") }
        }
        Choices(listOf(false to "English", true to "தமிழ்"), tamil) { tamil = it; store.briefInTamil = it }
    }
    if (on && !seesCalendar) Card {
        Text("Thunai may not read the calendar yet", fontWeight = FontWeight.Medium, color = MaterialTheme.colorScheme.error)
        if (asked) TextButton(onClick = { openApp() }) { Text("Open Android's settings for Thunai") } else TextButton(onClick = { allow() }) { Text("Allow the calendar") }
    }
    if (on && !canShow) Card {
        Text("Notifications are off for Thunai", fontWeight = FontWeight.Medium, color = MaterialTheme.colorScheme.error)
        TextButton(onClick = { open(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)) }) { Text("Turn them on") }
    }
    if (on && (heldBack || holdsBack)) Card {
        Text(if (heldBack) "This phone stops Thunai in the background" else "So that this phone doesn't hold it back", fontWeight = FontWeight.Medium)
        Note("In the phone's settings, look for Battery, then App battery management, then Thunai. Allow auto-launch and background activity. Without that the brief may come only when you open Thunai.")
        TextButton(onClick = { openApp() }) { Text("Open Android's settings for Thunai") }
    }
    if (seesCalendar) {
        var text by remember { mutableStateOf("") }
        LaunchedEffect(look, tamil) { text = withContext(Dispatchers.IO) { val now = hub.phone.now(); val today = DayBrief.today(now); DayBrief.say(days.read(today, now.zone.toZoneId()), today, now, tamil) } }
        Heading("What it would say now")
        Card { Text(text); if (on && canShow) TextButton(onClick = { Thread { Morning.show(context.applicationContext) }.start() }) { Text("Show me the notification") } }
    }
    Heading("Good to know")
    Card {
        Note(if (Build.VERSION.SDK_INT < 31) "It comes at the minute you pick." else "It comes within about 10 minutes of the time you pick. If the phone has been lying still for long, Android may bring it up to an hour later, or as soon as you pick the phone up.")
        Note("The calendar is read when the brief comes, and again when you tap it. It is read on this phone only: nothing of it is sent, and the AI model doesn't see it. On a locked phone, Android shows the events only if your lock screen shows private notifications.")
    }
}
