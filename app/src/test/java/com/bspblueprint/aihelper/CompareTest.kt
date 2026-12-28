package com.bspblueprint.aihelper

import com.bspblueprint.aihelper.web.Account
import com.bspblueprint.aihelper.web.Companies
import com.bspblueprint.aihelper.web.Compare
import com.bspblueprint.aihelper.web.Condition
import com.bspblueprint.aihelper.web.Fundamentals
import com.bspblueprint.aihelper.web.Insights
import com.bspblueprint.aihelper.web.Lookup
import com.bspblueprint.aihelper.web.Metric
import com.bspblueprint.aihelper.web.Prices
import com.bspblueprint.aihelper.web.Screen
import com.bspblueprint.aihelper.web.ScreenAnswers
import com.bspblueprint.aihelper.web.ScreenRow
import com.bspblueprint.aihelper.web.StockAnswers
import com.bspblueprint.aihelper.web.WebQuestion
import com.bspblueprint.aihelper.web.Yours
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.TimeZone

/** Comparing companies, filters said without the word "stocks", the closest ones, and the portfolio questions. All numbers are made up. */
class CompareTest {
    private val india = TimeZone.getTimeZone("Asia/Kolkata")
    private fun of(q: String, vararg earlier: String) = WebQuestion.of(q, earlier.toList())

    @Test fun knowsWhenTwoCompaniesAreCompared() {
        for (q in listOf("Compare ITC and HUL", "compare ITC with HUL", "compare two stocks ITC and HUL", "which is better TCS or Infosys", "compare PE of ITC and HUL")) assertTrue(q, (of(q) as Lookup.Share).compare)
        assertTrue(!(of("ITC and TCS share price") as Lookup.Share).compare)
    }

    private fun company(name: String, price: Double, pe: Double, roe: Double, debt: Double): StockAnswers.Stock {
        val years = mapOf("Mar 2025" to 90.0, "Mar 2026" to 100.0)
        val f = Fundamentals(name, price, null, null, 100_000.0, null, null, pe, null, 4.0, 1.0, roe, roe, years, years, years, price / pe, 10.0, 10.0, 10.0, 10.0, roe, null, null, null, debt, 40.0, emptyMap(), null, 0.0, false, "Sep 2026", 8.0)
        return StockAnswers.Stock(Companies.of(name)[0], null, Prices.NONE, f)
    }

    @Test fun setsCompaniesSideBySide() {
        val (text, table) = Compare.of(listOf(company("ITC", 300.0, 20.0, 25.0, 0.1), company("Infosys", 1000.0, 15.0, 20.0, 0.4)), india, false)
        assertEquals(listOf("Figure", "ITC", "Infosys"), table.columns)
        assertEquals(listOf("P/E", "20.0", "15.0"), table.rows.first { it[0] == "P/E" })
        assertTrue(text, "ITC has the higher return on equity" in text); assertTrue(text, "Infosys has the lower P/E." in text); assertTrue(text, "less debt" in text)
        assertTrue("an equal figure is nobody's", "faster sales growth" !in text)
    }

    @Test fun peersAsATable() {
        val (said, table) = Compare.peers("""{"peers":[{"name":"ITC Ltd","ticker":"ITC","ratios":{"ttmPe":20,"pbr":5,"divDps":4}},{"name":"Other Co Ltd","ticker":"OTHER","ratios":{"ttmPe":12,"pbr":2,"divDps":null}}]}""")!!
        assertEquals(listOf("Other Co", "12.0", "2.0", "–"), table.rows[1]); assertTrue(said, "The lowest P/E is Other Co's, 12.0." in said)
        assertNull(Compare.peers("""{"peers":[]}"""))
    }

    @Test fun aTradeAndANumberAreEnough() {
        for (q in listOf("less than 15 PE ratio in FMCG sector", "PE under 15 in FMCG", "FMCG under 15 PE")) (of(q) as Screen).let { assertEquals(q, listOf("FMCG"), it.trades.map { t -> t.title }); assertEquals(q, listOf(Condition(Metric.Pe, max = 15.0)), it.conditions) }
        assertEquals(2, (of("list IT sector with PE less than 25 and ROE above 20") as Screen).conditions.size)
        for (q in listOf("is a PE under 15 good for pharma", "gas bill above 500", "sugar level above 140", "keep the oil temperature below 90", "what is the PE of the IT sector")) assertTrue(q, of(q) !is Screen)
    }

    @Test fun aListAsATable() {
        assertTrue((of("ROE above 20 in pharma as a table") as Screen).table)
        assertTrue((of("show it in a table", "FMCG stocks with PE under 20") as Screen).table)
        assertTrue("another matter came in between", of("show it in a table", "FMCG stocks with PE under 20", "EMI for 5 lakh at 9% for 5 years") !is Screen)
        val l = of("IT stocks with P/E below 25 as a table") as Screen
        val t = ScreenAnswers.table(l, listOf(row("A", 20.0)))!!
        assertEquals(listOf("Company", "P/E", "Price"), t.columns); assertEquals(listOf("1. A Ltd", "20.0", "₹100.00"), t.rows[0])
        assertNull(ScreenAnswers.table(l.copy(table = false), listOf(row("A", 20.0))))
    }

    private fun row(s: String, pe: Double, roe: Double = 20.0) = ScreenRow(s, "$s Ltd", s, mapOf(Metric.Pe to pe, Metric.Roe to roe, Metric.Price to 100.0, Metric.Cap to 5000.0), "FMCG - Foods")

    @Test fun findsTheClosestOnThePhone() {
        val l = of("sort my stocks by PE") as Screen
        val rows = listOf(row("A", 30.0, 25.0), row("B", 18.0, 25.0), row("C", 12.0, 10.0), row("D", 16.0, 8.0))
        val near = ScreenAnswers.closest(l.copy(conditions = listOf(Condition(Metric.Pe, max = 15.0), Condition(Metric.Roe, min = 20.0))), rows)
        // those that miss one of the two only, the closest first
        assertEquals(listOf(listOf("B", "A"), listOf("C")), near.map { g -> g.rows.map { it.symbol } })
        val (text, says) = ScreenAnswers.none(l.copy(conditions = listOf(Condition(Metric.Pe, max = 15.0))), ScreenAnswers.closest(l.copy(conditions = listOf(Condition(Metric.Pe, max = 15.0))), listOf(rows[0], rows[1])))
        assertTrue(text, "1. B Ltd (B): P/E 18.0, price ₹100.00\n2. A Ltd (A): P/E 30.0" in text); assertTrue(says, "Closest is B Ltd, with P/E 18.0." in says)
        assertEquals("B", ScreenAnswers.pointedAt("explain the first one", text)!!.symbol)
    }

    @Test fun thePortfolioQuestions() {
        fun what(q: String) = (of(q) as Yours).what
        assertEquals(Account.Lagging, what("Which of my IN stocks are underperforming?")); assertEquals(Account.Forecast, what("What's the forecast for my portfolio?"))
        assertEquals(Account.Concentration, what("How concentrated is my IN stock portfolio?")); assertEquals(Account.Flags, what("Are any of my IN stocks showing red flags?"))
        assertEquals(Account.Diversification, what("How diversified is my IN stock portfolio?")); assertTrue(of("Review my IN stock portfolio") is Lookup.Mine)
        assertTrue(of("weather forecast for Chennai") is Lookup.Weather)
    }

    @Test fun whatLags() {
        val gains = Insights.gains("""{"securities":[{"sid":"a","ticker":"AAA","name":"A Ltd","returnPct":-10},{"sid":"b","ticker":"BBB","name":"B Ltd","returnPct":40},{"sid":"c","ticker":"CCC","name":"C Ltd","returnPct":5}]}""")
        val (text, table) = Insights.lagging(gains, mapOf("AAA" to 30.0, "BBB" to 2.0, "CCC" to 15.0), 8.0)
        assertTrue(text, "Below what you paid, 1 of 3: A -10.0%." in text); assertTrue(text, "Up for you, but 1 did worse than the NIFTY 50 (+8.0%) over the last year: B +2.0%." in text)
        assertEquals(listOf(listOf("A", "-10.0%", "+30.0%"), listOf("B", "+40.0%", "+2.0%")), table!!.rows)
        assertTrue(Insights.lagging(gains.drop(1), mapOf("BBB" to 20.0, "CCC" to 20.0), null).first.startsWith("None of your 2 holdings"))
    }

    @Test fun noNumbersNoGuess() {
        assertNull(Insights.forecast("""{"forecastAvailable":false}""").second); assertNull(Insights.concentration("{}").second); assertNull(Insights.lagging(emptyList(), emptyMap(), null).second)
    }
}
