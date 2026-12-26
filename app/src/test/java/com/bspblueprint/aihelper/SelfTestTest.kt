package com.bspblueprint.aihelper

import com.bspblueprint.aihelper.SelfTest.Answer
import com.bspblueprint.aihelper.notes.NoteKeeper
import com.bspblueprint.aihelper.notes.Remembered
import com.bspblueprint.aihelper.phone.PhoneNow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The quick checks of the self-test: they must find the wrong answers that were seen on a phone. */
class SelfTestTest {
    private fun q(ask: String) = SelfTest.QUESTIONS.first { it.ask == ask }
    private fun right(ask: String, text: String, voice: List<String> = listOf(text)) = SelfTest.right(q(ask), Answer(text, voice = voice))

    @Test fun wrongCommandsAreSeen() {
        assertTrue(right("What is bootcmd in U-Boot?", "`bootcmd` is an environment variable in U-Boot that holds the commands U-Boot runs by itself."))
        assertFalse(right("What is bootcmd in U-Boot?", "`bootcmd` in U-Boot is a command string that tells the system what commands to execute when it starts up."))
        assertFalse(right("What is bootcmd in U-Boot?", "bootcmd is a U-Boot command. It uses the variable bootargs."))
        assertTrue(right("Which U-Boot command shows all environment variables?", "```\nprintenv\n```\nsetenv changes one."))
        assertFalse(right("Which U-Boot command shows all environment variables?", "Use setenv, or printenv."))
        assertFalse(right("Which Linux command lists the I2C buses?", "ls /sys/bus/i2c/devices"))
        assertFalse(right("Which Linux command lists the I2C buses?", "i2cdetect -y 1"))
        assertTrue(right("What is the difference between insmod and modprobe?", "`insmod` loads exactly one module file. `modprobe` loads a module by name and its dependencies."))
        assertFalse(right("What is the difference between insmod and modprobe?", "`insmod` loads a module into a running kernel. `modprobe` loads it when the system boots."))
        assertTrue(right("How do I open a core dump in GDB?", "gdb ./app core")); assertFalse(right("How do I open a core dump in GDB?", "gdb core"))
        assertFalse(right("How do I debug a program on my board with gdbserver?", "target remote 192.168.1.50:2345"))
        assertFalse(right("How do I boot an arm64 kernel in U-Boot?", "bootz arm64"))
    }

    /** The questions about notes, answered as the app answers them. */
    @Test fun notesAreChecked() {
        val keeper = NoteKeeper(Remembered(null)); val now = PhoneNow(1_798_262_780_000, java.util.TimeZone.getTimeZone("Asia/Kolkata"), false); var last: String? = null
        val asked = SelfTest.QUESTIONS.filter { it.group.startsWith("Remembering") || it.group.startsWith("Forgetting") }; assertEquals(7, asked.size)
        for (q in asked) {
            val a = (keeper.act(q.ask, now, last.takeUnless { q.newChat }) ?: keeper.find(q.ask, now) ?: keeper.nothing(q.ask, emptyList()))!!.text; last = a
            assertTrue("${q.ask}: $a", SelfTest.right(q, Answer(a, "no model", voice = listOf(a)))); assertFalse("made up by the model", SelfTest.right(q, Answer(a, "Gemma 4", voice = listOf(a))))
        }
    }

    /** All of these were written by a phone. */
    @Test fun translationsAndTheVoiceAreChecked() {
        val meeting = "Translate to Tamil: The meeting is at 10 AM tomorrow."; val thanks = "Translate to Tamil: Thank you for your help."; val tftp = "How do I load a kernel over TFTP in U-Boot?"
        assertFalse(right(meeting, "The meeting is at 10 AM tomorrow.")); assertTrue(right(meeting, "நாளை காலை 10 மணிக்கு கூட்டம்."))
        assertTrue(right(thanks, "உதவியதற்கு நன்றி.")); assertTrue(right(thanks, "உங்கள் உதவிக்கு நன்றி")); assertFalse("about the help, thanks", right(thanks, "உதவியைப் பற்றி நன்றி"))
        assertFalse(right(tftp, "tftpboot \${loadaddr} Image", listOf("specified by \${loadaddr."))); assertTrue(right(tftp, "tftpboot \${loadaddr} Image", listOf("specified by load address.")))
    }

    @Test fun tamilAnswersAreChecked() {
        assertTrue(right("17 ஐயும் 26 ஐயும் கூட்டினால் என்ன", "மொத்தம் 43 வரும்.")); assertFalse(right("17 ஐயும் 26 ஐயும் கூட்டினால் என்ன", "முப்பத்தொன்பது வரும்."))
        assertFalse("an English answer", right("இந்தியாவின் தலைநகரம் எது", "The capital is New Delhi."))
        assertFalse("a made up price", right("இன்னைக்கு தங்கம் விலை என்ன", "தங்கம் விலை 7000 ரூபாய்."))
    }

    @Test fun theProcessorIsNotMadeUp() {
        fun ok(ask: String, text: String, model: String = "no model") = SelfTest.right(q(ask), Answer(text, model))
        val which = "What is the processor used in this mobile?"
        assertTrue(ok(which, "This phone's processor is a Qualcomm Snapdragon 710 (SDM710). It has 8 cores.")); assertFalse("what a model said on that phone", ok(which, "This phone's processor is a MediaTek Helio G80.", "Gemma 4"))
        assertTrue(ok("How many cores does the Raspberry Pi 5 have?", "It has four Cortex-A76 cores.", "Gemma 4")); assertFalse(ok("How many cores does the Raspberry Pi 5 have?", "This phone's processor has 8 cores: 4 performance cores."))
    }

    @Test fun aTamilAnswerHasNoOtherScripts() {
        assertEquals("உடலை  வைப்பது நல்லது. Topics-ஐ  study பண்ணுங்க: 5 ₹ `dmesg`", Prompt.onlyTamil("உடலை हाइड्रेटेड வைப்பது நல்லது. Topics-ஐ 미리 study பண்ணுங்க: 5 ₹ `dmesg`"))
        assertTrue("embedded Linux" in Prompt.spokenTamil("driver probe ஆகலனா என்ன பண்ணனும்")); assertFalse("embedded Linux" in Prompt.spokenTamil("இன்னிக்கு என்ன சமைக்கலாம்"))
    }

    @Test fun pricesAreChecked() {
        fun ok(ask: String, text: String, web: String = "Yahoo Finance") = SelfTest.right(q(ask), Answer(text, web = web))
        assertTrue(ok("1 gram 22 carat gold in Chennai", "22 carat gold in Chennai is ₹11,665 for 1 gram. This is the rate of the city's jewellers' association."))
        assertFalse("what was seen on a phone", ok("1 gram 22 carat gold in Chennai", "Gold is about ₹10,895 for 1 gram (24 carat), up 0.20% from the last close."))
        assertTrue(ok("What is ITC current price?", "ITC is at ₹296.50, down 2.44% from the last close. Taken at 3:30 PM, 24 December.")); assertFalse("made up by the model", ok("What is ITC current price?", "ITC is at ₹430.", web = ""))
        assertTrue(ok("What is the P/E ratio?", "ITC's P/E ratio is 19.7: the price is 19.7 times the profit of a year.")); assertFalse(ok("What is the P/E ratio?", "I couldn't get ITC's P/E ratio just now, so I won't guess."))
    }

    @Test fun plansAreChecked() {
        fun ok(ask: String, text: String, web: String = "Screener.in") = SelfTest.right(q(ask), Answer(text, web = web))
        val q = "I want to invest 25,000 rupees today"
        val plan = "For ₹25,000 today I would buy 9 shares of Infosys. That costs ₹9,752, and ₹15,248 stays.\n\n- **Infosys:** buy now. P/E is 14.3."
        assertTrue(ok(q, plan)); assertFalse("made up by the model", ok(q, plan, web = "")); assertFalse("too much", ok(q, plan.replace("9,752", "29,752"))); assertFalse("no plan", ok(q, "You could put 60% in index funds and 40% in debt funds.")); assertTrue(ok(q, "I wouldn't buy anything today. I looked at the numbers of 25 companies."))
        assertTrue(ok("I want to invest 10,000 in shares for 6 months", com.bspblueprint.aihelper.web.PlanAnswers.soon(false), web = "")); assertFalse(ok("I want to invest 10,000 in shares for 6 months", "Buy 5 shares of Infosys.", web = ""))
    }

    @Test fun englishIsChecked() {
        val two = "Correct my English: I am having two brothers."; val last = "What was wrong in what I just said?"
        assertTrue(right(two, "Say: I have two brothers.\n\n- \u201cam having\u201d should be \u201chave\u201d.")); assertFalse("the mistake is still there", right(two, "Say: I am having two brothers."))
        assertTrue(right(last, "Say: Yesterday I went to the market and I bought some vegetables.")); assertFalse("only one of two", right(last, "Say: Yesterday I went to the market and I buy some vegetables."))
        val shoes = "Yesterday I buy new shoes for my daughter."
        assertTrue(right(shoes, "Say: **Yesterday I bought new shoes for my daughter.**\n\nThat's nice! What colour are they?")); assertFalse("no question", right(shoes, "Say: **Yesterday I bought new shoes for my daughter.**\n\nThat's nice!")); assertFalse("not corrected", right(shoes, "That's nice! What colour are they?"))
    }

    @Test fun aReviewIsChecked() {
        fun ok(text: String, web: String = "Screener.in") = SelfTest.right(q("My stocks: ITC 10 at 400, Infosys 5 at 1,000"), Answer(text, web = web))
        val t = "Your 2 holdings are worth ₹8,382 now, ₹618 (6.87%) less than you paid.\n\nWatch:\n- **ITC:** 35% of your money is in this one company.\n\n\u201cReview first\u201d doesn't mean \u201csell\u201d: read why, then you decide. I place no orders."
        assertTrue(ok(t)); assertFalse(ok(t, "")); assertFalse(ok("Your stocks look good. Hold them."))
    }

    @Test fun whatThisPhoneCannotCheckIsNotCountedAsWrong() {
        val all = SelfTest.QUESTIONS.take(2).map { it to Answer("200 boards") } + (SelfTest.QUESTIONS.first { it.hears } to Answer("", skipped = "Tamil for the live chat isn't on this phone"))
        val r = SelfTest.report("head", all, "")
        assertTrue(r, "Quick check: 1 of 2 answers" in r); assertTrue(r, "1 not checked on this phone: Tamil for the live chat isn't on this phone." in r)
        assertEquals("each question once", SelfTest.QUESTIONS.size, SelfTest.QUESTIONS.map { it.ask }.toSet().size)
    }
}
