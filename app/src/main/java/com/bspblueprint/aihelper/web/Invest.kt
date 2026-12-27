package com.bspblueprint.aihelper.web

/**
 * A part of the economy. A plan takes one company from each, so that one bad year of one trade doesn't hurt all of the money.
 *
 * [known] are big, well-known companies of it, by their NSE symbols: the ones that are looked at without Tickertape. It is only where the search begins, not a list of
 * good shares: their numbers of today decide. The first ones are looked at first, and the next ones when other shares are asked for, see [look]. To change it, write another symbol of [Companies]. [codes] are Tickertape's names for its trades.
 */
enum class Sector(val title: String, internal val known: List<String>, internal val codes: List<String>, words: String) {
    Finance("finance", listOf("ICICIBANK", "HDFCBANK", "SBIN", "KOTAKBANK", "AXISBANK", "BAJFINANCE", "CUB", "MUTHOOTFIN", "HDFCAMC", "KARURVYSYA", "FEDERALBNK", "CHOLAFIN"), listOf("PRI", "PUB", "CUS", "ASS", "SPE", "H_F"), "financ\\w*|banks?|banking|nbfcs?"),
    It("IT", listOf("INFY", "TCS", "HCLTECH", "WIPRO", "TECHM", "LTIM", "PERSISTENT", "COFORGE", "MPHASIS", "OFSS", "KPITTECH"), listOf("ISC", "S_S", "AS", "O_S"), "information technology|software|tech|technology|i\\.?t\\.? (?:sector|stocks?|shares?|compan(?:y|ies)|services)"),
    Fmcg("everyday goods", listOf("HINDUNILVR", "ITC", "NESTLEIND", "BRITANNIA", "DABUR", "MARICO", "COLPAL", "GODREJCP", "TATACONSUM", "VBL"), listOf("F_F", "F_H", "F_P", "F_T", "P_M", "T_C", "SOF"), "fmcg|f m c g|consumer(?: goods)?|food"),
    Pharma("medicine", listOf("SUNPHARMA", "CIPLA", "DRREDDY", "LUPIN", "DIVISLAB", "TORNTPHARM", "ZYDUSLIFE", "AUROPHARMA", "ALKEM", "MANKIND", "APOLLOHOSP"), listOf("PHA", "BIO", "H_D", "LLS"), "pharma\\w*|medicines?|health ?care|hospitals?"),
    Auto("vehicles", listOf("M&M", "BAJAJ-AUTO", "HEROMOTOCO", "MARUTI", "EICHERMOT", "TVSMOTOR", "HYUNDAI", "ASHOKLEY", "BHARATFORG", "BOSCHLTD"), listOf("FOW", "TWW", "THW", "T_B", "TRA", "AUP"), "auto|autos|automobiles?|automotive|vehicles?|cars?"),
    Metals("metals and mining", listOf("HINDALCO", "HINDZINC", "COALINDIA", "TATASTEEL", "NMDC", "JSWSTEEL", "NATIONALUM", "VEDL", "JINDALSTEL"), listOf("I_S", "STL", "MEA", "MEI", "MEO", "MEL", "MIC", "MID", "MII"), "metals?|mining|steel"),
    Telecom("telecom", listOf("BHARTIARTL", "INDUSTOWER", "TATACOMM"), listOf("T_S", "T_I"), "telecom\\w*|telephone"),
    Defence("defence", listOf("BEL", "HAL", "MAZDOCK", "COCHINSHIP", "GRSE", "BDL"), listOf("ADE", "SHI"), "defen[cs]e|aerospace"),
    Energy("energy", listOf("POWERGRID", "NTPC", "ONGC", "GAIL", "IOC", "BPCL", "PETRONET", "TATAPOWER", "OIL", "IGL"), listOf("OEP", "ORM", "P_G", "PTD", "G_D"), "energy|power|oil|gas|electricity");

    internal val said = Regex("\\b(?:$words)\\b", RegexOption.IGNORE_CASE)

    /** The companies to look at without Tickertape: the biggest for the first plan, and more each time that others are asked for. [only]: this trade was asked for by its name. */
    internal fun look(deep: Int, only: Boolean): List<String> = known.take((if (only) 4 else 3) + deep * (if (only) 5 else 3))

    companion object {
        /** By what Tickertape and Screener.in call a trade, as "Consumer Discretionary / Four Wheelers". The narrow names come first: a maker of planes is also in "capital goods". */
        private val names = listOf(
            Defence to "aerospace|defen[cs]e|shipbuilding", Telecom to "telecom\\w*", Auto to "automobiles?|auto|(?:two|three|four) wheelers|2/3 wheelers|trucks|tractors|passenger cars?", Metals to "metals?|steel|iron|mining|alumini?um|copper|zinc",
            Finance to "financials?|banks?|insurance|finance|asset management", It to "information technology|it|software", Pharma to "health ?care|pharmaceuticals?|hospitals?|biotech\\w*", Fmcg to "consumer staples|fmcg|fast moving consumer goods", Energy to "energy|power|oil|gas|utilities",
        ).map { (s, w) -> s to Regex("\\b(?:$w)\\b", RegexOption.IGNORE_CASE) }
        fun named(kind: String): Sector? = names.firstOrNull { it.second.containsMatchIn(kind) }?.first
    }
}

/** Understands "I want to invest 25k", "I have 1,000 rupees today, which stocks should I buy?", and what is asked after that. */
object InvestQuestion {
    private fun r(p: String) = Regex(p, RegexOption.IGNORE_CASE)

    // ---- amounts and times ----
    private val small = mapOf("one" to 1, "two" to 2, "three" to 3, "four" to 4, "five" to 5, "six" to 6, "seven" to 7, "eight" to 8, "nine" to 9, "ten" to 10, "eleven" to 11, "twelve" to 12, "thirteen" to 13, "fourteen" to 14, "fifteen" to 15, "sixteen" to 16, "seventeen" to 17, "eighteen" to 18, "nineteen" to 19)
    private val tens = mapOf("twenty" to 20, "thirty" to 30, "forty" to 40, "fourty" to 40, "fifty" to 50, "sixty" to 60, "seventy" to 70, "eighty" to 80, "ninety" to 90)
    private val count = "(?:(?:${tens.keys.joinToString("|")})(?:[ -](?:${small.keys.take(9).joinToString("|")}))?|${small.keys.sortedByDescending { it.length }.joinToString("|")}|an?)"
    private val spoken = r("\\b$count(?=(?: hundred)? (?:hundred|thousand|lakhs?|lacs?|crores?|rupees|years?|months?|weeks?)\\b)(?: hundred\\b)?")
    private fun value(words: String): Int = words.lowercase().split(' ', '-').fold(0) { v, w -> if (w == "hundred") maxOf(v, 1) * 100 else v + (small[w] ?: tens[w] ?: if (w == "a" || w == "an") 1 else 0) }
    private val tamil = listOf(
        r("(?<!\\p{L})(?:இருபத்தி ?ஐந்தாயிர|இருபத்தி ?அஞ்சாயிர)[\\p{L}\\p{M}]*") to "25000 ரூபாய்", r("(?<!\\p{L})பத்தாயிர[\\p{L}\\p{M}]*") to "10000 ரூபாய்", r("(?<!\\p{L})(?:ஐந்தாயிர|அஞ்சாயிர)[\\p{L}\\p{M}]*") to "5000 ரூபாய்", r("(?<!\\p{L})(?:ஐம்பதாயிர|அம்பதாயிர)[\\p{L}\\p{M}]*") to "50000 ரூபாய்",
        r("(?<!\\p{L})இருபதாயிர[\\p{L}\\p{M}]*") to "20000 ரூபாய்", r("(?<!\\p{L})(?:ஐநூறு|ஐந்நூறு)") to "500", r("(?<!\\p{L})(?:ஒரு )?லட்ச[\\p{L}\\p{M}]*") to "1 lakh", r("(?<=\\d )ஆயிர[\\p{L}\\p{M}]*") to "thousand", r("(?<!\\p{L})(?:ஓர் )?ஆயிர[\\p{L}\\p{M}]*") to "1000 ரூபாய்",
    )
    /** Numbers in words as numbers in digits: "twenty five thousand" is "25 thousand". */
    internal fun digits(q: String) = tamil.fold(spoken.replace(q.replace('\u00a0', ' ')) { value(it.value).toString() }) { s, (p, n) -> p.replace(s, n) }

    private val money = r("(₹|\\brs\\.?|\\binr)?\\s*(?<![\\p{L}\\d.,])(\\d[\\d,]*(?:\\.\\d+)?)\\s*(k|thousand|lakhs?|lacs?|crores?|cr)?(?![\\p{L}\\d%])\\s*(rupees?|rs\\b\\.?|inr|/-|ரூபாய[\\p{L}\\p{M}]*|ரூபா)?")
    private val notMoney = r("^\\s*(?:-|to \\d+)?\\s*(?:%|percent|years?|yrs?|months?|weeks?|days?|stocks?|shares?|compan|picks?|good|best|ஆண்டு|வருட|மாத|பங்கு)")
    private fun moneyIn(q: String): List<Pair<IntRange, Double>> = money.findAll(q).mapNotNull { m ->
        val (before, n, unit, after) = m.destructured
        val v = (n.replace(",", "").toDoubleOrNull() ?: return@mapNotNull null) * when (unit.lowercase().take(2)) { "k", "th" -> 1e3; "la" -> 1e5; "cr" -> 1e7; else -> 1.0 }
        val sure = before.isNotEmpty() || after.isNotEmpty() || unit.isNotEmpty()
        if (!sure && (v < 100 || notMoney.containsMatchIn(q.substring(m.range.last + 1)) || v in 1990.0..2060.0 && ',' !in n)) null else m.range to v
    }.toList()

    /** The amount of money in [q], if there is one. */
    internal fun amount(q: String) = moneyIn(digits(q)).lastOrNull()?.second

    private val time = r("(\\d+(?:\\.\\d+)?)\\s*(?:(?:-|to|or)\\s*\\d+\\s*)?(years?|yrs?|months?|weeks?|days?|வருட[\\p{L}\\p{M}]*|ஆண்டு[\\p{L}\\p{M}]*|மாத[\\p{L}\\p{M}]*)")
    private val soon = r("\\bshort[- ]?term\\b|\\bintra ?day\\b|\\bday trad\\w+|\\bswing\\b|\\bquick (?:profit|money|gain)s?\\b|\\bsell (?:it |them )?(?:tomorrow|next (?:week|month))\\b|குறுகிய கால")
    private fun years(q: String): Double? = time.find(q)?.let { m -> m.groupValues[1].toDouble() / when (m.groupValues[2].lowercase().take(1)) { "m", "ம" -> 12.0; "w" -> 52.0; "d" -> 365.0; else -> 1.0 } } ?: if (soon.containsMatchIn(q)) 0.5 else null

    // ---- what is meant ----
    private val invest = r("\\binvest(?:ing|ment|ments)?\\b|\\bportfolio\\b|முதலீடு|இன்வெஸ்ட்")
    private val shares = r("\\b(?:stocks?|shares?|equity|equities|share market|stock market)\\b|பங்கு|ஷேர்|ஸ்டாக்")
    private val choose = r("\\b(?:which|what|suggest|recommend|pick|choose|find|give|show|tell|list|best|good|top|any|some)\\b.*\\b(?:stocks?|shares?|compan(?:y|ies))\\b.*\\b(?:buy|buying|invest\\w*|pick|purchase|hold|long[- ]term|\\d+ years?)\\b|\\b(?:suggest|recommend|pick|choose)\\b.*\\b(?:stocks?|shares?)\\b|\\bwhere (?:should|can|do|could|shall) i invest\\b|\\b(?:best|good|right) (?:stocks?|shares?)(?: (?:today|now|for me|in india))*$|\\b(?:buy|invest in) (?:some |good |a few )?(?:stocks|shares) (?:today|now)\\b|எந்த (?:பங்கு|ஷேர்|ஸ்டாக்)")
    /** Then it is about other things, or about what a word means. */
    private val other = r("\\b(?:mutual funds?|index funds?|sips?|etfs?|fds?|fixed deposits?|recurring deposits?|ppf|nps|gold|silver|bonds?|real estate|property|land|crypto\\w*|bitcoin|insurance|us stocks?|american|options?|futures|f&o|loans?|business|startups?)\\b|தங்க|நிலம்|வீடு")
    private val general = r("\\b(?:what does|what is (?:an? |the )?(?:investment|investing|stock|share)|meaning|definition|define|explain|difference|how (?:do|does|to|can|much)|will (?:it|this|that) (?:grow|become)|grow|interest|cagr|compound\\w*|percent|returns? of|invested|gainers?|losers?|who|why|when|kernel|out of stock|in stock|photos?|screen|file)\\b|%")

    // ---- other shares than before ----
    private val share = r("\\b(?:stocks?|shares?|compan(?:y|ies)|equit(?:y|ies))\\b|பங்கு|ஷேர்|ஸ்டாக்|நிறுவன|கம்பெனி")
    private val surelyShare = r("\\b(?:stocks?|shares?)\\b|பங்கு|ஷேர்|ஸ்டாக்")
    /** The words that ask for others, or that say that it is always the same. */
    private val elseWord = r("\\b(?:others?|another|different|differently|else|alternatives?|alternatively|besides|apart from|vera|veru|verey?|innoru)\\b|\\b(?:next|new|more|fresh) (?:\\w+ )?(?:stocks?|shares?|compan(?:y|ies)|suggestions?|options?|names?|picks?|ideas?|choices?|ones?|recommendations?)\\b|\\b(?:one|two|three|some|any|few) more\\b(?! (?:days?|weeks?|months?|years?|times?|minutes?|hours?|things?)\\b)|\\bmore (?:please|of them)\\b|" +
        "\\b(?:same|only (?:one|these|those|that|this)|always (?:\\w+ )?(?:one|this|that|these|those)|not (?:these|those|this|that|the same)|(?:don't|do not) (?:want|like|need) (?:these|those|this|that|them|it))\\b|" +
        "(?<!\\p{L})(?:வேற|வேறு|வேறெ|வேறொரு|இன்னொரு|இன்னும்|மற்ற|மத்த|மாற்று|புதிய|புதுசா|அதே|ஒரே|தவிர|தவிர்த்து|இல்லாம)")
    /** Without a plan before it, only this says that shares are to be suggested. */
    private val suggest = r("\\b(?:suggest\\w*|recommend\\w*|pick|choose|any other|some other|what other|which other|what else|give|tell|telling|show|find|buy|invest\\w*|sollu\\w*|kudu\\w*)\\b|சொல்|பரிந்துரை|வாங்க|காட்டு|கொடு|இருக்கா|முதலீடு")
    /** Then the words are about something else, however the rest reads. */
    private val optionWord = r("\\boptions?\\b")
    private val notOthers = r("\\b(?:is .*better|how much|how many|price|prices|news|details?|about (?:it|them|these|those|this|that|the)|worth|value|sell|sold|i (?:have|own|hold)|my (?:other|shares|stocks|portfolio))\\b|விலை|என்றால் என்ன|விற்")
    private val otherWords = ("others other another different differently else more next new fresh alternative alternatives alternatively besides apart from beyond something anything some any few one ones two three four five all both each same always only every everytime single twice suggestion suggestions suggest suggesting suggested recommendation recommendations " +
        "recommend recommending recommended option options pick picks picked picking choice choices choose choosing name names naming idea ideas tell telling told tells find finding look looking for please what which who whom whose there are is was were could would should may might will shall can i you he we us they these those them it its i'm im you're youre i've already said say saying keep keeps getting get giving gives gave given give gets repeat repeating repeats repeated don't dont doesn't didn't not no yes " +
        "do does did like likes list good best better great top nice long-term also too again have has had need want wants wanted buy buying hold holding purchase check search show see today now currently yet still time times why because of in on with than that this the a an and or but so then ok okay hey hi hello thunai thanks thank just really very well be been come up my me your answer answers your's question asked ask asking if when once last first second previous earlier before except i'd let let's go ahead market equity equities long term years year apart " +
        "make making makes made work working works " +
        "vera veru vere verey innoru sollu sollunga solunga soll iruka irukka irukkaa ethavathu ethavadhu edhavadhu edavathu etavatu stock-u kudu kudunga venum vendum stocku").split(' ').toSet()
    private val tamilVague = r("^(?:சரி,? |ஓகே,? )?(?:வேற|வேறு|வேறொரு|இன்னொரு|மற்ற|மத்த|இதை(?:த்)? தவிர|இது இல்லாம\\p{M}*)(?:\\s+(?:வேற|வேறு|ஏதாவது|எதாவது|ஏதாச்சும்|எதாச்சும்|ஒன்று|ஒண்ணு|ஒன்னு|என்ன|எது|பரிந்துரை\\S*|யோசனை\\S*|ஆலோசனை\\S*|சஜஷன்\\S*|ஆப்ஷன்\\S*|சொல்\\S*|சொல்லு\\S*|கொடு\\S*|காட்டு\\S*|இருக்கா|இருக்கிறதா|இருக்கு|உண்டா|வேண்டும்|வேணும்|தாங்க|தா))+$")

    /**
     * "Any other stocks?", "always the same shares!", "another suggestion": the plan [before] once more, with other companies. [after] says that the plan was the very last thing:
     * only then can "something else" mean shares. What was picked before isn't known here, see [Lookup.Plan.leaving].
     */
    fun others(question: String, before: Lookup.Plan?, after: Boolean = false): Lookup.Plan? {
        val q = digits(question.trim().trimEnd('?', '.', '!', ' '))
        if (q.length !in 4..140 || '\n' in q || "://" in q || !elseWord.containsMatchIn(q) || other.containsMatchIn(q.replace(optionWord, "")) || notOthers.containsMatchIn(q)) return null
        val sectors = sectors(q); val about = share.containsMatchIn(q) || sectors.isNotEmpty() && before != null
        val sure = surelyShare.containsMatchIn(q) && suggest.containsMatchIn(q)
        if (!(about && before != null) && !sure && !after) return null
        val amount = moneyIn(q).lastOrNull(); val years = years(q); val without = without(q)
        // "How are IT and other stocks doing?" or "What is another word for share?" have words that no such wish has
        if (!Regex("[\\u0b80-\\u0bff]").containsMatchIn(q)) {
            var rest = amount?.let { q.removeRange(it.first) } ?: q
            rest = soon.replace(time.replace(rest, " "), " ")
            Companies.inside(rest).asReversed().forEach { m -> if (m.of.any { it.symbol in without }) rest = rest.removeRange(m.at) }
            for (s in sectors) rest = s.said.replace(rest, " ")
            if (rest.replace('’', '\'').split(Regex("[^\\p{L}\\p{M}\\p{N}'-]+")).any { it.isNotEmpty() && it.lowercase() !in otherWords && it.lowercase() !in around && it != "IT" }) return null
        } else if (!about && !tamilVague.containsMatchIn(q)) return null
        // a question about one company stays one
        if (Companies.inside(q).any { m -> m.of.none { it.index } && m.of.first().symbol !in without }) return null
        return Lookup.Plan(amount?.second ?: before?.amount, years ?: before?.years, sectors.ifEmpty { before?.sectors.orEmpty() }, before?.without.orEmpty() + without, other = true)
    }

    fun of(question: String): Lookup.Plan? {
        val q = digits(question.trim().trimEnd('?', '.', '!', ' '))
        if (q.length !in 8..260 || '\n' in q || "://" in q) return null
        val amount = moneyIn(q).lastOrNull()?.second
        val asks = if (amount != null) invest.containsMatchIn(q) || shares.containsMatchIn(q) else choose.containsMatchIn(q)
        if (!asks || other.containsMatchIn(q) || general.containsMatchIn(q)) return null
        val named = Companies.inside(q); val without = without(q)
        // "Should I buy ITC?" is a question about ITC
        if (named.any { m -> m.of.none { it.index } && m.of.first().symbol !in without }) return null
        return Lookup.Plan(amount, years(q), sectors(q), without)
    }

    private fun sectors(q: String): Set<Sector> = Sector.entries.filter { it.said.containsMatchIn(q) || it == Sector.It && Regex("\\bIT\\b").containsMatchIn(q) }.toSet()

    private val leaveOut = r("\\b(?:without|except|excluding|not|leave out|skip|other than|instead of|remove|no)\\b")
    private fun without(q: String): List<String> {
        val from = leaveOut.find(q)?.range?.last ?: return emptyList()
        return Companies.inside(q).filter { it.at.first > from }.flatMap { m -> m.of.map { it.symbol } }
    }

    private val around = ("and for what if i have had about how only just instead make it then also now with rupees rupee rs inr ok okay please year years yrs month months week weeks day days in sector sectors stocks stock shares share companies company the a an of to today " +
        "invest investing investment want put would is that this but no not without except excluding leave out skip other than remove or i'd let's say need do can you give show me my got same plan again once more long term short from budget money amount as be will k thousand lakh lakhs so").split(' ').toSet()

    /** "And for 1,000?", "only IT", "without Infosys" or "I need it in 2 years" after a plan. */
    fun followUp(question: String, before: Lookup.Plan?): Lookup.Plan? {
        val q = digits(question.trim().trimEnd('?', '.', '!', ' '))
        if (before == null || q.length > 90 || general.containsMatchIn(q.replace(r("\\bhow about\\b"), ""))) return null
        val amount = moneyIn(q).lastOrNull(); val years = years(q); val sectors = sectors(q); val without = without(q)
        if (amount == null && years == null && sectors.isEmpty() && without.isEmpty()) return null
        var rest = amount?.let { q.removeRange(it.first) } ?: q
        rest = soon.replace(time.replace(rest, " "), " "); Companies.inside(rest).asReversed().forEach { m -> if (m.of.any { it.symbol in without }) rest = rest.removeRange(m.at) }
        for (s in sectors) rest = s.said.replace(rest, " ")
        if (rest.split(Regex("[^\\p{L}\\p{M}\\p{N}']+")).any { it.isNotEmpty() && it.lowercase() !in around && it != "IT" }) return null
        return Lookup.Plan(amount?.second ?: before.amount, years ?: before.years, sectors.ifEmpty { before.sectors }, before.without + without).also { it.follows = true }
    }

    /** The plan that the last of the [earlier] questions was about. */
    fun before(earlier: List<String>): Lookup.Plan? = earlier.takeLast(8).fold(null as Lookup.Plan?) { b, q -> others(q, b) ?: of(q) ?: followUp(q, b) ?: b?.takeIf { WebQuestion.of(q) == null || Companies.inside(q).isNotEmpty() } }

    /** Whether the last of the [earlier] questions was answered with a plan. */
    fun wasLast(earlier: List<String>): Boolean = earlier.lastOrNull()?.let { q -> val b = before(earlier.dropLast(1)); others(q, b, b != null && wasLast(earlier.dropLast(1))) ?: of(q) ?: followUp(q, b) } != null

    /** A company named after a plan, "What about ITC?" or "Why not Infosys?", is judged in the same way. */
    fun company(question: String, before: Lookup.Plan?): Lookup.Share? {
        val q = question.trim().trimEnd('?', '.', '!', ' ')
        if (before == null || q.length > 60 || !r("^(?:and|what about|how about|why(?: not)?|is|should i|also|then)\\b").containsMatchIn(q)) return null
        val m = Companies.inside(q).filter { c -> c.of.none { it.index } }.ifEmpty { return null }
        var rest = q; m.asReversed().forEach { rest = rest.removeRange(it.at) }
        if (rest.lowercase().split(Regex("[^\\p{L}]+")).any { it.isNotEmpty() && it !in "and what about how why not is should i also then buy a good stock share now today did you pick take the or".split(' ') }) return null
        return Lookup.Share(m[0].name, listOf(StockFact.Advice), m.drop(1).map { it.name }.distinct().take(2))
    }
}
