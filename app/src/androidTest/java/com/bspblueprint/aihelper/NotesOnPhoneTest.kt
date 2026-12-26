package com.bspblueprint.aihelper

import android.app.Application
import android.graphics.Bitmap
import android.os.ParcelFileDescriptor
import android.os.SystemClock
import android.util.Log
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.width
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.bspblueprint.aihelper.ui.AppScreen
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.time.LocalDate

/** "Remember that…" through the chat and on the page Notes. No model is needed. All notes are made up. */
@RunWith(AndroidJUnit4::class)
class NotesOnPhoneTest {
    @get:Rule val screen = createComposeRule()
    private val inst = InstrumentationRegistry.getInstrumentation()
    private val app = inst.targetContext.applicationContext as Application
    private val h get() = (app as AiApp).hub
    private val file = File(app.filesDir, "remembered.json")

    private fun shell(c: String) = ParcelFileDescriptor.AutoCloseInputStream(inst.uiAutomation.executeShellCommand(c)).bufferedReader().use { it.readText() }
    private fun ask(q: String, on: Hub = h): String {
        val n = on.messages.size; val began = SystemClock.elapsedRealtime()
        inst.runOnMainSync { on.send(q) }
        while (on.messages.size < n + 2) { assertTrue("no answer to $q", SystemClock.elapsedRealtime() - began < 30_000); Thread.sleep(10) }
        Log.i("AiHelperTest", "notes: answered in ${SystemClock.elapsedRealtime() - began} ms")
        assertEquals("nothing was looked up", "", on.messages.last().web); assertEquals("no model", "", on.messages.last().model)
        return on.messages.last().text
    }

    @Before @After fun clean() { inst.runOnMainSync { h.newChat() }; h.remembered.clear() }

    @Test fun remembersInANewChatAndAfterARestart() {
        assertTrue(ask("Remember that my piano exam in Quuxville is on 2 February").startsWith("I'll remember: “My piano exam in Quuxville is on 2 February”. That is "))
        ask("Remember that the spare key is with Ravi")
        inst.runOnMainSync { h.newChat() }
        assertTrue(ask("When is my piano exam?").let { it.startsWith("You asked me to remember: “My piano exam in Quuxville is on 2 February”. That is ") && "2 February 20" in it && it.endsWith("Saved today.") })
        assertTrue(ask("என் பரீட்சை எப்போது").startsWith("நீங்கள் நினைவில் வைக்கச் சொன்னது: “My piano exam"))
        assertEquals("I have no note about that, so I won't guess. Say “remember that…” and I'll keep it for the next time.", ask("Where did I keep the umbrella?"))
        assertTrue(ask("Remember my wifi password is zyzzyx99").startsWith("I don't keep passwords")); assertFalse(h.messages.any { "zyzzyx99" in it.text })
        // as after a restart: a new one reads the file
        lateinit var again: Hub; val chat = Store(app).currentChat
        inst.runOnMainSync { Store(app).currentChat = null; again = Hub(app) }
        assertTrue(ask("Who has the spare key?", again).contains("“The spare key is with Ravi”")); assertEquals(2, again.remembered.all.size)
        inst.runOnMainSync { Store(app).currentChat = chat }

        assertTrue(ask("Remember to call the bank tomorrow").endsWith("Should I also put a reminder in your calendar?"))
        assertEquals("At what time should I remind you?", ask("Yes")); assertEquals("Yes", h.messages[h.messages.size - 2].text); ask("cancel")
        assertEquals("Should I delete this note: “My piano exam in Quuxville is on 2 February”? Say yes or no.", ask("Forget my piano exam")); assertEquals(3, h.remembered.all.size)
        assertTrue(ask("Yes").startsWith("Deleted: ")); assertFalse("Quuxville" in file.readText())
        // neither the notes nor the secret are in the phone's log
        shell("logcat -d").let { log -> assertFalse("Quuxville" in log); assertFalse("zyzzyx99" in log) }
    }

    @Test fun theListCanBeChangedAndDeleted() {
        val today = LocalDate.now(); val at = System.currentTimeMillis()
        for (t in listOf("The spare key is with Ravi", "My exam is on 2 February", "The UART of the board with the long name runs at 115200 baud, and its console is on the second USB port", "அம்மா பிறந்தநாள் மார்ச் 5")) h.remembered.add(t, at, today)
        val theme = h.theme; var size by mutableStateOf(DpSize(360.dp, 780.dp)); var text by mutableStateOf(1f)
        screen.setContent { CompositionLocalProvider(LocalDensity provides Density(2.4f, text)) { Box(Modifier.requiredSize(size).testTag("phone")) { AppScreen(h, {}, {}, {}) } } }
        fun picture(name: String) { screen.waitForIdle(); File(app.filesDir, "pictures").apply { mkdirs() }.let { File(it, "$name.png") }.outputStream().use { screen.onNodeWithTag("phone").captureToImage().asAndroidBitmap().compress(Bitmap.CompressFormat.PNG, 100, it) } }
        try {
            inst.runOnMainSync { h.chooseTheme("light") }
            screen.onNodeWithContentDescription("Menu").performClick(); screen.waitForIdle(); screen.onNodeWithText("Notes").performClick()
            picture("notes-light"); inst.runOnMainSync { h.chooseTheme("dark") }; picture("notes-dark"); inst.runOnMainSync { h.chooseTheme("light") }
            text = 1.5f; picture("notes-large-text")
            screen.onNodeWithContentDescription("Delete அம்மா பிறந்தநாள் மார்ச் 5").getUnclippedBoundsInRoot().let { b -> assertTrue("$b", b.width >= 40.dp && b.right <= 360.dp) }
            text = 1f; screen.waitForIdle()

            screen.onNodeWithText("My exam is on 2 February").performScrollTo().performClick(); screen.waitForIdle()
            screen.onNode(hasSetTextAction()).performTextReplacement("My exam is on 9 February"); screen.onNodeWithText("Save").performClick(); screen.waitForIdle()
            screen.onNodeWithText("My exam is on 9 February").assertIsDisplayed()
            assertEquals(9, h.remembered.all.first { "exam" in it.text }.days.single().date.dayOfMonth)

            screen.onNodeWithText("Add a note").performScrollTo().performClick(); screen.waitForIdle()
            screen.onNode(hasSetTextAction()).performTextReplacement("My ATM PIN is 4512"); screen.onNodeWithText("Save").performClick(); screen.waitForIdle()
            assertEquals("a PIN isn't kept", 4, h.remembered.all.size); assertTrue(screen.onAllNodesWithText("This looks like a password", substring = true).fetchSemanticsNodes().isNotEmpty())
            screen.onNode(hasSetTextAction()).performTextReplacement("The gate opens at 6"); screen.onNodeWithText("Save").performClick(); screen.waitForIdle()
            assertEquals("The gate opens at 6", h.remembered.all[0].text)

            screen.onNodeWithContentDescription("Delete The gate opens at 6").performScrollTo().performClick(); screen.waitForIdle()
            screen.onNodeWithText("Cancel").performClick(); screen.waitForIdle(); assertEquals("not at one tap", 5, h.remembered.all.size)
            screen.onNodeWithContentDescription("Delete The gate opens at 6").performClick(); screen.waitForIdle()
            screen.onNodeWithText("Delete this note?").assertIsDisplayed(); screen.onAllNodesWithText("Delete").let { l -> l[l.fetchSemanticsNodes().lastIndex] }.performClick(); screen.waitForIdle()
            assertEquals(4, h.remembered.all.size); assertFalse("gate" in file.readText())
        } finally { inst.runOnMainSync { h.chooseTheme(theme) } }
    }
}
