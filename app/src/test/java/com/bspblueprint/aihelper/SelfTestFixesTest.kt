package com.bspblueprint.aihelper

import com.bspblueprint.aihelper.commands.Boards
import com.bspblueprint.aihelper.commands.CommandList
import com.bspblueprint.aihelper.commands.Relocation
import com.bspblueprint.aihelper.maths.MathText
import com.bspblueprint.aihelper.phone.TamilPhrases
import com.bspblueprint.aihelper.phone.TamilTalk
import com.bspblueprint.aihelper.voice.HeardText
import com.bspblueprint.aihelper.web.GoldRate
import com.bspblueprint.aihelper.web.GoldTamil
import com.bspblueprint.aihelper.web.Instrument
import com.bspblueprint.aihelper.web.Lookup
import com.bspblueprint.aihelper.web.WebQuestion
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The wrong answers that the self-test on a phone showed. */
class SelfTestFixesTest {
    @Test fun aRaspberryPiHasTheCoresItHas() {
        assertEquals("The Raspberry Pi 5 has 4 cores: Arm Cortex-A76 at 2.4 GHz, in the Broadcom BCM2712 chip.", Boards.answer("How many cores does the Raspberry Pi 5 have?"))
        assertTrue(Boards.answer("Which processor is on the Raspberry Pi 4 board?")!!.contains("Cortex-A72"))
        assertTrue(Boards.answer("how many cores in the raspberry pi 3b+")!!.contains("Model B+"))
        assertTrue(Boards.answer("How many cores does the Raspberry Pi Zero 2 W have?")!!.contains("4 cores"))
        assertTrue(Boards.answer("How many cores does the Raspberry Pi Zero have?")!!.contains("1 core:"))
        for (q in listOf("How much RAM does the Raspberry Pi 5 have?", "How many cores does this phone have?", "How do I set the CPU governor on a Raspberry Pi 5?", "How many cores does the Raspberry Pi 50 have?")) assertNull(q, Boards.answer(q))
    }

    @Test fun shellVariablesAreNoMaths() {
        val booti = "```\nbooti \${kernel_addr_r} - \${fdt_addr_r}\n```\nThis boots the kernel."
        assertEquals(booti, MathText.plain(booti))
        assertEquals("Use `booti \${kernel_addr_r} - \${fdt_addr_r}` here.", MathText.plain("Use `booti \${kernel_addr_r} - \${fdt_addr_r}` here."))
        assertEquals("booti \${kernel_addr_r} - \${fdt_addr_r}", MathText.plain("booti \${kernel_addr_r} - \${fdt_addr_r}"))
        // maths is still made readable, next to code as well
        assertEquals("x² and `\${loadaddr}`", MathText.plain("\$x^2\$ and `\${loadaddr}`"))
        assertEquals("3/4", MathText.plain("\\frac{3}{4}"))
    }

    private val commands by lazy { CommandList(java.io.File("src/main/assets/commands.tsv").readLines().asSequence()) }

    @Test fun uBootSymbolsGoWhereBdinfoSays() {
        val q = "How do I load the symbols of U-Boot in GDB after relocation?"
        val listed = commands.find(q)
        assertEquals("add-symbol-file u-boot <relocaddr>", listed.first().text)
        val put = Relocation.put("```\nadd-symbol-file u-boot 0x7ff50000\n```\nThis loads the symbols.", listed, q)
        assertTrue(put, "add-symbol-file u-boot <relocaddr>" in put && "0x7ff50000" !in put && put.endsWith(Relocation.NOTE))
        val told = "add-symbol-file u-boot <relocaddr>\nbdinfo shows relocaddr."
        assertEquals(told, Relocation.put(told, listed, q))
        // an address that the user gave stays
        assertTrue("0x87f9c000" in Relocation.put("add-symbol-file u-boot 0x87f9c000", listed, "relocaddr is 0x87f9c000, how do I load the U-Boot symbols?"))
    }

    @Test fun aBoardIsNoBoat() {
        assertEquals("How do I load a kernel module on my board?", HeardText.fix("How do I load a kernel module on my boat?"))
        assertEquals("flash the new board over UART", HeardText.fix("flash the new boat over UART"))
        assertEquals("Tell me a story about a boat", HeardText.fix("Tell me a story about a boat"))
    }

    @Test fun setPhrasesInTamil() {
        assertEquals("உங்கள் உதவிக்கு நன்றி.", TamilPhrases.answer("Translate to Tamil: Thank you for your help."))
        assertEquals("உங்கள் உதவிக்கு நன்றி.", TamilPhrases.answer("translate \"thank you for your help\" into Tamil"))
        assertEquals("காலை வணக்கம்.", TamilPhrases.answer("How do I say good morning in Tamil?"))
        assertEquals("எப்படி இருக்கிறீர்கள்?", TamilPhrases.answer("say how are you in tamil"))
        assertNull(TamilPhrases.answer("Translate to Tamil: Thank you for your help with the board yesterday."))
        assertNull(TamilPhrases.answer("Translate to Tamil: The board did not start."))
    }

    @Test fun goldInTamil() {
        val l = WebQuestion.of(TamilTalk.inEnglish("இன்னைக்கு தங்கம் விலை என்ன")!!) as Lookup.Prices
        assertEquals(listOf(Instrument.Gold), l.of)
        val r = GoldRate.Rate("Chennai", true, "26 December", "9:14 AM", mapOf(22 to 11665.0), null)
        assertEquals("சென்னை, 22 கேரட் தங்கம்: 1 கிராம் ₹11,665, 8 கிராம் (1 சவரன்) ₹93,320. சென்னை, 24 கேரட் தங்கம்: 1 கிராம் ₹12,725, 8 கிராம் (1 சவரன்) ₹1,01,804 (சுமார். 22 கேரட் விலையிலிருந்து கணக்கிட்டது). " +
            "இது அந்த நகர நகை வியாபாரிகள் சங்கத்தின் விலை. GST (3%), செய்கூலி தனி. விலை எடுத்த நேரம்: 9:14 AM, டிசம்பர் 26.", GoldTamil.say(r, l, "Chennai"))
        val madurai = WebQuestion.of(TamilTalk.inEnglish("மதுரையில் தங்கம் விலை என்ன")!!) as Lookup.Prices
        assertEquals("Madurai", madurai.city)
    }
}
