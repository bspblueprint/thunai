package com.bspblueprint.aihelper

import com.bspblueprint.aihelper.daily.DayTalk
import com.bspblueprint.aihelper.phone.DayEvent
import com.bspblueprint.aihelper.phone.DayRead
import com.bspblueprint.aihelper.phone.PhoneNow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneOffset
import java.util.TimeZone

class DayTalkTest {
    private val india = TimeZone.getTimeZone("Asia/Kolkata"); private val zone = india.toZoneId()
    private fun at(day: Int, h: Int, m: Int = 0) = LocalDate.of(2026, 12, 1).plusDays(day - 1L).atTime(h, m).atZone(zone).toInstant().toEpochMilli()
    // Monday, 28 December 2026, 10:00 AM
    private val now = PhoneNow(at(28, 10), india, false)
    private fun e(title: String, day: Int, h: Int, m: Int, minutes: Int = 60, place: String = "", declined: Boolean = false) = DayEvent(title, at(day, h, m), at(day, h, m) + minutes * 60_000L, place = place, declined = declined)
    private fun whole(title: String, day: Int, days: Int = 1) = LocalDate.of(2026, 12, 1).plusDays(day - 1L).let { DayEvent(title, it.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(), it.plusDays(days.toLong()).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(), allDay = true) }
    private val all = listOf(e("Team meeting", 28, 16, 30), e("Piano", 28, 17, 0, declined = true), e("Eye test", 29, 9, 0, place = "City Hospital"), whole("Book fair", 30, 2), e("Lunch", 30, 13, 0), e("Trip", 36, 8, 0))

    private fun told(q: String, at: PhoneNow = now, events: List<DayEvent> = all, after: Boolean = false, said: String? = null) = DayTalk.asks(q, at, after, said)?.let { DayTalk.say(DayRead.Events(events), it, at) }
    private fun same(want: String?, vararg q: String) = assertEquals("", q.filter { told(it) != want }.joinToString("\n") { "$it -> ${told(it)}" })

    @Test fun next() {
        same("Next: Team meeting, today, at 4:30 PM.", "What's next?", "what is my next meeting?", "When's my next appointment", "What do I have next?", "Hey Thunai, what's coming up today?", "do I have anything coming up?", "What's next on my calendar?")
        assertEquals("Now, until 5:30 PM: Team meeting.\nNext: Eye test, tomorrow, Tuesday 29 December, at 9:00 AM, at City Hospital.", told("What's next?", now.copy(time = at(28, 17))))
        assertEquals("Next: Book fair, tomorrow, Wednesday 30 December, all day.\nThen: Lunch, tomorrow, Wednesday 30 December, at 1:00 PM.", told("What's next?", now.copy(time = at(29, 12))))
        assertEquals("Nothing is in your calendar for the next 14 days.", told("What's next?", events = emptyList()))
        assertEquals("அடுத்தது: Team meeting, இன்று, மாலை 4:30 மணிக்கு.", told("அடுத்த மீட்டிங் எப்போ?")); assertEquals("அடுத்தது: Team meeting, இன்று, மாலை 4:30 மணிக்கு.", told("அடுத்து எனக்கு என்ன இருக்கு"))
        // the model is in the middle of something
        assertEquals(null, told("What's next?", said = "1. Connect the board.\n2. Open the terminal.")); assertEquals(null, told("what's next in the boot process?"))
    }

    @Test fun aWeek() {
        val week = "You have 4 events from today to Sunday 3 January.\nToday: 4:30 PM Team meeting.\nTuesday 29 December: 9:00 AM Eye test.\nWednesday 30 December: all day Book fair, 1:00 PM Lunch."
        same(week, "What's on this week?", "What do I have this week?", "How does my week look?", "What's my week like?", "what's on my calendar this week", "Do I have any meetings this week?", "what is on for this week")
        same("You have 1 event from Monday 4 January to Sunday 10 January.\nTuesday 5 January: 8:00 AM Trip.", "What's on next week?", "what do I have next week", "any meetings next week on my calendar?")
        same("Your calendar is free from Saturday 2 January to Sunday 3 January.", "What's on this weekend?", "am I free this weekend?")
        assertTrue(told("இந்த வாரம் எனக்கு என்ன இருக்கு?")!!.startsWith("இன்று முதல் ஞாயிற்றுக்கிழமை, ஜனவரி 3 வரை, உங்கள் காலண்டரில் 4 நிகழ்வுகள் உள்ளன.")); assertTrue(told("அடுத்த வாரம் என்ன மீட்டிங் இருக்கு")!!.contains("Trip"))
        assertTrue(told("and next week?", after = true)!!.contains("Trip"))
        // on a Sunday it is the week that comes
        assertTrue(told("What's on this week?", now.copy(time = at(27, 10)))!!.startsWith("You have 4 events from today to Sunday 3 January."))
        for (q in listOf("What's on this week in Chennai?", "What happened this week?", "What's new in Linux this week?", "How do I plan my week?", "What should I study this week?")) assertEquals(q, null, told(q))
    }

    @Test fun free() {
        same("You are not free at 5:00 PM today.\nTeam meeting, 4:30 PM to 5:30 PM.", "Am I free at 5?", "am I free at 5 PM today", "Am I busy at 5?", "Do I have anything at 5?", "Are we available at 5 pm?", "Do I have a meeting at 5 o'clock?", "tell me if I am free at 5")
        same("You are free at 3:00 PM today.\nAfter that comes Team meeting, at 4:30 PM.", "Am I free at 3?", "am i free today at 3 pm")
        same("You are not free at 9:00 AM tomorrow, Tuesday 29 December.\nEye test, 9:00 AM to 10:00 AM.", "Am I free tomorrow at 9?", "am I free at 9 tomorrow morning?")
        same("You are free from 12:00 PM to 5:00 PM tomorrow, Tuesday 29 December.", "Am I free tomorrow afternoon?")
        same("You are not free from 3:00 PM to 5:00 PM today.\nTeam meeting, 4:30 PM to 5:30 PM.", "Am I free between 3 and 5?", "am I free from 3 to 5 PM today?")
        same("You are free from 6:00 PM to midnight today.", "Am I free after 6?", "am I free after 6 PM today")
        same("You are free now.\nAfter that comes Team meeting, at 4:30 PM.", "Am I free now?", "am I busy right now?")
        same("You are free at 10:00 AM on Wednesday 30 December.\nAfter that comes Lunch, at 1:00 PM.\nAll day: Book fair.", "Am I free on Wednesday at 10?")
        assertEquals("இன்று, மாலை 5:00 மணிக்கு நீங்கள் ஃப்ரீ இல்லை.\nTeam meeting, மாலை 4:30 மணி முதல் மாலை 5:30 மணி வரை.", told("சாயங்காலம் 5 மணிக்கு நான் ஃப்ரீயா?"))
        assertTrue("நாளைக்கு", told("நாளைக்கு காலை 9 மணிக்கு எனக்கு ஏதாவது இருக்கா?").toString().contains("Eye test")); assertTrue("and at 5", told("and at 5?", after = true).toString().startsWith("You are not free at 5:00 PM today"))
        for (q in listOf("Is the CPU free at 5 GHz?", "Remind me at 5", "Is there free parking at 5 PM?", "What time is it now?", "Meet me at 5", "Correct this: am I free at 5", "How do I free memory now?", "Set an alarm for 5", "What do you have now?")) assertEquals(q, null, told(q))
    }
}
