package com.bspblueprint.aihelper

import android.Manifest
import android.app.Application
import android.app.NotificationManager
import android.content.ContentUris
import android.content.ContentValues
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.ParcelFileDescriptor
import android.os.SystemClock
import android.provider.CalendarContract
import android.provider.CalendarContract.Attendees
import android.provider.CalendarContract.Calendars
import android.provider.CalendarContract.Events
import android.service.notification.StatusBarNotification
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.bspblueprint.aihelper.phone.CalendarTalk
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

/** A day of made-up events in the test phone's calendar, asked for as in the chat, and the brief of the morning. No model is needed. */
@RunWith(AndroidJUnit4::class)
class MorningOnPhoneTest {
    private val inst = InstrumentationRegistry.getInstrumentation()
    private val app = inst.targetContext.applicationContext as Application
    private val store = Store(app)
    private val zone = ZoneId.systemDefault()
    private val notes = app.getSystemService(NotificationManager::class.java)

    private fun shell(c: String) = ParcelFileDescriptor.AutoCloseInputStream(inst.uiAutomation.executeShellCommand(c)).bufferedReader().use { it.readText() }
    private fun synced(uri: Uri) = uri.buildUpon().appendQueryParameter(CalendarContract.CALLER_IS_SYNCADAPTER, "true").appendQueryParameter(Calendars.ACCOUNT_NAME, ME).appendQueryParameter(Calendars.ACCOUNT_TYPE, "com.google").build()

    private fun calendar(name: String, visible: Boolean = true): Long = ContentUris.parseId(app.contentResolver.insert(synced(Calendars.CONTENT_URI), ContentValues().apply {
        put(Calendars.ACCOUNT_NAME, ME); put(Calendars.ACCOUNT_TYPE, "com.google"); put(Calendars.NAME, name); put(Calendars.CALENDAR_DISPLAY_NAME, name); put(Calendars.CALENDAR_COLOR, 0xFF3B6FD8.toInt())
        put(Calendars.CALENDAR_ACCESS_LEVEL, Calendars.CAL_ACCESS_OWNER); put(Calendars.OWNER_ACCOUNT, name); put(Calendars.VISIBLE, if (visible) 1 else 0); put(Calendars.SYNC_EVENTS, 1)
    })!!)

    private fun event(into: Long, title: String, day: LocalDate, h: Int, m: Int = 0, minutes: Int = 60, more: ContentValues.() -> Unit = {}) {
        val begin = day.atTime(h, m).atZone(zone).toInstant().toEpochMilli()
        app.contentResolver.insert(synced(Events.CONTENT_URI), ContentValues().apply { put(Events.CALENDAR_ID, into); put(Events.TITLE, title); put(Events.DTSTART, begin); put(Events.DTEND, begin + minutes * 60_000L); put(Events.EVENT_TIMEZONE, zone.id); more() })!!
    }
    private fun wholeDay(into: Long, title: String, day: LocalDate) = app.contentResolver.insert(synced(Events.CONTENT_URI), ContentValues().apply {
        put(Events.CALENDAR_ID, into); put(Events.TITLE, title); put(Events.ALL_DAY, 1); put(Events.EVENT_TIMEZONE, "UTC")
        put(Events.DTSTART, day.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()); put(Events.DTEND, day.plusDays(1).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli())
    })!!

    private fun ask(h: Hub, q: String): String {
        val n = h.messages.size; val began = SystemClock.elapsedRealtime()
        inst.runOnMainSync { h.send(q) }
        while (h.messages.size < n + 2) { assertTrue("no answer to $q", SystemClock.elapsedRealtime() - began < 30_000); Thread.sleep(20) }
        return h.messages.last().text
    }
    private fun shown(): StatusBarNotification? = notes.activeNotifications.firstOrNull { it.id == 4 }
    private fun waitFor(what: String, seconds: Int = 20, ready: () -> Boolean) { val end = SystemClock.elapsedRealtime() + seconds * 1000L; while (!ready()) { assertTrue("waiting for $what", SystemClock.elapsedRealtime() < end); Thread.sleep(50) } }

    @Before fun allowed() {
        for (p in listOfNotNull(Manifest.permission.READ_CALENDAR, Manifest.permission.WRITE_CALENDAR, if (Build.VERSION.SDK_INT >= 33) Manifest.permission.POST_NOTIFICATIONS else null)) inst.uiAutomation.grantRuntimePermission(app.packageName, p)
        clear(); shell("settings put system time_12_24 12")
    }
    @After fun clean() { Morning.choose(app, on = false, at = 450); store.briefInTamil = false; notes.cancel(4); clear(); shell("settings delete system time_12_24") }
    private fun clear() { shell("content delete --uri content://com.android.calendar/events"); shell("content delete --uri content://com.android.calendar/calendars") }

    @Test fun readsADay() {
        inst.startActivitySync(Intent(app, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        val h = (app as AiApp).hub
        inst.runOnMainSync { h.newChat() }
        ask(h, "What's on my calendar tomorrow?").let { assertTrue("a phone without a Google calendar isn't called free", "no Google calendar" in it) }

        val mine = calendar(ME); val shared = calendar("family"); val hidden = calendar("hidden", visible = false)
        val day = LocalDate.now().plusDays(1); val date = day.format(DateTimeFormatter.ofPattern("EEEE d MMMM", Locale.ENGLISH))
        assertEquals("Your calendar is free tomorrow, $date.", ask(h, "What's on my calendar tomorrow?"))

        wholeDay(mine, "Quokka fair", day); wholeDay(mine, "The day before", day.minusDays(1)); wholeDay(mine, "The day after", day.plusDays(1))
        event(mine, "Eye test", day, 9) { put(Events.EVENT_LOCATION, "City Hospital, 12, Lake Road, Chennai") }; event(shared, "Eye test", day, 9)
        // began three weeks ago, and comes back each week on this day
        event(mine, "Piano lesson", day.minusWeeks(3), 17, 30) { remove(Events.DTEND); put(Events.DURATION, "PT45M"); put(Events.RRULE, "FREQ=WEEKLY") }
        event(mine, "Turned down", day, 11) { put(Events.SELF_ATTENDEE_STATUS, Attendees.ATTENDEE_STATUS_DECLINED); put(Events.HAS_ATTENDEE_DATA, 1) }
        event(mine, "Called off", day, 12) { put(Events.STATUS, Events.STATUS_CANCELED) }
        event(hidden, "Hidden", day, 13); event(mine, "Another day", day.plusDays(1), 9)

        assertEquals("You have 3 events tomorrow, $date.\nAll day, Quokka fair.\n9:00 AM, Eye test, at City Hospital, 12, Lake Road, Chennai.\n5:30 PM, Piano lesson.", ask(h, "Do I have any meetings tomorrow?"))
        assertTrue("5:30 PM, Piano lesson." in ask(h, "and on ${day.plusWeeks(1).format(DateTimeFormatter.ofPattern("d MMMM", Locale.ENGLISH))}?"))
        ask(h, "நாளைக்கு என் காலண்டரில் என்ன இருக்கு?").let { assertTrue(it, "3 நிகழ்வுகள் உள்ளன" in it && "மாலை 5:30 மணிக்கு, Piano lesson." in it) }
        ask(h, "When is my next meeting?").let { assertTrue(it, it.startsWith("Next: Quokka fair, tomorrow, $date, all day.\nThen: Eye test")) }
        ask(h, "Am I free tomorrow at 9 AM?").let { assertTrue(it, it.startsWith("You are not free at 9:00 AM tomorrow") && "Eye test, 9:00 AM to 10:00 AM." in it) }
        ask(h, "Am I free tomorrow at 11 AM?").let { assertTrue(it, it.startsWith("You are free at 11:00 AM tomorrow") && "Piano lesson" in it) }
        ask(h, "What do I have in the next 7 days?").let { assertTrue(it, "9:00 AM Eye test, 5:30 PM Piano lesson" in it && "9:00 AM Another day" in it && "Hidden" !in it) }

        // the model doesn't see any of it, and the log doesn't have it
        val seen = Prompt.turns(h.messages.toList(), "What is a quokka?").joinToString("\n") { it.text }
        assertFalse(seen, "Piano" in seen || "Quokka fair" in seen || CalendarTalk.UNSEEN in seen || "Am I free" in seen)
        shell("logcat -d").let { log -> for (w in listOf("Quokka fair", "Piano lesson", "Lake Road")) assertFalse("$w is in the log", w in log) }
        inst.runOnMainSync { h.newChat() }
    }

    @Test fun comesInTheMorning() {
        val today = LocalDate.now()
        wholeDay(calendar(ME), "Quokka fair", today)
        // its time was a minute ago, as when the phone was just switched on
        val minute = LocalTime.now().minusMinutes(1).let { it.hour * 60 + it.minute }
        Morning.choose(app, on = true, at = minute)
        assertTrue("planned", shell("dumpsys alarm").lines().any { app.packageName in it && "MorningReceiver" in it })
        Morning.look(app); assertNull("switched on after its time", shown())
        store.briefCame = 0
        Morning.look(app); waitFor("the notification") { shown() != null }
        val n = shown()!!.notification
        assertTrue("All day, Quokka fair." in n.extras.getCharSequence("android.bigText").toString())
        val open = n.publicVersion.extras; assertEquals("Your morning brief is ready", open.getCharSequence("android.title").toString()); assertNull(open.getCharSequence("android.text"))
        assertFalse("Quokka" in open.keySet().joinToString { "${open.get(it)}" })
        // once a day
        notes.cancel(4); waitFor("it to go") { shown() == null }
        Morning.look(app); Thread.sleep(500); assertNull(shown())
        // the calendar changed before the tap
        Morning.show(app); waitFor("the notification") { shown() != null }
        inst.startActivitySync(Intent(app, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        val h = (app as AiApp).hub; inst.runOnMainSync { h.newChat() }
        wholeDay(calendar("family"), "Kite day", today)
        waitFor("the voice", 60) { h.speakingAs != null }
        inst.runOnMainSync { shown()!!.notification.contentIntent.send() }
        waitFor("the brief in the chat", 30) { h.messages.size == 2 }
        assertTrue(h.messages[1].text, "Kite day" in h.messages[1].text && "Quokka fair" in h.messages[1].text)
        waitFor("reading it aloud", 30) { h.messages[1].voice.isNotEmpty() }
        inst.runOnMainSync { h.stopSpeaking(); h.newChat() }

        Morning.choose(app, on = false)
        assertFalse("nothing is planned any more", shell("dumpsys alarm").lines().any { Regex("tag=.*MorningReceiver").containsMatchIn(it) && "Alarm{" in it })
    }

    private companion object { const val ME = "someone@example.com" }
}
