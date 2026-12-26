package com.bspblueprint.aihelper

import com.bspblueprint.aihelper.daily.Contacts
import com.bspblueprint.aihelper.daily.DailyList
import com.bspblueprint.aihelper.daily.Lists
import com.bspblueprint.aihelper.daily.Skills
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DailyFlowTest {
    @Test fun aListIsFilledAndTicked() {
        val l = Lists(null)
        assertEquals(listOf("Milk", "Eggs") to emptyList<String>(), l.add("Shopping", listOf("Milk", "Eggs"))); assertEquals(listOf("Rice") to listOf("milk"), l.add("Shopping", listOf("milk", "Rice")))
        l.tick("Shopping", 0, true); assertEquals(listOf("Eggs", "Rice"), l.find("Shopping")!!.open.map { it.text })
        // what was bought is needed again
        assertEquals(listOf("milk") to emptyList<String>(), l.add("Shopping", listOf("milk"))); assertEquals(listOf("Eggs", "Rice", "milk"), l.find("Shopping")!!.items.map { it.text })
        l.tick("Shopping", 1, true); l.clear("Shopping", onlyDone = true); assertEquals(listOf("Eggs", "milk"), l.find("Shopping")!!.items.map { it.text })
        l.remove("Shopping", listOf(DailyList.Item("Eggs"))); l.clear("Shopping"); assertEquals(emptyList<Any>(), l.find("Shopping")!!.items); l.delete("Shopping"); assertEquals(emptyList<Any>(), l.all)
    }

    private val alarms = "I can set alarms in the phone's Clock app"
    @Test fun whatItCanDo() {
        for (q in listOf("Why you can't able to access my alarm?", "why can't you access my alarm", "can you set alarms?", "You can not access my alarm")) assertTrue("$q -> ${Skills.answer(q)}", Skills.answer(q).orEmpty().startsWith(alarms))
        for ((q, w) in listOf("Can you access my calendar?" to "read your phone's calendar", "do you have access to my calendar?" to "read your phone's calendar", "What can you do?" to "I can set alarms, timers and reminders", "can you read my messages" to "can't read or send", "Can you send a message to Ravi?" to "can't read or send",
            "are you able to call people?" to "You press the call button", "can you turn on wifi" to "Android lets only you", "என் அலாரத்தை உன்னால பார்க்க முடியாதா?" to "அலாரம்", "உன்னால என்ன பண்ண முடியும்?" to "லிஸ்ட்")) assertTrue("$q -> ${Skills.answer(q)}", w in Skills.answer(q).orEmpty())
        for (q in listOf("Can you make me a schedule for study?", "How can I set an alarm in python?", "Can you read this mail: hi there, how are you", "can you call my function", "Can you explain how a timer works?", "What do you think of tea?", "Can you see my notes in Linux?", "What is I2C?")) assertNull(q, Skills.answer(q))
    }
    @Test fun whatTheModelIsTold() {
        assertTrue("Set an alarm for 6 AM" in Skills.note("Why my alarm not set by you?")); assertTrue("Never say that it can't" in Skills.note("you are not checking my calendar"))
        for (q in listOf("What is I2C?", "What is an alarm in the Linux kernel?", "Write an email about my meeting", "How are you?", "Explain the difference between a timer and a counter")) assertEquals(q, "", Skills.note(q))
        assertTrue(Skills.note("why is my alarm and my calendar and my list so bad, you see").length < 420)
    }
    @Test fun theSelfTestsContacts() = assertEquals(listOf("Amma", "Ravi Kumar", "Ravi Shankar"), Contacts.MADE_UP.map { it.name })
}
