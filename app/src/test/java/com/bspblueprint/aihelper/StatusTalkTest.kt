package com.bspblueprint.aihelper

import com.bspblueprint.aihelper.phone.Battery
import com.bspblueprint.aihelper.phone.Battery.State
import com.bspblueprint.aihelper.phone.LowBattery
import com.bspblueprint.aihelper.phone.PhoneNow
import com.bspblueprint.aihelper.phone.StatusCard
import com.bspblueprint.aihelper.phone.StatusNow
import com.bspblueprint.aihelper.phone.StatusTalk
import com.bspblueprint.aihelper.phone.StatusTalk.Ask
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.TimeZone

/** The battery, storage and memory of the phone, with made-up phones. */
class StatusTalkTest {
    private val names = listOf("realme", "RMX1901", "Realme X")
    private fun asks(q: String) = StatusTalk.asks(q, names)

    /** As Android tells it: 2 is charging, 3 not, 4 plugged in without charging, 5 full. Plugged 1 is a charger, 2 USB, 4 wireless. */
    private fun battery(level: Int, status: Int = 3, plugged: Int = 0, health: Int = 2, cycles: Int? = null, counter: Long? = null, design: Double? = 3765.0, soh: Int? = null) =
        Battery.of(level, 100, status, plugged, health, 312, 3912, "Li-ion", cycles, soh, counter, design)
    private fun now(b: Battery) = StatusNow(PhoneNow(1_798_113_600_000, TimeZone.getTimeZone("Asia/Kolkata"), false, freeStorage = 20_500_000_000, storage = 128_000_000_000, freeMemory = 2_700_000_000, memory = 7_800_000_000,
        network = "Wi-Fi", model = "realme RMX1901", android = "11"), b, ownMemory = 3_200_000_000, processor = "Snapdragon 710")
    private fun say(q: String, b: Battery = battery(62), tamil: Boolean = false) = StatusTalk.text(asks(q), now(b), tamil)

    @Test fun questionsAreUnderstood() {
        val all = mapOf(
            Ask.Health to listOf("What is my battery health?", "what is battery health", "battery health", "Check the battery health and show report", "show battery report", "How is my battery condition?", "battery status", "Show me the battery details", "how healthy is my battery",
                "How many charge cycles does my battery have?", "What type of battery is in this phone", "what type of battery is it", "Is my battery health good?", "battery voltage", "How do I check my battery health?", "How is my battery life?", "பேட்டரி ஹெல்த் எப்படி இருக்கு", "என் பேட்டரி நிலை என்ன", "battery health evlo irukku", "பேட்டரி ரிப்போர்ட் காட்டு", "battery health என்ன"),
            Ask.Level to listOf("How much battery is left?", "What's my battery percentage", "battery level of my phone", "Is my phone charging?", "is it charging", "how much charge is there", "battery?", "is the battery low", "பேட்டரி எவ்வளவு இருக்கு", "போன் சார்ஜ் ஆகுதா", "How much charge my phone have", "is my battery full"),
            Ask.Heat to listOf("What is the battery temperature?", "Is my phone hot?", "phone temperature", "is my battery heating", "போன் சூடா இருக்கா"),
            Ask.Storage to listOf("How much storage is free?", "What is size and how much free space.", "what is storage size and how much free space", "How much space is left", "internal storage", "how much storage used", "Is my phone full?", "How much disk space is used", "ஸ்டோரேஜ் எவ்வளவு காலியா இருக்கு", "எவ்வளவு இடம் இருக்கு", "internal memory size", "how much storage are used in my mobile", "phone storage", "check storage"),
            Ask.Ram to listOf("how much ram utilizes", "How much RAM is used?", "how much ram is utilized", "RAM usage", "what is ram size", "How much RAM does this phone have?", "how much memory is free", "How much RAM do you use?", "ram", "ரேம் எவ்வளவு யூஸ் ஆகுது", "RAM எவ்வளவு இருக்கு", "How much RAM does the Realme X have?", "check my memory usage of ram"),
            Ask.All to listOf("phone status", "Show my phone details", "phone information", "What is the status of my phone", "mobile info", "check my phone health", "phone condition", "show phone report", "battery, RAM and storage", "போன் நிலை என்ன", "போன் விவரம் சொல்லு", "battery, processor and ram details of my phone"),
        )
        assertEquals("", all.flatMap { (a, l) -> l.filter { asks(it) != setOf(a) }.map { "$a: $it -> ${asks(it)}" } }.joinToString("\n"))
        assertEquals(setOf(Ask.Storage, Ask.Ram), asks("Like What is size and how much free space., how much ram utilizes.".replace("Like ", "")))
        assertEquals(setOf(Ask.Storage, Ask.Ram), asks("how much memory does my phone have")); assertEquals(setOf(Ask.Level, Ask.Ram), asks("how much battery and how much ram is left"))
    }

    @Test fun otherQuestionsGoToTheModel() {
        listOf(
            "How does a lithium battery age?", "What is a battery?", "What is RAM?", "What is storage?", "What is a charge cycle?", "How does Linux manage memory?", "How do I check battery status in Linux?", "How do I check RAM usage?", "What is the battery driver in the kernel?",
            "How to save battery?", "Why is my phone hot?", "Why does my battery drain fast?", "How can I improve my battery health?", "How much RAM does the Raspberry Pi 5 have?", "Which phone has the best battery?", "How much RAM is needed for Yocto?", "Is 8 GB RAM enough?",
            "charge my phone", "How long does it take to charge a car battery?", "What is the temperature?", "What is the temperature in Chennai today?", "How is my health?", "What is my health condition", "what is free space in ext4", "Explain RAM and ROM", "The battery is low. Correct this sentence.",
            "Write a mail about the battery report", "How much storage does Thunai use?", "What is virtual memory?", "what is phone", "How are you?", "What is the size?", "How much is left?", "power supply class battery status", "How does battery health work?", "what is in memory", "remember my phone number", "How much space does a kernel image need",
            "Turn on battery saver", "How many batteries does a remote need?", "Will the phone be full?", "any phone with good battery", "What is the use of RAM?", "what is the use of ram in mobile", "What are the types of RAM?", "How many types of batteries are there", "What is a good battery temperature?", "Do you have memory?", "What do you have in your memory?", "show disk usage", "check memory usage", "system information", "device status",
            "ராஸ்பெர்ரி பையில் ரேம் எவ்வளவு", "பேட்டரி எப்படி வேலை செய்கிறது",
        ).filter { asks(it).isNotEmpty() }.let { l -> assertEquals("", l.joinToString("\n") { "$it -> ${asks(it)}" }) }
    }

    @Test fun batteryIsRead() {
        val b = battery(62)
        assertEquals(State.Unplugged, b.state); assertEquals(31.2, b.celsius!!, 0.001); assertEquals(3.912, b.volts!!, 0.0001); assertNull(b.cycles); assertNull(b.holds)
        assertEquals(State.Charging, battery(62, 2, 2).state); assertEquals(Battery.Plug.Usb, battery(62, 2, 2).plug); assertEquals(State.Full, battery(100, 5, 1).state); assertEquals(State.Paused, battery(80, 4, 4).state)
        // full, and off the charger a moment later
        assertEquals(State.Unplugged, battery(100, 5, 0).state)
        assertEquals(50, Battery.of(100, 200, 3, 0).level)
        // what can't be is left out
        val odd = Battery.of(-1, 0, null, null, health = 1, tenths = 0, voltage = 0, type = "Unknown", cycles = 0, stateOfHealth = 0, counter = Long.MIN_VALUE, designMah = 1000.0)
        assertEquals(Battery(null, State.Unplugged), odd)
        assertEquals(4.1, Battery.of(50, 100, 3, 0, voltage = 4_100_000).volts!!, 0.0001)
    }

    @Test fun healthIsEstimatedOnlyWhereItCanBe() {
        // 80% of 3400 mAh, on a phone that had 3765 mAh when new
        assertEquals(Battery.Estimate(90, 3400, 3765), battery(80, counter = 2_720_000).holds)
        assertNull("too little charge to tell", battery(40, counter = 1_360_000).holds)
        assertNull("only the level times the size", battery(80, counter = 3_012_000).holds)
        assertNull("in mAh instead of µAh", battery(80, counter = 2720).holds); assertNull("not a battery's size", battery(80, counter = 2_720_000, design = 1000.0).holds); assertNull("more than new", battery(80, counter = 4_000_000).holds)
        assertEquals("a little over is new", 100, battery(80, counter = 3_100_000).holds!!.percent)
        battery(80, counter = 2_720_000, soh = 88).let { assertEquals(88, it.health); assertNull("the phone's own number counts", it.holds) }
    }

    @Test fun answers() {
        assertEquals("The battery is at 62%, not charging.", say("How much battery is left?"))
        assertEquals("The battery is at 9%, not charging. That is low, so please charge it now.", say("How much battery is left?", battery(9)))
        assertEquals("The battery is at 9% and charging by USB.", say("How much battery is left?", battery(9, 2, 2)))
        assertEquals("The battery is at 80%. It is plugged in, but it isn't charging now.", say("is it charging", battery(80, 4, 1)))
        assertEquals("Storage: 107.5 GB of 128 GB is used, and 20.5 GB is free. RAM: 5.1 GB of 7.8 GB is used, and 2.7 GB is free. I use 3.2 GB myself now. Android keeps RAM busy on purpose, so that apps open faster.", say("What is size and how much free space., how much ram utilizes."))
        assertEquals("Android says that the battery's condition is good. By my estimate it can hold about 90% of what it held when it was new. That is worked out, not measured. It has been charged for about 212 full cycles. It is at 80%, not charging, at 31.2 °C.", say("battery health", battery(80, cycles = 212, counter = 2_720_000)))
        say("battery health", battery(9)).let { assertTrue(it, "Please charge it now." in it && "isn't told to apps" in it && "estimate" !in it && "cycle" !in it) }
        assertTrue("88% of what it held" in say("battery health", battery(80, soh = 88))); assertFalse("estimate" in say("battery health", battery(80, soh = 88)))
        assertEquals("The battery is at 31.2 °C. That is normal. The phone tells apps only this temperature.", say("Is my phone hot?"))
        assertTrue(say("phone status").startsWith("This phone is a realme RMX1901 with Android 11. The battery is at 62%"))
        for (q in listOf("battery health", "how much ram utilizes", "phone status", "battery?", "phone temperature", "storage used")) say(q, battery(9), tamil = true).let { assertTrue(it, it.any { c -> c in '\u0B80'..'\u0BFF' } && "null" !in it) }
    }

    @Test fun cards() {
        fun card(q: String, b: Battery = battery(62), tamil: Boolean = false) = StatusTalk.card(asks(q), now(b), tamil)
        assertNull("one number needs no card", card("How much battery is left?"))
        val health = card("battery health", battery(80, cycles = 212, counter = 2_720_000))!!
        assertEquals(listOf("Level" to "80%", "Charging" to "No", "Condition" to "Good", "Holds, compared with new" to "About 90% (my estimate)", "Charge cycles" to "212", "Temperature" to "31.2 °C", "Voltage" to "3.91 V", "Type" to "Li-ion"), health.parts.single().rows)
        assertTrue("It isn't a measurement" in health.parts.single().note); assertTrue(health.batteryPage != null)
        assertEquals("what isn't told isn't there", listOf("Level", "Charging", "Condition", "Temperature", "Voltage", "Type"), card("battery health")!!.parts.single().rows.map { it.first })
        assertTrue(card("battery health", battery(9))!!.parts.single().low); assertFalse(card("battery health", battery(9, 2, 1))!!.parts.single().low)
        val all = card("phone status")!!
        assertEquals(listOf("Phone", "Battery", "Storage", "RAM"), all.parts.map { it.title }); assertEquals(0.84f, all.parts[2].bar!!, 0.01f); assertTrue("Thunai itself" to "3.2 GB" in all.parts[3].rows)
        assertNull(card("how much ram utilizes")!!.batteryPage)
        for (c in listOf(health, all, card("phone status", tamil = true)!!)) assertEquals(c, StatusCard.fromJson(JSONObject(c.toJson().toString())))
    }

    @Test fun theWarningComesOnceForEachDrop() {
        var lowest: Int? = null
        fun step(level: Int?, plugged: Boolean = false, on: Boolean = true) = LowBattery.step(level, plugged, on, lowest).also { lowest = it.lowest }.what
        assertEquals("exactly 10% isn't below", listOf(LowBattery.Do.Clear, LowBattery.Do.Clear), listOf(step(11), step(10)))
        assertEquals(LowBattery.Do.Warn, step(9))
        assertEquals("not again", List(5) { LowBattery.Do.Nothing }, listOf(step(9), step(10), step(8), step(9), step(5)))
        assertEquals("gone when it charges", LowBattery.Do.Clear, step(5, plugged = true)); assertEquals(LowBattery.Do.Clear, step(7, plugged = true))
        assertEquals("the next drop", LowBattery.Do.Warn, step(7)); assertEquals(LowBattery.Do.Nothing, step(4))
        // charged while the app was closed
        assertEquals(LowBattery.Do.Clear, step(60)); assertEquals(LowBattery.Do.Warn, step(9)); step(3); assertEquals("charged a little", LowBattery.Do.Warn, step(9))
        assertEquals("switched off", LowBattery.Do.Clear, step(6, on = false)); assertEquals(LowBattery.Do.Nothing, step(null))
        assertTrue(LowBattery.silent(23) && LowBattery.silent(3)); assertFalse(LowBattery.silent(7) || LowBattery.silent(21))
    }
}
