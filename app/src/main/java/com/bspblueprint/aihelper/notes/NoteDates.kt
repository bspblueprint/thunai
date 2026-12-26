package com.bspblueprint.aihelper.notes

import com.bspblueprint.aihelper.phone.Times
import com.bspblueprint.aihelper.phone.Times.B
import com.bspblueprint.aihelper.phone.Times.E
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

/** A day that a note names. [said] are the note's own words, [date] is the day they meant when the note was saved. [Kind.Week] begins on [date], of [Kind.Month] and [Kind.Year] only that part counts. */
data class NoteDay(val said: String, val date: LocalDate, val kind: Kind = Kind.Day, /** A birthday comes again. */ val yearly: Boolean = false) {
    enum class Kind { Day, Week, Month, Year }

    /** The day that counts [today]: of a birthday, the next one. */
    fun next(today: LocalDate): LocalDate = if (!yearly || kind != Kind.Day || !date.isBefore(today)) date else (0..1).map { date.withYear(today.year + it) }.first { !it.isBefore(today) }
}

/**
 * Works out which days a note names, at the moment it is saved: weeks later "tomorrow" is another day. A plain rule, free of Android, in English and Tamil.
 * What it isn't sure of ("every Friday", "the Friday report") it leaves out: the words of the note stay in any case.
 */
object NoteDates {
    private fun r(p: String) = Regex(p, RegexOption.IGNORE_CASE)
    private const val T = "[\\p{L}\\p{M}]*"

    private val months = listOf(
        "january|jan|ஜனவரி$T", "february|feb|பிப்ரவரி$T|பெப்ரவரி$T|பிப்ருவரி$T", "march|mar|மார்ச்$T", "april|apr|ஏப்ரல்$T", "may|மே", "june|jun|ஜூன்$T", "july|jul|ஜூலை$T", "august|aug|ஆகஸ்ட்$T|ஆகஸ்டு$T",
        "september|sept|sep|செப்டம்பர்$T|செப்டெம்பர்$T", "october|oct|அக்டோபர்$T", "november|nov|நவம்பர்$T", "december|dec|டிசம்பர்$T",
    )
    private val MONTH = "(?:${months.joinToString("|")})"
    private val monthOf = months.map { r(it) }
    private fun month(s: String) = monthOf.indexOfFirst { it.matches(s.trimEnd('.')) } + 1

    private val ordinals = "first second third fourth fifth sixth seventh eighth ninth tenth eleventh twelfth thirteenth fourteenth fifteenth sixteenth seventeenth eighteenth nineteenth twentieth".split(' ').withIndex().associate { it.value to it.index + 1 } +
        "first second third fourth fifth sixth seventh eighth ninth".split(' ').withIndex().flatMap { (i, w) -> listOf("twenty $w" to 21 + i, "twenty-$w" to 21 + i) } + mapOf("thirtieth" to 30, "thirty first" to 31, "thirty-first" to 31)
    private val ORDINAL = ordinals.keys.sortedByDescending { it.length }.joinToString("|")
    private val tamilDays = Times.tamilNumbers.filterValues { it in 1..31 }
    private val TAMIL_DAY = tamilDays.keys.sortedByDescending { it.length }.joinToString("|") { Regex.escape(it) }
    private val DAY = "(?:\\d{1,2}(?:st|nd|rd|th)?|$ORDINAL|$TAMIL_DAY)"
    private const val YEAR = "(?:19|20)\\d\\d"
    private const val TH = "(?: ?-?(?:ஆம்|ம்|ஆவது|வது|ந்))?(?: ?(?:தேதி|தேதிக்கு|தேதியன்று|ஆந்தேதி|ந்தேதி)$T)?"
    private fun day(s: String): Int? = ordinals[s.lowercase()] ?: tamilDays[s] ?: s.lowercase().removeSuffix("st").removeSuffix("nd").removeSuffix("rd").removeSuffix("th").toIntOrNull()

    private val weekdays = listOf("monday|mon|திங்கட்கிழமை|திங்கள்கிழமை|திங்கள்", "tuesday|tue|tues|செவ்வாய்க்கிழமை|செவ்வாய்கிழமை|செவ்வாய்", "wednesday|wed|புதன்கிழமை|புதன்", "thursday|thu|thurs|வியாழக்கிழமை|வியாழன்கிழமை|வியாழன்", "friday|fri|வெள்ளிக்கிழமை|வெள்ளிகிழமை|வெள்ளி", "saturday|sat|சனிக்கிழமை|சனிகிழமை|சனி", "sunday|sun|ஞாயிற்றுக்கிழமை|ஞாயித்துக்கிழமை|ஞாயிறு")
    private val weekdayOf = weekdays.map { r(it) }
    private val WEEKDAY = "(?:monday|tuesday|wednesday|thursday|friday|saturday|sunday|${weekdays.joinToString("|") { l -> l.split('|').filter { it.endsWith("கிழமை") }.joinToString("|") }})"
    /** These are other words too ("sat", "வெள்ளி" is silver), so they need "next" or "on" in front of them. */
    private val ANY_WEEKDAY = "(?:${weekdays.flatMap { it.split('|') }.sortedByDescending { it.length }.joinToString("|")})"
    private fun weekday(s: String) = DayOfWeek.of(weekdayOf.indexOfFirst { it.matches(s) } + 1)

    private const val COUNT = "\\d{1,3}|an?|one|two|three|four|five|six|seven|eight|nine|ten|eleven|twelve|fifteen|twenty|thirty|a couple of|ஒரு|ஒரே"
    private fun count(s: String): Int? = when (s.lowercase()) { "a", "an", "ஒரு", "ஒரே" -> 1; "a couple of" -> 2; else -> Times.number(s)?.toInt() }

    private val yearly = r("\\b(?:birth ?days?|b'?days?|anniversar(?:y|ies)|born|every year|yearly)\\b|பிறந்த|திருமண நாள்|கல்யாண நாள்|ஒவ்வொரு (?:வருஷ|வருட|ஆண்டு)")
    /** The day is over, when these are said. Not "booked" or "moved", which can lead to a day that is still to come. */
    private val past = r("\\b(?:was|were|paid|bought|sent|went|met|joined|submitted|finished|completed|visited|started|gave|took|serviced|changed|replaced|installed|received|ordered|born|last)\\b|(?:னேன்|ட்டேன்|ந்தேன்|ந்தது|னது|ச்சு|ட்டது)$E")
    private val coming = r("\\b(?:is|are|will|next|due|by|until|till)\\b")

    private class Rule(val find: Regex, val absolute: Boolean, val day: (MatchResult, LocalDate, Boolean) -> NoteDay?)
    private fun relative(p: String, days: Long) = Rule(r("$B(?:$p)$E"), false) { m, now, _ -> NoteDay(m.value, now.plusDays(days)) }

    private fun dated(said: String, d: Int?, m: Int, y: String, now: LocalDate, over: Boolean): NoteDay? {
        if (d == null || m !in 1..12) return null
        fun on(year: Int) = runCatching { LocalDate.of(year, m, d) }.getOrNull()
        if (y.isNotEmpty()) return on(y.toInt().let { if (it < 100) 2000 + it else it })?.let { NoteDay(said, it) }
        // 29 February isn't in every year
        val near = (-4..4).mapNotNull { on(now.year + it) }
        return (if (over) near.lastOrNull { !it.isAfter(now) } else near.firstOrNull { !it.isBefore(now) })?.let { NoteDay(said, it) }
    }
    private fun ofMonth(said: String, d: Int?, now: LocalDate, over: Boolean): NoteDay? {
        if (d == null || d !in 1..31) return null
        val near = (-2L..2L).mapNotNull { now.withDayOfMonth(1).plusMonths(it).let { f -> runCatching { f.withDayOfMonth(d) }.getOrNull() } }
        return (if (over) near.lastOrNull { !it.isAfter(now) } else near.firstOrNull { !it.isBefore(now) })?.let { NoteDay(said, it) }
    }
    private fun shift(now: LocalDate, n: Int, unit: String): LocalDate = when {
        r("week|வார").containsMatchIn(unit) -> now.plusWeeks(n.toLong())
        r("month|மாத|மாச").containsMatchIn(unit) -> now.plusMonths(n.toLong())
        r("year|வருட|வருஷ|ஆண்ட").containsMatchIn(unit) -> now.plusYears(n.toLong())
        else -> now.plusDays(n.toLong())
    }
    private const val UNIT = "days?|weeks?|months?|years?"
    private const val TAMIL_UNIT = "நாள்|நாட்கள்|நாளில்|நாள்ல|நாட்களில்|நாட்களுக்கு|நாளைக்கு|வாரம்|வாரங்கள்|வாரத்தில்|வாரத்துல|வாரத்துக்கு|மாதம்|மாதத்தில்|மாசம்|மாசத்துல|மாதங்கள்|வருடம்|வருஷம்|ஆண்டு"

    private val rules = listOf(
        Rule(r("(?<![\\d./-])($YEAR)-(\\d{1,2})-(\\d{1,2})(?![\\d-])"), true) { m, n, o -> dated(m.value, m.groupValues[3].toInt(), m.groupValues[2].toInt(), m.groupValues[1], n, o) },
        // day first, as in India
        Rule(r("(?<![\\d./-])(\\d{1,2})([/.-])(\\d{1,2})\\2($YEAR|(?<=/)\\d\\d)(?![\\d./-]\\d|\\d)"), true) { m, n, o -> dated(m.value, m.groupValues[1].toInt(), m.groupValues[3].toInt(), m.groupValues[4], n, o) },
        Rule(r("$B(?:the )?($DAY)$TH(?: of)? ($MONTH)\\.?(?:,? ($YEAR))?$E(?! (?:every|each) year)"), true) { m, n, o -> dated(m.value, day(m.groupValues[1]), month(m.groupValues[2]), m.groupValues[3], n, o) },
        Rule(r("(?<!\\b(?:i|we|you|he|she|it|they) )$B($MONTH)\\.? (?:the )?($DAY)(?![\\p{L}\\p{N}]*:)$TH(?:,? ($YEAR))?$E(?! ?[ap]\\.?m)"), true) { m, n, o -> dated(m.value, day(m.groupValues[2]), month(m.groupValues[1]), m.groupValues[3], n, o) },
        Rule(r("$B(?:in |by |from |until |till )?($MONTH),? ($YEAR)$E"), true) { m, _, _ -> month(m.groupValues[1]).let { NoteDay(m.value, LocalDate.of(m.groupValues[2].toInt(), it, 1), NoteDay.Kind.Month) } },
        Rule(r("$B(?:in|by|until|till|since) ($MONTH)$E"), true) { m, n, o -> dated(m.value, 1, month(m.groupValues[1]), "", n.withDayOfMonth(1), o)?.copy(kind = NoteDay.Kind.Month) },

        relative("(?:the )?day after tomorrow|day after tmrw|நாளை மறுநாள்|நாளைமறுநாள்|நாளை மறுதினம்|நாளன்னைக்கு|நாளன்னிக்கு|நாளான்னைக்கு", 2),
        relative("(?:the )?day before yesterday|நேற்று முன்தினம்|முந்தாநாள்|முந்தாநேத்து|நேத்து முன்னாடி நாள்", -2),
        relative("tomm?orr?ow|tmrw|tmr|நாளைக்கு|நாளைக்கி|நாளை", 1), relative("yesterday|last night|நேற்று|நேற்றைக்கு|நேத்து|நேத்திக்கு|நேத்தைக்கு", -1),
        relative("today|tonight|this (?:morning|afternoon|evening)|இன்று|இன்றைக்கு|இன்னைக்கு|இன்னிக்கு|இன்னைக்கி", 0),
        Rule(r("$B(?:in|after|within) ($COUNT)(?: more)? ($UNIT)$E(?! (?:of|before))|$B($COUNT) ($UNIT) (?:from (?:now|today)|later)$E"), false) { m, n, _ -> count(m.groupValues[1] + m.groupValues[3])?.let { NoteDay(m.value, shift(n, it, m.groupValues[2] + m.groupValues[4])) } },
        Rule(r("$B($COUNT) ($UNIT) (?:ago|back)$E"), false) { m, n, _ -> count(m.groupValues[1])?.let { NoteDay(m.value, shift(n, -it, m.groupValues[2])) } },
        Rule(r("$B(?:இன்னும் )?($COUNT|$TAMIL_DAY) ($TAMIL_UNIT)(?: (கழித்து|கழிச்சு|பிறகு|அப்புறம்|முன்$T|முன்னாடி|ஆச்சு))?$E"), false) { m, n, _ ->
            // "இரண்டு நாள்" alone is a length
            val after = m.groupValues[3]
            if (after.isEmpty() && !r("(?:ில்|ல்ல|ள்ல|துல|த்தில்)$").containsMatchIn(m.groupValues[2])) null else count(m.groupValues[1])?.let { NoteDay(m.value, shift(n, if (after.startsWith("முன்") || after == "ஆச்சு") -it else it, m.groupValues[2])) }
        },
        Rule(r("$B(?:on )?($ANY_WEEKDAY)(?: of)? next week$E|${B}next week(?: on)? ($ANY_WEEKDAY)$E|${B}அடுத்த வாரம் ($ANY_WEEKDAY)$E"), false) { m, n, _ -> NoteDay(m.value, monday(n).plusWeeks(1).plusDays(weekday(m.groupValues.drop(1).first { it.isNotEmpty() }).value - 1L)) },
        Rule(r("$B(next|this|last|coming|அடுத்த|இந்த|போன|கடந்த|வரும்|வர) (week ?end|week|month|year|வார|மாத|மாச|வருட|வருஷ|ஆண்ட)$T$E"), false) { m, n, _ ->
            val by = when (m.groupValues[1].lowercase()) { "this", "இந்த" -> 0L; "last", "போன", "கடந்த" -> -1L; else -> 1L }
            val u = m.groupValues[2].lowercase()
            when {
                // "the coming weekend" is the one ahead, "next weekend" means either for different people: the note's words stay
                u.startsWith("week") && u.endsWith("end") -> if (by == 1L && m.groupValues[1].equals("next", true)) null else NoteDay(m.value, monday(n).plusWeeks(minOf(by, 0)).plusDays(5))
                u == "week" || u == "வார" -> NoteDay(m.value, monday(n).plusWeeks(by), NoteDay.Kind.Week)
                u == "month" || u == "மாத" || u == "மாச" -> NoteDay(m.value, n.withDayOfMonth(1).plusMonths(by), NoteDay.Kind.Month)
                else -> NoteDay(m.value, n.withDayOfYear(1).plusYears(by), NoteDay.Kind.Year)
            }
        },
        Rule(r("$B(?:(on|this|next|coming|last|by|before|until|till|from|அடுத்த|வரும்|வர|இந்த|போன|கடந்த) )($ANY_WEEKDAY)(?:ன்று|யன்று|யில்)?$E(?!s$E)"), false) { m, n, o -> weekdayFrom(m.value, m.groupValues[1], m.groupValues[2], n, o) },
        Rule(r("(?<!\\b(?:the|my|our|his|her|their|a|every|each|ஒவ்வொரு) )$B($WEEKDAY)(?:ன்று|யன்று|யில்)?$E(?=\\s*(?:$|[,.;!)]|(?:at|to|for|by|in|with|and|before|after|morning|afternoon|evening|night|is|\\d|காலை|மாலை|மதியம்|இரவு|[\u0B80-\u0BFF]))|(?<=கிழமை))"), false) { m, n, o -> weekdayFrom(m.value, "", m.groupValues[1], n, o) },
        Rule(r("$B(?:on|by|before|until|till|from) (?:the (?=\\p{L}*\\d|\\p{L})|(?=\\d{1,2}\\p{L}))($DAY)$E(?= *(?:$|[,.;!)]|(?:at|and|morning|evening|night|with|for|to|this month|of this month)$E))"), true) { m, n, o -> ofMonth(m.value, day(m.groupValues[1]), n, o) },
        Rule(r("$B($DAY)(?: ?-?(?:ஆம்|ம்|ஆவது|வது|ந்))? ?(?:தேதி|ந்தேதி|ஆந்தேதி)$T$E"), true) { m, n, o -> ofMonth(m.value, day(m.groupValues[1]), n, o) },
    )
    private fun monday(d: LocalDate) = d.minusDays(d.dayOfWeek.value - 1L)
    private fun weekdayFrom(said: String, lead: String, name: String, now: LocalDate, over: Boolean): NoteDay {
        val w = weekday(name); val back = lead.lowercase() in setOf("last", "போன", "கடந்த") || over && lead.lowercase() !in setOf("next", "this", "coming", "by", "அடுத்த", "வரும்", "வர", "இந்த")
        // never today: for that one says "today"
        val d = if (back) (1L..7L).map { now.minusDays(it) } else (1L..7L).map { now.plusDays(it) }
        return NoteDay(said, d.first { it.dayOfWeek == w })
    }

    /** The days in [text], in the order in which they are said, at most four. */
    fun find(text: String, today: LocalDate): List<NoteDay> {
        val over = past.containsMatchIn(text) && !coming.containsMatchIn(text) || r("\\bborn\\b").containsMatchIn(text)
        val again = yearly.containsMatchIn(text)
        var s = text
        val found = mutableListOf<Triple<IntRange, NoteDay, Boolean>>()
        for (rule in rules) for (m in rule.find.findAll(s).toList()) {
            if ('\u0001' in m.value) continue
            val d = rule.day(m, today, over) ?: continue
            found += Triple(m.range, d.copy(said = m.value.trim().trimEnd(','), yearly = again && rule.absolute && d.kind == NoteDay.Kind.Day), rule.absolute)
            s = s.replaceRange(m.range, "\u0001".repeat(m.value.length))
        }
        found.sortBy { it.first.first }
        // "Tuesday, 2 February" is one day
        val kept = found.filterIndexed { i, (range, _, absolute) -> absolute || listOfNotNull(found.getOrNull(i - 1), found.getOrNull(i + 1)).none { (other, _, sure) -> sure && r("^[ ,(]*(?:the )?$").matches(text.substring(minOf(range.last, other.last) + 1, maxOf(range.first, other.first))) && r(ANY_WEEKDAY).containsMatchIn(text.substring(range.first, range.last + 1)) } }
        return kept.map { it.second }.distinctBy { it.date to it.kind }.take(4)
    }

    /** [text] without the words for days: what a note is about, and not when. */
    fun without(text: String): String { var s = text; for (rule in rules) s = rule.find.replace(s, " "); return s }

    // ---- in words ----
    private val TAMIL_DAYS = listOf("திங்கட்கிழமை", "செவ்வாய்க்கிழமை", "புதன்கிழமை", "வியாழக்கிழமை", "வெள்ளிக்கிழமை", "சனிக்கிழமை", "ஞாயிற்றுக்கிழமை")
    private val TAMIL_MONTHS = listOf("ஜனவரி", "பிப்ரவரி", "மார்ச்", "ஏப்ரல்", "மே", "ஜூன்", "ஜூலை", "ஆகஸ்ட்", "செப்டம்பர்", "அக்டோபர்", "நவம்பர்", "டிசம்பர்")
    private fun format(d: LocalDate, p: String) = d.format(DateTimeFormatter.ofPattern(p, Locale.ENGLISH))

    /** "2 February 2027" */
    fun short(d: LocalDate, tamil: Boolean) = if (tamil) "${TAMIL_MONTHS[d.monthValue - 1]} ${d.dayOfMonth}, ${d.year}" else format(d, "d MMMM yyyy")

    /** "Tuesday, 2 February 2027" */
    fun long(n: NoteDay, today: LocalDate, tamil: Boolean): String {
        val d = n.next(today)
        return when (n.kind) {
            NoteDay.Kind.Day -> if (tamil) "${TAMIL_DAYS[d.dayOfWeek.value - 1]}, ${short(d, true)}" else format(d, "EEEE, d MMMM yyyy")
            NoteDay.Kind.Week -> if (tamil) "${short(d, true)} முதல் ஒரு வாரம்" else "the week from ${format(d, "EEEE, d MMMM yyyy")}"
            NoteDay.Kind.Month -> if (tamil) "${TAMIL_MONTHS[d.monthValue - 1]} ${d.year}" else format(d, "MMMM yyyy")
            NoteDay.Kind.Year -> "${d.year}"
        }
    }

    /** "in 38 days", or nothing for a week, a month and a year. */
    fun away(n: NoteDay, today: LocalDate, tamil: Boolean): String {
        if (n.kind != NoteDay.Kind.Day) return ""
        val days = ChronoUnit.DAYS.between(today, n.next(today))
        return when {
            days == 0L -> if (tamil) "இன்று" else "today"
            days == 1L -> if (tamil) "நாளை" else "tomorrow"
            days == -1L -> if (tamil) "நேற்று" else "yesterday"
            days > 0 -> if (tamil) "இன்னும் $days நாட்கள்" else "in $days days"
            else -> if (tamil) "${-days} நாட்களுக்கு முன்" else "${-days} days ago"
        }
    }
    fun isOver(n: NoteDay, today: LocalDate) = when (n.kind) { NoteDay.Kind.Day -> n.next(today).isBefore(today); NoteDay.Kind.Week -> n.date.plusDays(6).isBefore(today); NoteDay.Kind.Month -> n.date.plusMonths(1).minusDays(1).isBefore(today); NoteDay.Kind.Year -> n.date.year < today.year }
}
