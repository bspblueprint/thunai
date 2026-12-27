package com.bspblueprint.aihelper

import com.bspblueprint.aihelper.web.Account
import com.bspblueprint.aihelper.web.Cap
import com.bspblueprint.aihelper.web.Company
import com.bspblueprint.aihelper.web.Condition
import com.bspblueprint.aihelper.web.Detail
import com.bspblueprint.aihelper.web.Look
import com.bspblueprint.aihelper.web.Lookup
import com.bspblueprint.aihelper.web.Metric
import com.bspblueprint.aihelper.web.Owned
import com.bspblueprint.aihelper.web.Screen
import com.bspblueprint.aihelper.web.ScreenAnswers
import com.bspblueprint.aihelper.web.ScreenQuestion
import com.bspblueprint.aihelper.web.ScreenRow
import com.bspblueprint.aihelper.web.Source
import com.bspblueprint.aihelper.web.TickertapeQuestion
import com.bspblueprint.aihelper.web.TickertapeReader
import com.bspblueprint.aihelper.web.WebQuestion
import com.bspblueprint.aihelper.web.Yours
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Lists of shares: what is understood, and what is worked out on the phone. All numbers are made up. */
class ScreenTest {
    private fun of(q: String) = ScreenQuestion.of(q) ?: throw AssertionError("not understood: $q")
    private fun sorted(q: String) = of(q).let { it.by to it.up }
    private fun trades(s: Screen) = s.trades.map { it.title }

    @Test fun whatToSortBy() {
        assertEquals(Metric.Roe to false, sorted("top 10 stocks by ROE")); assertEquals(10, of("top 10 stocks by ROE").count)
        assertEquals(Metric.Pe to true, sorted("sort IT stocks by PE")); assertEquals(Metric.Pe to false, sorted("stocks with the highest P/E"))
        assertEquals(Metric.Dividend to false, sorted("IT stocks sorted by dividend yield")); assertEquals(Metric.Dividend to false, sorted("highest dividend paying stocks"))
        assertEquals(Metric.Pe to true, sorted("cheapest pharma stocks")); assertEquals(Metric.Pb to true, sorted("cheapest bank stocks by P/B"))
        assertEquals(Metric.Debt to true, sorted("companies with the lowest debt")); assertEquals(Metric.Return1Y to false, sorted("rank Nifty 50 stocks by 1 year return"))
        assertEquals(Metric.Return1D to false, sorted("which stocks are the top gainers today")); assertEquals(Metric.Return1W to true, sorted("show the stocks that lost most, the biggest losers this week"))
        assertEquals(Metric.Cap to false, sorted("top IT stocks")); assertEquals(Metric.Cap to true, sorted("smallest defence companies"))
        assertEquals(Metric.SalesGrowth to false, sorted("stocks sorted by sales growth")); assertEquals(Metric.Roe5 to false, sorted("stocks by 5 year average ROE"))
        assertEquals(Metric.Fii to false, sorted("stocks with highest FII holding")); assertEquals(Metric.MfChange to false, sorted("stocks that mutual funds are buying, sorted by mutual fund holding change"))
        assertEquals(Metric.Price to true, sorted("sort bank stocks by price low to high"))
    }

    @Test fun whatToFilterBy() {
        assertEquals(listOf(Condition(Metric.Pe, max = 15.0), Condition(Metric.Roe, min = 20.0)), of("stocks with PE below 15 and ROE above 20%").conditions)
        assertEquals(listOf(Condition(Metric.Pe, 10.0, 20.0)), of("stocks with PE between 10 and 20").conditions)
        assertEquals(listOf(Condition(Metric.Price, max = 500.0)), of("show stocks under ₹500").conditions)
        assertEquals(listOf(Condition(Metric.Cap, min = 50_000.0)), of("companies with market cap above 50,000 crore").conditions)
        assertEquals(listOf(Condition(Metric.Roe, min = 15.0)), of("list stocks with above 15% ROE").conditions)
        assertEquals(listOf(Condition(Metric.Debt, max = 0.05), Condition(Metric.Pledge, max = 0.01)), of("debt free stocks with no pledged shares").conditions)
        assertEquals(listOf(Condition(Metric.AboveLow, max = 10.0)), of("stocks near their 52 week low").conditions)
        of("large cap private banks with dividend above 1").let { assertEquals(Cap.Large, it.cap); assertEquals(listOf("private banks"), trades(it)); assertEquals(listOf(Condition(Metric.Dividend, min = 1.0)), it.conditions) }
        assertEquals("NIFTY 50", of("Nifty 50 stocks by dividend").universe); assertEquals("", of("all stocks with PE under 5").universe)
        assertEquals(listOf("IT", "pharma"), trades(of("show IT and pharma stocks")).sortedBy { it.lowercase() })
        assertEquals("P/E under 15", of("stocks with PE below 15").said().single())
    }

    @Test fun theOwnersShares() {
        assertEquals(Source.Mine, of("sort my stocks by PE").source); assertEquals(Metric.Gain to false, sorted("sort my holdings by profit")); assertEquals(Metric.Value to false, sorted("show my stocks by value"))
        assertEquals(listOf(Condition(Metric.Gain, max = 0.0)), of("which of my stocks are in loss").conditions); assertEquals(listOf(Condition(Metric.Roe, max = 10.0)), of("my stocks with ROE below 10").conditions)
        assertEquals(Source.Watchlist, of("show my watchlist").source); assertEquals(Source.Saved, of("run my value screen").source); assertEquals("value", of("run my value screen").saved)
        // a review stays a review
        for (q in listOf("Review my portfolio", "Which of my stocks should I check?", "How are my stocks doing?", "Is my portfolio diversified?")) assertNull(q, ScreenQuestion.of(q))
    }

    @Test fun otherThingsStayWhereTheyWere() {
        for (q in listOf("I want to invest 25,000 today", "Which stocks should I buy?", "suggest some IT stocks", "What is ITC share price?", "P/E ratio of Infosys", "what is the PE ratio of a stock", "add TCS to my watchlist", "latest news on bank stocks", "best mutual funds by return", "lock my screen", "1 gram of gold", "is milk in stock", "remind me to check my stocks by PE tomorrow", "open the Tickertape screener")) assertNull(q, ScreenQuestion.of(q))
    }

    @Test fun whatIsAskedAfterAList() {
        fun after(vararg before: String, q: String) = WebQuestion.of(q, before.toList())
        val first = "IT stocks with PE below 25"
        (after(first, q = "sort by dividend") as Screen).let { assertEquals(Metric.Dividend, it.sort); assertEquals(listOf(Condition(Metric.Pe, max = 25.0)), it.conditions); assertEquals(listOf("IT"), trades(it)) }
        assertEquals(1, (after(first, q = "show more") as Screen).page); assertEquals(2, (after(first, "show more", q = "next") as Screen).page)
        assertEquals(listOf("pharma"), trades(after(first, q = "what about pharma") as Screen)); assertEquals(listOf("IT"), trades(after("bank stocks by PE", q = "only IT") as Screen))
        assertEquals(Cap.Mid, (after(first, q = "only mid caps") as Screen).cap); assertEquals(20, (after(first, q = "show top 20") as Screen).count)
        assertEquals(listOf(Condition(Metric.Pe, max = 25.0), Condition(Metric.Roe, min = 20.0)), (after(first, q = "with ROE above 20") as Screen).conditions)
        assertEquals(false, (after(first, q = "highest first") as Screen).up)
        for (q in listOf("Thank you", "What is the weather in Chennai?", "set a timer for 10 minutes", "Why is that?")) assertTrue(q, after(first, q = q) !is Screen)
        // a plan in between ends the list: "only IT" is about the plan then
        assertTrue(after(first, "I want to invest 25k", q = "only IT stocks") is Lookup.Plan)
    }

    @Test fun whatOnlyTickertapeAnswers() {
        assertEquals(Look("ITC", "ITC", Detail.Overview), TickertapeQuestion.of("scorecard of ITC")); assertEquals(Detail.Peers, (TickertapeQuestion.of("peers of Infosys") as Look).detail)
        assertEquals(Detail.Dividends, (TickertapeQuestion.of("ITC dividend history") as Look).detail); assertEquals(Yours(Account.Flags), TickertapeQuestion.of("any red flags in my stocks?"))
        assertEquals(Yours(Account.Screens), TickertapeQuestion.of("show my saved screens")); assertEquals(Yours(Account.Sectors), TickertapeQuestion.of("sector wise split of my portfolio"))
        for (q in listOf("What is ITC's dividend yield?", "Who owns Infosys?", "connect Tickertape", "red flags in a marriage", "remind me to see Infosys dividend history", "open Tickertape")) assertNull(q, TickertapeQuestion.of(q))
    }

    private fun row(s: String, pe: Double?, price: Double, trade: String = "Private Banks") = ScreenRow(s, "$s Ltd", s, listOfNotNull(pe?.let { Metric.Pe to it }, Metric.Price to price, Metric.Cap to price * 1000).toMap(), trade)

    @Test fun sortsAndAddsUpOnThePhone() {
        val rows = listOf(row("A", 30.0, 100.0), row("B", -5.0, 200.0), row("C", 10.0, 50.0, "Pharmaceuticals"), row("D", null, 400.0))
        assertEquals("a loss has no P/E", listOf("C", "A"), ScreenAnswers.pick(Screen(Source.Mine, sort = Metric.Pe, ascending = true), rows).map { it.symbol })
        assertEquals(listOf("A"), ScreenAnswers.pick(of("sort my bank stocks by PE"), rows).map { it.symbol })
        val mine = listOf(Owned(Company("A", "A"), 10.0, 80.0), Owned(Company("C", "C"), 100.0, 100.0))
        val own = ScreenAnswers.own(rows.filter { it.symbol == "A" || it.symbol == "C" }, mine)
        assertEquals(25.0, own[0].values[Metric.Gain]!!, 0.001); assertEquals(-50.0, own[1].values[Metric.Gain]!!, 0.001); assertEquals(1000.0, own[0].values[Metric.Value]!!, 0.0); assertEquals(100.0 / 6, own[0].values[Metric.Weight]!!, 0.001)
    }

    @Test fun theWordsOfAList() {
        val s = of("IT stocks with PE below 25")
        val (text, says) = ScreenAnswers.say(s, listOf(row("A", 20.0, 100.0), row("B", 12.5, 1500.0)), 12)
        assertTrue(text, text.startsWith("IT, P/E under 25, by P/E, lowest first (2 of 12 in the Nifty 500):\n1. A Ltd (A): P/E 20.0, price ₹100.00\n2. B Ltd (B): P/E 12.5, price ₹1,500.00\n"))
        assertTrue(says, says.startsWith("IT, P/E under 25, by P/E, lowest first. A Ltd: P/E 20.0, price ₹100.00."))
        assertEquals(Look("B", "B Ltd"), ScreenAnswers.pointedAt("explain the second one", text)); assertEquals(Look("A", "A Ltd"), ScreenAnswers.pointedAt("tell me about number 1", text))
        assertNull(ScreenAnswers.pointedAt("explain the first one", "1. Open the settings")); assertNull(ScreenAnswers.pointedAt("explain the ninth one", text))
        assertTrue(ScreenAnswers.say(s, emptyList(), 0).first.contains("nothing in the Nifty 500 passes"))
    }

    @Test fun savedScreensByName() {
        val all = TickertapeReader.saved("""[{"title":"Tech bargains","query":{"match":{}}},{"title":"Steady growth picks","query":{"match":{},"sortBy":"mrktCapf","sortOrder":-1}}]""")
        assertEquals("Steady growth picks", TickertapeReader.named(all, "growth")?.title); assertNull(TickertapeReader.named(all, "")); assertNull(TickertapeReader.named(all, "banks"))
    }
}
