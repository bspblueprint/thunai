package com.bspblueprint.aihelper.web

import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.ServerSocket
import java.net.URL

/** Where the key for Tickertape is kept. */
interface KeyBox { fun load(): Access?; fun save(a: Access?) }

/**
 * Reads companies' numbers from the owner's Tickertape account, over the server that Tickertape runs for AI apps (tickertape.in/mcp). It can only read, in two ways that don't
 * depend on each other: the sign-in asks for market data, and for the portfolio only when the owner wants that, but never for trades; and [READS] and [MINE] are the whole
 * list of tools that this code will ever call.
 */
class Tickertape(private val box: KeyBox, private val server: String = "https://mcp.tickertape.in/mcp", /** See [SignIn]. */ home: String? = null, ours: (URL) -> Boolean = { it.protocol == "https" && (it.host == "tickertape.in" || it.host.endsWith(".tickertape.in")) }) {
    private val signIn = SignIn(server, "Tickertape", "Thunai", home, ours)
    @Volatile private var access: Access? = runCatching { box.load() }.getOrNull()
    private val talk = ToolServer(server, ::key)
    val connected get() = access != null

    /** Whether the owner lets it read the shares that they own. */
    val seesMine get() = access?.scope.orEmpty().split(' ').contains(PORTFOLIO)

    /** See [SignIn.begin]. With [mine], it asks to read the owner's shares as well. */
    fun begin(port: Int, mine: Boolean, wait: Long = SignIn.WAIT) = signIn.begin(port, if (mine) "market_data $PORTFOLIO" else "market_data", wait)
    /** See [SignIn.finish]. */
    fun finish(door: ServerSocket, begun: Begun) = signIn.finish(door, begun) { a -> try { box.save(a) } catch (e: Exception) { throw IOException("this phone couldn't lock the key away") }; access = a }
    fun disconnect() { access = null; box.save(null) }

    @Synchronized private fun key(refused: Boolean): String {
        val a = access ?: throw SignInNeeded()
        if (!refused && System.currentTimeMillis() < a.until - 60_000) return a.token
        return try { signIn.renew(a).also { box.save(it); access = it }.token } catch (e: SignInNeeded) { disconnect(); throw e }
    }

    internal fun read(tool: String, arguments: JSONObject): String {
        require(tool in READS || tool in MINE && seesMine) { "$tool isn't one of the tools that only read" }
        return talk.call(tool, arguments)
    }

    // ---------------- what is asked ----------------

    /** The biggest companies of [s] that earn well, best known first. With [most], only those with a share price up to it. */
    fun search(s: Sector, most: Double?, page: Int = 0): List<Row> {
        val match = JSONObject().put("subindustry", JSONArray(s.codes)).put("roe", JSONObject().put("g", 12)).put("mrktCapf", JSONObject().put("g", 20_000))
        if (most != null) match.put("lastPrice", JSONObject().put("l", most))
        return rows(read("in_screen_stocks_read", JSONObject().put("universe", "Nifty 500").put("match", match.toString()).put("project", JSONArray(FIELDS)).put("sortBy", "mrktCapf").put("sortOrder", -1).put("limit", 8).apply { if (page > 0) put("skip", page * 8) }), s)
    }

    /** The shares that the owner has, of all brokers that are linked at Tickertape. */
    fun mine(): List<Owned> = readMine(read("pf_stocks_holdings_read", JSONObject()))
    /** The numbers of [all] by Tickertape's names for them. It gives ten at a time. */
    fun numbers(all: List<Owned>): Map<String, Row> = all.mapNotNull { it.id }.distinct().chunked(10).flatMap { ids -> rows(read("in_screen_stocks_read", JSONObject().put("sids", JSONArray(ids)).put("project", JSONArray(FIELDS)).put("limit", 10)), null) }.associateBy { it.id }

    private fun income(sid: String, period: String, count: Int) = read("in_stock_financials_read", JSONObject().put("type", "income").put("income", JSONObject().put("sid", sid).put("period", period).put("count", count)))
    /** The years' and quarters' profits of a company, added to what the search gave. */
    fun years(r: Row): Fundamentals = numbers(r, income(r.id, "annual", 6), income(r.id, "interim", 6))
    fun warnings(r: Row): List<String> = readWarnings(read("in_stock_analysis_read", JSONObject().put("sid", r.id).put("sections", JSONArray(listOf("scorecard")))))

    /** One company of a search. [id] is Tickertape's own name for it. */
    class Row(val id: String, val company: Company, val sector: Sector?, internal val m: JSONObject) {
        internal fun n(k: String): Double? = m.optDouble(k).takeIf { !it.isNaN() }
        val price get() = n("lastPrice")
        val overTrade get() = n("pePremSi")
        val brokers get() = n("breco")?.let { b -> n("totalAnalysts")?.let { b to it.toInt() } }
        val numbers by lazy { numbers(this, null, null) }
    }

    companion object {
        /** The only tools that are ever called. Tickertape has others, which place orders or change lists; none of them can get in here by a question or an answer. */
        val READS = setOf("in_screen_stocks_read", "in_stock_financials_read", "in_stock_analysis_read")

        /** The same, for what the owner has. Only called when the owner allowed that at the sign-in. */
        val MINE = setOf("pf_stocks_holdings_read")

        /** What the sign-in asks for so that the owner's shares can be read. */
        const val PORTFOLIO = "portfolio"

        internal val FIELDS = listOf("subindustry", "lastPrice", "mrktCapf", "roe", "5Yroe", "roce", "5YrevChg", "epsGwth", "dbtEqt", "aint", "ttmPe", "pbr", "pePremSi", "promShrPled", "breco", "totalAnalysts", "divDps", "strown")
        private val lenders = setOf("Private Banks", "Public Banks", "Consumer Finance", "Specialized Finance", "Home Financing", "Diversified Financials", "Insurance")

        fun rows(json: String, s: Sector?): List<Row> {
            val a = JSONObject(json).optJSONArray("results") ?: return emptyList()
            return (0 until a.length()).map { a.getJSONObject(it) }.mapNotNull { o ->
                val symbol = o.optString("ticker").ifEmpty { return@mapNotNull null }
                val name = Companies.of(symbol).firstOrNull { it.symbol == symbol }?.name ?: o.optString("name").replace(Regex("\\s+(?:Ltd|Limited)\\.?$"), "").ifEmpty { symbol }
                Row(o.getString("sid"), Company(symbol, name), s, o.optJSONObject("metrics") ?: return@mapNotNull null)
            }
        }

        fun readMine(json: String): List<Owned> {
            val a = JSONObject(json).optJSONArray("securities") ?: return emptyList()
            return (0 until a.length()).map { a.getJSONObject(it) }.mapNotNull { o ->
                val symbol = o.optString("ticker").ifEmpty { return@mapNotNull null }; val shares = o.optDouble("quantity").takeIf { it > 0 } ?: return@mapNotNull null
                val name = Companies.of(symbol).firstOrNull { it.symbol == symbol }?.name ?: o.optString("name").replace(Regex("\\s+(?:Ltd|Limited)\\.?$"), "").ifEmpty { symbol }
                val kinds = listOf(o.optString("sector"), o.optString("subSector")).filter { it.isNotEmpty() }
                Owned(Company(symbol, name, symbol + if (o.optString("exchange") == "BSE") ".BO" else ".NS"), shares, o.optDouble("averagePrice").takeIf { it > 0 }, kinds.joinToString(" / ").ifEmpty { null }, Size.entries.firstOrNull { it.name.equals(o.optString("marketCap").removeSuffix("cap"), true) }, kinds.firstOrNull() == "ETF", o.optString("sid").ifEmpty { null })
            }
        }

        private val months = listOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")
        /** "2026-03-31T…" as "Mar 2026", the way Screener.in writes it. */
        private fun column(json: String?, key: String): Map<String, Double> {
            val a = json?.let { runCatching { JSONArray(it) }.getOrNull() } ?: return emptyMap()
            return (0 until a.length()).map { a.getJSONObject(it) }.mapNotNull { o ->
                val end = Regex("^(\\d{4})-(\\d{2})").find(o.optString("endDate")) ?: return@mapNotNull null
                o.optDouble(key).takeIf { !it.isNaN() }?.let { "${months[end.groupValues[2].toInt() - 1]} ${end.groupValues[1]}" to it }
            }.toMap(LinkedHashMap())
        }
        /** The growth a year over the last [years], in percent. */
        private fun grown(m: Map<String, Double>, years: Int): Double? { val v = m.values.toList(); val to = v.lastOrNull() ?: return null; val from = v.getOrNull(v.size - 1 - years) ?: return null; return if (from <= 0 || to <= 0) null else (Math.pow(to / from, 1.0 / years) - 1) * 100 }

        fun numbers(r: Row, annual: String?, quarters: String?): Fundamentals {
            val sales = column(annual, "incTrev"); val profit = column(annual, "incNinc"); val eps = column(annual, "incEps")
            val ttm = annual?.let { runCatching { JSONArray(it) }.getOrNull() }?.let { a -> (0 until a.length()).map { a.getJSONObject(it) }.firstOrNull { it.optString("displayPeriod") == "TTM" }?.optDouble("incEps")?.takeIf { !it.isNaN() } }
            val lately = column(quarters, "qIncNinc"); val quarter = StockReader.sameQuarter(lately)
            val pledged = r.n("promShrPled")
            return Fundamentals(
                name = r.company.name, price = r.price, change = null, time = null, cap = r.n("mrktCapf"), high = null, low = null, pe = r.n("ttmPe"), book = null, pb = r.n("pbr"), dividend = r.n("divDps"), roce = r.n("roce"), roe = r.n("roe"),
                sales = sales, profit = profit, eps = eps, epsNow = ttm ?: r.n("ttmPe")?.let { pe -> r.price?.let { it / pe } }, sales5 = r.n("5YrevChg"), sales3 = grown(sales, 3), profit5 = grown(profit, 5) ?: r.n("epsGwth"), profit3 = grown(profit, 3),
                roe5 = r.n("5Yroe"), price1 = null, price5 = null, debt = null, debtToEquity = r.n("dbtEqt"), cover = r.n("aint"), owners = emptyMap(), promoterChange = null, pledged = pledged, lender = r.m.optString("subindustry") in lenders, quarter = quarter?.first ?: lately.keys.lastOrNull(), quarterProfit = quarter?.second, quarterSales = StockReader.sameQuarter(column(quarters, "qIncTrev"))?.second, quarterNow = lately.values.lastOrNull(), kind = r.m.optString("subindustry").ifEmpty { null },
            )
        }

        /** The "Red flags" of a scorecard: "High" is a good mark there, and "Low" a warning. */
        fun readWarnings(json: String): List<String> {
            val cards = JSONObject(json).optJSONArray("scorecard") ?: return emptyList()
            return (0 until cards.length()).map { cards.getJSONObject(it) }.filter { it.optString("type") == "redFlag" }.flatMap { c -> c.optJSONArray("elements")?.let { e -> (0 until e.length()).map { e.getJSONObject(it) } }.orEmpty() }
                .filter { it.optString("flag") == "Low" }.map { it.optString("description").ifEmpty { it.optString("title") } }
        }
    }
}
