package com.bspblueprint.aihelper.web

import java.util.Locale

/** One share of a list, with its figures. A figure that isn't known isn't in [values]. */
internal class ScreenRow(val symbol: String, val name: String, val id: String, val values: Map<Metric, Double>, /** Tickertape's name for its trade. */ val trade: String? = null) {
    fun with(more: Map<Metric, Double>) = ScreenRow(symbol, name, id, values + more, trade)
}

/** What one trade's filter gave: the companies that pass, or else the one that comes [nearest]. */
internal class RuleResult(val trade: String, val condition: Condition, val passing: Screened, val nearest: ScreenRow?)

/** When nothing passes: the companies that pass everything but [condition], and come closest to it. */
internal class Near(val condition: Condition, val rows: List<ScreenRow>)

/** Filters, sorts and words lists of shares. All sums are done here, so it can be tested without a network. */
internal object ScreenAnswers {
    /** A table of the trades that rules were given for: who passes, and where nobody does, who comes nearest. */
    fun ruled(l: Screen, got: List<RuleResult>): Pair<String, TableCard> {
        fun trade(title: String) = title.replaceFirstChar { it.uppercase() }
        fun figure(c: Condition, row: ScreenRow) = row.values[c.metric]?.let { "${c.metric.title} ${c.metric.write(it)}" } ?: "–"
        fun price(row: ScreenRow) = row.values[Metric.Price]?.let(Metric.Price::write) ?: "–"
        val rows = got.flatMap { g ->
            g.passing.rows.map { listOf(trade(g.trade), "✓ ${it.name}", figure(g.condition, it), price(it)) }.ifEmpty {
                listOf(g.nearest?.let { listOf(trade(g.trade), "✗ ${it.name}", figure(g.condition, it), price(it)) } ?: listOf(trade(g.trade), "No company in this list", "–", "–"))
            }
        }
        val passing = got.flatMap { g -> g.passing.rows.map { "${it.name} (${trade(g.trade)}, ${figure(g.condition, it)})" } }
        val without = got.filter { it.passing.rows.isEmpty() }.map { trade(it.trade) }
        val more = got.filter { it.passing.total > it.passing.rows.size }.map { "${trade(it.trade)} has ${it.passing.total}, and the table shows ${it.passing.rows.size}." }
        val text = listOfNotNull(
            "${l.listName}, ${l.said().joinToString("; ")}.",
            if (passing.isEmpty()) "No company passes." else "${if (passing.size == 1) "One passes" else "${passing.size} pass"}: ${passing.joinToString(", ")}.",
            without.takeIf { it.isNotEmpty() }?.let { "None passes in ${if (it.size == 1) it[0] else it.dropLast(1).joinToString(", ") + " and " + it.last()}; ✗ in the table marks who comes nearest there." },
            more.joinToString(" ").ifEmpty { null },
            "These are Tickertape's figures, not advice.",
        ).joinToString(" ")
        return text to TableCard(listOf("Sector", "Company", "Figure", "Price"), rows, "From Tickertape", listOf(1.1f, 1.7f, 1.1f, 1.1f))
    }

    /** The owner's shares with what only the phone knows: the gain since they were bought, what they are worth today, and their part of all of it. */
    fun own(rows: List<ScreenRow>, mine: List<Owned>): List<ScreenRow> {
        val owned = mine.associateBy { it.company.symbol }
        val value = rows.associate { r -> r.symbol to owned[r.symbol]?.let { o -> r.values[Metric.Price]?.let { it * o.shares } } }
        val total = value.values.sumOf { it ?: 0.0 }
        return rows.map { r ->
            val more = mutableMapOf<Metric, Double>(); val o = owned[r.symbol]; val price = r.values[Metric.Price]; val v = value[r.symbol]
            if (o?.paid != null && price != null) more[Metric.Gain] = (price - o.paid) / o.paid * 100
            if (v != null) { more[Metric.Value] = v; if (total > 0) more[Metric.Weight] = v / total * 100 }
            r.with(more)
        }
    }

    /** Those of [rows] that pass what was asked, in its order. A share without the figure that a condition or the order needs isn't in it. */
    fun pick(s: Screen, rows: List<ScreenRow>): List<ScreenRow> {
        val trades = s.trades.flatMap { t -> t.trades.map { it.second.lowercase() } }.toSet()
        val passing = rows.filter { r ->
            (trades.isEmpty() || r.trade?.lowercase() in trades) &&
                (s.cap == null || r.values[Metric.Cap]?.let { c -> (s.cap.min == null || c >= s.cap.min) && (s.cap.max == null || c < s.cap.max) } == true) &&
                s.conditions.all { c -> r.values[c.metric]?.let { v -> (c.min == null || v > c.min) && (c.max == null || v < c.max) } == true } &&
                s.counts(r.values[s.by])
        }
        return passing.sortedBy { r -> r.values.getValue(s.by).let { if (s.up) it else -it } }
    }

    /** For each side of a condition on which a company can miss it: the condition that those meet, and whether the lowest of them is the closest. */
    fun misses(c: Condition): List<Pair<Condition, Boolean>> = listOfNotNull(c.max?.let { Condition(c.metric, min = it) to true }, c.min?.let { Condition(c.metric, max = it) to false })

    private const val CLOSEST = 3
    private fun distance(c: Condition, v: Double) = maxOf((c.min ?: v) - v, v - (c.max ?: v), 0.0)
    /** The closest [rows] to [c], from either side. */
    fun nearest(c: Condition, rows: List<ScreenRow>): Near = Near(c, rows.filter { it.values[c.metric] != null }.distinctBy { it.symbol }.sortedBy { distance(c, it.values.getValue(c.metric)) }.take(CLOSEST))

    /** The closest of [rows] when none passes [s]: first those that miss one filter only, else by the first filter alone. */
    fun closest(s: Screen, rows: List<ScreenRow>): List<Near> {
        fun near(c: Condition, others: List<Condition>): Near {
            val pool = pick(s.copy(conditions = others, sort = c.metric, page = 0), rows)
            return nearest(c, pool.filter { r -> r.values[c.metric]?.let { v -> (c.min != null && v <= c.min) || (c.max != null && v >= c.max) } == true })
        }
        return s.conditions.map { c -> near(c, s.conditions - c) }.filter { it.rows.isNotEmpty() }
            .ifEmpty { listOfNotNull(s.conditions.firstOrNull()?.let { near(it, emptyList()) }?.takeIf { it.rows.isNotEmpty() }) }
    }

    /** The answer when nothing passes and there is something close. */
    fun none(s: Screen, near: List<Near>): Pair<String, String> {
        val of = if (s.source != Source.Market) "" else " in ${where(s)}"
        val head = "${title(s)}: nothing$of passes."
        var n = 0
        val groups = near.flatMap { g ->
            val only = if (near.size > 1) ", with the other filters met" else ""
            listOf("Closest on ${g.condition.metric.title}$only:") + g.rows.map { r ->
                val shown = listOf(g.condition.metric, Metric.Price).distinct()
                "${++n}. ${r.name} (${r.symbol}): ${line(r, shown)}"
            }
        }
        val wider = "\u201cfrom all stocks\u201d to look beyond the ${s.universe ?: Screen.USUAL}".takeIf { s.source == Source.Market && s.universe != "" }
        val hint = "${if (wider != null) "Say $wider, or ease a number" else "Ease one of the numbers and ask again"}. These are Tickertape's figures, not advice."
        val first = near.first().let { g -> "Closest is ${g.rows[0].name}, with ${g.condition.metric.title} ${g.condition.metric.write(g.rows[0].values.getValue(g.condition.metric))}." }
        return (listOf(head) + groups + hint).joinToString("\n") to "$head $first"
    }

    private fun where(s: Screen) = if (s.universe == null) "the Nifty 500" else if (s.universe == "") "all listed companies above ₹500 crore" else s.universe

    /** The same list as a table, when one was asked for. */
    fun table(s: Screen, rows: List<ScreenRow>, also: List<Metric> = emptyList()): TableCard? {
        if (!s.table || rows.isEmpty()) return null
        val shown = shown(s, also)
        val first = s.page * s.count + 1
        return TableCard(
            listOf("Company") + shown.map { it.title.replaceFirstChar(Char::uppercase) },
            rows.mapIndexed { i, r -> listOf("${first + i}. ${r.name}") + shown.map { m -> r.values[m]?.let(m::write) ?: "–" } },
            "From Tickertape", listOf(1.8f) + shown.map { 1f }, figures = true,
        )
    }

    private fun order(s: Screen): String {
        val words = when (s.by) { Metric.Cap -> if (s.up) "smallest" to "smallest first" else "biggest" to "biggest first"; else -> null }
        return words?.second ?: "by ${s.by.title}, ${if (s.up) "lowest" else "highest"} first"
    }

    /** The figures that are shown for each share: the one that it is sorted by first. */
    private fun shown(s: Screen, also: List<Metric>): List<Metric> = (listOf(s.by) + s.conditions.map { it.metric } + also + (if (s.source == Source.Mine) listOf(Metric.Gain, Metric.Price) else listOf(Metric.Price))).distinct().take(4)

    private fun line(r: ScreenRow, shown: List<Metric>) = shown.mapNotNull { m -> r.values[m]?.let { "${m.title} ${m.write(it)}" } }.joinToString(", ")

    /** What the list is of, in a few words. */
    fun title(s: Screen, saved: String? = null): String {
        val whose = when (s.source) { Source.Mine -> "Your shares"; Source.Watchlist -> "Your watchlist"; Source.Saved -> "Your screen \u201c${saved.orEmpty()}\u201d"; Source.Market -> null }
        val filters = s.said().joinToString(", ")
        return listOfNotNull(whose, filters.ifEmpty { null }).joinToString(": ").ifEmpty { "Shares" }.replaceFirstChar { it.uppercase() }
    }

    /** The answer to a list, and the shorter words that are said aloud. [rows] are those of this page only, and [total] how many pass in all. */
    fun say(s: Screen, rows: List<ScreenRow>, total: Int, saved: String? = null, note: String? = null, also: List<Metric> = emptyList()): Pair<String, String> {
        val title = title(s, saved)
        val of = when (s.source) { Source.Market -> " in ${where(s)}"; else -> "" }
        if (rows.isEmpty()) {
            val none = if (total > 0) "That was all $total of them." else "$title: nothing$of passes. " + if (s.conditions.isNotEmpty()) "Ease one of the numbers and ask again." else "Ask for another trade or size."
            return listOfNotNull(none, note).joinToString("\n") to none
        }
        val first = s.page * s.count + 1; val last = first + rows.size - 1
        val how = if (total <= rows.size) "${rows.size}$of" else "${if (first == 1) "${rows.size}" else "$first to $last"} of $total$of"
        val shown = shown(s, also)
        val list = rows.mapIndexed { i, r -> "${first + i}. ${r.name} (${r.symbol}): ${line(r, shown)}" }
        val hints = listOfNotNull("\u201cshow more\u201d".takeIf { last < total }, "\u201csort by ${if (s.by == Metric.Roe) "P/E" else "ROE"}\u201d", "\u201cexplain the first one\u201d")
        val hint = "Say ${hints.dropLast(1).joinToString(", ")} or ${hints.last()}. These are Tickertape's figures, not advice."
        val text = (listOf("$title, ${order(s)} ($how):") + list + listOfNotNull(note, hint)).joinToString("\n")
        val spoken = "$title, ${order(s)}. " + rows.take(3).joinToString(" ") { r -> "${r.name}: ${line(r, shown.take(2))}." } + if (rows.size > 3) " The rest are on the screen." else ""
        return text to spoken
    }

    /** "Explain the first one" after a list: the company that stands there. */
    private val pointed = Regex("^(?:(?:please|and|ok|okay|now|thunai) )*(?:explain|analy[sz]e|details? (?:of|about|on|for)|tell me (?:more )?about|more (?:about|on)|what about|why(?: is)?|open|check) (?:the )?(?:(first|second|third|fourth|fifth|sixth|seventh|eighth|ninth|tenth|top|last)(?: one| stock| share| company)?|(?:number|no\\.?) ?(\\d{1,2})|(\\d{1,2})(?:st|nd|rd|th)(?: one| stock| share| company)?)(?: (?:there|please|on the list))?$", RegexOption.IGNORE_CASE)
    private val row = Regex("^(\\d{1,2})\\. (.+) \\(([A-Z0-9&.-]{1,20})\\): ", RegexOption.MULTILINE)
    private val places = listOf("first", "second", "third", "fourth", "fifth", "sixth", "seventh", "eighth", "ninth", "tenth")

    fun pointedAt(question: String, lastAnswer: String?): Look? {
        val m = pointed.find(question.trim().trimEnd('?', '.', '!', ' ')) ?: return null
        val rows = row.findAll(lastAnswer ?: return null).toList().ifEmpty { return null }
        val (word, number, nth) = m.destructured
        val at = when (word.lowercase()) { "top" -> rows.first(); "last" -> rows.last(); "" -> rows.firstOrNull { it.groupValues[1] == number.ifEmpty { nth } }; else -> rows.getOrNull(places.indexOf(word.lowercase())) } ?: return null
        return Look(at.groupValues[3], at.groupValues[2])
    }

    // ---------------- one company ----------------

    /** The figures of [r] that say most, in a line or two. */
    fun figures(r: ScreenRow, industryPe: Double?): String {
        val v = r.values
        val all = listOfNotNull(
            v[Metric.Price]?.let { "Price ${Metric.Price.write(it)}" }, v[Metric.Cap]?.let { "market cap ${Metric.Cap.write(it)}" },
            v[Metric.Pe]?.takeIf { it > 0 }?.let { "P/E ${Metric.Pe.write(it)}" + (industryPe?.takeIf { p -> p > 0 }?.let { p -> " (its industry ${Metric.Pe.write(p)})" } ?: "") },
        ) + listOf(Metric.Pb, Metric.Roe, Metric.Roce, Metric.Debt, Metric.Dividend, Metric.SalesGrowth, Metric.ProfitGrowth, Metric.Return1Y, Metric.Promoter, Metric.Pledge, Metric.Upside, Metric.Analysts).mapNotNull { m -> v[m]?.let { "${m.title} ${m.write(it)}" } }
        return all.joinToString(", ") + "."
    }
}

/** What can be asked about one company beyond its price and its numbers. */
internal enum class Detail(val title: String) { Overview("overview"), Dividends("dividends"), Peers("peers"), Filings("exchange filings") }

/** One company, as Tickertape sees it: its figures, scorecard, checklist and warnings, or its dividends, peers or filings. */
internal data class Look(val symbol: String, val name: String, val detail: Detail = Detail.Overview) : Lookup { override val words get() = name }

/** Something that Tickertape knows about the owner's account. */
internal enum class Account { Flags, Diversification, Sectors, Screens, Forecast, Lagging, Concentration }
internal data class Yours(val what: Account) : Lookup {
    override val words get() = if (what == Account.Lagging) "the request for your returns, and Tickertape's own names for your shares" else
        "nothing but the request for your ${when (what) { Account.Flags -> "warnings"; Account.Diversification -> "diversification score"; Account.Sectors -> "industries"; Account.Screens -> "saved screens"; Account.Forecast -> "forecast"; else -> "shares and their sizes" }}"
}

/** Understands questions that only Tickertape answers: "scorecard of ITC", "peers of Infosys", "how diversified is my portfolio". */
internal object TickertapeQuestion {
    private fun r(p: String) = Regex(p, RegexOption.IGNORE_CASE)
    private val dividends = r("\\bdividend (?:history|record|payments?|dates?)\\b|\\b(?:past|last|upcoming|next) dividends?\\b|\\bex[- ]?(?:dividend )?date\\b")
    private val peers = r("\\bpeers?\\b|\\bcompetitors?\\b|\\bcompare\\b.*\\bwith (?:its |the )?(?:industry|sector)\\b")
    private val filings = r("\\b(?:announcements?|filings?|corporate (?:actions?|news))\\b")
    private val overview = r("\\bscore ?card\\b|\\bred ?flags?\\b|\\bcheck ?list\\b|\\bwarning lists?\\b|\\b(?:asm|gsm)\\b|\\btickertape\\b")

    private val mine = r("\\b(?:my|our) (?:[\\p{L}-]+ ){0,2}(?:stocks|shares|holdings|portfolio)\\b|\\b(?:stocks|shares) i (?:own|hold|have)\\b|\\bhow (?:diversified|concentrated) am i\\b")
    private val forecast = r("\\bforecast(?:ed)?\\b|\\b(?:expected|projected) (?:returns?|value)\\b")
    private val lagging = r("\\bunder[- ]?perform\\w*|\\blagg?(?:ing|ards?)\\b")
    private val concentrated = r("\\bconcentrat(?:ed|ion)\\b|\\btoo much (?:money )?in (?:one|a few)\\b")
    private val flags = r("\\bred ?flags?\\b|\\b(?:asm|gsm)\\b|\\bwarning lists?\\b|\\bsurveillance\\b")
    private val spread = r("\\bdiversification score\\b|\\bhow diversified\\b|\\bhow (?:well )?spread\\b")
    private val sectors = r("\\bsectors?(?:[- ]wise)? (?:split|exposure|allocation|break ?down|mix)\\b|\\b(?:split|exposure|allocation|break ?down)\\b.*\\bsectors?\\b|\\b(?:which|what) sectors?\\b")
    private val screens = r("^(?:(?:please )?(?:show|list|what are|which are)(?: me)? )?(?:my )?(?:saved |tickertape )(?:stock )?screen(?:er)?s?$|^(?:(?:please )?(?:show|list)(?: me)? )?my (?:stock )?screeners?$")

    /** Those are about a reminder, a note or an app, whatever else is in them. */
    private val elsewhere = r("\\b(?:remind|remember|alarm|timer)\\b|^(?:please )?(?:open|note|save|set|launch|add)\\b")

    fun of(question: String): Lookup? {
        val q = question.trim().trimEnd('?', '.', '!', ' ')
        if (q.length !in 6..120 || '\n' in q || "://" in q || elsewhere.containsMatchIn(q)) return null
        if (screens.matches(q)) return Yours(Account.Screens)
        val named = Companies.inside(q).filter { m -> m.of.none { it.index } }
        if (named.isEmpty()) {
            if (!mine.containsMatchIn(q)) return null
            return when {
                flags.containsMatchIn(q) -> Yours(Account.Flags); forecast.containsMatchIn(q) -> Yours(Account.Forecast); lagging.containsMatchIn(q) -> Yours(Account.Lagging)
                concentrated.containsMatchIn(q) -> Yours(Account.Concentration); spread.containsMatchIn(q) -> Yours(Account.Diversification); sectors.containsMatchIn(q) -> Yours(Account.Sectors); else -> null
            }
        }
        // one company at a time; "Tata Motors" is two on the exchange, and the first is taken
        if (named.size != 1) return null
        val detail = when { dividends.containsMatchIn(q) -> Detail.Dividends; peers.containsMatchIn(q) -> Detail.Peers; filings.containsMatchIn(q) -> Detail.Filings; overview.containsMatchIn(q) -> Detail.Overview; else -> return null }
        return Look(named[0].of[0].symbol, named[0].of[0].name, detail)
    }
}

/** Tickertape's answers about one company or the owner's account, in words. */
internal object TickertapeWords {
    private val months = listOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")
    /** "2026-05-27T00:00:00.000Z" as "27 May 2026". */
    fun day(iso: String): String = Regex("^(\\d{4})-(\\d{2})-(\\d{2})").find(iso)?.destructured?.let { (y, m, d) -> "${d.toInt()} ${months[m.toInt() - 1]} $y" } ?: iso
    fun percent(v: Double) = String.format(Locale.ENGLISH, "%.0f%%", v)
}
