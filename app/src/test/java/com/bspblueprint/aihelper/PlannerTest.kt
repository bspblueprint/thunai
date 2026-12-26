package com.bspblueprint.aihelper

import com.bspblueprint.aihelper.web.Call
import com.bspblueprint.aihelper.web.Candidate
import com.bspblueprint.aihelper.web.Companies
import com.bspblueprint.aihelper.web.Fundamentals
import com.bspblueprint.aihelper.web.Judged
import com.bspblueprint.aihelper.web.Lookup
import com.bspblueprint.aihelper.web.Mark
import com.bspblueprint.aihelper.web.MarketAnswers
import com.bspblueprint.aihelper.web.News
import com.bspblueprint.aihelper.web.PlanAnswers
import com.bspblueprint.aihelper.web.PlanCard
import com.bspblueprint.aihelper.web.Planner
import com.bspblueprint.aihelper.web.Prices
import com.bspblueprint.aihelper.web.Sector
import com.bspblueprint.aihelper.web.StockAnswers
import com.bspblueprint.aihelper.web.StockReader
import com.bspblueprint.aihelper.web.Style
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.TimeZone

/** What is chosen, and why, from numbers that were made up for each case. */
class PlannerTest {
    private val india = TimeZone.getTimeZone("Asia/Kolkata")
    private val taken = 1798106400000L // 24 December 2026, 3:30 PM

    /** A company whose P/E was usually [usual], now [pe]. */
    private fun company(name: String, sector: Sector, price: Double, pe: Double? = 20.0, usual: Double? = 24.0, roe: Double = 22.0, debt: Double = 0.1, grew: Double = 15.0, quarter: Double? = 8.0, pb: Double = 4.0, lender: Boolean = false, pledged: Double? = null, before: Double = 1.0, eps: Double? = null, over: Double? = null, warnings: List<String> = emptyList(), trouble: News.Item? = null, note: News.Item? = null): Candidate {
        val e = eps ?: (price / (pe ?: 20.0)); val years = (2021..2026).associate { "Mar $it" to e }
        val f = Fundamentals(name, price, null, null, 100_000.0, null, null, pe, null, pb, 1.0, if (lender) 6.0 else roe + 5, roe, years.mapValues { 1000.0 }, years.mapValues { 100.0 }, years, e, grew, grew, grew, grew, roe, null, null, null, debt, 40.0, emptyMap(), null, pledged, lender, "Sep 2026", quarter)
        val days = IntArray(200) { 20811 - 199 + it }
        val daily = Prices(days, DoubleArray(200) { if (it == 199) price else price / before })
        val weekly = usual?.let { u -> Prices(IntArray(260) { 20811 - (259 - it) * 7 }, DoubleArray(260) { u * e }) } ?: Prices.NONE
        val c = Companies.of(name).first()
        return Candidate(StockAnswers.Stock(c, StockReader.History(MarketAnswers.Quote(name, price, price, "INR", taken), daily), weekly, f), sector, over, null, warnings, trouble, note)
    }
    private fun judge(c: Candidate) = Planner.judge(c)
    private val good = listOf(
        company("ICICI Bank", Sector.Finance, 1630.0, 19.9, 20.5, 17.0, lender = true, pb = 3.1), company("Infosys", Sector.It, 1083.5, 14.3, 24.0, 31.0), company("Sun Pharma", Sector.Pharma, 1700.0, 30.0, 33.0, 17.0),
        company("Bajaj Auto", Sector.Auto, 10385.0, 21.8, 26.0, 28.0), company("Hindustan Zinc", Sector.Metals, 480.0, 17.0, 16.0, 60.0), company("BEL", Sector.Defence, 390.0, 45.0, 30.0, 27.0), company("Bharti Airtel", Sector.Telecom, 1900.0, 30.0, 40.0, 25.0, debt = 1.9),
    ).map(::judge)
    private fun plan(amount: Double?, all: List<Judged> = good, vararg s: Sector) = Planner.plan(Lookup.Plan(amount, sectors = s.toSet()), all, false)
    private fun say(p: Planner.Plan, brief: Boolean = false) = PlanAnswers.say(p, india, false, brief, now = taken + 48 * 3600_000L)

    @Test fun theBusinessComesFirst() {
        fun out(c: Candidate) = judge(c).out
        assertNull(out(company("Infosys", Sector.It, 1083.5)))
        assertEquals("its return on equity is only 9%", out(company("Wipro", Sector.It, 180.0, roe = 9.0))); assertEquals("its debt is 1.90 times the owners' money", good.first { it.name == "Bharti Airtel" }.out)
        assertEquals("its profit in the last quarter was 18.7% lower than a year before", out(company("ITC", Sector.Fmcg, 296.5, quarter = -18.7))); assertEquals("its promoters have pledged 12% of their shares", out(company("Lupin", Sector.Pharma, 2000.0, pledged = 12.0)))
        assertEquals("a one-time gain or loss is in its profit, so its numbers say little", out(company("Tata Motors Passenger Vehicles", Sector.Auto, 250.0, 20.0, eps = 220.0))); assertEquals("it makes a loss", out(company("Ola Electric", Sector.Auto, 50.0, null, eps = -4.0)))
        assertEquals("stock is in the ASM list", out(company("Infosys", Sector.It, 1083.5, warnings = listOf("Stock is in the ASM list")))); assertTrue(out(company("Infosys", Sector.It, 1083.5, trouble = News.Item("Infosys hit by fraud", "20 Dec")))!!.contains("20 Dec"))
        assertEquals("I couldn't get its numbers", out(Candidate(StockAnswers.Stock(Companies.of("TCS")[0], null, Prices.NONE, null), Sector.It)))
        // a price can be low because the business is bad: it is still not chosen
        assertTrue(plan(25000.0, listOf(judge(company("Wipro", Sector.It, 180.0, 8.0, 24.0, roe = 9.0)))).picks.isEmpty())
    }

    @Test fun thenThePriceOfToday() {
        fun call(c: Candidate) = judge(c).call
        assertEquals(Call.Buy, call(company("Infosys", Sector.It, 1083.5, 14.3, 24.0))); assertEquals(Call.Fair, call(company("Infosys", Sector.It, 1083.5, 22.0, 20.0)))
        judge(company("Infosys", Sector.It, 1200.0, 30.0, 20.0)).let { assertEquals(Call.Wait, it.call); assertEquals("P/E is 30.0, and about 20.0 was usual over 5 years", it.callWhy); assertEquals(840.0, it.again!!, 1.0) }
        judge(company("Infosys", Sector.It, 1300.0, 20.0, 24.0, before = 1.4)).let { assertEquals("after a jump", Call.Wait, it.call); assertTrue(it.callWhy, "60-day average" in it.callWhy) }
        assertEquals("dear for anyone", Call.Wait, call(company("Infosys", Sector.It, 1300.0, 70.0, 90.0)))
        judge(company("Hindalco", Sector.Metals, 700.0, 8.0, 12.0)).let { assertEquals("cheapest when metal prices are high", Call.Fair, it.call); assertTrue(it.callWhy, "but that can mislead" in it.callWhy) }
        // without five years of prices, its trade tells
        assertEquals(Call.Buy, call(company("Infosys", Sector.It, 1083.5, 14.3, null, over = -20.0))); assertEquals(Call.Wait, call(company("Infosys", Sector.It, 1083.5, 34.0, null, over = 60.0)))
        assertEquals(Call.Wait, call(company("Infosys", Sector.It, 1083.5, 34.0, null)))
    }

    @Test fun showsWhereTheInvestorsDisagree() {
        val bank = good.first { it.name == "ICICI Bank" }; assertEquals(Mark.No, bank.mark(Style.Price)); assertEquals(Mark.Yes, bank.mark(Style.Quality)); assertTrue(bank.views.first().why, "3.10 times its book value" in bank.views.first().why)
        val it = good.first { j -> j.name == "Infosys" }; assertEquals(listOf(Mark.Yes, Mark.Yes, Mark.Yes), it.views.map { v -> v.mark })
        assertEquals("a carmaker with a lender in its group", Mark.No, judge(company("Mahindra & Mahindra", Sector.Auto, 3442.0, debt = 1.19)).mark(Style.Price))
        assertEquals(Mark.Maybe, judge(company("Infosys", Sector.It, 1083.5, 24.0)).mark(Style.Price)); assertEquals(Mark.No, judge(company("Infosys", Sector.It, 1083.5, 45.0, 50.0, grew = 12.0)).mark(Style.Growth))
    }

    @Test fun splitsTheMoneyIntoWholeShares() {
        for (amount in listOf(500.0, 1000.0, 1700.0, 2500.0, 5000.0, 9000.0, 25000.0, 60000.0, 100000.0, 1000000.0)) {
            val p = plan(amount)
            assertTrue("$amount", p.picks.isNotEmpty()); assertTrue("$amount: ${p.spent}", p.spent <= amount * 0.997); assertTrue(p.picks.all { it.shares >= 1 })
            assertEquals("one of a trade", p.picks.size, p.picks.map { it.what.it.sector }.toSet().size)
            if (amount >= 10000) p.picks.forEach { assertTrue("$amount: ${it.what.name} ${it.cost}", it.cost <= amount * 0.41) }
            assertTrue(p.picks.none { it.what.call == Call.Wait || it.what.out != null })
        }
        plan(25000.0).let { p -> assertEquals(4, p.picks.size); assertTrue("${p.left}", p.left!! < 3000); assertEquals(listOf("Bajaj Auto"), p.dear.map { it.name }); assertEquals(listOf("Bharat Electronics"), p.wait.map { it.name }); assertEquals(listOf("Bharti Airtel"), p.out.map { it.name }) }
        // most good shares cost more than this
        plan(1000.0).let { p -> assertEquals(listOf("Hindustan Zinc" to 2), p.picks.map { it.what.name to it.shares }); assertEquals(40.0, p.left!!, 0.01) }
        plan(300.0).let { p -> assertTrue(p.picks.isEmpty()); assertTrue(say(p), "The cheapest is Hindustan Zinc at ₹480" in say(p)) }
        // few good ones: the rest of the money waits, and isn't put into one company
        plan(25000.0, listOf(good[1])).let { p -> assertEquals(1, p.picks.size); assertTrue(p.spent < 10000); assertTrue(say(p), "The rest waits" in say(p)) }
        assertEquals("only one trade is wanted", 2, plan(25000.0, listOf(good[1], judge(company("TCS", Sector.It, 2475.0, 17.0, 27.0, 48.0))), Sector.It).picks.size)
        assertTrue(Planner.plan(Lookup.Plan(25000.0, without = listOf("INFY")), good, false).picks.none { it.what.name == "Infosys" })
    }

    @Test fun saysItInWords() {
        val p = plan(25000.0); val t = say(p); println(t); println(say(p, true)); println(PlanAnswers.sayTamil(p, india, false)); println(say(plan(1000.0))); println(say(plan(null)))
        assertTrue(t, t.startsWith("For ₹25,000 today I would buy ")); for (x in listOf("Infosys:** buy now.", "P/E is 14.3, below the 24.0 that was usual", "These are the prices of 3:30 PM, 24 December, the last ones before today", "five years", "nobody can promise a gain", "You place the order yourself")) assertTrue("$x in $t", x in t)
        assertTrue(t, "Hindustan Zinc:** fair price" in t); assertTrue(say(p, true).length < t.length * 0.85); assertTrue(say(plan(1000.0)), "index fund" in say(plan(1000.0)))
        Planner.plan(Lookup.Plan(25000.0), good, false, unread = setOf("Infosys", "Lupin")).let { assertTrue(say(it), "I couldn't read the news about Infosys just now" in say(it)) }
        val none = plan(25000.0, good.filter { it.name == "Bharat Electronics" }); assertTrue(say(none), say(none).startsWith("I wouldn't buy anything today.") && "I would look again at Bharat Electronics (below about ₹273)." in say(none))
        assertTrue(PlanAnswers.tooSoon(Lookup.Plan(1000.0, 1.0))); assertFalse(PlanAnswers.tooSoon(Lookup.Plan(1000.0, 5.0))); assertFalse(PlanAnswers.tooSoon(Lookup.Plan(1000.0)))
    }

    /** "Should I buy ITC?" gets the same three steps. */
    @Test fun judgesOneCompany() {
        assertEquals("Today's price: buy now. P/E is 14.3, below the 24.0 that was usual over 5 years. By known investors' ways of thinking: yes (Anand Srinivasan, Warren Buffett, Raamdeo Agrawal).", PlanAnswers.about(good.first { it.name == "Infosys" }.it.stock))
        assertTrue(PlanAnswers.about(company("ITC", Sector.Fmcg, 296.5, quarter = -18.7).stock)!!.startsWith("For money that stays for years I would leave it out: its profit in the last quarter was 18.7% lower than a year before."))
    }

    @Test fun theCardKeepsEverything() {
        val c = PlanAnswers.card(plan(25000.0), india, false, "Numbers: Screener.in"); val back = PlanCard.fromJson(org.json.JSONObject(c.toJson().toString()))
        assertEquals("₹25,000 in shares", back.title); assertEquals(4, back.picks.size); assertEquals(c.toJson().toString(), back.toJson().toString())
        assertTrue(back.picks.all { it.ways.size == 3 && it.why.isNotEmpty() && it.buy.contains(" at ₹") }); assertEquals("Its debt is 1.90 times the owners' money.", back.out.first { it.first == "Bharti Airtel" }.second)
        assertEquals("Nothing to buy today", PlanAnswers.card(plan(25000.0, emptyList()), india, false, "").title)
    }

    @Test fun readsTheNewsForTrouble() {
        fun read(name: String, vararg titles: String) = News.read(titles.joinToString("") { "<item><title>$it - The Paper</title><pubDate>Thu, 17 Dec 2026 07:00:00 GMT</pubDate></item>" }, Companies.of(name).first())
        read("Lupin", "Lupin shares gain", "Lupin CEO steps down after ten years").let { (a, b) -> assertNull(a); assertEquals("Lupin CEO steps down after ten years", b!!.title); assertEquals("17 Dec", b.day) }
        assertEquals("Tata Steel to buy majority stake in Lupin", read("Lupin", "Tata Steel to buy majority stake in Lupin").first!!.title); assertTrue(read("Infosys", "SEBI probes Infosys deal").first != null)
        // seen on a phone: a tax fraud with "input tax credit", and another company's leader
        read("ITC", "MP EOW Uncovers Rs 8.68 Crore GST ITC Fraud By Accountants", "Three held for fake ITC claims in fraud case", "P&H HC Denies Regular Bail in Alleged Rs 128.82 Crore ITC Fraud").let { assertNull(it.first); assertNull(it.second) }
        assertEquals("ITC hit by fraud at a hotel", read("ITC", "ITC hit by fraud at a hotel").first!!.title); assertTrue(read("ITC", "SEBI probes ITC over a deal").first != null); assertNull(read("Ola Electric", "Ola Electric Slides In Q2, NVIDIA CEO Quits & More").second)
        for (t in listOf("Lupin shares fall, CEO resigns", "Lupin falls 5%, new CEO named: Lupin's CFO steps down", "Vinita quits as Lupin CEO", "Shock at Lupin: its CEO steps down")) assertEquals(t, read("Lupin", t).second?.title)
        // buying another company, a growing profit and news about someone else are no trouble
        read("ICICI Bank", "ICICI Bank to acquire majority stake in a small lender", "ICICI Bank profit rises 12%", "Axis Bank CEO resigns", "ICICI Bank CEO says growth is steady").let { assertNull(it.first); assertNull(it.second) }
    }
}
