package com.bspblueprint.aihelper.web

import android.util.Log
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.asExecutor
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withTimeoutOrNull
import java.net.HttpURLConnection
import java.net.URL
import java.util.TimeZone

/**
 * Small lookups for questions a small model can't know. Only the words in [Lookup.words] are sent: no chat, notes, name, place or
 * identifier of the phone. As with any website, the service sees the phone's internet address.
 */
object Web {
    /** Null when nothing was found in time. [brief] gives the model less to read, for a live chat. */
    suspend fun find(l: Lookup, brief: Boolean = false, zone: TimeZone = TimeZone.getDefault(), clock24: Boolean = false): Found? = withTimeoutOrNull(when (l) { is Lookup.Plan -> 75_000; is Lookup.Mine -> 120_000; is Lookup.Share -> 12_000; else -> 9000 }) {
        try { look(l, if (brief) 450 else 700, zone, clock24) } catch (e: CancellationException) { throw e } catch (e: Exception) { Log.w("AiHelper", "web lookup", e); null }
    }

    private suspend fun look(l: Lookup, max: Int, zone: TimeZone, clock24: Boolean): Found? = when (l) {
        is Lookup.Weather -> WebAnswers.readPlace(get(WebAnswers.place(l.place)))?.let { p ->
            val t = WebAnswers.readWeather(get(WebAnswers.weather(p.lat, p.lon)), p.name)
            Found(t, listOf("Open-Meteo"), l.place, direct = t)
        }
        is Lookup.Money -> WebAnswers.readRate(get(WebAnswers.rate(l.from, l.to)), l).let { Found(it, listOf("Frankfurter"), l.words, direct = it) }
        is Lookup.News -> news(l.words, 4)
        is Lookup.Fact -> coroutineScope {
            val words = WebAnswers.forWikipedia(l.words)
            val wiki = async { runCatching { WebAnswers.readWikipedia(get(WebAnswers.wikipedia(words)), max, l.words).take(if (l.recent) 1 else 2) }.getOrDefault(emptyList()) }
            val headlines = if (l.recent) runCatching { news(l.words, 3) }.getOrNull() else null
            var room = max * 3 / 2
            val pages = wiki.await().filter { (_, t) -> (room >= t.length || room == max * 3 / 2).also { room -= t.length } }
            if (pages.isEmpty()) headlines
            else Found(
                (pages.map { (title, t) -> "Wikipedia, $title: $t" } + listOfNotNull(headlines?.text)).joinToString("\n"),
                pages.map { "Wikipedia (${it.first})" } + (headlines?.from ?: emptyList()), if (headlines == null) words else l.words,
            )
        }
        is Lookup.Prices -> coroutineScope {
            val (metals, others) = l.of.partition { it == Instrument.Gold || it == Instrument.Silver }
            val quotes = others.take(4).map { i -> i to async { price(i.symbol) } }
            val inShops = if (metals.isEmpty()) null else async { metals(l.copy(of = metals), zone, clock24) }
            val said = quotes.map { (i, q) -> if (i == Instrument.Nifty || i == Instrument.BankNifty || i == Instrument.Sensex) MarketAnswers.index(i, q.await(), zone, clock24) else MarketAnswers.plain(i, q.await(), zone, clock24) }
            val gold = inShops?.await()
            val text = (said + listOfNotNull(gold?.text)).joinToString("\n")
            Found(text, (gold?.from ?: emptyList()) + if (quotes.isEmpty()) emptyList() else listOf("Yahoo Finance"), l.words, direct = text)
        }
        is Lookup.Share -> shares(l, zone, clock24)
        is Lookup.Fund -> fund(l)
        is Lookup.MoneyNews -> WebAnswers.readNews(get(WebAnswers.news(l.words)), 4).takeIf { it.isNotEmpty() }?.let { h ->
            val t = "I have no source that gives ${l.about} as a number, so I won't guess. The newest headlines:\n" + h.joinToString("\n") { "- $it" }
            Found(t, listOf("Google News"), l.words, direct = t)
        }
        is Lookup.Plan -> plan(l, max < 700, zone, clock24)
        is Lookup.Mine -> review(l, max < 700, zone, clock24)
        is Lookup.NoSource, Lookup.WhichPlace -> null
    }

    // ---------------- a plan for an investment ----------------

    /** The owner's Tickertape account, if one is connected. */
    var tickertape: Tickertape? = null
    /** Tells how far the search for companies is. */
    var planStep: (String) -> Unit = {}

    /** [all] at the same time, but only [most] at once: these are other people's servers. */
    private suspend fun <A, B> each(all: List<A>, most: Int, what: suspend (A) -> B): List<B> = coroutineScope { val room = Semaphore(most); all.map { a -> async { room.withPermit { what(a) } } }.awaitAll() }
    private suspend fun <T> blocking(what: () -> T): T = suspendCancellableCoroutine { w -> Dispatchers.IO.asExecutor().execute { w.resumeWith(runCatching(what)) } }

    // ---------------- what is owned already ----------------

    /** The list of shares that the owner typed and that is kept on the phone, or nothing. */
    var typedShares: () -> String = { "" }
    /** Whether there is anything to go through. */
    val knowsShares get() = tickertape?.seesMine == true || typedShares().isNotBlank()
    private const val MOST_HELD = 60

    /** Day and week prices of [c], each null when it can't be read. A price that is far from [known] belongs to something else, as after a split. */
    private suspend fun prices(c: Company, known: Double?): Pair<StockReader.History?, Prices> = coroutineScope {
        val day = async { soon(6000) { StockReader.readHistory(get(StockReader.history(c.yahoo, false))) } }; val week = async { soon(6000) { StockReader.readHistory(get(StockReader.history(c.yahoo, true))).prices } }
        val h = day.await()?.takeIf { h -> known == null || kotlin.math.abs(h.quote.price / known - 1) < 0.1 }
        h to if (h == null) Prices.NONE else week.await() ?: Prices.NONE
    }

    private suspend fun review(l: Lookup.Mine, brief: Boolean, zone: TimeZone, clock24: Boolean): Found? {
        val t = tickertape?.takeIf { it.seesMine && l.typed == null }
        planStep("Reading what you own…")
        val mine = if (t == null) null else soon(20_000) { blocking { t.mine() } }?.takeIf { it.isNotEmpty() }
        val typed = if (mine != null) null else TypedShares.read(l.typed ?: typedShares())
        val all = (mine ?: typed!!.all).take(MOST_HELD); if (all.isEmpty()) return null
        val rows = if (mine == null) emptyMap() else soon(30_000) { blocking { t!!.numbers(all) } }.orEmpty()
        var done = 0; planStep("Looking at your ${all.size} holdings…")
        val held = each(all, 5) { o ->
            val c = o.company; val r = o.id?.let(rows::get)
            coroutineScope {
                val f = async { if (o.fund) null else if (r != null) soon(15_000) { blocking { t!!.years(r) } } ?: r.numbers else fundamentals(c, 6 * 3600_000L) }
                val warned = async { if (r == null || o.fund) null else soon(15_000) { blocking { t!!.warnings(r) } } }
                val news = async { if (o.fund) null else headlines(c) }
                val numbers = f.await(); val (day, week) = prices(c, r?.price ?: numbers?.price)
                // a fund has no numbers, but Tickertape knows its price
                val s = StockAnswers.Stock(c, day, week, numbers ?: r?.numbers.takeIf { day == null })
                val n = news.await(); val w = warned.await()
                Held(o, Candidate(s, null, r?.overTrade, r?.brokers, w.orEmpty(), n?.first, n?.second), newsRead = n != null, listsRead = w != null)
            }.also { synchronized(this) { done++ }; planStep("Looked at $done of your ${all.size} holdings…") }
        }
        if (held.none { it.price != null }) return null
        val r = Review.of(held, mine != null, typed?.unread.orEmpty(), if (t != null && mine == null) "Tickertape didn't tell what you own just now, so this is the list that you typed." else if ((mine ?: typed!!.all).size > MOST_HELD) "Only the first $MOST_HELD holdings were looked at." else if (l.typed != null && tickertape?.seesMine != true) "This list is kept on this phone, for the next review and for plans. You can change or delete it in Settings, under Shares." else null)
        val from = listOfNotNull(if (mine != null) "Tickertape" else "Screener.in".takeIf { held.any { it.what.stock.numbers != null } }, "Yahoo Finance".takeIf { held.any { it.what.stock.quote != null } }, "Google News".takeIf { held.any { it.newsRead } })
        val text = ReviewAnswers.say(r, zone, clock24, brief)
        return Found(text, from, l.words, direct = text, review = ReviewAnswers.card(r, zone, clock24, "From " + from.joinToString(", ")), tamil = ReviewAnswers.sayTamil(r, zone, clock24))
    }

    /** What is owned, with only what a plan has to know: the price and the trade. Null when nothing is known, or when it couldn't be read. */
    private suspend fun shares(): Shares? {
        val t = tickertape?.takeIf { it.seesMine }
        val held = if (t != null) soon(20_000) { blocking { val all = t.mine(); val rows = t.numbers(all); all.map { o -> Held(o, Candidate(StockAnswers.Stock(o.company, null, Prices.NONE, o.id?.let(rows::get)?.numbers), null)) } } }
            else each(TypedShares.read(typedShares()).all.take(MOST_HELD), 4) { o -> Held(o, Candidate(StockAnswers.Stock(o.company, if (o.fund) soon(5000) { StockReader.readHistory(get(StockReader.history(o.company.yahoo, false))) } else null, Prices.NONE, if (o.fund) null else fundamentals(o.company, 6 * 3600_000L)), null)) }
        return held?.takeIf { l -> l.count { it.value != null } * 2 > l.size }?.let(::Shares)
    }

    private suspend fun plan(l: Lookup.Plan, brief: Boolean, zone: TimeZone, clock24: Boolean): Found? = coroutineScope { plan(l, brief, zone, clock24, if (knowsShares) async { shares() } else null) }

    private suspend fun plan(l: Lookup.Plan, brief: Boolean, zone: TimeZone, clock24: Boolean, mine: Deferred<Shares?>?): Found? {
        val t = tickertape?.takeIf { it.connected }
        val sectors = Sector.entries.filter { l.sectors.isEmpty() || it in l.sectors }
        val gone = l.without + l.left; val began = System.currentTimeMillis()
        // the business first: a company that fails there needs no price
        planStep("Reading companies' numbers…")
        val found = if (t == null) null else each(sectors.flatMap { s -> (0..l.deep.coerceAtMost(2)).map { s to it } }, 3) { (s, page) -> soon(15_000) { blocking { t.search(s, l.amount, page) } }.orEmpty() }.flatten().distinctBy { it.company.symbol }.takeIf { it.isNotEmpty() }
        val rows = found.orEmpty().associateBy { it.company.symbol }
        val first = if (found != null) found.map { Candidate(StockAnswers.Stock(it.company, null, Prices.NONE, it.numbers), it.sector, it.overTrade, it.brokers) }
            // the biggest of every trade first, so that a slow answer leaves out the smaller ones
            else sectors.map { s -> s.look(l.deep, only = l.sectors.isNotEmpty()).filter { it !in gone }.mapNotNull { x -> Companies.of(x).firstOrNull { it.symbol == x } }.map { s to it } }.let { all -> (0 until (all.maxOfOrNull { it.size } ?: 0)).flatMap { i -> all.mapNotNull { it.getOrNull(i) } } }.let { numbers(it, began + 40_000) }
        if (first.count { it.stock.numbers != null } < (if (l.sectors.isEmpty()) 6 else 2)) return null
        var all = first.filter { it.stock.company.symbol !in gone }.map(Planner::judge)
        // what is left of each trade, best first: with Tickertape there are many
        fun open(n: Int) = all.filter { it.out == null }.groupBy { it.it.sector }.values.flatMap { g -> g.sortedByDescending { it.score }.take(n) }
        fun put(new: List<Candidate>) { val by = new.associateBy { it.stock.company.symbol }; all = all.map { j -> by[j.it.stock.company.symbol]?.let(Planner::judge) ?: j } }
        val few = if (l.sectors.size in 1..2) 6 else if (found != null) 2 else 3
        // in a list of many, the ones that nobody looked at closer aren't told about
        if (found != null) { val keep = open(few); all = all.filter { it.out != null || it in keep } }
        if (found != null) {
            planStep("Looking closer at the best ones…")
            put(each(open(few), 4) { j ->
                val r = rows.getValue(j.it.stock.company.symbol)
                val f = soon(15_000) { blocking { t!!.years(r) } }; val w = soon(15_000) { blocking { t!!.warnings(r) } }
                j.it.with(stock = StockAnswers.Stock(j.it.stock.company, null, Prices.NONE, f ?: r.numbers), warnings = w.orEmpty())
            })
        }
        planStep("Looking at today's prices…")
        put(each(open(few), 6) { j ->
            val c = j.it.stock.company; val f = j.it.stock.numbers; val (day, week) = prices(c, f?.price)
            j.it.with(stock = StockAnswers.Stock(c, day, week, f))
        })
        planStep("Reading the news about them…")
        val unread = java.util.Collections.synchronizedSet(mutableSetOf<String>())
        put(each(open(few).filter { it.call != Call.Wait }, 4) { j -> headlines(j.it.stock.company).let { n -> if (n == null) unread += j.name; j.it.with(trouble = n?.first, note = n?.second) } })
        val own = mine?.await()
        val p = Planner.plan(l, all, found != null, listOfNotNull(if (t != null && found == null) "Tickertape didn't answer, so these numbers are from Screener.in. If that happens again, connect it once more in Settings, under Shares." else if (t == null) "With your Tickertape account connected (Settings, under Shares), Thunai searches among 500 companies." else null, if (mine != null && own == null) "I couldn't read what you own just now, so this plan doesn't take it into account." else null).joinToString(" ").ifEmpty { null }, first.count { it.stock.company.symbol !in gone }, unread, own)
        val from = listOfNotNull(if (found != null) "Tickertape" else "Screener.in", "Yahoo Finance".takeIf { all.any { it.it.stock.quote != null } }, "Google News")
        // nothing else in the first ones: then all the others are looked at too, before "nothing" is said
        if (l.other && found == null && p.picks.isEmpty() && sectors.any { it.look(l.deep, l.sectors.isNotEmpty()).size < it.known.size } && System.currentTimeMillis() - began < 25_000) return plan(l.copy(deep = l.deep + 1), brief, zone, clock24, mine)
        val card = PlanAnswers.card(p, zone, clock24, "Numbers: ${from[0]}. " + (if (from.size > 2) "Prices: Yahoo Finance. " else "") + "News: Google News")
        val text = PlanAnswers.say(p, zone, clock24, brief)
        return Found(text, from, l.words, direct = text, plan = card, tamil = PlanAnswers.sayTamil(p, zone, clock24))
    }

    private suspend fun price(symbol: String) = MarketAnswers.readQuote(get(MarketAnswers.quote(symbol)))

    /** Null when [what] fails or takes too long, so that the rest of an answer can still be given. */
    private suspend fun <T> soon(ms: Long, what: suspend () -> T?): T? = withTimeoutOrNull(ms) { try { what() } catch (e: CancellationException) { throw e } catch (e: Exception) { Log.w("AiHelper", "web lookup", e); null } }

    /** Gold and silver: the city's jewellers first, then the rate for all of India, and the world price only when neither answers. */
    private suspend fun metals(l: Lookup.Prices, zone: TimeZone, clock24: Boolean): Found {
        val city = l.city ?: GoldRate.HOME
        val rate = soon(3500) { GoldRate.page(city)?.let { GoldRate.readCity(get(it), city) } } ?: soon(2500) { GoldRate.readIndia(get(GoldRate.ALL_INDIA)) }
        rate?.let { r -> GoldRate.say(r, l, l.city).takeIf { it.isNotEmpty() }?.let { return Found(it, listOf(if (r.board) "the jewellers' association of ${r.place}, by Bhavflow (bhavflow.com)" else "Bhavflow (bhavflow.com), CC BY 4.0"), l.words) } }
        return coroutineScope {
            val rupees = async { price("INR=X") }
            val said = l.of.map { i -> i to async { price(i.symbol) } }.map { (i, q) -> MarketAnswers.metal(i, q.await(), rupees.await(), zone, clock24, l.grams, l.carat) }
            Found(said.joinToString("\n"), listOf("Yahoo Finance"), l.words)
        }
    }

    /** The news of the last hours about companies, so that the same question gets the same answer when the news service is busy. Gone when the app closes. */
    private val newsLately = object : LinkedHashMap<String, Pair<Long, Pair<News.Item?, News.Item?>>>() { override fun removeEldestEntry(e: Map.Entry<String, Pair<Long, Pair<News.Item?, News.Item?>>>) = size > 100 }

    /** What the headlines say about [c], see [News.read]. Null when they can't be read, also not at the second try. */
    private suspend fun headlines(c: Company): Pair<News.Item?, News.Item?>? {
        synchronized(newsLately) { newsLately[c.symbol] }?.let { (at, n) -> if (System.currentTimeMillis() - at < 3 * 3600_000L) return n }
        suspend fun ask() = soon(5000) { News.read(get(News.search(c.name)), c) }
        return (ask() ?: run { delay(1500); ask() })?.also { n -> synchronized(newsLately) { newsLately[c.symbol] = System.currentTimeMillis() to n } }
    }

    /** The numbers of the companies that were asked about last. They change once a day, and "and its P/E ratio?" shouldn't fetch the page again. Gone when the app closes. */
    private val lately = object : LinkedHashMap<String, Pair<Long, Fundamentals>>() { override fun removeEldestEntry(e: Map.Entry<String, Pair<Long, Fundamentals>>) = size > 150 }

    /** Screener.in gives a visitor only some pages a minute, and then says "too many". */
    private class TooMany : java.io.IOException("too many requests")
    @Volatile private var turnedAway = 0L

    /** The numbers of [all] with their trades, in this order. When Screener.in wants it slower, it gets time until [until]; who isn't read by then isn't in it. */
    private suspend fun numbers(all: List<Pair<Sector, Company>>, until: Long): List<Candidate> = each(all, 4) { (s, c) ->
        var f = fundamentals(c, 6 * 3600_000L)
        while (f == null && System.currentTimeMillis() - turnedAway < 5000 && System.currentTimeMillis() + 4500 < until) { delay(3500L + (0..1000).random()); f = fundamentals(c, 6 * 3600_000L) }
        f?.let { Candidate(StockAnswers.Stock(c, null, Prices.NONE, it), s) }
    }.filterNotNull()

    private suspend fun fundamentals(c: Company, age: Long = 10 * 60_000L): Fundamentals? {
        synchronized(lately) { lately[c.symbol] }?.let { (at, f) -> if (System.currentTimeMillis() - at < age) return f }
        val today = Math.floorDiv(System.currentTimeMillis(), 86_400_000L).toInt()
        // the figures of the whole group; a company without one has only its own, and one that had a group once has only old ones there
        val before = turnedAway
        val group = if (c.index) null else soon(4500) { StockReader.fundamentals(get(StockReader.screener(c.symbol, true), 2_000_000)) }
        if (group == null && turnedAway != before) return null
        val alone = if (group == null || group.old(today) || group.pe == null && group.sales.isEmpty()) soon(3000) { StockReader.fundamentals(get(StockReader.screener(c.symbol, false), 2_000_000)) } else null
        // numbers of years ago are none: better to say that there are none
        val f = (alone ?: group)?.takeIf { !it.old(today) }
        if (f != null) synchronized(lately) { lately[c.symbol] = System.currentTimeMillis() to f }
        return f
    }

    private suspend fun stock(c: Company): StockAnswers.Stock = coroutineScope {
        val day = async { soon(6000) { StockReader.readHistory(get(StockReader.history(c.yahoo, false))) } }
        val week = async { soon(6000) { StockReader.readHistory(get(StockReader.history(c.yahoo, true))).prices } }
        val numbers = async { if (c.index || c.yahoo.endsWith(".NS") || c.yahoo.endsWith(".BO")) fundamentals(c) else null }
        StockAnswers.Stock(c, day.await(), week.await() ?: Prices.NONE, numbers.await())
    }

    /** The company called [name] on a stock exchange, Indian ones first. */
    private suspend fun company(name: String): Company? = soon(3000) { MarketAnswers.readSearch(get(MarketAnswers.search(name))) }?.let { (symbol, title) -> Company(symbol.removeSuffix(".NS").removeSuffix(".BO"), title, symbol) }

    private suspend fun shares(l: Lookup.Share, zone: TimeZone, clock24: Boolean): Found? = coroutineScope {
        val companies = (listOf(l.name) + l.others).flatMap { n -> Companies.of(n).ifEmpty { listOfNotNull(company(n)) } }.distinct().take(3)
        val stocks = companies.map { async { stock(it) } }.map { it.await() }.filter { it.price != null }
        if (stocks.isEmpty()) return@coroutineScope null
        val two = if (l.others.isEmpty() && stocks.size == 2) "${l.name.replaceFirstChar { it.uppercase() }} is now two companies on the stock exchange. " else ""
        val text = two + stocks.joinToString("\n") { StockAnswers.say(it, l.facts, zone, clock24) }
        Found(text, listOfNotNull("Yahoo Finance".takeIf { stocks.any { it.quote != null } }, "Screener.in".takeIf { stocks.any { it.numbers != null } }), l.words, direct = text, cards = stocks.mapNotNull { StockAnswers.card(it, zone, clock24) })
    }

    private suspend fun fund(l: Lookup.Fund): Found? = coroutineScope {
        val codes = StockAnswers.readFunds(get(StockAnswers.fundSearch(l.name)), l.name).take(3)
        // a scheme that was closed keeps its last value; the newest one is of a scheme that still runs
        val best = codes.map { c -> async { soon(3000) { StockAnswers.readFund(get(StockAnswers.fundLatest(c))) } } }.mapNotNull { it.await() }.let { all -> val newest = all.maxOfOrNull { it.second }; all.firstOrNull { it.second.take(7) == newest?.take(7) } }
        best?.let { (t, _) -> Found(t, listOf("MFapi.in, from AMFI's data"), l.name, direct = t) }
    }

    private suspend fun news(words: String, count: Int): Found? =
        WebAnswers.readNews(get(WebAnswers.news(words)), count).takeIf { it.isNotEmpty() }?.let { h -> Found("News headlines:\n" + h.joinToString("\n") { "- $it" }, listOf("Google News"), words) }

    /** A site that hangs keeps its own thread waiting, and not the answer. */
    private suspend fun get(url: String, most: Int = 400_000): String = suspendCancellableCoroutine { waiting -> Dispatchers.IO.asExecutor().execute { waiting.resumeWith(runCatching { read(url, most) }) } }

    private fun read(url: String, most: Int): String {
        val c = URL(url).openConnection() as HttpURLConnection
        try {
            c.connectTimeout = 4000; c.readTimeout = 5000; c.useCaches = false
            c.setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android) Thunai/1.0 (+https://github.com/bspblueprint/thunai)")
            if (c.responseCode == 429) { if ("screener" in url) turnedAway = System.currentTimeMillis(); throw TooMany() }
            if (c.responseCode != 200) throw java.io.IOException("${URL(url).host} answered ${c.responseCode}")
            return c.inputStream.use { s -> val b = ByteArray(most); var n = 0; while (n < b.size) { val r = s.read(b, n, b.size - n); if (r < 0) break; n += r }; String(b, 0, n, Charsets.UTF_8) }
        } finally { c.disconnect() }
    }
}
