package com.bspblueprint.aihelper

import com.bspblueprint.aihelper.notes.Excerpt
import com.bspblueprint.aihelper.notes.Hit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** What the model gets of a note. The chip is made up. */
class ExcerptTest {
    private val prose = """
        The QX731 is a small temperature sensor for boards and cabinets. It comes in a package with six pins.
        The housing is made of black plastic and can be cleaned with alcohol. The part was first shown in Quuxville.
        It is sold on reels of three thousand pieces. A paper label on the reel names the week of production.
        The alert pin is an open drain output and needs a pull-up resistor. It goes low when the limit is passed.
        Reels are stored in dry bags. Opened bags are closed again with tape. The colour of the label has no meaning.
        The sensor talks to the processor over I2C. The bus runs at up to 400 kHz. Older parts were slower.
    """.trimIndent()

    @Test fun keepsWhatGoesWithTheQuestion() {
        val e = Excerpt.of(prose, "Does the alert pin need a resistor?")
        assertTrue(e, "needs a pull-up resistor" in e && "It goes low when the limit is passed." in e)
        assertFalse(e, "Quuxville" in e || "alcohol" in e); assertTrue(e, "…" in e); assertTrue(e.length < prose.length * 0.75)
    }

    @Test fun aNumberMayStandInOtherWords() {
        // no word of the question is in the sentence with the answer, nor next to it
        val far = prose.replace("The sensor talks to the processor over I2C. ", "The sensor talks to the processor over I2C. It needs two wires. They may be long. ")
        val e = Excerpt.of(far, "How fast can I2C be?"); assertTrue(e, "400 kHz" in e); assertFalse(e, "alcohol" in e)
    }

    @Test fun twoThingsAtOnce() {
        val e = Excerpt.of(prose, "Does the alert need a resistor, and what is the label for?")
        assertTrue(e, "pull-up resistor" in e && "names the week of production" in e)
    }

    @Test fun whatItMeansStaysToo() {
        val e = Excerpt.of(prose, "What happens when the limit is passed?")
        assertTrue(e, "It goes low when the limit is passed." in e && "The alert pin is an open drain output" in e)
    }

    @Test fun warningsStay() {
        val e = Excerpt.of(prose.replace("Opened bags are closed again with tape.", "Do not use the part above 60 volts."), "Does the alert pin need a resistor?")
        assertTrue(e, "Do not use the part above 60 volts." in e)
    }

    @Test fun wholeWhenTheWholeIsAskedFor() = listOf("Summarize the QX731 alert pin", "Explain the alert pin", "List the pins").forEach { assertEquals(prose, Excerpt.of(prose, it)) }

    @Test fun wholeWhenNothingFitsOrItIsShort() {
        assertEquals(prose, Excerpt.of(prose, "Who is the plumber?"))
        assertEquals("The bus is I2C. The rest is not.", Excerpt.of("The bus is I2C. The rest is not.", "Which bus?"))
    }

    private val filler = "This chapter is about the supply of the part, which should be clean. It was written for people who make boards, and who know what a supply is. " +
        "Nothing in it is new to them. The figures are for the usual housing. The next chapter is about the alert pin.\n"
    @Test fun tablesCodeAndLogsStayWhole() {
        val table = filler + "Symbol Parameter Min Max Unit\nVDD Supply voltage 1.4 3.6 V\nIDD Supply current 0.5 10 uA\nTA Ambient -40 125 C\n"
        val marked = filler + "| Pin | Name |\n|---|---|\n| 1 | SCL |\n| 2 | GND |\n"
        val dts = filler + "&i2c1 {\n    status = \"okay\";\n    clock-frequency = <400000>;\n};\n"
        val log = filler + "[    1.204] qx731 1-0048: probe failed\n[    1.207] i2c i2c-1: timeout\n"
        val registers = filler + "Address: 0x48\nBus: I2C\nReset value: 0x0000\n"
        for (t in listOf(table, marked, dts, log, registers)) assertEquals(t, Excerpt.of(t, "What is the supply voltage?"))
    }

    @Test fun sentencesGoOverTheLinesOfAPdf() {
        assertEquals(listOf("The clock runs at max. 400 kHz on the bus, see Fig. A for it.", "It stops when idle.", "- first point", "- second point"),
            Excerpt.sentences("The clock runs at max. 400 kHz on\nthe bus, see Fig. A for it. It stops\nwhen idle.\n\n- first point\n- second point"))
        assertFalse(Excerpt.isLaidOut(prose))
    }

    @Test fun theModelGetsTheExcerptAndTheFilesName() {
        val p = Prompt.withNotes("Does the alert pin need a resistor?", listOf(Hit("qx731.txt", 2, prose, 3.0)))
        assertTrue(p, "[1] qx731.txt, part 2:" in p && "needs a pull-up resistor" in p && "alcohol" !in p && p.endsWith("My question: Does the alert pin need a resistor?"))
    }
}
