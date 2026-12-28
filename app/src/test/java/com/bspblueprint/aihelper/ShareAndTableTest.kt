package com.bspblueprint.aihelper

import com.bspblueprint.aihelper.web.Etf
import com.bspblueprint.aihelper.web.GoldRate
import com.bspblueprint.aihelper.web.Lookup
import com.bspblueprint.aihelper.web.Metric
import com.bspblueprint.aihelper.web.RuleResult
import com.bspblueprint.aihelper.web.Screen
import com.bspblueprint.aihelper.web.ScreenAnswers
import com.bspblueprint.aihelper.web.ScreenQuestion
import com.bspblueprint.aihelper.web.ScreenRow
import com.bspblueprint.aihelper.web.Screened
import com.bspblueprint.aihelper.web.TableCard
import com.bspblueprint.aihelper.web.TickertapeReader
import com.bspblueprint.aihelper.web.WebQuestion
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

/** Gold and silver funds, filters that differ by trade, and the Chennai jewellers' own page. All numbers are made up. */
class ShareAndTableTest {
    private val gold = Etf.entries.filter { it.gold }

    @Test fun aGoldFundIsNotTheMetal() {
        listOf("gold ETF share price", "Gold ETF price today", "price of gold ETF", "gold ETF stocks", "what is the rate of gold ETF", "gold bees and other gold etfs", "gold share price").forEach {
            val l = WebQuestion.of(it); assertTrue("$it: $l", l is Lookup.Etfs && l.of.all { e -> e.gold }); assertTrue(it, l!!.live)
        }
        assertEquals(Lookup.Etfs(gold), WebQuestion.of("gold ETF share price"))
        assertEquals(Lookup.Etfs(listOf(Etf.TataGold)), WebQuestion.of("Tata Gold ETF price"))
        assertEquals(Lookup.Etfs(listOf(Etf.GoldBees)), WebQuestion.of("goldbees"))
        assertEquals(Lookup.Etfs(Etf.entries.filter { !it.gold }), WebQuestion.of("silver ETF price"))
        assertEquals(Lookup.Etfs(Etf.entries), WebQuestion.of("gold and silver ETF prices"))
        // the metal is still the metal, also right after a fund
        assertTrue(WebQuestion.of("gold price") is Lookup.Prices); assertTrue(WebQuestion.of("gold rate today", listOf("gold ETF price")) is Lookup.Prices)
        assertEquals(Lookup.Etfs(gold), WebQuestion.of("gold ETF price", listOf("ITC share price")))
        listOf("What is a gold ETF?", "difference between gold ETF and physical gold", "how is a gold ETF taxed", "Correct this: the gold ETF price are high").forEach { assertFalse(it, WebQuestion.of(it) is Lookup.Etfs) }
    }

    private val asked = "Nifty 50 stocks with a P/E ratio under 15 for sectors like FMCG, IT, Pharma, and Consumer, or a P/B ratio below 1 for the Finance sector"
    private fun rules(q: String) = ScreenQuestion.of(q)?.rules.orEmpty().map { r -> r.trades.map { it.title }.toSet() to r.conditions.map { Triple(it.metric, it.min, it.max) } }
    private val expected = listOf(
        setOf("FMCG", "IT", "pharma", "consumer") to listOf(Triple(Metric.Pe, null, 15.0)),
        setOf("finance") to listOf(Triple(Metric.Pb, null, 1.0)),
    )

    @Test fun aFilterForEachGroupOfTrades() {
        listOf(
            asked, "P/E under 15 for FMCG, IT, pharma and consumer, and P/B under 1 for finance in Nifty 50", "show nifty 50 stocks: fmcg, it, pharma and consumer with PE below 15, finance with PB below 1",
            "Please create a table that applies these fundamental filters to the Nifty 50 stocks", "apply the fundamental filters to nifty 50",
        ).forEach { q ->
            assertEquals(q, expected, rules(q)); assertEquals(q, "NIFTY 50", ScreenQuestion.of(q)!!.universe)
            val l = WebQuestion.of(q); assertTrue("$q: $l", l is Screen && l.rules.size == 2 && l.live)
        }
        assertEquals("Nifty 500", ScreenQuestion.of("P/E under 20 for IT stocks and P/B under 2 for banks in nifty 500")!!.universe)
        // one filter for all is an ordinary list
        assertTrue(rules("IT and FMCG stocks with P/E under 15 and ROE above 15").isEmpty())
        assertTrue(rules("my stocks with PE under 15 for IT and PB under 1 for banks").isEmpty())
        assertNull("a follow-up doesn't change the rules by halves", ScreenQuestion.followUp("sort by dividend", ScreenQuestion.of(asked)))
        assertEquals("NIFTY 50, P/E under 15 for FMCG, IT, pharma and consumer, P/B under 1 for finance", ScreenQuestion.of(asked)!!.words)
    }

    @Test fun theTableShowsWhoPassesAndWhoComesNearest() {
        val l = ScreenQuestion.of(asked)!!
        val (pe, pb) = l.rules.map { it.conditions[0] }
        fun row(symbol: String, name: String, m: Metric, v: Double) = ScreenRow(symbol, name, symbol, mapOf(m to v, Metric.Price to 1234.5))
        val (text, table) = ScreenAnswers.ruled(l, listOf(
            RuleResult("IT", pe, Screened(listOf(row("AAA", "Alpha Soft", Metric.Pe, 12.34)), 1), null),
            RuleResult("FMCG", pe, Screened(emptyList(), 0), row("BBB", "Beta Foods", Metric.Pe, 19.0)),
            RuleResult("finance", pb, Screened(emptyList(), 0), null),
        ))
        assertEquals(listOf("IT", "✓ Alpha Soft", "P/E 12.3", "₹1,234.50"), table.rows[0])
        assertEquals(listOf("FMCG", "✗ Beta Foods", "P/E 19.0", "₹1,234.50"), table.rows[1])
        assertEquals(listOf("Finance", "No company in this list", "–", "–"), table.rows[2])
        assertTrue(text, "One passes: Alpha Soft (IT, P/E 12.3)." in text && "None passes in FMCG and Finance;" in text)
        assertEquals(table.rows, TableCard.fromJson(table.toJson()).rows)
    }

    private val association = """<h4>CJWA RATES</h4><table><tr><td>1 Gm Gold 22Kt</td><td>(&#8377;) 11665</td></tr><tr><td>1 Gm Gold 18Kt</td><td>(₹) 9545</td></tr><tr><td>1 Gm Silver</td><td>(₹) 165</td></tr></table>
        <p>Update Time : 26-12-2026 09:14:25 am</p><h4>LBMA Rates</h4><table><tr><td>Gold</td><td>3643.50 (25-12-2026 04:00:00 pm)</td></tr></table>"""
    private val india = """[{"date":"2026-12-27","gold24_inr_per_10g":126038,"gold22_inr_per_10g":115535,"gold18_inr_per_10g":94528,"silver999_inr_per_kg":153554}]"""

    @Test fun onASundayTheJewellersOwnPageHasTheRate() {
        val r = GoldRate.readAssociation(association, LocalDate.of(2026, 12, 28))!!
        assertEquals(mapOf(22 to 11665.0, 18 to 9545.0), r.gold); assertEquals(165.0, r.silver!!, 0.0); assertEquals("26 December" to "9:14 AM", r.day to r.time)
        val said = GoldRate.say(r, WebQuestion.of("gold rate today") as Lookup.Prices, "Chennai")
        assertTrue(said, said.startsWith("22 carat gold in Chennai is ₹11,665 for 1 gram") && "about ₹12,725 for 1 gram" in said && said.endsWith("Taken at 9:14 AM, 26 December."))
        assertNull("too old to be what the shops ask", GoldRate.readAssociation(association, LocalDate.of(2027, 1, 5)))
        assertNull("another page", GoldRate.readAssociation("<p>Gold 3643.50</p>", LocalDate.of(2026, 12, 28)))
        val usual = GoldRate.readIndia(india)!!
        assertTrue(GoldRate.plausible(r, usual)); assertFalse(GoldRate.plausible(r.copy(gold = mapOf(22 to 5000.0)), usual))
        val estimate = GoldRate.say(usual, WebQuestion.of("gold rate today") as Lookup.Prices, "Chennai")
        assertTrue(estimate, estimate.startsWith("I couldn't get Chennai's jewellers' rate just now, so this is lower than its shops may ask. 22 carat gold in India is"))
    }

    @Test fun whatTickertapeSaysOfAPriceAndAFund() {
        val q = TickertapeReader.quote("""{"quotes":[{"price":296.5,"close":303.9,"date":"2026-12-24T10:29:43.000Z"}],"highLow":[{"high":404.8,"low":252.8}]}""")!!
        assertEquals(listOf(296.5, 303.9, 404.8, 252.8), listOf(q.price, q.before!!, q.high!!, q.low!!)); assertEquals(1_798_108_183_000, q.time)
        assertNull(TickertapeReader.quote("""{"quotes":[]}"""))
        assertEquals(102.81 to -9.19, TickertapeReader.etf("""{"info":{"type":"etf","ratios":{"lastPrice":102.81,"52wpct":-9.19}}}"""))
        assertNull(TickertapeReader.etf("""{"info":{}}"""))
    }
}
