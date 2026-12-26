package com.bspblueprint.aihelper

import com.bspblueprint.aihelper.web.Candidate
import com.bspblueprint.aihelper.web.Companies
import com.bspblueprint.aihelper.web.Company
import com.bspblueprint.aihelper.web.Fundamentals
import com.bspblueprint.aihelper.web.Held
import com.bspblueprint.aihelper.web.Lookup
import com.bspblueprint.aihelper.web.MarketAnswers
import com.bspblueprint.aihelper.web.MineQuestion
import com.bspblueprint.aihelper.web.News
import com.bspblueprint.aihelper.web.Owned
import com.bspblueprint.aihelper.web.Planner
import com.bspblueprint.aihelper.web.PlanAnswers
import com.bspblueprint.aihelper.web.Prices
import com.bspblueprint.aihelper.web.Review
import com.bspblueprint.aihelper.web.ReviewAnswers
import com.bspblueprint.aihelper.web.ReviewCard
import com.bspblueprint.aihelper.web.Sector
import com.bspblueprint.aihelper.web.Shares
import com.bspblueprint.aihelper.web.Size
import com.bspblueprint.aihelper.web.StockAnswers
import com.bspblueprint.aihelper.web.StockFact
import com.bspblueprint.aihelper.web.StockReader
import com.bspblueprint.aihelper.web.Tickertape
import com.bspblueprint.aihelper.web.TypedShares
import com.bspblueprint.aihelper.web.Verdict
import com.bspblueprint.aihelper.web.WebQuestion
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.TimeZone

/** Goes through holdings that nobody has: how many there are, their prices and all numbers are made up. */
class ReviewTest {
    private val india = TimeZone.getTimeZone("Asia/Kolkata")
    private val taken = 1798106400000L // 24 December 2026, 3:30 PM

    private fun held(name: String, shares: Double, paid: Double?, price: Double?, kind: String, pe: Double? = 20.0, usual: Double? = 24.0, roe: Double = 22.0, debt: Double = 0.1, grew: Double = 15.0, quarter: Double? = 8.0, now: Double? = 100.0, lender: Boolean = false, pledged: Double? = null, warnings: List<String> = emptyList(), trouble: News.Item? = null, note: News.Item? = null, size: Size = Size.Large, numbers: Boolean = true, newsRead: Boolean = true): Held {
        val e = if (price == null) 1.0 else price / (pe ?: 20.0); val years = (2021..2026).associate { "Mar $it" to e }
        val f = if (!numbers) null else Fundamentals(name, price, null, null, 100_000.0, null, null, pe, null, 3.0, 1.0, if (lender) 6.0 else roe + 5, roe, years.mapValues { 1000.0 }, years.mapValues { 100.0 }, years, e, grew, grew, grew, grew, roe, null, null, null, debt, 40.0, emptyMap(), null, pledged, lender, "Sep 2026", quarter, 6.0, now)
        val history = price?.let { StockReader.History(MarketAnswers.Quote(name, it, it, "INR", taken), Prices.NONE) }
        val weekly = usual?.let { u -> Prices(IntArray(260) { 20811 - (259 - it) * 7 }, DoubleArray(260) { u * e }) } ?: Prices.NONE
        val c = Companies.of(name).firstOrNull() ?: Company(name.uppercase(), name)
        return Held(Owned(c, shares, paid, kind, size, kind.startsWith("ETF")), Candidate(StockAnswers.Stock(c, history, weekly, f), null, null, null, warnings, trouble, note), newsRead, listsRead = true)
    }

    private val infosys = held("Infosys", 10.0, 1000.0, 1100.0, "Information Technology / IT Services & Consulting")
    private val bank = held("Kotak Mahindra Bank", 5.0, 2000.0, 1900.0, "Financials / Private Banks", lender = true, roe = 14.0)
    private val lossy = held("Ola Electric", 100.0, 90.0, 45.0, "Consumer Discretionary / Two Wheelers", pe = -12.0, size = Size.Small)
    private val debts = held("Vedanta", 10.0, 400.0, 450.0, "Materials / Metals - Diversified", debt = 2.4, note = News.Item("Vedanta CEO resigns", "17 Dec"), size = Size.Mid)
    private val weaker = held("Dabur", 20.0, 500.0, 480.0, "Consumer Staples / FMCG - Personal Products", quarter = -14.0)
    private val gold = held("Goldbees", 100.0, 60.0, 80.0, "ETF / Gold", numbers = false)
    private val all = listOf(infosys, bank, lossy, debts, weaker, gold)
    private fun report(l: List<Held> = all, unread: List<String> = emptyList()) = Review.of(l, true, unread)

    @Test fun addsUpWhatIsThere() {
        val r = report(); assertEquals(11000.0 + 9500 + 4500 + 4500 + 9600 + 8000, r.shares.value, 0.01); assertEquals(10000.0 + 10000 + 9000 + 4000 + 10000 + 6000, r.paid, 0.01); assertEquals(-1900.0, r.gain, 0.01)
        assertEquals(100.0, r.lines.sumOf { it.weight }, 0.001); assertEquals(100.0, r.shares.trades.sumOf { it.second }, 0.001); assertEquals(listOf("IT", "everyday goods", "finance", "gold", "vehicles", "metals and mining").toSet(), r.shares.trades.map { it.first }.toSet())
        assertEquals("large companies", r.shares.sizes.first().first)
        // without a price or without what was paid, a sum would be wrong
        val x = report(listOf(infosys, held("TCS", 2.0, null, 3000.0, "Information Technology"), held("Wipro", 7.0, 200.0, null, "Information Technology")))
        assertEquals(17000.0, x.shares.value, 0.01); assertEquals(1000.0, x.gain, 0.01); ReviewAnswers.card(x, india, false, "").notes.let { n -> assertTrue("$n", n.any { "No price for Wipro" in it } && n.any { "what you paid for TCS" in it }) }
    }

    @Test fun judgesEachHolding() {
        fun of(h: Held, weight: Double = 5.0) = Review.judge(h, weight).let { it.verdict to it.why.first() }
        assertEquals(Verdict.Fine to "8 of its 8 checks look good, and profit rose 8% in the last quarter", of(infosys)); assertEquals(Verdict.First to "it makes a loss", of(lossy)); assertEquals(Verdict.First to "its debt is 2.40 times the owners' money", of(debts))
        assertTrue(Review.judge(debts, 5.0).why.last(), "Vedanta CEO resigns" in Review.judge(debts, 5.0).why.last())
        assertEquals("a lender's debts are its business", Verdict.Fine, of(held("Kotak Mahindra Bank", 1.0, 1.0, 1900.0, "Financials", lender = true, roe = 14.0, debt = 6.0)).first)
        assertEquals(Verdict.Watch to "its profit in the last quarter was 14% lower than a year before", of(weaker)); assertEquals(Verdict.First to "its profit in the last quarter was 40% lower than a year before", of(held("Dabur", 1.0, 1.0, 480.0, "FMCG", quarter = -40.0)))
        assertEquals("after a year with a loss there is no growth to tell", Verdict.First to "it made a loss in the last quarter", of(held("Dabur", 1.0, 1.0, 480.0, "FMCG", quarter = null, now = -20.0)))
        assertEquals(Verdict.First to "stock is in the ASM list", of(held("Infosys", 1.0, 1.0, 1100.0, "IT", warnings = listOf("Stock is in the ASM list")))); assertEquals(Verdict.First to "news of 20 Dec: \u201cSEBI probes Infosys\u201d", of(held("Infosys", 1.0, 1.0, 1100.0, "IT", trouble = News.Item("SEBI probes Infosys", "20 Dec"))))
        assertEquals(Verdict.Watch to "its price is high: P/E 40.0, and about 24.0 was usual over 5 years", of(held("Infosys", 1.0, 1.0, 1100.0, "IT", pe = 40.0)))
        assertEquals("a good company can still be too much", Verdict.Watch to "24% of your money is in this one company", of(infosys, 24.2))
        assertEquals("no numbers are no good numbers", Verdict.Unknown to "I couldn't get its numbers", of(held("Infosys", 1.0, 1.0, 1100.0, "IT", numbers = false))); assertEquals(Verdict.Unknown to "I couldn't get its last quarter", of(held("Infosys", 1.0, 1.0, 1100.0, "IT", quarter = null, now = null))); assertEquals(Verdict.Fund, of(gold).first)
        assertEquals(listOf(Verdict.First, Verdict.First, Verdict.Watch, Verdict.Watch, Verdict.Watch, Verdict.Fund), report().lines.map { it.verdict }.let { v -> v })
    }

    @Test fun neverCallsAnEmptyWarningListNoProblems() {
        val c = ReviewAnswers.card(report(), india, false, "From Tickertape"); val everything = c.toJson().toString() + ReviewAnswers.say(report(), india, false, false)
        assertFalse(everything, Regex("no (?:problems?|red flags?|risks?)|all (?:is )?(?:good|clear|well)", RegexOption.IGNORE_CASE).containsMatchIn(everything))
        assertEquals("On none of those that Tickertape checks. They don't show losses, debts or bad news", c.lines.first { it.name == "Ola Electric" }.facts.first { it.first == "Warning lists" }.second)
        assertEquals("Review first", c.lines.first { it.name == "Ola Electric" }.verdict); assertEquals("Couldn't be read just now", ReviewAnswers.card(report(listOf(held("Infosys", 1.0, 1.0, 1100.0, "IT", newsRead = false))), india, false, "").lines[0].facts.first { it.first.startsWith("News") }.second)
    }

    @Test fun saysItInWords() {
        val r = report(unread = listOf("something else")); val t = ReviewAnswers.say(r, india, false, false); println(t); println(ReviewAnswers.say(r, india, false, true)); println(ReviewAnswers.sayTamil(r, india, false)); val c = ReviewAnswers.card(r, india, false, "From Tickertape"); println(c.toJson().toString(1))
        assertTrue(t, t.startsWith("Your 6 holdings are worth ₹47,100 now, ₹1,900 (3.88%) less than you paid.")); for (x in listOf("Review these 2 first:", "Ola Electric:** it makes a loss.", "Vedanta:** its debt is 2.40 times the owners' money; news of 17 Dec", "Much of your money is in Infosys (23%), Dabur (20%) and Kotak Mahindra Bank (20%).", "3:30 PM, 24 December", "doesn't mean \u201csell\u201d", "I place no orders", "\u201csomething else\u201d")) assertTrue("$x in $t", x in t)
        assertTrue(ReviewAnswers.say(r, india, false, true).length < t.length)
        c.splits.forEach { (title, parts) -> assertEquals(title, 100, parts.sumOf { it.second }) }
        assertEquals("Profit 14% lower, sales 6% higher than in the same quarter a year before", c.lines.first { it.name == "Dabur India" || it.name == "Dabur" }.facts.first { it.first == "Last quarter, Sep 2026" }.second)
        assertEquals(c.toJson().toString(), ReviewCard.fromJson(org.json.JSONObject(c.toJson().toString())).toJson().toString()); assertEquals(false, ReviewCard.fromJson(c.toJson()).up)
        assertTrue(ReviewAnswers.say(report(listOf(infosys)), india, false, false).startsWith("Your one holding is worth ₹11,000 now, ₹1,000 (10%) more than you paid."))
    }

    @Test fun aPlanLooksAtWhatIsOwned() {
        fun judged(name: String, sector: Sector, price: Double) = held(name, 1.0, 1.0, price, "", now = 10.0).what.let { Planner.judge(Candidate(it.stock, sector)) }
        val good = listOf(judged("Infosys", Sector.It, 1100.0), judged("TCS", Sector.It, 2500.0), judged("Kotak Mahindra Bank", Sector.Finance, 1900.0), judged("Sun Pharma", Sector.Pharma, 1700.0), judged("Mahindra & Mahindra", Sector.Auto, 3400.0), judged("Hindustan Unilever", Sector.Fmcg, 2400.0))
        val own = Shares(listOf(infosys, held("Bharti Airtel", 10.0, 1.0, 1900.0, "Communication Services / Telecom Services")))
        fun names(p: Planner.Plan) = p.picks.map { it.what.name }
        val p = Planner.plan(Lookup.Plan(25_000.0), good, true, own = own); assertFalse("Infosys" in names(p)); assertFalse("37% is in IT", "TCS" in names(p)); assertEquals("you already have 37% of your money in it", p.out.first { it.name == "Infosys" }.out); assertEquals("you already have 37% of your money in IT", p.out.first { it.name == "TCS" }.out)
        PlanAnswers.say(p, india, false, false, taken).let { assertTrue(it, "I left out Infosys and TCS, because you own a lot of them or their industries already." in it) }
        assertTrue("someone who asks for IT gets it", "TCS" in names(Planner.plan(Lookup.Plan(25_000.0, sectors = setOf(Sector.It)), good.take(2), true, own = own))); assertTrue("Infosys" in names(Planner.plan(Lookup.Plan(25_000.0), good, true)))
        assertTrue(PlanAnswers.card(p, india, false, "").notes.any { "the 2 holdings you have" in it })
    }

    @Test fun knowsWhenItIsAsked() {
        for (q in listOf("Review my portfolio", "Analyse my holdings", "How is my portfolio doing?", "how are my stocks doing today", "Which of my stocks should I sell?", "my portfolio", "What stocks do I own?", "Check the stocks I own", "show my stock portfolio", "What is the total value of my investments?", "Is my portfolio diversified?", "Any problem in my shares?", "என் போர்ட்ஃபோலியோ எப்படி இருக்கு", "என்னுடைய பங்குகளை பாருங்கள்")) assertEquals(q, Lookup.Mine(), WebQuestion.of(q))
        for (q in listOf("How do I make a portfolio website?", "Share my screen", "Write about my portfolio", "Is my kernel in stock condition?", "my stock ROM is old", "Analyse my kernel log", "What is a portfolio?", "Show my files", "What are my notes about stocks?", "What is my share of the rent today?", "correct this: my stocks is doing good")) assertFalse(q, WebQuestion.of(q) is Lookup.Mine)
        assertTrue(WebQuestion.of("I want to invest 25,000 in my portfolio") is Lookup.Plan); assertTrue(WebQuestion.of("I have 1,000 rupees, which stocks should I buy?") is Lookup.Plan)
        assertEquals(Lookup.Share("ITC", listOf(StockFact.Advice)), WebQuestion.of("What about ITC?", listOf("Review my portfolio"))); assertTrue(Lookup.Mine("x").live); assertFalse("400" in Lookup.Mine("ITC 10 at 400").words)
    }

    @Test fun readsATypedList() {
        fun read(t: String) = TypedShares.read(t).let { r -> r.all.map { Triple(it.company.symbol, it.shares, it.paid) } to r.unread }
        val both = listOf(Triple("ITC", 10.0, 400.0), Triple("INFY", 5.0, 1500.0))
        for (t in listOf("My stocks: ITC 10 at 400, Infosys 5 at 1,500", "my holdings are:\nITC 10 @ 400\nInfosys 5 @ ₹1,500.00", "ITC 10 at 400; INFY 5 at 1500", "10 shares of ITC at 400 and 5 shares of Infosys at 1500", "Instrument,Qty.,Avg. cost,LTP\nITC,10,400,300\nINFY,5,\"1,500\",1100", "Symbol\tQuantity\tAverage price\nITC-EQ\t10\t400\nINFY\t5\t1500.0\nTotal\t\t11500")) assertEquals(t, both to emptyList<String>(), read(t))
        for (t in listOf("My stocks: ITC 10 at 400, Infosys 5 at 1,500", "My stocks:\nITC 10 at 400\nInfosys 5 at 1500", "Instrument,Qty.,Avg. cost\nITC,10,400\nINFY,5,1500")) assertEquals(t, Lookup.Mine(t), WebQuestion.of(t))
        assertEquals(listOf(Triple("ITC", 10.0, null)) to listOf("the blue one"), read("ITC 10, the blue one")); assertEquals("two brokers", listOf(Triple("ITC", 30.0, 300.0)), read("ITC 10 at 400\nITC 20 at 250").first)
        TypedShares.read("GOLDBEES 100 at 60\nTATAGOLD-E 50 at 9\nABCXYZ 3 at 20").all.let { a -> assertEquals(listOf("GOLDBEES", "TATAGOLD", "ABCXYZ"), a.map { it.company.symbol }); assertEquals(listOf(true, true, false), a.map { it.fund }) }
        assertNull("nothing in it", (WebQuestion.of("My stocks: hello") as? Lookup.Mine)?.typed)
    }

    @Test fun readsTickertapesList() {
        val a = Tickertape.readMine("""{"brokerCount":1,"securities":[{"sid":"INFY","name":"Infosys Limited","ticker":"INFY","exchange":"NSE","sector":"Information Technology","subSector":"IT Services & Consulting","marketCap":"Largecap","quantity":7,"averagePrice":1234.5},{"sid":"XG","name":"Some Gold Exchange Traded Fund","ticker":"XGOLD","exchange":"NSE","sector":"ETF","subSector":"Gold","marketCap":"Gold","quantity":40,"averagePrice":8},{"sid":"Q","name":"Quiet Ltd","ticker":"QUIET","exchange":"BSE","sector":"Industrials","subSector":"Aerospace & Defense Equipments","marketCap":"Smallcap","quantity":3,"averagePrice":0},{"sid":"Z","ticker":"SOLD","quantity":0}]}""")
        assertEquals(listOf("INFY.NS", "XGOLD.NS", "QUIET.BO"), a.map { it.company.yahoo }); assertEquals(listOf(Size.Large, null, Size.Small), a.map { it.size }); assertEquals(listOf(false, true, false), a.map { it.fund }); assertNull(a[2].paid); assertEquals(1234.5, a[0].paid!!, 0.0)
        assertEquals(listOf(Sector.It, null, Sector.Defence), a.map { Held(it, Candidate(StockAnswers.Stock(it.company, null, Prices.NONE, null), null)).sector }); assertTrue(Tickertape.readMine("{}").isEmpty())
        for ((k, s) in listOf("Consumer Discretionary / Four Wheelers" to Sector.Auto, "Financial Services / Banks / Private Sector Bank" to Sector.Finance, "Consumer Staples / FMCG - Tobacco" to Sector.Fmcg, "Health Care / Pharmaceuticals" to Sector.Pharma, "Industrials / Trucks & Buses" to Sector.Auto, "Consumer Discretionary / Hotels, Resorts & Cruise Lines" to null, "Commodities / Metals & Mining / Ferrous Metals" to Sector.Metals, "Telecommunication / Telecom - Services" to Sector.Telecom)) assertEquals(k, s, Sector.named(k))
        assertNotNull(a)
    }
}
