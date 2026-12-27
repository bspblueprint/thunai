package com.bspblueprint.aihelper

import com.bspblueprint.aihelper.maths.Readings
import com.bspblueprint.aihelper.maths.Tutor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Words that allow two readings of a sum, and sums of several expressions. */
class ReadingsTest {
    private fun answer(q: String) = Tutor.solve(q)?.text()?.let { t -> Regex("\\*\\*(?:Answer|விடை): (.+)\\*\\*").find(t)?.groupValues?.get(1) }

    @Test fun asksWhichReadingIsMeant() {
        val q = "Solve x by 3, plus x plus 2 by 4, equals 5."; val two = Readings.of(q)!!
        assertEquals("That can be read in two ways.\n1. x/3 + x + 2/4 = 5\n2. x/3 + (x + 2)/4 = 5\nWhich one do you mean, 1 or 2?", two.text)
        assertFalse(two.aloud, Regex("[/()=+\\n]\\S").containsMatchIn(two.aloud))
        // the answer picks one, and the app solves it
        for (a in listOf("2", "the second one", "Second.", "number 2", "with brackets", "option two")) assertEquals(a, "Solve x/3 + (x + 2)/4 = 5", Readings.chosen(a, two.text))
        for (a in listOf("1", "first", "The first one please", "without brackets")) assertEquals(a, "Solve x/3 + x + 2/4 = 5", Readings.chosen(a, two.text))
        assertEquals("x = 54/7 (7 5/7)", answer(Readings.chosen("2", two.text)!!)); assertEquals("x = 27/8 (3 3/8)", answer(Readings.chosen("1", two.text)!!))
        for (a in listOf("Thank you", "What is the weather?", "3")) assertNull(a, Readings.chosen(a, two.text)); assertNull(Readings.chosen("2", "Which one, Maps or Google Maps?"))
        for (x in listOf("x plus 2 by 4 equals 5", "Solve x + 2 by 4 = 5", "Find x if x plus 3 by 2 equals 7", "6 by x plus 1 equals 2", "தீர்க்க: x plus 2 by 4 equals 5")) assertNotNull(x, Readings.of(x))
    }

    @Test fun asksOnlyWhenItMatters() {
        for (q in listOf("Solve x by 3 equals 5", "Solve (x + 2)/4 = 5", "x/3 + (x + 2)/4 = 5", "x plus 2, the whole by 4, equals 5", "10 plus 20 divided by 5", "What is 15 by 3?", "3 by 4 plus 1 by 4", "Explain step by step: 3x + 5 = 20", "the room is 3 by 4 metres", "Remind me by 5 to call the bank", "Solve 2x + 3 = 11", "I walked by the sea for 2 hours")) assertNull(q, Readings.of(q))
        assertEquals("x = 18", answer("x plus 2, the whole by 4, equals 5"))
    }

    @Test fun addsSeveralExpressions() {
        val right = "5xy + 3xz + 9yz + 5x - 4y"
        for (q in listOf(
            "Add the following expressions:\n7xy + 5yz - 3zx, 4yz + 9zx - 4y, and -3xz + 5x - 2xy", "Add 7xy + 5yz - 3zx, 4yz + 9zx - 4y and -3xz + 5x - 2xy", "Add: 7xy+5yz–3zx; 4yz+9zx–4y; –3xz+5x–2xy", "Add:\n7xy + 5yz - 3zx\n4yz + 9zx - 4y\n-3xz + 5x - 2xy",
            "Find the sum of 7xy + 5yz - 3zx, 4yz + 9zx - 4y, -3xz + 5x - 2xy.", "Simplify (7xy + 5yz - 3zx) + (4yz + 9zx - 4y) + (-3xz + 5x - 2xy)", "7xy + 5yz - 3zx, 4yz + 9zx - 4y, -3xz + 5x - 2xy ஆகியவற்றைக் கூட்டுக", "add 7 x y plus 5 y z minus 3 z x, 4 y z plus 9 z x minus 4 y and minus 3 x z plus 5 x minus 2 x y",
        )) assertEquals(q, right, answer(q))
        // the last "a" is a letter of the problem here, and no article
        assertEquals("8a + 4b", answer("Find the sum of 3a - 2b, 4a + b, 5b - a and 2a")); assertEquals("4m² - 4m + 2", answer("Add 5m² - 7m, 3m - 2 and 4 - m²")); assertEquals("7x + 5y", answer("பின்வரும் கோவைகளைக் கூட்டுக: 3x + 2y, 5x - y, 4y - x"))
        assertEquals("30x²y²", answer("Multiply 2x, 3xy and 5y")); assertEquals("12xy", answer("Multiply 3x and 4y")); assertEquals("-24a²b²", answer("What is the product of 2a, -3b and 4ab?")); assertEquals("x³ + 6x² + 11x + 6", answer("Multiply (x + 1), (x + 2) and (x + 3)"))
        assertEquals("13/12 (1 1/12)", answer("Add 1/2, 1/3 and 1/4")); assertEquals("x = 7, y = 3", answer("x + y = 10\nx - y = 4")); assertEquals("3a + 4b", answer("Subtract 2a - b from 5a + 3b"))
        // what the code can't solve goes to the steps of the model, and not to an ordinary answer
        for (q in listOf("Subtract the sum of 3x + y and 2x - y from 10x", "Add the following expressions: sin a + 2, 3 sin a and 5")) { assertNull(q, answer(q)); assertTrue(q, Tutor.isProblem(q)) }
        for (q in listOf("Add milk and eggs to my list", "Multiply your happiness", "Add a comment to the function a + b in C code")) assertFalse(q, Tutor.isProblem(q))
    }
}
