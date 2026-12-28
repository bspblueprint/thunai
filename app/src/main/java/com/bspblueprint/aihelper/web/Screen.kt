package com.bspblueprint.aihelper.web

import java.util.Locale
import kotlin.math.abs

/** How a figure is written. */
internal enum class Kind { Rupees, Crore, Percent, Change, Ratio, Number }

/**
 * A figure that shares can be filtered and sorted by. [key] is Tickertape's name for it; a key that starts with "own." is worked out on the phone, from what was paid and how many there are.
 * [words] are the ways to say it. With [lowIsBest], "best" means the lowest. With [aboveZero], a figure of zero or less means nothing, as a P/E ratio after a loss.
 */
internal enum class Metric(val key: String, val title: String, val kind: Kind, words: String, val lowIsBest: Boolean = false, val aboveZero: Boolean = false) {
    // the order matters: the longer words come first, so that "sales growth" isn't "sales"
    Gain("own.gain", "gain since you bought", Kind.Change, "(?:gains?|profits?|loss(?:es)?|returns?) since (?:i )?(?:bought|buying|purchase)|total (?:gain|profit|loss|return)"),
    Value("own.value", "value today", Kind.Rupees, "current value|value today|invested value|holding value"),
    Weight("own.weight", "part of your money", Kind.Percent, "weight(?:age)?|allocation|part of my money|share of my money"),
    Upside("upside", "analysts' target above the price", Kind.Change, "(?:analysts?'? )?(?:target price )?upside|target upside|analyst(?:s'?|'s)? target"),
    Analysts("breco", "analysts who say buy", Kind.Percent, "analysts?'? (?:ratings?|buy|recommendations?|favou?rites?)|buy ratings?"),
    BelowHigh("52whd", "below its 52-week high", Kind.Percent, "(?:below|from|off|away from) (?:the |its )?(?:52[- ]?weeks?|year(?:ly)?) high", lowIsBest = true),
    AboveLow("52wld", "above its 52-week low", Kind.Percent, "(?:above|from|off) (?:the |its )?(?:52[- ]?weeks?|year(?:ly)?) low", lowIsBest = true),
    Return5Y("5yCagrPct", "return a year over 5 years", Kind.Change, "(?:5|five)[- ]?(?:year|yr)s? (?:price )?(?:returns?|cagr|performance|gains?)|(?:returns?|cagr|performance) (?:in|over|of) (?:the )?(?:last |past )?(?:5|five) years"),
    Return1Y("52wpct", "1 year return", Kind.Change, "(?:1|one)[- ]?(?:year|yr) (?:price )?(?:returns?|performance|gains?|change)|yearly (?:returns?|performance)|annual returns?|(?:returns?|performance) (?:in|over|of) (?:the )?(?:last |past )?(?:(?:1|one) )?year"),
    Return6M("26wpct", "6 month return", Kind.Change, "(?:6|six)[- ]?months? (?:price )?(?:returns?|performance|gains?|change)|(?:returns?|performance) (?:in|over|of) (?:the )?(?:last |past )?(?:6|six) months"),
    Return1M("4wpct", "1 month return", Kind.Change, "(?:(?:1|one)[- ]?)?month(?:ly)? (?:price )?(?:returns?|performance|gains?|change)|(?:returns?|performance) (?:in|over|of) (?:the )?(?:last |past )?(?:(?:1|one) )?month"),
    Return1W("pr1w", "1 week return", Kind.Change, "(?:(?:1|one)[- ]?)?week(?:ly)? (?:price )?(?:returns?|performance|gains?|change)"),
    Return1D("pr1d", "change today", Kind.Change, "today'?s (?:price )?(?:change|gains?|move|returns?)|(?:day|daily) (?:change|returns?)|change today"),
    IndustryPe("indpe", "industry P/E", Kind.Number, "(?:industry|sector) (?:p ?/ ?e|pe)(?: ratio)?", lowIsBest = true, aboveZero = true),
    Pe("ttmPe", "P/E", Kind.Number, "p ?/ ?e(?: ratio)?|pe(?: ratio)?|price[- ](?:to[- ])?earnings?(?: ratio)?|valuation", lowIsBest = true, aboveZero = true),
    Pb("pbr", "P/B", Kind.Number, "p ?/ ?b(?: ratio)?|pb(?: ratio)?|price[- ](?:to[- ])?book(?: value| ratio)?", lowIsBest = true, aboveZero = true),
    Ps("priceBySales", "price to sales", Kind.Number, "price[- ](?:to[- ])?sales(?: ratio)?|p ?/ ?s ratio", lowIsBest = true, aboveZero = true),
    EvEbitda("evebitd", "EV/EBITDA", Kind.Number, "ev ?/ ?ebitda|ev to ebitda", lowIsBest = true, aboveZero = true),
    DivGrowth("3YdivGwth", "dividend growth a year", Kind.Percent, "dividend growth"),
    Dividend("divDps", "dividend yield", Kind.Percent, "dividends?(?: yields?)?|yields?"),
    Roce("roce", "ROCE", Kind.Percent, "roce|returns? on capital(?: employed)?"),
    Roa("rtnAsts", "return on assets", Kind.Percent, "roa|returns? on assets?"),
    Roe5("5Yroe", "5 year average ROE", Kind.Percent, "(?:5|five)[- ]?(?:year|yr)s? (?:average )?(?:roe|return on equity)|average (?:roe|return on equity)"),
    Roe("roe", "ROE", Kind.Percent, "roe|returns? on equity"),
    OpMargin("aopm", "EBITDA margin", Kind.Percent, "(?:operating|ebitda) (?:profit )?margins?"),
    NetMargin("pftMrg", "net margin", Kind.Percent, "(?:(?:net )?profit |net )?margins?"),
    Current("qcur", "current ratio", Kind.Ratio, "current ratio"),
    Cover("aint", "interest cover", Kind.Number, "interest cover(?:age)?(?: ratio)?"),
    Debt("dbtEqt", "debt to equity", Kind.Ratio, "debts?(?:[- ](?:to[- ])?equity)?(?: ratio| level)?|d ?/ ?e ratio|borrowings?", lowIsBest = true),
    SalesGrowth("5YrevChg", "sales growth a year, 5 years", Kind.Percent, "(?:sales|revenue) growth|growth in (?:sales|revenue)"),
    ProfitGrowth("epsGwth", "profit per share growth a year, 5 years", Kind.Percent, "(?:eps|earnings|profit) growth|growth in (?:eps|earnings|profits?)"),
    FreeCash("cafFcf", "free cash flow", Kind.Crore, "free cash ?flow|fcf"),
    Cash("cafCfoa", "cash from operations", Kind.Crore, "(?:operating )?cash ?flows?"),
    PromoterChange("chPromHldng6M", "change in promoter holding, 6 months", Kind.Change, "promoters? (?:are |is )?(?:buying|increas\\w+)|(?:change in )?promoter holding change|change in promoter holding"),
    FiiChange("forInstHldng6M", "change in foreign holding, 6 months", Kind.Change, "(?:fiis?|foreign (?:institutions?|investors?)) (?:are |is )?(?:buying|increas\\w+)|(?:change in (?:fii|foreign) holding|(?:fii|foreign) holding change)"),
    MfChange("chMutHldng6M", "change in mutual fund holding, 6 months", Kind.Change, "(?:mutual funds?|mfs?) (?:are |is )?(?:buying|increas\\w+)|(?:change in (?:mutual fund|mf) holding|(?:mutual fund|mf) holding change)|(?:bought|buying) by mutual funds?"),
    Pledge("promShrPled", "promoter shares pledged", Kind.Percent, "(?:promoter )?pledg(?:e|ed|ing)(?: shares| holding| percentage)?", lowIsBest = true),
    Promoter("strown", "promoter holding", Kind.Percent, "promoters?(?:'s?)? (?:holdings?|stake|share ?holding|ownership)"),
    Mf("instown", "mutual fund holding", Kind.Percent, "(?:mutual funds?|mf) (?:holdings?|stake|ownership)"),
    Fii("forInstHldng", "foreign institutions' holding", Kind.Percent, "(?:fiis?|foreign (?:institution(?:al|s)?(?: investors?)?|investors?))(?: holdings?| stake| ownership)?"),
    Dii("domInstHldng", "domestic institutions' holding", Kind.Percent, "(?:diis?|domestic (?:institution(?:al|s)?(?: investors?)?))(?: holdings?| stake| ownership)?"),
    Beta("beta", "beta", Kind.Ratio, "beta", lowIsBest = true),
    Volatility("12mVol", "volatility", Kind.Percent, "volatility|volatile", lowIsBest = true),
    Rsi("14dRsi", "RSI", Kind.Number, "rsi|relative strength(?: index)?"),
    Volume("acVol", "shares traded", Kind.Number, "(?:traded |trading )?volumes?"),
    Cap("mrktCapf", "market cap", Kind.Crore, "market ?cap(?:itali[sz]ation)?|m ?cap|company size|market value"),
    Revenue("incTrev", "sales", Kind.Crore, "revenues?|sales|turnover"),
    Profit("incNinc", "net profit", Kind.Crore, "net profits?|profits?|earnings"),
    Price("lastPrice", "price", Kind.Rupees, "(?:share |stock )?price|cmp");

    val pattern = Regex("(?<![\\p{L}\\p{N}])(?:$words)(?![\\p{L}\\p{N}])", RegexOption.IGNORE_CASE)
    val mine get() = key.startsWith("own.")

    fun write(v: Double): String = when (kind) {
        Kind.Rupees -> (if (v < 0) "-" else "") + "₹" + MarketAnswers.number(abs(v), true, if (abs(v) < 10_000) 2 else 0)
        Kind.Crore -> (if (v < 0) "-" else "") + "₹" + (if (abs(v) >= 100_000) "${fixed(abs(v) / 100_000, 2)} lakh crore" else "${MarketAnswers.number(abs(v), true, 0)} crore")
        Kind.Percent -> "${fixed(v, 1)}%"
        Kind.Change -> (if (v > 0.05) "+" else "") + "${fixed(v, 1)}%"
        Kind.Ratio -> fixed(v, 2)
        Kind.Number -> if (abs(v) >= 100_000) MarketAnswers.number(v, true, 0) else fixed(v, 1)
    }
    private fun fixed(v: Double, digits: Int) = String.format(Locale.ENGLISH, "%.${digits}f", v)
}

/** A trade of companies that can be asked for. [trades] are Tickertape's codes and names for them. */
internal class Trade(val title: String, words: String, val trades: List<Pair<String, String>>, caps: Boolean = false) {
    val pattern = Regex("(?<![\\p{L}\\p{N}])(?:$words)(?![\\p{L}\\p{N}])", if (caps) emptySet() else setOf(RegexOption.IGNORE_CASE))
}

private fun t(all: String) = all.split(';').map { it.substringBefore(':') to it.substringAfter(':') }

internal object Trades {
    private val privateBanks = t("PRI:Private Banks"); private val publicBanks = t("PUB:Public Banks")
    private val it = t("ISC:IT Services & Consulting;S_S:Software Services;AS:Application Software;O_S:Outsourced services;C_N:Communication & Networking;E_E:Electronic Equipments;T_H:Technology Hardware")
    /** Narrow ones first: what they took isn't read again, so that "private banks" aren't all banks. */
    val all = listOf(
        Trade("private banks", "private(?: sector)? banks?", privateBanks),
        Trade("public sector banks", "(?:psu|public(?: sector)?|government|govt) banks?", publicBanks),
        Trade("banks", "banks?|banking", privateBanks + publicBanks),
        Trade("insurance", "insurance|insurers?", t("INS:Insurance")),
        Trade("consumer", "consumer(?! (?:staples|goods|finance|loans?|lending))(?: discretionary| durables)?", t("AUP:Auto Parts;T_R:Tires & Rubber;FOW:Four Wheelers;THW:Three Wheelers;TWW:Two Wheelers;CYC:Cycles;EDS:Education Services;WES:Wellness Services;HRC:Hotels, Resorts & Cruise Lines;R_C:Restaurants & Cafes;T_G:Theme Parks & Gaming;T_T:Tour & Travel Services;HEA:Home Electronics & Appliances;HFU:Home Furnishing;HOU:Housewares;R_A:Retail - Apparel;R_D:Retail - Department Stores;R_O:Retail - Online;R_S:Retail - Speciality;A_A:Apparel & Accessories;FOO:Footwear;PJW:Precious Metals, Jewellery & Watches;TEX:Textiles;ANI:Animation")),
        Trade("NBFCs", "nbfcs?", t("CUS:Consumer Finance;SPE:Specialized Finance;H_F:Home Financing")),
        Trade("finance", "financ(?:e|ial)(?= (?:sector|stocks?|shares?|compan))|financials", privateBanks + publicBanks + t("ASS:Asset Management;I_B:Investment Banking & Brokerage;S_R:Stock Exchanges & Ratings;CUS:Consumer Finance;DIV:Diversified Financials;SPE:Specialized Finance;INS:Insurance;H_F:Home Financing;PMT:Payment Infrastructure;AM_CS:Asset Management & Custody Banks")),
        Trade("IT", "information technology|software|tech(?:nology)?|i\\.t\\.", it),
        Trade("IT", "IT(?= +(?:sector|stocks?|shares?|companies|services|only|and ))|(?<=(?:in|and|only|just|about) )IT|(?<=, )IT|IT(?= ?,)", it, caps = true),
        Trade("IT", "it(?= (?:sector|companies))", it),
        Trade("pharma", "pharma\\w*|drug ?makers?|medicines?", t("PHA:Pharmaceuticals;BIO:Biotechnology")),
        Trade("hospitals", "hospitals?|diagnostics?", t("H_D:Hospitals & Diagnostic Centres")),
        Trade("health care", "health ?care", t("PHA:Pharmaceuticals;BIO:Biotechnology;H_D:Hospitals & Diagnostic Centres;H_E:Health Care Equipment & Supplies;LLS:Labs & Life Sciences Services")),
        Trade("auto parts", "auto(?:mobile)? (?:parts|ancillar\\w+|components?)", t("AUP:Auto Parts;T_R:Tires & Rubber")),
        Trade("vehicles", "auto(?:mobile|motive)?s?|vehicles?|car ?makers?", t("FOW:Four Wheelers;TWW:Two Wheelers;THW:Three Wheelers;T_B:Trucks & Buses;TRA:Tractors;AUP:Auto Parts")),
        Trade("FMCG", "fmcg|consumer (?:staples|goods)|everyday goods", t("F_F:FMCG - Foods;F_H:FMCG - Household Products;F_P:FMCG - Personal Products;F_T:FMCG - Tobacco;P_M:Packaged Foods & Meats;T_C:Tea & Coffee;SOF:Soft Drinks;AGR:Agro Products")),
        Trade("steel", "steel", t("I_S:Iron & Steel;STL:Steel;M_IR:Metals - Iron")),
        Trade("metals", "metals?", t("I_S:Iron & Steel;STL:Steel;M_IR:Metals - Iron;MEA:Metals - Aluminium;MEC:Metals - Coke;MEO:Metals - Copper;MEI:Metals - Diversified;MEL:Metals - Lead")),
        Trade("mining", "mining|miners?|coal", t("MIC:Mining - Coal;MIO:Mining - Copper;MID:Mining - Diversified;MII:Mining - Iron Ore;MIM:Mining - Manganese")),
        Trade("cement", "cement", t("CEM:Cement")),
        Trade("chemicals", "chemicals?", t("C_C:Commodity Chemicals;D_C:Diversified Chemicals;SPC:Specialty Chemicals")),
        Trade("fertilisers", "fertili[sz]ers?|agro ?chemicals?", t("F_A:Fertilizers & Agro Chemicals")),
        Trade("paints", "paints?", t("PAI:Paints")),
        Trade("telecom", "telecom\\w*", t("T_S:Telecom Services;T_I:Telecom Infrastructure;T_E:Telecom Equipments")),
        Trade("defence", "defen[cs]e|aerospace", t("ADE:Aerospace & Defense Equipments")),
        Trade("shipbuilding", "ship ?building|ship ?builders?|shipyards?", t("SHI:Shipbuilding")),
        Trade("railway", "rail(?:way)?s?", t("RAI:Rail")),
        Trade("real estate", "real ?estate|realty", t("REE:Real Estate;RE_D:Real Estate Development")),
        Trade("hotels", "hotels?", t("HRC:Hotels, Resorts & Cruise Lines")),
        Trade("airlines", "airlines?|aviation", t("ARL:Airlines")),
        Trade("jewellery", "jewell?ery|jewell?ers?", t("PJW:Precious Metals, Jewellery & Watches")),
        Trade("textiles", "textiles?", t("TEX:Textiles")),
        Trade("sugar", "sugar", t("SUG:Sugar")),
        Trade("renewable energy", "renewable(?: energy)?|solar|wind energy|green energy", t("R_E:Renewable Energy;RES:Renewable Energy Equipment & Services")),
        Trade("power", "power|electricity", t("P_G:Power Generation;PTD:Power Transmission & Distribution;P_I:Power Infrastructure;PTC:Power Trading & Consultancy")),
        Trade("oil and gas", "oil(?: (?:and|&) gas)?|gas|energy", t("OEP:Oil & Gas - Exploration & Production;ORM:Oil & Gas - Refining & Marketing;OES:Oil & Gas - Equipment & Services;OST:Oil & Gas - Storage & Transportation;G_D:Gas Distribution")),
        Trade("retail", "retail(?:ers?)?", t("R_A:Retail - Apparel;R_D:Retail - Department Stores;R_O:Retail - Online;R_S:Retail - Speciality")),
    )
}

/** A condition on one figure. A null end is open. */
internal data class Condition(val metric: Metric, val min: Double? = null, val max: Double? = null) {
    val said get() = whole(when {
        metric == Metric.Debt && max == 0.05 -> "almost no debt"
        metric == Metric.Pledge && max == 0.01 -> "no pledged shares"
        min != null && max != null -> "${metric.title} from ${metric.write(min)} to ${metric.write(max)}"
        min != null -> "${metric.title} above ${metric.write(min)}"
        else -> "${metric.title} under ${metric.write(max!!)}"
    })
    /** "25" rather than "25.0". */
    private fun whole(s: String) = s.replace(Regex("\\.0+(?![\\d])"), "")
}

/** A condition, or more, that holds for some trades only: "P/B under 1 for finance". */
internal data class Rule(val trades: List<Trade>, val conditions: List<Condition>) {
    val said get() = conditions.joinToString(" and ") { it.said } + " for " + trades.map { it.title }.distinct().let { if (it.size == 1) it[0] else it.dropLast(1).joinToString(", ") + " and " + it.last() }
}

/** Whose shares are gone through. */
internal enum class Source { Market, Mine, Watchlist, Saved }

/** How big the companies are to be, in crore of rupees. The lines between them are about where they were in 2026. */
internal enum class Cap(val title: String, val min: Double?, val max: Double?) { Large("large companies", 100_000.0, null), Mid("middle-sized companies", 33_000.0, 100_000.0), Small("small companies", null, 33_000.0) }

/**
 * "Top 10 IT stocks by ROE", "stocks with P/E below 15", "sort my stocks by dividend": which shares to show, and in which order. It is understood by code, and Tickertape or
 * this phone does the filtering and sorting, so no model has a say and no number is made up.
 */
internal data class Screen(
    val source: Source = Source.Market,
    /** Tickertape's title of a list of companies; null for the usual one, and "" for all that are listed. */
    val universe: String? = null,
    val trades: List<Trade> = emptyList(),
    val cap: Cap? = null,
    val conditions: List<Condition> = emptyList(),
    val sort: Metric? = null,
    val ascending: Boolean = false,
    val count: Int = SHOWN,
    val page: Int = 0,
    /** The words that name a saved screen. */
    val saved: String = "",
    /** Filters that differ by trade. With these the answer is a table, and the other filters aren't used. */
    val rules: List<Rule> = emptyList(),
    /** A table was asked for, so the list is drawn as one too. */
    val table: Boolean = false,
) : Lookup {
    /** What is sent: the filters, never the question. */
    override val words get() = when (source) {
        Source.Market -> (listOf(listName) + said()).joinToString(", ")
        Source.Mine -> "Tickertape's own names for your shares"
        Source.Watchlist -> "Tickertape's own names for the shares on your watchlist"
        Source.Saved -> "the filters of your saved screen"
    }
    val listName get() = when (universe) { null -> USUAL; "" -> "all listed companies above ₹500 crore"; else -> universe }
    /** The filters in words. */
    fun said(): List<String> = if (rules.isNotEmpty()) rules.map { it.said } else listOfNotNull(trades.map { it.title }.distinct().joinToString(" and ").ifEmpty { null }, cap?.title) + conditions.map { it.said }
    /** What it is sorted by, also when that wasn't said. */
    val by: Metric get() = sort ?: conditions.firstOrNull { !it.metric.mine || source == Source.Mine }?.metric ?: if (source == Source.Mine) Metric.Value else Metric.Cap
    val up: Boolean get() = if (sort != null) ascending else conditions.firstOrNull()?.let { it.metric == by && it.min == null } == true
    /** Only shares that have this figure are sorted and counted: "the cheapest" doesn't begin with those that made a loss. */
    fun counts(v: Double?) = v != null && (!by.aboveZero || v > 0)

    companion object {
        const val SHOWN = 8
        const val MOST = 30
        const val USUAL = "Nifty 500"
    }
}

/** Understands a wish to filter or sort shares, and what is asked after that. Only English. */
internal object ScreenQuestion {
    private fun r(p: String) = Regex(p, RegexOption.IGNORE_CASE)

    private val stocks = r("\\b(?:stocks|shares|companies|scrips|holdings|portfolio|watch ?list|screen(?:er)?s?|nifty|banks|(?:large|mid|small)[- ]?caps?|blue[- ]?chips?)\\b")
    /** Only reading is done, and these ask for something else. */
    private val never = r("\\b(?:add|remove|delete|create|place|order|sell my|cancel|mutual funds? (?:with|by|sorted)|etfs?|us stocks?|american|crypto\\w*|bitcoin|kernel|driver|in stock|out of stock|news|headlines|remind|remember|alarm|timer)\\b|^(?:please )?(?:open|note|save|set|launch)\\b")
    private val meaning = r("\\bwhat (?:does|do)\\b.*\\bmeans?\\b|\\bfull form\\b|\\bstands? for\\b|\\b(?:what (?:is|are|does) (?:a |an |the )?(?:pe|p/e|pb|roe|roce|eps|dividend|market ?cap|debt|beta|rsi|stock|share)\\b(?! of)|meaning|definition|define|difference between|how (?:is|are|do|does|to)\\b.*\\b(?:calculated?|work|mean))")

    private val inTable = r("\\btab(?:le|ular)\\b")
    /** Figures that only shares have, so that a number for one of them says what is meant. */
    private val ofShares = setOf(Metric.Pe, Metric.Pb, Metric.Ps, Metric.EvEbitda, Metric.Roe, Metric.Roe5, Metric.Roce, Metric.Dividend, Metric.Debt, Metric.Cap, Metric.Pledge, Metric.Promoter)
    /** A question that asks for an opinion or a reason, not for a list. */
    private val judged = r("^(?:is|are|should|why|does|do|can|how|explain)\\b")

    private val mine = r("\\b(?:my|our) (?:(?!screen|saved|watch)[\\p{L}-]+ ){0,2}(?:stocks|shares|holdings|portfolio|gainers|losers)\\b|\\b(?:stocks|shares|companies) (?:that )?i (?:already )?(?:own|hold|have)\\b")
    private val watch = r("\\bwatch ?lists?\\b")
    private val saved = r("\\bsaved (?:stock )?screen(?:er)?s?\\b|\\bmy (?:tickertape )?screeners?\\b|\\bmy (?:stock |saved )?screens\\b|\\brun (?:my|the) (?:[\\p{L}\\d-]+ ){0,4}screen(?:er)?\\b|\\btickertape screen(?:er)?s?\\b")

    private val universes = listOf(r("\\bnifty[ -]?500\\b") to "Nifty 500", r("\\bnifty[ -]?100\\b") to "NIFTY 100", r("\\bnifty[ -]?50\\b") to "NIFTY 50", r("\\b(?:nifty )?mid ?cap[ -]?100\\b") to "Nifty Midcap 100", r("\\b(?:nifty )?small ?cap[ -]?100\\b") to "Nifty Smallcap 100", r("\\b(?:all(?: the)?(?: listed| nse)? (?:stocks|shares|companies)|(?:whole|entire|full) market|all of nse)\\b") to "")
    private val caps = listOf(r("\\b(?:large[- ]?caps?|blue[- ]?chips?|big companies|large companies)\\b") to Cap.Large, r("\\bmid[- ]?caps?\\b|\\bmiddle[- ]sized companies\\b") to Cap.Mid, r("\\bsmall[- ]?caps?\\b|\\bsmall companies\\b") to Cap.Small)

    /** Conditions that are said in a few words. */
    private val ready = listOf(
        r("\\b(?:debt[- ]free|(?:no|zero|without(?: any)?) debts?)\\b") to Condition(Metric.Debt, max = 0.05),
        r("\\b(?:low|little|less) debts?\\b") to Condition(Metric.Debt, max = 0.3),
        r("\\b(?:(?:no|zero|without(?: any)?|nothing) pledg\\w+(?: shares)?|unpledged)\\b") to Condition(Metric.Pledge, max = 0.01),
        r("\\b(?:near|close to|at) (?:its |their |the |a )?(?:(?:52[- ]?weeks?|year(?:ly)?|all[- ]time) )?highs?\\b") to Condition(Metric.BelowHigh, max = 5.0),
        r("\\b(?:near|close to|at) (?:its |their |the |a )?(?:(?:52[- ]?weeks?|year(?:ly)?) )?lows?\\b") to Condition(Metric.AboveLow, max = 10.0),
        r("\\bprofit[- ]?making\\b|\\bprofitable\\b") to Condition(Metric.Profit, min = 0.0),
        r("\\bloss[- ]?making\\b") to Condition(Metric.Profit, max = 0.0),
    )

    private val ownReady = listOf(
        r("\\b(?:(?:in|at a|making a?) loss(?:es)?|losing(?: money)?|in the red)\\b") to Condition(Metric.Gain, max = 0.0),
        r("\\b(?:(?:in|at a|making a?) (?:profit|gain)s?|making money|in the green)\\b") to Condition(Metric.Gain, min = 0.0),
    )
    private val bestWords = r("\\b(?:best|top|strongest|good|great|healthy|decent)\\b")

    private val num = "(\\d[\\d,]*(?:\\.\\d+)?)\\s*(%|percent|k\\b|thousand crores?|lakh crores?|crores?|cr\\b|lakhs?|lacs?|thousand|rupees|rs\\b)?"
    private val money = "(?:₹|rs\\.? ?|inr )?"
    private val between = r("\\bbetween $money$num (?:and|to) $money$num")
    private val compare = r("(?:\\b(above|over|more than|greater than|higher than|at ?least|minimum(?: of)?|min|below|under|less than|lower than|within|at ?most|up ?to|maximum(?: of)?|max)\\b|([<>])=?) *(₹|rs\\.? ?|inr )?$num")
    private val moreThan = setOf("above", "over", "more than", "greater than", "higher than", "at least", "atleast", "minimum", "minimum of", "min", ">")

    private fun value(n: String, unit: String, metric: Metric): Double {
        val v = n.replace(",", "").toDouble(); val u = unit.lowercase()
        return when {
            metric.kind == Kind.Crore -> when { u.startsWith("lakh c") -> v * 100_000; u.startsWith("thousand") -> v * 1000; u == "k" -> v * 1000; u.startsWith("lakh") || u.startsWith("lac") -> v / 100; else -> v }
            u == "k" || u.startsWith("thousand") -> v * 1000
            u.startsWith("lakh") || u.startsWith("lac") -> v * 100_000
            u.startsWith("cr") -> v * 10_000_000
            else -> v
        }
    }

    private class Found(val conditions: List<Condition>, val sort: Metric?, val ascending: Boolean, val trades: List<Trade>, val cap: Cap?, val universe: String?, val count: Int?, val more: Boolean, /** What is left of the question. */ val rest: String)

    private val more = r("\\b(?:show|give|list|tell|see)(?: me)? (?:(?:some|a few) )?(?:more|the next(?: \\d+)?)\\b|\\bmore (?:stocks|shares|companies|of (?:them|these))\\b|^(?:and )?(?:more|next(?: \\d+)?)(?: please| ones?)?$")
    private val countAsked = listOf(r("\\b(?:top|first|best|show(?: me)?|give(?: me)?|list)(?: the)? (\\d{1,2})\\b(?! ?(?:%|percent|year|yr|week|month|crore|lakh|day))"), r("\\b(\\d{1,2}) (?:best |top |cheapest )?(?:[\\p{L}-]+ )?(?:stocks|shares|companies)\\b"))

    private val order = "(?:sort(?:ed)?|rank(?:ed)?|order(?:ed)?|arranged?|list(?:ed)?)(?: (?:them|these|those|it|the (?:list|stocks|shares)|my (?:stocks|shares|holdings|watch ?list)))? (?:by|on|based on|according to)(?: their| its| the)?"
    private val sortBy = r("\\b(?:$order|by|based on|according to|in terms of)(?: (?:the|their|its))?(?: (?:highest|lowest|best|most|least|maximum|minimum))? *$")
    private val highest = r("\\b(?:highest|most|best|biggest|largest|top|maximum|max|higher|high|strongest|greatest|good|great|strong|healthy|decent)(?: (?:the|their))? *$")
    private val lowest = r("\\b(?:lowest|least|smallest|minimum|min|lower|low|cheapest|weakest)(?: (?:the|their))? *$")
    private val lowWords = r("^ *(?:is )?(?:the )?(?:lowest|low to high|ascending|smallest first|least)\\b")
    private val highWords = r("^ *(?:is )?(?:the )?(?:highest|high to low|descending|biggest first|most)\\b")
    private val anyLow = r("\\b(?:ascending|low(?:est)? (?:first|to high)|smallest first)\\b")
    private val anyHigh = r("\\b(?:descending|high(?:est)? (?:first|to low)|biggest first|largest first)\\b")

    private val changes = setOf(Metric.PromoterChange, Metric.FiiChange, Metric.MfChange)
    private val moved = r("\\b(?:buying|increas\\w+)\\b")
    /** What "low PE" or "high ROE" means where it isn't what the list is sorted by: the usual rules of thumb, and the answer says them. */
    private val usual: Map<Metric, Pair<Double?, Double?>> = mapOf(Metric.Roe to (15.0 to null), Metric.Roe5 to (15.0 to null), Metric.Roce to (15.0 to null), Metric.Pe to (null to 20.0), Metric.Pb to (null to 3.0), Metric.Debt to (null to 0.3), Metric.Dividend to (2.0 to null), Metric.SalesGrowth to (10.0 to null), Metric.ProfitGrowth to (10.0 to null), Metric.Promoter to (50.0 to null), Metric.Pledge to (null to 1.0))

    /** Words that sort without naming a figure. */
    private val byWord = listOf(
        r("\\b(?:cheapest|under ?valued|cheap|value)(?= +(?:[\\p{L}-]+ +){0,2}(?:stocks|shares|companies))|\\bcheapest\\b") to (Metric.Pe to true),
        r("\\b(?:expensive|costliest|priciest|over ?valued)\\b") to (Metric.Pe to false),
        r("\\b(?:biggest|largest)\\b|\\btop (?= *(?:\\d+ +)?(?:[\\p{L}-]+ +){0,2}(?:stocks|shares|companies)\\b)") to (Metric.Cap to false),
        r("\\bsmallest\\b") to (Metric.Cap to true),
        r("\\b(?:fast(?:est)?[- ]growing|high[- ]growth|growth) (?= *(?:[\\p{L}-]+ +){0,2}(?:stocks|shares|companies))") to (Metric.ProfitGrowth to false),
    )
    private val gainers = r("\\bgainers?\\b|\\bbest[- ]perform\\w+|\\btop perform\\w+")
    private val losers = r("\\b(?:losers?|fallers?|worst[- ]perform\\w+)\\b|\\b(?:fallen|fell|dropped|down) the most\\b")
    private val periods = listOf(r("\\btoday'?s?\\b") to Metric.Return1D, r("\\b(?:this |last |past |the )?week(?:ly)?\\b") to Metric.Return1W, r("\\b(?:6|six) months?\\b") to Metric.Return6M, r("\\b(?:5|five) years?\\b") to Metric.Return5Y, r("\\b(?:this |last |past |the )?month(?:ly)?\\b") to Metric.Return1M, r("\\b(?:this |last |past |the |1 |one )?year(?:ly)?\\b") to Metric.Return1Y)

    /** What the words ask for. [own]: the shares are the owner's, so that "profit" and "value" are about them. */
    private fun read(question: String, own: Boolean): Found {
        var s = question
        fun take(p: Regex): MatchResult? = p.find(s)?.also { s = s.replaceRange(it.range, " ".repeat(it.value.length)) }
        var universe: String? = null; for ((p, u) in universes) if (take(p) != null) { universe = u; break }
        var cap: Cap? = null; for ((p, c) in caps) if (take(p) != null) { cap = c; break }
        val conditions = mutableListOf<Condition>(); for ((p, c) in ready) if (take(p) != null) conditions += c
        if (own) for ((p, c) in ownReady) if (take(p) != null) conditions += c
        var sort: Metric? = null; var ascending = false
        val isMore = take(more) != null
        fun period() = periods.firstOrNull { it.first.containsMatchIn(s) }?.also { take(it.first) }?.second ?: if (own) Metric.Gain else Metric.Return1Y
        if (take(gainers) != null) { sort = period(); ascending = false }
        if (take(losers) != null) { sort = period(); ascending = true }

        // the figures, where they stand in the question
        val at = mutableListOf<Pair<IntRange, Metric>>()
        var left = s
        val extra = if (!own) emptyList() else listOf(Metric.Gain to r("\\b(?:gains?|profits?|loss(?:es)?|returns?)\\b(?! growth| margin)"), Metric.Value to r("\\bvalue\\b(?! stocks)"))
        for (m in Metric.entries) { if (m.mine && !own) continue; while (true) { val f = m.pattern.find(left) ?: break; at += f.range to m; left = left.replaceRange(f.range, "\u0001".repeat(f.value.length)) } }
        for ((m, p) in extra) while (true) { val f = p.find(left) ?: break; at.removeAll { it.first.first >= f.range.first && it.first.last <= f.range.last }; at += f.range to m; left = left.replaceRange(f.range, "\u0001".repeat(f.value.length)) }
        if (own) for (i in at.indices) if (at[i].second == Metric.Profit && !r("\\bnet\\b").containsMatchIn(s.substring(at[i].first))) at[i] = at[i].first to Metric.Gain
        at.sortBy { it.first.first }
        val used = mutableSetOf<Int>()
        fun blank(range: IntRange) { s = s.replaceRange(range, " ".repeat(range.count())) }
        // the numbers are looked for where no figure stands, so that "above 52 week low" isn't "above 52"
        fun taken(range: IntRange) { blank(range); left = left.replaceRange(range, " ".repeat(range.count())) }
        /** The figure that a number at [range] is about: the one just before it, or else the one just after. */
        fun whose(range: IntRange): Int? {
            fun near(gap: String) = gap.trim().split(' ').filter { it.isNotEmpty() }.let { w -> w.size <= 3 && w.all { it.lowercase() in between_ } }
            val before = at.indices.lastOrNull { at[it].first.last < range.first }
            if (before != null && near(question.substring(at[before].first.last + 1, range.first))) return before
            val after = at.indices.firstOrNull { at[it].first.first > range.last }
            return after?.takeIf { near(question.substring(range.last + 1, at[it].first.first)) }
        }
        fun add(metric: Metric, min: Double?, max: Double?) {
            val old = conditions.indexOfFirst { it.metric == metric }
            if (old < 0) conditions += Condition(metric, min, max) else conditions[old] = Condition(metric, min ?: conditions[old].min, max ?: conditions[old].max)
        }
        while (true) {
            val m = between.find(left) ?: break
            val i = whose(m.range); val metric = i?.let { at[it].second } ?: if ("₹" in m.value || r("\\brs\\b|rupees").containsMatchIn(m.value)) Metric.Price else null
            if (metric != null) { val a = value(m.groupValues[1], m.groupValues[2].ifEmpty { m.groupValues[4] }, metric); val b = value(m.groupValues[3], m.groupValues[4], metric); add(metric, minOf(a, b), maxOf(a, b)); i?.let { used += it } }
            taken(m.range)
        }
        while (true) {
            val m = compare.find(left) ?: break
            val (word, sign, rupee, n, unit) = m.destructured
            val i = whose(m.range)
            val asPrice = rupee.isNotEmpty() || unit.lowercase().let { it == "rupees" || it == "rs" }
            val crores = "crore" in unit.lowercase() || unit.lowercase() == "cr"
            val near = i?.let { at[it].second }?.takeIf { !(asPrice && it.kind != Kind.Rupees || crores && it.kind != Kind.Crore) }
            val metric = near ?: if (crores) Metric.Cap else if (asPrice || i == null && word.lowercase() in setOf("under", "below", "less than", "above", "over")) Metric.Price else null
            if (metric != null) {
                val v = value(n, unit, metric); val w = word.lowercase().replace(Regex("\\s+"), " ").ifEmpty { sign }
                if (w in moreThan) add(metric, v, null) else add(metric, null, v)
                if (near != null) i.let { used += it!! }
            }
            taken(m.range)
        }
        var count: Int? = null
        for (p in countAsked) { val m = p.find(left) ?: continue; count = m.groupValues[1].toInt().coerceIn(1, Screen.MOST); taken(m.groups[1]!!.range); break }

        // the figures that are left say how to sort
        for ((i, pair) in at.withIndex()) {
            val (range, metric) = pair
            if (i in used) { blank(range); continue }
            val before = s.substring(0, range.first); val after = s.substring(range.last + 1)
            val by = sortBy.find(before); val high = highest.find(before); val low = lowest.find(before)
            val direction = when {
                lowWords.containsMatchIn(after) -> true
                highWords.containsMatchIn(after) -> false
                low != null -> true
                high != null -> metric.lowIsBest && bestWords.containsMatchIn(high.value)
                by != null -> metric.lowIsBest || metric == Metric.Price
                else -> null
            }
            val word = question.substring(range)
            val buying = metric in changes && moved.containsMatchIn(word)
            val wise = after.trimStart(' ', '-').startsWith("wise", true)
            val toward = direction ?: if (buying) false else if (wise) metric.lowIsBest else null
            if (toward == null) continue
            if (sort == null) { sort = metric; ascending = toward }
            else if (conditions.none { it.metric == metric } && (low != null || high != null)) usual[metric]?.let { (min, max) -> if (toward == (max != null)) conditions += Condition(metric, min, max) }
            blank(range)
            (low ?: high)?.let { blank(it.range) }
            lowWords.find(after)?.let { blank(range.last + 1 + it.range.first..range.last + 1 + it.range.last) }
            highWords.find(after)?.let { blank(range.last + 1 + it.range.first..range.last + 1 + it.range.last) }
        }
        if (sort == null) for ((p, to) in byWord) { val m = take(p) ?: continue; sort = to.first; ascending = to.second; break }
        // "dividend stocks": those that pay one
        for ((range, metric) in at) if (metric == Metric.Dividend && sort == null && conditions.none { it.metric == metric } && r("^ *(?:paying )?(?:stocks|shares|companies)").containsMatchIn(s.substring(range.last + 1))) { sort = metric; ascending = false; conditions += Condition(metric, min = 0.01); blank(range) }
        if (take(anyLow) != null) ascending = true
        if (take(anyHigh) != null) ascending = false
        val trades = mutableListOf<Trade>(); for (trade in Trades.all) { var any = false; while (take(trade.pattern) != null) any = true; if (any) trades += trade }
        return Found(conditions, sort, ascending, trades, cap, universe, count, isMore, s)
    }

    /** What may stand between a figure and its number: "P/E of less than 20", "ROE is above 15". */
    private val between_ = "of is are a an the ratio value level yield be should and only with".split(' ').toSet()

    private fun clean(question: String) = InvestQuestion.digits(question.trim().trimEnd('?', '.', '!', ' '))
        .replace(r("\\bp\\.? ?e\\.?(?= |$)"), "pe").replace(r("\\bp\\.? ?b\\.?(?= |$)"), "pb").replace(r("\\br\\.? ?o\\.? ?e\\.?(?= |$)"), "roe")

    /** What is meant by "the fundamental filters": a ceiling on the P/E ratio for the trades that sell things and services, and on the price to book for money. */
    private val fundamental by lazy {
        fun trade(title: String) = Trades.all.first { it.title == title }
        listOf(Rule(listOf("FMCG", "IT", "pharma", "consumer").map(::trade), listOf(Condition(Metric.Pe, max = 15.0))), Rule(listOf(trade("finance")), listOf(Condition(Metric.Pb, max = 1.0))))
    }
    private val asksFundamental = r("\\b(?:fundamental|sector(?:[- ]wise)?) (?:filters?|rules?)\\b")
    /** "fmcg, it and pharma": in a list of trades "it" is a trade. */
    private val itInList = Regex("(?<=, )it\\b|\\bit(?=,)|\\bit(?= and (?:pharma|fmcg|consumer|banks?)\\b)")
    private val financeAlone = r("\\b(?:finance|financials)\\b(?! (?:sector|stocks?|shares?|compan))")
    private val compared = listOf(Metric.Pe, Metric.Pb, Metric.Roe, Metric.Roce, Metric.Debt, Metric.Dividend)

    /** "P/E under 15 for FMCG, IT, pharma and consumer, or P/B below 1 for finance": each group of trades with a filter of its own. */
    private fun rules(question: String): Screen? {
        if (question.length > 400 || '\n' in question || "://" in question) return null
        val q = clean(question).replace(itInList, "IT").replace(financeAlone, "finance sector")
        if (meaning.containsMatchIn(q) || saved.containsMatchIn(q) || mine.containsMatchIn(q) || watch.containsMatchIn(q)) return null
        if (Companies.inside(q).any { m -> m.of.none { it.index } }) return null
        val universe = universes.firstOrNull { it.first.containsMatchIn(q) }?.second
        val at = compared.flatMap { m -> m.pattern.findAll(q).map { it.range to m } }.sortedBy { it.first.first }
        if (at.map { it.second }.distinct().size >= 2) {
            val firstTrade = Trades.all.mapNotNull { it.pattern.find(q)?.range?.first }.minOrNull()
            if (firstTrade != null) {
                // "P/E under 15 for these, P/B under 1 for those" is cut before each figure; "these with P/E under 15, those with P/B under 1" after each number
                val cuts = if (at[0].first.first < firstTrade) at.drop(1).map { it.first.first }
                    else at.dropLast(1).mapNotNull { (range, _) -> Regex("\\d+(?:\\.\\d+)?").find(q, range.last + 1)?.range?.last?.plus(1) }
                val rules = (listOf(0) + cuts + q.length).zipWithNext().map { (a, b) ->
                    val part = q.substring(a, b)
                    // the trades in the order in which they were said
                    read(part, false).let { f -> Rule(f.trades.sortedBy { it.pattern.find(part)?.range?.first ?: part.length }, f.conditions) }
                }
                if (rules.size >= 2 && rules.all { it.trades.isNotEmpty() && it.conditions.isNotEmpty() }) return Screen(universe = universe ?: NIFTY, rules = rules)
            }
        }
        return if (asksFundamental.containsMatchIn(q) && stocks.containsMatchIn(q) && at.isEmpty()) Screen(universe = universe ?: NIFTY, rules = fundamental) else null
    }
    private const val NIFTY = "NIFTY 50"

    /** The wish in [question], or null when it is about something else. */
    fun of(question: String): Screen? {
        rules(question)?.let { return it }
        val q = clean(question)
        if (q.length !in 6..200 || '\n' in q || "://" in q || never.containsMatchIn(q) || meaning.containsMatchIn(q)) return null
        val isSaved = saved.containsMatchIn(q)
        // "PE under 15 in FMCG" says no "stocks": a trade and a number for a named figure are enough
        if (!isSaved && !stocks.containsMatchIn(q) && !mine.containsMatchIn(q) &&
            (judged.containsMatchIn(q) || read(q, false).let { f -> f.trades.isEmpty() || f.conditions.none { it.metric in ofShares } })) return null
        // a question about one company is answered elsewhere
        if (Companies.inside(q).any { m -> m.of.none { it.index } }) return null
        val source = when { isSaved -> Source.Saved; watch.containsMatchIn(q) -> Source.Watchlist; mine.containsMatchIn(q) -> Source.Mine; else -> Source.Market }
        val f = read(q, source == Source.Mine)
        val cue = f.sort != null || f.conditions.isNotEmpty()
        val table = inTable.containsMatchIn(q)
        val listed = r("\\b(?:list|show|screen|filter|give|find|which|what|get|fetch|see)\\b").containsMatchIn(q) || r("^(?!(?:only|just|and|also|then|what|how|my) )(?:the )?(?:[\\p{L}&/-]+ ){0,4}(?:stocks|shares|companies)$").matches(q)
        val scoped = f.trades.isNotEmpty() || f.cap != null || f.universe != null
        when (source) {
            Source.Saved -> return Screen(Source.Saved, conditions = f.conditions, sort = f.sort, ascending = f.ascending, count = f.count ?: Screen.SHOWN, saved = savedName(q), table = table)
            Source.Mine -> if (!cue && f.trades.isEmpty() && f.cap == null) return null
            Source.Watchlist -> Unit
            Source.Market -> {
                if (!cue && !(listed && scoped)) return null
                // to invest or to be told what to buy is a plan, unless figures were named
                if (f.conditions.isEmpty() && r("\\b(?:invest\\w*|suggest|recommend)\\b|\\bto buy\\b|\\bshould i (?:buy|invest)\\b").containsMatchIn(q) && (f.sort == null || f.sort == Metric.Cap)) return null
                if (r("\\binvest\\w*\\b").containsMatchIn(q) && InvestQuestion.amount(q) != null && f.conditions.isEmpty()) return null
            }
        }
        return Screen(source, f.universe, f.trades, f.cap, f.conditions, f.sort, f.ascending, f.count ?: Screen.SHOWN, table = table)
    }

    private fun savedName(q: String) = q.lowercase().split(Regex("[^\\p{L}\\p{N}]+")).filter { it.isNotEmpty() && it !in setOf("run", "my", "the", "a", "saved", "screen", "screens", "screener", "screeners", "tickertape", "stock", "stocks", "show", "me", "list", "open", "please", "from", "in", "on", "of", "what", "are", "by") }.joinToString(" ")

    /** Words that may stand around what is asked after a list: "and only the large caps please". */
    private val around = ("and now only just also then instead show me them these those the this that it its sort sorted rank ranked order ordered arrange arranged list by on with which who what are is have has having a an of in from to for please again filter keep stocks shares companies company ones one " +
        "but same first them more next based according their where whose sector sectors some okay ok thunai can you do i want need see give show list what about how top me").split(' ').toSet()

    /** "Sort by dividend", "only large caps", "with ROE above 20" or "show more" after a list. */
    fun followUp(question: String, before: Screen?): Screen? {
        val q = clean(question)
        if (before == null || before.rules.isNotEmpty() || q.length !in 2..100 || never.containsMatchIn(q) || meaning.containsMatchIn(q)) return null
        val f = read(q, before.source == Source.Mine)
        // "lowest first" alone turns the order round
        val turns = anyLow.containsMatchIn(q) || anyHigh.containsMatchIn(q)
        // "show it in a table"
        val table = inTable.containsMatchIn(q)
        if (f.sort == null && f.conditions.isEmpty() && f.trades.isEmpty() && f.cap == null && f.universe == null && f.count == null && !f.more && !turns && !table) return null
        if (f.rest.split(Regex("[^\\p{L}\\p{M}\\p{N}']+")).any { it.isNotEmpty() && it.lowercase() !in around && !(table && it.lowercase() in setOf("table", "tabular", "format", "form", "put", "make", "as")) }) return null
        val changed = f.sort != null || f.conditions.isNotEmpty() || f.trades.isNotEmpty() || f.cap != null || f.universe != null
        val turned = if (f.sort == null && turns) before.by to anyLow.containsMatchIn(q) else null
        if (!changed && turned == null && !f.more && f.count == null && !table) return null
        return before.copy(
            universe = f.universe ?: before.universe, trades = f.trades.ifEmpty { before.trades }, cap = f.cap ?: before.cap,
            conditions = before.conditions.filter { old -> f.conditions.none { it.metric == old.metric } } + f.conditions,
            sort = f.sort ?: turned?.first ?: before.sort, ascending = if (f.sort != null) f.ascending else turned?.second ?: before.ascending,
            count = f.count ?: before.count, page = if (f.more && !changed) before.page + 1 else if (table && !changed && f.count == null) before.page else 0, table = table || before.table,
        )
    }

    /** Whether [question] asks for nothing but the list as a table. */
    fun onlyTable(question: String): Boolean {
        val q = clean(question)
        return inTable.containsMatchIn(q) && read(q, false).let { f -> f.sort == null && f.conditions.isEmpty() && f.trades.isEmpty() && f.cap == null && f.universe == null && f.count == null && !f.more }
    }
    /** Whether the last of the [earlier] questions was about a list, so that "it" can be that list. */
    fun justListed(earlier: List<String>): Boolean = earlier.lastOrNull()?.let { of(it) != null || followUp(it, before(earlier.dropLast(1))) != null } == true

    /** The list that the last of the [earlier] questions was about. Another question about money ends it. */
    fun before(earlier: List<String>): Screen? = earlier.takeLast(8).fold(null as Screen?) { b, q ->
        of(q) ?: followUp(q, b) ?: b?.takeIf { InvestQuestion.of(q) == null && MineQuestion.of(q) == null && StockQuestion.of(q) == null }
    }
}
