package com.bspblueprint.aihelper

import com.bspblueprint.aihelper.commands.Terms
import com.bspblueprint.aihelper.daily.Honest
import com.bspblueprint.aihelper.maths.Order
import com.bspblueprint.aihelper.maths.Tutor
import com.bspblueprint.aihelper.phone.WorldTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.TimeZone

/** The small rules that answer where the model guessed. All the everyday questions are in EveryQuestionOnPhoneTest. */
class EverydayRulesTest {
    private fun has(answer: String?, vararg words: String) = words.forEach { assertTrue("$answer lacks $it", answer != null && it in answer) }

    @Test fun numbersInOrder() {
        has(Order.answer("Arrange 2/3, 3/5, 7/10 in ascending order"), "3/5, 2/3, 7/10")
        has(Order.answer("Which is greater, 5/8 or 7/12?"), "5/8 is larger")
        has(Order.answer("Is 91 a prime number?"), "7")
        assertEquals("13³ = 2197", Order.answer("what is the cube of 13"))
        assertEquals("2.5² = 6.25", Order.answer("square of 2.5"))
        for (q in listOf("Order 2 pizzas and 3 cokes", "what is the square of a number", "Which is better, 5G or 4G?", "cube of ice")) assertNull(q, Order.answer(q))
    }

    @Test fun lettersTogetherAreATerm() {
        has(Tutor.solve("add following algebraic expressions ab + bc + ca, 2ab - 3bc, 4ca - ab")?.text(), "2ab + 5ac - 2bc")
        has(Tutor.solve("add ab + bc, 2ab - 3bc")?.text(), "3ab - 2bc")
        has(Tutor.solve("least common multiple of 9, 12 and 18")?.text(), "36")
        has(Tutor.solve("highest common factor of 24 and 36")?.text(), "12")
    }

    @Test fun shortFormsAndTimes() {
        has(Terms.answer("What is DMA?"), "irect")
        has(WorldTime.answer("what time is it in london", 1_800_000_000_000, TimeZone.getTimeZone("Asia/Kolkata")), "London")
        assertNull(WorldTime.answer("what time is it", 1_800_000_000_000, TimeZone.getTimeZone("Asia/Kolkata")))
    }

    @Test fun itSaysWhatItCannotDo() {
        for (q in listOf("send an email to my boss", "please send a whatsapp message to Ravi", "send Ravi a message")) has(Honest.answer(q), "can't send", "nothing has been sent")
        for (q in listOf("send me a message", "how to send an email", "send an email to my boss that I am on leave", "Rewrite politely: send me the file now")) assertNull(q, Honest.answer(q))
        has(Honest.answer("reschedule my dentist appointment to Friday"), "can't move", "nothing has changed")
    }
}
