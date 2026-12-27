package com.bspblueprint.aihelper.agent

import com.bspblueprint.aihelper.daily.CallTalk
import com.bspblueprint.aihelper.daily.DailySums
import com.bspblueprint.aihelper.daily.DayTalk
import com.bspblueprint.aihelper.daily.ListTalk
import com.bspblueprint.aihelper.daily.PhoneTalk
import com.bspblueprint.aihelper.notes.NoteTalk
import com.bspblueprint.aihelper.phone.AppNames
import com.bspblueprint.aihelper.phone.CalendarTalk
import com.bspblueprint.aihelper.phone.ClockTalk
import com.bspblueprint.aihelper.phone.PhoneFacts
import com.bspblueprint.aihelper.phone.PhoneNow
import com.bspblueprint.aihelper.phone.StatusTalk
import com.bspblueprint.aihelper.phone.Times.B

/** "Wake me at 6 AM and tell me what's on tomorrow" is two requests. A plain rule: each part must be one that the rules know by themselves. Free of Android. */
object Jobs {
    private fun r(p: String) = Regex(p, RegexOption.IGNORE_CASE)
    private val between = r(",? (?:and then|and also|and|then|also|plus)(?: please)? |[,;.] ?(?:and |then |also )?(?=\\p{L})|(?<=[\\p{L}\\p{M}]),? (?:அப்புறம்|அப்படியே|பிறகு|மற்றும்) ")
    /** "Remind me to buy milk and call Ravi" is one reminder. After such a text, the second part has to begin as a request of its own. */
    private val open = r("$B(?:remind|remainder|reminder|task|list|to-?do)|நினைவூட்|ஞாபக|லிஸ்ட்")
    private val begins = r("^(?:please |kindly |can you |could you )*(?:set|remind me|tell me|what|what's|show me|read|turn|switch|open|wake me|start|remember|am i|do i|is there|torch|mute|add .* list)\\b|(?:வை|சொல்லு|பண்ணு|படி|இருக்கு)[ .!?]*$")

    /** Cheap, for every question. */
    fun mayBe(q: String) = q.length in 12..200 && '\n' !in q && between.containsMatchIn(q.trim())

    fun split(question: String, now: PhoneNow, lists: List<String>): List<String>? {
        val q = question.trim()
        if (!mayBe(q)) return null
        for (m in between.findAll(q)) {
            val a = q.substring(0, m.range.first).trim(' ', ',', '.'); val b = q.substring(m.range.last + 1).trim()
            if (a.split(' ').size < 2 || b.split(' ').size < 2 || open.containsMatchIn(a) && !begins.containsMatchIn(b)) continue
            if (known(a, now, lists) && (known(b, now, lists) || NoteTalk.wish(b) is NoteTalk.Wish.Save)) return listOf(a, b.replaceFirstChar(Char::uppercase))
        }
        return null
    }

    /** Whether one of the app's rules knows [q]. */
    fun known(q: String, now: PhoneNow, lists: List<String>): Boolean =
        ClockTalk.step(q, now) != null || DayTalk.asks(q, now, said = "1. ") != null || CalendarTalk.asks(q, now) is CalendarTalk.Ask.OnDay || ListTalk.wish(q, lists) != null ||
            CallTalk.wish(q) != null || PhoneTalk.wish(q) != null || AppNames.request(q)?.sure == true || DailySums.step(q, now) is DailySums.Step.Say || PhoneFacts.asks(q) || StatusTalk.asks(q).isNotEmpty()

    /** Whether [q] has to wait over the lock screen: it reads the calendar or a list, looks for a contact, changes the phone, or asks for two things at once. */
    fun waits(q: String, now: PhoneNow, lists: List<String>): Boolean =
        DayTalk.asks(q, now, said = "1. ") != null || CalendarTalk.asks(q, now) is CalendarTalk.Ask.OnDay || ListTalk.wish(q, lists) != null || CallTalk.wish(q) != null || PhoneTalk.wish(q) != null || split(q, now, lists) != null
}
