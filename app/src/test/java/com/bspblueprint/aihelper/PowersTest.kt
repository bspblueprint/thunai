package com.bspblueprint.aihelper

import com.bspblueprint.aihelper.voice.SpeechFeed
import com.bspblueprint.aihelper.voice.SpokenMaths
import com.bspblueprint.aihelper.voice.SpokenText
import org.junit.Assert.assertEquals
import org.junit.Test

/** The small raised numbers, which the voices skip: "(a+b)²" was read as "a plus b". */
class PowersTest {
    private fun said(s: String) = SpokenText.sentences(s).joinToString(" ")
    private fun streamed(s: String): String { val f = SpeechFeed(); return (Regex("\\S+\\s*").findAll(s).flatMap { f.feed(it.value) }.toList() + f.finish()).joinToString(" ") }

    @Test fun squareAndCubeAreSaid() {
        mapOf(
            "(a+b)² = a² + 2ab + b²" to "a plus b, the whole square equals a square plus 2 a b plus b square",
            "(a + b)² = a² + 2ab + b²" to "a plus b, the whole square equals a square plus 2 a b plus b square",
            "(a-b)²=a²-2ab+b²" to "a minus b, the whole square equals a square minus 2 a b plus b square",
            "a² - b² = (a + b)(a - b)" to "a square minus b square equals, a plus b, a minus b",
            "**(a+b)³** = a³ + 3a²b + 3ab² + b³" to "a plus b, the whole cube equals a cube plus 3a square b plus 3 a b square plus b cube",
            "x^2 + y^3" to "x square plus y cube",
            "Find 2(a+b)² first." to "Find 2 times a plus b, the whole square first.",
            "The area is (2x)²." to "The area is 2x, the whole square.",
            "It grows with (n)²." to "It grows with n square.",
            "The floor is 25 m² and the box 8 cm³." to "The floor is 25 square metres and the box 8 cubic centimetres.",
            "4m² - 4m + 2" to "4m square minus 4m plus 2",
            "g is 9.8 m/s² here." to "g is 9.8 metres per second squared here.",
            "About 10⁶ bytes, or 10⁻⁶ seconds, and 2^10." to "About 10 to the power 6 bytes, or 10 to the power minus 6 seconds, and 2 to the power 10.",
            "The I²C bus is slow." to "The I2C bus is slow.",
            "See the note¹ below." to "See the note below.",
            "Area = πr²" to "Area equals π r square",
            "((a+b)/2)²" to "a plus b by 2, the whole square",
        ).forEach { (w, s) -> assertEquals(w, s, said(w)); assertEquals(w, s, streamed(w)) }
    }

    @Test fun inTamilToo() {
        assertEquals("x வர்க்கம் சமம் 9 என்றால் x என்பது 3.", said("x² = 9 என்றால் x என்பது 3."))
        assertEquals("விடை: a கூட்டல் b, இதன் வர்க்கம்", said("விடை: (a+b)²"))
        assertEquals("பக்கம் கனம்", said("பக்கம்³"))
        assertEquals("விடை: a கூட்டல் b, இதன் வர்க்கம்", SpokenMaths.words("விடை: (a+b)²"))
    }

    /** A line without a raised number is left as it was. */
    @Test fun otherLinesAreLeftAlone() {
        listOf("A well-known value - the lowest.", "Use C++ and a-b here.", "I2C at 0x48", "git log HEAD^2 shows it").forEach { assertEquals(it, it.replace(" - ", " "), said(it)) }
    }

    @Test fun inAnExplanationOfMaths() {
        assertEquals("a plus b, the whole square equals a square plus 2 a b plus b square", SpokenMaths.words("(a + b)² = a² + 2ab + b²"))
        assertEquals("x square minus 5 x plus 6 equals 0", SpokenMaths.words("x² - 5x + 6 = 0"))
        assertEquals("pi times r square", SpokenMaths.words("π × r²"))
        assertEquals("4 m square minus 4 metres plus 2", SpokenMaths.words("4m² - 4m + 2"))
    }
}
