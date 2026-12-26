package com.bspblueprint.aihelper

import android.app.Application
import android.os.SystemClock
import android.util.Log
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.bspblueprint.aihelper.llm.Llm
import com.bspblueprint.aihelper.llm.Models
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/** Questions about the phone's own processor, asked in the chat. The test phones tell neither a chip's name nor a speed, so they show that nothing is made up then; the real names are in ProcessorTest. */
@RunWith(AndroidJUnit4::class)
class ProcessorOnPhoneTest {
    private val inst = InstrumentationRegistry.getInstrumentation()
    private val app = inst.targetContext.applicationContext as Application

    private fun until(what: String, seconds: Int = 300, done: () -> Boolean) { val end = SystemClock.elapsedRealtime() + seconds * 1000L; while (!done()) { assertTrue("$what took too long", SystemClock.elapsedRealtime() < end); Thread.sleep(20) } }
    private fun ask(h: Hub, q: String): Msg {
        val n = h.messages.size; val began = SystemClock.elapsedRealtime()
        inst.runOnMainSync { h.send(q) }; until(q) { h.messages.size == n + 2 && !h.busy && !h.checking }
        Thread.sleep(100)
        return h.messages.last().also { Log.i("AiHelperTest", "processor: '$q' -> ${it.model.ifEmpty { "no model" }}: ${it.text} (${SystemClock.elapsedRealtime() - began} ms)") }
    }

    @After fun unload() { Models.all.forEach { Llm.unload(it.slot) }; Store(app).currentChat = null }

    @Test fun thePhoneAnswersForItself() {
        TheModel.inPlace(app)
        Store(app).apply { speak = false; currentChat = null; useWeb = false; bigModel = null }
        lateinit var h: Hub
        inst.runOnMainSync { h = Hub(app) }
        Log.i("AiHelperTest", "processor: ${h.phone.processor}, now ${h.phone.clocks()}, called ${h.phone.names}")
        assertEquals(Runtime.getRuntime().availableProcessors(), h.phone.processor.count)

        // the facts need no model; the test would come out wrong while one is being loaded
        fun own(q: String) = ask(h, q).also { assertEquals(q, "", it.model); assertTrue(it.text, it.text.startsWith("This phone") || it.text.startsWith("இந்த போன")) }.text
        until("loading begins", 20) { h.model == ModelState.Loading || h.model == ModelState.Ready }
        if (h.model == ModelState.Loading) own("Test the CPU speed").let { assertTrue(it, "busy loading" in it || "test is done" in it) }
        own("What is the processor used in this mobile?").let { assertTrue(it, "cores" in it && "Helio" !in it) }
        own("How many cores?").let { assertTrue(it, "${h.phone.processor.count} cores" in it) }
        own("how many calls")
        assertFalse("no speed that can't be", h.messages.any { "0 GHz" in it.text })
        own("What is the current speed of the CPU?").let { assertTrue(it, Regex("at [0-9.]*[1-9] GHz").containsMatchIn(it) || "doesn't tell the speed" in it) }
        own("இந்த போனில் என்ன processor இருக்கு")

        until("the models") { h.model == ModelState.Ready }
        val n = h.messages.size
        inst.runOnMainSync { h.send("Test the CPU speed") }
        until("the test begins", 20) { h.testingCpu }
        // another question has to wait, or the model would work at the same time
        inst.runOnMainSync { h.send("What is 2 + 2?") }
        until("the test", 60) { h.messages.size == n + 2 && !h.checking }
        val test = h.messages.last().text; Log.i("AiHelperTest", "processor: $test")
        assertTrue(test, Regex("all \\d+ together [0-9.]+ billion").containsMatchIn(test) && Regex("ran at [0-9.]+ GHz").containsMatchIn(test)); assertFalse(h.testingCpu)

        // another processor is a question for the model, which gets none of these facts
        ask(h, "How many cores does the Raspberry Pi 5 have?").let { a -> assertTrue(a.model.isNotEmpty()); assertFalse(a.text, "This phone" in a.text) }
        assertFalse("This phone's processor" in h.messages[h.messages.size - 2].sent.orEmpty())
        ask(h, "Is the processor in my phone good for large games?").let { assertTrue(it.model.isNotEmpty()) }
        assertTrue(h.messages[h.messages.size - 2].sent, "This phone's processor is" in h.messages[h.messages.size - 2].sent.orEmpty())
    }
}
