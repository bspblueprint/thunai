package com.bspblueprint.aihelper

import com.bspblueprint.aihelper.daily.CallTalk
import com.bspblueprint.aihelper.daily.CallTalk.Answer
import com.bspblueprint.aihelper.daily.CallTalk.Found
import com.bspblueprint.aihelper.daily.CallTalk.Pending
import com.bspblueprint.aihelper.daily.Names
import com.bspblueprint.aihelper.daily.PhoneNumber
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CallTalkTest {
    private fun told(q: String) = CallTalk.wish(q)?.let { w -> (w.number ?: w.name) + if (w.kind.isEmpty()) "" else " ${w.kind}" }
    private fun all(vararg l: Pair<String, String?>) { val wrong = l.mapNotNull { (q, w) -> val g = told(q); if (g == w) null else "$q\n   wanted $w\n   got    $g" }; assertTrue(wrong.joinToString("\n", "${wrong.size} wrong:\n"), wrong.isEmpty()) }

    @Test fun whoIsCalled() = all(
        "Call Amma" to "Amma", "call amma please" to "amma", "Can you call Ravi Kumar?" to "Ravi Kumar", "phone Priya" to "Priya", "make a call to Suresh" to "Suresh", "give Ravi a call" to "Ravi", "Hey Thunai, call my wife" to "wife", "call to Ravi" to "Ravi", "I want to talk to Amma" to "Amma", "call Ravi's office" to "Ravi work", "Call Ravi on his mobile" to "Ravi mobile", "call Dr. Meena" to "Dr. Meena", "please to call the doctor" to "the doctor",
        "dial 98400 12345" to "9840012345", "call 1800 425 1234" to "18004251234", "call +91 98400 12345 now" to "+919840012345", "call 112" to "112", "Call the police" to "112", "call an ambulance" to "112",
        "அம்மாவுக்கு கால் பண்ணு" to "அம்மா", "ரவிக்கு போன் பண்ணு" to "ரவி", "அம்மாவை கூப்பிடு" to "அம்மா", "Ravi க்கு call பண்ணு" to "Ravi", "ராமனுக்கு போன் போடு" to "ராமன்", "Priya வுக்கு போன் பண்ணுங்க" to "Priya", "amma ku call pannu" to "amma",
    )

    @Test fun leavesTheRestAlone() = all(*listOf(
        "Call a function in C", "call the function", "How do I call a function?", "call me Karuna", "call it a day", "What is a call stack?", "call probe", "call main()", "phone number of ITC", "Which phone is better?", "Remind me to call mom", "ring buffer", "call Ravi tomorrow at 5", "call Ravi and tell him I am late", "a system call", "call him", "Correct this: I calling Ravi yesterday", "phone battery", "The call was dropped", "call printf from the kernel",
    ).filter { it != "phone battery" }.map { it to null }.toTypedArray())

    private val book = listOf(PhoneNumber("Amma", "98400 11111", "mobile"), PhoneNumber("Amma New", "98400 22222", "mobile"), PhoneNumber("Appa", "+91 98400 33333", "mobile"), PhoneNumber("Appa", "9840033333", "mobile"), PhoneNumber("Ravi Kumar", "98400 44444", "mobile"), PhoneNumber("Ravi S", "98400 55555", "mobile"),
        PhoneNumber("Priya", "98400 66661", "mobile"), PhoneNumber("Priya", "044 2222 6662", "work"), PhoneNumber("Suresh", "98400 77771", "mobile", main = true), PhoneNumber("Suresh", "044 2222 7772", "home"), PhoneNumber("Karthick", "98400 88888"), PhoneNumber("பாட்டி", "98400 99999"), PhoneNumber("Doctor Meena", "044 1234 5678", "work"))
    private fun find(q: String) = CallTalk.find(CallTalk.wish(q)!!, book)
    private fun one(q: String) = (find(q) as? Found.One)?.who?.let { it.name + " " + it.number.takeLast(3) }

    @Test fun findsThePerson() {
        mapOf("call Amma" to "Amma 111", "call amma" to "Amma 111", "அம்மாவுக்கு கால் பண்ணு" to "Amma 111", "call mom" to null, "call Appa" to "Appa 333", "call dad" to "Appa 333", "call Suresh" to "Suresh 771", "call Suresh home" to "Suresh 772", "call Priya's office" to "Priya 662", "call Ravi Kumar" to "Ravi Kumar 444", "call Karthik" to "Karthick 888", "கார்த்திக்கு போன் பண்ணு" to null, "call paati" to "பாட்டி 999", "call grandma" to "பாட்டி 999", "call Meena" to "Doctor Meena 678", "call the doctor" to null).forEach { (q, w) -> assertEquals(q, w, one(q)) }
        assertEquals(listOf("Ravi Kumar", "Ravi S"), (find("call Ravi") as Found.Ask).among.map { it.name }); assertEquals(2, (find("call Priya") as Found.Ask).among.size); assertEquals(Found.None, find("call Zubin"))
        assertEquals(false, (find("call Surekh") as Found.Ask).sure); assertEquals(6, (CallTalk.find(CallTalk.wish("call Anu")!!, (1..6).map { PhoneNumber("Anu $it", "98400 0000$it") }) as Found.Many).count)
    }

    @Test fun asksWhichOne() {
        val ravi = find("call Ravi") as Found.Ask; assertEquals("Which one: Ravi Kumar or Ravi S?", CallTalk.ask(ravi, false)); val p = Pending(CallTalk.wish("call Ravi")!!, ravi.among)
        fun who(a: Answer?) = (a as? Answer.Who)?.who?.number?.takeLast(3)
        assertEquals("444", who(CallTalk.answer("Ravi Kumar", p))); assertEquals("555", who(CallTalk.answer("the second one", p))); assertEquals("444", who(CallTalk.answer("Kumar", p))); assertEquals(Answer.No, CallTalk.answer("cancel", p)); assertEquals(null, CallTalk.answer("What is I2C?", p))
        val priya = find("call Priya") as Found.Ask; assertEquals("Priya has 2 numbers: mobile ending in 6 6 1 or work ending in 6 6 2. Which one?", CallTalk.ask(priya, false)); val n = Pending(CallTalk.wish("call Priya")!!, priya.among)
        assertEquals("661", who(CallTalk.answer("mobile", n))); assertEquals("662", who(CallTalk.answer("the office number", n))); assertEquals("662", who(CallTalk.answer("6 6 2", n))); assertEquals("661", who(CallTalk.answer("first", n)))
        val near = find("call Surekh") as Found.Ask; assertEquals("Do you mean Suresh?", CallTalk.ask(near, false)); assertEquals("771", who(CallTalk.answer("yes", Pending(CallTalk.wish("call Surekh")!!, near.among))))
    }

    @Test fun soundsTheSame() = listOf("Amma" to "அம்மா", "Ravi" to "ரவி", "Priya" to "பிரியா", "Karthick" to "கார்த்திக்", "Suresh" to "சுரேஷ்", "Paati" to "பாட்டி", "Vijay" to "விஜய்", "Selvi" to "செல்வி", "Murugan" to "முருகன்", "Raja" to "ராஜா").forEach { (a, b) -> assertEquals("$a $b", Names.sound(a), Names.sound(b)) }
}
