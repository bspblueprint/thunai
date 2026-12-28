package com.bspblueprint.aihelper.phone

import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.TimeZone

/** "What time is it in London?" from the phone's own clock and its table of time zones. A model has no clock. A plain rule, free of Android. */
object WorldTime {
    private fun r(p: String) = Regex(p, RegexOption.IGNORE_CASE)
    private val zones: Map<String, String> = """
        Asia/Kolkata|india chennai mumbai delhi bengaluru bangalore kolkata hyderabad madurai coimbatore|Europe/London|london uk england britain united_kingdom manchester scotland edinburgh birmingham|America/New_York|new_york nyc boston washington florida miami atlanta toronto virginia new_jersey|America/Chicago|chicago texas dallas houston austin
        America/Denver|denver colorado|America/Phoenix|arizona phoenix|America/Los_Angeles|los_angeles california san_francisco san_jose sunnyvale seattle silicon_valley bay_area las_vegas|America/Vancouver|vancouver|Asia/Dubai|dubai uae abu_dhabi sharjah oman muscat|Asia/Qatar|qatar doha|Asia/Kuwait|kuwait|Asia/Riyadh|saudi saudi_arabia riyadh jeddah|Asia/Bahrain|bahrain
        Asia/Singapore|singapore|Asia/Kuala_Lumpur|malaysia kuala_lumpur|Asia/Colombo|sri_lanka colombo|Asia/Tokyo|japan tokyo osaka|Asia/Seoul|korea south_korea seoul|Asia/Shanghai|china beijing shanghai shenzhen|Asia/Hong_Kong|hong_kong|Asia/Taipei|taiwan taipei|Asia/Bangkok|thailand bangkok|Asia/Jakarta|jakarta|Asia/Manila|philippines manila|Asia/Dhaka|bangladesh dhaka|Asia/Karachi|pakistan karachi|Asia/Kathmandu|nepal kathmandu
        Australia/Sydney|sydney melbourne canberra|Australia/Brisbane|brisbane|Australia/Perth|perth|Australia/Adelaide|adelaide|Pacific/Auckland|new_zealand auckland wellington|Europe/Paris|paris france|Europe/Berlin|germany berlin munich frankfurt|Europe/Amsterdam|amsterdam netherlands holland|Europe/Zurich|switzerland zurich geneva|Europe/Rome|italy rome milan|Europe/Madrid|spain madrid barcelona|Europe/Dublin|ireland dublin
        Europe/Stockholm|sweden stockholm|Europe/Oslo|norway oslo|Europe/Copenhagen|denmark copenhagen|Europe/Helsinki|finland helsinki|Europe/Moscow|moscow|Europe/Istanbul|turkey istanbul|Asia/Jerusalem|israel tel_aviv jerusalem|Africa/Cairo|egypt cairo|Africa/Johannesburg|south_africa johannesburg cape_town|Africa/Nairobi|kenya nairobi|Africa/Lagos|nigeria lagos|America/Sao_Paulo|sao_paulo brazil
    """.trim().split(Regex("\\||\\n\\s*")).map { it.trim() }.chunked(2).flatMap { (zone, names) -> names.split(' ').map { it.replace('_', ' ') to zone } }.toMap()
    private val place = zones.keys.sortedByDescending { it.length }.joinToString("|", "(?:the )?(", ")")
    private const val HEY = "^(?:(?:hey|hi|ok|okay|so|and|please|thunai|tell me|can you tell me|do you know|show me)[ ,]+)*"
    private val asks = listOf(
        r("$HEY(?:what(?:'s| is|s)? )?(?:the )?(?:current |local |exact )?time(?: is it| now)?(?: right now| now)? (?:in|at) $place(?: (?:now|right now|currently|please|today))*$"),
        r("$HEY(?:what|which) time (?:is it |is |it is )?(?:now |right now |currently )?in $place(?: (?:now|right now|currently|is it|please))*$"),
        r("$HEY(?:what(?:'s| is) (?:the )?)?$place(?:'s)? (?:current |local )?time(?: (?:now|right now|please))*$"),
    )
    private val gap = r("$HEY(?:what(?:'s| is) |how much is )?(?:the )?time (?:difference|gap) (?:between|from) $place (?:and|to) $place$|$HEY(?:what(?:'s| is) |how much is )?(?:the )?time (?:difference|gap) (?:with|to|in) $place$")

    private fun long(minutes: Int) = Math.abs(minutes).let { m -> listOfNotNull(if (m >= 60) "${m / 60} hour${if (m / 60 == 1) "" else "s"}" else null, if (m % 60 > 0) "${m % 60} minutes" else null).joinToString(" ") }
    private fun name(s: String) = s.lowercase().split(' ').joinToString(" ") { w -> if (w in setOf("uk", "uae", "nyc")) w.uppercase() else w.replaceFirstChar(Char::uppercase) }

    fun answer(question: String, at: Long, here: TimeZone, clock24: Boolean = false): String? {
        val q = question.trim().trimEnd('?', '.', '!', ' ').replace('\u2019', '\'').replace(Regex("\\s+"), " ")
        if (q.length > 80) return null
        val now = Instant.ofEpochMilli(at)
        fun offset(zone: ZoneId) = zone.rules.getOffset(now).totalSeconds / 60
        fun zone(s: String) = ZoneId.of(zones.getValue(s.lowercase()))
        gap.find(q)?.let { m ->
            val (a, b, c) = m.destructured; val (x, y) = if (c.isEmpty()) a to b else "" to c
            val d = offset(zone(y)) - (if (x.isEmpty()) offset(here.toZoneId()) else offset(zone(x)))
            val other = if (x.isEmpty()) "your phone's time" else name(x)
            return if (d == 0) "${name(y)} has the same time as $other." else "${name(y)} is ${long(d)} ${if (d > 0) "ahead of" else "behind"} $other now."
        }
        val said = asks.firstNotNullOfOrNull { it.find(q)?.groupValues?.get(1) } ?: return null
        val z = zone(said); val t = now.atZone(z); val d = offset(z) - offset(here.toZoneId())
        return "It is ${t.format(DateTimeFormatter.ofPattern(if (clock24) "HH:mm" else "h:mm a", Locale.ENGLISH)).uppercase()} in ${name(said)}, ${t.format(DateTimeFormatter.ofPattern("EEEE d MMMM", Locale.ENGLISH))}." +
            if (d == 0) "" else " That is ${long(d)} ${if (d > 0) "ahead of" else "behind"} your phone's time."
    }
}
