package com.bspblueprint.aihelper

import com.bspblueprint.aihelper.web.InvestQuestion
import com.bspblueprint.aihelper.web.Lookup
import com.bspblueprint.aihelper.web.Sector
import com.bspblueprint.aihelper.web.StockFact
import com.bspblueprint.aihelper.web.WebQuestion
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Which questions ask for a plan for an investment, and with how much money. */
class InvestTest {
    private fun plan(amount: Double?, years: Double? = null, vararg s: Sector, without: List<String> = emptyList()) = Lookup.Plan(amount, years, s.toSet(), without)

    @Test fun understandsTheAmount() {
        mapOf(
            "I want to invest 25k, give me a strategy" to 25000.0, "I want to invest some 25k. Would you provide a strategy for that?" to 25000.0, "I have 25K to invest. Today means what are the stocks I need to pick?" to 25000.0, "How should I invest ₹25,000 today?" to 25000.0,
            "If I have 1,000 rupees today, what stocks should I pick?" to 1000.0, "If I want to invest some 1,000 rupees for today" to 1000.0, "invest 1000" to 1000.0, "Invest Rs. 500 in shares" to 500.0, "I have twenty five thousand rupees to invest" to 25000.0, "I want to invest one lakh in stocks" to 100000.0,
            "invest 1.5 lakhs in the stock market" to 150000.0, "I have 100000 rupees, which shares should I buy?" to 100000.0, "Suggest 4 stocks for 50,000 rupees" to 50000.0, "I want to invest a thousand rupees" to 1000.0, "invest five hundred rupees in shares" to 500.0, "I have two lakh rupees for shares" to 200000.0,
            "25 ஆயிரம் ரூபாய் முதலீடு செய்ய வேண்டும்" to 25000.0, "ஆயிரம் ரூபாய்க்கு எந்த பங்கு வாங்கலாம்" to 1000.0, "என்கிட்ட 25000 ரூபாய் இருக்கு, invest பண்ணணும்" to 25000.0, "இருபத்தி ஐந்தாயிரம் ரூபாய் முதலீடு" to 25000.0, "ஒரு லட்சம் ரூபாய் முதலீடு செய்யணும்" to 100000.0,
        ).forEach { (q, a) -> val l = WebQuestion.of(q); assertEquals(q, plan(a), l); assertTrue(q, l!!.live) }
        // neither the amount nor anything else of it is sent
        assertFalse(Regex("\\d").containsMatchIn(WebQuestion.of("I want to invest 25k")!!.words))
    }

    @Test fun understandsTimeAndTrades() {
        assertEquals(plan(25000.0, 10.0), WebQuestion.of("invest 25,000 for 10 years")); assertEquals(plan(25000.0, 5.0), WebQuestion.of("I want to invest 25,000 in good companies for the next 5 to 10 years")); assertEquals(plan(50000.0, 0.5), WebQuestion.of("invest 50k in stocks for 6 months"))
        assertEquals(0.5, (WebQuestion.of("invest 10,000 in shares for short term") as Lookup.Plan).years!!, 0.0)
        assertEquals(plan(25000.0, null, Sector.It, Sector.Pharma), WebQuestion.of("invest 25,000 in IT and pharma stocks")); assertEquals(plan(10000.0, null, Sector.Finance), WebQuestion.of("invest 10k in bank shares")); assertEquals(plan(10000.0), WebQuestion.of("Can I invest 10k in it for the stock market?"))
        assertEquals(plan(25000.0, without = listOf("INFY")), WebQuestion.of("invest 25,000 without Infosys"))
        // without an amount: only when companies are asked for
        listOf("Which stock should I buy today?", "Suggest some good stocks to buy", "Which stock is best to buy?", "Where should I invest?", "What are the best shares to invest in now?", "Recommend a few stocks", "எந்த பங்கு வாங்கலாம்").forEach { assertEquals(it, plan(null), WebQuestion.of(it)) }
        assertEquals(plan(null, 10.0), WebQuestion.of("Suggest stocks for 10 years"))
    }

    @Test fun otherQuestionsStayWhatTheyAre() {
        listOf(
            "What is investment?", "How do I start investing?", "How to invest in the stock market?", "Explain long term investing", "How much will 25,000 invested at 12% for 10 years grow to?", "I invested 25,000 last year", "Which mutual funds should I invest 5000 in?", "Should I invest 10,000 in gold?", "I want to invest 5000 in a fixed deposit", "Is it good to invest 10 lakhs in real estate?",
            "Write a mail about investing 25,000 in shares", "What is a stock kernel?", "Which file holds the shared memory of 1000 pages?", "I have 25,000 rupees", "How do I share 1000 photos?", "Who invests in startups?", "top gainers today", "What does Buffett say about buying shares?", "Correct this: I want invest 25k", "Is this phone in stock for 25,000?", "I need to buy a phone for 25,000",
        ).forEach { assertFalse(it, WebQuestion.of(it) is Lookup.Plan) }
        assertEquals(Lookup.Share("ITC", listOf(StockFact.Advice)), WebQuestion.of("Should I buy ITC shares now?")); assertFalse(WebQuestion.of("Should I invest 25,000 in ITC?") is Lookup.Plan)
    }

    @Test fun oneQuestionLeadsToTheNext() {
        fun after(vararg before: String, q: String) = WebQuestion.of(q, before.toList())
        val first = "I want to invest 25k"
        assertEquals(plan(1000.0), after(first, q = "And for 1,000 rupees?")); assertEquals(plan(50000.0), after(first, q = "What if I have 50k?")); assertEquals(plan(25000.0, null, Sector.It), after(first, q = "only IT stocks"))
        assertEquals(plan(25000.0, 1.0), after(first, q = "I need it in one year")); assertEquals(plan(25000.0, without = listOf("INFY")), after(first, q = "without Infosys")); assertEquals(plan(1000.0, without = listOf("INFY")), after(first, "without Infosys", q = "and for 1000?"))
        assertEquals(Lookup.Share("ITC", listOf(StockFact.Advice)), after(first, q = "What about ITC?")); assertEquals(Lookup.Share("Infosys", listOf(StockFact.Advice)), after(first, q = "Why not Infosys?"))
        for (q in listOf("Thank you", "What is the weather in Chennai?", "Translate it to Tamil", "Why these companies?", "set a timer for 10 minutes", "What is 25% of 3000?")) assertFalse(q, after(first, q = q) is Lookup.Plan)
        assertFalse(after("What is the time?", q = "and for 1000?") is Lookup.Plan); assertNull(InvestQuestion.followUp("and for 1000?", null))
    }
}
