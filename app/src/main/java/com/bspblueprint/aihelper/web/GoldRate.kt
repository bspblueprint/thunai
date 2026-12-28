package com.bspblueprint.aihelper.web


/**
 * The price of gold and silver as jewellers in India sell it. The world price in dollars is a good deal lower: it is without Indian duty.
 *
 * Bhavflow (bhavflow.com) shows the rate that the city's association of jewellers put on its board today, and a rate of its own for all of India, which
 * it gives away as open data (CC BY 4.0). On a day when Chennai's jewellers put up nothing new, as on a Sunday, it shows only its own estimate, which is
 * below what the shops ask. Then the association's own page, cwja.org.in, has the rate that is still in force.
 */
object GoldRate {
    private fun r(p: String) = Regex(p, RegexOption.IGNORE_CASE)

    /** The cities with a page, by their name in its address. */
    private val pages = mapOf("chennai" to "Chennai", "coimbatore" to "Coimbatore", "madurai" to "Madurai", "bengaluru" to "Bengaluru", "mysuru" to "Mysuru", "hyderabad" to "Hyderabad", "mumbai" to "Mumbai", "delhi" to "Delhi", "kolkata" to "Kolkata", "ahmedabad" to "Ahmedabad", "lucknow" to "Lucknow", "kerala" to "Kerala")
    private val otherNames = mapOf("bangalore" to "bengaluru", "mysore" to "mysuru", "madras" to "chennai", "bombay" to "mumbai", "calcutta" to "kolkata", "new delhi" to "delhi", "tamil nadu" to "chennai", "tamilnadu" to "chennai", "covai" to "coimbatore", "kochi" to "kerala", "cochin" to "kerala")
    /** Someone who names no city gets this one, and the answer says so. */
    const val HOME = "Chennai"
    const val INDIA = "India"

    private val named = r("\\b(?:in |at |for )?(${(pages.keys + otherNames.keys).sortedByDescending { it.length }.joinToString("|")})(?:'s)?\\b")
    private val inPlace = r("\\b(?:in|at)\\s+(\\p{L}{3,20})\\b(?!\\s*(?:gold|silver|carat|karat))")
    private val noPlace = "rupees rupee inr gram grams the market shops shop this carat karat total tamil english dollars dollar detail details pure indian per sovereign sovereigns pavan kilo week month year".split(' ').toSet()

    /** The city in [q], "India", or null when it names none. */
    fun city(q: String): String? {
        named.find(q)?.groupValues?.get(1)?.lowercase()?.let { return pages[otherNames[it] ?: it] }
        return inPlace.findAll(q).map { it.groupValues[1] }.firstOrNull { it.lowercase() !in noPlace }?.replaceFirstChar { it.uppercase() }
    }
    fun withoutCity(q: String) = inPlace.replace(named.replace(q, " ")) { if (it.groupValues[1].lowercase() in noPlace) it.value else " " }

    private val spoken = listOf(r("\\btwenty[ -]?two\\b") to "22", r("\\btwenty[ -]?four\\b") to "24", r("\\beighteen\\b") to "18", r("\\bfourteen\\b") to "14")
    private val carats = r("\\b(24|23|22|21|20|18|14|10|9)[ -]?(?:carats?|karats?|carots?|carrots?|car(?:r)?ets?|ct|kt|k)\\b")
    private val purity = r("\\b(999|995|916|750)\\b(?= *(?:gold|hallmark|purity|kdm|$))|\\bpure gold\\b")

    /** "Twenty two carat" as "22 carat": speech to text writes both. */
    fun digits(q: String) = spoken.fold(q) { s, (p, n) -> p.replace(s, n) }
    fun carat(q: String): Int? = carats.find(q)?.groupValues?.get(1)?.toInt() ?: purity.find(q)?.let { when (it.groupValues[1]) { "916" -> 22; "750" -> 18; else -> 24 } }
    fun withoutCarat(q: String) = purity.replace(carats.replace(q, " "), " ")

    /** Null when the site has no page for [city]. */
    fun page(city: String): String? = pages.entries.firstOrNull { it.value == city }?.let { "https://bhavflow.com/gold-rate/${it.key}/" }
    const val ALL_INDIA = "https://bhavflow.com/open-data/bhavflow-daily-rates.json"
    /** The Chennai jewellers' own page. */
    const val ASSOCIATION = "https://www.cwja.org.in/"
    private const val ASSOCIATION_NAME = "Chennai Wholesale Jewellers Association (cwja.org.in)"

    /** Rupees for a gram, by carat. [board] is true for the rate of the city's jewellers, false for the one for all of India. [time] is as it was printed, "9:14 AM". */
    data class Rate(val place: String, val board: Boolean, val day: String, val time: String?, val gold: Map<Int, Double>, val silver: Double?, /** Who it was read from, when not Bhavflow. */ val source: String? = null)

    private fun number(s: String) = s.replace(",", "").toDoubleOrNull()

    /** The jewellers' rate from a city's page, or null when none is on it today. */
    fun readCity(html: String, city: String): Rate? {
        val t = Page.text(html)
        val head = Regex("[A-Z]{3,8} board rate, (\\d{1,2} \\p{L}{3,9}) \\d{4}(?:, (\\d{1,2}:\\d{2}) ?([ap]m))?").find(t) ?: return null
        // the first numbers after the heading are the board's
        val table = t.substring(head.range.last + 1).take(1200)
        fun row(p: String) = Regex("$p\\s*₹\\s*([0-9,]+(?:\\.[0-9]+)?)").find(table)?.groupValues?.get(1)?.let(::number)?.takeIf { it > 0 }
        val gold = listOf(24, 22, 18).mapNotNull { c -> row("${c}K gold, per 10 g")?.let { c to it / 10 } }.toMap()
        if (gold.isEmpty()) return null
        return Rate(city, true, longDay(head.groupValues[1]), head.groupValues[2].takeIf { it.isNotEmpty() }?.let { it + " " + head.groupValues[3].uppercase() }, gold, row("Silver, per kg")?.let { it / 1000 })
    }

    /**
     * The rate on the association's own page: 22 and 18 carat and silver for a gram, with the time it was put up. Null when the page doesn't read as
     * expected, or when its rate is older than a long weekend with a holiday: then it isn't what the shops ask.
     */
    fun readAssociation(html: String, today: java.time.LocalDate): Rate? {
        val t = Page.text(html)
        fun value(p: String) = Regex(p, RegexOption.IGNORE_CASE).find(t)?.groupValues?.get(1)?.let(::number)
        // a gram, so: between a few thousand and a lakh
        fun gold(c: Int) = value("Gold\\s*$c\\s*K(?:t|arat)?[^0-9]{0,20}([0-9][0-9,]*(?:\\.[0-9]+)?)")?.takeIf { it in 2_000.0..100_000.0 }
        val twentyTwo = gold(22) ?: return null
        val at = Regex("Update Time\\s*:?\\s*(\\d{1,2})-(\\d{1,2})-(\\d{4})\\s+(\\d{1,2}):(\\d{2})(?::\\d{2})?\\s*([ap]m)?", RegexOption.IGNORE_CASE).find(t) ?: return null
        val (d, m, y, hour, minute, half) = at.destructured
        val day = runCatching { java.time.LocalDate.of(y.toInt(), m.toInt(), d.toInt()) }.getOrNull() ?: return null
        if (day.isBefore(today.minusDays(5)) || day.isAfter(today.plusDays(1))) return null
        val silver = value("Gm\\s*Silver[^0-9]{0,20}([0-9][0-9,]*(?:\\.[0-9]+)?)")?.takeIf { it in 20.0..5_000.0 }
        return Rate(HOME, true, "${day.dayOfMonth} ${MONTHS[day.monthValue - 1]}", "${hour.toInt()}:$minute" + if (half.isEmpty()) "" else " " + half.uppercase(),
            listOfNotNull(22 to twentyTwo, gold(18)?.let { 18 to it }).toMap(), silver, ASSOCIATION_NAME)
    }

    /** Whether a jewellers' rate fits the estimate for all of India, when there is one: a page that was read wrong doesn't. */
    fun plausible(r: Rate, india: Rate?): Boolean {
        val theirs = r.gold[22] ?: return false; val usual = india?.gold?.get(22) ?: return true
        return theirs / usual in 0.9..1.15
    }

    /** The newest line of the open data for all of India. */
    fun readIndia(json: String): Rate? {
        val row = Regex("\\{[^{}]*\"date\"\\s*:\\s*\"(\\d{4})-(\\d{2})-(\\d{2})\"[^{}]*\\}").findAll(json).maxByOrNull { it.groupValues.drop(1).joinToString("") } ?: return null
        fun v(k: String) = Regex("\"$k\"\\s*:\\s*([0-9.]+)").find(row.value)?.groupValues?.get(1)?.toDoubleOrNull()?.takeIf { it > 0 }
        val gold = listOf(24, 22, 18).mapNotNull { c -> v("gold${c}_inr_per_10g")?.let { c to it / 10 } }.toMap()
        if (gold.isEmpty()) return null
        return Rate(INDIA, false, "${row.groupValues[3].toInt()} ${MONTHS[row.groupValues[2].toInt() - 1]}", null, gold, v("silver999_inr_per_kg")?.let { it / 1000 })
    }

    private val MONTHS = listOf("January", "February", "March", "April", "May", "June", "July", "August", "September", "October", "November", "December")
    private fun longDay(d: String) = d.split(' ').let { (n, m) -> "$n ${MONTHS.firstOrNull { it.startsWith(m.take(3), true) } ?: m}" }

    /** Rupees for a gram of [carat] gold, and whether that was worked out from another carat's rate. */
    internal fun gram(r: Rate, carat: Int): Pair<Double, Boolean> {
        r.gold[carat]?.let { return it to false }
        val (c, v) = r.gold.entries.firstOrNull { it.key == 22 } ?: r.gold.entries.first()
        return v / c * carat to true
    }

    /** The answer in words. [asked] is the city that was named, when there is no rate for it. */
    fun say(r: Rate, l: Lookup.Prices, asked: String? = null): String {
        val out = mutableListOf<String>()
        val missed = r.place == INDIA && asked != null && asked != INDIA
        // the city was named by the user, or is the one that is asked for when none is named
        val place = if (missed && l.city != null) "India (I have no rate for $asked itself)" else r.place
        val tax = if (l.gst) 1.03 else 1.0
        fun rupees(v: Double) = "₹" + MarketAnswers.number(v * tax, true, if (v * tax < 1000 && (v * tax) % 1.0 > 0.004) 2 else 0)
        fun list(perGram: Double, weights: List<Double>, gold: Boolean) = weights.map { "${rupees(perGram * it)} for ${Weight.name(it, gold)}" }.let { if (it.size == 1) it[0] else it.dropLast(1).joinToString(", ") + " and " + it.last() }
        for (i in l.of) when (i) {
            Instrument.Gold -> {
                val weights = l.grams.ifEmpty { listOf(1.0, 8.0) }
                (l.carat?.let { listOf(it) } ?: listOf(22, 24)).forEach { c ->
                    val (v, worked) = gram(r, c)
                    out += "$c carat gold in $place is ${if (worked) "about " else ""}${list(v, weights, true)}${if (worked) ", worked out from the rate for ${if (22 in r.gold) 22 else r.gold.keys.first()} carat" else ""}."
                }
            }
            Instrument.Silver -> r.silver?.let { out += "Silver in $place is ${list(it, l.grams.ifEmpty { listOf(1.0, 1000.0) }, false)}." }
            else -> {}
        }
        if (out.isEmpty()) return ""
        if (missed && l.city == null) out.add(0, "I couldn't get $asked's jewellers' rate just now, so this is lower than its shops may ask.")
        out += (if (r.board) "This is the rate of the city's jewellers' association" else "This is Bhavflow's estimate for all of India; a shop's rate can differ") + if (l.gst) ", with 3% GST added. Making charges come on top." else ". GST (3%) and making charges come on top."
        out += if (r.time != null) "Taken at ${r.time}, ${r.day}." else "Taken on ${r.day}."
        return out.joinToString(" ")
    }
}

/** The same answer as [GoldRate.say], in Tamil: a question in Tamil was answered in English. */
object GoldTamil {
    private val places = mapOf("Chennai" to "சென்னை", "Coimbatore" to "கோயம்புத்தூர்", "Madurai" to "மதுரை", "Bengaluru" to "பெங்களூரு", "Mysuru" to "மைசூரு", "Hyderabad" to "ஹைதராபாத்", "Mumbai" to "மும்பை", "Delhi" to "டெல்லி", "Kolkata" to "கொல்கத்தா", "Ahmedabad" to "அகமதாபாத்", "Lucknow" to "லக்னோ", "Kerala" to "கேரளா", GoldRate.INDIA to "இந்தியா")
    private val months = listOf("January", "February", "March", "April", "May", "June", "July", "August", "September", "October", "November", "December")

    fun weight(grams: Double, gold: Boolean): String {
        fun n(v: Double) = String.format(java.util.Locale.ENGLISH, "%.3f", v).trimEnd('0').trimEnd('.')
        if (grams >= 1000) return "${n(grams / 1000)} கிலோ"
        val sovereigns = grams / 8
        return "${n(grams)} கிராம்" + if (gold && sovereigns >= 1 && sovereigns % 1.0 == 0.0) " (${n(sovereigns)} சவரன்)" else ""
    }

    /** "26 December" as "டிசம்பர் 26". */
    private fun day(d: String): String {
        val (n, m) = d.split(' ').takeIf { it.size == 2 } ?: return d
        val i = months.indexOf(m)
        return if (i < 0) d else "${com.bspblueprint.aihelper.phone.TamilTalk.MONTHS[i]} $n"
    }

    fun say(r: GoldRate.Rate, l: Lookup.Prices, asked: String? = null): String {
        val out = mutableListOf<String>()
        val missed = r.place == GoldRate.INDIA && asked != null && asked != GoldRate.INDIA
        val place = places[r.place] ?: r.place
        val tax = if (l.gst) 1.03 else 1.0
        fun rupees(v: Double) = "₹" + MarketAnswers.number(v * tax, true, if (v * tax < 1000 && (v * tax) % 1.0 > 0.004) 2 else 0)
        fun list(perGram: Double, weights: List<Double>, gold: Boolean) = weights.joinToString(", ") { "${weight(it, gold)} ${rupees(perGram * it)}" }
        for (i in l.of) when (i) {
            Instrument.Gold -> (l.carat?.let { listOf(it) } ?: listOf(22, 24)).forEach { c ->
                val (v, worked) = GoldRate.gram(r, c)
                out += "$place, $c கேரட் தங்கம்: ${list(v, l.grams.ifEmpty { listOf(1.0, 8.0) }, true)}${if (worked) " (சுமார். ${if (22 in r.gold) 22 else r.gold.keys.first()} கேரட் விலையிலிருந்து கணக்கிட்டது)" else ""}."
            }
            Instrument.Silver -> r.silver?.let { out += "$place, வெள்ளி: ${list(it, l.grams.ifEmpty { listOf(1.0, 1000.0) }, false)}." }
            else -> {}
        }
        if (out.isEmpty()) return ""
        if (missed) out.add(0, "${places[asked] ?: asked} நகை வியாபாரிகளின் விலை இப்போது கிடைக்கவில்லை. அங்குள்ள கடைகளில் விலை இதைவிட அதிகமாக இருக்கலாம்.")
        out += (if (r.board) "இது அந்த நகர நகை வியாபாரிகள் சங்கத்தின் விலை." else "இது இந்தியா முழுவதற்குமான Bhavflow-இன் மதிப்பீடு. கடை விலை வேறுபடலாம்.") + if (l.gst) " 3% GST சேர்த்த விலை. செய்கூலி தனி." else " GST (3%), செய்கூலி தனி."
        out += "விலை எடுத்த நேரம்: " + (r.time?.let { "$it, " } ?: "") + day(r.day) + "."
        return out.joinToString(" ")
    }
}

/** Reads the text of a web page. */
internal object Page {
    private val hidden = Regex("<(script|style|svg|noscript)\\b[\\s\\S]*?</\\1>", RegexOption.IGNORE_CASE)
    private val names = mapOf("nbsp" to " ", "amp" to "&", "quot" to "\"", "apos" to "'", "lt" to "<", "gt" to ">", "rsquo" to "'", "ndash" to "–", "mdash" to "—", "minus" to "-")

    fun text(html: String): String = plain(hidden.replace(html, " ").replace(Regex("<!--[\\s\\S]*?-->"), "").replace(Regex("<[^>]+>"), " "))

    private fun plain(s: String) = Regex("&(?:#(\\d{1,7})|#x([0-9a-f]{1,6})|([a-z]+));", RegexOption.IGNORE_CASE).replace(s) { m ->
        val code = m.groupValues[1].toIntOrNull() ?: m.groupValues[2].toIntOrNull(16)
        // the replacement is taken as it is
        (if (code != null) runCatching { String(Character.toChars(code)) }.getOrDefault(" ") else names[m.groupValues[3].lowercase()] ?: m.value)
    }.replace('\u00A0', ' ').replace(Regex("\\s+"), " ").trim()

    /** From the tag with this [id] to the next [end]. */
    fun part(html: String, id: String, end: String): String? {
        val at = Regex("\\bid=[\"']${Regex.escape(id)}[\"']").find(html)?.range?.last ?: return null
        val stop = html.indexOf(end, at).let { if (it < 0) html.length else it }
        return html.substring(at + 1, stop).substringAfter('>')
    }

    /** The rows of the tables in [html], each cell as text. */
    fun rows(html: String): List<List<String>> = Regex("<tr\\b[^>]*>([\\s\\S]*?)</tr>", RegexOption.IGNORE_CASE).findAll(html).map { row ->
        Regex("<t[dh]\\b[^>]*>([\\s\\S]*?)</t[dh]>", RegexOption.IGNORE_CASE).findAll(row.groupValues[1]).map { text(it.groupValues[1]) }.toList()
    }.filter { it.isNotEmpty() }.toList()

    fun numbers(s: String): List<Double> = Regex("-?[0-9][0-9,]*(?:\\.[0-9]+)?").findAll(s).mapNotNull { it.value.replace(",", "").toDoubleOrNull() }.toList()
}
