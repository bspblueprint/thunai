package com.bspblueprint.aihelper.web

import java.util.Locale
import java.util.TimeZone

/** Two or three companies side by side. Every number is from the companies' figures; the words only say which number is higher or lower. */
object Compare {
    /** By how many percent the price moved in a year, when there is about a year of it. */
    internal fun year(p: Prices?): Double? {
        if (p == null || p.size < 2 || p.days.last() - p.days.first() < 350) return null
        return (p.close.last() / p.close.first() - 1) * 100
    }

    /** One row of the table. [better] names who is ahead on it: with [low], the lowest number. */
    private class Line(val title: String, val values: List<Double?>, val write: (Double) -> String, val better: String? = null, val low: Boolean = false, /** Zero or less means nothing, as a P/E after a loss. */ val aboveZero: Boolean = false) {
        fun best(): Int? {
            val known = values.mapIndexedNotNull { i, v -> v?.takeIf { !aboveZero || it > 0 }?.let { i to it } }
            if (known.size < values.size) return null
            val top = if (low) known.minOf { it.second } else known.maxOf { it.second }
            return known.singleOrNull { write(it.second) == write(top) }?.first
        }
    }

    fun of(stocks: List<StockAnswers.Stock>, zone: TimeZone, clock24: Boolean): Pair<String, TableCard> {
        fun of(f: (Fundamentals) -> Double?) = stocks.map { it.numbers?.let(f) }
        val debt = stocks.map { s -> s.numbers?.takeIf { !it.lender }?.debtToEquity }
        val lines = listOf(
            Line("Price", stocks.map { it.price }, Metric.Price::write),
            Line("Market cap", of { it.cap }, Metric.Cap::write),
            Line("P/E", of { it.pe }, Metric.Pe::write, "the lower P/E", low = true, aboveZero = true),
            Line("Usual P/E, 5 years", stocks.map { it.usualPe }, Metric.Pe::write),
            Line("P/B", of { it.pb }, Metric.Pb::write, "the lower P/B", low = true, aboveZero = true),
            Line("Return on equity", of { it.roe }, Metric.Roe::write, "the higher return on equity"),
            Line("Return on capital", of { it.roce }, Metric.Roce::write, "the higher return on capital"),
            Line("Debt to equity", debt, Metric.Debt::write, "less debt", low = true),
            Line("Dividend yield", of { it.dividend }, Metric.Dividend::write, "the higher dividend yield"),
            Line("Sales growth a year, 5 years", of { it.sales5 }, Metric.SalesGrowth::write, "faster sales growth"),
            Line("Profit growth a year, 5 years", of { it.profit5 }, Metric.ProfitGrowth::write, "faster profit growth"),
            Line("Price change, 1 year", stocks.map { year(it.history?.prices) }, Metric.Return1Y::write, "the better 1 year price change"),
            Line("Promoter shares pledged", of { it.pledged }, Metric.Pledge::write),
        ).filter { l -> l.values.any { it != null } }

        val names = stocks.map { it.name }
        val rows = lines.map { l -> listOf(l.title) + l.values.map { v -> v?.takeIf { !l.aboveZero || it > 0 }?.let(l.write) ?: "–" } }.toMutableList()
        val checks = stocks.map { StockAnswers.checks(it) }
        if (checks.all { it.isNotEmpty() }) rows += listOf("Checks passed") + checks.map { c -> "${c.count { it.first }} of ${c.size}" }

        val wins = lines.mapNotNull { l -> l.better?.let { words -> l.best()?.let { it to words } } }
        fun list(l: List<String>) = if (l.size < 2) l.joinToString() else l.dropLast(1).joinToString(", ") + " and " + l.last()
        val said = names.indices.mapNotNull { i -> wins.filter { it.first == i }.map { it.second }.takeIf { it.isNotEmpty() }?.let { "${names[i]} has ${list(it)}." } }
        val taken = stocks.mapNotNull { it.quote?.time }.maxOrNull()
        val text = listOfNotNull(
            "${list(names)}, side by side.",
            said.joinToString(" ").ifEmpty { "I couldn't get enough of their numbers to say which is ahead on what." },
            taken?.let { "Prices of ${MarketAnswers.taken(it, zone, clock24)}." },
            "These are figures, not advice.",
        ).joinToString(" ")
        val from = stocks.flatMap { listOf(it.priceFrom.takeIf { _ -> it.price != null }) + it.numbersFrom.split(" and ").filter { _ -> it.numbers != null } }.filterNotNull().filter { it.isNotEmpty() }.distinct()
        return text to TableCard(listOf("Figure") + names, rows, "From " + from.joinToString(", "), listOf(1.3f) + names.map { 1f }, figures = true)
    }

    /** "ITC and its peers": Tickertape's figures for a company and those of its trade, as a table and in a sentence. */
    fun peers(json: String): Pair<String, TableCard>? {
        val all = TickertapeReader.peerRows(json)
        if (all.isEmpty()) return null
        fun write(m: Metric, v: Double?) = v?.takeIf { !m.aboveZero || it > 0 }?.let(m::write) ?: "–"
        val rows = all.map { listOf(it.name, write(Metric.Pe, it.pe), write(Metric.Pb, it.pb), write(Metric.Dividend, it.dividend)) }
        fun lowest(f: (TickertapeReader.Peer) -> Double?) = all.filter { (f(it) ?: 0.0) > 0 }.minByOrNull { f(it)!! }
        val said = listOfNotNull(
            lowest { it.pe }?.let { "The lowest P/E is ${it.name}'s, ${Metric.Pe.write(it.pe!!)}." },
            all.filter { (it.dividend ?: 0.0) > 0 }.maxByOrNull { it.dividend!! }?.let { "The highest dividend yield is ${it.name}'s, ${Metric.Dividend.write(it.dividend!!)}." },
        )
        return said.joinToString(" ") to TableCard(listOf("Company", "P/E", "P/B", "Dividend yield"), rows, "From Tickertape", listOf(1.8f, 1f, 1f, 1f), figures = true)
    }
}
