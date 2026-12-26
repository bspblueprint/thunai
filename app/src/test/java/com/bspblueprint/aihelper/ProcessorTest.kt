package com.bspblueprint.aihelper

import com.bspblueprint.aihelper.phone.CpuTest
import com.bspblueprint.aihelper.phone.PhoneFacts
import com.bspblueprint.aihelper.phone.Processor
import com.bspblueprint.aihelper.phone.Processor.Companion.Told
import com.bspblueprint.aihelper.phone.ProcessorTalk
import com.bspblueprint.aihelper.phone.ProcessorTalk.Ask
import com.bspblueprint.aihelper.voice.SpokenText
import com.bspblueprint.aihelper.voice.Tongue
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files

/** Folders like those of Android's kernel, with the numbers that a Realme X and a Pixel 9a show in public speed test results. */
class ProcessorTest {
    private class Core(val maker: Int?, val part: Int, val top: Long?, val now: Long?)
    private fun phone(cores: List<Core>, hardware: String? = null): File {
        val root = Files.createTempDirectory("phone").toFile().apply { deleteOnExit() }
        val dir = File(root, "sys/devices/system/cpu").apply { mkdirs() }
        File(dir, "possible").writeText("0-${cores.size - 1}\n")
        cores.forEachIndexed { i, c ->
            val f = File(dir, "cpu$i/cpufreq").apply { mkdirs() }
            c.top?.let { File(f, "cpuinfo_max_freq").writeText("$it\n") }; c.now?.let { File(f, "scaling_cur_freq").writeText("$it\n") }
        }
        File(root, "proc").mkdirs()
        File(root, "proc/cpuinfo").writeText(cores.mapIndexed { i, c -> "processor\t: $i\nBogoMIPS\t: 38.40\nFeatures\t: fp asimd\n" + (if (c.maker != null) "CPU implementer\t: 0x%02x\nCPU architecture: 8\nCPU variant\t: 0x7\nCPU part\t: 0x%03x\nCPU revision\t: 12\n".format(c.maker, c.part) else "") + "\n" }.joinToString("") + (hardware?.let { "Hardware\t: $it\n" } ?: ""))
        return root
    }
    private val realmeRoot = phone(List(6) { Core(0x51, 0x803, 1_708_800, if (it == 0) 1_209_600 else 576_000) } + List(2) { Core(0x51, 0x802, 2_208_000, 825_600) })
    private val realme = Processor.read(Told(codes = listOf("sdm710", "qcom")), realmeRoot)
    private val pixelRoot = phone(List(4) { Core(0x41, 0xD80, 1_950_000, 820_000) } + List(3) { Core(0x41, 0xD81, 2_600_000, 357_000) } + Core(0x41, 0xD82, 3_105_000, 700_000))
    private val pixel = Processor.read(Told("Google", "Tensor G4", listOf("tegu", "tegu", "zumapro")), pixelRoot)
    /** As on the virtual phones: a speed of 2 kHz, which is none, and no designs. */
    private val silent = Processor.read(Told(codes = listOf("goldfish_x86_64", "ranchu")), phone(List(4) { Core(null, 0, 2, 1) }))

    private val names = listOf("realme", "realme", "RMX1901", "Realme X")
    private fun asks(q: String, vararg earlier: String) = ProcessorTalk.asks(q, earlier.toList(), names)
    private fun say(q: String, vararg earlier: String, p: Processor = realme, root: File = realmeRoot) = ProcessorTalk.answer(asks(q, *earlier).also { assertTrue(q, it.isNotEmpty()) }, p, Processor.clocks(p.count, root), Tongue.of(q) == Tongue.Tamil)

    @Test fun thePhoneIsRead() {
        assertEquals("Qualcomm Snapdragon 710", realme.chip.name); assertEquals("SDM710", realme.chip.code); assertEquals(8, realme.count)
        assertEquals(listOf(2 to 2_208_000L, 6 to 1_708_800L), realme.kinds.map { it.count to it.top })
        assertEquals("Google Tensor G4", pixel.chip.name); assertEquals(null, pixel.chip.code)
        assertEquals(listOf("Cortex-X4", "Cortex-A720", "Cortex-A520"), pixel.kinds.map { it.design }); assertEquals(2, pixel.fast.size)
        assertEquals(null, silent.chip.name); assertEquals(null, silent.chip.code); assertEquals(4, silent.count); assertFalse(silent.known)
    }

    @Test fun aNameIsNeverGuessed() {
        fun chip(vararg codes: String, maker: String = "", model: String = "") = Processor.chip(Told(maker, model, codes.toList()))
        assertEquals("the line of an older phone", "Qualcomm Snapdragon 845", chip("qcom", "Qualcomm Technologies, Inc SDM845").name)
        assertEquals(null, chip("k85v1_64", "mt6785").name); assertEquals("MT6785", chip("k85v1_64", "mt6785").code)
        assertEquals("Qualcomm Snapdragon 8 Gen 2", chip("kalama", maker = "QTI", model = "SM8550").name)
        assertEquals("SM9999", chip(maker = "QTI", model = "SM9999").code); assertEquals(null, chip(maker = "QTI", model = "SM9999").name)
        assertEquals("one number, several names", "Qualcomm Snapdragon 865, 865+ or 870", chip("sm8250").name)
        assertEquals(null, chip("unknown", "", model = "unknown", maker = "unknown").code)
        val p = Processor.read(Told(codes = listOf("mt6785")), realmeRoot)
        ProcessorTalk.answer(setOf(Ask.Chip), p, emptyList(), false).let { assertTrue(it, "MT6785" in it && "won't guess" in it && "Helio" !in it) }
        ProcessorTalk.answer(setOf(Ask.Chip), silent, emptyList(), false).let { assertEquals("This phone doesn't tell the name of its processor, so I won't guess. It has 4 cores.", it) }
    }

    /** What was asked on 26 December, when a model answered "Helio G80" on a Snapdragon 710. */
    @Test fun theQuestionsOfTheCall() {
        val first = "What is the processor used in this mobile?"
        assertEquals("This phone's processor is a Qualcomm Snapdragon 710 (SDM710). It has 8 cores: 2 performance cores up to 2.21 GHz and 6 efficiency cores up to 1.71 GHz.", say(first))
        assertEquals(say(first), say("What type of processor?", first))
        val cores = "This phone's processor has 8 cores: 2 performance cores (Kryo 300 Gold) up to 2.21 GHz and 6 efficiency cores (Kryo 300 Silver) up to 1.71 GHz. The performance cores do the heavy work, and the efficiency cores do the light work to save battery."
        assertEquals(cores, say("What are the cores used, what is the performance, or what are the other efficient cores used in this processor?", first, "What type of processor?"))
        assertEquals(cores, say("How many cores?", first)); assertEquals(cores, say("how many cores"))
        assertEquals("This phone has 6 efficiency cores up to 1.71 GHz (Kryo 300 Silver). They do the light work, like music and messages, to save battery.", say("Which are the efficient cores?", first))
        assertEquals("This phone has 4 performance cores: 1 up to 3.1 GHz (Cortex-X4) and 3 up to 2.6 GHz (Cortex-A720). They do the heavy work, like apps, games and my answers.", say("What are the performance cores?", first, p = pixel, root = pixelRoot))
        assertEquals("This phone's CPU speed, measured just now: the 2 performance cores at 0.83 GHz of 2.21 GHz and the 6 efficiency cores at 1.21 GHz of 1.71 GHz. It changes many times a second, and goes up when the phone works hard.", say("What is the current speed of that CPU?", first))
        assertEquals(setOf(Ask.Test), asks("Can we test a speed, a CPU speed?")); assertEquals(setOf(Ask.Test), asks("test the speed", first)); assertEquals(setOf(Ask.Test), asks("test it again", first, "Test the CPU speed"))
        assertEquals(cores, say("But I asked what are the cores used, what is the performance, or what are the other efficient cores used in this processor?", first)); assertEquals(setOf(Ask.Chip), asks("Can you read the processor details of this phone and give me the information?"))
        assertTrue("Say \u201ctest the CPU speed\u201d" in ProcessorTalk.answer(setOf(Ask.Clock), silent, List(4) { null }, false))
    }

    @Test fun manyWaysToAsk() {
        listOf("which processor does my phone have", "What is this phone's processor?", "tell me the processor details", "Which chipset is in my realme?", "what is the CPU of my Realme X", "What SoC is used in this device?", "what is the processor", "mobile processor name", "What's the CPU model?", "what is the professor used in this mobile", "Which processor is in the RMX1901?", "intha phone la enna processor iruku")
            .forEach { assertEquals(it, setOf(Ask.Chip), asks(it)) }
        listOf("How many cores does the processor have?", "how many cores are there in this phone", "what cores are used", "What are the big and little cores?", "ethana core iruku").forEach { assertEquals(it, setOf(Ask.Cores), asks(it)) }
        listOf("What is the CPU speed now?", "current cpu frequency", "how fast is the processor", "CPU clock speed", "What is the current speed of the processor in my phone?", "check the cpu speed").forEach { assertEquals(it, setOf(Ask.Clock), asks(it)) }
        listOf("test the CPU speed", "Run a CPU speed test", "benchmark the processor", "Can you test my phone's processor?", "do a cpu test").forEach { assertEquals(it, setOf(Ask.Test), asks(it)) }
        assertEquals(setOf(Ask.Chip, Ask.Cores), asks("Which processor and how many cores does this phone have?"))
    }

    /** As the app's own speech to text wrote them down. */
    @Test fun coresThatWereHeardWrong() {
        val first = "What is the processor used in this mobile?"
        listOf("how many calls", "How many cause?", "How many cars?", "How many cause does it have?", "how many calls does it have?", "How many course are used?", "which calls are used in this phone", "What are the cause used?", "what are the performance costs and efficient costs used in this processor?").forEach { assertEquals(it, setOf(Ask.Cores), asks(it, first)) }
        assertEquals(setOf(Ask.Fast), asks("What are the performance course?", first)); assertEquals(setOf(Ask.Slow), asks("Which are the efficient calls?", first))
        assertEquals(setOf(Ask.Cores), asks("How many calls does the processor have?")); assertEquals(setOf(Ask.Chip), asks("what type of process are", first)); assertEquals(setOf(Ask.Chip), asks("What is the processor used in this movie?"))
        listOf("Test the CPE speed.", "Test the CP speed").forEach { assertEquals(it, setOf(Ask.Test), asks(it)) }; assertEquals(setOf(Ask.Clock), asks("what is the current seed of the CBU?")); assertEquals(setOf(Ask.Clock), asks("What is the core speed now?"))
        // these words mean themselves when the talk isn't about the processor
        listOf("How many calls?", "What is the cause?", "How many cars?", "Which course?", "what type of process").forEach { assertEquals(it, emptySet<Ask>(), asks(it)) }
        assertEquals(emptySet<Ask>(), asks("What is the cause?", first)); assertEquals(emptySet<Ask>(), asks("How many calls?", first, "Who is Ravi's manager? Tell me about the processor of a laptop"))
    }

    /** Processors in general, and other phones and boards, never get this phone's facts. */
    @Test fun otherProcessorsAreLeftToTheModel() {
        listOf("What is a processor?", "what is processor", "What are cores?", "what is a cpu", "How does a processor work?", "What is the processor in the iPhone 16?", "How many cores does the Snapdragon 8 Elite have?", "Which processor does the Pixel 9a have?", "How many cores does the Raspberry Pi 5 have?", "Which is the best processor?",
            "Which is the fastest mobile processor?", "Which phone has the fastest processor?", "What is the difference between performance cores and efficiency cores?", "How do I see the CPU speed in Linux?", "Which command shows the number of cores?", "What is the clock speed of the I2C bus?", "How many cores does my board have?", "What is the processor of the T2080?",
            "what processor does a phone have", "How do I test the CPU speed?", "What is the speed?", "test the speed", "What is the performance?", "How do I overclock the CPU?", "which mobile has performance cores", "Which processor is used in Samsung S24?", "what does the processor do", "What is the core voltage of the SoC on the board?", "இந்த போனில் என்ன செயலிகள் உள்ளன", "ப்ராசஸர் என்றால் என்ன")
            .forEach { assertEquals(it, emptySet<Ask>(), asks(it)) }
        listOf("What is this chip?", "which chip is this").forEach { assertEquals("a chip in the hand: $it", emptySet<Ask>(), asks(it)) }; assertEquals(setOf(Ask.Chip), asks("Which chip is in this phone?"))
        assertEquals("on a photo", emptySet<Ask>(), asks("What processor is this?", ProcessorTalk.OF_A_PHOTO + "what do you see"))
        // the talk is about another processor
        assertEquals(emptySet<Ask>(), asks("How many cores?", "Tell me about the Snapdragon 8 Elite")); assertEquals(emptySet<Ask>(), asks("What is the clock speed of the CPU?", "Which processor is on the Raspberry Pi 5 board?"))
        assertEquals("but this phone is this phone", setOf(Ask.Cores), asks("How many cores does my phone have?", "Tell me about the Snapdragon 8 Elite"))
        assertEquals("something else in between", setOf(Ask.Cores), asks("How many cores?", "What is the processor in this phone?", "What is I2C?"))
        assertEquals(emptySet<Ask>(), ProcessorTalk.asks("What is the processor of my realme?", names = listOf("Google", "Pixel 9a")))
    }

    @Test fun aHarderQuestionTakesTheFactsAlong() {
        assertTrue(ProcessorTalk.concerns("Is the processor in my phone good for games?")); assertFalse(ProcessorTalk.concerns("Is the Snapdragon 8 Elite good for games?")); assertFalse(ProcessorTalk.concerns("Is my phone good for photos?"))
        assertEquals("This phone's processor is Qualcomm Snapdragon 710 (SDM710). It has 8 cores: 2 performance cores (Kryo 300 Gold) up to 2.21 GHz and 6 efficiency cores (Kryo 300 Silver) up to 1.71 GHz.", ProcessorTalk.fact(realme))
        assertFalse("a phone question gets its own answer", PhoneFacts.asks("How many cores does the Snapdragon have?"))
    }

    @Test fun inTamil() {
        listOf("இந்த போனில் என்ன ப்ராசஸர் இருக்கு", "இந்த மொபைல்ல என்ன processor இருக்கு", "இந்த போனில் உள்ள செயலி என்ன", "என்ன processor").forEach { assertEquals(it, setOf(Ask.Chip), asks(it)) }
        listOf("இதில் எத்தனை கோர் இருக்கு", "எத்தனை core இருக்கு", "ப்ராசஸர்ல எத்தனை கோர்கள் உள்ளன").forEach { assertEquals(it, setOf(Ask.Cores), asks(it, "இந்த போனில் என்ன ப்ராசஸர் இருக்கு")) }
        listOf("CPU வேகம் இப்போது என்ன", "இப்போ CPU speed எவ்வளவு", "ப்ராசஸர் வேகம் எவ்வளவு").forEach { assertEquals(it, setOf(Ask.Clock), asks(it)) }
        listOf("CPU speed test பண்ணு", "CPU வேகத்தை சோதித்துப் பார்").take(1).forEach { assertEquals(it, setOf(Ask.Test), asks(it)) }
        val a = say("இந்த போனில் என்ன ப்ராசஸர் இருக்கு")
        assertEquals("இந்த போனில் உள்ள processor: Qualcomm Snapdragon 710 (SDM710). இதில் 8 core உள்ளன: 2 performance core 2.21 GHz வரை, 6 efficiency core 1.71 GHz வரை.", a)
        // the chip's name is a sentence of its own for the English voice
        assertEquals(listOf(Tongue.Tamil, Tongue.English, Tongue.Tamil, Tongue.Tamil), SpokenText.sentences(a).map { Tongue.of(it) })
        assertTrue(say("CPU வேகம் இப்போது என்ன").let { "0.83 GHz" in it && "1.21 GHz" in it })
    }

    @Test fun theTestIsToldPlainly() {
        val full = CpuTest(listOf(9.6e9, 3.44e9), 31.2e9, List(6) { 1709 } + List(2) { 2201 })
        assertEquals("This phone's CPU test is done. One performance core did 9.6 billion sums a second, one efficiency core did 3.4 billion sums a second and all 8 together 31 billion. With all cores at work, the 2 performance cores ran at 2.2 GHz and the 6 efficiency cores ran at 1.71 GHz. That is their full speed. This is my own small test, so don't compare it with scores of other apps.", ProcessorTalk.result(realme, full, false))
        val warm = ProcessorTalk.result(realme, full.copy(clocks = List(6) { 1709 } + List(2) { 1500 }, saver = true), false)
        assertTrue(warm, "the 2 performance cores ran at 1.5 GHz of 2.21 GHz" in warm && "less than their top speed" in warm && "Battery saver is on" in warm)
        val some = ProcessorTalk.result(pixel, CpuTest(listOf(0.0, 12e9, 4e9), 40e9, List(4) { 1950 } + List(3) { 2600 } + 0, lent = 7), false)
        assertTrue(some, "the 7 cores that Android lends me now together 40 billion" in some && "One performance core of 2.6 GHz did 12 billion" in some)
        val quiet = ProcessorTalk.result(silent, CpuTest(listOf(8e9), 20e9, List(4) { 3000 }), false)
        assertEquals("This phone's CPU test is done. One core did 8.0 billion sums a second and all 4 together 20 billion. With all cores at work, they ran at 3 GHz. This is my own small test, so don't compare it with scores of other apps.", quiet)
        assertTrue(ProcessorTalk.result(realme, full, true).startsWith("இந்த போனின் CPU சோதனை முடிந்தது."))
        assertTrue(ProcessorTalk.result(realme, CpuTest(listOf(0.0, 0.0), 0.0, List(8) { 0 }), false).contains("didn't work"))
    }
}
