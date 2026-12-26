package com.bspblueprint.aihelper

import com.bspblueprint.aihelper.agent.Agent
import com.bspblueprint.aihelper.agent.Agent.Job
import com.bspblueprint.aihelper.agent.Jobs
import com.bspblueprint.aihelper.daily.DayTalk
import com.bspblueprint.aihelper.daily.ListTalk
import com.bspblueprint.aihelper.phone.ClockTalk
import com.bspblueprint.aihelper.phone.PhoneNow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.TimeZone

class AgentTest {
    // Saturday, 26 December 2026, 10:56:20 AM in India
    private val now = PhoneNow(1_798_262_780_000, TimeZone.getTimeZone("Asia/Kolkata"), false)
    /** What is asked after the model wrote [out], "- ..." for what is only read, and null when it doesn't hold. */
    private fun told(q: String, out: String): String? = Agent.read(out, q, now).let { jobs ->
        if (jobs.isEmpty()) return null
        val reads = jobs.filter { it.reads }.map { j -> "- " + when (j) { is Job.OnDay -> j.ask.day.toString(); is Job.More -> when (val a = j.ask) { is DayTalk.Ask.Next -> "next"; is DayTalk.Ask.Days -> "${a.first}..${a.last}"; is DayTalk.Ask.Free -> "free ${(a.from - now.time) / 60_000} min" }; else -> "list" } }
        val open = jobs.firstNotNullOfOrNull { ((it as? Job.Clock)?.step as? ClockTalk.Step.Ask) }
        (reads + listOfNotNull(if (open != null) Agent.ask(open) else jobs.filter { !it.reads }.takeIf { it.isNotEmpty() }?.let { Agent.offer(it, now) })).joinToString("\n")
    }
    private fun check(q: String, out: String, want: String?) = assertEquals("$q => $out", want, told(q, out))

    @Test fun asksBeforeItChangesAnything() {
        check("We ran out of milk", "add: milk", "Should I add milk to your shopping list?"); check("Got the rice and the eggs already", "off: rice, eggs", "Should I take rice and eggs off your list?")
        check("I must be up by 6 AM tomorrow", "alarm: 6 AM tomorrow", "Should I set an alarm for 6:00 AM tomorrow, Sunday 27 December?"); check("Tell me when 20 minutes are over", "timer: 20 minutes", "Should I set a timer for 20 minutes?")
        check("I shouldn't miss the dentist on Friday at 4 PM", "remind: dentist ; Friday 4 PM", "Should I add a reminder, “Dentist”, 4:00 PM on Friday 1 January?")
        check("I want to talk to Amma", "call: Amma", "Should I open the dialer for Amma?"); check("It's too dark here", "torch: on", "Should I turn on the torch?"); check("I can hardly hear you", "volume: up", "Should I turn the volume up?"); check("I feel like watching something on YouTube", "open: YouTube", "Should I open YouTube?")
        check("I need to wake at 5:30 AM and take my medicine at 8 PM", "alarm: 5:30 AM\nremind: take medicine ; 8 PM", "Should I set an alarm for 5:30 AM tomorrow, Sunday 27 December and add a reminder, “Take medicine”, 8:00 PM today?")
        check("பால் தீர்ந்து போச்சு", "add: பால்", "பால்: ஷாப்பிங் லிஸ்டில் சேர்க்கட்டுமா?"); check("அம்மாகிட்ட பேசணும்", "call: அம்மா", "அம்மா: டயலரைத் திறக்கட்டுமா?")
    }

    @Test fun asksForWhatIsMissing() {
        check("Nudge me to pay the electricity bill", "remind: pay the electricity bill", "Reminder: “Pay the electricity bill”. When should I remind you? Say a day and a time."); check("I must get up at 6", "alarm: 6", "6 in the morning or 6 in the evening?")
        // the model makes a half of the day up, which nobody said
        check("I must get up at 6 tomorrow", "alarm: 6 AM tomorrow", "6 in the morning or 6 in the evening?")
    }

    @Test fun looksWithoutAsking() {
        check("Is my evening packed tomorrow?", "calendar: tomorrow", "- 2026-12-27"); check("How busy am I this week?", "calendar: this week", "- 2026-12-26..2026-12-27"); check("When do I have to be at my next appointment?", "calendar: next", "- next"); check("Could I fit in a call at 3 PM today?", "calendar: free at 3 PM today", "- free 243 min")
        check("What was I supposed to buy again?", "list", "- list"); check("Get up at 6 AM tomorrow and what do I have tomorrow?", "alarm: 6 AM tomorrow\ncalendar: tomorrow", "- 2026-12-27\nShould I set an alarm for 6:00 AM tomorrow, Sunday 27 December?")
    }

    @Test fun believesOnlyWhatWasSaid() {
        check("We ran out of milk", "add: bread", null); check("I want to talk to him", "call: Ravi", null); check("It's too dark here", "none", null); check("We ran out of milk", "Sure! I have added milk to your list.", null); check("We ran out of milk", "send: milk", null); check("We ran out of milk", "", null)
        check("We ran out of milk", "add: milk\ncall: Ravi", null); check("I feel like watching something", "open: YouTube", null); check("I want to nap", "timer: 30 minutes", null)
        // a wrong number from the model isn't used: the sentence's own is
        check("I must be up by 6 AM tomorrow", "alarm: 7 AM Monday", "Should I set an alarm for 6:00 AM tomorrow, Sunday 27 December?")
    }

    @Test fun yesAndNo() {
        for (a in listOf("yes", "Yes please.", "ok", "sure, go ahead", "do it", "ஆமா", "சரி, பண்ணு", "yes, do it please")) assertEquals(a, true, Agent.agreed(a)); for (a in listOf("no", "No thanks", "leave it", "வேண்டாம்", "not now")) assertEquals(a, false, Agent.agreed(a)); for (a in listOf("What is I2C?", "yes but at 7", "bread too")) assertNull(a, Agent.agreed(a))
    }

    @Test fun ordinaryQuestionsAreLeftAlone() {
        for (q in listOf("What is an alarm clock?", "How does a timer interrupt work?", "Correct this: remind me call bank", "Translate to Tamil: Call me tomorrow at 5 PM", "Write a message to Ravi that I will be late", "Why is milk white?", "What is the difference between a call and a jump instruction?", "Send Ravi a WhatsApp message", "Delete all my alarms", "How long should I boil eggs?", "device tree என்றால் என்ன", "What is I2C?", "Explain DMA")) assertFalse(q, Agent.mayBe(q))
        for (q in listOf("We ran out of milk", "I must be up by 6 AM tomorrow", "It's too dark here, I need some light", "I can hardly hear you", "பால் தீர்ந்து போச்சு", "How busy am I this week?")) assertTrue(q, Agent.mayBe(q))
    }

    @Test fun twoRequestsInOne() {
        fun parts(q: String) = Jobs.split(q, now, listOf(ListTalk.SHOPPING))
        assertEquals(listOf("Wake me at 6 AM", "Tell me what's on tomorrow"), parts("Wake me at 6 AM and tell me what's on tomorrow")); assertEquals(listOf("Set an alarm for 6 AM", "Set a timer for 10 minutes"), parts("Set an alarm for 6 AM, and set a timer for 10 minutes"))
        assertEquals(listOf("Torch on", "What's on my shopping list?"), parts("Torch on and what's on my shopping list?")); assertEquals(listOf("Add milk to my shopping list", "Remind me to call Ravi at 5 PM"), parts("Add milk to my shopping list and remind me to call Ravi at 5 PM"))
        for (q in listOf("Add milk and eggs to my shopping list", "Remind me to buy milk and call Ravi at 5 PM", "Set an alarm for 6 AM", "Set an alarm for 6 and 7 AM", "What is the time and frequency domain?", "Am I free between 3 and 5?", "Wake me at 6 AM and be happy")) assertNull(q, parts(q))
    }

    @Test fun waitsOverTheLockScreen() {
        listOf(
            "When is the next meeting?", "Am I free at 5 PM?", "What's on this week?", "What's on tomorrow?", "Add milk to the shopping list", "Read the shopping list", "What's on the shopping list?", "Call Amma", "Turn on the torch",
            "Set the volume to 40 percent", "Open the Wi-Fi settings", "ஷாப்பிங் லிஸ்ட்ல பால் சேர்", "அம்மாவுக்கு கால் பண்ணு", "Turn on the torch and add milk to the shopping list",
        ).forEach { assertTrue(it, Jobs.waits(it, now, emptyList())) }
        listOf("What is the capital of France?", "Split 2400 among 5 people", "What is a device tree?", "Who wrote the Thirukkural?", "Tell me a short story about a crow.", "Which command lists the I2C buses?", "What time is it?")
            .forEach { assertFalse(it, Jobs.waits(it, now, emptyList())) }
    }

    @Test fun keepsNotesAndSwitchesTheBrief() {
        check("Our meter reading this month was 4521, keep hold of that", "note: our meter reading this month was 4521", "Should I remember “Our meter reading this month was 4521”?")
        // the model left a word out: then the whole sentence is kept
        check("The blue key isn't the one for the gate, I'll need that", "note: the blue key is the one for the gate", "Should I remember “The blue key isn't the one for the gate, I'll need that”?"); check("Anu does not eat eggs, I might ask later", "note: Anu eat eggs", "Should I remember “Anu does not eat eggs, I might ask later”?")
        check("My door code is 4521, I'll need it some day", "note: my door code is 4521", null); check("குடை ஆபீஸ்ல இருக்கு, அப்புறம் தேடுவேன்", "note: குடை ஆபீஸ்ல இருக்கு", "“குடை ஆபீஸ்ல இருக்கு”: இதை நினைவில் வைக்கட்டுமா?")
        check("Tell me my plans every morning at 7", "brief: on ; 7 AM", "Should I show your day in a notification each day at 7:00 AM?"); check("I want my day read out each morning", "brief: on", "Should I show your day in a notification each day?")
        check("No more morning updates please", "brief: off", "Should I switch the morning brief off?"); check("I like your voice", "brief: on ; 7 AM", null); check("காலை அறிவிப்பை நிறுத்து", "brief: off", "காலைச் சுருக்கத்தை நிறுத்தட்டுமா?")
        // the calendar's rules know these, and no model is asked
        fun each(q: String) = Agent.eachMorning(q, now)?.let { Agent.offer(listOf(it), now) }
        assertEquals("Should I show your day in a notification each day at 7:00 AM?", each("Tell me my plans every morning at 7")); assertEquals("Should I show your day in a notification each day at 6:30 AM?", each("Read my calendar to me daily at 6:30 AM"))
        for (q in listOf("What's on my calendar tomorrow?", "Do I have meetings every Monday?", "Don't tell me my plans every morning", "I run every morning at 6", "Tell me a joke every morning", "Remind me every day at 7 to take my medicine")) assertNull(q, each(q))
        assertEquals("I'll show your day in a notification each day at 7:15 AM. Before that, allow notifications under Settings, Morning brief.", Agent.brief(true, 435, false, true, now, false))
    }
}
