package com.bspblueprint.aihelper.web

/**
 * The gold and silver funds that are bought like shares, on the NSE. [sid] is Tickertape's own name for one. A unit of a fund is a small part of a gram, so its
 * price is not the price of gold.
 */
enum class Etf(val symbol: String, val sid: String, val title: String, val gold: Boolean, /** The ways to name this one fund. */ internal val words: String) {
    GoldBees("GOLDBEES", "GBES", "Nippon India Gold BeES", true, "gold ?bees|nippon(?: india)? gold"),
    IciciGold("GOLDIETF", "IPEG", "ICICI Prudential Gold ETF", true, "goldietf|icici(?: prudential| pru)? gold"),
    TataGold("TATAGOLD", "TATAG", "Tata Gold ETF", true, "tatagold|tata gold(?= (?:etf|share|unit|price))"),
    HdfcGold("HDFCGOLD", "HDGO", "HDFC Gold ETF", true, "hdfcgold|hdfc gold(?= (?:etf|share|unit|price))"),
    SbiGold("SBIGOLD", "SBIG", "SBI Gold ETF", true, "sbigold|setfgold|sbi gold(?= (?:etf|share|unit|price))"),
    KotakGold("GOLD1", "KTGF", "Kotak Gold ETF", true, "kotak gold(?= (?:etf|share|unit|price))"),
    SilverBees("SILVERBEES", "NETFS", "Nippon India Silver ETF", false, "silver ?bees|nippon(?: india)? silver"),
    TataSilver("TATSILV", "TATSI", "Tata Silver ETF", false, "tatsilv|tata silver(?= (?:etf|share|unit|price))"),
    IciciSilver("SILVERIETF", "ICICS", "ICICI Prudential Silver ETF", false, "silverietf|icici(?: prudential| pru)? silver"),
}

/** Understands a question about the price of a gold or silver fund. Without this it reads as a question for the price of the metal. */
object EtfQuestion {
    private fun r(p: String) = Regex(p, RegexOption.IGNORE_CASE)
    private val one by lazy { Etf.entries.map { it to r("\\b(?:${it.words})(?![\\p{L}\\p{N}])") } }
    /** "Gold ETF", "ETF of silver", "gold share price": nobody sells a share of the metal itself. */
    private val kind = listOf("gold" to true, "silver" to false).map { (metal, gold) ->
        r("\\b$metal(?:(?: and | & | )(?:gold|silver))? ?(?:etfs?|bees|exchange[ -]traded funds?)\\b|\\b(?:etfs?|exchange[ -]traded funds?) (?:of |for |in )?$metal\\b|\\b$metal (?:shares?|stocks?|units?) (?:price|rate|value)\\b|\\b(?:price|rate|value) of (?:a |one |the )?$metal (?:shares?|stocks?|units?|etfs?)\\b") to gold
    }
    /** Then it is about funds, or about tax, or the like, and the price doesn't answer it. */
    private val other = r("\\b(?:difference|differs?|better|tax\\w*|why|how (?:to|do|does|can)|explain|meaning|means?|what is (?:a |an )?(?:gold |silver )?etf\\b(?! (?:price|rate|today))|fund of funds?|mutual|nav|invest\\w*|sgb|sovereign gold bond)\\b")

    fun of(question: String): Lookup.Etfs? {
        val q = question.trim().trimEnd('?', '.', '!', ' ')
        if (q.length > 100 || other.containsMatchIn(q)) return null
        val named = one.filter { it.second.containsMatchIn(q) }.map { it.first }
        if (named.isNotEmpty()) return Lookup.Etfs(named)
        val metals = kind.filter { it.first.containsMatchIn(q) }.map { it.second }.toMutableSet()
        // "gold and silver ETF"
        if (metals.isNotEmpty() && r("\\bgold\\b").containsMatchIn(q)) metals += true
        if (metals.isNotEmpty() && r("\\bsilver\\b").containsMatchIn(q)) metals += false
        return Etf.entries.filter { it.gold in metals }.takeIf { it.isNotEmpty() }?.let(Lookup::Etfs)
    }
}

/** A fund's price and how it moved, ready to be shown. */
internal class EtfPrice(val fund: Etf, val price: Double, /** Such as "+0.50% today". */ val change: String, val from: String)

internal object EtfAnswers {
    fun say(l: Lookup.Etfs, got: List<EtfPrice>, taken: String?): Pair<String, TableCard> {
        val kind = when { l.of.all { it.gold } -> "Gold"; l.of.none { it.gold } -> "Silver"; else -> "Gold and silver" }
        fun rupees(v: Double) = "₹" + MarketAnswers.number(v, true)
        val first = got[0]
        val intro = if (got.size == 1) "${first.fund.title} (${first.fund.symbol}) is ${rupees(first.price)} a unit, ${first.change}."
            else "$kind ETFs on the NSE are in the table. ${first.fund.title} (${first.fund.symbol}) is ${rupees(first.price)} a unit."
        val text = listOfNotNull(
            intro,
            "An ETF is bought like a share. The price of one unit isn't the price of a gram of ${if (kind == "Silver") "silver" else "gold"}.",
            (l.of - got.map { it.fund }.toSet()).takeIf { it.isNotEmpty() }?.let { m -> "I couldn't get ${m.joinToString(", ") { it.symbol }} just now." },
            taken,
        ).joinToString(" ")
        val from = got.map { it.from }.distinct().joinToString(", ")
        return text to TableCard(listOf("ETF", "Unit price", "Change"), got.map { listOf("${it.fund.title} (${it.fund.symbol})", rupees(it.price), it.change) }, "From $from")
    }
}
