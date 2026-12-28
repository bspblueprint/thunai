package com.bspblueprint.aihelper.web

import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale
import kotlin.math.abs

/**
 * The questions that Tickertape's own app asks about a portfolio: what it may become, which shares lag, and how much sits in few of them. All sums are done here,
 * from what Tickertape gave, so it can be tested without a network; no model has a say.
 */
internal object Insights {
    private fun JSONArray?.objects(): List<JSONObject> = if (this == null) emptyList() else (0 until length()).mapNotNull { optJSONObject(it) }
    /** Tickertape writes "NA" where it has no number. */
    private fun JSONObject.number(k: String): Double? = if (isNull(k)) null else optDouble(k).takeIf { !it.isNaN() }
    private fun name(o: JSONObject) = TickertapeReader.name(o.optString("ticker"), o.optString("name"))
    private fun rupees(v: Double) = "₹" + MarketAnswers.number(v, true, 0)
    private fun change(v: Double) = (if (v > 0.05) "+" else "") + String.format(Locale.ENGLISH, "%.1f%%", v)
    private fun part(v: Double) = String.format(Locale.ENGLISH, "%.1f%%", v)
    private fun list(l: List<String>) = if (l.size < 2) l.joinToString() else l.dropLast(1).joinToString(", ") + " and " + l.last()
    private const val NONE = "Tickertape gave nothing about your shares for that."

    fun forecast(json: String): Pair<String, TableCard?> {
        val o = JSONObject(json)
        class One(val name: String, val now: Double, val then: Double) { val up get() = (then / now - 1) * 100 }
        val all = o.optJSONObject("constituents")?.optJSONArray("securities").objects().mapNotNull { s ->
            val now = s.number("currentValue")?.takeIf { it > 0 } ?: return@mapNotNull null; val then = s.number("forecastedValue") ?: return@mapNotNull null
            One(name(s), now, then)
        }.sortedByDescending { it.up }
        if (!o.optBoolean("forecastAvailable", true) || all.isEmpty()) return "Tickertape has no forecast for your shares just now." to null
        val now = all.sumOf { it.now }; val then = all.sumOf { it.then }; val total = (then / now - 1) * 100
        val of = o.number("totalStocksCount")?.toInt()?.takeIf { it >= all.size }
        val weight = o.number("availableStockForecastsWeight")
        val up = all.filter { it.up > 0 }.take(3); val down = all.filter { it.up < 0 }.reversed().take(3)
        val text = listOfNotNull(
            "Tickertape's forecast, for ${if (of == null) "${all.size} of your holdings" else "${all.size} of your $of holdings"}${weight?.let { " (${part(it)} of your money)" } ?: ""}: ${rupees(now)} today, ${rupees(then)} forecast, ${change(total)}.",
            up.takeIf { it.isNotEmpty() }?.let { "Most room up: ${list(it.map { a -> "${a.name} ${change(a.up)}" })}." },
            down.takeIf { it.isNotEmpty() }?.let { "Forecast below today's value: ${list(it.map { a -> "${a.name} ${change(a.up)}" })}." },
            "A forecast is often wrong, and this is not advice.",
        ).joinToString(" ")
        val rows = all.map { listOf(it.name, rupees(it.now), rupees(it.then), change(it.up)) } + listOf(listOf("All of these", rupees(now), rupees(then), change(total)))
        return text to TableCard(listOf("Company", "Today", "Forecast", "Change"), rows, "From Tickertape", listOf(1.6f, 1.1f, 1.1f, 0.9f), figures = true, total = true)
    }

    /** One share that is owned: its gain since it was bought, and Tickertape's name for it. */
    class Gain(val id: String, val symbol: String, val name: String, val percent: Double)

    fun gains(json: String): List<Gain> = JSONObject(json).optJSONArray("securities").objects().mapNotNull { s ->
        val symbol = s.optString("ticker").ifEmpty { return@mapNotNull null }
        Gain(s.optString("sid"), symbol, name(s), s.number("returnPct") ?: return@mapNotNull null)
    }

    /**
     * The shares that are below what was paid, or did worse than the NIFTY 50 over the last year. [year] is the price change of a year by symbol, and [market] that of the
     * NIFTY 50; without it, a fall over the year counts.
     */
    fun lagging(all: List<Gain>, year: Map<String, Double>, market: Double?): Pair<String, TableCard?> {
        if (all.isEmpty()) return NONE to null
        val line = market ?: 0.0
        val under = all.filter { it.percent < 0 }.sortedBy { it.percent }
        val behind = all.filter { it.percent >= 0 && (year[it.symbol] ?: line) < line }.sortedBy { year.getValue(it.symbol) }
        val against = if (market != null) "did worse than the NIFTY 50 (${change(market)}) over the last year" else "fell over the last year"
        if (under.isEmpty() && behind.isEmpty()) return "None of your ${all.size} holdings is below what you paid, and none $against." to null
        val text = listOfNotNull(
            if (under.isEmpty()) "None of your holdings is below what you paid." else "Below what you paid, ${under.size} of ${all.size}: ${list(under.map { "${it.name} ${change(it.percent)}" })}.",
            behind.takeIf { it.isNotEmpty() }?.let { "Up for you, but ${it.size} $against: ${list(it.map { g -> "${g.name} ${change(year.getValue(g.symbol))}" })}." },
            "That is a reason to look, not to sell; this is not advice.",
        ).joinToString(" ")
        val rows = (under + behind).map { listOf(it.name, change(it.percent), year[it.symbol]?.let(::change) ?: "–") }
        return text to TableCard(listOf("Company", "Since you bought", "1 year"), rows, "From Tickertape" + if (market != null) ", NIFTY 50 from Yahoo Finance" else "", listOf(1.8f, 1.1f, 1f), figures = true)
    }

    fun concentration(json: String): Pair<String, TableCard?> {
        val o = JSONObject(json)
        class One(val name: String, val value: Double, val weight: Double)
        val all = o.optJSONArray("securities").objects().mapNotNull { s -> One(name(s), s.number("currentValue") ?: return@mapNotNull null, s.number("weight")?.takeIf { it > 0 } ?: return@mapNotNull null) }.sortedByDescending { it.weight }
        if (all.isEmpty()) return NONE to null
        fun top(n: Int) = all.take(n).sumOf { it.weight }
        // as many equal parts as would be just as uneven
        val even = 10_000 / all.sumOf { it.weight * it.weight }
        val trades = o.optJSONArray("bySector").objects().mapNotNull { s -> s.number("sharePct")?.let { s.optString("name") to it } }.filter { it.first != "ETF" }.sortedByDescending { it.second }
        val over = all.filter { it.weight > Shares.ONE }.map { it.name } + trades.filter { it.second > Shares.TRADE }.map { it.first }
        val text = listOfNotNull(
            "Your biggest holding is ${all[0].name}, ${part(all[0].weight)} of your money.",
            if (all.size > 5) "The biggest 3 are ${part(top(3))} and the biggest 5 ${part(top(5))}, of ${all.size} holdings. That is about as spread out as ${Math.round(even)} holdings of equal size." else null,
            trades.take(3).takeIf { it.isNotEmpty() }?.let { "By industry: ${list(it.map { t -> "${t.first} ${part(t.second)}" })}." },
            if (over.isEmpty()) "No one company is over ${Shares.ONE.toInt()}% and no industry over ${Shares.TRADE.toInt()}%, which are Thunai's own limits."
            else "Over Thunai's own limits of ${Shares.ONE.toInt()}% for one company and ${Shares.TRADE.toInt()}% for one industry: ${list(over)}.",
        ).joinToString(" ")
        val shown = if (all.size > 12) all.take(10) else all
        val rest = all.drop(shown.size)
        val rows = shown.map { listOf(it.name, rupees(it.value), part(it.weight)) } + if (rest.isEmpty()) emptyList() else listOf(listOf("${rest.size} others", rupees(rest.sumOf { it.value }), part(rest.sumOf { it.weight })))
        return text to TableCard(listOf("Company", "Value today", "Part of your money"), rows, "From Tickertape", listOf(1.8f, 1.1f, 1f), figures = true)
    }
}
