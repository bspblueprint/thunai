package com.bspblueprint.aihelper.web

import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale
import java.util.TimeZone
import kotlin.math.abs
import kotlin.math.roundToInt

/** How big a company is. AMFI ranks them twice a year; for shares that were typed in, about where its lines were in 2026 is used. */
enum class Size(val title: String) { Large("large companies"), Mid("middle-sized companies"), Small("small companies");
    companion object { fun of(cap: Double?) = cap?.let { if (it >= 100_000) Large else if (it >= 33_000) Mid else Small } }
}

/** Shares that someone owns. [paid] is the average price of one, when it is known; [fund] is one that is traded like a share, as for gold. [id] is Tickertape's name for it. */
class Owned(val company: Company, val shares: Double, val paid: Double?, val kind: String? = null, val size: Size? = null, val fund: Boolean = false, val id: String? = null)

/** Reads shares that were typed or pasted: "ITC 10 at 400", a line for each, or a broker's file with commas. */
object TypedShares {
    /** [unread] are the lines that weren't understood. They are told, so that nothing is left out in silence. */
    class Read(val all: List<Owned>, val unread: List<String>)

    private val header = Regex("\\b(?:instrument|symbol|stocks?|name|company|scrip)\\b.*\\b(?:qty|quantity|shares|units)\\b", RegexOption.IGNORE_CASE)
    private val intro = Regex("^\\s*(?:(?:here (?:are|is)|these are|i (?:have|own|hold)|save|remember) )?(?:my |the )?(?:stocks?|shares?|holdings?|portfolio)?(?: (?:are|is))?\\s*[:\\-]?\\s*(?=\\S)", RegexOption.IGNORE_CASE)
    private val number = Regex("(?<![\\p{L}\\d.&-])\\d+(?:,\\d{2,3})*(?:\\.\\d+)?(?![\\p{L}\\d&])")
    private val funds = Regex("(?:BEES|ETF|GOLD|SILVER|CASE)$")

    fun isTable(text: String) = text.trim().lines().size > 1 && header.containsMatchIn(text.trim().lines().first())

    fun read(text: String): Read {
        val lines = text.trim().lines().map { it.trim() }.filter { it.isNotEmpty() }; val all = mutableListOf<Owned>(); val unread = mutableListOf<String>()
        if (isTable(text)) {
            val sign = listOf('\t', ';', ',', '|').maxBy { s -> lines[0].count { it == s } }; val head = cells(lines[0], sign).map { it.lowercase() }
            fun at(vararg words: String) = words.firstNotNullOfOrNull { w -> head.indexOfFirst { w in it }.takeIf { it >= 0 } }
            val name = at("instrument", "symbol", "stock", "scrip", "name", "company") ?: 0; val count = at("qty", "quantity", "shares", "units"); val paid = at("avg", "average", "buy price", "cost")
            for (l in lines.drop(1)) {
                val c = cells(l, sign); val n = count?.let { c.getOrNull(it)?.value() }
                val company = c.getOrNull(name)?.let(::company)
                if (company != null && n != null && n > 0) all += owned(company, n, paid?.let { c.getOrNull(it)?.value() }) else if (n != 0.0 && !Regex("^\\W*total\\b", RegexOption.IGNORE_CASE).containsMatchIn(l)) unread += l
            }
        } else for (l in lines.mapIndexed { i, l -> if (i == 0) intro.replace(l, "") else l }.flatMap { it.split(Regex(";|,(?!\\d)|\\band\\b(?=\\s+\\S+.*\\d)")) }.map { it.trim(' ', '-', '•', '*', '.') }.filter { l -> l.any(Char::isLetterOrDigit) }) {
            val named = Companies.inside(l).firstOrNull { m -> m.of.none { it.index } }
            val company = named?.of?.first() ?: Regex("\\b[A-Z][A-Z0-9&-]{1,14}\\b").find(l)?.value?.let(::company)
            val rest = named?.let { l.removeRange(it.at) } ?: l; val n = number.findAll(rest).mapNotNull { it.value.value() }.toList()
            if (company != null && n.isNotEmpty() && n[0] > 0 && n.size <= 3) all += owned(company, n[0], n.getOrNull(1)) else unread += l
        }
        // the same share at two brokers
        val one = all.groupBy { it.company.symbol }.values.map { g -> if (g.size == 1) g[0] else { val n = g.sumOf { it.shares }; Owned(g[0].company, n, if (g.all { it.paid != null }) g.sumOf { it.shares * it.paid!! } / n else null, fund = g[0].fund) } }
        return Read(one, unread)
    }

    private fun owned(c: Company, n: Double, paid: Double?) = Owned(c, n, paid?.takeIf { it > 0 }, fund = funds.containsMatchIn(c.symbol))
    private fun String.value() = replace(",", "").replace("₹", "").trim().toDoubleOrNull()
    private fun company(s: String): Company? { val t = s.trim().trim('"'); Companies.of(t).firstOrNull { !it.index }?.let { return it }; val symbol = t.uppercase().replace(Regex("-(?:E|BE|EQ|SM|ST)$"), ""); return if (Regex("[A-Z0-9&-]{2,20}").matches(symbol) && symbol.any { it.isLetter() }) Companies.of(symbol).firstOrNull() ?: Company(symbol, symbol) else null }
    /** A line of a file: a comma inside quotes belongs to a number. */
    private fun cells(l: String, sign: Char): List<String> { val out = mutableListOf(StringBuilder()); var quoted = false; for (c in l) if (c == '"') quoted = !quoted else if (c == sign && !quoted) out += StringBuilder() else out.last().append(c); return out.map { it.toString().trim() } }
}

/** Understands "Review my portfolio", "Which of my stocks should I check?" and a list of shares that starts with "My stocks:". */
object MineQuestion {
    private fun r(p: String) = Regex(p, RegexOption.IGNORE_CASE)
    private val mine = r("\\b(?:my|our) (?:(?!screen|own the)[\\p{L}-]+ ){0,3}(?:portfolio|holdings|stocks|shares|investments)\\b|\\b(?:stocks|shares|companies) (?:that )?i (?:already )?(?:own|hold|have)\\b|\\bwhat (?:do|stocks do|shares do) i (?:own|hold)\\b|(?<!\\p{L})என்(?:னுடைய|னோட|னோடைய|து)?\\s+(?:[\\p{L}\\p{M}]+\\s+)?(?:போர்ட்|பங்கு|ஷேர்|ஸ்டாக்|முதலீ)|நான் வைத்திருக்கும் (?:பங்கு|ஷேர்)")
    private val asks = r("\\b(?:review|analy[sz]e|analy[sz]ing|analysis|check|look at|look into|go through|how(?:'s| is| are| did)|doing|perform\\w*|sell|exit|remove|problems?|wrong|weak|worst|best|good|bad|worth|value|total|profit|loss|returns?|risky?|diversif\\w*|concentrat\\w*|red flags?|summar\\w*|report|show|tell|which|what|should|keep|health\\w*|status|today|now)\\b|பார|ஆய்|எப்படி|சொல்|அலச|விமர்ச|காட்டு|செக்|ரிவ்யூ")
    private val alone = r("^(?:(?:please|thunai|hey|ok|okay)[ ,]+)*(?:my|our) (?:stock |share |full |whole )?(?:portfolio|holdings|stocks|shares|investments)(?: please)?$")
    /** A portfolio of one's work, or about something else that is one's own. */
    private val other = r("\\b(?:website|web ?page|resume|cv|design|github|photos?|photography|art|projects?|artist|kernel|rom|code|files?|folder|mutual funds?|crypto\\w*|bitcoin|us stocks?|write|script|app|notes?|repl(?:y|ies)|email)\\b")
    private val list = r("^\\s*(?:(?:here (?:are|is)|these are|save|remember) )?my (?:stocks|shares|holdings|portfolio)(?: (?:are|is))?\\s*[:\\-\\n]")

    fun of(question: String): Lookup.Mine? {
        val q = question.trim()
        if (q.length <= 6000 && (list.containsMatchIn(q) || TypedShares.isTable(q))) TypedShares.read(q).let { if (it.all.isNotEmpty()) return Lookup.Mine(q) }
        if (q.length !in 8..200 || '\n' in q || "://" in q || other.containsMatchIn(q) || !mine.containsMatchIn(q) || !asks.containsMatchIn(q) && !alone.matches(q.trimEnd('?', '.', '!', ' '))) return null
        // "my ITC shares" is about ITC, and an amount is for something new
        if (Companies.inside(q).any { m -> m.of.none { it.index } } || InvestQuestion.amount(q) != null) return null
        return Lookup.Mine()
    }
}

/** What the numbers say about a company that is owned already. */
enum class Verdict(val said: String, val tamil: String) { First("Review first", "முதலில் பாருங்கள்"), Watch("Watch", "கவனியுங்கள்"), Fine("Fine", "சரியாக உள்ளது"), Unknown("Can't tell", "சொல்ல முடியவில்லை"), Fund("Fund", "ஃபண்ட்") }

/** One of the shares that someone owns, with everything that was found about it. */
class Held(val own: Owned, val what: Candidate, /** False when the news couldn't be read. */ val newsRead: Boolean = true, /** Whether someone looked if it is on a warning list. */ val listsRead: Boolean = false) {
    val name get() = own.company.name
    val price get() = what.stock.price
    val value get() = price?.let { it * own.shares }
    val cost get() = own.paid?.let { it * own.shares }
    val sector: Sector? = if (own.fund) null else Sector.entries.firstOrNull { own.company.symbol in it.known } ?: (own.kind ?: what.stock.numbers?.kind)?.let(Sector::named)
    /** Its trade in a few words. */
    val trade: String = if (own.fund) (if (own.kind.orEmpty().contains("gold", true) || "GOLD" in own.company.symbol) "gold" else "funds") else sector?.title ?: (own.kind ?: what.stock.numbers?.kind)?.split(" / ")?.last()?.let { if (it == it.uppercase()) it else it.lowercase() } ?: "not known"
    val size get() = if (own.fund) null else own.size ?: Size.of(what.stock.numbers?.cap)
}

/** How much of someone's money is where. All [weight]s are parts of the value of today, in percent. */
class Shares(val all: List<Held>) {
    val value = all.sumOf { it.value ?: 0.0 }
    fun weight(h: Held) = if (value <= 0) 0.0 else (h.value ?: 0.0) / value * 100
    private fun parts(name: (Held) -> String) = all.filter { it.value != null }.groupBy(name).map { (k, l) -> k to l.sumOf(::weight) }.sortedByDescending { it.second }
    val trades = parts { it.trade }
    val sizes = parts { it.size?.title ?: if (it.own.fund) "funds" else "not known" }
    fun of(symbol: String) = all.filter { it.own.company.symbol == symbol }.sumOf(::weight)
    fun of(s: Sector) = all.filter { it.sector == s }.sumOf(::weight)

    companion object {
        /** From here on, one company or one trade decides too much of what all the money does. This app's own limits. */
        const val ONE = 20.0; const val TRADE = 30.0
    }
}

/** Goes through shares that are owned already. Every sum and every verdict comes from here, from numbers of today; no model has a say, and nothing is bought or sold. */
object Review {
    class Line(val held: Held, val weight: Double, val verdict: Verdict, /** The most important first. */ val why: List<String>)
    class Report(val lines: List<Line>, val shares: Shares, val tickertape: Boolean, /** Lines of a typed list that weren't understood. */ val unread: List<String>, val hint: String?) {
        fun of(v: Verdict) = lines.filter { it.verdict == v }
        /** Only what has both a price of today and a price that was paid. */
        private val both = lines.map { it.held }.filter { it.value != null && it.cost != null }
        val paid = both.sumOf { it.cost!! }
        val gain = both.sumOf { it.value!! } - paid
        val withoutPaid = lines.map { it.held }.filter { it.value != null && it.cost == null }; val withoutPrice = lines.map { it.held }.filter { it.value == null }
    }

    private fun pc(v: Double) = StockAnswers.pc(v)
    private fun times(v: Double) = String.format(Locale.ENGLISH, "%.2f", v)

    /** Reasons to look at it before the others, and reasons to keep an eye on it. */
    private fun reasons(h: Held, weight: Double): Pair<List<String>, List<String>> {
        val c = h.what; val s = c.stock; val f = s.numbers; val first = mutableListOf<String>(); val watch = mutableListOf<String>()
        c.trouble?.let { first += "news of ${it.day}: \u201c${it.title}\u201d" }
        first += c.warnings.map { it.replaceFirstChar(Char::lowercase) }
        if (f != null) {
            val quarter = f.quarterProfit; val loss = f.quarterNow != null && f.quarterNow < 0
            if (f.pe != null && f.pe <= 0 || f.epsNow != null && f.epsNow <= 0) first += "it makes a loss" else if (loss) first += "it made a loss in the last quarter"
            if (!f.lender && (f.debtToEquity ?: 0.0) >= 1.5) first += "its debt is ${times(f.debtToEquity!!)} times the owners' money"
            if ((f.pledged ?: 0.0) >= 10) first += "its promoters have pledged ${pc(f.pledged!!)} of their shares"
            if (quarter != null && !loss) when { quarter <= -25 -> first += "its profit in the last quarter was ${pc(-quarter)} lower than a year before"; quarter <= -10 -> watch += "its profit in the last quarter was ${pc(-quarter)} lower than a year before" }
            if (!f.oneOff && (f.profit3 ?: f.profit5 ?: 0.0) < 0) watch += "its profit has fallen over the last ${if (f.profit3 != null) 3 else 5} years"
            if (f.oneOff && first.none { "makes a loss" in it }) watch += "a one-time gain or loss is in its profit, so its yearly numbers say little"
            if (!f.oneOff && (f.roe ?: 99.0) < 10 && first.none { "makes a loss" in it }) watch += "its return on equity is only ${pc(f.roe!!)}"
            if (!f.lender && (f.debtToEquity ?: 0.0) in 1.0..1.4999) watch += "its debt is ${times(f.debtToEquity!!)} times the owners' money"
            val usual = s.usualPe
            if (f.pe != null && usual != null && f.pe > usual * 1.3) watch += "its price is high: P/E ${StockAnswers.short(f.pe)}, and about ${StockAnswers.short(usual)} was usual over 5 years"
            val checks = StockAnswers.checks(s); val good = checks.count { it.first }
            if (checks.size >= 5 && good * 2 < checks.size && first.isEmpty() && watch.isEmpty()) watch += "only $good of its ${checks.size} checks look good"
        }
        c.note?.let { watch += "news of ${it.day}: \u201c${it.title}\u201d" }
        if (weight >= Shares.ONE) watch += "${pc(weight.roundToInt().toDouble())} of your money is in this one ${if (h.own.fund) "fund" else "company"}"
        return first to watch
    }

    fun judge(h: Held, weight: Double): Line {
        val (first, watch) = reasons(h, weight); val f = h.what.stock.numbers; val checks = StockAnswers.checks(h.what.stock)
        // with only a few numbers, or without the last quarter, "fine" would be a guess
        val known = f != null && f.pe != null && f.quarterNow != null && checks.size >= (if (f.lender) 3 else 5)
        return when {
            h.own.fund -> Line(h, weight, Verdict.Fund, listOf("a fund has no business of its own to check") + watch)
            first.isNotEmpty() -> Line(h, weight, Verdict.First, first + watch)
            !known -> Line(h, weight, Verdict.Unknown, listOf(if (f == null) "I couldn't get its numbers" else if (f.quarterNow == null) "I couldn't get its last quarter" else "too many of its numbers are missing") + watch)
            watch.isNotEmpty() -> Line(h, weight, Verdict.Watch, watch)
            else -> Line(h, weight, Verdict.Fine, listOf("${checks.count { it.first }} of its ${checks.size} checks look good" + (f!!.quarterProfit?.takeIf { it in 0.5..300.0 }?.let { ", and profit rose ${pc(it)} in the last quarter" } ?: "")))
        }
    }

    fun of(all: List<Held>, tickertape: Boolean, unread: List<String> = emptyList(), hint: String? = null): Report {
        val s = Shares(all)
        return Report(all.map { judge(it, s.weight(it)) }.sortedWith(compareBy<Line> { it.verdict }.thenByDescending { it.weight }), s, tickertape, unread, hint)
    }
}

/** What the chat shows under a review. Everything in it is ready to be shown. */
class ReviewCard(val title: String, val prices: String, val totals: List<Pair<String, String>>, /** Whether there is a gain. */ val up: Boolean?, val lines: List<Row>, /** A heading, and its parts in percent. */ val splits: List<Pair<String, List<Pair<String, Int>>>>, val points: List<Pair<String, List<String>>>, val notes: List<String>, val from: String) {
    /** [facts]: what was looked at, and what was seen. */
    class Row(val name: String, val held: String, val value: String, val gain: String, val up: Boolean?, val verdict: String, val why: List<String>, val facts: List<Pair<String, String>>)

    fun toJson(): JSONObject {
        fun pairs(l: List<Pair<String, String>>) = JSONArray().apply { l.forEach { put(JSONArray(listOf(it.first, it.second))) } }
        return JSONObject().put("title", title).put("prices", prices).put("totals", pairs(totals)).put("up", up).put("notes", JSONArray(notes)).put("from", from)
            .put("lines", JSONArray().apply { lines.forEach { l -> put(JSONObject().put("name", l.name).put("held", l.held).put("value", l.value).put("gain", l.gain).put("up", l.up).put("verdict", l.verdict).put("why", JSONArray(l.why)).put("facts", pairs(l.facts))) } })
            .put("splits", JSONArray().apply { splits.forEach { (t, p) -> put(JSONObject().put("title", t).put("parts", JSONArray().apply { p.forEach { put(JSONArray(listOf(it.first, it.second))) } })) } })
            .put("points", JSONArray().apply { points.forEach { (t, l) -> put(JSONObject().put("title", t).put("all", JSONArray(l))) } })
    }

    companion object {
        fun fromJson(o: JSONObject): ReviewCard {
            fun objects(a: JSONArray?) = a?.let { (0 until it.length()).map(it::getJSONObject) }.orEmpty()
            fun texts(a: JSONArray?) = a?.let { (0 until it.length()).map(it::getString) }.orEmpty()
            fun pairs(a: JSONArray?) = a?.let { (0 until it.length()).map { i -> it.getJSONArray(i).let { p -> p.getString(0) to p.getString(1) } } }.orEmpty()
            fun up(p: JSONObject) = if (p.has("up") && !p.isNull("up")) p.getBoolean("up") else null
            return ReviewCard(o.getString("title"), o.optString("prices"), pairs(o.optJSONArray("totals")), up(o),
                objects(o.optJSONArray("lines")).map { l -> Row(l.getString("name"), l.optString("held"), l.optString("value"), l.optString("gain"), up(l), l.optString("verdict"), texts(l.optJSONArray("why")), pairs(l.optJSONArray("facts"))) },
                objects(o.optJSONArray("splits")).map { s -> s.getString("title") to s.getJSONArray("parts").let { a -> (0 until a.length()).map { a.getJSONArray(it).let { p -> p.getString(0) to p.getInt(1) } } } },
                objects(o.optJSONArray("points")).map { p -> p.getString("title") to texts(p.optJSONArray("all")) }, texts(o.optJSONArray("notes")), o.optString("from"))
        }
    }
}

/** Puts a review in words, short enough to be said aloud, and on a card. */
object ReviewAnswers {
    private fun rupees(v: Double) = (if (v < 0) "-" else "") + "₹" + MarketAnswers.number(abs(v), true, 0)
    private fun pc(v: Double) = StockAnswers.pc(v)
    private fun whole(v: Double) = "${v.roundToInt()}%"
    private fun list(l: List<String>) = if (l.size < 2) l.joinToString() else l.dropLast(1).joinToString(", ") + " and " + l.last()
    private fun count(v: Double) = if (v % 1.0 == 0.0) MarketAnswers.number(v, true, 0) else MarketAnswers.number(v, true, 2)
    private fun upper(s: String) = if (s.startsWith("P/E")) s else s.replaceFirstChar { it.uppercase() }
    private fun taken(r: Review.Report) = r.lines.mapNotNull { it.held.what.stock.quote?.time }.maxOrNull()

    const val NOTHING = "I don't know yet which shares you own. There are two ways to tell me. In Settings, under Internet, connect Tickertape and choose \u201cwith my stocks\u201d. Or write them here, like this: \u201cMy stocks: ITC 10 at 400, Infosys 5 at 1,500\u201d. They stay on this phone."
    const val NOTHING_TAMIL = "உங்களிடம் எந்தப் பங்குகள் உள்ளன என்று எனக்குத் தெரியாது. அமைப்புகளில் Internet பக்கத்தில் Tickertape-ஐ இணைக்கலாம். அல்லது இங்கே இப்படி எழுதலாம்: \u201cMy stocks: ITC 10 at 400, Infosys 5 at 1,500\u201d. அவை இந்த ஃபோனிலேயே இருக்கும்."

    private fun total(r: Review.Report): String {
        val n = r.lines.size
        if (r.shares.value <= 0) return "I found your $n shares, but no price of today for them."
        val one = "Your ${if (n == 1) "one holding is" else "$n holdings are"} worth ${rupees(r.shares.value)} now"
        return one + (if (r.paid <= 0) "." else ", ${rupees(abs(r.gain))} (${pc(abs(r.gain) / r.paid * 100)}) ${if (r.gain >= 0) "more" else "less"} than you paid${if (r.withoutPaid.isEmpty()) "" else " for those with a known price"}.")
    }

    /** What is too much in one place. */
    private fun heavy(r: Review.Report): List<String> {
        val one = r.lines.filter { it.weight >= Shares.ONE }.sortedByDescending { it.weight }.map { "${it.held.name} (${whole(it.weight)})" }
        val trade = r.shares.trades.filter { it.second >= Shares.TRADE && it.first != "not known" }.map { (t, w) -> "${if (t == "IT" || t == "gold" || t == "funds") t else "the $t industry"} (${whole(w)})" }
        return one + trade
    }

    fun say(r: Review.Report, zone: TimeZone, clock24: Boolean, brief: Boolean): String {
        val out = mutableListOf(total(r)); val first = r.of(Verdict.First); val watch = r.of(Verdict.Watch); val fine = r.of(Verdict.Fine); val unknown = r.of(Verdict.Unknown); val most = if (brief) 3 else 8
        fun lines(l: List<Review.Line>, reasons: Int) = l.take(most).joinToString("\n") { "- **${it.held.name}:** ${it.why.take(reasons).joinToString("; ")}." } + if (l.size > most) "\n- And ${l.size - most} more on the screen." else ""
        if (first.isNotEmpty()) out += "Review ${if (first.size == 1) "this one" else "these ${first.size}"} first:\n" + lines(first, if (brief) 1 else 2)
        if (watch.isNotEmpty()) out += if (brief) "Watch ${list(watch.take(4).map { it.held.name })}${if (watch.size > 4) " and ${watch.size - 4} more" else ""}." else "Watch:\n" + lines(watch, 1)
        if (fine.isNotEmpty()) out += "${list(fine.map { it.held.name })} ${if (fine.size == 1) "looks" else "look"} fine by ${if (fine.size == 1) "its" else "their"} numbers."
        if (unknown.isNotEmpty()) out += "I can't judge ${list(unknown.map { it.held.name })}: some of ${if (unknown.size == 1) "its" else "their"} numbers are missing."
        heavy(r).let { h -> if (h.isNotEmpty()) out += "Much of your money is in ${list(h)}. If ${if (h.size == 1) "that" else "one of those"} goes badly, it hurts a lot." }
        if (!brief && r.unread.isNotEmpty()) out += "I couldn't read ${if (r.unread.size == 1) "this line" else "these lines"}: ${r.unread.take(3).joinToString("; ") { "\u201c${it.take(60)}\u201d" }}."
        r.lines.map { it.held }.filter { !it.newsRead && !it.own.fund }.let { u -> if (u.isNotEmpty()) out += "I couldn't read the news about ${if (u.size > 3) "${u.size} of them" else list(u.map { it.name })} just now." }
        val t = taken(r)
        out += (if (t == null) "" else "These are the prices of ${MarketAnswers.taken(t, zone, clock24)}. ") + "\u201cReview first\u201d doesn't mean \u201csell\u201d: read why, then you decide. I place no orders."
        return out.joinToString("\n\n")
    }

    /** The same in Tamil, shorter: the card has the reasons. */
    fun sayTamil(r: Review.Report, zone: TimeZone, clock24: Boolean): String {
        val out = mutableListOf<String>()
        if (r.shares.value > 0) out += "உங்களிடம் உள்ள ${r.lines.size} முதலீடுகளின் இன்றைய மதிப்பு ${rupees(r.shares.value)}." + if (r.paid > 0) " நீங்கள் கொடுத்த விலையை விட ${rupees(abs(r.gain))} (${pc(abs(r.gain) / r.paid * 100)}) ${if (r.gain >= 0) "அதிகம்" else "குறைவு"}." else ""
        fun names(v: Verdict) = r.of(v).takeIf { it.isNotEmpty() }?.joinToString(", ") { it.held.name }
        names(Verdict.First)?.let { out += "**முதலில் பார்க்க வேண்டியவை:** $it. காரணங்கள் கீழே உள்ளன." }
        names(Verdict.Watch)?.let { out += "**கவனிக்க வேண்டியவை:** $it." }
        names(Verdict.Fine)?.let { out += "**கணக்குகள் சரியாக இருப்பவை:** $it." }
        names(Verdict.Unknown)?.let { out += "**சொல்ல முடியாதவை:** $it." }
        (r.lines.filter { it.weight >= Shares.ONE }.sortedByDescending { it.weight }.map { "${it.held.name} ${whole(it.weight)}" }).takeIf { it.isNotEmpty() }?.let { out += "அதிகப் பணம் ஒரே இடத்தில் உள்ளது: ${it.joinToString(", ")}." }
        out += (taken(r)?.let { "இவை ${MarketAnswers.taken(it, zone, clock24)} விலைகள். " } ?: "") + "இது கணக்கு மட்டும்; வாங்குவதும் விற்பதும் உங்கள் முடிவு."
        return out.joinToString("\n\n")
    }

    private fun quarter(f: Fundamentals): String? {
        val now = f.quarterNow; val p = f.quarterProfit
        val profit = when { now != null && now < 0 -> "a loss of ₹${MarketAnswers.number(-now, true, 0)} crore"; p != null && abs(p) < 300 -> "profit ${pc(abs(p))} ${if (p < 0) "lower" else "higher"}"; p != null -> "profit much ${if (p < 0) "lower" else "higher"}"; now != null -> return "A profit of ₹${MarketAnswers.number(now, true, 0)} crore. For the same quarter a year before there is no profit to compare it with"; else -> return null }
        return upper(profit) + (f.quarterSales?.takeIf { abs(it) < 300 }?.let { ", ${if (f.lender) "income" else "sales"} ${pc(abs(it))} ${if (it < 0) "lower" else "higher"}" } ?: "") + if (p == null) "" else " than in the same quarter a year before"
    }

    private fun facts(l: Review.Line, r: Review.Report): List<Pair<String, String>> {
        val h = l.held; val s = h.what.stock; val f = s.numbers; val out = mutableListOf<Pair<String, String>>()
        if (h.own.fund) return listOf("What it is" to "A fund that is traded like a share. It follows its market, so the checks of a business don't fit it.")
        if (f != null) {
            quarter(f)?.let { out += "Last quarter${f.quarter?.let { q -> ", $q" }.orEmpty()}" to it }
            f.pe?.let { pe -> out += "Price" to if (pe <= 0) "No P/E ratio, because of the loss" else "P/E ${StockAnswers.short(pe)}" + (s.usualPe?.let { u -> "; about ${StockAnswers.short(u)} was usual over 5 years" } ?: h.what.overTrade?.let { o -> if (abs(o) < 0.5) ", like its industry" else ", ${pc(abs(o))} ${if (o < 0) "below" else "over"} its industry" } ?: "") }
            if (f.lender) f.pb?.let { out += "Book value" to "The price is ${StockAnswers.short(it)} times its book value" } else f.debtToEquity?.let { out += "Debt" to if (it < 0.01) "Almost none" else "${String.format(Locale.ENGLISH, "%.2f", it)} times the owners' money" }
            if (!f.oneOff) f.roe?.let { out += "Return on equity" to pc(it) }
            val c = StockAnswers.checks(s); if (c.size >= 3) out += "Checks" to "${c.count { it.first }} of ${c.size} look good" + c.filter { !it.first }.take(3).takeIf { it.isNotEmpty() }?.let { w -> ". Not good: " + w.joinToString("; ") { it.second.substringBefore(" (good").replaceFirstChar { ch -> if (it.second.startsWith("P/E")) ch else ch.lowercaseChar() } } }.orEmpty()
        }
        out += "News, last 60 days" to (listOfNotNull(h.what.trouble, h.what.note).distinct().joinToString("; ") { "${it.day}: \u201c${it.title}\u201d" }.ifEmpty { if (h.newsRead) "I noticed nothing about its leaders, fraud, a change of owner or falling profit in the headlines" else "Couldn't be read just now" })
        // no warning is no proof that all is well: what these lists don't show has to be said each time
        if (r.tickertape) out += "Warning lists" to if (h.what.warnings.isNotEmpty()) h.what.warnings.joinToString("; ") else if (h.listsRead) "On none of those that Tickertape checks. They don't show losses, debts or bad news" else "Couldn't be read just now"
        return out
    }

    private fun points(r: Review.Report): List<Pair<String, List<String>>> {
        val companies = r.lines.filter { !it.held.own.fund }; val s = r.shares; val fine = r.of(Verdict.Fine); val large = s.sizes.firstOrNull { it.first == Size.Large.title }?.second ?: 0.0; val small = s.sizes.firstOrNull { it.first == Size.Small.title }?.second ?: 0.0
        fun rose(up: Boolean) = companies.filter { l -> l.held.what.stock.numbers?.let { f -> if (up) (f.quarterProfit ?: 0.0) >= 5 && (f.quarterNow ?: 1.0) > 0 else (f.quarterProfit ?: 0.0) <= -10 || (f.quarterNow ?: 1.0) < 0 } == true }.map { it.held.name }
        val good = listOfNotNull(
            if (fine.isNotEmpty()) "${whole(fine.sumOf { it.weight })} of your money is in companies that look fine" else null, if (large >= 50) "${whole(large)} is in large companies, which mostly swing less" else null,
            s.trades.filter { it.first != "not known" }.let { t -> if (t.size >= 4 && t.first().second < Shares.TRADE) "It is spread over ${t.size} industries, and none has ${Shares.TRADE.toInt()}% or more" else null }, rose(true).takeIf { it.isNotEmpty() }?.let { "Profit rose in the last quarter at ${list(it)}" },
        )
        val watch = listOfNotNull(heavy(r).takeIf { it.isNotEmpty() }?.let { "Much of your money is in ${list(it)}" }, rose(false).takeIf { it.isNotEmpty() }?.let { "Profit fell in the last quarter at ${list(it)}" }, if (small >= 25) "${whole(small)} is in small companies, whose prices can fall fast" else null)
        val tiny = companies.filter { it.held.value != null && it.weight < 2 }
        val think = listOfNotNull(
            r.of(Verdict.First).takeIf { it.isNotEmpty() }?.let { "Before you put more into ${list(it.take(4).map { l -> l.held.name })}, read the reasons and the newest result" },
            s.trades.firstOrNull { it.second >= Shares.TRADE && it.first != "not known" }?.let { "New money could go to other industries than ${it.first}. When you ask what to invest in, Thunai leaves out what you have a lot of" },
            if (tiny.size >= 3) "${tiny.size} holdings are each below 2% of your money: they change little, but each needs your attention" else null,
            if (companies.size < 6 && companies.isNotEmpty()) "With only ${companies.size} ${if (companies.size == 1) "company" else "companies"}, one bad year of one hurts all of it" else null,
        )
        return listOf("What looks good" to good, "What to watch" to watch, "What to think about" to think).filter { it.second.isNotEmpty() }
    }

    /** Whole percents that make 100 together, the smallest ones as one. */
    private fun split(l: List<Pair<String, Double>>): List<Pair<String, Int>> {
        val show = if (l.size > 7) l.take(6) + ("others" to l.drop(6).sumOf { it.second }) else l; val down = show.map { it.second.toInt() }.toMutableList(); if (show.isEmpty()) return emptyList()
        show.indices.sortedByDescending { show[it].second - down[it] }.take((100 - down.sum()).coerceIn(0, show.size)).forEach { down[it]++ }
        return show.mapIndexed { i, p -> p.first.replaceFirstChar(Char::uppercase) to down[i] }.filter { it.second > 0 }
    }

    fun card(r: Review.Report, zone: TimeZone, clock24: Boolean, from: String): ReviewCard {
        val t = taken(r); val s = r.shares
        return ReviewCard(
            "Your ${r.lines.size} holdings", t?.let { "Prices of ${MarketAnswers.taken(it, zone, clock24)}" }.orEmpty(),
            listOfNotNull(if (r.paid > 0) "You paid" to rupees(r.paid) else null, if (s.value > 0) "Worth now" to rupees(s.value) else null, if (r.paid > 0) (if (r.gain >= 0) "Gain" else "Loss") to "${rupees(abs(r.gain))} (${pc(abs(r.gain) / r.paid * 100)})" else null), if (r.paid > 0) r.gain >= 0 else null,
            r.lines.map { l ->
                val h = l.held; val g = if (h.value != null && h.cost != null) h.value!! - h.cost!! else null
                ReviewCard.Row(h.name, "${count(h.own.shares)} ${if (h.own.shares == 1.0) "share" else "shares"}${h.own.paid?.let { " at ₹${count(it)}" }.orEmpty()}" + if (h.value == null) "" else " · ${if (l.weight < 1) "below 1%" else whole(l.weight)} of your money", h.value?.let(::rupees) ?: "No price", g?.let { "${if (it >= 0) "+" else "-"}₹${MarketAnswers.number(abs(it), true, 0)} (${pc(abs(it) / h.cost!! * 100)})" }.orEmpty(), g?.let { it >= 0 }, l.verdict.said, l.why.map(::upper), facts(l, r))
            },
            listOf("By industry" to split(s.trades), "By size of the company" to split(s.sizes)).filter { it.second.isNotEmpty() }, points(r),
            listOfNotNull(
                r.hint, r.unread.takeIf { it.isNotEmpty() }?.let { u -> "Not understood: ${u.take(5).joinToString("; ") { it.take(60) }}." }, r.withoutPrice.takeIf { it.isNotEmpty() }?.let { "No price for ${list(it.map { h -> h.name })}, so the sums leave ${if (it.size == 1) "it" else "them"} out." },
                r.withoutPaid.takeIf { it.isNotEmpty() }?.let { "You didn't say what you paid for ${list(it.map { h -> h.name })}: the gain leaves ${if (it.size == 1) "it" else "them"} out." },
                "\u201cReview first\u201d: a loss, high debt, a last quarter with a quarter less profit or worse, pledged shares, a warning list or serious news. \u201cWatch\u201d: something smaller. The limits are Thunai's own. Taxes and your other money aren't looked at.",
            ), from,
        )
    }
}
