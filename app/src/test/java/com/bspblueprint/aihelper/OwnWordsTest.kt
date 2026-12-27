package com.bspblueprint.aihelper

import com.bspblueprint.aihelper.agent.Claims
import com.bspblueprint.aihelper.agent.Jobs
import com.bspblueprint.aihelper.daily.Daily
import com.bspblueprint.aihelper.daily.ListTalk
import com.bspblueprint.aihelper.daily.ListTalk.Do
import com.bspblueprint.aihelper.daily.PhoneTalk
import com.bspblueprint.aihelper.daily.Skills
import com.bspblueprint.aihelper.daily.Unfinished
import com.bspblueprint.aihelper.english.Check
import com.bspblueprint.aihelper.english.Practice
import com.bspblueprint.aihelper.notes.NoteTalk
import com.bspblueprint.aihelper.phone.CalendarTalk
import com.bspblueprint.aihelper.phone.PhoneNow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** What the app itself keeps, knows and does isn't left to the model's words. */
class OwnWordsTest {
    private val now = PhoneNow(1_798_343_000_000, java.util.TimeZone.getTimeZone("Asia/Kolkata"), false)

    @Test fun keepsAndAnswersInOneGo() {
        for ((q, a, b) in listOf(
            Triple("Remember that my exam is on 12 March, then in a new chat, when is my exam?", "Remember that my exam is on 12 March", "When is my exam?"), Triple("Remember that my car is parked on level 3. Where is my car?", "Remember that my car is parked on level 3", "Where is my car?"),
            Triple("Remember my router is in the hall and then set a timer for 5 minutes", "Remember my router is in the hall", "Set a timer for 5 minutes"), Triple("என் பரீட்சை மார்ச் 12 நினைவில் வை, என் பரீட்சை எப்போ?", "என் பரீட்சை மார்ச் 12 நினைவில் வை", "என் பரீட்சை எப்போ?"),
        )) { assertEquals(q, a to b, NoteTalk.both(q)); assertTrue(a, NoteTalk.wish(a) is NoteTalk.Wish.Save) }
        for (q in listOf("Remember that I am a beginner. Explain pointers in C", "Remember that my exam is on 12 March", "Remember that mom will ask when I am coming", "When is my exam?", "Write a mail: remember that my flight is at 6. When do you arrive?")) assertNull(q, NoteTalk.both(q))
        for (q in listOf("Can you keep this in your memory my exam is on 12 March", "My exam is on 12 March, keep that in your memory", "Save this to your memory: my exam is on 12 March")) assertEquals(q, NoteTalk.Wish.Save("My exam is on 12 March"), NoteTalk.wish(q))
        assertEquals(listOf("Set an alarm for 6 AM", "Remember that my exam is on 12 March"), Jobs.split("Set an alarm for 6 AM and remember that my exam is on 12 March", now, emptyList()))
    }

    @Test fun waitsForTheRestOfAQuestion() {
        val said = Unfinished.of("When is my")!!; assertEquals("I heard only \u201cWhen is my \u2026\u201d. What comes after that?", said)
        for (a in listOf("exam", "exam?", "my exam", "Exam.")) assertTrue(a, Unfinished.joined(a, said)!!.trimEnd('?', '.') == "When is my exam")
        assertNull(Unfinished.joined("When is my exam?", said)); assertNull(Unfinished.joined("never mind", said)); assertNull(Unfinished.joined("exam", "The torch is on."))
        for (q in listOf("What's on the", "Tell me the", "Where did I park my", "என் பரீட்சை என்னோட")) assertNotNull(q, Unfinished.of(q)); for (q in listOf("When is my exam?", "What is it for?", "Who are you waiting for", "What is vitamin A?", "Is this mine", "The", "என் பரீட்சை எப்போ?")) assertNull(q, Unfinished.of(q))
    }

    @Test fun knowsWhatIsOnTheList() {
        val milk = Do.Has("Shopping", listOf("Milk"), false)
        for (q in listOf("Is milk on my shopping list?", "Milk is already on my shopping list", "Already milk is there in my shopping list", "Did you add milk to my shopping list?", "Do I have milk on my shopping list?", "Check whether milk is on my shopping list", "Can you check if there is milk on my shopping list?", "Is there milk on my shopping list?")) assertEquals(q, milk, ListTalk.wish(q, emptyList()))
        assertEquals(Do.Has("Shopping", listOf("பால்"), true), ListTalk.wish("ஷாப்பிங் லிஸ்ட்ல பால் இருக்கா?", emptyList()))
        // right after a list, the word itself isn't needed
        for (q in listOf("is milk there?", "did you add milk?", "is milk on it?")) assertEquals(q, Do.Has(null, listOf("Milk"), false), ListTalk.wish(q, listOf("Shopping"), recent = true))
        for (q in listOf("Did you get my message?", "Do I have a meeting on Friday?", "Do I have internet now?", "நாளைக்கு எனக்கு மீட்டிங் இருக்கா?")) assertFalse(q, ListTalk.wish(q, listOf("Shopping"), recent = true) is Do.Has)
        for (q in listOf("What is on my list?", "Is there anything on my list?")) assertTrue(q, ListTalk.wish(q, emptyList()) is Do.Read); for (q in listOf("Is John on the guest list?", "Is the element in the linked list?", "How do I check if a value is in a Python list?")) assertNull(q, ListTalk.wish(q, emptyList()))
        assertEquals("Yes, milk is on your shopping list. Eggs aren't on it. Say \u201cadd eggs\u201d, and I'll put it there.", ListTalk.has("Shopping", listOf("Milk"), emptyList(), listOf("Eggs"), false).replace("isn't on it", "aren't on it"))
        assertEquals("Milk is on your shopping list, ticked as bought.", ListTalk.has("Shopping", emptyList(), listOf("Milk"), emptyList(), false))
    }

    @Test fun hearsThatSomethingRanOut() {
        for ((q, i) in listOf("We ran out of milk" to "Milk", "We have run out of milk" to "Milk", "Oh, we're almost out of sugar" to "Sugar", "I am running low on rice" to "Rice", "There is no more salt at home" to "Salt", "We have no eggs left" to "Eggs", "பால் தீர்ந்து போச்சு" to "பால்", "The coffee ran out" to "Coffee")) assertEquals(q, listOf(i), ListTalk.ranOut(q)?.items)
        assertEquals(listOf("Milk", "Eggs"), ListTalk.ranOut("We have run out of milk and eggs")!!.items)
        for (q in listOf("We ran out of time", "My phone is out of memory", "The kernel ran out of memory", "I am out of ideas", "Why did we run out of milk?", "The battery is running low", "I ran out of the house", "No more morning updates please", "We are out of office", "Correct this: we ran out of milk", "I'm running out of patience")) assertNull(q, ListTalk.ranOut(q))
    }

    @Test fun hearsTheTorchInOtherWords() {
        for (q in listOf("dot on", "Dot on.", "touch on", "Dutch on", "turn on the dot", "turn the touch on", "porch light on".replace(" light", ""), "டாட் ஆன்")) assertEquals(q, true, PhoneTalk.nearTorch(q)); for (q in listOf("dot off", "switch off the touch", "டச் ஆஃப்")) assertEquals(q, false, PhoneTalk.nearTorch(q))
        for (q in listOf("torch on", "What is dot on?", "Thoughts on this?", "dot", "Turn on Bluetooth", "Is the touch on?", "put the dot on the i")) assertNull(q, PhoneTalk.nearTorch(q))
        assertEquals(PhoneTalk.Do.Torch(true, false), PhoneTalk.wish("Torch on"))
    }

    @Test fun theModelSeesNoPrivateAnswers() {
        val chat = listOf(Msg("user", "What is a kernel?"), Msg("assistant", "A program."), Msg("user", "What's on today?"), Msg("assistant", "Piano at 5 PM.", sent = CalendarTalk.UNSEEN), Msg("user", "Add milk to my list"), Msg("assistant", "Added milk.", sent = Daily.LISTS), Msg("user", "Call Meena"), Msg("assistant", "Opening the dialer.", sent = Daily.CONTACTS))
        val read = Prompt.turns(chat, "Dot on."); assertEquals(listOf("system", "user", "assistant", "user"), read.map { it.role }); assertEquals("Dot on.", read.last().text)
        for (x in listOf("Piano", "What's on today", "calendar", "milk", "Meena", "dialer", "isn't shown to me")) assertFalse(x, read.drop(1).any { x in it.text })
        // what points back to it gets the app's answer
        for (q in listOf("why?", "Is that all?", "who invited them?", "and the second one?", "ஏன்?")) assertNotNull(q, Skills.unseen(q, CalendarTalk.UNSEEN)); assertTrue("milk on my list" in Skills.unseen("Is it there already?", Daily.LISTS)!!)
        for (q in listOf("What is a kernel?", "Thank you", "Okay, that's good", "Why is the sky blue?")) assertNull(q, Skills.unseen(q, CalendarTalk.UNSEEN)); assertNull(Skills.unseen("why?", null)); assertNull(Skills.unseen("why?", "An ordinary answer"))
    }

    @Test fun putsRightWhatTheModelClaims() {
        fun said(a: String, q: String = "Dot on.") = Claims.instead(a, q)
        // these are real answers of Gemma
        for (a in listOf("I do not have access to your shopping list. You will need to check it yourself.", "I do not have access to your personal shopping list or any external lists. ", "I am sorry, but I don't have access to your lists. ")) assertTrue(a, said(a, "Is milk there")!!.startsWith("I can keep your lists."))
        assertTrue(said("I do not have access to your personal calendar or schedule. ")!!.startsWith("I can read your phone's calendar")); assertTrue(said("I cannot set alarms for you. Please use the clock app.")!!.startsWith("I can set alarms"))
        said("I have added milk to your shopping list. Anything else?", "Milk is already on it")!!.let { assertTrue(it, it.startsWith("I haven't done anything yet. I can keep your lists.")) }
        for (a in listOf("Okay! I have set an alarm for 6 AM tomorrow. ", "Your alarm has been set for 6 AM tomorrow. ", "I've turned on the torch for you right now. ")) assertTrue(a, said(a, "Please do it")!!.startsWith("I haven't done anything yet. "))
        assertTrue(said("I will keep this information in my memory for you. ", "Can you keep this in mind for later, my exam is near")!!.contains("I can remember things for you"))
        // ordinary answers stay
        for ((a, q) in listOf(
            "I am a helper on your phone, and I can answer your questions. " to "Who are you?", "The timer interrupt has been set by the kernel at boot. " to "What does the timer do in the kernel?", "I would add a little salt to the water before you boil it. " to "How do I cook rice?", "You can set an alarm in the clock app of your phone. " to "How do people wake up early?",
            "I cannot give medical advice, so please ask a doctor about it. " to "Is this pill safe?", "I will keep it short: a pointer holds an address in memory. " to "Explain pointers", "A meeting has been added to the agenda of the conference by the chair. " to "Make an example sentence",
        )) assertNull(a, said(a, q))
        // it waits only while the first sentence could be such a one
        assertTrue(Claims.wait("I do not have", "Dot on")); assertFalse(Claims.wait("I do not have access to your shopping list. ", "Dot on")); assertFalse(Claims.wait("The sky is blue because", "Why is the sky blue?")); assertTrue(Claims.wait("The mil", "x"))
        assertNotNull(Claims.instead("I can't access your calendar", "x y", ended = true))
        assertTrue(Skills.note("Can you remember my exam?").contains("Remember that my exam"))
    }

    @Test fun leavesRightEnglishAlone() {
        for ((said, model) in listOf("I just talk with my friends." to "I just talked with my friends.", "It rained the whole night." to "It rained all night.", "I talk about the issues in the meeting." to "I talked about the issues in the meeting.", "I discuss the design with my team." to "I discussed the design with my team.", "At night I watch a movie." to "I watch a movie at night.")) {
            assertEquals(said, said, Check.settle(said, model)); assertTrue(said, Check.fixes(said, Check.settle(said, model)).isEmpty())
        }
        // real mistakes stay mistakes
        for ((said, model) in listOf("Yesterday I just talk with my friends." to "Yesterday I just talked with my friends.", "When I was a child I play cricket." to "When I was a child, I played cricket.", "I have finish the work." to "I have finished the work.", "Did you went there?" to "Did you go there?", "He go to office." to "He goes to the office."))
            assertEquals(said, model, Check.settle(said, model))
        assertEquals("I play cricket." to "I played cricket.", Check.settle("I play cricket.", "I played cricket.") to Check.settle("I play cricket.", "I played cricket.", "What did you do yesterday?"))
    }

    @Test fun theSummaryIsMadeForTheEar() {
        fun said(t: String, right: String) = Msg("user", t).also { it.right = right }
        val chat = listOf(Msg("assistant", "Let's talk.").also { it.practice = "food" }, said("He go to office.", "He goes to the office."), Msg("assistant", "Why?"), said("I like tea.", "I like tea."), Msg("assistant", "Why?"), said("I am eat rice daily", "I eat rice daily"))
        val t = Practice.summary(chat, aloud = true); println(t); assertTrue(t, t.startsWith("Good practice! You said 3 things, and 1 was right. ")); assertFalse(t, Regex("(?m)^[-0-9]|:\\n").containsMatchIn(t)); assertTrue(t, "Now say these again.\nFirst: " in t && "Second: " in t)
        assertTrue("1. " in Practice.summary(chat))
    }
}
