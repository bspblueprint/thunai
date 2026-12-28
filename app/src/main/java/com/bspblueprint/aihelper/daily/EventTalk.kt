package com.bspblueprint.aihelper.daily

import com.bspblueprint.aihelper.notes.NoteWords
import com.bspblueprint.aihelper.phone.DayEvent

/**
 * "When is my eye test?" and "Where is the team meeting?": an event of the calendar, asked for by its name. It is only looked for where the calendar may be read already, and after the notes.
 * When nothing in the calendar has that name, the question goes on as if it had not been here. A plain rule, free of Android.
 */
object EventTalk {
    /** [terms] are the words that the name of the event must have. */
    data class Ask(val terms: List<String>, /** "My eye test", which nobody else can know. */ val own: Boolean, val tamil: Boolean)
    /** How many days ahead it looks. */
    const val AHEAD = 60L

    private fun r(p: String) = Regex(p, RegexOption.IGNORE_CASE)
    private const val HEY = "^(?:(?:hey|hi|ok|okay|so|and|now|then|please|thunai|tell me|can you tell me|do you know|remind me)[ ,]+)*"
    private val english = r(
        "$HEY(?:when(?: is|'s|s| are| does| do| will| did)?|(?:at |from )?what time(?: is|'s| are| does| do| will)?|(?:on )?(?:what|which) (?:day|date)(?: is| are| does)?|where(?: is|'s|s| are| will| do i go for)?|what is the time (?:of|for)) (my|the|our)? ?(?:next |upcoming )?(.{3,45}?)" +
            "(?: (?:start(?:s|ing)?|begin(?:s|ning)?|end(?:s|ing)?|finish(?:es)?|is|are|scheduled|booked|fixed|happening|held|planned|be|going to|due|today|tomorrow|this week|next week|this month|again|exactly|please|(?:on|in|as per|according to) (?:my|the) calendar))*[ ?.!]*$",
    )
    private val tamil = r("^(?:என் |என்னோட |என்னுடைய |அந்த |நம்ம )?(.{3,45}?) (?:எப்போ|எப்போது|எப்ப|எத்தனை மணிக்கு|என்னைக்கு|என்னிக்கு|என்றைக்கு|எங்கே|எங்க)(?: (?:இருக்கு|இருக்கிறது|நடக்கும்|ஆரம்பம்|ஆரம்பிக்கும்|தொடங்கும்))?[ ?.!]*$")

    fun asks(question: String): Ask? {
        val q = question.trim().replace('\u2019', '\'').replace(Regex("\\s+"), " ")
        if (q.length > 90 || '\n' in question.trim()) return null
        val ta = q.any { it in '\u0B80'..'\u0BFF' }
        val (own, name) = if (ta) (tamil.find(q) ?: return null).let { r("^(?:என்|நம்ம)").containsMatchIn(q) to it.groupValues[1] } else (english.find(q) ?: return null).let { (it.groupValues[1].lowercase() in setOf("my", "our")) to it.groupValues[2] }
        if (name.split(' ').size > 6) return null
        return Ask(NoteWords.terms(name).ifEmpty { return null }, own, ta)
    }

    /** The events that carry the name that was asked for. */
    fun named(all: List<DayEvent>, ask: Ask): List<DayEvent> = all.filter { e -> !e.declined && !e.cancelled && NoteWords.every(e.title).let { has -> ask.terms.all { t -> has.any { NoteWords.same(t, it) } } } }
}
