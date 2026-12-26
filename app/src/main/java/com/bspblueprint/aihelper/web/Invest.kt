package com.bspblueprint.aihelper.web

/**
 * A part of the economy. A plan takes one company from each, so that one bad year of one trade doesn't hurt all of the money.
 *
 * [known] are big, well-known companies of it, by their NSE symbols: the ones that are looked at without Tickertape. It is only where the search begins, not a list of
 * good shares: their numbers of today decide. To change it, write another symbol of [Companies]. [codes] are Tickertape's names for its trades.
 */
enum class Sector(val title: String, internal val known: List<String>, internal val codes: List<String>, words: String) {
    Finance("finance", listOf("ICICIBANK", "HDFCBANK", "SBIN", "KOTAKBANK"), listOf("PRI", "PUB", "CUS", "ASS", "SPE", "H_F"), "financ\\w*|banks?|banking|nbfcs?"),
    It("IT", listOf("INFY", "TCS", "HCLTECH", "WIPRO"), listOf("ISC", "S_S", "AS", "O_S"), "information technology|software|tech|technology|i\\.?t\\.? (?:sector|stocks?|shares?|compan(?:y|ies)|services)"),
    Fmcg("everyday goods", listOf("HINDUNILVR", "ITC", "NESTLEIND", "BRITANNIA"), listOf("F_F", "F_H", "F_P", "F_T", "P_M", "T_C", "SOF"), "fmcg|f m c g|consumer(?: goods)?|food"),
    Pharma("medicine", listOf("SUNPHARMA", "CIPLA", "DRREDDY", "LUPIN"), listOf("PHA", "BIO", "H_D", "LLS"), "pharma\\w*|medicines?|health ?care|hospitals?"),
    Auto("vehicles", listOf("M&M", "BAJAJ-AUTO", "HEROMOTOCO", "MARUTI"), listOf("FOW", "TWW", "THW", "T_B", "TRA", "AUP"), "auto|autos|automobiles?|automotive|vehicles?|cars?"),
    Metals("metals and mining", listOf("HINDALCO", "HINDZINC", "COALINDIA", "TATASTEEL"), listOf("I_S", "STL", "MEA", "MEI", "MEO", "MEL", "MIC", "MID", "MII"), "metals?|mining|steel"),
    Telecom("telecom", listOf("BHARTIARTL", "INDUSTOWER"), listOf("T_S", "T_I"), "telecom\\w*|telephone"),
    Defence("defence", listOf("BEL", "HAL"), listOf("ADE", "SHI"), "defen[cs]e|aerospace"),
    Energy("energy", listOf("POWERGRID", "NTPC", "ONGC"), listOf("OEP", "ORM", "P_G", "PTD", "G_D"), "energy|power|oil|gas|electricity");

    internal val said = Regex("\\b(?:$words)\\b", RegexOption.IGNORE_CASE)

    companion object {
        /** By what Tickertape and Screener.in call a trade, as "Consumer Discretionary / Four Wheelers". The narrow names come first: a maker of planes is also in "capital goods". */
        private val names = listOf(
            Defence to "aerospace|defen[cs]e|shipbuilding", Telecom to "telecom\\w*", Auto to "automobiles?|auto|(?:two|three|four) wheelers|2/3 wheelers|trucks|tractors|passenger cars?", Metals to "metals?|steel|iron|mining|alumini?um|copper|zinc",
            Finance to "financials?|banks?|insurance|finance|asset management", It to "information technology|it|software", Pharma to "health ?care|pharmaceuticals?|hospitals?|biotech\\w*", Fmcg to "consumer staples|fmcg|fast moving consumer goods", Energy to "energy|power|oil|gas|utilities",
        ).map { (s, w) -> s to Regex("\\b(?:$w)\\b", RegexOption.IGNORE_CASE) }
        fun named(kind: String): Sector? = names.firstOrNull { it.second.containsMatchIn(kind) }?.first
    }
}

/** Understands "I want to invest 25k", "I have 1,000 rupees today, which stocks should I buy?", and what is asked after that. */
object InvestQuestion {
    private fun r(p: String) = Regex(p, RegexOption.IGNORE_CASE)

    // ---- amounts and times ----
    private val small = mapOf("one" to 1, "two" to 2, "three" to 3, "four" to 4, "five" to 5, "six" to 6, "seven" to 7, "eight" to 8, "nine" to 9, "ten" to 10, "eleven" to 11, "twelve" to 12, "thirteen" to 13, "fourteen" to 14, "fifteen" to 15, "sixteen" to 16, "seventeen" to 17, "eighteen" to 18, "nineteen" to 19)
    private val tens = mapOf("twenty" to 20, "thirty" to 30, "forty" to 40, "fourty" to 40, "fifty" to 50, "sixty" to 60, "seventy" to 70, "eighty" to 80, "ninety" to 90)
    private val count = "(?:(?:${tens.keys.joinToString("|")})(?:[ -](?:${small.keys.take(9).joinToString("|")}))?|${small.keys.sortedByDescending { it.length }.joinToString("|")}|an?)"
    private val spoken = r("\\b$count(?=(?: hundred)? (?:hundred|thousand|lakhs?|lacs?|crores?|rupees|years?|months?|weeks?)\\b)(?: hundred\\b)?")
    private fun value(words: String): Int = words.lowercase().split(' ', '-').fold(0) { v, w -> if (w == "hundred") maxOf(v, 1) * 100 else v + (small[w] ?: tens[w] ?: if (w == "a" || w == "an") 1 else 0) }
    private val tamil = listOf(
        r("(?<!\\p{L})(?:இருபத்தி ?ஐந்தாயிர|இருபத்தி ?அஞ்சாயிர)[\\p{L}\\p{M}]*") to "25000 ரூபாய்", r("(?<!\\p{L})பத்தாயிர[\\p{L}\\p{M}]*") to "10000 ரூபாய்", r("(?<!\\p{L})(?:ஐந்தாயிர|அஞ்சாயிர)[\\p{L}\\p{M}]*") to "5000 ரூபாய்", r("(?<!\\p{L})(?:ஐம்பதாயிர|அம்பதாயிர)[\\p{L}\\p{M}]*") to "50000 ரூபாய்",
        r("(?<!\\p{L})இருபதாயிர[\\p{L}\\p{M}]*") to "20000 ரூபாய்", r("(?<!\\p{L})(?:ஐநூறு|ஐந்நூறு)") to "500", r("(?<!\\p{L})(?:ஒரு )?லட்ச[\\p{L}\\p{M}]*") to "1 lakh", r("(?<=\\d )ஆயிர[\\p{L}\\p{M}]*") to "thousand", r("(?<!\\p{L})(?:ஓர் )?ஆயிர[\\p{L}\\p{M}]*") to "1000 ரூபாய்",
    )
    /** Numbers in words as numbers in digits: "twenty five thousand" is "25 thousand". */
    internal fun digits(q: String) = tamil.fold(spoken.replace(q.replace('\u00a0', ' ')) { value(it.value).toString() }) { s, (p, n) -> p.replace(s, n) }

    private val money = r("(₹|\\brs\\.?|\\binr)?\\s*(?<![\\p{L}\\d.,])(\\d[\\d,]*(?:\\.\\d+)?)\\s*(k|thousand|lakhs?|lacs?|crores?|cr)?(?![\\p{L}\\d%])\\s*(rupees?|rs\\b\\.?|inr|/-|ரூபாய[\\p{L}\\p{M}]*|ரூபா)?")
    private val notMoney = r("^\\s*(?:-|to \\d+)?\\s*(?:%|percent|years?|yrs?|months?|weeks?|days?|stocks?|shares?|compan|picks?|good|best|ஆண்டு|வருட|மாத|பங்கு)")
    private fun moneyIn(q: String): List<Pair<IntRange, Double>> = money.findAll(q).mapNotNull { m ->
        val (before, n, unit, after) = m.destructured
        val v = (n.replace(",", "").toDoubleOrNull() ?: return@mapNotNull null) * when (unit.lowercase().take(2)) { "k", "th" -> 1e3; "la" -> 1e5; "cr" -> 1e7; else -> 1.0 }
        val sure = before.isNotEmpty() || after.isNotEmpty() || unit.isNotEmpty()
        if (!sure && (v < 100 || notMoney.containsMatchIn(q.substring(m.range.last + 1)) || v in 1990.0..2060.0 && ',' !in n)) null else m.range to v
    }.toList()

    /** The amount of money in [q], if there is one. */
    internal fun amount(q: String) = moneyIn(digits(q)).lastOrNull()?.second

    private val time = r("(\\d+(?:\\.\\d+)?)\\s*(?:(?:-|to|or)\\s*\\d+\\s*)?(years?|yrs?|months?|weeks?|days?|வருட[\\p{L}\\p{M}]*|ஆண்டு[\\p{L}\\p{M}]*|மாத[\\p{L}\\p{M}]*)")
    private val soon = r("\\bshort[- ]?term\\b|\\bintra ?day\\b|\\bday trad\\w+|\\bswing\\b|\\bquick (?:profit|money|gain)s?\\b|\\bsell (?:it |them )?(?:tomorrow|next (?:week|month))\\b|குறுகிய கால")
    private fun years(q: String): Double? = time.find(q)?.let { m -> m.groupValues[1].toDouble() / when (m.groupValues[2].lowercase().take(1)) { "m", "ம" -> 12.0; "w" -> 52.0; "d" -> 365.0; else -> 1.0 } } ?: if (soon.containsMatchIn(q)) 0.5 else null

    // ---- what is meant ----
    private val invest = r("\\binvest(?:ing|ment|ments)?\\b|\\bportfolio\\b|முதலீடு|இன்வெஸ்ட்")
    private val shares = r("\\b(?:stocks?|shares?|equity|equities|share market|stock market)\\b|பங்கு|ஷேர்|ஸ்டாக்")
    private val choose = r("\\b(?:which|what|suggest|recommend|pick|choose|find|give|show|tell|list|best|good|top|any|some)\\b.*\\b(?:stocks?|shares?|compan(?:y|ies))\\b.*\\b(?:buy|buying|invest\\w*|pick|purchase|hold|long[- ]term|\\d+ years?)\\b|\\b(?:suggest|recommend|pick|choose)\\b.*\\b(?:stocks?|shares?)\\b|\\bwhere (?:should|can|do|could|shall) i invest\\b|\\b(?:best|good|right) (?:stocks?|shares?)(?: (?:today|now|for me|in india))*$|\\b(?:buy|invest in) (?:some |good |a few )?(?:stocks|shares) (?:today|now)\\b|எந்த (?:பங்கு|ஷேர்|ஸ்டாக்)")
    /** Then it is about other things, or about what a word means. */
    private val other = r("\\b(?:mutual funds?|index funds?|sips?|etfs?|fds?|fixed deposits?|recurring deposits?|ppf|nps|gold|silver|bonds?|real estate|property|land|crypto\\w*|bitcoin|insurance|us stocks?|american|options?|futures|f&o|loans?|business|startups?)\\b|தங்க|நிலம்|வீடு")
    private val general = r("\\b(?:what does|what is (?:an? |the )?(?:investment|investing|stock|share)|meaning|definition|define|explain|difference|how (?:do|does|to|can|much)|will (?:it|this|that) (?:grow|become)|grow|interest|cagr|compound\\w*|percent|returns? of|invested|gainers?|losers?|who|why|when|kernel|out of stock|in stock|photos?|screen|file)\\b|%")

    fun of(question: String): Lookup.Plan? {
        val q = digits(question.trim().trimEnd('?', '.', '!', ' '))
        if (q.length !in 8..260 || '\n' in q || "://" in q) return null
        val amount = moneyIn(q).lastOrNull()?.second
        val asks = if (amount != null) invest.containsMatchIn(q) || shares.containsMatchIn(q) else choose.containsMatchIn(q)
        if (!asks || other.containsMatchIn(q) || general.containsMatchIn(q)) return null
        val named = Companies.inside(q); val without = without(q)
        // "Should I buy ITC?" is a question about ITC
        if (named.any { m -> m.of.none { it.index } && m.of.first().symbol !in without }) return null
        return Lookup.Plan(amount, years(q), sectors(q), without)
    }

    private fun sectors(q: String): Set<Sector> = Sector.entries.filter { it.said.containsMatchIn(q) || it == Sector.It && Regex("\\bIT\\b").containsMatchIn(q) }.toSet()

    private val leaveOut = r("\\b(?:without|except|excluding|not|leave out|skip|other than|instead of|remove|no)\\b")
    private fun without(q: String): List<String> {
        val from = leaveOut.find(q)?.range?.last ?: return emptyList()
        return Companies.inside(q).filter { it.at.first > from }.flatMap { m -> m.of.map { it.symbol } }
    }

    private val around = ("and for what if i have had about how only just instead make it then also now with rupees rupee rs inr ok okay please year years yrs month months week weeks day days in sector sectors stocks stock shares share companies company the a an of to today " +
        "invest investing investment want put would is that this but no not without except excluding leave out skip other than remove or i'd let's say need do can you give show me my got same plan again once more long term short from budget money amount as be will k thousand lakh lakhs so").split(' ').toSet()

    /** "And for 1,000?", "only IT", "without Infosys" or "I need it in 2 years" after a plan. */
    fun followUp(question: String, before: Lookup.Plan?): Lookup.Plan? {
        val q = digits(question.trim().trimEnd('?', '.', '!', ' '))
        if (before == null || q.length > 90 || general.containsMatchIn(q.replace(r("\\bhow about\\b"), ""))) return null
        val amount = moneyIn(q).lastOrNull(); val years = years(q); val sectors = sectors(q); val without = without(q)
        if (amount == null && years == null && sectors.isEmpty() && without.isEmpty()) return null
        var rest = amount?.let { q.removeRange(it.first) } ?: q
        rest = soon.replace(time.replace(rest, " "), " "); Companies.inside(rest).asReversed().forEach { m -> if (m.of.any { it.symbol in without }) rest = rest.removeRange(m.at) }
        for (s in sectors) rest = s.said.replace(rest, " ")
        if (rest.split(Regex("[^\\p{L}\\p{M}\\p{N}']+")).any { it.isNotEmpty() && it.lowercase() !in around && it != "IT" }) return null
        return Lookup.Plan(amount?.second ?: before.amount, years ?: before.years, sectors.ifEmpty { before.sectors }, before.without + without)
    }

    /** The plan that the last of the [earlier] questions was about. */
    fun before(earlier: List<String>): Lookup.Plan? = earlier.takeLast(8).fold(null as Lookup.Plan?) { b, q -> of(q) ?: followUp(q, b) ?: b?.takeIf { WebQuestion.of(q) == null || Companies.inside(q).isNotEmpty() } }

    /** A company named after a plan, "What about ITC?" or "Why not Infosys?", is judged in the same way. */
    fun company(question: String, before: Lookup.Plan?): Lookup.Share? {
        val q = question.trim().trimEnd('?', '.', '!', ' ')
        if (before == null || q.length > 60 || !r("^(?:and|what about|how about|why(?: not)?|is|should i|also|then)\\b").containsMatchIn(q)) return null
        val m = Companies.inside(q).filter { c -> c.of.none { it.index } }.ifEmpty { return null }
        var rest = q; m.asReversed().forEach { rest = rest.removeRange(it.at) }
        if (rest.lowercase().split(Regex("[^\\p{L}]+")).any { it.isNotEmpty() && it !in "and what about how why not is should i also then buy a good stock share now today did you pick take the or".split(' ') }) return null
        return Lookup.Share(m[0].name, listOf(StockFact.Advice), m.drop(1).map { it.name }.distinct().take(2))
    }
}
