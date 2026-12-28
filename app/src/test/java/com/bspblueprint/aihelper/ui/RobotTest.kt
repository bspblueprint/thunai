package com.bspblueprint.aihelper.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RobotTest {
    /** Every face a character shows in the first [seconds] of a mood. */
    private fun faces(mood: Mood, seconds: Int, feeling: Feeling = Feeling.None, lively: Boolean = true) =
        (0 until seconds * 1000L step Moves.step(mood)).map { Moves.face(mood, it, 0.5f, feeling, lively) }
    private fun changesASecond(mood: Mood, seconds: Int = 60, feeling: Feeling = Feeling.None, lively: Boolean = true) =
        faces(mood, seconds, feeling, lively).zipWithNext().count { (a, b) -> a != b } / seconds.toFloat()

    @Test fun itStandsStillMostOfTheTime() {
        // each change is one drawing; a screen that moves all the time takes 60
        for (lively in listOf(true, false)) for (feeling in Feeling.entries) {
            fun rate(mood: Mood, seconds: Int = 60) = changesASecond(mood, seconds, feeling, lively)
            // the wave moves more, and lasts under two seconds
            val most = if (feeling == Feeling.Hello && lively) 4.5f else 1.5f
            // before it dozes off, too
            assertTrue("idle $feeling $lively ${rate(Mood.Idle, 29)}", rate(Mood.Idle, 29) < most + 0.2f)
            assertTrue("idle $feeling $lively ${rate(Mood.Idle)}", rate(Mood.Idle) < most)
            assertTrue("attentive $feeling $lively ${rate(Mood.Attentive)}", rate(Mood.Attentive) < most)
            assertTrue("thinking $feeling $lively ${rate(Mood.Thinking)}", rate(Mood.Thinking) < 3f)
            assertTrue("speaking $feeling $lively ${rate(Mood.Speaking)}", rate(Mood.Speaking) < 7f)
        }
    }

    @Test fun aFeelingShows() {
        val plain = Moves.face(Mood.Speaking, 0)
        val shown = Feeling.entries.filter { it != Feeling.None }.map { Moves.face(Mood.Speaking, 0, 0f, it) }
        assertEquals("each looks like no other", shown.size, shown.toSet().size)
        shown.forEach { assertFalse(it == plain) }
        // switched off, only the mood is left
        Feeling.entries.forEach { assertEquals(plain, Moves.face(Mood.Speaking, 0, 0f, it, lively = false)) }
        // the mouth still moves with the words
        Feeling.entries.forEach { f -> assertTrue("$f", faces(Mood.Speaking, 5, f).map { it.mouth }.distinct().size > 6) }
        // it stays a moment after the last word, and then goes
        assertEquals(1f, Moves.face(Mood.Idle, 1000, 0f, Feeling.Happy).happy)
        assertEquals(0f, Moves.face(Mood.Idle, Moves.AFTER + 100, 0f, Feeling.Happy).happy)
    }

    @Test fun byItselfItWinksWagsAndDozes() {
        val idle = faces(Mood.Idle, 29)
        assertTrue("it winks", idle.any { it.wink == 0f && it.open == 1f })
        assertTrue("its ears or tail move both ways", idle.any { it.wag == 1f } && idle.any { it.wag == -1f })
        val later = Moves.face(Mood.Idle, Moves.DOZE + 5000)
        assertTrue("it dozes", later.mark == Mark.Sleep && later.open < 0.5f)
        assertEquals("and lies still", later, Moves.face(Mood.Idle, Moves.DOZE + 9000))
        assertTrue("not when switched off", faces(Mood.Idle, 60, lively = false).all { it.wink == 1f && it.wag == 0f && it.mark == Mark.None })
    }

    @Test fun theFeelingComesFromTheWords() {
        fun of(reply: String, heard: String = "What is a device tree?") = feelingOf(reply, heard)
        assertEquals(Feeling.None, of("A device tree describes the hardware."))
        assertEquals(Feeling.None, of("", ""))
        assertEquals(Feeling.Sorry, of("Sorry, I can't do that."))
        assertEquals(Feeling.Sorry, of("I do not understand. Please say it again."))
        assertEquals(Feeling.Sorry, of("மன்னிக்கவும், எனக்குப் புரியவில்லை."))
        assertEquals("further down it is about the thing asked", Feeling.None, of("The kernel is loaded by U-Boot. After that the boot loader is gone from memory, and its commands are too, which means that from Linux I cannot say."))
        assertEquals(Feeling.Laughing, of("Why did the kernel panic? It saw its own stack.", "Tell me a joke"))
        assertEquals(Feeling.Laughing, of("Haha, that is a good one."))
        assertEquals(Feeling.Happy, of("Any time.", "Thank you"))
        assertEquals(Feeling.Happy, of("Congratulations on the new board!"))
        assertEquals(Feeling.Happy, of("வாழ்த்துகள்!"))
        assertEquals("a whole word only", Feeling.None, of("It is on 26 November.", "When is Thanksgiving?"))
        assertEquals(Feeling.Surprised, of("Wow, that is fast."))
        assertEquals(Feeling.Curious, of("Which board do you mean?"))
    }

    @Test fun everyMoodLooksDifferent() {
        val idle = faces(Mood.Idle, 12); val attentive = faces(Mood.Attentive, 12); val thinking = faces(Mood.Thinking, 12); val speaking = faces(Mood.Speaking, 12)
        listOf(idle, attentive, thinking, speaking).forEach { f -> assertTrue("it blinks", f.any { it.open == 0f } && f.count { it.open == 1f } > f.size * 0.8) }
        assertTrue("the mouth moves only when it speaks", (idle + attentive + thinking).all { it.mouth == 0f } && speaking.map { it.mouth }.distinct().size > 6)
        assertTrue("the ears go out when it listens", attentive.all { it.ears == 1f } && (idle + thinking + speaking).all { it.ears == 0f })
        assertEquals("the dots light up in turn", setOf(0, 1, 2), thinking.map { it.dots }.toSet())
    }

    @Test fun aChangeOfMoodHasNoJump() {
        val from = Moves.face(Mood.Idle, 0); val to = Moves.face(Mood.Attentive, 0)
        assertEquals(to.tilt / 2, from.towards(to, 0.5f).tilt, 0.001f)
        assertEquals(to, from.towards(to, 1f))
    }

    @Test fun aVoiceIsToldFromTheRoom() {
        fun heard(room: Float, voice: Float): Pair<Boolean, Boolean> {
            val l = Loudness(); var t = 0L; var quiet = false
            repeat(300) { t += 100; if (l.speaks(room, t) && it > 150) quiet = true }
            t += 100
            return quiet to l.speaks(voice, t)
        }
        assertEquals("a silent room", false to true, heard(0.002f, 0.03f))
        assertEquals("a fan", false to true, heard(0.02f, 0.12f))
        val l = Loudness()
        assertTrue(l.speaks(0.1f, 1000)); assertTrue("a short pause", l.speaks(0.001f, 1500)); assertFalse("silence", l.speaks(0.001f, 1800))
    }
}
