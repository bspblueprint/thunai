package com.bspblueprint.aihelper

import android.app.Application
import android.os.SystemClock
import android.util.Log
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.bspblueprint.aihelper.english.Practice
import com.bspblueprint.aihelper.llm.Llm
import com.bspblueprint.aihelper.llm.Models
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/** English with the real Gemma: what was wrong in the last message, and a practice talk from its beginning to its summary. */
@RunWith(AndroidJUnit4::class)
class EnglishOnPhoneTest {
    private val app = InstrumentationRegistry.getInstrumentation().targetContext.applicationContext as Application

    @After fun unload() { Models.all.forEach { Llm.unload(it.slot) } }

    @Test fun englishWithLlamaCpp() {
        TheModel.inPlace(app)
        Store(app).apply { speak = false; useWeb = false; bigModel = null }
        englishOnThisPhone(app, Models.GEMMA.short)
    }
}

/** The same for each way that Gemma works in. */
internal fun englishOnThisPhone(app: Application, gemma: String) {
    val inst = InstrumentationRegistry.getInstrumentation()
    fun until(what: String, done: () -> Boolean) { val end = SystemClock.elapsedRealtime() + 400_000; while (!done()) { assertTrue("$what took too long", SystemClock.elapsedRealtime() < end); Thread.sleep(20) } }
    lateinit var h: Hub
    inst.runOnMainSync { h = Hub(app) }
    until("loading") { h.model != ModelState.Loading }
    assertEquals(ModelState.Ready, h.model)
    fun ask(q: String): Msg {
        val n = h.messages.size; val b = SystemClock.elapsedRealtime()
        inst.runOnMainSync { h.send(q) }
        until(q) { h.messages.size == n + 2 && !h.busy && h.messages.last().text.isNotEmpty() }
        Thread.sleep(150)
        return h.messages.last().also { Log.i("AiHelperTest", "english: '$q' -> ${it.model.ifEmpty { "no model" }}, ${SystemClock.elapsedRealtime() - b} ms: ${it.text.replace("\n", " / ")}") }
    }
    // the last message, word for word
    ask("Yesterday I go to the market and I buy some vegetables.")
    val wrong = ask("What was wrong in what I just said?")
    assertEquals(gemma, wrong.model); assertTrue(wrong.text, wrong.text.startsWith("Say: Yesterday I went to the market and I bought some vegetables")); assertTrue(wrong.text, "\u201cgo\u201d should be \u201cwent\u201d" in wrong.text)
    val again = ask("Correct my previous sentence"); assertEquals("known by now: no model", "", again.model); assertEquals(wrong.text, again.text)
    val inTamil = ask("\u0BA8\u0BBE\u0BA9\u0BCD \u0B87\u0BAA\u0BCD\u0BAA \u0B9A\u0BCA\u0BA9\u0BCD\u0BA9\u0BA4\u0BC1\u0BB2 \u0B8E\u0BA9\u0BCD\u0BA9 \u0BA4\u0BAA\u0BCD\u0BAA\u0BC1?"); assertTrue(inTamil.text, "went" in inTamil.text && inTamil.text.any { it in '\u0B80'..'\u0BFF' })
    // the chat goes on as before, and isn't corrected
    val on = ask("What is the capital of France? One word."); assertTrue(on.text, "Paris" in on.text); assertFalse(on.text, on.text.startsWith("Say:"))
    assertTrue(ask("Check my grammar: We have been testing this since Monday.").text.endsWith("is correct."))

    inst.runOnMainSync { h.startPractice() }
    until("the topics") { h.messages.size == 2 }
    assertEquals("", h.practice)
    val first = ask("Daily life"); assertTrue(first.text, first.text.endsWith("?")); assertEquals("Daily life", h.practice)
    val a = ask("Yesterday I buy new shoes for my daughter."); assertTrue(a.text, a.text.startsWith("Say: **Yesterday I bought new shoes for my daughter.**\n\n")); assertTrue(a.text, a.text.trimEnd().endsWith("?"))
    val b = ask("She was very happy."); assertFalse("nothing to correct: ${b.text}", b.text.startsWith("Say:"))
    // no alarm is set in a practice talk
    val c = ask("I set an alarm for 6 AM every day."); assertFalse(c.text, "Alarm set" in c.text); assertEquals(gemma, c.model)
    val d = ask("He go to the office at nine."); assertTrue(d.text, "He goes to the office at nine." in d.text)
    // closed and opened again, which begins a new chat: the talk is still on in the one that is opened from the list
    val chat = h.chatId
    inst.runOnMainSync { h = Hub(app); assertTrue(h.messages.isEmpty()); h.openChat(chat) }
    until("loading again") { h.model == ModelState.Ready && h.messages.size == 12 }
    assertEquals("Daily life", h.practice)
    val end = ask("Stop practice"); assertTrue(end.text, end.text.startsWith("Good practice! You said 4 things, and 2 were right.")); assertTrue(end.text, "Yesterday I bought new shoes for my daughter." in end.text && "He goes to the office at nine." in end.text)
    assertNull(h.practice); assertEquals(Practice.ENDED, end.practice)
    assertNotNull(h.messages.firstOrNull { it.right == "He goes to the office at nine." })
}
