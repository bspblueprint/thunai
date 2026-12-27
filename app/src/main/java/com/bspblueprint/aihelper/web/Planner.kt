package com.bspblueprint.aihelper.web

import org.json.JSONArray
import org.json.JSONObject
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import kotlin.math.roundToInt

/** What a company's price is like today. */
enum class Call(val said: String, val tamil: String) { Buy("buy now", "இப்போது வாங்கலாம்"), Fair("fair price", "விலை நியாயமானது"), Wait("wait", "காத்திருங்கள்") }

/** How a company looks in one way of thinking. */
enum class Mark { Yes, Maybe, No }
class View(val style: Style, val mark: Mark, val why: String)

/**
 * Ways in which well-known investors say they choose. The names tell whose thinking it is after; the limits are this app's own, and no answer is their advice.
 *
 * Buffett: Berkshire's published wishes for a business: steady earning power, and a good return on equity with little or no debt. Agrawal: quality, growth, longevity
 * and price ("QGLP"), as Motilal Oswal describes it. Srinivasan: solid companies, and only at a low price; no list of rules by him was found, so these limits are
 * the ones that people who follow him use.
 */
enum class Style(val title: String, val person: String) {
    Price("Low price first", "Anand Srinivasan"), Quality("Quality first", "Warren Buffett"), Growth("Growth at a fair price", "Raamdeo Agrawal"),
}

/** Everything that is known about one company before it is judged. What only Tickertape has can be missing. */
class Candidate(
    val stock: StockAnswers.Stock, val sector: Sector?,
    /** By how many percent its P/E ratio is over that of its trade. */ val overTrade: Double? = null,
    /** Percent of the brokers' analysts who say "buy", and how many analysts there are. */ val brokers: Pair<Double, Int>? = null,
    /** What the exchange or Tickertape warns of. */ val warnings: List<String> = emptyList(),
    /** News that makes it unsafe to go by the numbers, see [News]. */ val trouble: News.Item? = null, /** News to know about. */ val note: News.Item? = null,
) {
    fun with(stock: StockAnswers.Stock = this.stock, warnings: List<String> = this.warnings, trouble: News.Item? = this.trouble, note: News.Item? = this.note) = Candidate(stock, sector, overTrade, brokers, warnings, trouble, note)
}

/** Headlines, read only for signs that something changed which the numbers can't show yet. */
object News {
    class Item(val title: String, val day: String)
    private fun r(p: String) = Regex(p, RegexOption.IGNORE_CASE)
    private val serious = r("\\b(?:fraud|scam|forensic audit|insolvency|bankruptcy|money laundering|embezzl\\w+|(?:ed|cbi|income tax) raids?|raided by|auditor (?:resigns|quits)|sebi (?:bars|bans|probe|probes|penalt\\w+)|(?:accounting|governance) (?:lapse|lapses|irregularit\\w+|probe)|defaults? on)\\b")
    private val person = "(?:ceo|cfo|md|managing director|chairman|chairperson|chief executive|chief financial officer)"
    private val leaders = r("\\b$person\\b.{0,50}\\b(?:resigns?|resigned|quits?|steps? down|stepping down|exits?|sacked|removed|ousted|retires?)\\b|\\b(?:new|names|appoints|picks) .{0,30}\\b$person\\b|\\b(?:resigns?|resigned|quits?|steps? down|stepping down|sacked|removed)\\b.{0,20}\\bas\\b.{0,30}\\b$person\\b|\\bresignation of\\b.{0,30}\\b$person\\b")
    private val outlook = r("\\b(?:cuts?|lowers?|slash(?:es)?|trims?)\\b.{0,25}\\b(?:guidance|outlook|forecast)\\b|\\bprofit warning\\b|\\bprofit (?:falls|drops|slumps|plunges|declines|slides|tanks)\\b|\\bmargins? (?:to|may|will|could) (?:fall|shrink|drop|come under)\\b")
    private fun control(name: String) = r("\\b(?:open offer for|takeover of|(?:controlling|majority|promoter) stake in|control of|to (?:acquire|buy) .{0,25}stake in)\\s+(?:\\p{L}+ ){0,2}${Regex.escape(name)}")

    /** In a tax headline, "ITC" is input tax credit: "GST ITC fraud" isn't about the company. */
    private val tax = r("\\bGST\\b|input[ -]tax|tax credit|(?:fake|bogus|wrongful|ineligible) (?:ITC|invoices?|bills?)|ITC (?:claims?|refunds?)|claim\\w* (?:of )?ITC")
    /** A fraud headline with only "ITC" in it is nearly always about that tax credit, so it has to say that it means the company. */
    private val firm = r("\\bITC(?: Ltd| Limited|['’]s)\\b|\\b(?:shares?|stock|cigarettes?|tobacco|hotels?|fmcg|board|shareholders?|auditors?|sebi)\\b")
    private fun aboutTax(title: String) = tax.containsMatchIn(title) || serious.containsMatchIn(title) && !firm.containsMatchIn(title)
    private val before = Regex("(\\p{Lu}[\\p{L}\\p{N}&.]*)(?:['’]s)? (?i:$person)\\b"); private val common = "new former ex its group interim the as top acting indian vice deputy current outgoing chief founder co-founder after with and".split(' ').toSet()

    /** Whether a headline about a leader is about [names]' own: not "Ola Slides, NVIDIA CEO Quits". */
    private fun own(title: String, names: List<String>): Boolean {
        val parts = title.split(Regex("[,;|:] | & | - ")).filter { leaders.containsMatchIn(it) }
        return parts.isEmpty() || parts.any { p -> names.any { p.contains(it, true) } || before.find(p)?.groupValues?.get(1)?.lowercase().let { it == null || it in common } }
    }

    fun search(name: String) = WebAnswers.news("\"$name\" (CEO OR resigns OR stake OR probe OR SEBI OR fraud OR profit) when:60d")

    /** The first headline of each kind that is about [c]: one that keeps it out of a plan, and one to know about. */
    fun read(xml: String, c: Company): Pair<Item?, Item?> {
        val names = (listOf(c.name) + c.name.removeSuffix(" of India").removeSuffix(" Industries")).distinct()
        // "17 Dec 2026: Headline - Paper"
        val all = WebAnswers.readNews(xml, 30).mapNotNull { l -> Regex("^(\\d{1,2} \\p{L}{3}) \\d{4}: (.+)$").find(l)?.let { Item(it.groupValues[2].substringBeforeLast(" - ").trim(), it.groupValues[1]) } }.filter { i -> names.any { n -> Regex("(?<![\\p{L}\\p{N}])${Regex.escape(n)}(?![\\p{L}\\p{N}])", RegexOption.IGNORE_CASE).containsMatchIn(i.title) } && !(c.symbol == "ITC" && aboutTax(i.title)) }
        return all.firstOrNull { i -> serious.containsMatchIn(i.title) || names.any { control(it).containsMatchIn(i.title) } } to all.firstOrNull { leaders.containsMatchIn(it.title) && own(it.title, names) || outlook.containsMatchIn(it.title) }
    }
}

/** A company after its analysis. */
class Judged(
    val it: Candidate, val checks: List<Pair<Boolean, String>>, val views: List<View>, /** Why it isn't considered, whatever its price. */ val out: String?,
    val call: Call, val callWhy: String, /** Below this price it would be looked at again. */ val again: Double?, val score: Double,
) {
    val name get() = it.stock.name
    val price get() = it.stock.price ?: 0.0
    val good get() = checks.count { c -> c.first }
    fun mark(s: Style) = views.firstOrNull { v -> v.style == s }?.mark
    fun with(out: String? = this.out, score: Double = this.score) = Judged(it, checks, views, out, call, callWhy, again, score)
}

/**
 * Chooses companies for money that stays invested for years, in the order in which an investor would: first the business (its numbers over years and in the last quarter,
 * its debts, the news about its leaders), then whether today's price is right, then how many shares fit the money. Everything is worked out here from numbers of today:
 * no company is written down as a pick, and no model has a say.
 */
object Planner {
    private fun pc(v: Double) = StockAnswers.pc(v)
    private fun short(v: Double) = StockAnswers.short(v)
    private fun times(v: Double) = String.format(Locale.ENGLISH, "%.2f", v)

    // ---------------- 1. the business ----------------

    /** Why the business isn't good enough for money that stays for years, or null. */
    private fun out(c: Candidate, f: Fundamentals?, checks: List<Pair<Boolean, String>>): String? = when {
        f == null || c.stock.price == null -> "I couldn't get its numbers"
        f.epsNow != null && f.epsNow <= 0 || f.pe != null && f.pe <= 0 -> "it makes a loss"
        f.oneOff -> "a one-time gain or loss is in its profit, so its numbers say little"
        f.pe == null || checks.size < (if (f.lender) 3 else 5) -> "too many of its numbers are missing"
        (f.roe ?: 0.0) < 12 -> "its return on equity is only ${pc(f.roe ?: 0.0)}"
        !f.lender && (f.debtToEquity ?: 0.0) >= 1.5 -> "its debt is ${times(f.debtToEquity!!)} times the owners' money"
        (f.pledged ?: 0.0) >= 10 -> "its promoters have pledged ${pc(f.pledged!!)} of their shares"
        (f.quarterProfit ?: 0.0) <= -15 -> "its profit in the last quarter was ${pc(-f.quarterProfit!!)} lower than a year before"
        (f.profit3 ?: f.profit5 ?: 0.0) < 0 -> "its profit has been falling for years"
        c.warnings.isNotEmpty() -> c.warnings[0].replaceFirstChar { it.lowercase() }
        c.trouble != null -> "there is news of ${c.trouble.day}: \u201c${c.trouble.title}\u201d"
        checks.count { it.first } * 10 < checks.size * 6 -> "only ${checks.count { it.first }} of its ${checks.size} checks look good"
        else -> null
    }

    /** The price over the average of its last 60 days of trading, in percent. */
    internal fun rush(p: Prices): Double? = p.takeIf { it.size >= 60 }?.close?.let { c -> (c.last() / c.takeLast(60).average() - 1) * 100 }

    internal fun views(s: StockAnswers.Stock): List<View> {
        val f = s.numbers ?: return emptyList(); val pe = f.pe ?: return emptyList(); val roe = f.roe ?: return emptyList()
        val debt = if (f.lender) 0.0 else f.debtToEquity; val usual = s.usualPe; val growth = f.profit5 ?: f.profit3; val rush = rush(s.history?.prices ?: Prices.NONE)
        val out = mutableListOf<View>()
        // solid, and cheap: banks by what they own, the others by what they earn
        out += when {
            roe < 12 -> View(Style.Price, Mark.No, "return on equity is only ${pc(roe)}")
            debt != null && debt >= 1 -> View(Style.Price, Mark.No, "debt is ${times(debt)} times the owners' money; below 1 is wanted")
            rush != null && rush > 25 -> View(Style.Price, Mark.No, "the price ran up ${pc(rush)} over its 60-day average")
            f.lender && f.pb != null -> View(Style.Price, if (f.pb <= 1) Mark.Yes else if (f.pb <= 1.5) Mark.Maybe else Mark.No, "it costs ${short(f.pb)} times its book value; up to 1.5 is wanted")
            f.lender -> View(Style.Price, Mark.Maybe, "its book value is missing")
            else -> View(Style.Price, if (pe < 22) Mark.Yes else if (pe <= 25) Mark.Maybe else Mark.No, if (pe < 22) "P/E ${short(pe)} is below 22" else if (pe <= 25) "P/E ${short(pe)} is a little high; below 22 is wanted" else "P/E ${short(pe)} is too high; up to 25 is wanted")
        }
        // a business that earns well for years with little debt; its price may be fair
        val long = f.roe5 ?: roe; val need = if (f.lender) 14.0 else 15.0; val losses = f.profit.values.any { it <= 0 }
        out += when {
            long < need || roe < need - 2 -> View(Style.Quality, Mark.No, "return on equity is ${pc(minOf(long, roe))}; ${need.toInt()}% or more is wanted")
            losses -> View(Style.Quality, Mark.No, "it had a year with a loss")
            debt != null && debt > 0.5 -> View(Style.Quality, Mark.No, "debt is ${times(debt)} times the owners' money; little or none is wanted")
            usual != null && pe > usual * 1.15 -> View(Style.Quality, Mark.Maybe, "a good business (return on equity ${pc(long)} over 5 years), but dearer than usual")
            else -> View(Style.Quality, Mark.Yes, "return on equity ${pc(long)}${if (f.roe5 != null) " over 5 years" else ""}${if (f.lender) "" else " with little debt"}")
        }
        // profit that grows fast enough for the price
        out += when {
            growth == null -> View(Style.Growth, Mark.Maybe, "its growth over years is missing")
            growth < 10 -> View(Style.Growth, Mark.No, "profit grew only ${pc(growth)} a year")
            roe < need - 1 -> View(Style.Growth, Mark.No, "return on equity is only ${pc(roe)}")
            else -> (pe / growth).let { peg -> View(Style.Growth, if (peg <= 1.2 && growth >= 12) Mark.Yes else if (peg <= 2) Mark.Maybe else Mark.No, "profit grew ${pc(growth)} a year, and P/E is ${short(pe)}" + if (peg > 2) ": too dear for that" else "") }
        }
        return out
    }

    // ---------------- 2. today's price ----------------

    private class Priced(val call: Call, val why: String, val again: Double? = null)

    private fun price(c: Candidate, views: List<View>): Priced {
        val s = c.stock; val f = s.numbers!!; val pe = f.pe!!; val usual = s.usualPe; val now = s.price!!; val rush = rush(s.history?.prices ?: Prices.NONE)
        if (rush != null && rush > 25) return Priced(Call.Wait, "the price ran up ${pc(rush)} over its 60-day average", s.history!!.prices.close.takeLast(60).average() * 1.1)
        if (pe > 60) return Priced(Call.Wait, "P/E ${short(pe)} is high for any company")
        // most of the ways of thinking must allow a "buy"
        val doubts = views.count { it.mark == Mark.No } >= 2
        if (usual != null) return when {
            pe > usual * 1.15 -> Priced(Call.Wait, "P/E is ${short(pe)}, and about ${short(usual)} was usual over 5 years", now * usual * 1.05 / pe)
            pe <= usual && !doubts -> Priced(Call.Buy, "P/E is ${short(pe)}, below the ${short(usual)} that was usual over 5 years")
            pe <= usual -> Priced(Call.Fair, "P/E is ${short(pe)}, below its usual ${short(usual)}, but most of the ways of thinking say no")
            else -> Priced(Call.Fair, "P/E is ${short(pe)}, close to its usual ${short(usual)}")
        }
        val over = c.overTrade ?: return if (views.any { it.style == Style.Price && it.mark != Mark.No }) Priced(Call.Fair, "P/E is ${short(pe)}; what was usual isn't known") else Priced(Call.Wait, "P/E is ${short(pe)}, and I can't tell if that is usual for it")
        return when {
            over > 15 -> Priced(Call.Wait, "P/E is ${short(pe)}, ${pc(over)} over its industry", now * 1.1 / (1 + over / 100))
            over <= 0 && !doubts -> Priced(Call.Buy, "P/E is ${short(pe)}, ${if (over < -0.5) "${pc(-over)} below" else "like"} its industry")
            else -> Priced(Call.Fair, "P/E is ${short(pe)}, close to its industry")
        }
    }

    fun judge(c: Candidate): Judged {
        val checks = StockAnswers.checks(c.stock); val views = views(c.stock); val f = c.stock.numbers
        val out = out(c, f, checks) ?: if (views.size == 3 && views.all { it.mark == Mark.No }) "none of the three ways of thinking would choose it" else null
        if (f?.pe == null || c.stock.price == null || f.pe <= 0) return Judged(c, checks, views, out ?: "too many of its numbers are missing", Call.Wait, "", null, 0.0)
        // such companies look cheapest when metal prices are high, just before their profit falls again
        val swings = c.sector == Sector.Metals
        val p = price(c, views).let { if (swings && it.call == Call.Buy) Priced(Call.Fair, it.why + ", but that can mislead: its profit rises and falls with metal prices") else it }
        val marks = if (views.isEmpty()) 0.0 else views.sumOf { v -> when (v.mark) { Mark.Yes -> 1.0; Mark.Maybe -> 0.5; Mark.No -> 0.0 } } / views.size
        val brokers = c.brokers?.takeIf { it.second >= 10 }?.let { (it.first - 50) / 50 * 0.05 } ?: 0.0
        val score = 0.45 * checks.count { it.first } / maxOf(1, checks.size) + 0.4 * marks + (if (p.call == Call.Buy) 0.15 else if (p.call == Call.Fair) 0.07 else 0.0) + brokers - (if (c.note != null) 0.05 else 0.0) - if (swings) 0.1 else 0.0
        return Judged(c, checks, views, out, p.call, p.why, p.again, score)
    }

    // ---------------- 3. the money ----------------

    class Pick(val what: Judged, val shares: Int) { val cost get() = shares * what.price }

    /**
     * [picks] are to buy today, best first; without an amount they have no shares. [wait] are good companies whose price isn't right, and [out] those that were set aside,
     * with the reason. [dear] cost too much a share for this amount.
     */
    class Plan(val asked: Lookup.Plan, val picks: List<Pick>, val wait: List<Judged>, val out: List<Judged>, val dear: List<Judged>, val looked: Int, val tickertape: Boolean, /** What to know about where the numbers are from. */ val hint: String? = null, /** The companies whose news couldn't be read. */ private val unread: Set<String> = emptySet(), /** What the owner has already, when that is known. */ val own: Shares? = null, /** Good companies of which the owner has a lot already. */ val plenty: List<Judged> = emptyList()) {
        val withoutNews get() = picks.map { it.what.name }.filter { it in unread }
        val spent get() = picks.sumOf { it.cost }
        val left get() = asked.amount?.let { it - spent }
    }

    /** How many companies an amount is spread over, when enough of them are good. */
    internal fun spread(amount: Double?) = when { amount == null -> 5; amount < 3000 -> 2; amount < 10_000 -> 3; amount < 60_000 -> 4; amount < 200_000 -> 5; else -> 6 }
    /** The most of the money that goes into one of [n] companies. */
    private fun most(n: Int) = when (n) { 1 -> 1.0; 2 -> 0.7; 3 -> 0.5; 4 -> 0.4; else -> 0.3 }

    fun plan(asked: Lookup.Plan, all: List<Judged>, tickertape: Boolean, hint: String? = null, looked: Int? = null, unread: Set<String> = emptySet(), own: Shares? = null): Plan {
        val plenty = mutableListOf<Judged>()
        val seen = all.filter { it.it.stock.company.symbol !in asked.without && it.it.stock.company.symbol !in asked.left }.map { j -> if (own == null || j.out != null) j else spare(j, own, asked).also { if (it.out != null && j.call != Call.Wait) plenty += j } }
        val (bad, sound) = seen.partition { it.out != null }
        val (wait, now) = sound.sortedByDescending { it.score }.partition { it.call == Call.Wait }
        // charges and taxes for buying
        val money = asked.amount?.let { it * 0.997 }
        val want = spread(asked.amount)
        fun choose(n: Int): List<Judged> {
            val limit = money?.let { it * most(if (want <= 2) n else want) }; val out = mutableListOf<Judged>()
            val each = if (asked.sectors.size in 1..2) 3 else 1
            for (j in now) if (out.size < n && out.count { it.it.sector == j.it.sector } < each && (limit == null || j.price <= limit)) out += j
            // the dearest goes when one share of each is already too much
            while (money != null && out.sumOf { it.price } > money) out.remove(out.maxBy { it.price })
            return out
        }
        val chosen = if (want <= 2) (want downTo 1).firstNotNullOfOrNull { n -> choose(n).takeIf { it.size == n } }.orEmpty() else choose(want)
        val dear = if (money == null) emptyList() else now.filter { it.price > money * most(if (want <= 2) 1 else want) }
        return Plan(asked, if (money == null) chosen.map { Pick(it, 0) } else share(chosen, money, most(if (want <= 2) maxOf(1, chosen.size) else want)), wait, bad, dear, looked ?: seen.size, tickertape, hint, unread, own, plenty)
    }

    /** From this part of the money on, no more is put into a company that is owned already, in percent. */
    internal const val ENOUGH = 10.0

    /** Leaves [j] out when a lot of the owner's money is in it or in its trade, and prefers trades that they have little of. A trade that was asked for is only told about. */
    private fun spare(j: Judged, own: Shares, asked: Lookup.Plan): Judged {
        val one = own.of(j.it.stock.company.symbol); val trade = j.it.sector?.let(own::of) ?: 0.0
        return when {
            one >= ENOUGH -> j.with(out = "you already have ${one.roundToInt()}% of your money in it")
            trade >= Shares.TRADE && asked.sectors.isEmpty() -> j.with(out = "you already have ${trade.roundToInt()}% of your money in ${j.it.sector!!.title}")
            else -> j.with(score = j.score - trade / 100 * 0.3)
        }
    }

    /** Whole shares: one of each, then always one of the company that is furthest behind its part. A price that is only fair gets less. */
    internal fun share(chosen: List<Judged>, money: Double, most: Double): List<Pick> {
        if (chosen.isEmpty()) return emptyList()
        val weight = chosen.map { (if (it.call == Call.Buy) 1.0 else 0.7) * (0.5 + it.score) }; val target = weight.map { minOf(it / weight.sum() * money, most * money) }
        val n = IntArray(chosen.size) { 1 }; var left = money - chosen.sumOf { it.price }
        while (true) {
            val i = chosen.indices.filter { chosen[it].price <= left && (n[it] + 1) * chosen[it].price <= minOf(most * money, target[it] * 1.35) }.maxByOrNull { (target[it] - n[it] * chosen[it].price) / target[it] } ?: break
            n[i]++; left -= chosen[i].price
        }
        return chosen.mapIndexed { i, j -> Pick(j, n[i]) }
    }
}

/** What the chat shows under a plan. Everything in it is ready to be shown. */
class PlanCard(val title: String, val prices: String, val picks: List<Row>, val totals: List<Pair<String, String>>, val wait: List<Pair<String, String>>, val out: List<Pair<String, String>>, val notes: List<String>, val from: String, /** Symbols that were ruled out, those that earlier plans picked, and how often others were asked for: what the next wish for others has to know. */ val without: List<String> = emptyList(), val left: List<String> = emptyList(), val deep: Int = 0, /** In rupees, for "other stocks". */ val amount: Double? = null) {
    /** [ways]: a style's title, "+", "~" or "-", and the reason. */
    class Row(val name: String, val buy: String, val cost: String, val call: String, val why: String, val good: List<String>, val watch: List<String>, val ways: List<Triple<String, String, String>>, val symbol: String? = null)

    /** The symbols of the picks. A plan of an older version has only their names. */
    val picked get() = picks.mapNotNull { it.symbol ?: Companies.of(it.name).firstOrNull()?.symbol }

    fun toJson(): JSONObject {
        fun pairs(l: List<Pair<String, String>>) = JSONArray().apply { l.forEach { put(JSONArray(listOf(it.first, it.second))) } }
        return JSONObject().put("title", title).put("prices", prices).put("totals", pairs(totals)).put("wait", pairs(wait)).put("out", pairs(out)).put("notes", JSONArray(notes)).put("from", from).put("without", JSONArray(without)).put("left", JSONArray(left)).put("deep", deep).put("amount", amount).put("picks", JSONArray().apply {
            picks.forEach { p -> put(JSONObject().put("name", p.name).put("symbol", p.symbol).put("buy", p.buy).put("cost", p.cost).put("call", p.call).put("why", p.why).put("good", JSONArray(p.good)).put("watch", JSONArray(p.watch)).put("ways", JSONArray().apply { p.ways.forEach { put(JSONArray(listOf(it.first, it.second, it.third))) } })) }
        })
    }

    companion object {
        fun fromJson(o: JSONObject): PlanCard {
            fun texts(a: JSONArray?) = a?.let { (0 until it.length()).map(it::getString) }.orEmpty()
            fun pairs(k: String) = o.optJSONArray(k)?.let { a -> (0 until a.length()).map { a.getJSONArray(it).let { p -> p.getString(0) to p.getString(1) } } }.orEmpty()
            val picks = o.optJSONArray("picks")?.let { a -> (0 until a.length()).map { a.getJSONObject(it) } }.orEmpty().map { p ->
                Row(p.getString("name"), p.optString("buy"), p.optString("cost"), p.optString("call"), p.optString("why"), texts(p.optJSONArray("good")), texts(p.optJSONArray("watch")), p.optJSONArray("ways")?.let { a -> (0 until a.length()).map { a.getJSONArray(it).let { w -> Triple(w.getString(0), w.getString(1), w.getString(2)) } } }.orEmpty(), p.optString("symbol").ifEmpty { null })
            }
            return PlanCard(o.getString("title"), o.optString("prices"), picks, pairs("totals"), pairs("wait"), pairs("out"), texts(o.optJSONArray("notes")), o.optString("from"), texts(o.optJSONArray("without")), texts(o.optJSONArray("left")), o.optInt("deep"), o.optDouble("amount").takeIf { !it.isNaN() })
        }
    }
}

/** Puts a plan in words, short enough to be said aloud, and on a card. */
object PlanAnswers {
    private fun rupees(v: Double) = "₹" + MarketAnswers.number(v, true, 0)
    private fun list(l: List<String>, and: String = "and") = if (l.size < 2) l.joinToString() else l.dropLast(1).joinToString(", ") + " $and " + l.last()
    private fun shares(n: Int) = if (n == 1) "1 share" else "$n shares"

    /** Shares can lose half their price in a bad year, and need time to come back. */
    fun tooSoon(l: Lookup.Plan) = l.years != null && l.years < 3
    fun soon(tamil: Boolean) = if (tamil) "மூன்று ஆண்டுகளுக்குள் தேவைப்படும் பணத்துக்கு பங்குகள் ஏற்றவை அல்ல. ஒரு மோசமான ஆண்டில் பங்கு விலை பாதியாகக் கூடக் குறையலாம். அதற்கு வங்கி வைப்பு நிதி பாதுகாப்பானது. ஐந்து ஆண்டுகளுக்கு மேல் வைத்திருக்கக்கூடிய தொகையைச் சொன்னால், பங்குகளைப் பார்த்துச் சொல்கிறேன்."
        else "I wouldn't put that into shares. Money that you need within three years is safer in a bank deposit, because shares can lose half their price in a bad year. Tell me an amount that can stay for five years or more, and I will look for companies."

    /** What is good about it, and what to watch, from the checks. The price is told apart. */
    private fun strong(j: Judged): List<String> {
        val f = j.it.stock.numbers!!
        return listOfNotNull(
            f.roe?.takeIf { it >= if (f.lender) 14 else 15 }?.let { "return on equity ${StockAnswers.pc(it)}" },
            (f.profit3 ?: f.profit5)?.takeIf { it >= 10 }?.let { "profit up ${StockAnswers.pc(it)} a year over ${if (f.profit3 != null) 3 else 5} years" },
            f.takeIf { !it.lender }?.debtToEquity?.takeIf { it < 0.2 }?.let { "hardly any debt" }, f.quarterProfit?.takeIf { it in 10.0..300.0 }?.let { "profit up ${StockAnswers.pc(it)} in the last quarter" },
            j.it.brokers?.takeIf { it.second >= 10 && it.first >= 70 }?.let { "${it.first.roundToInt()}% of ${it.second} analysts say buy" },
        )
    }
    private fun weak(j: Judged): List<String> = listOfNotNull(j.it.note?.let { "news of ${it.day}: \u201c${it.title}\u201d" }) +
        j.checks.filter { !it.first && !it.second.startsWith("P/E") }.map { it.second.substringBefore(" (good").replace(" grew ", " grew only ").replaceFirstChar(Char::lowercase) } +
        listOfNotNull(j.it.brokers?.takeIf { it.second >= 10 && it.first < 40 }?.let { "only ${it.first.roundToInt()}% of ${it.second} analysts say buy" }) +
        j.views.filter { it.mark == Mark.No && it.style == Style.Price }.map { "by ${it.style.person}'s way of thinking it is a no: ${it.why}" }

    private fun day(time: Long, zone: TimeZone) = Calendar.getInstance(zone).apply { timeInMillis = time }.let { it.get(Calendar.YEAR) * 1000 + it.get(Calendar.DAY_OF_YEAR) }
    private fun taken(p: List<Judged>) = p.mapNotNull { it.it.stock.quote?.time }.maxOrNull()

    /** The names of what was picked before and is left out now. */
    private fun left(p: Planner.Plan) = p.asked.left.map { Companies.symbol(it)?.name ?: it }
    /** When none is good enough at any price: the ones that failed the least. */
    private fun closest(p: Planner.Plan) = p.out.filter { it.checks.size >= 3 }.sortedByDescending { it.score }.take(2)
    private fun lower(why: String) = if (why.startsWith("P/E")) why else why.replaceFirstChar { it.lowercase() }

    private fun none(p: Planner.Plan): String {
        val money = p.asked.amount
        if (p.asked.other && !(p.dear.isNotEmpty() && money != null)) return "I have no other company to suggest today. I looked at the numbers of ${p.looked} more by the same rules, and " + (if (p.wait.isEmpty()) "none was good enough." else "the good ones cost too much now.") + (if (p.asked.left.isEmpty()) "" else " ${if (p.asked.left.size > 6) "The ${p.asked.left.size} companies" else list(left(p))} from before ${if (p.asked.left.size == 1) "stays" else "stay"} my answer.")
        if (p.dear.isNotEmpty() && money != null) return "With ${rupees(money)} I found nothing to buy today: one share of each company that passed costs more. The cheapest is ${p.dear.minBy { it.price }.let { "${it.name} at ${rupees(it.price)}" }}. An index fund of the Nifty 50 takes small amounts."
        return "I wouldn't buy anything today. I looked at the numbers of ${p.looked} companies, and " + (if (p.wait.isEmpty()) (if (p.plenty.isEmpty()) "none was good enough." else "no other one was good enough.") else "the good ones cost too much now.") + " Keeping the money and asking again in a few weeks is also a plan."
    }
    /** What would have been good, but not for someone who has so much of it. */
    private fun plenty(p: Planner.Plan) = "I left out ${list(p.plenty.sortedByDescending { it.score }.take(3).map { it.name })}, because you own a lot of ${if (p.plenty.size == 1) "it or its industry" else "them or their industries"} already."
    private fun waits(p: Planner.Plan, most: Int = 2) = p.wait.filter { it.again != null }.take(most).map { "${it.name} (below about ${rupees(it.again!!)})" }

    fun say(p: Planner.Plan, zone: TimeZone, clock24: Boolean, brief: Boolean, now: Long = System.currentTimeMillis()): String {
        val money = p.asked.amount; val out = mutableListOf<String>()
        if (p.picks.isEmpty()) {
            out += none(p); if (p.plenty.isNotEmpty()) out += plenty(p)
            val near = waits(p, if (p.asked.other) 3 else 2)
            if (near.isNotEmpty()) out += if (p.asked.other) if (near.size == 1) "The nearest is ${near[0]}. At that price I would look at it again." else "The nearest are ${list(near)}. At those prices I would look at them again." else "I would look again at ${list(near)}."
            else if (p.asked.other && p.dear.isEmpty()) closest(p).takeIf { it.isNotEmpty() }?.let { l -> out += "The nearest: " + l.joinToString("; ") { "${it.name}, but ${lower(it.out!!)}" }.trimEnd('.') + "." }
            return out.joinToString("\n\n")
        }
        out += if (money == null) "${if (p.asked.other) "Other companies I would choose today:" else "Today I would choose"} ${list(p.picks.map { it.what.name })}. Tell me an amount, and I will work out how many shares of each."
        else "For ${rupees(money)} today I would ${if (p.asked.other) "also consider" else "buy"} ${list(p.picks.map { "${shares(it.shares)} of ${it.what.name}" })}. That costs ${rupees(p.spent)}, and ${rupees(p.left!!)} stays."
        if (p.asked.left.isNotEmpty()) out += "These are others than ${if (p.asked.left.size > 6) "the ${p.asked.left.size} companies that I picked before" else list(left(p)) + ", which I picked before"}. They passed the same rules."
        out += p.picks.joinToString("\n") { x ->
            val j = x.what; val s = strong(j).take(if (brief) 1 else 2); val w = weak(j).firstOrNull()
            "- **${j.name}:** ${j.call.said}. ${j.callWhy.replaceFirstChar { it.uppercase() }}." + (if (s.isEmpty()) "" else " ${list(s).replaceFirstChar { it.uppercase() }}.") + if (brief || w == null) "" else " To watch: $w."
        }
        if (p.picks.size == 1 && money != null && money < 3000) out += "All of it then hangs on one company. An index fund of the Nifty 50 spreads even a small amount over 50."
        else if (money != null && p.left!! > money * 0.25) out += "The rest waits: not enough other companies are good and fairly priced today."
        if (!brief) waits(p).takeIf { it.isNotEmpty() }?.let { out += "Good, but too dear today: ${list(it)}." }
        if (p.plenty.isNotEmpty()) out += plenty(p)
        val t = taken(p.picks.map { it.what })
        if (p.withoutNews.isNotEmpty()) out += "I couldn't read the news about ${list(p.withoutNews)} just now, so look at it before you buy."
        out += (if (t == null) p.picks.firstNotNullOfOrNull { it.what.it.stock.numbers?.time }?.let { "These are Screener.in's prices of ${it.replace(" - ", ", ")}. " }.orEmpty() else "These are the prices of ${MarketAnswers.taken(t, zone, clock24)}${if (day(t, zone) != day(now, zone)) ", the last ones before today" else ""}. ") +
            "It is only for money that can stay for five years or more. I can judge a price, but not when it will rise, and nobody can promise a gain. You place the order yourself."
        return out.joinToString("\n\n")
    }

    /** What this app thinks of one company that someone asked about, in the same three steps. */
    fun about(s: StockAnswers.Stock): String? {
        if (s.numbers == null || s.company.index) return null
        val j = Planner.judge(Candidate(s, null)); val views = j.views.groupBy { it.mark }
        val ways = listOf(Mark.Yes to "yes", Mark.Maybe to "maybe", Mark.No to "no").mapNotNull { (m, w) -> views[m]?.let { v -> "$w (${v.joinToString(", ") { it.style.person }})" } }
        return (if (j.out != null) "For money that stays for years I would leave it out: ${j.out}." else "Today's price: ${j.call.said}. ${j.callWhy.replaceFirstChar { it.uppercase() }}.") + if (ways.isEmpty()) "" else " By known investors' ways of thinking: ${ways.joinToString(", ")}."
    }

    /** The same in Tamil, shorter: the card has the rest. */
    fun sayTamil(p: Planner.Plan, zone: TimeZone, clock24: Boolean): String {
        val money = p.asked.amount
        val before = if (p.asked.left.isEmpty()) "" else "முன்பு சொன்ன ${if (p.asked.left.size > 6) "${p.asked.left.size} நிறுவனங்கள்" else left(p).joinToString(", ")} இதில் இல்லை."
        if (p.picks.isEmpty() && p.asked.other) {
            val near = p.wait.filter { it.again != null }.take(3).map { "${it.name} (சுமார் ${rupees(it.again!!)}-க்குக் கீழே)" }
            return listOf("இன்று சொல்வதற்கு வேறு நிறுவனம் இல்லை. அதே விதிகளின்படி மேலும் ${p.looked} நிறுவனங்களைப் பார்த்தேன். " + (if (p.dear.isNotEmpty() && money != null) "தகுதியான நிறுவனங்களின் ஒரு பங்கின் விலையே இந்தத் தொகைக்கு அதிகம்." else if (p.wait.isEmpty()) "எதுவும் போதுமான அளவு நன்றாக இல்லை." else "நல்ல நிறுவனங்களின் விலை இப்போது அதிகம்."), before, if (near.isEmpty()) "" else "விலை குறைந்தால் மீண்டும் பார்க்கலாம்: ${near.joinToString(", ")}.").filter { it.isNotEmpty() }.joinToString("\n\n")
        }
        if (p.picks.isEmpty()) return "இன்று எதையும் வாங்க வேண்டாம் என்பது என் கருத்து. ${p.looked} நிறுவனங்களின் கணக்குகளைப் பார்த்தேன். " + (if (p.dear.isNotEmpty() && money != null) "தகுதியான நிறுவனங்களின் ஒரு பங்கின் விலையே ${rupees(money)}-ஐ விட அதிகம்." else if (p.wait.isEmpty()) "எதுவும் போதுமான அளவு நன்றாக இல்லை." else "நல்ல நிறுவனங்களின் விலை இப்போது அதிகம்.") + " சில வாரங்கள் கழித்து மீண்டும் கேளுங்கள்."
        val first = if (money == null) "இன்று நான் தேர்ந்தெடுப்பவை: ${p.picks.joinToString(", ") { it.what.name }}. தொகையைச் சொன்னால், எத்தனை பங்குகள் என்று கணக்கிடுகிறேன்."
        else "${rupees(money)}-க்கு இன்று வாங்கக்கூடியவை: ${p.picks.joinToString(", ") { "${it.what.name} ${it.shares} பங்கு" }}. மொத்தம் ${rupees(p.spent)}, மீதி ${rupees(p.left!!)}."
        val each = p.picks.joinToString("\n") { "- **${it.what.name}:** ${it.what.call.tamil}. P/E ${StockAnswers.short(it.what.it.stock.numbers!!.pe!!)}" + (it.what.it.stock.usualPe?.let { u -> ", வழக்கமாக சுமார் ${StockAnswers.short(u)}" } ?: "") + "." }
        val t = taken(p.picks.map { it.what })
        return listOfNotNull(first, before.ifEmpty { null }, each, (if (t == null) "" else "இவை ${MarketAnswers.taken(t, zone, clock24)} விலைகள். ") + "ஐந்து ஆண்டுகளுக்கு மேல் வைத்திருக்கும் பணத்துக்கு மட்டும் இது பொருந்தும். லாபம் கிடைக்கும் என்று யாரும் உறுதி சொல்ல முடியாது. வாங்குவது உங்கள் முடிவு.").joinToString("\n\n")
    }

    fun card(p: Planner.Plan, zone: TimeZone, clock24: Boolean, from: String): PlanCard {
        val money = p.asked.amount; val t = taken(p.picks.map { it.what }.ifEmpty { p.wait })
        return PlanCard(
            if (p.picks.isEmpty()) (if (p.asked.other && p.dear.isEmpty()) "No other company passes today" else "Nothing to buy today") else if (money == null) (if (p.asked.other) "Other companies to buy today" else "Companies to buy today") else "${rupees(money)} in ${if (p.asked.other) "other " else ""}shares", t?.let { "Prices of ${MarketAnswers.taken(it, zone, clock24)}" }.orEmpty(),
            p.picks.map { x -> val j = x.what; PlanCard.Row(j.name, if (money == null) "" else "${shares(x.shares)} at ₹${MarketAnswers.number(j.price, true, if (j.price % 1.0 == 0.0) 0 else 2)}", if (money == null) rupees(j.price) else rupees(x.cost), j.call.said.replaceFirstChar { it.uppercase() }, j.callWhy.replaceFirstChar { it.uppercase() },
                (listOf("${j.good} of ${j.checks.size} checks of the business look good") + strong(j)).map { s -> s.replaceFirstChar { it.uppercase() } }, weak(j).filter { "way of thinking" !in it }.take(3).map { s -> s.replaceFirstChar { it.uppercase() } },
                j.views.map { v -> Triple("${v.style.title} (${v.style.person})", when (v.mark) { Mark.Yes -> "+"; Mark.Maybe -> "~"; Mark.No -> "-" }, v.why.replaceFirstChar { it.uppercase() }) }, j.it.stock.company.symbol) },
            if (money == null || p.picks.isEmpty()) emptyList() else listOf("Shares cost" to rupees(p.spent), "Stays for charges and later" to rupees(p.left!!)),
            p.wait.take(4).map { it.name to it.callWhy.replaceFirstChar { c -> c.uppercase() } + (it.again?.let { v -> ". Look again below about ${rupees(v)}" } ?: "") + "." },
            (p.dear.map { it.name to "One share costs ${rupees(it.price)}, too much of this amount." } + p.out.map { it.name to it.out!!.replaceFirstChar { c -> c.uppercase() }.trimEnd('.') + "." }).take(12),
            listOfNotNull(p.hint, p.own?.let { "It takes into account the ${it.all.size} holdings you have: nothing more of a company with ${Planner.ENOUGH.toInt()}% of your money, or of an industry with ${Shares.TRADE.toInt()}%." }, "Looked at ${p.looked} companies${if (p.tickertape) " that Tickertape found" else ", all big and well known"}.", "The three ways of thinking follow what these investors are known for. The limits are Thunai's; it is not their advice.", "A CEO's character can't be measured. Thunai only looks for news about the leaders, fraud and a change of owner."), from,
            p.asked.without, p.asked.left, p.asked.deep, money,
        )
    }
}
