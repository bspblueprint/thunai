package com.bspblueprint.aihelper

import com.bspblueprint.aihelper.voice.EarlySound
import com.bspblueprint.aihelper.voice.Sound
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AssistantTest {
    @Test fun whatStandsInTheWay() {
        assertNull(Hurdle.of(true, VoiceState.Ready, ModelState.Ready))
        // the first words are kept until these are there
        assertNull(Hurdle.of(true, VoiceState.Loading, ModelState.Loading))
        assertEquals(Hurdle.Microphone, Hurdle.of(false, VoiceState.Ready, ModelState.Ready))
        assertEquals(Hurdle.Speech, Hurdle.of(true, VoiceState.Off, ModelState.Ready))
        assertEquals(Hurdle.Speech, Hurdle.of(true, VoiceState.Downloading(4, false), ModelState.Missing))
        assertEquals(Hurdle.Models, Hurdle.of(true, VoiceState.Ready, ModelState.Missing))
        assertEquals(Hurdle.Models, Hurdle.of(true, VoiceState.Loading, ModelState.Problem("x")))
    }

    @Test fun waitsForAnUnlockedPhone() {
        listOf(
            "Set an alarm for 6 AM", "Set a timer for 10 minutes", "Remind me to call the bank tomorrow at 5 PM", "When is my next alarm?", "What do my notes say about the I2C address?",
            "Read my messages", "What did I ask you yesterday?", "What is in my calendar today?", "Review my portfolio", "I want to invest 25,000 today", "What is ITC current price?", "What is the weather?", "How much salary did I write in my notes?",
            "What is my name?", "When is my exam?", "Remember that the blue key is in the drawer", "Note down that Kumar has the key", "What did I ask you to remember?", "Forget the exam", "Where did I keep the key?", "What is Kumar's number?",
            "How should I prepare for my exam?", "சாவி மேசையில் இருக்கு ஞாபகம் வச்சுக்கோ", "யூடியூப் திற", "என் குறிப்புகளில் என்ன இருக்கு?",
        ).forEach { assertTrue(it, Locked.needsUnlocking(it)) }
        listOf("What is the capital of France?", "What is a device tree?", "Who wrote the Thirukkural?", "Which command lists the I2C buses?", "Tell me a short story about a crow.", "How far is the moon?", "Which tool can I use to flash U-Boot?", "Where is the Taj Mahal?")
            .forEach { assertFalse(it, Locked.needsUnlocking(it)) }
    }

    /** Counts up, as fast as it is read, until [end]. */
    private class Counting(private val end: Int) : Sound {
        @Volatile var stopped = false
        private var at = 0
        override fun start() {}
        override fun read(into: ShortArray): Int { val n = minOf(into.size, end - at); for (i in 0 until n) into[i] = (at + i).toShort(); at += n; return n }
        override fun stop() { stopped = true }
    }
    private fun EarlySound.all(size: Int): List<Short> { val got = mutableListOf<Short>(); val buf = ShortArray(size); var n = read(buf); while (n > 0) { got += buf.take(n); n = read(buf) }; return got }

    @Test fun keepsTheFirstWords() {
        val from = Counting(5000); val early = EarlySound(from)
        Thread.sleep(300)
        assertArrayEquals((0 until 5000).map { it.toShort() }.toTypedArray(), early.all(700).toTypedArray())
        early.stop(); Thread.sleep(100); assertTrue(from.stopped)
    }

    @Test fun keepsTheNewestWhenNobodyReads() {
        val early = EarlySound(Counting(5000), keepAtMost = 1100)
        Thread.sleep(300)
        val got = early.all(512); early.stop()
        assertTrue("${got.size}", got.size in 600..1100); assertEquals(4999.toShort(), got.last())
        got.zipWithNext { a, b -> assertEquals(a + 1, b.toInt()) }
    }
}
