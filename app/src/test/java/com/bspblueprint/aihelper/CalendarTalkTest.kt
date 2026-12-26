package com.bspblueprint.aihelper

import com.bspblueprint.aihelper.phone.CalendarTalk
import com.bspblueprint.aihelper.phone.CalendarTalk.Ask
import com.bspblueprint.aihelper.phone.PhoneNow
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.util.TimeZone

class CalendarTalkTest {
    // Saturday, 26 December 2026, 10:56 AM in India
    private val now = PhoneNow(1_798_262_780_000, TimeZone.getTimeZone("Asia/Kolkata"), false)

    /** "0" for today, "1" for tomorrow, "other" for more than a day, null for the model. */
    private fun ask(q: String, after: Boolean = false) = when (val a = CalendarTalk.asks(q, now, after)) { null -> null; is Ask.NotOneDay -> "other"; is Ask.OnDay -> "${a.day.toEpochDay() - LocalDate.of(2026, 12, 26).toEpochDay()}" + if (a.tamil) " ta" else "" }
    private fun all(vararg l: Pair<String, String?>, after: Boolean = false) { val wrong = l.mapNotNull { (q, w) -> val g = ask(q, after); if (g == w) null else "$q\n   wanted $w\n   got    $g" }; assertTrue(wrong.joinToString("\n", "${wrong.size} wrong:\n"), wrong.isEmpty()) }

    @Test fun oneDay() = all(
        "What's my day?" to "0", "What's on tomorrow" to "1", "Tell me what's on tomorrow" to "1", "can you tell me what is on today" to "0", "tell me if I have any meetings tomorrow" to "1", "Tell me if I am free tomorrow" to "1", "what is my day" to "0", "How's my day looking?" to "0", "How does my day look?" to "0", "What does my day look like" to "0", "how does tomorrow look" to "1", "Tell me about my day" to "0", "what's my day tomorrow?" to "1",
        "What's on my calendar today?" to "0", "What\u2019s on my calendar today" to "0", "what is on my calendar" to "0", "What's on my calendar tomorrow?" to "1", "What's on my calendar on Friday?" to "6", "what is in my calendar on 28 December" to "2", "show my calendar for today" to "0",
        "Read out my calendar" to "0", "read my schedule for tomorrow please" to "1", "What is my schedule for today?" to "0", "What's today's schedule?" to "0", "Today's schedule" to "0", "todays agenda" to "0", "my agenda" to "0", "Tomorrow's meetings" to "1",
        "Do I have any meetings today?" to "0", "do I have a meeting tomorrow" to "1", "Do I have anything on Monday?" to "2", "What do I have today?" to "0", "what do i have tomorrow morning" to "1", "Any meetings today?" to "0", "Are there any events in my calendar today?" to "0", "do I have a meeting at 3 PM tomorrow" to "1",
        "What's the plan for today?" to "0", "what are the plan for today" to "0", "what are my tasks today" to "0", "what are my reminders for tomorrow" to "1", "Am I free tomorrow?" to "1", "am I busy on Sunday" to "1", "Is anything scheduled for today?" to "0", "What's on today?" to "0",
        "Give me my morning brief" to "0", "morning brief" to "0", "brief me on my day" to "0", "Hey Thunai, what's my day?" to "0", "good morning, what's on my calendar today" to "0", "What is there in my calendar the day after tomorrow" to "2", "how many meetings do I have today" to "0", "what's on my calender today" to "0",
    )

    @Test fun inTamil() = all(
        "இன்னைக்கு என் நாள் எப்படி இருக்கு?" to "0 ta", "என் நாள் எப்படி இருக்கு" to "0 ta", "இன்றைய நாள் எப்படி இருக்கு" to "0 ta", "இன்று என் காலண்டரில் என்ன இருக்கிறது?" to "0 ta", "நாளைக்கு என் காலண்டரில் என்ன இருக்கு" to "1 ta", "இன்னைக்கு என்ன மீட்டிங் இருக்கு" to "0 ta",
        "நாளைக்கு எனக்கு மீட்டிங் இருக்கா?" to "1 ta", "இன்றைய நிகழ்ச்சிகள் என்ன" to "0 ta", "இன்று என்ன நிகழ்வுகள் உள்ளன" to "0 ta", "எனக்கு நாளைக்கு என்ன இருக்கு" to "1 ta", "இன்னைக்கு என்ன பிளான்" to "0 ta", "இன்னைக்கு என்ன வேலை இருக்கு" to "0 ta", "நாளை நான் ஃப்ரீயா" to "1 ta",
        "calendar ல இன்னைக்கு என்ன இருக்கு" to "0 ta", "என் calendar படி" to "0 ta", "வெள்ளிக்கிழமை என்ன மீட்டிங் இருக்கு" to "6 ta", "innaiku enna meeting irukku" to "0", "en calendar la enna iruku" to "0", "இன்று என் நாள் எப்படி இருக்கு?" to "0 ta", "naalaiku enaku enna irukku" to "1",
    )

    /** One day at a time, and nothing made up. */
    @Test fun moreThanADay() = all(
        "What's on my calendar this week?" to "other", "my meetings next week" to "other", "When is my next meeting?" to "other", "what is my next event" to "other", "What did I have on my calendar yesterday?" to "other", "Do I have meetings every Monday?" to "other", "When is my appointment with the dentist?" to "other",
        "Where is my meeting with Priya?" to "other", "இந்த வாரம் என்ன மீட்டிங் இருக்கு" to "other",
    )

    @Test fun afterwards() {
        all("and tomorrow?" to "1", "What about Friday?" to "6", "Tomorrow" to "1", "and on 28 December" to "2", "நாளைக்கு?" to "1 ta", "who is Priya" to null, "and in winter?" to null, "thanks" to null, after = true)
        all("and tomorrow?" to null, "What about Friday?" to null, "நாளைக்கு?" to null)
    }

    /** These belong to the clock, the weather, the web or the model. */
    @Test fun otherQuestions() = all(
        "What is today?" to null, "what day is it today" to null, "What's the date tomorrow" to null, "what is the time" to null, "இன்னைக்கு என்ன நாள்" to null, "இன்னைக்கு என்ன தேதி" to null, "இப்போ மணி என்ன" to null, "What's the weather today" to null, "how is the weather tomorrow" to null, "How is the market today?" to null,
        "What are the events in Chennai today?" to null, "today's news" to null, "What is a calendar?" to null, "How do I share my calendar?" to null, "How do I add an event to my calendar?" to null, "What is a kernel event?" to null, "how does the Linux scheduler schedule tasks" to null, "What is a tasklet" to null,
        "how do I plan my day better" to null, "Write a mail about my meeting tomorrow" to null, "Correct this: I am having meeting today" to null, "Translate to Tamil: The meeting is at 10 AM tomorrow." to null, "Remind me about the meeting tomorrow at 9" to null, "add a meeting to my calendar tomorrow at 5 PM" to null, "Put the eye test on my calendar for Friday" to null,
        "what is on /dev/i2c-1" to null, "I have a meeting today, how do I start it?" to null, "What should I say in my meeting?" to null, "open calendar" to null, "What is epoll and how do I handle events" to null, "i have a fever today" to null, "what do i have to do to boot from sd card" to null, "Explain the event loop" to null,
        "Is the gold rate low today?" to null, "What is my name" to null, "Is ITC a good buy today" to null, "I want to invest 25,000 rupees today" to null, "what's my plan for investing" to null, "What is happening today" to null, "which i2c devices do I have" to null, "Delete my meeting tomorrow" to null, "What is ITC current price?" to null, "என் பெயர் என்ன" to null,
        "இன்னைக்கு தங்கம் விலை என்ன" to null, "நாளைக்கு மழை வருமா" to null, "Set an alarm for tomorrow 6 AM" to null, "Do I have enough storage" to null, "do i have internet today" to null, "what is the schedule of the IPL today" to null,
    )

    /** What Thunai is asked to remember, and what it kept, isn't the calendar, and the other way round. */
    @Test fun besideNotes() {
        all("Remember that my exam is on 2 February" to null, "What did I ask you to remember?" to null, "What did I ask you to remember for tomorrow?" to null, "Show my notes for today" to null, "Forget my meeting" to null, "When is my exam?" to null, "என் பரீட்சை எப்போது" to null, "மீட்டிங் நாளைக்கு என்று நினைவில் வை" to null)
        for (q in listOf("What's my day?", "What's on my calendar tomorrow?", "Tell me about my day", "Do I have a meeting on Friday?", "Read out my calendar", "brief me on my day", "இன்னைக்கு என் நாள் எப்படி இருக்கு?", "இன்று என் காலண்டரில் என்ன இருக்கிறது?")) assertTrue(q, com.bspblueprint.aihelper.notes.NoteTalk.wish(q) == null)
    }
}
