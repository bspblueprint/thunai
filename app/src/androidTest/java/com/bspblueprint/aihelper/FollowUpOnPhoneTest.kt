package com.bspblueprint.aihelper

import android.app.Application
import android.net.Uri
import android.os.SystemClock
import android.util.Log
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.bspblueprint.aihelper.llm.Llm
import com.bspblueprint.aihelper.llm.Models
import com.bspblueprint.aihelper.notes.Notes
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/** Asking on about a file, through the chat, with the real Gemma. Both chips are made up. */
@RunWith(AndroidJUnit4::class)
class FollowUpOnPhoneTest {
    private val inst = InstrumentationRegistry.getInstrumentation()
    private val app = inst.targetContext.applicationContext as Application
    private val files = PARTS.map { (n, t) -> File(app.cacheDir, n) to t }
    private val notes = Notes(app)

    private fun until(what: String, seconds: Int = 300, done: () -> Boolean) { val end = SystemClock.elapsedRealtime() + seconds * 1000L; while (!done()) { assertTrue("$what took too long", SystemClock.elapsedRealtime() < end); Thread.sleep(20) } }

    @After fun clean() {
        notes.docs().filter { d -> files.any { it.first.name == d.name } }.forEach { notes.delete(it.id) }; notes.close(); files.forEach { it.first.delete() }
        Models.all.forEach { Llm.unload(it.slot) }; Store(app).useWeb = true
    }

    @Test fun asksOnAboutTheSameChip() {
        TheModel.inPlace(app)
        Store(app).apply { speak = false; useWeb = false; useNotes = true; bigModel = null }
        files.forEach { (f, t) -> f.writeText(t); notes.add(Uri.fromFile(f)) {} }
        lateinit var h: Hub
        inst.runOnMainSync { h = Hub(app) }
        until("loading") { h.model != ModelState.Loading }; assertEquals(ModelState.Ready, h.model)
        inst.runOnMainSync { h.newChat() }
        fun ask(q: String): Msg {
            val n = h.messages.size; inst.runOnMainSync { h.send(q) }; until(q) { h.messages.size == n + 2 && !h.busy }; Thread.sleep(100)
            return h.messages.last().also { Log.i("AiHelperTest", "follow-up: $q -> ${it.text.replace("\n", " / ")} | ${it.sources} | ${it.stats}") }
        }
        val alone = notes.search("And what about its maximum speed?", 1).firstOrNull()?.doc
        Log.i("AiHelperTest", "follow-up: alone the question finds $alone")
        assertEquals("the words alone lead to the other chip", "zr900.txt", alone)
        ask("What is the I2C address of the QX731?").let { assertTrue(it.text, "0x4B" in it.text) }
        ask("And what about its maximum speed?").let { assertTrue("${it.sources}", it.sources.first().startsWith("qx731.txt")); assertTrue(it.text, Regex("400 ?k", RegexOption.IGNORE_CASE).containsMatchIn(it.text)) }
        // a new subject gets no part of a file. What Gemma says to it isn't judged here: with "Answer from them first" still in the chat, it can say that the files don't have it
        ask("What is the capital of Japan?").let { assertEquals(emptyList<String>(), it.sources) }
        inst.runOnMainSync { h.newChat() }
    }

    private companion object {
        val PARTS = listOf(
            "qx731.txt" to """
The QX731 is a temperature sensor. The QX731 has the I2C address 0x4B, and keeps it after a reset. Its housing has six pins, and is made of black plastic. It is sold on reels of three thousand pieces. A label on each reel names the week of production. Reels are kept in dry bags. Opened bags are closed again with tape. Boxes may be stacked, but heavy goods should stand on the floor. The first samples were shown at a fair. Many visitors asked for a version with a longer cable, and that version was never made. The factory has two halls. In the first one the parts are made, and in the second one they are tested by machines, all day and all night. People come in only when a machine asks for help. The halls are kept dry and cool.

The maximum bus speed of the QX731 is 400 kHz. Long wires between boards make the edges weak, and then a slower clock helps. The supply of the QX731 should come from a regulator near the part. A small capacitor belongs next to the supply pin.
""".trim(),
            "zr900.txt" to """
The ZR900 is a motor. Its maximum speed is 3000 turns a minute. The speed is set by a knob. A lower speed makes less noise, and the maximum speed needs a fan. Speed is shown on a display.
""".trim(),
        )
    }
}
