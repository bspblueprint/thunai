package com.bspblueprint.aihelper.web

import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale
import kotlin.math.roundToInt

/** A part of a list, and how many pass in all. */
internal class Screened(val rows: List<ScreenRow>, val total: Int)

/** A list that the owner saved on Tickertape: its title, and its filters and order as Tickertape wrote them. */
internal class SavedScreen(val title: String, val match: JSONObject, val sortBy: String?, val up: Boolean)

/** Takes from Tickertape's answers what Thunai shows. No network here, so it can be tested. */
internal object TickertapeReader {
    private fun JSONArray?.objects(): List<JSONObject> = if (this == null) emptyList() else (0 until length()).mapNotNull { optJSONObject(it) }
    private fun JSONObject.text(k: String) = if (isNull(k)) "" else optString(k)
    private fun JSONObject.number(k: String): Double? = if (isNull(k)) null else optDouble(k).takeIf { !it.isNaN() }
    /** "Ltd" says nothing, and is read aloud. */
    fun name(symbol: String, long: String): String = Companies.symbol(symbol)?.name ?: long.replace(Regex("\\s+(?:Ltd|Limited)\\.?$"), "").ifEmpty { symbol }

    fun screen(json: String): Screened {
        val o = JSONObject(json)
        val rows = o.optJSONArray("results").objects().mapNotNull { r ->
            val symbol = r.text("ticker").ifEmpty { return@mapNotNull null }; val m = r.optJSONObject("metrics") ?: JSONObject()
            val values = Metric.entries.filter { !it.mine }.mapNotNull { k -> m.number(k.key)?.let { k to it } }.toMap()
            ScreenRow(symbol, name(symbol, r.text("name")), r.text("sid"), values, m.text("subindustry").ifEmpty { null })
        }
        return Screened(rows, o.optJSONObject("stats")?.optInt("count", rows.size) ?: rows.size)
    }

    /** A share's price now, the close before, when it was taken (in milliseconds), and its highest and lowest of 52 weeks. */
    class Quote(val price: Double, val before: Double?, val time: Long, val high: Double?, val low: Double?)

    fun quote(json: String): Quote? {
        val o = JSONObject(json); val q = o.optJSONArray("quotes").objects().firstOrNull() ?: return null
        val price = q.number("price")?.takeIf { it > 0 } ?: return null
        val time = runCatching { java.time.Instant.parse(q.text("date")).toEpochMilli() }.getOrNull() ?: return null
        val year = o.optJSONArray("highLow").objects().firstOrNull()
        return Quote(price, q.number("close")?.takeIf { it > 0 }, time, year?.number("high"), year?.number("low"))
    }

    /** A fund's latest price, and by how many percent it moved in a year. */
    fun etf(json: String): Pair<Double, Double?>? {
        val o = JSONObject(json)
        val ratios = o.optJSONObject("info")?.optJSONObject("ratios") ?: o.optJSONObject("ratios") ?: return null
        return (ratios.number("lastPrice")?.takeIf { it > 0 } ?: return null) to ratios.number("52wpct")
    }

    /** Lines such as "id:ITC|isin:…|nseTicker:ITC|…", as NSE symbol to Tickertape's name. */
    fun ids(text: String): List<Pair<String, String>> = text.lines().mapNotNull { l ->
        val of = l.split('|').associate { it.substringBefore(':').trim() to it.substringAfter(':', "").trim() }
        val id = of["id"].orEmpty(); val symbol = of["nseTicker"].orEmpty()
        if (id.isEmpty() || symbol.isEmpty()) null else symbol to id
    }

    /** All the shares of the watchlists, by Tickertape's names for them. With a [named] list that is there, only its shares. */
    fun watched(json: String, named: String = ""): List<String> {
        val lists = JSONObject(json).optJSONArray("data").objects()
        val some = lists.filter { l -> l.text("title").let { t -> t.isNotEmpty() && named.contains(t, ignoreCase = true) } }.ifEmpty { lists }
        return some.flatMap { l -> l.optJSONArray("constituents").objects().map { it.text("assetId") } }.filter { it.isNotEmpty() }.distinct()
    }

    fun saved(json: String): List<SavedScreen> = JSONArray(json).objects().mapNotNull { o ->
        val q = o.optJSONObject("query") ?: return@mapNotNull null
        SavedScreen(o.text("title").trim().ifEmpty { return@mapNotNull null }, q.optJSONObject("match") ?: JSONObject(), q.text("sortBy").ifEmpty { null }, q.optInt("sortOrder", -1) > 0)
    }

    /** The one of [all] that [words] name, or null when none or several do. */
    fun named(all: List<SavedScreen>, words: String): SavedScreen? {
        val asked = words.lowercase().split(' ').filter { it.isNotEmpty() }
        if (asked.isEmpty()) return all.singleOrNull()
        val hits = all.map { s -> s to asked.count { it in s.title.lowercase() } }.filter { it.second > 0 }
        val best = hits.maxOfOrNull { it.second } ?: return null
        return hits.filter { it.second == best }.singleOrNull()?.first
    }

    /** The scorecard, the checklist and the warnings of one company, a line each. The judgements and their words are Tickertape's. */
    fun analysis(json: String): List<String> {
        val o = JSONObject(json); val out = mutableListOf<String>()
        val cards = o.optJSONArray("scorecard").objects()
        cards.filter { it.text("type") != "redFlag" && !it.optBoolean("locked") }.forEach { c -> c.text("description").takeIf { it.isNotEmpty() }?.let { out += "${c.text("name")}: $it." } }
        val checks = o.optJSONArray("checklists").objects()
        if (checks.isNotEmpty()) {
            val failed = checks.filter { it.text("state") != "checked" }
            out += "Checklist: ${checks.size - failed.size} of ${checks.size} ticked." + if (failed.isEmpty()) "" else " Not ticked: " + failed.joinToString("; ") { it.text("title") + " (" + it.text("description") + ")" } + "."
        }
        val flags = cards.filter { it.text("type") == "redFlag" }.flatMap { it.optJSONArray("elements").objects() }
        if (flags.isNotEmpty()) {
            val bad = flags.filter { it.text("flag") == "Low" }
            out += if (bad.isEmpty()) "Red flags: none of the ${flags.size} that Tickertape checks." else "Red flags: " + bad.joinToString("; ") { it.text("description").ifEmpty { it.text("title") } } + "."
        }
        return out
    }

    fun dividends(json: String): List<String> {
        val o = JSONObject(json)
        fun line(d: JSONObject) = d.number("dividend")?.let { "${TickertapeWords.day(d.text("exDate"))}: ₹${MarketAnswers.number(it, true, 2).removeSuffix(".00")} a share" + d.text("subType").lowercase().let { k -> if (k.isEmpty()) "" else " ($k)" } }
        val next = o.optJSONArray("upcoming").objects().mapNotNull(::line); val past = o.optJSONArray("past").objects().mapNotNull(::line)
        return next.map { "Coming, $it" } + past.take(6)
    }

    fun filings(json: String): List<String> = JSONObject(json).optJSONArray("past").objects().take(5).mapNotNull { a ->
        val what = a.text("subject").ifEmpty { return@mapNotNull null }
        "${TickertapeWords.day(a.text("broadcastTime"))}: $what. ${a.text("description").replace(Regex("\\s+"), " ").take(160)}"
    }

    fun peers(json: String): List<String> = JSONObject(json).optJSONArray("peers").objects().take(6).mapNotNull { p ->
        val symbol = p.text("ticker").ifEmpty { return@mapNotNull null }; val r = p.optJSONObject("ratios") ?: JSONObject()
        val figures = listOfNotNull(r.number("ttmPe")?.let { "P/E ${Metric.Pe.write(it)}" }, r.number("pbr")?.let { "P/B ${Metric.Pb.write(it)}" }, r.number("divDps")?.let { "dividend yield ${Metric.Dividend.write(it)}" })
        "${name(symbol, p.text("name"))} ($symbol): ${figures.joinToString(", ").ifEmpty { "no figures" }}"
    }

    /** The warning lists, with the owner's companies that are on each. */
    fun flags(json: String): String {
        val lists = JSONObject(json).optJSONArray("redflags").objects()
        val on = lists.filter { it.optInt("count") > 0 }
        val checked = lists.joinToString(", ") { it.text("name") }
        if (lists.isEmpty()) return "Tickertape gave no warning lists."
        if (on.isEmpty()) return "Tickertape finds none of your shares on these: $checked. That doesn't cover losses, debts or bad news; ask \u201creview my portfolio\u201d for those."
        return "Tickertape's warnings for your shares:\n" + on.joinToString("\n") { l ->
            val who = l.optJSONArray("constituents").objects().map { c -> c.text("ticker").ifEmpty { c.text("name").ifEmpty { c.text("sid") } } }.filter { it.isNotEmpty() }
            "- ${l.text("name")}: " + (if (who.isEmpty()) "${l.optInt("count")} of your shares" else who.joinToString(", ")) + (l.number("weight")?.let { " (${TickertapeWords.percent(it)} of your money)" } ?: "")
        }
    }

    fun diversification(json: String): String {
        val o = JSONObject(json)
        if (!o.optBoolean("available")) return "Tickertape has no diversification score for your shares."
        val mine = o.number("userDivScore") ?: return "Tickertape has no diversification score for your shares."
        val parts = o.optJSONArray("marketCapComposition").objects().mapNotNull { p -> p.number("userWeight")?.takeIf { it >= 0.5 }?.let { p.text("marketCapLabel").lowercase() to it } }.sortedByDescending { it.second }
        return "Tickertape scores how spread out your shares are at ${mine.roundToInt()}" + (o.number("communityDivScore")?.let { "; its users' score is ${it.roundToInt()}" } ?: "") + ". Higher is more spread out." +
            if (parts.isEmpty()) "" else "\nBy size: " + parts.joinToString(", ") { "${it.first} ${TickertapeWords.percent(it.second)}" } + "."
    }

    fun sectors(json: String): String {
        val parts = JSONObject(json).optJSONArray("breakdown").objects().mapNotNull { p -> p.number("weightPct")?.let { p.text("name") to it } }
        if (parts.isEmpty()) return "Tickertape gave no industries for your shares."
        return "Your money by industry, from Tickertape (shares and, through them, funds):\n" + parts.sortedByDescending { it.second }.joinToString("\n") { "- ${it.first}: ${String.format(Locale.ENGLISH, "%.1f", it.second)}%" }
    }
}
