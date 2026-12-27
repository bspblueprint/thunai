package com.bspblueprint.aihelper

import android.Manifest
import android.app.Application
import android.app.Instrumentation
import android.content.Intent
import android.media.AudioManager
import android.os.ParcelFileDescriptor
import android.os.SystemClock
import android.provider.Settings
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.bspblueprint.aihelper.daily.Daily
import com.bspblueprint.aihelper.daily.Lists
import com.bspblueprint.aihelper.ui.AppTheme
import com.bspblueprint.aihelper.ui.ListsPage
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/** Lists, sums, the volume, the torch and the dialer, asked for as in the chat, on a phone with made-up contacts. No model is needed, and nobody is called. */
@RunWith(AndroidJUnit4::class)
class EverydayOnPhoneTest {
    @get:Rule val screen = createComposeRule()
    private val inst = InstrumentationRegistry.getInstrumentation()
    private val app = inst.targetContext.applicationContext as Application
    private val file = File(app.filesDir, "lists.json")

    private fun shell(c: String) = ParcelFileDescriptor.AutoCloseInputStream(inst.uiAutomation.executeShellCommand(c)).bufferedReader().use { it.readText() }
    private fun send(h: Hub, q: String) = inst.runOnMainSync { h.send(q) }
    private fun waitFor(what: String, ready: () -> Boolean) { val end = SystemClock.elapsedRealtime() + 30_000; while (!ready()) { assertTrue("waiting for $what", SystemClock.elapsedRealtime() < end); Thread.sleep(20) } }
    private fun ask(h: Hub, q: String): String { val n = h.messages.size; send(h, q); waitFor("an answer to $q") { h.messages.size >= n + 2 }; return h.messages.last().text }

    /** Keeps the dialer and the settings from opening, and remembers what would. */
    private class Opened : Instrumentation.ActivityMonitor() {
        val all = mutableListOf<Intent>()
        override fun onStartActivity(intent: Intent): Instrumentation.ActivityResult? = if (intent.component?.packageName == "com.bspblueprint.aihelper") null else { all += Intent(intent); Instrumentation.ActivityResult(0, null) }
    }
    private val opened = Opened()

    /** The app keeps the lists in its memory too, so the file alone isn't enough. */
    private fun noLists() { inst.runOnMainSync { (app as AiApp).hub.daily.lists.let { l -> l.names().forEach(l::delete) } }; file.delete() }
    @Before fun begin() { noLists(); inst.addMonitor(opened) }
    @After fun end() { inst.removeMonitor(opened); noLists(); shell("content delete --uri content://com.android.contacts/raw_contacts") }

    private fun contact(id: Int, name: String, number: String) {
        shell("content insert --uri content://com.android.contacts/raw_contacts --bind account_type:s:test --bind account_name:s:test")
        val raw = Regex("_id=(\\d+)").findAll(shell("content query --uri content://com.android.contacts/raw_contacts --projection _id")).last().groupValues[1]
        shell("content insert --uri content://com.android.contacts/data --bind raw_contact_id:i:$raw --bind mimetype:s:vnd.android.cursor.item/name --bind data1:s:$name")
        shell("content insert --uri content://com.android.contacts/data --bind raw_contact_id:i:$raw --bind mimetype:s:vnd.android.cursor.item/phone_v2 --bind data1:s:$number --bind data2:i:2")
        assertTrue("contact $id", number in shell("content query --uri content://com.android.contacts/data --projection data1"))
    }

    @Test fun asksForEachThing() {
        inst.startActivitySync(Intent(app, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        val h = (app as AiApp).hub
        inst.runOnMainSync { h.newChat() }

        assertEquals("Added milk and eggs to a new list, shopping.", ask(h, "Add milk and eggs to my shopping list")); assertEquals("On your shopping list: milk and eggs.", ask(h, "What's on my shopping list?"))
        assertEquals("Took milk off your shopping list.", ask(h, "Take milk off my list")); assertTrue("eggs" in file.readText().lowercase() && "milk" !in file.readText().lowercase())
        ask(h, "ஷாப்பிங் லிஸ்ட்ல பால் சேர்").let { assertTrue(it, "பால்" in it) }; assertEquals(listOf("Eggs", "பால்"), Lists(file).all.single().items.map { it.text.replaceFirstChar(Char::uppercase) })

        assertTrue("10,379" in ask(h, "EMI for 5 lakh at 9% for 5 years")); assertTrue("480" in ask(h, "Split 2400 among 5"))

        val sound = app.getSystemService(AudioManager::class.java); val most = sound.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
        ask(h, "Set the volume to 40 percent").let { assertTrue(it, it.startsWith("The volume is at ")) }; assertEquals(most * 0.4, sound.getStreamVolume(AudioManager.STREAM_MUSIC).toDouble(), 0.51)
        val before = sound.getStreamVolume(AudioManager.STREAM_MUSIC); ask(h, "volume up"); assertTrue(sound.getStreamVolume(AudioManager.STREAM_MUSIC) > before)
        ask(h, "mute").let { assertTrue(it, it.startsWith("Muted")) }; assertTrue(sound.isStreamMute(AudioManager.STREAM_MUSIC)); ask(h, "unmute"); assertFalse(sound.isStreamMute(AudioManager.STREAM_MUSIC))
        ask(h, "Torch on").let { assertTrue(it, it == "The torch is on." || it == "This phone has no torch." || "camera" in it) }; ask(h, "Torch off")
        assertTrue("only you" in ask(h, "Turn on Bluetooth")); assertEquals(Settings.ACTION_BLUETOOTH_SETTINGS, opened.all.last().action)
        assertTrue("I can set alarms" in ask(h, "Why you can't able to access my alarm?"))

        // it says why before Android asks, and takes no for an answer
        val n = h.messages.size; send(h, "Call Amma"); waitFor("the reason") { h.contactsWhy != null }
        assertTrue("stay on this phone" in h.contactsWhy!!); inst.runOnMainSync { h.answerContactsWhy(false) }; waitFor("the answer") { h.messages.size == n + 2 }
        assertTrue(h.messages.last().text, "only if you allow" in h.messages.last().text)

        inst.uiAutomation.grantRuntimePermission(app.packageName, Manifest.permission.READ_CONTACTS)
        contact(1, "Amma", "0000000101"); contact(2, "Quillon", "0000000102"); contact(3, "Quillan", "0000000103")
        opened.all.clear()
        assertEquals("Amma is in the dialer. Press the call button to ring.", ask(h, "Call Amma"))
        opened.all.single().let { assertEquals(Intent.ACTION_DIAL, it.action); assertEquals("0000000101", it.data!!.schemeSpecificPart) }
        assertTrue("I can't find" in ask(h, "Call Zebedee")); assertEquals(1, opened.all.size)

        // neither the model nor the log gets any of it
        val seen = Prompt.turns(h.messages.toList(), "Hello").joinToString("\n") { it.text }
        assertFalse(seen, "0000000101" in seen || "On your shopping list: milk" in seen || "Call Amma" in seen || Daily.LISTS in seen || Daily.CONTACTS in seen)
        shell("logcat -d").let { log -> for (w in listOf("0000000101", "Quillon", "shopping list: milk")) assertFalse("$w is in the log", w in log) }
        inst.runOnMainSync { h.newChat() }
    }

    /** What went wrong on a real phone on 27 December 2026, sentence by sentence. */
    @Test fun wordsFromARealPhone() {
        for (p in listOf(Manifest.permission.READ_CALENDAR, Manifest.permission.WRITE_CALENDAR)) inst.uiAutomation.grantRuntimePermission(app.packageName, p)
        inst.startActivitySync(Intent(app, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        val h = (app as AiApp).hub
        inst.runOnMainSync { h.newChat() }; h.remembered.clear()
        fun says(q: String, vararg parts: String) = ask(h, q).also { a -> for (p in parts) assertTrue("$q: $a", p in a); assertEquals("no model for $q", "", h.messages.last().model) }

        // a note and a question in one go: the note is kept, and the question answered from it
        val n = h.messages.size; send(h, "Remember that my exam is on 12 March, then in a new chat, when is my exam?"); waitFor("both answers") { h.messages.size >= n + 4 }
        assertTrue(h.messages[n + 1].text, h.messages[n + 1].text.startsWith("I'll remember: “My exam is on 12 March”.")); assertTrue(h.messages.last().text, h.messages.last().text.startsWith("You asked me to remember: “My exam is on 12 March”."))
        inst.runOnMainSync { h.newChat() }
        assertEquals("I heard only “When is my …”. What comes after that?", ask(h, "When is my")); says("exam", "You asked me to remember: “My exam is on 12 March”.")

        // the list knows what is on it
        assertEquals("Should I add milk to your shopping list?", ask(h, "We ran out of milk")); says("yes", "Added milk to")
        assertEquals("Milk is already on your shopping list.", ask(h, "We ran out of milk")); says("Is milk on my shopping list?", "Yes, milk is on your shopping list."); says("Did you add milk?", "Yes, milk is on your shopping list."); assertEquals(1, Lists(file).all.single().items.size)

        // the torch after the calendar, heard right and heard wrong
        ask(h, "What's on my calendar today?"); assertTrue(h.messages.last().sent != null)
        ask(h, "Torch on").let { assertTrue(it, it == "The torch is on." || it == "This phone has no torch." || "camera" in it) }
        ask(h, "What's on my calendar today?"); assertEquals("Should I turn on the torch?", ask(h, "Dot on")); ask(h, "yes").let { assertTrue(it, it == "The torch is on." || it == "This phone has no torch." || "camera" in it) }; ask(h, "Torch off")
        ask(h, "What's on my calendar today?"); says("Is that all?", "I can't answer that one about your calendar.")

        // two readings, and three expressions
        says("Solve x by 3, plus x plus 2 by 4, equals 5.", "1. x/3 + x + 2/4 = 5", "2. x/3 + (x + 2)/4 = 5", "Which one do you mean, 1 or 2?"); says("the second one", "**Answer: x = 54/7")
        says("Add the following expressions:\n7xy + 5yz - 3zx, 4yz + 9zx - 4y, and -3xz + 5x - 2xy", "**Answer: 5xy + 3xz + 9yz + 5x - 4y**")
        inst.runOnMainSync { h.newChat() }; h.remembered.clear()
    }

    @Test fun ticksAList() {
        val lists = Lists(null)
        inst.runOnMainSync { lists.add("Shopping", listOf("Milk", "Two litres of cold pressed groundnut oil from the shop next to the station")) }
        screen.setContent { AppTheme("light") { CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, 1.3f)) { Box(Modifier.requiredSize(360.dp, 640.dp)) { ListsPage(lists) } } } }
        screen.onNodeWithText("Milk").performClick().assertIsOn(); assertEquals(listOf(true, false), lists.all.single().items.map { it.done })
        screen.onNodeWithText("Remove ticked").assertIsDisplayed().performClick(); screen.onNodeWithText("Milk").assertDoesNotExist()
        screen.onNode(hasSetTextAction()).performTextInput("Rice, sugar"); screen.onNodeWithText("Add").assertIsDisplayed().performClick()
        screen.onNodeWithText("Rice").assertIsDisplayed(); assertEquals(3, lists.all.single().items.size)
        screen.onNodeWithText("Delete list").performClick(); screen.onNodeWithText("Keep").performClick(); assertEquals(1, lists.all.size)
        screen.onNodeWithText("Delete list").performClick(); screen.onNodeWithText("Delete").performClick(); screen.waitForIdle(); assertTrue(lists.all.isEmpty())
    }
}
