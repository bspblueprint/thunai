package com.bspblueprint.aihelper.daily

import com.bspblueprint.aihelper.phone.CalendarTalk
import com.bspblueprint.aihelper.phone.ClockTalk
import com.bspblueprint.aihelper.phone.DayBrief
import com.bspblueprint.aihelper.phone.DayEvent
import com.bspblueprint.aihelper.phone.DayRead
import com.bspblueprint.aihelper.phone.PhoneFacts
import com.bspblueprint.aihelper.phone.PhoneNow
import com.bspblueprint.aihelper.phone.TamilTalk
import com.bspblueprint.aihelper.phone.Times
import com.bspblueprint.aihelper.phone.Times.B
import com.bspblueprint.aihelper.phone.Times.Day
import com.bspblueprint.aihelper.phone.Times.E
import com.bspblueprint.aihelper.phone.Times.Half
import com.bspblueprint.aihelper.phone.Times.Part
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * What [CalendarTalk] leaves open, because it isn't one whole day: "what's next?", "what's on this week?", "am I free at 5?". It finds what is asked for and
 * says it from the events alone. A plain rule, free of Android. Like there, the names of events are only words to read out.
 */
object DayTalk {
    sealed interface Ask {
        val tamil: Boolean
        /** The days whose events are needed. */
        val first: LocalDate; val last: LocalDate
        data class Next(override val first: LocalDate, override val tamil: Boolean) : Ask { override val last: LocalDate = first.plusDays(AHEAD) }
        data class Days(override val first: LocalDate, override val last: LocalDate, override val tamil: Boolean) : Ask
        /** One moment, when [to] is null, or the time until [to]. */
        data class Free(val from: Long, val to: Long?, val nowAsked: Boolean, override val first: LocalDate, override val tamil: Boolean) : Ask { override val last: LocalDate = first }
    }
    private const val AHEAD = 14L
    /** Cheap, for every question. */
    fun mayBe(q: String) = q.length <= 110 && some.containsMatchIn(q)
    private val some = Regex("\\b(?:next|week|weekend|free|busy|available|coming|days|have)\\b|வார|அடுத்|ஃப்ரீ|ப்ரீ|பிஸி|இருக்", RegexOption.IGNORE_CASE)

    private fun r(p: String) = Regex(p, RegexOption.IGNORE_CASE)
    private const val HEY = "^(?:(?:hey|hi|ok|okay|so|and|now|then|please|thunai|tell me|can you tell me|do you know)[ ,]+)*"
    private const val THING = "(?:meeting|appointment|event|thing|call|plan|programme|program)"
    private val next = r(
        "$HEY(?:(?:what|when|where|which)(?: is|'s|’s|s| are)? (?:my |the )?(?:very )?next (?:one |$THING)s?(?: (?:is|today|scheduled|coming up|for me|on my (?:calendar|schedule)|in my (?:calendar|schedule)))*" +
            "|what(?: is|'s|’s|s) (?:next|coming(?: up)?(?: next)?|up next)(?: (?:for me|today|on my (?:calendar|schedule|agenda)|in my (?:calendar|schedule)))+|(?:my )?next (?:meeting|appointment|event)" +
            "|what (?:do i have|have i got|am i doing|do i have to do) next(?: today)?|do i have (?:any|a|another|something|anything)(?: more)?(?: $THING)?s? (?:coming up|next)(?: today)?)[ ?.!]*$" +
            "|^(?:என் |எனக்கு |என்னோட |என்னுடைய )*அடுத்த (?:என் |எனக்கு )?(?:மீட்டிங்|சந்திப்பு|நிகழ்ச்சி|நிகழ்வு|அப்பாயின்ட்மென்ட்|அப்பாயிண்ட்மெண்ட்|கூட்டம்|event|meeting)(?: (?:என்ன|எப்போ|எப்போது|எப்ப|எத்தனை மணிக்கு|எங்கே|எங்க|இருக்கு|உள்ளது|சொல்லு|சொல்லுங்க))*[ ?.!]*$" +
            "|^(?:எனக்கு )?அடுத்து (?:எனக்கு )?என்ன (?:இருக்கு|மீட்டிங்(?: இருக்கு)?|நிகழ்ச்சி(?: இருக்கு)?|வேலை(?: இருக்கு)?)[ ?.!]*$",
    )
    /** It can also ask for the next step of what the model is explaining. */
    private val bare = r("$HEY(?:what(?: is|'s|’s|s) (?:next|up next|coming up)|அடுத்து என்ன)[ ?.!]*$")
    private val steps = r("(?m)^\\s*\\d+[.)] |\\b(?:steps?|first(?:ly)?|then|next|chapter|lesson|part \\d)\\b|படி|முதலில்|பிறகு")

    private val thisWeek = r("$B(?:(?:for |in |during )?(?:the |this |my )?(?:whole |full |entire |rest of (?:the|this) |coming |current )*week|(?:in |for |over )?(?:the )?(?:next|coming) (?:7|seven|few|couple of|two|three) days|(?:இந்த |என் |என்னோட )?வார(?:ம்|த்துக்கு|த்தில்|த்துல)(?: முழுக்க| முழுவதும்)?)$E")
    private val nextWeek = r("$B(?:(?:for |in |during )?next week|(?:அடுத்த|வர்ற|வரும்) வார(?:ம்|த்துக்கு|த்தில்|த்துல))$E")
    private val weekend = r("$B(?:(?:for )?(?:the |this |coming )*weekend|(?:இந்த )?வார இறுதி(?:யில்|யில|க்கு)?|(?:இந்த )?வீக்கெண்ட்(?:ல|க்கு)?)$E")
    private val now = r("$B(?:right now|just now|now|at the moment|இப்போது|இப்போ|இப்ப)$E")
    private val available = r("$B(?:available|occupied|engaged|booked)$E")
    private const val CLOCK = "\\d{1,2}(?:[:.][0-5]\\d)?(?: ?[ap]\\.?m\\b\\.?| o'? ?clock)?"
    private val between = r("$B(?:between|from) ($CLOCK) ?(?:and|to|till|until|-|–) ?($CLOCK)(?![\\d:])")
    private val afterTime = r("$B(after|from|before|until|till)$E(?= \\d)")

    private val dayAfter = r("^(?:(?:and|what|how|about|is|on|for|then|also|show me|tell me)[ ,]+)*(?:the )?(?:day after(?: that)?|(?:next|following) day|after that|(?:அடுத்த|அதற்கு அடுத்த|மறு) ?நாள்(?:ுக்கு)?)(?: (?:என்ன|எப்படி))?[ ?.!]*$")
    /** "And the day after?" right after [last] was read out. */
    fun dayAfter(q: String, last: LocalDate): CalendarTalk.Ask.OnDay? = if (dayAfter.matches(q.trim())) CalendarTalk.Ask.OnDay(last.plusDays(1), q.any { it in '\u0B80'..'\u0BFF' }) else null

    private val howTo = r("\\b(?:how (?:do|to|can|should)|should i|plan my|help me)\\b")

    private fun date(at: Long, now: PhoneNow) = Instant.ofEpochMilli(at).atZone(now.zone.toZoneId()).toLocalDate()

    /** [after]: the last thing in the chat is an answer from the calendar. [said]: what the assistant said last, if anything. */
    fun asks(question: String, now: PhoneNow, after: Boolean = false, said: String? = null): Ask? {
        if (question.length > 110 || '\n' in question) return null
        val q = question.trim().replace('’', '\'').replace(Regex(" +"), " ")
        val tamil = q.any { it in '\u0B80'..'\u0BFF' }
        val today = DayBrief.today(now)
        if (next.matches(q) || bare.matches(q) && (after || said == null || !steps.containsMatchIn(said))) return Ask.Next(today, tamil)
        // with "today" in its place, the week is asked for in the same words as a day
        fun asDay(find: Regex): Boolean {
            if (!find.containsMatchIn(q) || howTo.containsMatchIn(q)) return false
            val day = find.replaceFirst(q, if (tamil) "இன்று" else "today").replace(r("^((?:how|what)(?:'s| is| does)?(?: the)?) today (look|like)"), "$1 my day $2").trimEnd('?', '.', '!', ' ') + "?"
            return CalendarTalk.asks(day, now) == CalendarTalk.Ask.OnDay(today, tamil) || after && r("^(?:(?:and|what|how|about|is|for|then|also)[ ,]+)*(?:today|இன்று)[ ?.!]*(?:என்ன|எப்படி)?[ ?.!]*$").matches(day)
        }
        val sunday = today.plusDays((7 - today.dayOfWeek.value).toLong())
        // what is over isn't asked for. On a Sunday, the week is the one that comes
        if (asDay(nextWeek)) return Ask.Days(sunday.plusDays(1), sunday.plusDays(7), tamil)
        if (asDay(weekend)) return Ask.Days(if (today == sunday) today else sunday.minusDays(1), sunday, tamil)
        if (asDay(thisWeek)) return Ask.Days(today, if (r("days").containsMatchIn(thisWeek.find(q)!!.value)) today.plusDays(6) else if (today == sunday) today.plusDays(7) else sunday, tamil)
        return free(available.replace(q, "free"), now, after, tamil, today)
    }

    private fun free(q: String, now: PhoneNow, after: Boolean, tamil: Boolean, today: LocalDate): Ask? {
        val span = between.find(q); val lead = if (span == null) afterTime.find(q) else null
        val text = if (span != null) q.replaceRange(span.range, "at ${span.groupValues[1]}") else if (lead != null) q.replaceRange(lead.range, "at") else q
        val h = Times.find(text, now.clock24)
        if (h.several || h.unclear || h.seconds != null) return null
        val isNow = h.clock == null && h.part == null && DayTalk.now.containsMatchIn(h.rest)
        if (h.clock == null && h.part == null && !isNow) return null
        val left = DayTalk.now.replace(h.rest, " ").replace(Regex(" +"), " ").trim(' ', '?', '.', '!')
        if (!(CalendarTalk.asks("$left ${if (tamil) "இன்று" else "today"}", now) == CalendarTalk.Ask.OnDay(today, tamil) && asksFree.containsMatchIn(left) || after && left.isEmpty() ||
                after && r("^(?:and|what about|how about|then|also)(?: (?:at|in|the))*$").matches(left))) return null
        if (isNow) return Ask.Free(now.time, null, true, today, tamil)
        val on = h.day?.let { CalendarTalk.on(it, now) }; if (h.day != null && on == null) return null
        val zone = now.zone.toZoneId()
        fun at(d: LocalDate, hour: Int, minute: Int = 0) = d.atTime(LocalTime.MIDNIGHT).plusHours(hour.toLong()).plusMinutes(minute.toLong()).atZone(zone).toInstant().toEpochMilli()
        val c = h.clock
        if (c == null) {
            val (from, to) = when (h.part!!) { Part.Morning -> 6 to 12; Part.Afternoon -> 12 to 17; Part.Evening -> 17 to 21; Part.Night -> 19 to 24 }
            val d = on ?: if (at(today, to) > now.time) today else today.plusDays(1)
            return Ask.Free(at(d, from), at(d, to), false, d, tamil)
        }
        val (from, d) = moment(c, on, today, now, ::at)
        val to = when {
            span != null -> {
                val end = Times.find("at ${span.groupValues[2]}", now.clock24).clock ?: return null
                // the first such time after the beginning
                val hours = if (end.half != null) listOf(end.hour) else listOf(end.hour % 12, end.hour % 12 + 12)
                val ends = hours.map { at(d, it, end.minute) }.filter { it > from }.minOrNull() ?: return null
                // "from 9 to 11 PM" begins in the evening as well
                if (c.half == null && end.half == Half.PM && c.hour < 12 && at(d, c.hour + 12, c.minute) < ends) return Ask.Free(at(d, c.hour + 12, c.minute), ends, false, d, tamil)
                ends
            }
            lead != null && lead.value.lowercase() in setOf("after", "from") -> at(d, 24)
            lead != null -> return Ask.Free(if (d == today) now.time else at(d, 6), from.takeIf { it > (if (d == today) now.time else at(d, 6)) } ?: return null, false, d, tamil)
            else -> null
        }
        return Ask.Free(from, to, false, d, tamil)
    }
    /** Whether one is free at the time and day in [h], which has a time. */
    fun at(h: Times.Heard, now: PhoneNow, tamil: Boolean): Ask.Free? {
        val zone = now.zone.toZoneId(); val on = h.day?.let { CalendarTalk.on(it, now) }; if (h.day != null && on == null) return null
        val (from, d) = moment(h.clock ?: return null, on, DayBrief.today(now), now) { d, hour, minute -> d.atTime(LocalTime.MIDNIGHT).plusHours(hour.toLong()).plusMinutes(minute.toLong()).atZone(zone).toInstant().toEpochMilli() }
        return Ask.Free(from, null, false, d, tamil)
    }
    private val asksFree = r("$B(?:free|busy|have|anything|something|any|meetings?|events?|appointments?|scheduled|on|got|calendar)$E|ஃப்ரீ|ப்ரீ|பிரீ|பிஸி|இருக்|உள்ள")

    /** Without "morning" or "evening", it is mostly the working day: 5 is five in the afternoon, and 9 the one that comes. */
    private fun moment(c: Times.Clock, on: LocalDate?, today: LocalDate, now: PhoneNow, at: (LocalDate, Int, Int) -> Long): Pair<Long, LocalDate> {
        val hours = when { c.half != null -> listOf(c.hour); c.hour == 12 -> listOf(12); c.hour < 7 -> listOf(c.hour + 12); else -> listOf(c.hour, c.hour + 12) }
        val d = on ?: today
        for (h in hours) { val t = at(d, h, c.minute); if (d != today || t > now.time - 60_000) return t to d }
        return if (on == null) today.plusDays(1).let { at(it, hours[0], c.minute) to it } else at(d, hours.last(), c.minute) to d
    }

    // ---- what it says ----

    fun say(read: DayRead, ask: Ask, now: PhoneNow): String {
        val ta = ask.tamil
        // in the same words as for one day
        if (read !is DayRead.Events || read.all.isEmpty() && !read.google) return DayBrief.say(read, DayBrief.today(now), now, ta)
        val lines = when (ask) { is Ask.Next -> next(read.all, now, ta); is Ask.Days -> days(read.all, ask, now); is Ask.Free -> free(read.all, ask, now) }
        return (lines + listOfNotNull(DayBrief.missing(read, ta))).joinToString("\n")
    }

    private fun one(all: List<DayEvent>, from: LocalDate, to: LocalDate, now: PhoneNow): List<Pair<LocalDate, DayEvent>> {
        val seen = mutableSetOf<DayEvent>()
        return generateSequence(from) { it.plusDays(1) }.takeWhile { it <= to }.flatMap { d -> DayBrief.of(d, all, now.zone.toZoneId()).map { d to it } }.filter { seen.add(it.second) }.toList()
    }
    private fun name(e: DayEvent, ta: Boolean) = e.title.ifEmpty { if (ta) "பெயர் இல்லாத நிகழ்வு" else "an event without a name" }
    private fun time(at: Long, now: PhoneNow, ta: Boolean) = if (ta) "${ClockTalk.tamilTime(now, at)} மணி" else PhoneFacts.time(now, at)
    private fun at(at: Long, now: PhoneNow, ta: Boolean) = if (ta) "${ClockTalk.tamilTime(now, at)} மணிக்கு" else "at ${PhoneFacts.time(now, at)}"
    private fun day(d: LocalDate, ta: Boolean) = if (ta) "${ClockTalk.TAMIL_DAYS[d.dayOfWeek.value % 7]}, ${TamilTalk.MONTHS[d.monthValue - 1]} ${d.dayOfMonth}" else d.format(DateTimeFormatter.ofPattern("EEEE d MMMM", Locale.ENGLISH))
    private fun near(d: LocalDate, now: PhoneNow, ta: Boolean): String = when (d) { DayBrief.today(now) -> if (ta) "இன்று" else "today"; DayBrief.today(now).plusDays(1) -> if (ta) "நாளை, ${day(d, true)}" else "tomorrow, ${day(d, false)}"; else -> if (ta) day(d, true) else "on ${day(d, false)}" }

    private fun next(all: List<DayEvent>, now: PhoneNow, ta: Boolean): List<String> {
        val today = DayBrief.today(now)
        val every = one(all, today, today.plusDays(AHEAD), now)
        val on = every.filter { (_, e) -> !e.allDay && e.begin <= now.time && e.end > now.time }.map { it.second }
        val to = every.filter { (d, e) -> if (e.allDay) d > today && startsOn(e, d) else e.begin > now.time }
        val lines = on.take(3).map { e -> val until = if (date(e.end, now) == today) (if (ta) "${time(e.end, now, true)} வரை" else "until ${time(e.end, now, false)}") else null
            if (ta) "இப்போது${until?.let { ", $it" } ?: ""}: ${name(e, true)}." else "Now${until?.let { ", $it" } ?: ""}: ${name(e, false)}." }.toMutableList()
        val (d, e) = to.firstOrNull() ?: return lines + if (ta) "அடுத்த $AHEAD நாட்களில் உங்கள் காலண்டரில் ${if (on.isEmpty()) "எதுவும்" else "வேறு எதுவும்"} இல்லை." else "Nothing ${if (on.isEmpty()) "" else "more "}is in your calendar for the next $AHEAD days."
        val same = to.filter { it.first == d && it.second.allDay == e.allDay && (e.allDay || it.second.begin == e.begin) }.map { it.second }
        val names = same.take(3).joinToString(if (ta) ", " else " and ") { name(it, ta) }
        val place = if (same.size == 1) DayBrief.at(e, ta) else ""
        lines += if (ta) "அடுத்தது: $names, ${near(d, now, true)}, ${if (e.allDay) "நாள் முழுவதும்" else at(e.begin, now, true)}$place." else "Next: $names, ${near(d, now, false)}, ${if (e.allDay) "all day" else at(e.begin, now, false)}$place."
        // a whole day comes first in its day, but hides the first real time
        if (e.allDay) to.firstOrNull { !it.second.allDay }?.let { (d2, t) -> lines += if (ta) "அதன் பிறகு: ${name(t, true)}, ${near(d2, now, true)}, ${at(t.begin, now, true)}." else "Then: ${name(t, false)}, ${near(d2, now, false)}, ${at(t.begin, now, false)}." }
        return lines
    }
    private fun startsOn(e: DayEvent, d: LocalDate) = Instant.ofEpochMilli(e.begin).atZone(ZoneOffset.UTC).toLocalDate() == d

    /** What is said for "When is my eye test?": the next events that are called so, or null when there is none in [read]. */
    fun named(read: DayRead, ask: EventTalk.Ask, now: PhoneNow): String? {
        val all = EventTalk.named((read as? DayRead.Events ?: return null).all, ask).ifEmpty { return null }
        val today = DayBrief.today(now)
        val l = one(all, today, today.plusDays(EventTalk.AHEAD), now).filter { (d, e) -> if (e.allDay) d == today || startsOn(e, d) else e.end > now.time }.ifEmpty { return null }
        fun line(d: LocalDate, e: DayEvent) = if (ask.tamil) "${name(e, true)}: ${near(d, now, true)}, ${if (e.allDay) "நாள் முழுவதும்" else at(e.begin, now, true)}${DayBrief.at(e, true)}." else "${name(e, false)} is ${near(d, now, false)}, ${if (e.allDay) "all day" else at(e.begin, now, false)}${DayBrief.at(e, false)}."
        // of one that comes every week, only the next
        return l.distinctBy { it.second.title.lowercase() }.take(3).joinToString("\n") { (d, e) -> line(d, e) }
    }

    private const val A_DAY = 4
    private fun days(all: List<DayEvent>, ask: Ask.Days, now: PhoneNow): List<String> {
        val ta = ask.tamil
        val every = one(all, ask.first, ask.last, now).filter { (_, e) -> e.allDay || e.end > now.time }
        val span = when {
            ask.first == ask.last -> near(ask.first, now, ta)
            ta -> "${if (ask.first == DayBrief.today(now)) "இன்று" else day(ask.first, true)} முதல் ${day(ask.last, true)} வரை"
            else -> "from ${if (ask.first == DayBrief.today(now)) "today" else day(ask.first, false)} to ${day(ask.last, false)}"
        }
        if (every.isEmpty()) return listOf(if (ta) "$span உங்கள் காலண்டரில் எதுவும் இல்லை." else "Your calendar is free $span.")
        val n = every.size
        val lines = mutableListOf(if (ta) "$span, உங்கள் காலண்டரில் ${if (n == 1) "1 நிகழ்வு உள்ளது" else "$n நிகழ்வுகள் உள்ளன"}." else "You have ${if (n == 1) "1 event" else "$n events"} $span.")
        for ((d, some) in every.groupBy({ it.first }, { it.second })) {
            val told = some.take(A_DAY).joinToString(", ") { e -> (if (e.allDay) (if (ta) "நாள் முழுவதும்" else "all day") else if (e.begin <= now.time) (if (ta) "இப்போது" else "now") else if (date(e.begin, now) < d) (if (ta) "முந்தைய நாளிலிருந்து" else "from the day before") else time(e.begin, now, ta)) + " " + name(e, ta) }
            val more = some.size - A_DAY
            lines += "${if (d == DayBrief.today(now)) (if (ta) "இன்று" else "Today") else day(d, ta)}: $told${if (more > 0) (if (ta) ", இன்னும் $more" else ", and $more more") else ""}."
        }
        return lines
    }

    private fun free(all: List<DayEvent>, ask: Ask.Free, now: PhoneNow): List<String> {
        val ta = ask.tamil
        val here = DayBrief.of(ask.first, all, now.zone.toZoneId())
        val timed = here.filter { !it.allDay }
        val to = ask.to
        val hits = timed.filter { if (to == null) it.begin <= ask.from && it.end > ask.from else it.begin < to && it.end > ask.from }
        val day = near(ask.first, now, ta)
        val end = if (to == null) null else if (date(to, now) != ask.first) (if (ta) "இரவு 12:00 மணி" else "midnight") else time(to, now, ta)
        val whenIs = when {
            ask.nowAsked -> if (ta) "இப்போது" else "now"
            end == null -> if (ta) "$day, ${at(ask.from, now, true)}" else "${at(ask.from, now, false)} $day"
            else -> if (ta) "$day, ${time(ask.from, now, true)} முதல் $end வரை" else "from ${time(ask.from, now, false)} to $end $day"
        }
        fun span(e: DayEvent) = if (date(e.end, now) == ask.first) (if (ta) "${time(e.begin, now, true)} முதல் ${time(e.end, now, true)} வரை" else "${time(e.begin, now, false)} to ${time(e.end, now, false)}") else (if (ta) "${time(e.begin, now, true)} முதல்" else "from ${time(e.begin, now, false)}")
        val lines = mutableListOf<String>()
        if (hits.isEmpty()) {
            val next = if (to == null) timed.firstOrNull { it.begin > ask.from } else null
            lines += if (ta) "$whenIs நீங்கள் ஃப்ரீ." else "You are free $whenIs."
            if (next != null) lines += if (ta) "அதன் பிறகு ${at(next.begin, now, true)}: ${name(next, true)}." else "After that comes ${name(next, false)}, ${at(next.begin, now, false)}."
        } else {
            lines += if (ta) "$whenIs நீங்கள் ஃப்ரீ இல்லை." else "You are not free $whenIs."
            hits.take(4).forEach { lines += "${name(it, ta)}, ${span(it)}." }
            if (hits.size > 4) lines += if (ta) "இன்னும் ${hits.size - 4} உள்ளன." else "And ${hits.size - 4} more."
        }
        val whole = here.filter { it.allDay }
        if (whole.isNotEmpty()) lines += (if (ta) "நாள் முழுவதும்: " else "All day: ") + whole.take(3).joinToString(", ") { name(it, ta) } + "."
        return lines
    }
}
