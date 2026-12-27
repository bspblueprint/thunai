package com.bspblueprint.aihelper

import com.bspblueprint.aihelper.web.Candidate
import com.bspblueprint.aihelper.web.Companies
import com.bspblueprint.aihelper.web.Fundamentals
import com.bspblueprint.aihelper.web.Judged
import com.bspblueprint.aihelper.web.Lookup
import com.bspblueprint.aihelper.web.MarketAnswers
import com.bspblueprint.aihelper.web.PlanAnswers
import com.bspblueprint.aihelper.web.PlanCard
import com.bspblueprint.aihelper.web.Planner
import com.bspblueprint.aihelper.web.Prices
import com.bspblueprint.aihelper.web.Sector
import com.bspblueprint.aihelper.web.StockAnswers
import com.bspblueprint.aihelper.web.StockReader
import com.bspblueprint.aihelper.web.WebQuestion
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.TimeZone

/** "Any other stocks?": the next companies by the same rules, and never those of the last answer. */
class OtherSharesTest {
    private val india = TimeZone.getTimeZone("Asia/Kolkata")
    private val first = listOf("I want to invest 25,000")
    private fun plan(q: String, vararg before: String) = WebQuestion.of(q, before.toList()) as? Lookup.Plan

    @Test fun understandsTheWish() {
        val after = listOf(
            "Any other stocks?", "other stocks", "Suggest some other stocks", "another suggestion", "Give me another suggestion", "something else", "Tell me something else", "What else?", "anything else?", "others", "any others?", "show me different companies", "Can you suggest a different one?", "not these, other ones",
            "I don't want these. Show different companies.", "Always telling one stocks. If I ask for another suggestion, it is not making.", "You are always telling the same stocks", "Why do you always suggest the same shares?", "the same shares again!", "Tell me three more companies", "more options please", "What are the next best options?",
            "Which other company is good?", "one more stock", "vera stock sollu", "வேற பங்கு சொல்லு", "வேறு பங்குகள் இருக்கா?", "வேற ஏதாவது சொல்லு", "இதைத் தவிர வேற என்ன இருக்கு?", "இன்னொரு பரிந்துரை", "எப்பவும் ஒரே ஸ்டாக் தான் சொல்ற, வேற சொல்லு", "மற்ற நிறுவனங்களைச் சொல்லுங்கள்",
        )
        for (q in after) { val l = plan(q, *first.toTypedArray()); assertTrue("$q: $l", l != null && l.other); assertEquals(q, 25000.0, l!!.amount!!, 0.0) }
        // with a trade, an amount, a time, or a company to leave out
        assertEquals(setOf(Sector.It), plan("another IT stock", *first.toTypedArray())!!.sectors); assertEquals(10000.0, plan("other stocks for 10,000 rupees", *first.toTypedArray())!!.amount!!, 0.0)
        assertEquals(listOf("ITC"), plan("Other than ITC, any other suggestions?", *first.toTypedArray())!!.without); assertEquals(10.0, plan("any other shares for 10 years?", *first.toTypedArray())!!.years!!, 0.0)
        // one after the other, and in a new chat
        assertTrue(plan("another suggestion", *first.toTypedArray(), "Any other stocks?")!!.other); assertTrue(plan("something else", *first.toTypedArray(), "other stocks", "another one")!!.other)
        for (q in listOf("Suggest some other stocks", "Give me another stock suggestion", "What other shares are good to buy?", "Suggest different stocks for 10,000 rupees", "வேற ஸ்டாக் சொல்லுங்க")) assertTrue(q, plan(q)?.other == true)
        // a new amount keeps what was left out, and doesn't leave out more
        plan("And for 5,000?", *first.toTypedArray(), "Any other stocks?")!!.let { assertFalse(it.other); assertTrue(it.follows) }
    }

    @Test fun otherWordsStayWhatTheyAre() {
        for (q in listOf("Tell me more about these stocks", "Tell me more about ITC", "Another joke please", "What is another word for share?", "Is the other company better?", "How are other stocks doing today?", "Should I sell my other stocks?", "How do other companies test their kernels?", "What other mutual funds are there?", "Any other news?", "we need two more days"))
            assertFalse("$q: ${plan(q, *first.toTypedArray())}", plan(q, *first.toTypedArray())?.other == true)
        // only right after a plan are they about shares
        for (q in listOf("something else", "another suggestion", "What else?", "Tell me something else", "one more", "வேற ஏதாவது சொல்லு")) { assertFalse(q, plan(q) != null); assertFalse(q, plan(q, *first.toTypedArray(), "Tell me a joke") != null) }
    }

    @Test fun looksAtMoreCompaniesEachTime() {
        for (s in Sector.entries) { assertTrue("$s", s.look(0, false).size <= 3); assertTrue("$s", s.look(1, false).size >= minOf(s.known.size, 6)); assertTrue("$s", s.look(9, false) == s.known); for (x in s.known) assertTrue("$x of $s", Companies.symbol(x) != null) }
        assertEquals("no company in two trades", Sector.entries.sumOf { it.known.size }, Sector.entries.flatMap { it.known }.distinct().size); assertTrue(Sector.entries.sumOf { it.known.size } >= 70)
        assertEquals("the first plan looks at about as many as before", 27, Sector.entries.sumOf { it.look(0, false).size })
    }

    private fun company(symbol: String, sector: Sector, price: Double, pe: Double = 14.0, usual: Double = 24.0, roe: Double = 25.0): Judged {
        val c = Companies.symbol(symbol)!!; val e = price / pe; val years = (2021..2026).associate { "Mar $it" to e }
        val f = Fundamentals(c.name, price, null, null, 100_000.0, null, null, pe, null, 4.0, 1.0, roe + 5, roe, years.mapValues { 1000.0 }, years.mapValues { 100.0 }, years, e, 15.0, 15.0, 15.0, 15.0, roe, null, null, null, 0.1, 40.0, emptyMap(), null, null, false, "Sep 2026", 8.0)
        val daily = Prices(IntArray(200) { 20811 - 199 + it }, DoubleArray(200) { price }); val weekly = Prices(IntArray(260) { 20811 - (259 - it) * 7 }, DoubleArray(260) { usual * e })
        return Planner.judge(Candidate(StockAnswers.Stock(c, StockReader.History(MarketAnswers.Quote(c.name, price, price, "INR", 1798106400000L), daily), weekly, f), sector))
    }
    private val all = listOf(company("INFY", Sector.It, 1000.0), company("SUNPHARMA", Sector.Pharma, 1700.0), company("TCS", Sector.It, 2400.0, 15.0), company("CIPLA", Sector.Pharma, 1500.0, 16.0), company("MARUTI", Sector.Auto, 9000.0, 30.0), company("WIPRO", Sector.It, 200.0, roe = 9.0))
    private fun say(p: Planner.Plan) = PlanAnswers.say(p, india, false, false)
    private fun card(p: Planner.Plan) = PlanCard.fromJson(org.json.JSONObject(PlanAnswers.card(p, india, false, "").toJson().toString()))

    @Test fun leavesOutWhatWasPicked() {
        val one = Planner.plan(plan("I want to invest 25,000")!!, all, false); assertEquals(listOf("INFY", "SUNPHARMA"), card(one).picked)
        // the card in the chat knows what the next wish has to leave out, also after the app was closed
        val l = plan("Any other stocks?", *first.toTypedArray())!!.leaving(card(one)); assertEquals(listOf("INFY", "SUNPHARMA"), l.left); assertEquals(1, l.deep)
        val two = Planner.plan(l, all, false); assertEquals(listOf("TCS", "CIPLA"), card(two).picked)
        val t = say(two); println(t); println(PlanAnswers.sayTamil(two, india, false)); assertTrue(t, t.startsWith("For ₹25,000 today I would also consider ") && "These are others than Infosys and Sun Pharma, which I picked before. They passed the same rules." in t)
        assertTrue("முன்பு சொன்ன Infosys, Sun Pharma இதில் இல்லை" in PlanAnswers.sayTamil(two, india, false)); assertEquals("₹25,000 in other shares", card(two).title)
        // nothing passes any more: that is said, with the price to wait for, and no rule is loosened
        val m = plan("something else", *first.toTypedArray(), "Any other stocks?")!!.leaving(card(two)); assertEquals(listOf("INFY", "SUNPHARMA", "TCS", "CIPLA"), m.left)
        val three = Planner.plan(m, all, false); assertTrue(three.picks.isEmpty()); val s = say(three); println(s); println(PlanAnswers.sayTamil(three, india, false))
        assertTrue(s, s.startsWith("I have no other company to suggest today. I looked at the numbers of 2 more by the same rules, and the good ones cost too much now.")); assertTrue(s, "The nearest is Maruti Suzuki (below about ₹" in s); assertEquals("No other company passes today", card(three).title)
        assertTrue(PlanAnswers.sayTamil(three, india, false).let { "வேறு நிறுவனம் இல்லை" in it && "Maruti Suzuki (சுமார் ₹" in it })
        val none = say(Planner.plan(m, all.filter { it.name == "Wipro" }, false)); assertTrue(none, "none was good enough" in none && "The nearest: Wipro, but its return on equity is only 9%." in none)
        // "and for 5,000?" stays with the second answer, and a new wish begins from the start
        plan("And for 5,000?", *first.toTypedArray(), "Any other stocks?")!!.leaving(card(two)).let { assertEquals(listOf("INFY", "SUNPHARMA"), it.left); assertEquals(5000.0, it.amount!!, 0.0) }
        assertTrue(plan("I want to invest 25,000")!!.leaving(card(two)).left.isEmpty())
        // a card of an older version has names only
        val old = org.json.JSONObject(PlanAnswers.card(one, india, false, "").toJson().toString()).apply { remove("left"); remove("without"); remove("deep"); remove("amount"); getJSONArray("picks").let { a -> (0 until a.length()).forEach { a.getJSONObject(it).remove("symbol") } } }
        assertEquals(listOf("INFY", "SUNPHARMA"), PlanCard.fromJson(old).picked)
    }
}
