package com.bspblueprint.aihelper

import com.bspblueprint.aihelper.english.Check
import com.bspblueprint.aihelper.english.Kind
import com.bspblueprint.aihelper.english.Practice
import com.bspblueprint.aihelper.english.Practice.Topic
import com.bspblueprint.aihelper.english.Practice.Wish
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class EnglishTest {
    private fun user(t: String, right: String? = null) = Msg("user", t).also { it.right = right }
    private fun thunai(t: String, practice: String? = null) = Msg("assistant", t).also { it.practice = practice }

    @Test fun asksAboutTheLastMessage() {
        for (q in listOf(
            "What was wrong in what I just said?", "Any grammar mistake in my last message?", "Correct my previous sentence", "Is there any grammatical mistake in my previous input?", "What was the grammatical problem with the previous input?",
            "Did I say that correctly?", "Was my last sentence correct?", "Is my English correct?", "what is wrong in my sentence", "Can you correct my last message please", "Correct me", "Check my grammar.", "Did I make any mistakes?", "tell me what was the mistake in my last sentence",
            "Is what I said right?", "What mistake did I make?", "Hey Thunai, what was my mistake in the previous sentence?", "Was that sentence I said correct?", "So what was the issue with my previous sentence?", "how should I say my last sentence correctly",
            "நான் இப்ப சொன்னதுல என்ன தப்பு?", "என் கடைசி வாக்கியத்தில் என்ன பிழை?", "நான் சொன்னது சரியா?", "முந்தைய வாக்கியத்தை திருத்து", "என் English சரியா?", "naan sonnadhula enna thappu",
        )) assertTrue(q, Practice.asksAboutLast(q))
        for (q in listOf(
            "What is wrong with my code?", "What was wrong with the board?", "Correct the time on my phone", "What is the error in this log?", "Is that correct?", "What was wrong?", "Fix the boot problem", "What did I say about the meeting?", "Is it right to use a mutex here?",
            "How do I check my last commit?", "What is the correct command?", "I made a mistake yesterday", "Correct my English: I am having two brothers.", "What was my previous question?", "Did I ask about the alarm?", "போர்டுல என்ன தப்பு", "கடைசி ரயில் எப்போது",
        )) assertFalse(q, Practice.asksAboutLast(q))
        assertTrue(Practice.asksAboutLast("What was wrong?", practising = true)); assertTrue(Practice.asksAboutLast("Why?", practising = true)); assertFalse(Practice.asksAboutLast("Why?"))
    }

    @Test fun findsTheSentenceThatIsNamed() {
        for ((q, s) in listOf(
            "Correct my English: I am having two brothers." to "I am having two brothers.", "Correct this sentence: open the YouTube" to "open the YouTube", "Is this sentence correct? He go to school" to null, "Check my grammar - she don't like coffee" to "she don't like coffee",
            "Please correct this: we was late" to "we was late", "Fix the grammar, he have a car" to "he have a car", "I am having two brothers. Is this sentence correct?" to "I am having two brothers.", "He go to school by bus. Correct this." to "He go to school by bus.",
            "Any mistakes in this sentence: The boards is ready" to "The boards is ready",
            "Make this professional: send me the file fast" to null, "Is this right: a mutex can sleep" to null, "The earth is flat. Is this correct?" to null, "Correct this code: int a = b;" to null, "Say it shorter: I am very tired today" to null, "Translate to Tamil: How are you?" to null,
            "Correct my English" to null, "Fix this: the driver doesn't load" to "the driver doesn't load",
        )) assertEquals(q, s, Practice.named(q))
    }

    @Test fun startsAndEnds() {
        for (q in listOf("Let's practise English", "Lets practice English", "I want to practice my English", "Help me improve my spoken English", "Can we practise English for an interview?", "Start English practice", "English practice", "Teach me English", "I want to learn English", "Let's have a conversation practice in English", "ஆங்கிலம் பேசி பழகலாம்", "இங்கிலீஷ் practice பண்ணலாம்"))
            assertTrue(q, Practice.wantsPractice(q))
        for (q in listOf("How can I improve my English?", "Talk to me in English", "What is good practice in English writing?", "Is it best practice to use devm_kzalloc?", "Remind me to practise English at 9", "I practised English yesterday", "Write an English practice test", "Translate to English: vanakkam", "I don't want to practise English"))
            assertFalse(q, Practice.wantsPractice(q))
        assertEquals(Wish.Start(Topic.Interview.about), Practice.wish("Can we practise English for an interview?", emptyList()))
        assertEquals(Wish.Start("cricket"), Practice.wish("Let's practise English about cricket", emptyList()))
        val asked = listOf(user("Let's practise English"), thunai("Which topic?", Practice.WHICH))
        for ((q, a) in listOf("2" to Topic.Interview.about, "The first one" to Topic.Meeting.about, "a team meeting please" to Topic.Meeting.about, "Daily life" to Topic.Daily.about, "You choose" to Topic.Daily.about, "Let's talk about my favourite food" to "my favourite food", "Cricket" to "cricket"))
            assertEquals(q, Wish.About(a), Practice.wish(q, asked))
        assertEquals(Wish.Talk(Topic.Daily.about), Practice.wish("Today I go to the temple with my family", asked))
        val on = asked + user("3") + thunai("Hi! How was your day?", Topic.Daily.about)
        for (q in listOf("stop practice", "Stop the practice", "OK, let's stop here", "End the session", "That's enough for today", "stop", "bye", "போதும்")) assertEquals(q, Wish.Stop, Practice.wish(q, on))
        // in a practice talk nothing else is done: not an alarm, not an app
        for (q in listOf("Set an alarm for 6 AM", "Open YouTube", "I stopped the car", "I want to stop smoking", "What is ITC current price?")) assertEquals(q, Wish.Talk(Topic.Daily.about), Practice.wish(q, on))
        assertNull(Practice.wish("Set an alarm for 6 AM", on + user("stop") + thunai("Good practice!", Practice.ENDED)))
        assertNull(Practice.wish("stop", emptyList()))
    }

    @Test fun takesTheRightMessage() {
        val chat = listOf(user("I am having two brothers."), thunai("Nice."))
        assertEquals(Wish.Check("I am having two brothers.", null, false, false), Practice.wish("What was wrong in what I just said?", chat))
        assertEquals(Wish.Check("I am having two brothers.", null, true, false), Practice.wish("நான் இப்ப சொன்னதுல என்ன தப்பு?", chat))
        // asked twice: still about the same sentence, and its corrected form is known now
        val twice = listOf(user("I am having two brothers.", "I have two brothers."), thunai("Nice."), user("What was wrong in what I just said?"), thunai("Say: ..."))
        assertEquals(Wish.Check("I am having two brothers.", "I have two brothers.", false, false), Practice.wish("Correct my previous sentence", twice))
        assertEquals(Wish.Check("He go home", null, false, false), Practice.wish("What was my mistake in that sentence?", listOf(user("Correct my English: He go home"), thunai("..."))))
        assertEquals(Wish.Check(null, null, false, false), Practice.wish("Correct my last sentence", emptyList()))
    }

    @Test fun capitalsMarksAndCasualWordsAreNoMistakes() {
        for ((a, b) in listOf(
            "um i think we should start now" to "I think we should start now.", "I'm gonna be late" to "I am going to be late.", "she doesn't know" to "She does not know.", "He's gone home" to "He has gone home.", "we need two more days" to "We need 2 more days.",
            "Kindly send the report by evening." to "Please send the report by evening.", "My cousin brother lives here." to "My cousin lives here.", "Can we prepone the meeting to Tuesday?" to "Can we move the meeting to Tuesday?", "Had a long day at work." to "I had a long day at work.",
            "Could be a loose cable." to "It could be a loose cable.", "She is out of station this week." to "She is out of town this week.", "I will revert to you by tomorrow." to "I will get back to you by tomorrow.",
        )) assertEquals("$a > $b", emptyList<Any>(), Check.fixes(a, b))
    }

    @Test fun namesTheMistake() {
        for ((a, b, k) in listOf(
            Triple("I am having two brothers.", "I have two brothers.", Kind.Ing), Triple("I am not understanding your question.", "I don't understand your question.", Kind.Ing), Triple("I didn't went to the market.", "I didn't go to the market.", Kind.Plain),
            Triple("Yesterday I go to the office.", "Yesterday I went to the office.", Kind.Tense), Triple("Can you give me pen?", "Can you give me a pen?", Kind.Article), Triple("He is good in cricket.", "He is good at cricket.", Kind.Preposition),
            Triple("He go to school by bus.", "He goes to school by bus.", Kind.Agree), Triple("Where you live?", "Where do you live?", Kind.Helper), Triple("Tell me what is the problem.", "Tell me what the problem is.", Kind.Order), Triple("I have three sister.", "I have three sisters.", Kind.Plural),
            Triple("She enjoys to read books.", "She enjoys reading books.", Kind.VerbForm), Triple("This phone is more better.", "This phone is better.", Kind.Comparing), Triple("My father he is a teacher.", "My father is a teacher.", Kind.Twice), Triple("He said me to wait.", "He told me to wait.", Kind.Word),
        )) { val f = Check.fixes(a, b); assertEquals(a, listOf(k), f.map { it.kind }); assertTrue(a, f[0].why.isNotEmpty() && f[0].tamil.isNotEmpty()) }
    }

    @Test fun explains() {
        assertEquals("Say: I have two brothers.\n\n- \u201cam having\u201d should be \u201chave\u201d. With \u201chave\u201d we don't use am, is or are and -ing here.", Practice.explain("I am having two brothers.", "I have two brothers.", false))
        assertEquals("Say: Can you give me a pen?\n\n- Add \u201ca\u201d before \u201cpen\u201d. One thing that can be counted needs \u201ca\u201d before it.", Practice.explain("Can you give me pen?", "Can you give me a pen?", false))
        assertEquals("\u201cI have two brothers.\u201d is correct.", Practice.explain("I have two brothers.", "I have two brothers.", false))
        assertTrue(Practice.explain("I am having two brothers.", "I have two brothers.", true).startsWith("சரியான வாக்கியம்: I have two brothers."))
        // another sentence than the one that was heard
        assertTrue(Practice.explain("The bored loading colonel of light.", "The board loads the kernel at night.", false).contains("Did you mean"))
        assertEquals("I am here.", Practice.corrected("OK", "I am here.")); assertEquals("I am here.", Practice.corrected("OK.", "I am here.")); assertEquals("He goes.", Practice.corrected("\u201cHe goes.\u201d", "He go."))
    }

    @Test fun countsForTheSummary() {
        val chat = listOf(
            user("Let's practise English"), thunai("Which topic?", Practice.WHICH), user("3"), thunai("Hi! How was your day?", Topic.Daily.about),
            user("I bought new phone.", "I bought a new phone."), thunai("Nice!"), user("It is good.", "It is good."), thunai("OK\nGood."), user("What was wrong?"), thunai("..."), user("He go to shop.", "He goes to the shop."), thunai("Yes."),
        )
        val s = Practice.summary(chat)
        assertTrue(s, s.startsWith("Good practice! You said 3 things, and 1 was right.\n\nThis came up most:\n- a, an and the: 2 times"))
        assertTrue(s, "He goes to the shop." in s && "I bought a new phone." in s)
        assertEquals(listOf("Let's practise English.", "Hi! How was your day?", "I bought new phone.", "Nice!", "It is good.", "OK\nGood.", "He go to shop.", "Yes."), Practice.history(chat).map { it.text })
        assertEquals("OK, we can practise another time.", Practice.summary(chat.take(4)))
        assertEquals("Good practice! I found no mistakes in what you said.", Practice.summary(chat.take(4) + user("It is good.", "It is good.")))
        assertEquals(Topic.Daily.about, Practice.of(chat)); assertNull(Practice.of(chat + thunai(s, Practice.ENDED)))
    }
}
