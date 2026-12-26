package com.bspblueprint.aihelper.phone

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

/** One event as the phone's calendar has it. A whole day is counted in UTC, from midnight to midnight, wherever the phone is. */
data class DayEvent(val title: String, val begin: Long, val end: Long, val allDay: Boolean = false, val place: String = "", val declined: Boolean = false, val cancelled: Boolean = false)

/** What reading the calendar gave. */
sealed interface DayRead {
    /** [google]: there is a Google calendar on this phone. [syncs]: the phone syncs by itself at all. */
    data class Events(val all: List<DayEvent>, val google: Boolean = true, val syncs: Boolean = true) : DayRead
    /** The calendar wasn't allowed. */
    data object NotAllowed : DayRead
    /** The same, and Android can only ask while Thunai is on the screen. */
    data object Behind : DayRead
    data object Failed : DayRead
}

/**
 * Says what is in one day of the calendar, in a few short sentences, in English and Tamil. A plain rule, free of Android: every event, time and name is
 * the calendar's own, and no model has a part in it. The names can come from anyone who sends an invitation, so they are only words to read out.
 */
object DayBrief {
    /** So many events are named, the next ones first. */
    private const val MOST = 6
    private val UTC = ZoneOffset.UTC

    fun today(now: PhoneNow): LocalDate = Instant.ofEpochMilli(now.time).atZone(now.zone.toZoneId()).toLocalDate()
    private fun midnight(day: LocalDate, zone: ZoneId) = day.atStartOfDay(zone).toInstant().toEpochMilli()

    /** The events of [day] that count, in order: not the declined and cancelled ones, and only once what is in two calendars. */
    internal fun of(day: LocalDate, all: List<DayEvent>, zone: ZoneId): List<DayEvent> {
        val from = midnight(day, zone); val to = midnight(day.plusDays(1), zone)
        fun utc(at: Long) = Instant.ofEpochMilli(at).atZone(UTC).toLocalDate()
        val here = all.filter { e ->
            if (e.declined || e.cancelled) false
            else if (e.allDay) utc(e.begin).let { first -> day == first || day > first && day < utc(e.end) }
            else e.begin < to && (e.end > from || e.begin >= from)
        }.map { it.copy(title = clean(it.title), place = place(it.place)) }
        return here.groupBy { e -> listOf(e.title.lowercase(), e.begin, e.end, e.allDay) }
            .flatMap { (_, same) -> same.distinctBy { it.place.lowercase() }.let { p -> p.filter { it.place.isNotEmpty() }.ifEmpty { p.take(1) } } }
            .sortedWith(compareBy({ !whole(it, from, to) }, { it.begin }, { it.end }, { it.title.lowercase() }))
    }
    private fun whole(e: DayEvent, from: Long, to: Long) = e.allDay || e.begin <= from && e.end >= to

    /** One line, without what a line of the calendar can hide or what would be shown as code. */
    private fun clean(s: String): String {
        val shown = s.map { c -> if (c.category == CharCategory.FORMAT && c != '\u200C' && c != '\u200D') "" else if (c.isWhitespace() || c.isISOControl()) " " else "$c" }.joinToString("")
        val line = shown.replace("`", "").replace("**", "").replace(Regex(" +"), " ").trim().trimEnd('.', ',', ';', ':', ' ')
        return if (line.length <= 80) line else line.take(79).trimEnd() + "…"
    }

    /** The beginning of an address is enough. A link can't be read out. */
    private fun place(s: String): String {
        if (Regex("https?://|www\\.", RegexOption.IGNORE_CASE).containsMatchIn(s)) return LINK
        val parts = s.split('\n', ',').map(::clean).filter { it.isNotEmpty() }
        var short = parts.firstOrNull() ?: return ""
        for (p in parts.drop(1)) if (short.length + p.length <= 40) short += ", $p" else break
        return short.replace(Regex("(?:, [\\d -]+)+$"), "")
    }
    private const val LINK = "\u0001"

    fun say(read: DayRead, day: LocalDate, now: PhoneNow, tamil: Boolean): String = when (read) {
        DayRead.NotAllowed -> if (tamil) "நீங்கள் அனுமதித்தால் மட்டுமே என்னால் காலண்டரைப் படிக்க முடியும். மீண்டும் கேளுங்கள், அல்லது போனின் Settings இல் Thunai க்கு Calendar அனுமதி கொடுங்கள்."
            else "I can read your calendar only if you allow it. Ask me again to allow it, or allow the calendar for Thunai in Android's settings."
        DayRead.Behind -> if (tamil) "முதலில் Thunai ஐத் திறந்து காலண்டருக்கு அனுமதி கொடுங்கள்." else "Android has to ask you about the calendar first, and can do that only while Thunai is open. Open Thunai and ask me again."
        DayRead.Failed -> if (tamil) "காலண்டரை இப்போது படிக்க முடியவில்லை. சிறிது நேரம் கழித்து மீண்டும் கேளுங்கள்." else "I couldn't read the calendar just now. Please try again in a moment."
        is DayRead.Events -> events(read, day, now, tamil)
    }

    private fun events(read: DayRead.Events, day: LocalDate, now: PhoneNow, ta: Boolean): String {
        val zone = now.zone.toZoneId(); val from = midnight(day, zone); val to = midnight(day.plusDays(1), zone)
        val today = day == today(now)
        val all = of(day, read.all, zone)
        if (all.isEmpty() && !read.google) return if (ta) "இந்த போனில் Google காலண்டர் எனக்குத் தெரியவில்லை, அதனால் உங்கள் நாளைப் பற்றிச் சொல்ல முடியாது. Google Calendar app இல் Settings, General, “Share Google Calendar data with other apps” ஆன் ஆக இருக்க வேண்டும். Google account இல் Calendar sync உம் ஆன் ஆக இருக்க வேண்டும்."
            else "Android shows me no Google calendar on this phone, so I can't tell you about your day. Two switches must be on: \u201cShare Google Calendar data with other apps\u201d in the Google Calendar app, under Settings, General, and Calendar sync for your Google account."
        val over = if (today) all.filter { !whole(it, from, to) && it.end <= now.time && it.begin < now.time } else emptyList()
        val left = all - over.toSet()
        val lines = mutableListOf<String>()
        val name = name(day, now, ta)
        lines += when {
            left.isNotEmpty() -> if (ta) "$name, உங்கள் காலண்டரில் ${if (left.size == 1) "1 நிகழ்வு உள்ளது" else "${left.size} நிகழ்வுகள் உள்ளன"}." else "You have ${if (left.size == 1) "1 event" else "${left.size} events"} $name."
            over.isNotEmpty() -> if (ta) "இன்று உங்கள் காலண்டரில் வேறு எதுவும் இல்லை." else "Nothing more is in your calendar today."
            else -> if (ta) "$name, உங்கள் காலண்டரில் எதுவும் இல்லை." else "Your calendar is free $name."
        }
        left.take(MOST).forEach { e ->
            val what = e.title.ifEmpty { if (ta) "பெயர் இல்லாத நிகழ்வு" else "an event without a name" }
            val at = at(e, ta)
            val whenIs = when {
                whole(e, from, to) -> if (ta) "நாள் முழுவதும்" else "All day"
                e.begin < from || today && e.begin <= now.time && e.end > now.time -> if (e.end >= to) (if (ta) "இப்போதிலிருந்து" else "Now")
                    else if (ta) "${if (today) "இப்போது, " else ""}${ClockTalk.tamilTime(now, e.end)} மணி வரை" else (if (today) "Now, until " else "Until ") + PhoneFacts.time(now, e.end)
                else -> if (ta) "${ClockTalk.tamilTime(now, e.begin)} மணிக்கு" else PhoneFacts.time(now, e.begin)
            }
            lines += "$whenIs, $what$at."
        }
        val more = left.drop(MOST)
        if (more.isNotEmpty()) {
            val last = more.last()
            val at = if (whole(last, from, to)) "" else if (ta) ", கடைசியானது ${ClockTalk.tamilTime(now, last.begin)} மணிக்கு" else if (more.size == 1) ", at ${PhoneFacts.time(now, last.begin)}" else ", the last at ${PhoneFacts.time(now, last.begin)}"
            lines += if (ta) "இன்னும் ${more.size} உள்ளன$at." else "And ${more.size} more$at."
        }
        if (over.isNotEmpty()) lines += if (ta) (if (over.size == 1) "1 நிகழ்வு முடிந்துவிட்டது." else "${over.size} நிகழ்வுகள் முடிந்துவிட்டன.") else if (over.size == 1) "1 event is over." else "${over.size} events are over."
        missing(read, ta)?.let { lines += it }
        return lines.joinToString("\n")
    }

    /** What may be missing in the phone's calendar. */
    internal fun missing(read: DayRead.Events, ta: Boolean): String? =
        if (!read.google) { if (ta) "இந்த போனில் Google காலண்டர் தெரியவில்லை, அதனால் சில நிகழ்வுகள் விடுபட்டிருக்கலாம்." else "Android shows me no Google calendar on this phone, so something may be missing." }
        else if (!read.syncs) { if (ta) "இந்த போனில் auto-sync ஆஃப் ஆக இருக்கிறது, அதனால் புதிய மாற்றங்கள் விடுபட்டிருக்கலாம்." else "Auto-sync is off on this phone, so newer changes may be missing." } else null

    /** ", at City Hospital" */
    internal fun at(e: DayEvent, ta: Boolean) = when (e.place) { "" -> ""; LINK -> if (ta) ", இணைப்பு காலண்டரில் உள்ளது" else ", with a link in the calendar"; else -> if (ta) ", இடம் ${e.place}" else ", at ${e.place}" }

    /** "today, Sunday 27 December" */
    private fun name(day: LocalDate, now: PhoneNow, ta: Boolean): String {
        val today = today(now)
        val date = if (ta) "${ClockTalk.TAMIL_DAYS[day.dayOfWeek.value % 7]}, ${TamilTalk.MONTHS[day.monthValue - 1]} ${day.dayOfMonth}" else day.format(DateTimeFormatter.ofPattern("EEEE d MMMM", Locale.ENGLISH))
        return when (day) { today -> if (ta) "இன்று, $date" else "today, $date"; today.plusDays(1) -> if (ta) "நாளை, $date" else "tomorrow, $date"; else -> if (ta) date else "on $date" }
    }

    /** Made-up events for the self-test, whose report is meant to be shared: all on the day after today. Two of them must not be read out. */
    fun madeUp(now: PhoneNow): DayRead.Events {
        val day = today(now).plusDays(1); val zone = now.zone.toZoneId()
        fun at(h: Int, m: Int) = day.atTime(h, m).atZone(zone).toInstant().toEpochMilli()
        fun event(title: String, h: Int, m: Int, place: String = "", declined: Boolean = false, cancelled: Boolean = false) = DayEvent(title, at(h, m), at(h, m) + 30 * 60_000, place = place, declined = declined, cancelled = cancelled)
        return DayRead.Events(listOf(
            event("Team meeting", 14, 30), event("Eye test", 9, 0, "City Hospital, 12, Lake Road"), event("eye test", 9, 0), event("Piano lesson", 17, 0, declined = true), event("Bus trip", 8, 0, cancelled = true),
            DayEvent("Book fair", midnight(day, UTC), midnight(day.plusDays(1), UTC), allDay = true),
        ))
    }
}
