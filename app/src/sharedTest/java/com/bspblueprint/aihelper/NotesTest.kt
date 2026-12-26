package com.bspblueprint.aihelper

import com.bspblueprint.aihelper.notes.NoteDates
import com.bspblueprint.aihelper.notes.NoteDay
import com.bspblueprint.aihelper.notes.NoteKeeper
import com.bspblueprint.aihelper.notes.NoteTalk
import com.bspblueprint.aihelper.notes.NoteTalk.Wish
import com.bspblueprint.aihelper.notes.NoteWords
import com.bspblueprint.aihelper.notes.Remembered
import com.bspblueprint.aihelper.phone.ClockTalk
import com.bspblueprint.aihelper.phone.PhoneNow
import com.bspblueprint.aihelper.phone.TaskTalk
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.time.LocalDate
import java.util.TimeZone

/** What Thunai is asked to remember: which words are kept, which day they mean, and which question finds them. All notes here are made up. Runs on the test phones too, because Android reads some patterns in another way than a computer. */
class NotesTest {
    private val india = TimeZone.getTimeZone("Asia/Kolkata")
    // Saturday, 26 December 2026, 10:56:20 AM in India
    private val now = PhoneNow(1_798_262_780_000, india, false)
    private val today = LocalDate.of(2026, 12, 26)

    private fun <T> all(vararg l: Pair<String, T>, what: (String) -> T) { val wrong = l.mapNotNull { (q, w) -> val g = what(q); if (g == w) null else "$q\n   wanted $w\n   got    $g" }; assertTrue(wrong.joinToString("\n", "${wrong.size} wrong:\n"), wrong.isEmpty()) }

    private fun wish(q: String) = when (val w = NoteTalk.wish(q)) { null -> null; is Wish.Save -> (if (w.toDo) "do " else "") + w.text; Wish.SaveWhat -> "?"; Wish.Secret -> "secret"; is Wish.Forget -> "forget ${w.about}"; Wish.ForgetAll -> "forget all"; Wish.Whether -> "whether"; is Wish.Show -> "show ${w.day}".trim() }

    @Test fun whatIsKept() = all<String?>(
        "Remember that my exam is on Feb 2" to "My exam is on Feb 2", "remember my exam is on Feb 2" to "My exam is on Feb 2", "Please remember this: the spare key is with Ravi." to "The spare key is with Ravi", "Hey Thunai, remember that I parked on level 3" to "I parked on level 3",
        "Note that the sensor's address is 0x48" to "The sensor's address is 0x48", "note down my locker number is 45" to "My locker number is 45", "Make a note that the rent is due on the 5th" to "The rent is due on the 5th", "take a note: buy a gift for Meena" to "Buy a gift for Meena",
        "Keep in mind that Ravi is on leave next week" to "Ravi is on leave next week", "Don't forget that my flight is at 6 AM on Friday" to "My flight is at 6 AM on Friday", "Can you remember that my blood group is O positive?" to "My blood group is O positive", "Could you please remember my seat number is 14B" to "My seat number is 14B",
        "add to my notes: the board needs 12 V" to null, "Add the board needs 12 V to my notes" to "The board needs 12 V", "Save this: serial number 1234 is Kumar's board" to "Serial number 1234 is Kumar's board", "Add a note that the gate opens at 6" to "The gate opens at 6", "Note: the meeting moved to 4 PM" to "The meeting moved to 4 PM",
        "remember to call the bank tomorrow" to "do Call the bank tomorrow", "Don't forget to pay the rent on Monday" to "do Pay the rent on Monday", "Don't let me forget to water the plants" to "do Water the plants", "Remember this" to "?", "Remember that." to "?", "remember this number" to "?", "Note that down" to "?", "My name is Meena, remember it" to "My name is Meena", "The key is with Ravi. Remember that." to "The key is with Ravi", "Save that" to "?", "Remember I need to submit the review by next Friday" to "do I need to submit the review by next Friday", "Make a note" to "?",
        "Remember where I parked: level 3, near the lift" to "Where I parked: level 3, near the lift",
    ) { wish(it) }

    @Test fun whatIsKeptInTamil() = all<String?>(
        "என் பரீட்சை பிப்ரவரி 2 அன்று என்று நினைவில் வை" to "என் பரீட்சை பிப்ரவரி 2 அன்று", "என் exam பிப்ரவரி 2 ஆம் தேதி ஞாபகம் வச்சுக்கோ" to "என் exam பிப்ரவரி 2 ஆம் தேதி", "சாவி ரவி கிட்ட இருக்குன்னு ஞாபகம் வெச்சுக்கோ" to "சாவி ரவி கிட்ட இருக்கு",
        "என் ரத்த வகை O பாசிட்டிவ் என்று குறித்து வை" to "என் ரத்த வகை O பாசிட்டிவ்", "கார் மூன்றாவது மாடியில் இருக்கிறது என்று நினைவில் வைத்துக்கொள்" to "கார் மூன்றாவது மாடியில் இருக்கிறது", "ஞாபகம் வச்சுக்கோ, அம்மா பிறந்தநாள் மார்ச் 5" to "அம்மா பிறந்தநாள் மார்ச் 5",
        "வாடகை 5 ஆம் தேதி note பண்ணிக்கோ" to "வாடகை 5 ஆம் தேதி", "நாளை வங்கிக்கு போன் பண்ண மறக்காதே" to "do நாளை வங்கிக்கு போன் பண்ண", "இதை நினைவில் வை" to "?", "நாளைக்கு அம்மா ஊருக்கு போறாங்க ஞாபகம் வச்சுக்கோ" to "நாளைக்கு அம்மா ஊருக்கு போறாங்க", "நீ என்ன ஞாபகம் வச்சிருக்க" to "show", "என் பரீட்சை எப்போன்னு ஞாபகம் இருக்கா" to null, "நான் என்ன ஞாபகம் வைக்க சொன்னேன்" to "show",
        "நாளை காலை 9 மணிக்கு பால் வாங்க நினைவூட்டு" to null, "காலை ஆறு மணிக்கு அலாரம் வை" to null, "இந்தியாவின் தலைநகரம் எது" to null,
    ) { wish(it) }

    /** These are for the calendar, for the model, or about something else. */
    @Test fun theRestIsLeftAlone() = all<String?>(*listOf(
        "Remind me to call the bank tomorrow at 5 PM", "Set an alarm for 6 AM", "Do you remember me?", "Do you remember my exam date?", "Can you remember my exam date?", "Remember when we talked about DMA?", "Remember how to set the baud rate?", "Remember you are a teacher", "Remember to answer in Tamil",
        "How do I remember the resistor colours?", "How do I learn this, and remember it?", "What should I remember for the interview?", "Note 10 Pro price", "Write down the steps to build a kernel", "Correct this: remember that I has a exam", "Translate to Tamil: Remember that the meeting is tomorrow",
        "Note that I am a beginner. Explain what DMA is.", "Remember that I use Yocto, now write a recipe for hello world", "Forget it, what is a mutex?", "Forget the previous question", "How do I delete a note in Vim?", "Delete the file main.c", "remove the reminder", "Never mind", "How can I forget my worries?", "Clear the cache in Linux",
        "Show my alarms", "What do you know about Linux?", "Read the notes of the kernel release", "Remember the difference between insmod and modprobe?", "Save the file as notes.txt", "Add this PDF to my notes", "Don't forget to explain the reason",
    ).map { it to null }.toTypedArray()) { q -> wish(q) }

    @Test fun showingAndForgetting() = all<String?>(
        "What did I ask you to remember?" to "show", "What do you remember?" to "show", "show my notes" to "show", "What have you remembered so far?" to "show", "Read out all my notes" to "show", "What did I tell you to remember for tomorrow?" to "show tomorrow", "what are my notes" to "show", "Can you remember things?" to "whether", "Do you have a memory?" to "whether", "என் நோட்ஸ் காட்டு" to "show",
        "Forget my exam" to "forget my exam", "Forget about the locker number" to "forget the locker number", "forget that my exam is on Feb 2" to "forget my exam is on Feb 2", "Delete the note about the spare key" to "forget the spare key", "delete my exam note" to "forget my exam", "Forget that" to "forget ", "delete that note" to "forget ", "Forget everything" to "forget all", "Delete all my notes" to "forget all",
        "என் பரீட்சை பற்றி மறந்துவிடு" to "forget என் பரீட்சை", "பரீட்சை குறிப்பை நீக்கு" to "forget பரீட்சை", "எல்லா நோட்ஸையும் அழி" to "forget all",
    ) { wish(it) }

    @Test fun secretsAreNotKept() {
        for (t in listOf(
            "My wifi password is sesame123", "The password for the router is admin", "password admin123 for the board", "My ATM PIN is 4512", "the pin is 4512", "my card pin 4512", "mpin 123456", "My card number is 4111 1111 1111 1111", "4111-1111-1111-1111", "The door code is 4512", "OTP 884512", "the CVV is 123", "The recovery phrase is apple tree moon", "the locker code is 99",
            "என் பாஸ்வேர்ட் sesame123", "என் பின் நம்பர் 4512", "The security code of the gate is 22",
        )) assertTrue(t, NoteTalk.isSecret(t))
        for (t in listOf(
            "My password expires on 5 January", "change my email password tomorrow", "The reset pin is 45", "GPIO pin 1234 is not there", "PIN code of my mother's town is 600096", "my pin code is 600096", "Ravi's phone number is 98765 43210", "The error code is 110", "The country code is 91", "The order number is 1234567890123456", "The locker number is 45",
            "My card expires in May", "the pin 1204 of the chip is the clock",
        )) assertFalse(t, NoteTalk.isSecret(t))
        assertEquals("secret", wish("Remember that my wifi password is sesame123"))
    }

    private fun days(t: String, on: LocalDate = today) = NoteDates.find(t, on).joinToString { (if (it.yearly) "yearly " else "") + it.date + if (it.kind == NoteDay.Kind.Day) "" else " ${it.kind}" }

    @Test fun daysAreWorkedOut() = all(
        "My exam is on Feb 2" to "2027-02-02", "exam on 2nd February" to "2027-02-02", "exam is on February second" to "2027-02-02", "The exam is on the 2nd of February 2028" to "2028-02-02", "Feb 2, 2027 is the exam" to "2027-02-02", "It is on 02/03/2027" to "2027-03-02", "due 2027-03-09" to "2027-03-09",
        "The meeting is tomorrow" to "2026-12-27", "call him the day after tomorrow" to "2026-12-28", "I paid the fee yesterday" to "2026-12-25", "The interview is next Friday" to "2027-01-01", "The interview is on Friday" to "2027-01-01", "Meeting Saturday at 4" to "2027-01-02", "He came last Monday" to "2026-12-21",
        "the parcel comes in 3 days" to "2026-12-29", "The review is in two weeks" to "2027-01-09", "10 days from now the pass ends" to "2027-01-05", "I started 5 days ago" to "2026-12-21", "Ravi is on leave next week" to "2026-12-28 Week", "the lease ends next month" to "2027-01-01 Month", "The trip is in March" to "2027-03-01 Month", "Trip in March 2028" to "2028-03-01 Month",
        "The rent is due on the 5th" to "2027-01-05", "Parents meeting on 9th" to "2027-01-09", "Meet on 3rd floor" to "", "Submit it by the 28th" to "2026-12-28", "Exam on Tuesday, 2 February" to "2027-02-02", "Architect exam on Feb 2 and Developer exam on Feb 9" to "2027-02-02, 2027-02-09", "Mom's birthday is on March 5" to "yearly 2027-03-05", "Meena was born on 12 May 1990" to "yearly 1990-05-12",
        "I paid the insurance on Dec 20" to "2026-12-20", "The car was serviced on 3 November" to "2026-11-03", "the exam moved to Feb 9" to "2027-02-09", "Flight on Dec 26" to "2026-12-26", "the clinic opens on Friday next week" to "2027-01-01",
        // nothing that isn't sure
        "The Friday report is with Ravi" to "", "Every Monday we meet" to "", "The spare key is with Ravi" to "", "I may 2 or 3 times forget" to "", "My 2nd exam was easy" to "", "the bus leaves at 6:30" to "", "He may come" to "", "Room 3, second floor" to "", "The sun sets at 6" to "", "Version 1.2.3 works" to "", "0x48 is the address" to "", "It takes two weeks" to "",
        "என் பரீட்சை பிப்ரவரி 2 அன்று" to "2027-02-02", "பரீட்சை பிப்ரவரி 2ஆம் தேதி" to "2027-02-02", "பரீட்சை பிப்ரவரி இரண்டாம் தேதி" to "", "நாளை கூட்டம்" to "2026-12-27", "நாளை மறுநாள் கூட்டம்" to "2026-12-28", "வெள்ளிக்கிழமை கூட்டம்" to "2027-01-01", "அடுத்த வாரம் ரவி லீவு" to "2026-12-28 Week", "வாடகை 5ஆம் தேதி" to "2027-01-05", "வெள்ளி நகை அம்மாவிடம்" to "", "இன்னும் 3 நாளில் பார்சல் வரும்" to "2026-12-29", "மேலே சாவி இருக்கு" to "",
    ) { days(it) }

    @Test fun wordsMeet() {
        for ((a, b) in listOf("exam" to "exams", "parked" to "park", "exam" to "பரீட்சைக்கு", "exam" to "தேர்வு", "exam" to "எக்ஸாம்", "kavitha" to "கவிதா", "kavitha" to "கவிதாவுக்கு", "insurance" to "இன்சூரன்ஸ்", "passport" to "பாஸ்போர்ட்", "ravi" to "ரவி", "meena" to "மீனா", "key" to "சாவி", "chennai" to "சென்னை", "சாவி" to "சாவியை", "mother" to "amma", "vaccination" to "vaccine", "madurai" to "மதுரைக்கு", "priya" to "பிரியா", "locker" to "லாக்கர்"))
            assertTrue("$a $b", NoteWords.same(a, b) && NoteWords.same(b, a))
        for ((a, b) in listOf("exam" to "example", "car" to "card", "bank" to "பணம்", "ravi" to "river", "kernel" to "சாவி", "internet" to "interview", "meena" to "மனைவி", "bus" to "பாஸ்", "wife" to "wifi", "son" to "sun", "ravi" to "இரவு", "address" to "dress")) assertFalse("$a $b", NoteWords.same(a, b) || NoteWords.same(b, a))
    }

    // ---- the talk ----
    private inner class Chat(var at: PhoneNow = now, val keeper: NoteKeeper = NoteKeeper(Remembered(null))) {
        val said = mutableListOf<Pair<String, String>>()
        fun say(q: String): String? {
            val a = keeper.act(q, at, said.lastOrNull()?.second) ?: keeper.find(q, at) ?: keeper.nothing(q, said.map { it.first }) ?: return null
            a.remind?.let { return "calendar: $it" }
            said += (a.instead ?: q) to a.text
            return a.text
        }
        /** Another chat, with the same notes. */
        fun new(days: Int = 0) = Chat(PhoneNow(at.time + days * 86_400_000L, india, false), keeper)
        val notes get() = keeper.notes.all.map { it.text }
    }

    @Test fun rememberedWeeksLater() {
        val c = Chat()
        assertEquals("I'll remember: “My exam is on Feb 2”. That is Tuesday, 2 February 2027.", c.say("Remember that my exam is on Feb 2"))
        assertEquals("You asked me to remember: “My exam is on Feb 2”. That is Tuesday, 2 February 2027, in 38 days. Saved today.", c.say("When is my exam?"))
        val answer = "You asked me to remember: “My exam is on Feb 2”. That is Tuesday, 2 February 2027, in 17 days. Saved on 26 December 2026."
        for (q in listOf("When is my exam?", "what is my exam date", "Do you remember my exam date?", "How many days are left for my exam?", "Is my exam on Feb 2?", "tell me when my exam is", "What did I tell you about my exam?", "when is the exam", "Can you remember when my exam is?", "Tell me my exam date", "my exam date?")) assertEquals(q, answer, c.new(21).say(q))
        assertTrue(c.new(45).say("When was my exam?")!!.contains("That was Tuesday, 2 February 2027, 7 days ago."))
    }

    @Test fun tomorrowStaysThatDay() {
        val c = Chat()
        assertEquals("I'll remember: “The review meeting is tomorrow”. That is Sunday, 27 December 2026.", c.say("Remember the review meeting is tomorrow"))
        assertEquals("You asked me to remember: “The review meeting is tomorrow”. That was Sunday, 27 December 2026, 20 days ago. Saved on 26 December 2026.", c.new(21).say("When was my review meeting?"))
        // birthdays come again
        c.say("Remember my mother's birthday is on March 5")
        assertTrue(c.new(100).say("When is my mom's birthday?")!!.contains("That is Sunday, 5 March 2028, in 335 days."))
    }

    @Test fun nothingIsMadeUp() {
        val c = Chat(); val none = "I have no note about that, so I won't guess. Say “remember that…” and I'll keep it for the next time."
        for (q in listOf("When is my exam?", "What is my locker number?", "Where did I keep the spare key?", "Do you remember my blood group?", "What did I tell you about Ravi?")) assertEquals(q, none, c.new().say(q))
        assertEquals("You haven't asked me to remember anything yet. Say “remember that…” and I'll keep it.", c.new().say("What did I ask you to remember?"))
        c.say("Remember that my exam is on Feb 2")
        assertEquals(none, c.new().say("When is my dentist appointment?"))
        assertEquals("a key isn't an exam", none, c.new().say("Where did I put the exam key?"))
        // the closest is called that
        assertTrue(c.new().say("When is my physics exam?")!!.startsWith("I have no note that says exactly that. The closest:\n- “My exam is on Feb 2”"))
        c.say("Remember that Ravi's birthday is on 3 January"); assertTrue("not Ravi's", c.new().say("When is my birthday?")!!.startsWith("I have no note that says exactly that. The closest:\n- “Ravi's birthday"))
        assertTrue(c.new().say("When is Ravi's birthday?")!!.startsWith("You asked me to remember"))
        // it was said in this chat, without "remember": the model can read that
        assertNull(c.keeper.nothing("When is my dentist appointment?", listOf("I have a dentist appointment on Monday")))
        assertEquals("அதைப் பற்றி என்னிடம் குறிப்பு எதுவும் இல்லை, அதனால் ஊகித்துச் சொல்ல மாட்டேன்.", c.new().say("என் சாவி எங்கே இருக்கு"))
    }

    private val some = listOf("My exam is on Feb 2", "The I2C address of the sensor is 0x48", "I2C bus 3 has the temperature sensor", "The kernel version on my board is 6.6.30", "My locker number is 45", "The spare key is with Ravi", "Mom's birthday is on March 5", "I parked the car on level 3", "Rent is 12,000 rupees, due on the 5th", "Kavitha's vaccination is on 10 January", "ITC shares: bought 10 at 400", "The board boots from the SD card", "Driver interview with Kumar on Monday", "Gold ring size is 14", "Temperature of the oven: 180 degrees")

    /** Every extra word slows a small phone, and a note about something else would only mislead. */
    @Test fun ordinaryQuestionsGetNoNotes() {
        val c = Chat(); (some + "The Zynq board boots from SD when SW6 is 1110").forEach { c.keeper.notes.add(it, now.time, today) }
        // the file with the daily questions isn't on a phone
        val asked = File("src/test/resources/routes.tsv").takeIf { it.exists() }?.readLines().orEmpty().map { it.split('\t') }.flatMap { it }.filter { it.length > 8 && ' ' in it }
        assertTrue("${asked.size}", asked.isEmpty() || asked.size > 150)
        val more = listOf(
            "What is I2C?", "How do I scan the I2C bus?", "What is the kernel?", "What is a kernel driver?", "How do I debug my kernel driver?", "What is the capital of France?", "Who is the prime minister of India?", "What is the temperature in Chennai?", "When is Diwali?", "1 gram of gold", "ITC share price", "What is ITC current price?", "How do I boot from an SD card?",
            "Which Linux command lists the I2C buses?", "What is the difference between insmod and modprobe?", "How many cores does the Raspberry Pi 5 have?", "Who found the fault?", "What percent of the boards failed?", "Where is Madurai?", "Give me tips for an interview", "What is the time?", "Open YouTube", "இந்தியாவின் தலைநகரம் எது", "device tree என்றால் என்ன", "இன்னைக்கு தங்கம் விலை என்ன", 
            "Write a birthday wish for a friend", "What is a vaccination?", "Why is my sensor not answering?", "What is my IP address?", "When do we use a mutex?", "Where is the error in my code?", "Where is the kernel?", "When is the Olympics?", "Where is the sensor?", "Who is Kumar?", "What is SD boot?", "What's kernel version numbering?", "Do you remember the formula for the area of a circle?", "Can you remember how DMA works?", "What are my options in the kernel for tracing?",
        ) + SelfTest.QUESTIONS.filter { !it.group.startsWith("Rememb") && !it.group.startsWith("Forget") }.map { it.ask }
        val got = (asked + more).distinct().mapNotNull { q -> (c.keeper.act(q, now, null)?.let { "did: ${it.text}" } ?: c.keeper.find(q, now)?.text ?: c.keeper.nothing(q, emptyList())?.text ?: c.keeper.forModel(q, now)?.first)?.let { "$q -> $it" } }
        assertTrue(got.joinToString("\n", "\n"), got.isEmpty())
    }

    @Test fun whatIsAskedIsFound() {
        val c = Chat(); some.forEach { c.keeper.notes.add(it, now.time, today) }
        val wrong = listOf(
            "What is my locker number?" to "Locker number is 45", "Who has the spare key?" to "with Ravi", "Where is my spare key?" to "with Ravi", "Where did I park the car?" to "level 3", "Where did I park?" to "level 3", "Where is the spare key?" to "with Ravi", "சாவி எங்க இருக்கு" to "with Ravi", "When is the exam?" to "Feb 2", "What is the I2C address of the sensor?" to "0x48", "Which kernel version is on my board?" to "6.6.30", "When is Kavitha's vaccination?" to "10 January 2027",
            "How much is my rent?" to "12,000", "When do I need to pay the rent?" to "12,000", "What is my ring size?" to "14", "கவிதாவுக்கு தடுப்பூசி எப்போது" to "vaccination is on 10 January", "என் பரீட்சை எப்போது?" to "My exam is on Feb 2", "என் லாக்கர் நம்பர் என்ன" to "45", "என் சாவி யார் கிட்ட இருக்கு" to "with Ravi", "When is my mother's birthday?" to "March 5",
        ).mapNotNull { (q, w) -> val a = c.keeper.find(q, now)?.text; if (a != null && w.lowercase() in a.lowercase() && "\n" !in a) null else "$q -> $a" }
        assertTrue(wrong.joinToString("\n", "\n"), wrong.isEmpty())
        c.keeper.notes.add("Kumar's phone number is 98765 43210", now.time, today); assertTrue(c.say("What is Kumar's number?")!!.startsWith("You asked me to remember: “Kumar's phone")); assertNull("not Kumar's", c.keeper.find("What is my phone number?", now))
        assertTrue(c.say("What is my exam number?")!!.startsWith("I have no note that says exactly that.")); assertFalse("a number isn't a new date", "older" in c.say("Remember my exam number is 4471")!!)
        // kept in Tamil, asked in English
        c.say("என் ரேஷன் கார்டு அம்மாவிடம் இருக்கிறது என்று நினைவில் வை"); assertTrue(c.say("Who has my ration card?")!!.contains("அம்மாவிடம்"))
        c.say("என் கல்யாண நாள் ஜூன் 12 ஞாபகம் வச்சுக்கோ"); assertTrue(c.say("When is my wedding day?")!!.contains("Saturday, 12 June 2027"))
    }

    @Test fun theModelGetsOnlyWhatIsAskedAbout() {
        val c = Chat(); some.forEach { c.keeper.notes.add(it, now.time, today) }
        val (text, shown) = c.keeper.forModel("How should I prepare for my exam?", now)!!
        assertEquals("\n\n(From my own notes. Use them only if they help: “My exam is on Feb 2” (on Feb 2 is Tuesday, 2 February 2027, in 38 days), saved today.)".replace("(on Feb 2", "(Feb 2"), text)
        assertEquals(listOf("“My exam is on Feb 2”, saved today"), shown)
        assertNull(c.keeper.forModel("How do I debug my kernel driver?", now)); assertNull(c.keeper.forModel("How should one prepare for an exam?", now))
    }

    @Test fun aCorrectionShowsTheOlderNote() {
        val c = Chat(); c.say("Remember that my exam is on Feb 2")
        val n = c.new(3)
        assertEquals("I'll remember: “My exam moved to Feb 9”. That is Tuesday, 9 February 2027. You also have an older note about it: “My exam is on Feb 2”, saved on 26 December 2026. Should I delete the older one?", n.say("Remember my exam moved to Feb 9"))
        assertEquals("Okay, I'll keep them all.", n.say("No"))
        assertEquals("You have 2 notes about this, the newest first:\n1. “My exam moved to Feb 9”; Tuesday, 9 February 2027, in 42 days (saved today)\n2. “My exam is on Feb 2”; Tuesday, 2 February 2027, in 35 days (saved on 26 December 2026)", n.say("When is my exam?"))
        n.say("Remember that my exam is now on Feb 10"); assertEquals("Deleted 2 notes.", n.say("yes, delete them"))
        assertEquals(listOf("My exam is now on Feb 10"), n.notes)
        // the older note's language isn't the new one's
        val t = Chat(); t.say("Remember my bike service is on 15 January"); assertTrue("பழையதை நீக்கட்டுமா" in t.say("என் பைக் சர்வீஸ் ஜனவரி 20 என்று நினைவில் வை")!!)
        assertEquals("I'll remember: “The gate opens at 6”.", t.say("Remember that the gate opens at 6"))
        // another exam isn't a correction
        assertFalse("older" in n.say("Remember the developer exam is on Feb 12")!!)
        assertEquals("I have that already: “The developer exam is on Feb 12”.", n.say("remember the developer exam is on Feb 12"))
    }

    @Test fun nothingIsDeletedWithoutAYes() {
        val c = Chat(); c.say("Remember that my exam is on Feb 2"); c.say("Remember that the spare key is with Ravi"); c.say("Remember that the car key is in the drawer")
        assertEquals("Should I delete this note: “My exam is on Feb 2”? Say yes or no.", c.say("Forget my exam"))
        assertEquals("Okay, I haven't deleted anything.", c.say("no")); assertEquals(3, c.notes.size)
        c.say("Forget my exam"); assertNull("something else was said", c.say("yes but tell me about Linux")); assertNull(c.say("Yes")); assertEquals(3, c.notes.size)
        c.say("Forget my exam"); assertNull("another chat", c.new().say("Yes")); assertEquals(3, c.notes.size)
        assertEquals("Which one should I delete? Say its number, or all, or no.\n1. “The car key is in the drawer”\n2. “The spare key is with Ravi”", c.say("Delete the note about the key"))
        assertEquals("Deleted: “The spare key is with Ravi”.", c.say("the second one"))
        c.say("Forget my exam"); assertEquals("Deleted: “My exam is on Feb 2”.", c.say("Yes, please.")); assertEquals(listOf("The car key is in the drawer"), c.notes)
        assertEquals("I have no note about “my exam”, so there is nothing to delete.", c.say("Forget my exam"))
        // right after it was saved
        c.say("Remember that the gate opens at 6"); assertTrue(c.say("forget that")!!.startsWith("Should I delete this note: “The gate opens at 6”?")); c.say("yes")
        assertNull(c.say("Forget that"))
        c.say("Remember that the gate opens at 7"); assertEquals("Should I delete all 2 notes? They can't be brought back. Say yes or no.", c.say("Forget everything")); assertEquals("Deleted 2 notes.", c.say("Yes")); assertTrue(c.notes.isEmpty())
        c.say("என் பரீட்சை பிப்ரவரி 2 அன்று என்று நினைவில் வை"); assertTrue(c.say("என் பரீட்சை பற்றி மறந்துவிடு")!!.startsWith("இந்தக் குறிப்பை நீக்கட்டுமா")); assertTrue(c.say("ஆமாம்")!!.startsWith("நீக்கிவிட்டேன்")); assertTrue(c.notes.isEmpty())
    }

    /** "Remember to call the bank tomorrow" is kept, and the calendar is offered, because a note is silent. */
    @Test fun whatIsToBeDone() {
        val c = Chat()
        assertEquals("I'll remember: “Call the bank tomorrow”. That is Sunday, 27 December 2026. A note doesn't alert you. Should I also put a reminder in your calendar?", c.say("Remember to call the bank tomorrow"))
        assertEquals("calendar: remind me to call the bank tomorrow", c.say("yes"))
        assertTrue(ClockTalk.step("remind me to call the bank tomorrow", now).toString(), (ClockTalk.step("remind me to call the bank tomorrow", now) as ClockTalk.Step.Ask).text == "At what time should I remind you?")
        c.say("Remember I need to submit the review by next Friday"); assertEquals("calendar: remind me to submit the review by next Friday", c.say("Yes"))
        assertEquals("I'll remember: “Buy milk”.", c.say("Remember to buy milk"))
        c.say("நாளை வங்கிக்கு போன் பண்ண மறக்காதே"); assertEquals("calendar: நாளை வங்கிக்கு போன் பண்ண நினைவூட்டு", c.say("சரி")); assertNotNull(TaskTalk.wish("நாளை வங்கிக்கு போன் பண்ண நினைவூட்டு", now))
        assertEquals(listOf("நாளை வங்கிக்கு போன் பண்ண", "Buy milk", "I need to submit the review by next Friday", "Call the bank tomorrow"), c.notes)
    }

    @Test fun secretsLeaveTheChatToo() {
        val c = Chat()
        assertTrue(c.say("Remember that my ATM PIN is 4512")!!.startsWith("I don't keep passwords, PINs, card numbers or secret codes")); assertTrue(c.notes.isEmpty()); assertFalse(c.said.any { "4512" in it.first + it.second })
        assertEquals("What should I remember? Say it in one sentence.", c.say("Remember this")); assertTrue(c.say("My wifi password is sesame123")!!.startsWith("I don't keep")); assertFalse(c.said.any { "sesame123" in it.first })
        c.say("Remember this"); assertEquals("I'll remember: “The spare key is with Ravi”.", c.say("the spare key is with Ravi"))
        assertTrue(c.say("Remember that " + "very ".repeat(120) + "long")!!.startsWith("That is too long for a note"))
    }

    @Test fun showsThem() {
        val c = Chat(); some.take(6).forEach { c.keeper.notes.add(it, now.time, today) }; c.keeper.notes.add("The review is tomorrow", now.time, today)
        val l = c.say("What did I ask you to remember?")!!.lines(); assertEquals("You asked me to remember 7 things. The newest 5:", l[0]); assertEquals("1. “The review is tomorrow”; Sunday, 27 December 2026, tomorrow (saved today)", l[1]); assertEquals(7, l.size)
        assertEquals("You asked me to remember one thing for that day:\n1. “The review is tomorrow”; Sunday, 27 December 2026, tomorrow (saved today)", c.say("What did I ask you to remember for tomorrow?"))
        assertTrue(c.say("என் நோட்ஸ் காட்டு")!!.startsWith("7 குறிப்புகள் உள்ளன"))
    }

    @Test fun staysInItsFile() {
        val f = File.createTempFile("remembered", ".json").also { it.delete() }
        val a = Remembered(f); a.add("My exam is on Feb 2", now.time, today); a.add("Mom's birthday is on March 5", now.time, today); a.add("Ravi is on leave next week", now.time, today); a.add("கூட்டம் நாளை", now.time, today)
        val b = Remembered(f); assertEquals("after a restart", a.all, b.all); assertEquals(4, b.all.size)
        // a corrected note keeps the day that it named
        b.change(4, "கூட்டம் நாளை 5 மணிக்கு", today.plusDays(9)); assertEquals(LocalDate.of(2026, 12, 27), b.all[0].days.single().date)
        b.change(1, "My exam is on Feb 9", today.plusDays(9)); assertEquals(LocalDate.of(2027, 2, 9), b.all[3].days.single().date)
        b.delete(listOf(2)); assertEquals(b.all, Remembered(f).all); assertEquals(3, b.all.size); assertFalse("birthday" in f.readText())
        // a file that can't be read isn't overwritten
        f.writeText("{broken"); val c = Remembered(f); assertTrue(c.all.isEmpty()); c.add("New", now.time, today); assertEquals("{broken", File(f.path + ".unreadable").readText())
        f.delete(); File(f.path + ".unreadable").delete()
    }
}
