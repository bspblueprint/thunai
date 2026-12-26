package com.bspblueprint.aihelper

import com.bspblueprint.aihelper.maths.MathCheck
import com.bspblueprint.aihelper.maths.MathLines
import com.bspblueprint.aihelper.maths.MathParts
import com.bspblueprint.aihelper.maths.MathPrompt
import com.bspblueprint.aihelper.maths.MathText
import com.bspblueprint.aihelper.maths.Tutor
import com.bspblueprint.aihelper.voice.SpokenMaths
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Maths problems explained step by step: what the code solves by itself, and how it looks over what a model wrote. */
class TutorTest {
    private fun all(vararg l: Pair<String, String?>) {
        val wrong = l.mapNotNull { (q, w) -> val g = Tutor.solve(q)?.answer; if (g == w) null else "$q\n   wanted $w\n   got    $g" }
        assertTrue(wrong.joinToString("\n", "\n"), wrong.isEmpty())
    }

    @Test fun problemsInSigns() = all(
        "Solve 3x + 8 = 29" to "x = 7", "Solve x/3 + (x + 2)/4 = 5" to "x = 54/7 (7 5/7)", "solve x² - 5x + 6 = 0" to "x = 3 or x = 2", "Solve x + y = 10 and x - y = 4" to "x = 7, y = 3",
        "Simplify 3/4 + 5/6 - 1/2" to "13/12 (1 1/12)", "Factorise 25a² - 49b²" to "(5a + 7b)(5a - 7b)", "Expand (x + 5)(x - 3)" to "x² + 2x - 15", "-(2 + 3)" to "-5", "- 5 + 3" to "-2",
        "Find the square root of 1764" to "√1,764 = 42", "HCF and LCM of 12 and 18" to "HCF = 6, LCM = 36", "Find 2x² - 3x + 1 when x = 4" to "21",
        "What is the smallest number by which 1008 must be divided to make it a perfect square?" to "7", "தீர்க்க: 3x + 8 = 29" to "x = 7",
    )

    @Test fun problemsInWords() = all(
        "Find the simple interest on ₹5,000 at 8% per annum for 2 years." to "simple interest = ₹800", "ரூ.5000க்கு ஆண்டுக்கு 8% வீதம் 2 ஆண்டுகளுக்கு தனிவட்டி காண்க." to "தனிவட்டி = ₹800",
        "The angles of a quadrilateral are in the ratio 2:3:5:8. Find the largest angle." to "160°", "find the remainder when 100 is divided by 7" to "2",
        "What is the volume of a cube of side 5 cm?" to "125 cm³", "twenty percent of three thousand" to "600",
    )

    /** What isn't sure to be understood goes to the model, and a turned question must not get the usual answer. */
    @Test fun whatItLeavesAlone() = all(
        "Ravi puts money in a bank at 8% simple interest for 3 years and gets ₹1,200 as interest. How much did he invest?" to Tutor.solve("Ravi puts money in a bank at 8% simple interest for 3 years and gets ₹1,200 as interest. How much did he invest?")?.answer.also { assertTrue("$it", it == null || "5,000" in it) },
        "Ten years ago a mother was 5 times as old as her daughter. Now the mother is 35. How old was the daughter then?" to null, "How many cubes of side 3 cm can be cut from a cube of side 6 cm?" to null,
        "What is 1500 minus 20%?" to null, "What is I2C?" to null, "set the clock to 100 MHz" to null, "Open YouTube" to null, "1 gram of gold" to null, "ITC share price" to null, "How do I set a breakpoint at line 42 of main.c in GDB?" to null,
        "Set an alarm for 6:30 AM" to null, "I want to invest 25,000 rupees today" to null, "24/7" to null, "2026-12-26" to null,
    )

    @Test fun everyStepHasItsReason() {
        val s = Tutor.solve("Find the simple interest on ₹5,000 at 8% per annum for 2 years.")!!
        assertTrue(s.text(), s.text().startsWith("**Given:** ")); assertTrue("**Find:** " in s.text()); assertTrue("\n**Answer: simple interest = ₹800**\nChecked: " in s.text())
        assertTrue(s.steps.isNotEmpty() && s.steps.all { it.why.split(' ').size >= 4 && it.sum.isNotEmpty() })
        // short enough to read in half a minute
        assertTrue(s.text().split(Regex("\\s+")).size < 150)
        assertTrue("in the live chat the answer comes first", s.aloud().indexOf("₹800") < s.aloud().indexOf("Step 1"))
    }

    @Test fun whatIsAProblem() {
        listOf("A train 150 m long passes a pole in 12 seconds. Find its speed.", "Ravi is 6 years older than Sita. In 3 years the sum of their ages will be 24. How old is Ravi now?", "How many cubes of side 3 cm can be cut from a cube of side 6 cm?",
            "ஒரு வகுப்பில் உள்ள 45 மாணவர்கள் ஒவ்வொருவரும் ரூ.8 கொடுத்தால் மொத்தம் எவ்வளவு ரூபாய் சேரும்?", "Find the 10th term of the arithmetic progression 4, 7, 10, 13, ...", "Prove that √2 is irrational").forEach { assertTrue(it, Tutor.isProblem(it)) }
        listOf("What is I2C?", "How do I load a kernel at 0x80000000 with 2 GB of RAM?", "How many days since 12 September 1989?", "What is the P/E ratio?", "Who won the 2011 world cup?", "ITC current price", "How much RAM do 2 boards need?", "Set a timer for 10 minutes", "Correct this: He go to school",
            "What is the capital of France?", "Write a function that adds 2 numbers", "How many bytes are in 4 KB?", "Solve this problem step by step.").forEach { assertFalse(it, Tutor.isProblem(it)) }
    }

    @Test fun aQuestionAboutOneStep() {
        assertTrue(Tutor.changes("And if 20 trees die?")); assertTrue(Tutor.changes("What if the rate is 10%?")); assertFalse(Tutor.changes("What is I2C?")); assertFalse(Tutor.changes("If I have 2 GB of RAM"))
        assertEquals(2, Tutor.askedStep("Why step 2?")); assertEquals(2, Tutor.askedStep("explain the second step")); assertEquals(3, Tutor.askedStep("படி 3 ஏன்")); assertNull(Tutor.askedStep("explain step by step"))
        val text = Tutor.solve("Solve 3x + 8 = 29")!!.text()
        assertTrue("${Tutor.stepOf(text, 2)}", "x = " in Tutor.stepOf(text, 2)!!); assertNull(Tutor.stepOf(text, 9))
    }

    // ---------- what a model wrote ----------

    @Test fun wrongSumsAreFound() {
        for ((line, right) in listOf("1. Multiply: 15 × 12 = 170" to "180", "Add them: 3/4 + 1/2 = 4/6" to "5/4", "= 2000 - 160 = 1860" to "1,840", "12% of 500 = 65" to "60", "7² + 24² = 635" to "625")) assertEquals(line, right, MathCheck.slip(line)?.right)
        for (line in listOf("4 parts = 32 boys", "6 m = 600 cm and 4.5 m = 450 cm", "2 km + 500 m = 2500 m", "3 hours = 180 minutes", "Distance 1 = 100 km, Time 1 = 2 hours", "tan(30) = 1/√3", "5² = 25 மற்றும் 12² = 144 என்பதால்: 25 + 144 = 169", "", "=", "= 5", "a = ", "x == 5", "= 2,000 =", "90 ÷ 6 = 15", "x + (x + 8) = 50", "58% - 42% = 16%", "100 ÷ 3 = 33.33", "22/7 × 7 × 7 = 154", "2(L + B) = 54", "Given: a = 9", "speed = 150 m / 12 s = 12.5 m/s", "2x = 42, so x = 21", "(7 - 1)² + (10 - 2)² = 36 + 64 = 100")) assertNull(line, MathCheck.slip(line))
    }

    @Test fun aWrongLineIsPutRightAndTheModelGoesOnFromThere() {
        val shown = mutableListOf<String>(); val l = MathLines(false) { shown += it }
        assertTrue(l.add("Given: 15 rows of 12 plants.\nFind: all plants.\n"))
        assertFalse("it stops there", l.add("1. Multiply the rows by the plants: 15 × 12 = 170\n2. Never shown: 170 + 1 = 171\n"))
        assertEquals("180", l.slip!!.right); assertEquals(1, l.fixed)
        assertTrue(shown.toString(), "15 × 12 = 180" in shown && shown.none { "170" in it })
        val go = MathPrompt.goOn(MathPrompt.chat("15 rows of 12 plants. How many plants?", false, null), l, l.slip!!)
        assertTrue(go.last().second, "180" in go.last().second); assertFalse("170" in go[go.size - 2].second)
        l.goOn(); assertTrue(l.add("2. That is all of them.\nAnswer: 180 plants\nI hope this helps!\n")); l.end()
        assertTrue(l.text, l.text.endsWith("**Answer: 180 plants**"))
    }

    @Test fun theSecondWay() {
        fun agree(answer: String, signs: String) = MathCheck.setup(signs)?.let { MathCheck.agree(answer, it) }
        assertEquals(true, agree("₹50", "answer: 200 - 90 / 6 * 10")); assertEquals(false, agree("₹60", "answer: 200 - 90 / 6 * 10"))
        assertEquals(true, agree("21 and 29", "x = the smaller number\nx + (x + 8) = 50\nanswer: x, x + 8")); assertEquals(true, agree("ரூ.360", "answer: 45 * 8"))
        assertEquals(true, agree("20 notes of ₹10 and 15 notes of ₹20", "x = number of ₹10 notes\ny = number of ₹20 notes\nx + y = 35\n10x + 20y = 500\nanswer: x, y"))
        assertEquals(true, agree("x = 10", "answer: (2*x + 1) / 3 = (x - 2) / 2 + 3")); assertEquals(true, agree("x² + 2x - 15", "(x + 5)(x - 3)")); assertEquals(false, agree("x² + 2x + 15", "(x + 5)(x - 3)"))
        assertEquals(true, agree("9x² + 24xy + 16y²", "(3x + 4y)^2")); assertNull("can't be compared", agree("45", "answer: 2025 / x")); assertNull(agree("5", "I can't do that."))
    }

    @Test fun itSaysWhatWasChecked() {
        val l = MathLines(false) {}
        fun note(answer: String?, signs: String) = MathPrompt.note(false, answer, MathCheck.setup(signs), l)
        assertTrue(note("50", "answer: 25 * 2").startsWith("Checked: the app worked")); assertTrue(note("50", "answer: 50").startsWith("Checked: a second try"))
        assertTrue(note("64", "answer: 8").startsWith("Careful: a second way gave another answer, 8.")); assertTrue(note("50", "?").startsWith("Not checked")); assertTrue(note(null, "answer: 50").startsWith("Not checked"))
    }

    // ---------- seen and heard ----------

    @Test fun printersSignsBecomePlain() {
        assertEquals("3/4 × 8 = 6", MathText.plain("\\(\\frac{3}{4} \\times 8 = 6\\)")); assertEquals("x² + √49", MathText.plain("\$x^2 + \\sqrt{49}\$"))
        assertEquals("a price of \$5 stays", MathText.plain("a price of \$5 stays"))
    }

    @Test fun fractionsAreFound() {
        fun f(s: String) = MathParts.parts(s).filterIsInstance<MathParts.Fraction>().map { it.top to it.bottom }
        assertEquals(listOf("x" to "3", "x + 2" to "4"), f("x/3 + (x + 2)/4 = 5")); assertEquals(listOf("1,500" to "12"), f("₹1,500/12 = 125")); assertEquals(listOf("3" to "4"), f("3/4, and so on"))
        listOf("60 km/h", "10 m/s", "on 26/12/2026", "and/or").forEach { assertTrue(it, f(it).isEmpty()) }
        assertEquals(listOf("5,000 × 8 × 2" to "100"), f("I = (5,000 × 8 × 2)/100 = 800"))
        assertEquals("nothing is lost", "2(x + 3)/4 = 7", MathParts.parts("2(x + 3)/4 = 7").joinToString("") { it.text })
        val kinds = MathParts.lines(Tutor.solve("Solve 3x + 8 = 29")!!.text()).map { it.kind.name }.distinct()
        assertEquals(listOf("Fact", "Gap", "Step", "Sum", "Answer", "Note"), kinds)
    }

    @Test fun signsAreSaidAsWords() {
        val said = SpokenMaths.words("3/4 × 8² - √49 = 5"); listOf("×", "²", "√", "=").forEach { assertFalse(said, it in said) }
        assertEquals("M minus 10 equals 5 times, D minus 10.", SpokenMaths.words("M - 10 = 5 × (D - 10).")); assertEquals("D equals 5 D minus 50", SpokenMaths.words("D = 5D - 50"))
        assertTrue(said, "times" in said && "squared" in said && "square root" in said)
        val tamil = SpokenMaths.words("விடை: 3/4 × 8 = 6"); listOf("×", "=", "/").forEach { assertFalse(tamil, it in tamil) }
        assertNotNull(tamil)
    }
}
