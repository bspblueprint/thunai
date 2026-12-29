package com.bspblueprint.aihelper

import com.bspblueprint.aihelper.notes.Chunks
import com.bspblueprint.aihelper.notes.FollowUp
import com.bspblueprint.aihelper.notes.FollowUp.Asked
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Which words a question about a file takes over from the one before. The chips are made up. */
class FollowUpTest {
    private val address = Asked("What is the I2C address of the QX731?", "It is 0x4B (qx731.txt).", true)

    @Test fun takesOverWhatIsMissing() {
        for (q in listOf("And what about its speed?", "How fast can it run?", "what about the speed", "Does it need a resistor?", "Can they be soldered by hand?"))
            FollowUp.carried(q, listOf(address)).let { assertEquals(q, listOf("qx731"), it) }
    }

    @Test fun aQuestionThatStandsAloneTakesNothing() {
        for (q in listOf("What is the capital of Japan?", "Does the QX731 keep its address?", "Who wrote the driver?", "What time is it?", "Is it possible to learn C in a year?", "What is the plan for this week?"))
            assertEquals(q, emptyList<String>(), FollowUp.carried(q, listOf(address)))
    }

    @Test fun onlyRightAfterAnAnswerFromAFile() {
        assertEquals(emptyList<String>(), FollowUp.carried("And its speed?", emptyList()))
        assertEquals(emptyList<String>(), FollowUp.carried("And its speed?", listOf(address, Asked("Who was Tesla?", "An inventor.", false))))
    }

    @Test fun goesBackOverSeveral() {
        val chat = listOf(Asked("Tell me about the ZR900 board", "A board.", true), address, Asked("And its speed?", "400 kHz", true))
        val c = FollowUp.carried("Is that the maximum?", chat); assertTrue("$c", listOf("qx731") == c); assertFalse("a question before the last whole one is over: $c", "zr900" in c)
    }

    @Test fun theNameMayBeInTheAnswer() = assertTrue("qx731" in FollowUp.carried("What is its address?", listOf(Asked("Which sensor is on the board?", "The QX731 is on bus 1.", true))))

    @Test fun withoutANameTheWordsComeAlong() = assertEquals(listOf("alert", "pin", "sensor"), FollowUp.carried("Does it need a resistor?", listOf(Asked("What is the alert pin of the sensor?", "An output.", true))))

    @Test fun theSameOfAnotherPart() {
        val c = FollowUp.carried("What about the ZR900?", listOf(address)); assertEquals(listOf("i2c", "address"), c)
    }

    @Test fun aPastedTextIsNoFollowUp() = assertEquals(emptyList<String>(), FollowUp.carried("It says:\nprobe failed", listOf(address)))

    /** As it was on a phone: the motor's file says "speed" so often that it came first. */
    @Test fun staysInTheFilesThatNameIt() {
        val rows = listOf("motor" to "The ZR900 has a maximum speed. Speed, speed.", "sensor" to "The QX731 is a sensor.", "sensor" to "The bus speed is 400 kHz.")
        fun of(own: List<String>, carried: List<String>) = FollowUp.sameFiles(rows, own, carried, { it.first }, { it.second }).map { it.first }
        assertEquals(listOf("sensor", "sensor"), of(listOf("maximum", "speed"), listOf("qx731")))
        assertEquals("both are compared", 3, of(listOf("faster", "zr900"), listOf("qx731")).size)
        assertEquals("a question that stands alone looks everywhere", 3, of(listOf("qx731", "speed"), emptyList()).size)
        assertEquals("no file has the name", 3, of(listOf("speed"), listOf("ab1234")).size)
        assertEquals("only words were carried", 3, of(listOf("speed"), listOf("alert")).size)
    }

    /** The files as the index has them: the speed of another chip must not win. */
    @Test fun findsTheRightPart() {
        val parts = listOf(
            "The QX731 has the I2C address 0x4B. It is a sensor.", "The QX731 bus speed is up to 400 kHz on I2C.",
            "The ZR900 motor has a speed of 3000 turns. The speed is set by a knob, and speed matters.", "The fan speed is low.", "Paint the box blue.",
        )
        fun words(s: String) = Regex("[a-z0-9]+").findAll(s.lowercase()).map { it.value }.toSet()
        fun best(q: String, carried: List<String>): String {
            val own = Chunks.terms(q); val df = (own + carried).associateWith { t -> parts.count { t in words(it) } }
            return parts.maxByOrNull { Chunks.score(it, own, carried, df, parts.size, 10.0) }!!
        }
        val q = "And what about its speed?"
        assertFalse("alone it finds another chip", best(q, emptyList()).startsWith("The QX731"))
        assertEquals(parts[1], best(q, FollowUp.carried(q, listOf(address))))
    }
}
