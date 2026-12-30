package com.bspblueprint.aihelper

import com.bspblueprint.aihelper.phone.PhoneNow
import com.bspblueprint.aihelper.phone.TamilTalk
import com.bspblueprint.aihelper.voice.Recording
import com.bspblueprint.aihelper.voice.Speaks
import com.bspblueprint.aihelper.voice.TamilFiles
import com.bspblueprint.aihelper.voice.TwoTongues
import com.bspblueprint.aihelper.voice.WhichTongue
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.util.TimeZone

class TamilTest {
    private fun seconds(s: Double) = FloatArray((s * 16000).toInt())

    private val english = "how do i load a kernel module"
    /** What the Tamil model writes when it hears that. */
    private val englishInTamilLetters = "ஹவ் டூ ஐ லோட் அ கர்னல் மாட்யூல்"

    /** Both models, with what they would hear, and how often each was asked. */
    private inner class Both(var speaks: Speaks, val byTamil: (Double) -> String, loaded: Boolean = true) {
        val log = mutableListOf<String>()
        val ears = TwoTongues({ speaks }, TongueRuleTest.rule, { log += "en"; english }) { wait -> if (loaded || wait) { s -> log += "ta"; byTamil(s.size / 16000.0) } else null }
    }

    @Test fun anEnglishQuestionStaysWithTheEnglishModel() = runBlocking {
        val b = Both(Speaks.Auto, { englishInTamilLetters })
        assertEquals("nothing before the language is known", "", b.ears.hear(seconds(0.9), false)); assertEquals(0, b.log.size)
        assertEquals(english, b.ears.hear(seconds(1.3), false))
        assertEquals("the English model is asked once for the same sound", listOf("ta", "en"), b.log)
        for (t in listOf(1.6, 1.9, 2.2)) assertEquals(english, b.ears.hear(seconds(t), false))
        assertEquals(english, b.ears.hear(seconds(2.6), true))
        assertEquals("the Tamil model looked at the beginning, once more, and at the end", 3, b.log.count { it == "ta" })
        // a long one: three times in the first 3 seconds, and all of it when it ends
        val looked = mutableListOf<Double>()
        val long = Both(Speaks.Auto, { looked += it; englishInTamilLetters })
        for (n in 1..40) long.ears.hear(seconds(n * 0.3), false)
        assertEquals(english, long.ears.hear(seconds(12.2), true))
        assertEquals(listOf(1.2, 2.1, 3.0, 12.2), looked)
    }

    @Test fun aTamilQuestionIsWrittenByTheTamilModel() = runBlocking {
        val b = Both(Speaks.Auto, { "கர்னல் மாட்யூல் என்றால் என்ன" })
        assertEquals("கர்னல் மாட்யூல் என்றால் என்ன", b.ears.hear(seconds(1.3), false))
        assertEquals("கர்னல் மாட்யூல் என்றால் என்ன", b.ears.hear(seconds(1.8), true))
        // the next sentence is looked at afresh
        val next = Both(Speaks.Auto, { if (it > 2) "நன்றி" else englishInTamilLetters })
        assertEquals("நன்றி", next.ears.hear(seconds(3.0), true)); assertEquals(english, next.ears.hear(seconds(0.6), true))
    }

    /** The first second can sound like English, or like Tamil when it isn't: more of the sentence decides. */
    @Test fun aSentenceIsFoundOutAsMoreOfItComes() = runBlocking {
        val b = Both(Speaks.Auto, { if (it < 1.5) englishInTamilLetters else "கர்னல் பேனிக் வந்தா என்ன பண்ணனும்" })
        assertEquals(english, b.ears.hear(seconds(1.3), false))
        assertEquals("கர்னல் பேனிக் வந்தா என்ன பண்ணனும்", b.ears.hear(seconds(3.0), true))
        val back = Both(Speaks.Auto, { if (it < 1.5) "என்ன" else englishInTamilLetters })
        assertEquals("என்ன", back.ears.hear(seconds(1.3), false))
        assertEquals(english, back.ears.hear(seconds(2.5), true))
        // a short answer, too short for the first look
        assertEquals("ஆமா", Both(Speaks.Auto, { "ஆமா" }).ears.hear(seconds(0.5), true))
    }

    @Test fun theButtonDecides() = runBlocking {
        val b = Both(Speaks.English, { "ஆமா" })
        assertEquals(english, b.ears.hear(seconds(3.0), true)); assertEquals(listOf("en"), b.log)
        b.speaks = Speaks.Tamil
        assertEquals("ஆமா", b.ears.hear(seconds(0.5), false))
        // still being loaded: English shows meanwhile, and the end of the question waits for it
        val slow = Both(Speaks.Auto, { "ஆமா" }, loaded = false)
        assertEquals(english, slow.ears.hear(seconds(2.0), false)); assertEquals("ஆமா", slow.ears.hear(seconds(2.0), true))
        assertEquals(listOf(Speaks.Tamil, Speaks.English, Speaks.Auto), generateSequence(Speaks.Auto.next) { it.next }.take(3).toList())
        assertEquals(Speaks.Auto, Speaks.of(null)); assertEquals(Speaks.Tamil, Speaks.of("ta"))
    }

    @Test fun tellsTamilFromEnglish() {
        listOf("kernel module என்றால் என்ன", "U-Boot ல environment variables எல்லாம் எப்படி பார்ப்பது", "வணக்கம்", "Linux ல I2C bus எல்லாம் பார்க்க என்ன command").forEach { assertTrue(it, WhichTongue.isTamil(it)) }
        listOf("how do i load a kernel module", "", "123", "how many people saw the nazi propaganda film ஆ").forEach { assertFalse(it, WhichTongue.isTamil(it)) }
    }

    // 25 December 2026, 18:00 UTC: 11:30 PM in India
    private val now = PhoneNow(1_798_221_600_000, TimeZone.getTimeZone("Asia/Kolkata"), false)

    @Test fun theClockInTamil() {
        assertEquals("இப்போது இரவு 11:30 மணி.", TamilTalk.clock("இப்போ மணி என்ன", now))
        assertEquals("இப்போது 23:30 மணி.", TamilTalk.clock("time என்ன", now.copy(clock24 = true)))
        assertEquals("இன்று வெள்ளிக்கிழமை, டிசம்பர் 25, 2026.", TamilTalk.clock("இன்னைக்கு என்ன கிழமை", now))
        assertEquals("இன்று வெள்ளிக்கிழமை, டிசம்பர் 25, 2026.", TamilTalk.clock("இன்றைய தேதி என்ன".replace("இன்றைய", "இன்று"), now))
        listOf("meeting எத்தனை மணிக்கு வைக்கலாம்", "ஒரு வாரத்தில் எத்தனை நாட்கள்", "நேரத்தை எப்படி சேமிப்பது", "வணக்கம்", "").forEach { assertNull(it, TamilTalk.clock(it, now)) }
    }

    @Test fun numbersOfTheDayAreNotMadeUp() {
        listOf("இன்னைக்கு தங்கம் விலை என்ன", "gold rate என்ன", "சென்னை வானிலை எப்படி இருக்கு", "இன்னைக்கு மழை வருமா", "இன்றைய செய்திகள் சொல்லுங்கள்").forEach { assertTrue(it, TamilTalk.wantsLive(it)) }
        listOf("மழை ஏன் பெய்கிறது", "தங்கம் ஏன் மஞ்சளாக இருக்கிறது", "வெள்ளிக்கிழமை என்ன செய்யலாம்", "kernel module என்றால் என்ன").forEach { assertFalse(it, TamilTalk.wantsLive(it)) }
    }

    @Test fun opensAppsInTamil() {
        mapOf("YouTube open பண்ணு" to "YouTube", "யூடியூப் திற" to "YouTube", "WhatsApp ஐ திறக்கவும்" to "WhatsApp", "calculator ஓபன் பண்ணுங்க" to "calculator").forEach { (q, app) -> assertEquals(q, app, TamilTalk.app(q)) }
        listOf("கதவை திற", "file எப்படி open பண்றது", "YouTube என்றால் என்ன").forEach { assertNull(it, TamilTalk.app(it)) }
    }

    @Test fun aRecordingComesOutWhole() {
        // a 440 Hz tone at 24 kHz, as the phone's voice writes it
        val n = 24000; val f = File.createTempFile("tone", ".wav")
        val b = java.nio.ByteBuffer.allocate(44 + n * 2).order(java.nio.ByteOrder.LITTLE_ENDIAN)
        b.put("RIFF".toByteArray()).putInt(36 + n * 2).put("WAVEfmt ".toByteArray()).putInt(16).putShort(1).putShort(1).putInt(24000).putInt(48000).putShort(2).putShort(16).put("data".toByteArray()).putInt(n * 2)
        repeat(n) { b.putShort((Math.sin(2 * Math.PI * 440 * it / 24000) * 16000).toInt().toShort()) }
        f.writeBytes(b.array())
        val s = Recording.read(f); f.delete()
        assertEquals(16000, s.size)
        assertTrue(s.toList().zipWithNext().count { (x, y) -> x < 0 != y < 0 } in 878..881)
        assertTrue(s.max() in 0.45f..0.5f)
    }

    @Test fun theTamilModelIsOneKnownVersion() {
        assertTrue("much lighter than the 500 MB it was", TamilFiles.bytes in 100_000_000..150_000_000); assertTrue(TamilFiles.files.values.all { it > 0 })
        assertTrue("one fixed version: ${TamilFiles.url("tokens.txt")}", Regex("/resolve/[0-9a-f]{40}/([\\w.-]+/)*tokens.txt$").containsMatchIn(TamilFiles.url("tokens.txt")))
    }

    /** What asks for Tamil gets told so; everything else, other languages above all, stays as it was. */
    @Test fun translationsToTamilAreKnown() {
        listOf(
            "Translate to Tamil: The meeting is at 10 AM tomorrow.", "Translate this to Tamil: Our business meeting was cancelled", "please translate into tamil - correct the mistake", "Can you translate \"I am waiting outside\" into Tamil?",
            "I will be late today. Translate to Tamil", "Time: 10:30\nPlace: Chennai\nTranslate this to Tamil", "Translate that to simple Tamil", "How do I say good morning in Tamil?", "Say \"where is the bus stop\" in Tamil", "What is the Tamil word for rain?",
            "Translate from English to Tamil: I live in English Bay", "Translate to Tamil: How do you say this in Hindi?",
        ).forEach { assertEquals(it, "\n\n(Reply with the Tamil translation only, in Tamil letters.)", Prompt.hint(it)); assertTrue(it, Prompt.wantsTamil(it)); assertEquals(it, Prompt.hint(it), Prompt.spoken(it)); assertTrue(it, "தமிழ் மொழிபெயர்ப்பை மட்டும்" in Prompt.hint(it, lite = true)); assertEquals(it, Prompt.hint(it, lite = true), Prompt.spoken(it, lite = true)) }
        listOf("Check my grammar and also translate to Tamil: I am happy", "Translate to Tamil and explain each word: I am happy").forEach { assertTrue(it, Prompt.wantsTamil(it)); assertEquals(it, "\n\n(Write the translation in Tamil letters.)", Prompt.hint(it)) }
        val before = mapOf(
            "Translate to Hindi: The meeting is at 10 AM tomorrow." to "", "Translate to French: he said it in Tamil" to "", "Translate to Hindi and Tamil: hello" to "", "Translate to Tamil and Hindi: hello" to "", "Translate this Tamil sentence to English: நன்றி" to "",
            "Translate to Tamil in English letters: how are you" to "", "What does the actor say in Tamil movies?" to "", "Is Tamil an old language?" to "", "What is spoken in Tamil Nadu?" to "",
            "Correct this: he say it in tamil" to "\n\n(Give the corrected sentence first, then the main mistake in one line.)", "Make this professional: I said it in Tamil" to "\n\n(Reply with the professional version only.)",
            "What is the command to list modules?" to "\n\n(Give the command or code in a code block first, then one or two lines of explanation.)", "What is I2C?" to "",
        )
        before.forEach { (q, h) -> assertFalse(q, Prompt.wantsTamil(q)); assertEquals(q, h, Prompt.hint(q)); assertEquals(q, h, Prompt.hint(q, lite = true)); assertEquals(q, Prompt.SPOKEN, Prompt.spoken(q)) }
    }
}
