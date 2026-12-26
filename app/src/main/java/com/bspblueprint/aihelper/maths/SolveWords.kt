package com.bspblueprint.aihelper.maths

/**
 * Word problems of the common kinds: percentages, profit, interest, shares, work, speed, areas, angles, averages. A kind is taken only when its words are there,
 * every number in the question has its place in it, and nothing in it hints at more. Anything else goes to the model.
 */
internal class SolveWords(question: String, private val say: Say) {
    enum class Kind { Money, Percent, Area, Degrees, Years, Months, Days, Hours, Minutes, Speed, Length, Plain }
    /** A number of the question with what stands around it. [unit] is as it will be shown. */
    class Fact(val v: Exact, val kind: Kind, val unit: String, val from: Int, val to: Int, val decimal: Boolean)

    private val q: String = MathText.digits(MathText.plain(question)).lowercase().replace(Regex("(?<=[0-9]),(?=[0-9]{2,3}(?![0-9]))"), "").replace('’', '\'').replace(Regex("\\s+"), " ")
    private fun has(p: String) = Regex(p).containsMatchIn(q)
    /** The sentence, or the sentences, that ask. What is asked must stand there: elsewhere the same word can name what is known. */
    private val ask: String = q.split(Regex("(?<=[.?!])\\s+(?=[^0-9])")).filter { Regex("\\?|\\b(?:find|what|how|calculate|at what|work out|determine|which|explain|compute|give|show|tell|in how)\\b|காண்க|கண்டுபிடி|என்ன|எவ்வளவு|எத்தனை|கணக்கிடு|யாது").containsMatchIn(it) }.joinToString(" ").ifEmpty { q }
    private fun asks(p: String) = Regex(p).containsMatchIn(ask)
    /** True for "the area is 84": then it is known, not asked. */
    private fun known(p: String) = Regex("(?:$p)\\S*(?: of (?:\\w+ ){1,4}(?:is|are|was|=) ?| ?(?:is|are|was|=|:|of)? ?)(?:₹|rs\\.? ?)?[0-9]").containsMatchIn(q)
    private val pi: Pair<String, Exact>? = Regex("(?:π|\\bpi\\b)\\s*(?:=|is|as)\\s*(22/7|3\\.14[0-9]*)").find(q)?.groupValues?.get(1)?.let { it to Exact.read(it)!! } ?: Regex("(22/7|3\\.14)\\s+(?:for|as)\\s+(?:π|pi)").find(q)?.groupValues?.get(1)?.let { it to Exact.read(it)!! }
    private val facts: List<Fact> = run {
        val t = q.replace(Regex("(?:π|\\bpi\\b)\\s*(?:=|is|as)\\s*(?:22/7|3\\.14[0-9]*)|(?:22/7|3\\.14)\\s+(?:for|as)\\s+(?:π|pi)")) { " ".repeat(it.value.length) }
        NUMBER.findAll(t).mapNotNull { m ->
            val (money, digits, after) = m.destructured
            // 2 1/2 is two and a half
            val v = digits.split(' ').map { Exact.read(it) ?: return@mapNotNull null }.reduce { a, b -> a + b }
            val rest = t.substring(m.range.last + 1 - after.length)
            val (kind, unit) = if (money.isNotEmpty()) Kind.Money to "₹" else UNITS.firstOrNull { it.first.containsMatchIn(rest) }?.let { it.second to when (it.third) { "days" -> say("days", "நாட்கள்"); "hours" -> say("hours", "மணி நேரம்"); "minutes" -> say("minutes", "நிமிடங்கள்"); else -> it.third } } ?: (Kind.Plain to "")
            Fact(v, kind, unit, m.groups[2]!!.range.first, m.groups[2]!!.range.last + 1, '.' in digits)
        }.toList()
    }
    private fun of(k: Kind) = facts.filter { it.kind == k }
    /** True when the facts are just these, in any order. */
    private fun only(vararg k: Kind) = facts.map { it.kind }.sorted() == k.toList().sorted()
    private val decimals = facts.any { it.decimal }

    // ---------- how numbers are shown ----------

    private fun n(v: Exact) = if (v.isWhole) v.show() else if (v.isShort) v.show(decimal = true) else v.show()
    /** Paise for money: ₹33.33. */
    private fun rs(v: Exact) = (if (v.sign < 0) "-" else "") + "₹" + v.abs().show(decimal = true, rounded = true, indian = true)
    private fun about(v: Exact) = if (v.isShort) n(v) else say("about ", "ஏறக்குறைய ") + v.show(decimal = true, rounded = true)
    private fun eq(v: Exact) = if (v.isShort) "= " else "≈ "
    private fun d(v: Exact) = if (v.isShort) n(v) else v.show(decimal = true, rounded = true)
    private fun rupees(v: Exact) = v.show(decimal = true, rounded = true, indian = true)
    private val hundred = Exact.of(100)
    private fun solution(given: String, find: String, answer: String, check: String, vararg steps: Step?) = Solution(say, given, find, steps.filterNotNull(), answer, check)

    /** The first kind that fits, or null. */
    fun solve(): Solution? {
        if (facts.isEmpty() || facts.size > 14 || q.length > 420) return null
        return interest() ?: growth() ?: profit() ?: discount() ?: change() ?: percent() ?: remainder() ?: ratio() ?: angles() ?: shapes() ?: work() ?: speed() ?: price() ?: statistics() ?: chance()
    }

    // ---------- money ----------

    private fun interest(): Solution? {
        val simple = has("\\bsimple interest\\b|தனி ?வட்டி"); val compound = has("\\bcompound(?:ed)?\\b|கூட்டு ?வட்டி")
        if (simple == compound || has("\\bdifference\\b|\\bfirst year\\b|\\bnext\\b|\\binstal|\\brepa|\\bdouble|\\btwice|\\btreble|\\btriple|\\btimes itself|வித்தியாச|இரு ?மடங்கு")) return null
        val money = of(Kind.Money).ifEmpty { of(Kind.Plain).filter { it.v > hundred } }; val rate = of(Kind.Percent); val time = facts.filter { it.kind == Kind.Years || it.kind == Kind.Months }
        if (money.size + rate.size + time.size != facts.size || time.size > 1 || rate.size > 1) return null
        val t = time.singleOrNull()?.let { if (it.kind == Kind.Months) it.v / Exact.of(12) else it.v }; val r = rate.singleOrNull()?.v
        val years = time.singleOrNull()?.let { if (it.kind == Kind.Months) say("${n(it.v)} months = ${n(t!!)} year${if (t == Exact.ONE) "" else "s"}", "${n(it.v)} மாதங்கள் = ${n(t!!)} ஆண்டு") else say("${n(it.v)} year${if (it.v == Exact.ONE) "" else "s"}", "${n(it.v)} ஆண்டுகள்") } ?: ""
        val si = say("simple interest", "தனிவட்டி")
        val becomes = has("\\bbecomes?\\b|\\bamounts? to\\b|\\bamount (?:of|is|will be)\\b|\\bget back\\b|\\bgrows? to\\b|\\bto (?:₹|rs)|ஆகும்|தொகை")
        val formula = say("Simple interest is the same for every year: I = (P × R × T)/100, where P is the money lent, R the rate and T the years", "தனிவட்டி ஒவ்வோர் ஆண்டும் ஒரே அளவு: I = (P × R × T)/100. P அசல், R வட்டி வீதம், T ஆண்டுகள்")
        if (simple && money.size == 1 && r != null && t != null) {
            val p = money[0].v
            // "gets ₹1,200 as interest": then the sum is asked for
            val turned = has("\\binvest\\w*[^.]*\\?|\\bhow much (?:money )?(?:did|does|should|must|was)\\b|\\bas interest\\b|\\binterest (?:of|is|was|=) (?:₹|rs)|\\b(?:gets?|got|earns?|earned|yields?|gives?|gave|receives?|received|pays?|paid) (?:an? )?(?:₹|rs|simple interest of|interest of)")
            if (has("\\b(?:what|which|find the) (?:sum|principal)\\b|\\bprincipal\\b[^.]*\\?|அசலைக்|அசல் என்ன|அசல் எவ்வளவு") && !has("\\bprincipal (?:of|is|=)")) {
                // what sum gives this interest, or this amount
                val amount = becomes && !has("\\binterest (?:of|is) (?:₹|rs)")
                val sum = if (amount) p * hundred / (hundred + r * t) else p * hundred / (r * t); val i = sum * r * t / hundred
                return solution("${if (amount) say("amount", "மொத்தத் தொகை") else si} ${rs(p)}, ${say("rate", "வட்டி வீதம்")} ${n(r)}%, $years", say("the sum P", "அசல் P"), rs(sum), say("interest on ${rs(sum)} is ${rs(i)}", "${rs(sum)}-க்கு வட்டி ${rs(i)}") + if (amount) ", ${rs(sum)} + ${rs(i)} = ${rs(p)}." else ".",
                    Step(say("Find the interest on ₹100 first: ${n(r)}% for ${n(t)} years", "முதலில் ₹100-க்கு வட்டி: ஆண்டுக்கு ${n(r)}%, ${n(t)} ஆண்டுகள்"), "${n(r)} × ${n(t)} = ${n(r * t)}"),
                    if (amount) Step(say("So ₹100 becomes ₹100 plus its interest", "எனவே ₹100, வட்டியுடன் சேர்ந்து"), "100 + ${n(r * t)} = ${n(hundred + r * t)}") else null,
                    Step(say("Each ₹${if (amount) n(hundred + r * t) else n(r * t)} comes from ₹100, so divide by it and multiply by 100", "ஒவ்வொரு ₹${if (amount) n(hundred + r * t) else n(r * t)}-ம் ₹100-லிருந்து வருகிறது, எனவே அதனால் வகுத்து 100 ஆல் பெருக்குக"), "${rupees(p)} ÷ ${n(if (amount) hundred + r * t else r * t)} × 100 = ${rupees(sum)}"))
            }
            if (turned || !asks("interest|amount|வட்டி|தொகை")) return null
            val i = p * r * t / hundred
            return solution("P = ${rs(p)}, R = ${n(r)}% ${say("a year", "(ஓர் ஆண்டுக்கு)")}, T = $years", if (has("\\bamount\\b|மொத்தத் தொகை")) say("the simple interest and the amount", "தனிவட்டி, மொத்தத் தொகை") else say("the simple interest", "தனிவட்டி"), "$si = ${rs(i)}" + if (has("\\bamount\\b|மொத்த")) say(", amount = ", ", மொத்தத் தொகை = ") + rs(p + i) else "",
                say("one year's interest is ${n(r)}% of ${rs(p)} = ${rs(p * r / hundred)}, and × ${n(t)} gives ${rs(i)}.", "ஓர் ஆண்டு வட்டி ${rs(p * r / hundred)}, அதை ${n(t)} ஆல் பெருக்கினால் ${rs(i)}."),
                Step(formula, "I = (P × R × T)/100"), Step(say("Put the numbers in", "எண்களைப் போடுக"), "I = (${rupees(p)} × ${n(r)} × ${n(t)})/100 = ${rupees(i)}"),
                if (has("\\bamount\\b|மொத்த")) Step(say("The amount is the money lent plus the interest", "மொத்தத் தொகை = அசல் + வட்டி"), "${rupees(p)} + ${rupees(i)} = ${rupees(p + i)}") else null)
        }
        if (simple && money.size == 2 && (r == null) != (t == null)) {
            val p = money.maxByOrNull { if (becomes) -it.v.toDouble() else it.v.toDouble() }!!.v; val other = money.first { it.v != p }.v
            val i = if (becomes) other - p else other
            if (i.sign <= 0) return null
            val know = r ?: t!!; val x = i * hundred / (p * know)
            val first = if (becomes) Step(say("The interest is what came on top: amount minus the money lent", "வட்டி = மொத்தத் தொகை - அசல்"), "${rupees(other)} - ${rupees(p)} = ${rupees(i)}") else null
            val given = "P = ${rs(p)}, " + (if (becomes) say("amount = ", "மொத்தத் தொகை = ") else "I = ") + rs(other) + ", " + if (r != null) "R = ${n(r)}%" else "T = $years"
            val check = say("with ${n(x)}${if (r == null) "%" else " years"} the interest is ", "${n(x)}${if (r == null) "%" else " ஆண்டுகள்"} என்றால் வட்டி ") + "(${rupees(p)} × ${n(r ?: x)} × ${n(t ?: x)})/100 = ${rupees(i)}."
            return solution(given, if (r == null) say("the rate R", "வட்டி வீதம் R") else say("the time T", "காலம் T"), if (r == null) say("${n(x)}% a year", "ஆண்டுக்கு ${n(x)}%") else say("${n(x)} years", "${n(x)} ஆண்டுகள்"), check, first,
                Step(formula, "I = (P × R × T)/100"),
                Step(if (r == null) say("Turn it round to get R: multiply by 100, divide by P and T", "R-ஐப் பெற: 100 ஆல் பெருக்கி, P, T ஆல் வகுக்க") else say("Turn it round to get T: multiply by 100, divide by P and R", "T-ஐப் பெற: 100 ஆல் பெருக்கி, P, R ஆல் வகுக்க"), "${rupees(i)} × 100 ÷ (${rupees(p)} × ${n(know)}) = ${n(x)}"))
        }
        if (compound && money.size == 1 && r != null && t != null && asks("interest|amount|வட்டி|தொகை|\\bhow much\\b|\\bpay\\b") && !has("\\bat what\\b|\\bwhat rate\\b|\\bprincipal\\b[^.]*\\?|\\bfind the (?:principal|sum|rate|time)\\b|\\bwhat sum\\b|\\bbecomes?\\b|\\bamounts to\\b|\\bdid \\w+ (?:invest|borrow|lend)|\\bas (?:compound )?interest\\b|\\binterest (?:of|is|was|=) (?:₹|rs)")) {
            val times = if (has("half[- ]?yearly|semi[- ]?annual|every (?:6|six) months|அரையாண்டு")) 2 else if (has("quarterly|காலாண்டு")) 4 else 1
            return compound(money[0].v, r, t, times, true, years)
        }
        return null
    }

    private fun compound(p: Exact, r: Exact, t: Exact, times: Int, money: Boolean, years: String): Solution? {
        val periods = t * Exact.of(times); if (!periods.isWhole || periods > Exact.of(12) || periods.sign <= 0) return null
        val m = periods.toInt(); val rate = r / Exact.of(times)
        val f = (hundred + rate) / hundred; val a = p * f.pow(m)!!
        fun s(v: Exact) = if (money) rupees(v) else v.show(decimal = true, rounded = true)
        val each = if (times == 1) say("year", "ஆண்டு") else if (times == 2) say("half-year", "அரையாண்டு") else say("quarter", "காலாண்டு")
        val steps = mutableListOf<Step>()
        if (times > 1) steps += Step(say("The interest is added every $each, so take $m $each${if (m > 1) "s" else ""}, each with ${n(r)}% ÷ $times", "ஒவ்வொரு ${each}ம் வட்டி சேர்க்கப்படுவதால், $m முறை, ஒவ்வொன்றுக்கும் ${n(r)}% ÷ $times"), "${n(r)}% ÷ $times = ${n(rate)}%")
        if (m <= 3) { var now = p; for (i in 1..m) { val x = now * rate / hundred
            steps += Step(if (i == 1) say("Interest for ${if (m == 1) "the" else "the first"} $each: ${n(rate)}% of ${s(now)}, added to it", "முதல் $each வட்டி: ${s(now)}-இல் ${n(rate)}%, அதனுடன் சேர்க்க") else say("The next $each earns interest on the new amount, because the interest was added", "அடுத்த $each புதிய தொகைக்கு வட்டி, ஏனெனில் வட்டி அசலுடன் சேர்ந்துவிட்டது"), "${s(now)} × ${n(rate)}/100 = ${s(x)}\n${s(now)} + ${s(x)} = ${s(now + x)}"); now += x } }
        else { steps += Step(say("Every $each the money is multiplied by the same number, because the interest is added to it", "ஒவ்வொரு ${each}ம் வட்டி சேர்வதால், தொகை ஒரே எண்ணால் பெருக்கப்படுகிறது"), "1 + ${n(rate)}/100 = ${n(f)}"); steps += Step(say("Do that $m times", "இதை $m முறை செய்க"), "${s(p)} × ${n(f)}${Ex.raised(m)} = ${s(a)}") }
        steps += Step(say("The compound interest is the amount minus the money at the start", "கூட்டுவட்டி = மொத்தத் தொகை - அசல்"), "${s(a)} - ${s(p)} = ${s(a - p)}")
        return solution("P = ${rs(p)}, R = ${n(r)}% ${say("a year", "(ஓர் ஆண்டுக்கு)")}, T = $years" + if (times == 2) say(", interest added every half-year", ", அரையாண்டுக்கு ஒருமுறை வட்டி") else if (times == 4) say(", interest added every quarter", ", காலாண்டுக்கு ஒருமுறை வட்டி") else "", say("the amount and the compound interest", "மொத்தத் தொகை, கூட்டுவட்டி"),
            say("compound interest = ${rs(a - p)}, amount = ${rs(a)}", "கூட்டுவட்டி = ${rs(a - p)}, மொத்தத் தொகை = ${rs(a)}"), say("the formula P × (1 + R/100)ⁿ gives the same: ", "P × (1 + R/100)ⁿ என்ற சூத்திரமும் இதையே தருகிறது: ") + "${s(p)} × ${n(f)}${if (m > 1) Ex.raised(m) else ""} = ${s(a)}.", *steps.toTypedArray())
    }

    private fun growth(): Solution? {
        val time = of(Kind.Years).singleOrNull()?.v ?: return null; val r = of(Kind.Percent).singleOrNull()?.v ?: return null
        if (facts.size != 3 || !has("\\b(?:every|each|per|a) year\\b|\\bannual(?:ly)?\\b|\\bper annum\\b|\\byearly\\b|ஆண்டுதோறும்|ஒவ்வொரு ஆண்டும்")) return null
        if (!has("\\bafter\\b|\\bin [0-9]+ years\\b|\\b[0-9]+ years (?:later|from now|hence)\\b|பிறகு|பின்") || has("\\bago\\b|\\bbefore\\b|\\binterest\\b|\\bwas\\b.*\\bnow\\b|\\bfirst\\b|முன்பு")) return null
        val up = has("\\b(?:grow|increas|ris|gain)\\w*|அதிகரி|உயர்"); val down = has("\\b(?:depreciat|decreas|fall|reduc|los|declin)\\w*|குறை")
        if (up == down || !time.isWhole || time > Exact.of(5)) return null
        val f = facts.single { it.kind != Kind.Years && it.kind != Kind.Percent }; val money = f.kind == Kind.Money; val p = f.v
        fun s(v: Exact) = if (money) rupees(v) else v.show(decimal = true, rounded = true)
        val steps = mutableListOf<Step>(); var now = p
        for (i in 1..time.toInt()) { val x = now * r / hundred; val next = if (up) now + x else now - x
            steps += Step(if (i == 1) say("${n(r)}% of the number at the start is what ${if (up) "comes" else "goes"} in the first year, so ${if (up) "add" else "take away"} it", "முதல் ஆண்டு மாற்றம்: தொடக்க எண்ணின் ${n(r)}%, அதை${if (up) "க் கூட்டுக" else "க் கழிக்க"}") else say("In year $i take ${n(r)}% of the new number, not of the first one", "ஆண்டு $i: புதிய எண்ணின் ${n(r)}% (முதல் எண்ணின் அல்ல)"), "${s(now)} × ${n(r)}/100 = ${s(x)}\n${s(now)} ${if (up) "+" else "-"} ${s(x)} = ${s(next)}"); now = next }
        val k = if (up) (hundred + r) / hundred else (hundred - r) / hundred
        val a = (if (money) rs(now) else now.show(decimal = true, rounded = true))
        return solution("${if (money) rs(p) else n(p)}, ${if (up) say("${n(r)}% more", "${n(r)}% அதிகம்") else say("${n(r)}% less", "${n(r)}% குறைவு")} ${say("every year", "ஒவ்வோர் ஆண்டும்")}", say("the value after ${n(time)} years", "${n(time)} ஆண்டுகளுக்குப் பிறகு மதிப்பு"), a, "${s(p)} × ${n(k)}${if (time > Exact.ONE) Ex.raised(time.toInt()) else ""} = ${s(now)}.", *steps.toTypedArray())
    }

    private val buys = "(?:\\bb(?:uy|ought)\\w*|\\bpurchas\\w*|\\bcost price\\b|\\bc\\.?p\\.?\\b|வாங்கி\\S*|அடக்க விலை|வாங்கிய விலை)"
    private val sells = "(?:\\bs(?:ell|old)\\w*|\\bselling price\\b|\\bs\\.?p\\.?\\b|விற்\\S*|விற்பனை விலை|விற்ற விலை)"
    private fun profit(): Solution? {
        if (has("\\b(?:discount|marked|mark|each|dozen|repair|overhead|transport|per (?:kg|dozen|piece)|and (?:the )?other|another|both|respectively|more|extra|gst|tax|100 articles)\\b|தள்ளுபடி|செலவ")) return null
        if (!has("$buys|$sells")) return null
        val gain = has("\\b(?:profit|gain)\\w*|லாப|இலாப"); val loss = has("\\bloss\\b|நட்ட|நஷ்ட")
        if (!gain && !loss) return null
        val money = of(Kind.Money).ifEmpty { of(Kind.Plain) }; val pc = of(Kind.Percent).singleOrNull()?.v
        if (money.size + of(Kind.Percent).size != facts.size) return null
        if (money.size == 2 && pc == null) {
            // which one was paid, and which one was got: each number belongs to the word next to it
            fun near(f: Fact, p: String) = Regex(p).findAll(q).minOfOrNull { m -> if (m.range.last < f.from) f.from - m.range.last else if (m.range.first >= f.to) m.range.first - f.to else 0 } ?: 999
            // "bought for ₹40 and sold for ₹50", in Tamil "ரூ.40க்கு வாங்கி ரூ.50க்கு விற்றால்"
            val costs = money.map { near(it, buys) - near(it, sells) }
            val order = if (say.tamil) money.map { f -> q.substring(f.to).let { r -> Regex(buys).find(r)?.range?.first ?: 999 } - q.substring(f.to).let { r -> Regex(sells).find(r)?.range?.first ?: 999 } } else money.map { f -> val b = q.take(f.from); Regex(sells).findAll(b).lastOrNull().let { it?.range?.first ?: -1 } - Regex(buys).findAll(b).lastOrNull().let { it?.range?.first ?: -1 } }
            val c = money.indices.filter { order[it] < 0 }.singleOrNull() ?: return null
            if (order[1 - c] <= 0 && costs[1 - c] <= costs[c]) return null
            val cp = money[c].v; val sp = money[1 - c].v; if (cp == sp || cp.isZero) return null
            val up = sp > cp; val diff = (sp - cp).abs(); val x = diff * hundred / cp
            val name = if (up) say("profit", "லாபம்") else say("loss", "நட்டம்")
            val percent = has("%|percent|சதவீத|சதவிகித|விழுக்காடு")
            return solution(say("cost price ", "வாங்கிய விலை ") + rs(cp) + say(", selling price ", ", விற்ற விலை ") + rs(sp), if (percent) say("the $name percent", "$name சதவீதம்") else say("the $name", name), if (percent) "$name = ${about(x)}%" else "$name = ${rs(diff)}",
                if (percent) say("${d(x)}% of ${rs(cp)} is ${rs(diff)}, and ", "${rs(cp)}-இல் ${d(x)}% = ${rs(diff)}, ") + "${rupees(cp)} ${if (up) "+" else "-"} ${rupees(diff)} = ${rupees(sp)}." else "${rupees(cp)} ${if (up) "+" else "-"} ${rupees(diff)} = ${rupees(sp)}.",
                Step(if (up) say("It was sold for more than it cost, so there is a profit: selling price minus cost price", "விற்ற விலை அதிகம், எனவே லாபம்: விற்ற விலை - வாங்கிய விலை") else say("It was sold for less than it cost, so there is a loss: cost price minus selling price", "விற்ற விலை குறைவு, எனவே நட்டம்: வாங்கிய விலை - விற்ற விலை"), if (up) "${rupees(sp)} - ${rupees(cp)} = ${rupees(diff)}" else "${rupees(cp)} - ${rupees(sp)} = ${rupees(diff)}"),
                if (percent) Step(say("The percent is always counted on the cost price, so divide the $name by it and multiply by 100", "சதவீதம் எப்போதும் வாங்கிய விலையில் கணக்கிடப்படும்: $name ÷ வாங்கிய விலை × 100"), "${rupees(diff)} ÷ ${rupees(cp)} × 100 ${eq(x)}${d(x)}") else null)
        }
        if (money.size == 1 && pc != null && gain != loss) {
            val m = money[0].v; val k = if (gain) hundred + pc else hundred - pc; if (k.sign <= 0) return null
            val asksCost = has("\\b(?:what|find)\\b[^.?]*\\bcost price\\b|\\bcost price\\b[^.]*\\?|\\bhow much (?:did|had) \\w+ (?:buy|pay)|வாங்கிய விலை (?:என்ன|எவ்வளவு|காண்க)|வாங்கிய விலையை|அடக்க விலை (?:என்ன|காண்க)|அடக்க விலையை"); val asksSelling = has("\\b(?:what|find|at what)\\b[^.?]*\\b(?:selling price|sell)\\b|\\bselling price\\b[^.]*\\?|\\bfor how much\\b|விற்ற விலை (?:என்ன|எவ்வளவு|காண்க)|விற்ற விலையை|விற்பனை விலை (?:என்ன|காண்க)|விற்பனை விலையை")
            if (asksCost == asksSelling) return null
            val name = if (gain) say("profit", "லாபம்") else say("loss", "நட்டம்"); val sign = if (gain) "+" else "-"
            if (asksCost) { val cp = m * hundred / k; val x = cp * pc / hundred
                return solution(say("selling price ", "விற்ற விலை ") + rs(m) + ", $name ${n(pc)}%", say("the cost price", "வாங்கிய விலை"), rs(cp), say("${n(pc)}% of ${rs(cp)} is ${rs(x)}, and ", "${rs(cp)}-இல் ${n(pc)}% = ${rs(x)}, ") + "${rupees(cp)} $sign ${rupees(x)} = ${rupees(m)}.",
                    Step(say("The $name is counted on the cost price. So take the cost price as 100%, and the selling price is", "$name வாங்கிய விலையில் கணக்கிடப்படும். வாங்கிய விலை 100% என்றால், விற்ற விலை"), "100% $sign ${n(pc)}% = ${n(k)}%"),
                    Step(say("${n(k)}% is ${rs(m)}, so divide to get 1%", "${n(k)}% = ${rs(m)}, எனவே 1% பெற வகுக்க"), "${rupees(m)} ÷ ${n(k)} = ${rupees(m / k)}"), Step(say("The cost price is 100 times that", "வாங்கிய விலை அதன் 100 மடங்கு"), "${rupees(m / k)} × 100 = ${rupees(cp)}")) }
            val x = m * pc / hundred; val sp = if (gain) m + x else m - x
            return solution(say("cost price ", "வாங்கிய விலை ") + rs(m) + ", $name ${n(pc)}%", say("the selling price", "விற்ற விலை"), rs(sp), say("${rupees(sp)} is ${n(k)}% of ${rupees(m)}: ", "${rupees(m)}-இல் ${n(k)}%: ") + "${rupees(m)} × ${n(k)}/100 = ${rupees(sp)}.",
                Step(say("The $name is ${n(pc)}% of the cost price", "$name = வாங்கிய விலையில் ${n(pc)}%"), "${rupees(m)} × ${n(pc)}/100 = ${rupees(x)}"), Step(if (gain) say("A profit means it was sold for more, so add it", "லாபம் என்றால் அதிகமாக விற்றது, எனவே கூட்டுக") else say("A loss means it was sold for less, so take it away", "நட்டம் என்றால் குறைவாக விற்றது, எனவே கழிக்க"), "${rupees(m)} $sign ${rupees(x)} = ${rupees(sp)}"))
        }
        return null
    }

    private fun discount(): Solution? {
        val pc = of(Kind.Percent).singleOrNull()?.v ?: return null; val m = (of(Kind.Money).ifEmpty { of(Kind.Plain) }).singleOrNull()?.v ?: return null
        if (facts.size != 2 || has("\\b(?:profit|gain|loss|cost price|successive|another|more|each|buys? \\w+ get)\\b|லாப|நட்ட")) return null
        val off = has("\\bdiscount|\\boff\\b|தள்ளுபடி"); val tax = has("\\bgst\\b|\\btax\\b|\\bvat\\b|வரி")
        if (off == tax) return null
        if (!asks("price|pay|cost|total|amount|discount|much|bill|விலை|எவ்வளவு|மொத்த|தள்ளுபடி|என்ன")) return null
        val back = has("\\bafter\\b[^.?]*\\b(?:discount|off)\\b|\\b(?:incl|with)\\w* (?:the )?(?:[0-9.]+ ?% )?(?:gst|tax|vat)|\\b(?:gst|tax|vat) (?:is )?included") && has("\\b(?:marked|original|list|first|before)\\b|குறித்த விலை (?:என்ன|காண்க)|குறித்த விலையை") && !has("\\bmarked (?:at|price (?:of|is|was)) (?:₹|rs)")
        val k = if (off) hundred - pc else hundred + pc; if (k.sign <= 0) return null; val sign = if (off) "-" else "+"
        val name = if (off) say("discount", "தள்ளுபடி") else say("tax", "வரி")
        if (back) { val p = m * hundred / k; val x = p * pc / hundred
            return solution(say("price after the $name ", "$name-க்குப் பின் விலை ") + rs(m) + ", $name ${n(pc)}%", say("the price before", "முந்தைய விலை"), rs(p), say("${n(pc)}% of ${rs(p)} is ${rs(x)}, and ", "${rs(p)}-இல் ${n(pc)}% = ${rs(x)}, ") + "${rupees(p)} $sign ${rupees(x)} = ${rupees(m)}.",
                Step(say("The $name is counted on the price before it. Take that as 100%; what is paid is then", "$name முந்தைய விலையில் கணக்கிடப்படும். அது 100% என்றால், செலுத்துவது"), "100% $sign ${n(pc)}% = ${n(k)}%"), Step(say("${n(k)}% is ${rs(m)}, so divide to get 1%", "${n(k)}% = ${rs(m)}, எனவே 1% பெற வகுக்க"), "${rupees(m)} ÷ ${n(k)} = ${rupees(m / k)}"), Step(say("The price before is 100 times that", "முந்தைய விலை அதன் 100 மடங்கு"), "${rupees(m / k)} × 100 = ${rupees(p)}")) }
        if (has("\\bafter\\b[^.?]*\\bdiscount\\b[^.?]*\\b(?:costs?|pays?|paid|sold)\\b (?:for )?(?:₹|rs)") || has("\\b(?:incl|with)\\w* (?:the )?(?:[0-9.]+ ?% )?(?:gst|tax|vat)|\\b(?:gst|tax|vat) (?:is )?included") || has("\\boriginal|\\bbefore\\b")) return null
        val x = m * pc / hundred; val p = if (off) m - x else m + x
        val justIt = off && has("\\b(?:what|find|how much)\\b[^.?]*\\bdiscount\\b") && !has("\\b(?:price|pay|cost)\\b[^.]*\\?")
        return solution(say("price ", "விலை ") + rs(m) + ", $name ${n(pc)}%", if (off) say("the discount and the price to pay", "தள்ளுபடி, செலுத்த வேண்டிய விலை") else say("the total to pay", "செலுத்த வேண்டிய மொத்தம்"), if (justIt) say("discount = ${rs(x)}, price to pay = ${rs(p)}", "தள்ளுபடி = ${rs(x)}, விலை = ${rs(p)}") else rs(p), say("${n(k)}% of ${rs(m)}: ", "${rs(m)}-இல் ${n(k)}%: ") + "${rupees(m)} × ${n(k)}/100 = ${rupees(p)}.",
            Step(say("${n(pc)}% means ${n(pc)} out of every 100. Find that part of the price", "${n(pc)}% என்றால் ஒவ்வொரு 100-க்கும் ${n(pc)}. விலையில் அந்தப் பகுதி"), "${rupees(m)} × ${n(pc)}/100 = ${rupees(x)}"), Step(if (off) say("A discount makes it cheaper, so take it away", "தள்ளுபடி விலையைக் குறைக்கும், எனவே கழிக்க") else say("The tax is paid on top, so add it", "வரி விலையுடன் சேரும், எனவே கூட்டுக"), "${rupees(m)} $sign ${rupees(x)} = ${rupees(p)}"))
    }

    /** "went up from A to B": by how much percent? */
    private fun change(): Solution? {
        if (facts.size != 2 || facts.any { it.kind == Kind.Percent } || facts[0].kind != facts[1].kind || !has("percent|%|சதவீத|சதவிகித") || !has("\\bfrom\\b.*\\bto\\b|லிருந்து") || has("\\b(?:marks|out of)\\b")) return null
        if (!has("\\b(?:increas|decreas|ris|rose|fell|fall|went|goes|drop|reduc|chang|grew|grow)\\w*|உயர்|குறை|அதிகரி")) return null
        val (a, b) = facts.map { it.v }; if (a.isZero || a == b) return null
        val up = b > a; val diff = (b - a).abs(); val x = diff * hundred / a; val money = facts[0].kind == Kind.Money
        fun s(v: Exact) = if (money) rs(v) else n(v)
        fun t(v: Exact) = if (money) rupees(v) else n(v)
        val name = if (up) say("increase", "அதிகரிப்பு") else say("decrease", "குறைவு")
        return solution(say("from ${s(a)} to ${s(b)}", "${s(a)}-லிருந்து ${s(b)}"), say("the percentage $name", "$name சதவீதம்"), "${about(x)}% $name", say("${d(x)}% of ${s(a)} is ${s(diff)}, and ", "${s(a)}-இல் ${d(x)}% = ${s(diff)}, ") + "${t(a)} ${if (up) "+" else "-"} ${t(diff)} = ${t(b)}.",
            Step(say("Find how much it changed", "எவ்வளவு மாறியது என்று கண்டுபிடிக்க"), if (up) "${t(b)} - ${t(a)} = ${t(diff)}" else "${t(a)} - ${t(b)} = ${t(diff)}"), Step(say("A change is counted on the old value, so divide by ${s(a)} and multiply by 100", "மாற்றம் பழைய மதிப்பில் கணக்கிடப்படும், எனவே ${s(a)}-ஆல் வகுத்து 100-ஆல் பெருக்குக"), "${t(diff)} ÷ ${t(a)} × 100 ${eq(x)}${d(x)}"))
    }

    /** "35% of 480", "what percent of 180 is 45". */
    private fun percent(): Solution? {
        if (facts.size != 2) return null
        Regex("([0-9.]+(?:/[0-9]+)?) ?(?:%|percent|per cent) of (?:₹|rs\\.? ?)?([0-9.]+)(?![0-9])(?: [a-z]+)?[ .?]*(?:explain.*|step.*|with .*|show .*)?$|([0-9.]+)\\S*(?: இல்| ல்| ல)? ([0-9.]+) ?% (?:என்ன|எவ்வளவு|காண்க|எத்தனை)").find(q)?.let { m ->
            if (!only(Kind.Percent, Kind.Plain) && !only(Kind.Percent, Kind.Money) && facts.none { it.kind == Kind.Percent } || !has("^(?:please |can you |explain |show |how |what |find |calculate |work out |tell |solve |step |to |do |is |me |i |the |value )*[0-9.]+(?:/[0-9]+)? ?(?:%|percent|per cent)|[஀-௿]")) return null
            val r = of(Kind.Percent).single().v; val f = facts.single { it.kind != Kind.Percent }; val x = f.v * r / hundred; val money = f.kind == Kind.Money
            fun s(v: Exact) = if (money) rs(v) else if (f.unit.isEmpty()) n(v) else "${n(v)} ${f.unit}"
            return solution(say("${n(r)}% of ${s(f.v)}", "${s(f.v)}-இல் ${n(r)}%"), say("its value", "அதன் மதிப்பு"), s(x), "${n(x)} ÷ ${n(f.v)} × 100 = ${n(r)}%.",
                Step(say("Percent means \u201cout of 100\u201d, so write ${n(r)}% as a fraction", "சதவீதம் என்றால் 100-இல் எத்தனை என்று பொருள், எனவே பின்னமாக எழுதுக"), "${n(r)}% = ${n(r)}/100"), Step(say("\u201cOf\u201d means times, so multiply", "அந்தப் பகுதியைப் பெறப் பெருக்குக"), "${n(f.v)} × ${n(r)}/100 = ${n(x)}"))
        }
        val m = Regex("(?:what|which) (?:%|percent(?:age)?) (?:of ([0-9.]+) (?:is|are) ([0-9.]+)|is ([0-9.]+) (?:of|out of) ([0-9.]+))|([0-9.]+) is what (?:%|percent(?:age)?) of ([0-9.]+)").find(q) ?: return null
        val g = m.groupValues; val (part, whole) = when { g[1].isNotEmpty() -> g[2] to g[1]; g[3].isNotEmpty() -> g[3] to g[4]; else -> g[5] to g[6] }
        val a = Exact.read(part.trimEnd('.')) ?: return null; val b = Exact.read(whole.trimEnd('.')) ?: return null; if (b.isZero) return null; val x = a * hundred / b
        return solution(say("${n(a)} out of ${n(b)}", "${n(b)}-இல் ${n(a)}"), say("the percent", "சதவீதம்"), "${about(x)}%", "${d(x)}/100 × ${n(b)} ${eq(x)}${n(a)}.", Step(say("Write the part as a fraction of the whole", "பகுதியை மொத்தத்தின் பின்னமாக எழுதுக"), "${n(a)}/${n(b)}"), Step(say("Percent means \u201cout of 100\u201d, so multiply by 100", "சதவீதம் என்றால் 100-இல் எத்தனை, எனவே 100-ஆல் பெருக்குக"), "${n(a)}/${n(b)} × 100 ${eq(x)}${d(x)}"))
    }

    /** "The remainder when 100 is divided by 7". */
    private fun remainder(): Solution? {
        if (facts.size != 2 || !asks("\\bremainder\\b|மீதி")) return null
        val m = Regex("remainder (?:when|if|of) ([0-9]+) (?:is )?(?:divided )?by ([0-9]+)[ ?.]*$|([0-9]+)\\S* ([0-9]+)\\S* வகுத்தால்").find(q) ?: return null
        val g = m.groupValues.drop(1).filter { it.isNotEmpty() }.map { it.toLongOrNull() ?: return null }; val (a, b) = g; if (b == 0L) return null
        val times = a / b; val part = times * b; val rest = a - part
        return solution(say("$a is divided by $b", "$a ஐ $b ஆல் வகுக்க வேண்டும்"), say("the remainder", "மீதி"), n(Exact.of(rest)), "$part + $rest = $a.",
            Step(say("Find how often $b fits into $a whole times: $times times, and $b × ${times + 1} would be too much", "$a-இல் $b எத்தனை முழு முறை அடங்கும் என்று காண்க: $times முறை"), "$b × $times = $part"),
            Step(say("What is left over is the remainder, so subtract", "மிஞ்சுவதே மீதி, எனவே கழிக்க"), "$a - $part = $rest"))
    }

    // ---------- ratios and angles ----------

    private fun ratio(): Solution? {
        val m = Regex("([0-9.]+) ?: ?([0-9.]+)(?: ?: ?([0-9.]+))?(?: ?: ?([0-9.]+))?|ratio (?:of )?([0-9]+) to ([0-9]+)").find(q) ?: return null
        val parts = m.groupValues.drop(1).filter { it.isNotEmpty() }.map { Exact.read(it.trimEnd('.')) ?: return null }
        // "two adjacent angles" only counts them
        val others = facts.filter { it.from !in m.range && !(it.v == Exact.of(parts.size) && it.kind == Kind.Plain && facts.size > parts.size + 1 || it.v == Exact.of(parts.size) && q.substring(it.to).startsWith(" adjacent")) }
        val sum = parts.fold(Exact.ZERO) { a, b -> a + b }; if (sum.isZero || parts.size < 2) return null
        val angles = has("\\bangles?\\b|கோண")
        var why = ""
        val total: Exact; val unit: String; val money: Boolean
        if (angles && others.isEmpty()) {
            unit = "°"; money = false
            val (t, w) = when {
                has("quadrilateral|நாற்கர") && parts.size == 4 -> 360 to say("The angles of a quadrilateral always add up to 360°", "நாற்கரத்தின் கோணங்களின் கூடுதல் எப்போதும் 360°")
                has("triangle|முக்கோண") && parts.size == 3 -> 180 to say("The angles of a triangle always add up to 180°", "முக்கோணத்தின் கோணங்களின் கூடுதல் எப்போதும் 180°")
                has("parallelogram|இணைகர") && has("adjacent|அடுத்த") && parts.size == 2 -> 180 to say("Adjacent angles of a parallelogram add up to 180°, because its opposite sides are parallel", "இணைகரத்தின் அடுத்தடுத்த கோணங்களின் கூடுதல் 180°, ஏனெனில் எதிர்ப் பக்கங்கள் இணை")
                has("supplementary|linear pair|மிகைநிரப்பு") && parts.size == 2 -> 180 to say("Supplementary angles add up to 180°", "மிகைநிரப்புக் கோணங்களின் கூடுதல் 180°")
                has("complementary|நிரப்புக்? ?கோண") && parts.size == 2 -> 90 to say("Complementary angles add up to 90°", "நிரப்புக் கோணங்களின் கூடுதல் 90°")
                else -> return null
            }
            total = Exact.of(t); why = w
        } else {
            if (others.size != 1 || !has("\\b(?:divide|share|distribut|split)\\w*|பிரி|பங்கி") || has("\\b(?:more|less|difference|remaining|rest|each|left)\\b|வித்தியாச")) return null
            total = others[0].v; money = others[0].kind == Kind.Money; unit = if (money) "" else others[0].unit
        }
        val one = total / sum; val each = parts.map { it * one }
        fun s(v: Exact) = if (money) rs(v) else n(v) + (if (unit == "°") unit else if (unit.isEmpty()) "" else " $unit")
        fun t(v: Exact) = if (money) rupees(v) else n(v)
        val names = if (angles) emptyList() else Regex("\\b(?:between|among|to) ([A-Z][a-z]+)(?:, ([A-Z][a-z]+))?,? and ([A-Z][a-z]+)").find(original)?.groupValues?.drop(1)?.filter { it.isNotEmpty() }?.takeIf { it.size == parts.size }.orEmpty()
        val asked = if (angles && has("largest|greatest|biggest|பெரிய")) s(each.max()) else if (angles && has("smallest|least|சிறிய")) s(each.min()) else each.mapIndexed { i, v -> (names.getOrNull(i)?.let { "$it " } ?: "") + s(v) }.joinToString(say(" and ", ", "))
        val shown = parts.joinToString(":") { n(it) }
        return solution((if (angles) say("angles in the ratio ", "கோணங்களின் விகிதம் ") else say("${s(total)} in the ratio ", "${s(total)}, விகிதம் ")) + shown, if (angles) say(if (has("largest|greatest|biggest")) "the largest angle" else if (has("smallest|least")) "the smallest angle" else "the angles", "கோணங்கள்") else say("each share", "ஒவ்வொரு பங்கும்"), asked,
            each.joinToString(" + ") { t(it) } + " = ${t(total)}.",
            if (why.isNotEmpty()) Step("$why.", "") else null,
            Step(say("Add the numbers of the ratio, to see how many equal parts there are", "மொத்தம் எத்தனை சம பாகங்கள் என்று அறிய விகித எண்களைக் கூட்டுக"), parts.joinToString(" + ") { n(it) } + " = ${n(sum)}"),
            Step(say("Divide the total by ${n(sum)} to get one part", "ஒரு பாகத்தைப் பெற மொத்தத்தை ${n(sum)} ஆல் வகுக்க"), "${t(total)} ÷ ${n(sum)} = ${t(one)}"),
            Step(say("Multiply one part by each number of the ratio", "ஒரு பாகத்தை ஒவ்வொரு விகித எண்ணாலும் பெருக்குக"), parts.zip(each).joinToString("\n") { (p, v) -> "${n(p)} × ${t(one)} = ${t(v)}" }))
    }
    private val original = question

    private fun angles(): Solution? {
        val deg = of(Kind.Degrees)
        if (has("triangle|முக்கோண") && deg.size == 2 && facts.size == 2 && has("third|other|remaining|மூன்றாவது|மற்ற") && !has("exterior|வெளி|isosceles")) {
            val (a, b) = deg.map { it.v }; val s = a + b; val x = Exact.of(180) - s; if (x.sign <= 0) return null
            return solution(say("two angles of a triangle: ", "முக்கோணத்தின் இரண்டு கோணங்கள்: ") + "${n(a)}°, ${n(b)}°", say("the third angle", "மூன்றாவது கோணம்"), "${n(x)}°", "${n(a)} + ${n(b)} + ${n(x)} = 180.",
                Step(say("Add the two angles you know", "தெரிந்த இரண்டு கோணங்களைக் கூட்டுக"), "${n(a)} + ${n(b)} = ${n(s)}"), Step(say("The three angles of a triangle always add up to 180°, so the third is what is missing", "முக்கோணத்தின் மூன்று கோணங்களின் கூடுதல் எப்போதும் 180°, எனவே மூன்றாவது கோணம் மீதமுள்ளது"), "180 - ${n(s)} = ${n(x)}"))
        }
        if (deg.size == 1 && facts.size == 1 && has("regular") && has("how many sides|number of sides") && has("exterior|interior")) {
            val a = deg[0].v; val inner = has("interior"); if (inner && has("exterior")) return null
            val e = if (inner) Exact.of(180) - a else a; if (e.sign <= 0) return null; val x = Exact.of(360) / e; if (!x.isWhole || x < Exact.of(3)) return null
            return solution(say("each ${if (inner) "interior" else "exterior"} angle of a regular polygon is ${n(a)}°", "ஒழுங்குப் பலகோணத்தின் ஒவ்வொரு ${if (inner) "உட்கோணமும்" else "வெளிக்கோணமும்"} ${n(a)}°"), say("the number of sides", "பக்கங்களின் எண்ணிக்கை"), say("${n(x)} sides", "${n(x)} பக்கங்கள்"), "${n(x)} × ${n(e)} = 360.",
                if (inner) Step(say("The interior and exterior angle at a corner make a straight line, 180°", "ஒரு முனையில் உட்கோணமும் வெளிக்கோணமும் சேர்ந்து 180°"), "180 - ${n(a)} = ${n(e)}") else null, Step(say("The exterior angles of any polygon add up to 360°, one full turn. All are equal here, so divide", "எந்தப் பலகோணத்திலும் வெளிக்கோணங்களின் கூடுதல் 360°. இங்கே எல்லாம் சமம், எனவே வகுக்க"), "360 ÷ ${n(e)} = ${n(x)}"))
        }
        if (deg.size == 1 && facts.size == 1 && has("\\b(?:complement|supplement)\\b") && !has("twice|times|equal|ratio")) {
            val t = if (has("complement")) 90 else 180; val a = deg[0].v; val x = Exact.of(t) - a; if (x.sign <= 0) return null; val name = if (t == 90) say("complement", "நிரப்புக்கோணம்") else say("supplement", "மிகைநிரப்புக்கோணம்")
            return solution("${n(a)}°", say("its $name", "அதன் $name"), "${n(x)}°", "${n(a)} + ${n(x)} = $t.", Step(say("Two such angles add up to $t°, so take ${n(a)}° away from $t°", "அத்தகைய இரண்டு கோணங்களின் கூடுதல் $t°, எனவே கழிக்க"), "$t - ${n(a)} = ${n(x)}"))
        }
        // the sum of the interior angles of a polygon
        val sides = mapOf("triangle" to 3, "quadrilateral" to 4, "pentagon" to 5, "hexagon" to 6, "heptagon" to 7, "octagon" to 8, "nonagon" to 9, "decagon" to 10).entries.firstOrNull { has("\\b(?:regular )?${it.key}\\b") }?.value ?: (if (has("polygon")) facts.singleOrNull()?.v?.takeIf { it.isWhole && it < hundred && has("sides|sided") }?.toInt() else null)
        if (sides != null && sides > 2 && (facts.isEmpty() || facts.size == 1 && has("sides|sided") && deg.isEmpty()) && has("\\binterior\\b|\\bsum of (?:the |all )*angles") && !has("exterior")) {
            val s = (sides - 2) * 180; val each = has("\\beach\\b|\\bone\\b|\\bmeasure of (?:an|the) (?:interior )?angle"); if (each && !has("regular")) return null
            val x = Exact.of(s) / Exact.of(sides)
            return solution(say("a ${if (each) "regular " else ""}polygon with $sides sides", "$sides பக்கங்கள் கொண்ட பலகோணம்"), if (each) say("each interior angle", "ஒவ்வொரு உட்கோணமும்") else say("the sum of its interior angles", "உட்கோணங்களின் கூடுதல்"), if (each) "${d(x)}°" else "$s°", if (each) "$sides × ${d(x)} ${eq(x)}$s." else "$s ÷ 180 = ${sides - 2}.",
                Step(say("Lines from one corner cut it into triangles, two fewer than it has sides", "ஒரு முனையிலிருந்து கோடுகள் வரைந்தால், பக்கங்களை விட இரண்டு குறைவான முக்கோணங்கள் கிடைக்கும்"), "$sides - 2 = ${sides - 2}"), Step(say("Each triangle has 180°, so multiply", "ஒவ்வொரு முக்கோணத்திலும் 180°, எனவே பெருக்குக"), "${sides - 2} × 180 = $s"), if (each) Step(say("In a regular polygon all $sides angles are equal, so divide", "ஒழுங்குப் பலகோணத்தில் எல்லாக் கோணங்களும் சமம், எனவே வகுக்க"), "$s ÷ $sides ${eq(x)}${d(x)}") else null)
        }
        return null
    }

    // ---------- shapes ----------

    /** The number that belongs to one of the [names]: "radius of 7 cm", "8 m long". Takes it out of [left]. */
    private fun taken(left: MutableList<Fact>, names: String): Exact? {
        for (f in left.toList()) {
            val after = q.substring(f.to).take(40); val before = q.take(f.from).takeLast(60)
            val a = Regex("^\\s*(?:${LENGTHS})?\\S{0,3}\\s*(?:in )?(?:$names)").containsMatchIn(after)
            val b = Regex("(?:$names)(?:(?!\\b(?:and|with)\\b)[^0-9,.;]){0,22}(?:₹ ?)?$").containsMatchIn(before)
            if (a || b) { left -= f; return f.v }
        }
        return null
    }

    private fun shapes(): Solution? {
        val all = facts.filter { it.kind == Kind.Length || it.kind == Kind.Plain }
        if (all.isEmpty() || all.size != facts.size || has("\\b(?:cost|rate|tiles?|times|twice|half|ratio|path|inside|cut|melted|recast|carpet|fence|fencing|paint\\w*|if the|each|increase\\w*|remaining|shaded|semi ?circle|hollow|open|speed|litres?|people|persons|bricks|find (?:the |its )?(?:height|length|breadth|width|radius|side|base)|what is (?:the |its )?(?:height|length|breadth|width|radius|base))\\b|மடங்கு|செலவு|(?:உயரம்|ஆரம்|நீளம்|அகலம்|பக்கம்|உயரத்தை|ஆரத்தை|நீளத்தை|அகலத்தை)\\S* (?:என்ன|எவ்வளவு|காண்க|கண்டுபிடி|யாது)")) return null
        val units = all.filter { it.kind == Kind.Length }.map { it.unit }.distinct(); if (units.size > 1) return null
        val u = units.singleOrNull() ?: ""; val sq = if (u.isEmpty()) say(" square units", " சதுர அலகுகள்") else " $u²"; val cu = if (u.isEmpty()) say(" cubic units", " கன அலகுகள்") else " $u³"; val un = if (u.isEmpty()) "" else " $u"
        val left = all.toMutableList()
        val area = asks("\\barea\\b|பரப்ப"); val around = asks("\\bperimeter\\b|\\bcircumference\\b|சுற்றளவு|பரிதி"); val volume = asks("\\bvolume\\b|\\bcapacity\\b|கன ?அளவு|கொள்ளளவு"); val side = asks("\\b(?:its|the) side\\b(?! (?:of|is|=))|பக்க அளவு")
        if (known("\\barea|\\bperimeter|\\bcircumference|\\bvolume|\\bcapacity|பரப்பளவு|சுற்றளவு|பரிதி|கன ?அளவு|கொள்ளளவு")) return null
        val surface = has("\\bsurface area\\b|புறப்பரப்பு"); val lateral = surface && has("\\b(?:lateral|curved)\\b|பக்கப் ?பரப்பு|வளைபரப்பு")
        if (listOf(area, around, volume).none { it }) return null
        val steps = mutableListOf<Step>(); val answers = mutableListOf<String>(); val check = mutableListOf<String>()
        fun find() = listOfNotNull(if (area) (if (surface) (if (lateral) say("the curved or side surface", "வளைபரப்பு / பக்கப்பரப்பு") else say("the total surface area", "மொத்தப் புறப்பரப்பு")) else say("the area", "பரப்பளவு")) else null, if (around) say("the distance around it", "சுற்றளவு") else null, if (volume) say("the volume", "கன அளவு") else null, if (side) say("the side", "பக்கம்") else null).joinToString(say(" and ", ", "))
        fun end(given: String): Solution? = if (left.isNotEmpty() || steps.isEmpty()) null else solution(given, find(), answers.joinToString(", "), check.joinToString(" "), *steps.toTypedArray())
        fun g(vararg p: Pair<String, Exact>) = p.joinToString(", ") { "${it.first} = ${n(it.second)}$un" }
        val lw = say("length", "நீளம்"); val bw = say("breadth", "அகலம்"); val hw = say("height", "உயரம்"); val rw = say("radius", "ஆரம்"); val sw = say("side", "பக்கம்")
        val h = "height|high|tall|deep|depth|altitude|distance between|உயர"; val l = "length|long|நீள"; val b = "breadth|broad|width|wide|அகல"
        // shapes with a body first: a cylinder's text can speak of its circle
        when {
            has("\\bcuboid|கனச் ?செவ்வக|\\bbox\\b|\\btank\\b") && !has("\\bcub(?:e|ical)\\b|\\bcylind") -> {
                val hv = taken(left, h); val lv = taken(left, l); val bv = taken(left, b)
                val v = if (lv != null && bv != null && hv != null) listOf(lv, bv, hv) else if (lv == null && bv == null && hv == null && all.size == 3 && has("[0-9.]+ ?(?:${LENGTHS})? ?(?:×|x|by|,) ?[0-9.]+")) { left.clear(); all.map { it.v } } else return null
                val (x, y, z) = v
                if (volume) { val r = x * y * z; steps += Step(say("The volume is how many unit cubes fit in: length × breadth × height", "கன அளவு = நீளம் × அகலம் × உயரம்"), "${n(x)} × ${n(y)} × ${n(z)} = ${n(r)}"); answers += "${n(r)}$cu"; check += "${n(r)} ÷ ${n(x)} ÷ ${n(y)} = ${n(z)}." }
                if (surface) { val two = Exact.of(2)
                    if (lateral) { val r = two * z * (x + y); steps += Step(say("The four side walls together are as long as the way round the floor", "நான்கு சுவர்கள்: தரையின் சுற்றளவு × உயரம்"), "2 × (${n(x)} + ${n(y)}) × ${n(z)} = ${n(r)}"); answers += "${n(r)}$sq"; check += "2 × ${n(x * z)} + 2 × ${n(y * z)} = ${n(r)}." }
                    else { val r = two * (x * y + y * z + x * z); steps += Step(say("A cuboid has three pairs of equal faces. Find one of each", "கனச்செவ்வகத்தில் மூன்று சோடி சம முகங்கள். ஒவ்வொன்றிலும் ஒன்றின் பரப்பு"), "${n(x)} × ${n(y)} = ${n(x * y)}\n${n(y)} × ${n(z)} = ${n(y * z)}\n${n(x)} × ${n(z)} = ${n(x * z)}"); steps += Step(say("Add them and take them twice, because each face has an equal one opposite", "அவற்றைக் கூட்டி இரண்டால் பெருக்குக, ஏனெனில் எதிரே அதே அளவு முகம் உண்டு"), "2 × (${n(x * y)} + ${n(y * z)} + ${n(x * z)}) = ${n(r)}"); answers += "${n(r)}$sq"; check += say("the six faces add up to ", "ஆறு முகங்களின் கூடுதல் ") + "${n(x * y)} + ${n(x * y)} + ${n(y * z)} + ${n(y * z)} + ${n(x * z)} + ${n(x * z)} = ${n(r)}." } }
                return end(g(lw to x, bw to y, hw to z))
            }
            has("\\bcube\\b|\\bcubical\\b|கனச் ?சதுர") && !has("cube root|perfect cube|கனமூல") -> {
                val s = left.singleOrNull()?.v ?: return null; left.clear()
                if (volume) { val r = s * s * s; steps += Step(say("All edges of a cube are equal, so the volume is side × side × side", "கனச்சதுரத்தின் எல்லா விளிம்புகளும் சமம்: பக்கம் × பக்கம் × பக்கம்"), "${n(s)} × ${n(s)} × ${n(s)} = ${n(r)}"); answers += "${n(r)}$cu"; check += "∛${r.show()} = ${n(s)}." }
                if (surface) { val k = if (lateral) 4 else 6; val r = Exact.of(k) * s * s; steps += Step(say("One face is a square", "ஒரு முகம் ஒரு சதுரம்"), "${n(s)} × ${n(s)} = ${n(s * s)}"); steps += Step(if (lateral) say("The side surface has 4 equal faces, without top and bottom", "பக்கங்களில் 4 சம முகங்கள்") else say("A cube has 6 equal faces", "கனச்சதுரத்தில் 6 சம முகங்கள்"), "$k × ${n(s * s)} = ${n(r)}"); answers += "${n(r)}$sq"; check += "${n(r)} ÷ $k = ${n(s * s)} = ${n(s)} × ${n(s)}." }
                return end(g(sw to s))
            }
            has("\\bcylind|உருளை") || has("\\bcone\\b|\\bconical\\b|கூம்பு") || has("\\bsphere\\b|\\bspherical\\b|கோள") || has("\\bcircle|\\bcircular|வட்ட") -> {
                val cyl = has("\\bcylind|உருளை"); val cone = !cyl && has("\\bcone\\b|\\bconical\\b|கூம்பு"); val ball = !cyl && !cone && has("\\bsphere\\b|\\bspherical\\b|கோள")
                if (cone && (surface || has("slant|சாயு")) || ball && has("hemi|அரை")) return null
                val dia = taken(left, "diameter|விட்ட"); val rv = taken(left, "radius|radii|ஆர") ?: dia?.let { it / Exact.of(2) } ?: return null
                if (dia != null && left.size != all.size - 1) return null
                val hv = if (cyl || cone) taken(left, "$h|length|long") ?: return null else null
                val p = pi ?: if ((rv / Exact.of(7)).let { it.isWhole || (it * Exact.of(2)).isWhole || (it * Exact.of(10)).isWhole } || hv != null && (hv / Exact.of(7)).isWhole) "22/7" to Exact.of(22, 7) else "3.14" to Exact.of(314, 100)
                val pn = p.second; val ps = p.first
                if (dia != null) steps += Step(say("The radius is half of the diameter", "ஆரம் = விட்டம் ÷ 2"), "${n(dia)} ÷ 2 = ${n(rv)}")
                fun a(name: String, formula: String, sum: String, r: Exact, unit: String, inverse: String) { steps += Step(name, "$formula = $sum ${eq(r)}${d(r)}"); answers += d(r) + unit; check += inverse }
                val two = Exact.of(2)
                if (volume) when {
                    cyl -> { val r = pn * rv * rv * hv!!; a(say("The volume is the area of the round base times the height, because the same circle is stacked up", "கன அளவு = வட்ட அடிப்பரப்பு × உயரம்"), "π × r² × h", "$ps × ${n(rv)}² × ${n(hv)}", r, cu, say("base ", "அடிப்பரப்பு ") + "$ps × ${n(rv * rv)} ${eq(pn * rv * rv)}${d(pn * rv * rv)}, × ${n(hv)} ${eq(r)}${d(r)}.") }
                    cone -> { val r = pn * rv * rv * hv!! / Exact.of(3); a(say("A cone holds a third of the cylinder with the same base and height", "கூம்பின் கன அளவு, அதே அடியும் உயரமும் கொண்ட உருளையில் மூன்றில் ஒரு பங்கு"), "1/3 × π × r² × h", "1/3 × $ps × ${n(rv)}² × ${n(hv)}", r, cu, "3 × ${d(r)} ${eq(r)}${d(r * Exact.of(3))} = $ps × ${n(rv * rv)} × ${n(hv)}.") }
                    ball -> { val r = Exact.of(4) * pn * rv * rv * rv / Exact.of(3); a(say("The volume of a sphere is 4/3 × π × r³", "கோளத்தின் கன அளவு = 4/3 × π × r³"), "4/3 × π × r³", "4/3 × $ps × ${n(rv)}³", r, cu, "") }
                    else -> return null
                }
                if (area) when {
                    cyl && surface -> { val side1 = two * pn * rv * hv!!; if (lateral) a(say("Rolled out flat, the curved surface is a rectangle: the way round the circle times the height", "வளைபரப்பை விரித்தால் ஒரு செவ்வகம்: வட்டத்தின் சுற்றளவு × உயரம்"), "2 × π × r × h", "2 × $ps × ${n(rv)} × ${n(hv)}", side1, sq, "") else { val r = side1 + two * pn * rv * rv; a(say("Add the curved surface, 2πrh, and the two circles, 2πr². Together that is 2πr(r + h)", "வளைபரப்பு 2πrh, இரண்டு வட்டங்கள் 2πr². சேர்த்தால் 2πr(r + h)"), "2 × π × r × (r + h)", "2 × $ps × ${n(rv)} × (${n(rv)} + ${n(hv)})", r, sq, "${d(side1)} + ${d(two * pn * rv * rv)} ${eq(r)}${d(r)}.") } }
                    ball -> { val r = Exact.of(4) * pn * rv * rv; a(say("The surface of a sphere is four times the circle with the same radius", "கோளத்தின் புறப்பரப்பு, அதே ஆரம் கொண்ட வட்டத்தின் நான்கு மடங்கு"), "4 × π × r²", "4 × $ps × ${n(rv)}²", r, sq, "") }
                    cyl || cone -> return null
                    else -> { val r = pn * rv * rv; a(say("The area of a circle is π times the radius times the radius", "வட்டத்தின் பரப்பளவு = π × ஆரம் × ஆரம்"), "π × r²", "$ps × ${n(rv)} × ${n(rv)}", r, sq, "${d(r)} ÷ ${n(rv)} ÷ ${n(rv)} ≈ $ps.") }
                }
                if (around) { if (cyl || cone || ball) return null; val r = two * pn * rv; a(say("The way round a circle is π times its diameter, which is 2 × π × r", "வட்டத்தின் சுற்றளவு = 2 × π × r"), "2 × π × r", "2 × $ps × ${n(rv)}", r, un, "${d(r)} ÷ (2 × ${n(rv)}) ≈ $ps.") }
                return end((if (dia != null) g(say("diameter", "விட்டம்") to dia) else g(rw to rv)) + (if (hv != null) ", " + g(hw to hv) else "") + ", π = $ps" + if (pi == null) say(" (about)", " (தோராயம்)") else "")
            }
            has("trapezi(?:um|oid)|சரிவக") -> {
                val hv = taken(left, h) ?: return null; if (left.size != 2 || !area) return null; val (x, y) = left.map { it.v }; left.clear(); val r = (x + y) * hv / Exact.of(2)
                steps += Step(say("Add the two parallel sides", "இரண்டு இணைப் பக்கங்களைக் கூட்டுக"), "${n(x)} + ${n(y)} = ${n(x + y)}"); steps += Step(say("Two equal trapeziums make a parallelogram with this base, so the area is half of base × height", "இரண்டு சம சரிவகங்கள் சேர்ந்தால் ஓர் இணைகரம், எனவே பரப்பு = ½ × கூடுதல் × உயரம்"), "1/2 × ${n(x + y)} × ${n(hv)} = ${n(r)}")
                answers += "${n(r)}$sq"; check += "2 × ${n(r)} ÷ ${n(hv)} = ${n(x + y)} = ${n(x)} + ${n(y)}."; return end(say("parallel sides ", "இணைப் பக்கங்கள் ") + "${n(x)}$un, ${n(y)}$un, " + g(hw to hv))
            }
            has("rhombus|சாய்சதுர") && has("diagonal|மூலைவிட்ட") -> {
                if (left.size != 2) return null; val (x, y) = left.map { it.v }; left.clear(); val r = x * y / Exact.of(2); val two = Exact.of(2)
                if (area) { steps += Step(say("The diagonals of a rhombus cross at right angles, so the area is half of their product", "சாய்சதுரத்தின் மூலைவிட்டங்கள் செங்குத்தாக வெட்டும், எனவே பரப்பு = ½ × d₁ × d₂"), "1/2 × ${n(x)} × ${n(y)} = ${n(r)}"); answers += say("area = ", "பரப்பளவு = ") + "${n(r)}$sq"; check += "2 × ${n(r)} = ${n(x)} × ${n(y)}." }
                if (side || around) { val c = (x / two) * (x / two) + (y / two) * (y / two); val s = c.root(2) ?: return null
                    steps += Step(say("They also cut each other in half. Half of each makes a right triangle with the side", "அவை ஒன்றையொன்று சமமாக வெட்டும். பாதிகள் பக்கத்துடன் ஒரு செங்கோண முக்கோணம்"), "${n(x)} ÷ 2 = ${n(x / two)}, ${n(y)} ÷ 2 = ${n(y / two)}"); steps += Step(say("Use Pythagoras: side² is the sum of the two squares", "பிதாகரஸ்: பக்கம்² = இரண்டு வர்க்கங்களின் கூடுதல்"), "side² = ${n(x / two)}² + ${n(y / two)}² = ${n(c)}\nside = √${c.show()} = ${n(s)}".replace("side", say("side", "பக்கம்")))
                    if (side) answers += say("side = ", "பக்கம் = ") + "${n(s)}$un"; if (around) { steps += Step(say("All four sides are equal", "நான்கு பக்கங்களும் சமம்"), "4 × ${n(s)} = ${n(s * Exact.of(4))}"); answers += say("perimeter = ", "சுற்றளவு = ") + "${n(s * Exact.of(4))}$un" } }
                return end(say("diagonals ", "மூலைவிட்டங்கள் ") + "${n(x)}$un, ${n(y)}$un")
            }
            has("parallelogram|இணைகர") -> {
                if (!area || around) return null; val hv = taken(left, h) ?: return null; val x = left.singleOrNull()?.v ?: return null; left.clear(); val r = x * hv
                steps += Step(say("Cut off one end and move it to the other side, and it is a rectangle: base × height", "ஒரு முனையை வெட்டி மறுபக்கம் வைத்தால் செவ்வகம்: அடிப்பக்கம் × உயரம்"), "${n(x)} × ${n(hv)} = ${n(r)}"); answers += "${n(r)}$sq"; check += "${n(r)} ÷ ${n(hv)} = ${n(x)}."; return end(g(say("base", "அடிப்பக்கம்") to x, hw to hv))
            }
            has("triangle|முக்கோண") -> {
                if (left.size == 2 && area && !around && !has("equilateral|isosceles|right|சம")) { val hv = taken(left, h) ?: return null; val x = left.singleOrNull()?.v ?: return null; left.clear(); val r = x * hv / Exact.of(2)
                    steps += Step(say("A triangle is half of the rectangle with the same base and height", "முக்கோணம், அதே அடியும் உயரமும் கொண்ட செவ்வகத்தில் பாதி"), "1/2 × ${n(x)} × ${n(hv)} = ${n(r)}"); answers += "${n(r)}$sq"; check += "2 × ${n(r)} ÷ ${n(hv)} = ${n(x)}."; return end(g(say("base", "அடிப்பக்கம்") to x, hw to hv)) }
                if (left.size == 3 && around && !area) { val v = left.map { it.v }; left.clear(); val r = v[0] + v[1] + v[2]; steps += Step(say("The perimeter is the way round, so add the three sides", "சுற்றளவு = மூன்று பக்கங்களின் கூடுதல்"), v.joinToString(" + ") { n(it) } + " = ${n(r)}"); answers += "${n(r)}$un"; return end(v.joinToString(", ") { "${n(it)}$un" }) }
                return null
            }
            has("rectang|செவ்வக") -> {
                if (left.size != 2 || has("diagonal|மூலைவிட்ட") || surface || volume) return null; val lv = taken(left, l) ?: left.first().let { left -= it; it.v }; val bv = left.singleOrNull()?.v ?: return null; left.clear()
                // "perimeter is 54 and the length is 15" asks for something else
                if (Regex("(?:area|perimeter|பரப்பளவு|சுற்றளவு)\\S*(?: of (?:a|the) \\w+)? (?:is|=|of) ?[0-9]").containsMatchIn(q)) return null
                if (area) { steps += Step(say("The area is how many unit squares fit in: length × breadth", "பரப்பளவு = நீளம் × அகலம்"), "${n(lv)} × ${n(bv)} = ${n(lv * bv)}"); answers += (if (around) say("area = ", "பரப்பளவு = ") else "") + "${n(lv * bv)}$sq"; check += "${n(lv * bv)} ÷ ${n(lv)} = ${n(bv)}." }
                if (around) { val r = Exact.of(2) * (lv + bv); steps += Step(say("The perimeter is the way round: two lengths and two breadths", "சுற்றளவு = 2 × (நீளம் + அகலம்)"), "2 × (${n(lv)} + ${n(bv)}) = ${n(r)}"); answers += (if (area) say("perimeter = ", "சுற்றளவு = ") else "") + "${n(r)}$un"; check += "${n(lv)} + ${n(bv)} + ${n(lv)} + ${n(bv)} = ${n(r)}." }
                return end(g(lw to lv, bw to bv))
            }
            has("\\bsquare\\b(?! (?:root|cm|m|metres?|units?|feet|km))|சதுரத்தின்|சதுர வடிவ") -> {
                val s = left.singleOrNull()?.v ?: return null; if (!has("\\bsides?\\b|பக்க") || has("diagonal") || Regex("(?:area|perimeter)(?: of (?:a|the) \\w+)? (?:is|=|of) ?[0-9]").containsMatchIn(q)) return null; left.clear()
                if (area) { steps += Step(say("All sides of a square are equal, so the area is side × side", "சதுரத்தின் எல்லாப் பக்கங்களும் சமம்: பக்கம் × பக்கம்"), "${n(s)} × ${n(s)} = ${n(s * s)}"); answers += (if (around) say("area = ", "பரப்பளவு = ") else "") + "${n(s * s)}$sq"; check += "√${(s * s).show(decimal = true)} = ${n(s)}." }
                if (around) { steps += Step(say("The perimeter is four equal sides", "சுற்றளவு = நான்கு சம பக்கங்கள்"), "4 × ${n(s)} = ${n(s * Exact.of(4))}"); answers += (if (area) say("perimeter = ", "சுற்றளவு = ") else "") + "${n(s * Exact.of(4))}$un"; check += "${n(s * Exact.of(4))} ÷ 4 = ${n(s)}." }
                return end(g(sw to s))
            }
        }
        return null
    }

    // ---------- work, speed, price ----------

    private val workers = "(?:workers?|men|women|people|persons?|labourers?|masons?|farmers?|painters?|pumps?|pipes?|taps?|machines?|பேர்|ஆட்கள்|ஆண்கள்|பெண்கள்|தொழிலாளர்கள்|குழாய்கள்|வேலையாட்கள்)"
    private fun work(): Solution? {
        // A in 6 hours and B in 12 hours, together
        val times = facts.filter { it.kind == Kind.Days || it.kind == Kind.Hours || it.kind == Kind.Minutes }
        if (times.size == 2 && facts.size == 2 && times[0].kind == times[1].kind && has("\\btogether\\b|\\bboth\\b|சேர்ந்து") && has("\\b(?:fill|work|job|finish|complete|do|does|paint|build|plough|dig)\\w*|நிரப்ப|முடிப்ப") && !has("\\b(?:empt|drain|leak|outlet|waste|after|leaves?|left|then|alone (?:in|takes?|can)|half|twice|join)\\w*|காலி|வெளியே")) {
            val (a, b) = times.map { it.v }; val one = Exact.ONE; val sum = one / a + one / b; val x = one / sum; val u = times[0].unit
            return solution(say("one alone takes ${n(a)} $u, the other ${n(b)} $u", "ஒருவர் தனியாக ${n(a)} $u, மற்றவர் ${n(b)} $u"), say("the time for both together", "இருவரும் சேர்ந்து எடுக்கும் நேரம்"), "${show(x)} $u", "${show(x)}/${n(a)} + ${show(x)}/${n(b)} = 1".let { if (x.isWhole) "$it." else "" },
                Step(say("Look at what each does in 1 ${one(times[0].kind)}, because parts of the work can be added and times can't", "1 ${one(times[0].kind)}-இல் ஒவ்வொருவரும் செய்யும் பகுதியைப் பார்க்க; பகுதிகளைக் கூட்டலாம், நேரங்களைக் கூட்ட முடியாது"), "1/${n(a)}, 1/${n(b)}"), Step(say("Add the two parts", "இரண்டு பகுதிகளையும் கூட்டுக"), "1/${n(a)} + 1/${n(b)} = $sum"), Step(say("The whole work is 1, so divide 1 by the part done in 1 ${one(times[0].kind)}", "முழு வேலை 1, எனவே 1-ஐ அந்தப் பகுதியால் வகுக்க"), "1 ÷ $sum = ${show(x)}"))
        }
        // more people, less time
        if (facts.size != 3 || times.isEmpty() || times.size > 2 || times.map { it.kind }.distinct().size != 1 || has("\\b(?:more|join\\w*|leave|left|after|extra|half|twice|each|earn|paid|wage\\w*|toys?|bottles?|articles?|km|metres?)\\b|கூடுதல்|பிறகு|₹")) return null
        val people = facts.filter { it.kind == Kind.Plain }; if (people.size + times.size != 3) return null
        fun counted(f: Fact) = Regex("^\\s*(?:[a-z]+ )?$workers").containsMatchIn(q.substring(f.to))
        if (!has("\\b(?:work|job|wall|field|build|dig|complete|finish|harvest|paint|fill|repair|reap|food|provisions?|plough|road|trench|house)\\w*|வேலை|முடி|சுவர்|நிரப்ப|உணவு")) return null
        val u = times[0].unit
        if (people.size == 2 && people.all(::counted)) {
            val (a, b) = people.map { it.v }; val t = times[0].v; if (q.indexOf("how many") in 0..people[1].from && false) return null
            // the time belongs to the people named with it
            if (times[0].from > people[1].from && !has("how (?:many|long)[^.]*$") ) return null
            val first = if (times[0].from < people[1].from || people[0].from < times[0].from && times[0].from < people[1].from) a to b else return null
            val all = first.first * t; val x = all / first.second
            return solution(say("${n(first.first)} people need ${n(t)} $u", "${n(first.first)} பேருக்கு ${n(t)} $u"), say("the time for ${n(first.second)} people", "${n(first.second)} பேருக்கு ஆகும் காலம்"), "${show(x)} $u", "${n(first.second)} × ${show(x)} = ${n(all)} = ${n(first.first)} × ${n(t)}.",
                Step(say("Find the whole work, counted as if one person did it all", "முழு வேலையையும் ஒருவர் மட்டும் செய்தால் ஆகும் காலம்"), "${n(first.first)} × ${n(t)} = ${n(all)}"), Step(say("The work stays the same, so share it among ${n(first.second)}. ${if (first.second < first.first) "Fewer people need longer" else "More people need less time"}", "வேலை மாறாது, எனவே ${n(first.second)} பேருக்குப் பிரிக்க. ${if (first.second < first.first) "ஆட்கள் குறைந்தால் காலம் அதிகம்" else "ஆட்கள் அதிகரித்தால் காலம் குறையும்"}"), "${n(all)} ÷ ${n(first.second)} = ${show(x)}"))
        }
        if (people.size == 1 && times.size == 2 && counted(people[0]) && has("how many $workers|எத்தனை $workers")) {
            val a = people[0].v; val (t, s) = times.map { it.v }; val all = a * t; val x = all / s; if (!x.isWhole) return null
            return solution(say("${n(a)} people need ${n(t)} $u", "${n(a)} பேருக்கு ${n(t)} $u"), say("how many people do it in ${n(s)} $u", "${n(s)} $u-இல் முடிக்கத் தேவையான ஆட்கள்"), n(x), "${n(x)} × ${n(s)} = ${n(all)} = ${n(a)} × ${n(t)}.",
                Step(say("Find the whole work, counted as if one person did it all", "முழு வேலையையும் ஒருவர் மட்டும் செய்தால் ஆகும் காலம்"), "${n(a)} × ${n(t)} = ${n(all)}"), Step(say("The work stays the same. ${if (s < t) "Less time needs more people" else "More time needs fewer people"}, so divide by the new time", "வேலை மாறாது. ${if (s < t) "நேரம் குறைந்தால் ஆட்கள் அதிகம் தேவை" else "நேரம் அதிகமானால் ஆட்கள் குறைவு"}, எனவே புதிய நேரத்தால் வகுக்க"), "${n(all)} ÷ ${n(s)} = ${n(x)}"))
        }
        return null
    }
    private fun one(k: Kind) = when (k) { Kind.Days -> say("day", "நாள்"); Kind.Hours -> say("hour", "மணி நேரம்"); else -> say("minute", "நிமிடம்") }
    /** 2 1/2 and not 2.5 or 5/2, where a time isn't whole. */
    private fun show(v: Exact) = if (v.isWhole) v.show() else { val w = v.top / v.bottom; if (w.signum() == 0) "$v" else "$w ${v - Exact.of(w, java.math.BigInteger.ONE)}" }

    private fun speed(): Solution? {
        if (facts.size != 2 || has("\\b(?:average|two|another|return|cross|platform|length|long is|stops?|faster|slower|more|less|late|early|stream|boat|opposite|wheel|upstream|sound|light)\\b(?! does)|சராசரி|எதிர்")) return null
        val s = of(Kind.Speed).singleOrNull(); val l = of(Kind.Length).singleOrNull(); val t = facts.singleOrNull { it.kind == Kind.Hours || it.kind == Kind.Minutes }
        if (!has("\\b(?:train|car|bus|cycl\\w*|bike|walk\\w*|run|runs|travel\\w*|cover\\w*|goes|driv\\w*|speed|truck|plane|moves?|distance)\\b|ரயில்|கார்|பேருந்து|வேக|தூர|பயண|செல்")) return null
        val rule = say("Speed says how far it goes in one hour. ", "வேகம் என்பது ஒரு மணி நேரத்தில் செல்லும் தூரம். ")
        if (s != null && l != null && s.unit == "km/h" && l.unit == "km" && has("how long|how much time|how many hours|time|நேரம்")) { val x = l.v / s.v; val min = x * Exact.of(60); val h = x.top / x.bottom; val rest = min - Exact.of(h, java.math.BigInteger.ONE) * Exact.of(60)
            val words = if (x.isWhole) say("${n(x)} hours", "${n(x)} மணி நேரம்") else say("${d(x)} hours", "${d(x)} மணி நேரம்") + if (rest.isWhole) say(", that is ${if (h.signum() == 0) "" else "$h h "}${n(rest)} min", ", அதாவது ${if (h.signum() == 0) "" else "$h மணி "}${n(rest)} நிமிடம்") else ""
            return solution("${n(s.v)} km/h, ${n(l.v)} km", say("the time", "நேரம்"), words, "${n(s.v)} × ${show(x)} = ${n(l.v)}.", Step(rule + say("So time is distance divided by speed", "எனவே நேரம் = தூரம் ÷ வேகம்"), "${n(l.v)} ÷ ${n(s.v)} ${eq(x)}${d(x)}"), if (!x.isWhole && rest.isWhole) Step(say("Turn the part of an hour into minutes, 60 in an hour", "மணியின் பகுதியை நிமிடமாக மாற்றுக (1 மணி = 60 நிமிடம்)"), "${n(rest / Exact.of(60))} × 60 = ${n(rest)}") else null) }
        if (s != null && t != null && s.unit == "km/h" && has("how far|distance|how many km|தூர")) { val time = if (t.kind == Kind.Minutes) t.v / Exact.of(60) else t.v; val x = s.v * time
            return solution("${n(s.v)} km/h, ${n(t.v)} ${t.unit}", say("the distance", "தூரம்"), "${n(x)} km", "${n(x)} ÷ ${n(s.v)} = ${show(time)}.", if (t.kind == Kind.Minutes) Step(say("The speed is in hours, so turn the minutes into hours", "வேகம் மணியில் உள்ளதால் நிமிடங்களை மணியாக மாற்றுக"), "${n(t.v)} ÷ 60 = $time") else null, Step(rule + say("So distance is speed times time", "எனவே தூரம் = வேகம் × நேரம்"), "${n(s.v)} × ${show(time)} = ${n(x)}")) }
        if (l != null && t != null && l.unit == "km" && has("\\bspeed\\b|how fast|வேகம்")) { val time = if (t.kind == Kind.Minutes) t.v / Exact.of(60) else t.v; val x = l.v / time
            return solution("${n(l.v)} km, ${n(t.v)} ${t.unit}", say("the speed", "வேகம்"), "${d(x)} km/h", "${d(x)} × ${show(time)} ${eq(x)}${n(l.v)}.", if (t.kind == Kind.Minutes) Step(say("Turn the minutes into hours", "நிமிடங்களை மணியாக மாற்றுக"), "${n(t.v)} ÷ 60 = $time") else null, Step(rule + say("So speed is distance divided by time", "எனவே வேகம் = தூரம் ÷ நேரம்"), "${n(l.v)} ÷ ${show(time)} ${eq(x)}${d(x)}")) }
        return null
    }

    /** "8 kg of rice cost ₹440. How much do 13 kg cost?" */
    private fun price(): Solution? {
        if (facts.size != 3 || has("\\b(?:profit|loss|discount|more|less|each|free|extra|gain|sold|sells?|left|change|note)\\b|₹[^.?]*₹")) return null
        val money = of(Kind.Money).singleOrNull() ?: return null; val (a, b) = facts.filter { it !== money }.also { if (it.size != 2 || it[0].kind != it[1].kind || it[0].kind !in setOf(Kind.Plain, Kind.Length) || it[0].unit != it[1].unit) return null }
        if (!has("\\b(?:cost|price|pay|worth)\\w*|விலை") || money.from > b.from) return null
        fun thing(f: Fact) = Regex("^\\s*([\\p{L}\\p{M}]+)").find(q.substring(f.to))?.groupValues?.get(1)
        if (thing(a) == null || thing(a)?.take(4) != thing(b)?.take(4)) return null
        if (!has("how much|what (?:is|will)|find the (?:cost|price)|எவ்வளவு|என்ன")) return null
        val each = money.v / a.v; val x = each * b.v; val name = thing(b)!!
        return solution("${n(a.v)} ${thing(a)}: ${rs(money.v)}", say("the cost of ${n(b.v)} $name", "${n(b.v)} $name விலை"), rs(x), "${rupees(x)} ÷ ${n(b.v)} = ${rupees(each)}" + say(", the same price for one.", ", அதே விலை."), Step(say("Each one costs the same, so divide to get the price of 1", "ஒவ்வொன்றின் விலையும் சமம், எனவே 1-இன் விலையைப் பெற வகுக்க"), "${rupees(money.v)} ÷ ${n(a.v)} ${eq(each)}${rupees(each)}"), Step(say("Multiply by ${n(b.v)}", "${n(b.v)} ஆல் பெருக்குக"), if (each.isShort) "${rupees(each)} × ${n(b.v)} = ${rupees(x)}" else "${rupees(money.v)}/${n(a.v)} × ${n(b.v)} ${eq(x)}${rupees(x)}"))
    }

    // ---------- data ----------

    private fun statistics(): Solution? {
        val mean = has("\\b(?:mean|average)\\b|சராசரி|கூட்டுச் ?சராசரி"); val median = has("\\bmedian\\b|இடைநிலை"); val mode = has("\\bmode\\b|முகடு"); val range = has("\\brange\\b|வீச்சு")
        val list = Regex("-?[0-9]+(?:\\.[0-9]+)?(?:(?: ?, ?(?:and )?| and | மற்றும் )-?[0-9]+(?:\\.[0-9]+)?){2,}").findAll(q).maxByOrNull { it.value.length } ?: return pie()
        val v = Regex("-?[0-9]+(?:\\.[0-9]+)?").findAll(list.value).map { Exact.read(it.value)!! }.toList()
        val rest = facts.filter { it.from !in list.range }
        if (listOf(mean, median, mode, range).count { it } == 0 || v.size > 14 || rest.any { it.v != Exact.of(v.size) } || rest.size > 1 || has("\\b(?:first|next|missing|added|removed|new|wrong|x)\\b|frequency|புதிய")) return null
        val sorted = v.sorted(); val steps = mutableListOf<Step>(); val answers = mutableListOf<String>(); var check = ""
        if (median || range) steps += Step(say("Put the numbers in order, from small to big", "எண்களைச் சிறியதிலிருந்து பெரியதாக வரிசைப்படுத்துக"), sorted.joinToString(", ") { n(it) })
        if (mean) { val s = v.fold(Exact.ZERO) { a, b -> a + b }; val m = s / Exact.of(v.size); steps += Step(say("Add all the numbers", "எல்லா எண்களையும் கூட்டுக"), v.joinToString(" + ") { n(it) } + " = ${n(s)}"); steps += Step(say("The mean is the same share for each, so divide by how many there are, ${v.size}", "சராசரி = கூடுதல் ÷ எண்ணிக்கை (${v.size})"), "${n(s)} ÷ ${v.size} ${eq(m)}${d(m)}"); answers += say("mean = ", "சராசரி = ") + d(m); check = "${d(m)} × ${v.size} ${eq(m)}${n(s)}." }
        if (median) { val k = v.size / 2; val m = if (v.size % 2 == 1) sorted[k] else (sorted[k - 1] + sorted[k]) / Exact.of(2); steps += if (v.size % 2 == 1) Step(say("The median is the one in the middle, number ${k + 1} of ${v.size}", "இடைநிலை: நடுவில் உள்ள எண் (${k + 1}-ஆவது)"), n(m)) else Step(say("There are ${v.size}, so two stand in the middle; the median is halfway between them", "${v.size} எண்கள், எனவே நடுவில் இரண்டு; அவற்றின் சராசரி இடைநிலை"), "(${n(sorted[k - 1])} + ${n(sorted[k])}) ÷ 2 = ${n(m)}"); answers += say("median = ", "இடைநிலை = ") + n(m) }
        if (mode) { val c = v.groupingBy { it }.eachCount(); val most = c.values.max(); if (most == 1) return null; val m = c.filterValues { it == most }.keys.sorted(); steps += Step(say("The mode is what comes most often. Count them", "முகடு: அதிக முறை வரும் எண்"), m.joinToString(", ") { say("${n(it)} comes $most times", "${n(it)}: $most முறை") }); answers += say("mode = ", "முகடு = ") + m.joinToString(", ") { n(it) } }
        if (range) { val r = sorted.last() - sorted.first(); steps += Step(say("The range is the biggest minus the smallest", "வீச்சு = பெரியது - சிறியது"), "${n(sorted.last())} - ${n(sorted.first())} = ${n(r)}"); answers += say("range = ", "வீச்சு = ") + n(r) }
        return solution(v.joinToString(", ") { n(it) }, listOfNotNull(if (mean) say("the mean", "சராசரி") else null, if (median) say("the median", "இடைநிலை") else null, if (mode) say("the mode", "முகடு") else null, if (range) say("the range", "வீச்சு") else null).joinToString(", "), answers.joinToString(", "), check, *steps.toTypedArray())
    }

    private fun pie(): Solution? {
        if (!has("pie (?:chart|diagram|graph)|circle graph|வட்ட விளக்க") || facts.size != 2) return null
        val a = of(Kind.Degrees).singleOrNull()?.v; val o = facts.filter { it.kind != Kind.Degrees }
        if (a != null && o.size == 1 && !has("\\btotal\\b[^.]*\\?|percent")) { val x = o[0].v * a / Exact.of(360); val money = o[0].kind == Kind.Money; fun s(v: Exact) = if (money) rs(v) else n(v)
            return solution(say("${s(o[0].v)} in all, a part of ${n(a)}°", "மொத்தம் ${s(o[0].v)}, பகுதி ${n(a)}°"), say("how much that part is", "அந்தப் பகுதியின் அளவு"), s(x), "${n(x)} ÷ ${n(o[0].v)} × 360 = ${n(a)}.", Step(say("The whole circle is 360°, so this part of it is", "முழு வட்டம் 360°, எனவே இந்தப் பகுதி"), "${n(a)}/360 = ${a / Exact.of(360)}"), Step(say("Take the same part of the total", "மொத்தத்தில் அதே பகுதியை எடுக்க"), "${n(o[0].v)} × ${a / Exact.of(360)} = ${n(x)}")) }
        return null
    }

    /** "4 red, 5 blue and 3 green balls": the chance for one colour. */
    private fun chance(): Solution? {
        if (!has("probability|\\bchance\\b|நிகழ்தகவு") || has("\\b(?:not|neither|without|two|both|again|replacement|at least|second|then|or)\\b|அல்ல|இரண்டு")) return null
        val parts = Regex("([0-9]+) ([a-z]+)").findAll(q).map { it.groupValues[1].toInt() to it.groupValues[2] }.filter { it.second in COLOURS }.toList()
        if (parts.size < 2 || parts.size != facts.size) return null
        val ask = q.substring(Regex("probability|\\bchance\\b").find(q)?.range?.first ?: return null); val c = parts.filter { Regex("\\b${it.second}\\b").containsMatchIn(ask) }.singleOrNull() ?: return null
        val all = parts.sumOf { it.first }; val x = Exact.of(c.first.toLong(), all.toLong())
        return solution(parts.joinToString(", ") { "${it.first} ${it.second}" }, "the probability of ${c.second}", "$x", "${c.first} of the $all are ${c.second}.", Step("Count all the balls, because each is equally likely", parts.joinToString(" + ") { "${it.first}" } + " = $all"), Step("The probability is the number that fit, divided by all of them", "${c.first}/$all" + if ("$x" == "${c.first}/$all") "" else " = $x"))
    }

    companion object {
        private val COLOURS = "red blue green yellow white black orange pink purple brown".split(' ').toSet()
        private const val LENGTHS = "cm|centimet(?:re|er)s?|mm|millimet(?:re|er)s?|km|kilomet(?:re|er)s?|m|met(?:re|er)s?|feet|ft|inch(?:es)?|units?|செ\\.? ?மீ\\.?|மி\\.? ?மீ\\.?|கி\\.? ?மீ\\.?|மீ\\.?|மீட்டர்|சென்டிமீட்டர்|கிலோமீட்டர்|அலகுகள்"
        private val NUMBER = Regex("(₹|\\brs\\.?|\\binr|ரூ\\.?|ரூபாய்)?\\s*((?<![\\p{L}0-9.])[0-9]+ [0-9]+/[0-9]+|[0-9]+/[0-9]+|[0-9]+(?:\\.[0-9]+)?)(\\s*)")
        private fun u(p: String) = Regex("^\\s*-?(?:$p)(?![a-z])")
        private val UNITS: List<Triple<Regex, Kind, String>> = listOf(
            Triple(u("%|percent|per cent|சதவீத|சதவிகித|விழுக்காடு"), Kind.Percent, "%"), Triple(u("°|degrees?|பாகை|டிகிரி"), Kind.Degrees, "°"),
            Triple(u("rupees|ரூபாய்"), Kind.Money, "₹"), Triple(Regex("^\\s*(?:sq\\b|square (?!root)|cubic |cu\\b|ச\\.? ?(?:செ|மீ)|சதுர|கன ?(?:செ|மீ)|(?:mm|cm|km|m|metres?|units?) ?(?:\\^ ?[23]|[²³]|2(?![0-9])|3(?![0-9])))"), Kind.Area, ""),
            Triple(u("km ?/ ?hr?|kmph|km per hour|km an hour|kilomet(?:re|er)s? (?:per|an) hour|கி\\.? ?மீ ?/ ?மணி"), Kind.Speed, "km/h"), Triple(u("m ?/ ?s(?:ec)?|met(?:re|er)s? per second"), Kind.Speed, "m/s"),
            Triple(u("years?|yrs?|ஆண்டு|வருட"), Kind.Years, "years"), Triple(u("months?|மாத"), Kind.Months, "months"), Triple(u("days?|நாட்|நாள்"), Kind.Days, "days"), Triple(u("hours?|hrs?|h|மணி"), Kind.Hours, "hours"), Triple(u("minutes?|mins?|நிமிட"), Kind.Minutes, "minutes"),
            Triple(u("mm|millimet(?:re|er)s?|மி\\.? ?மீ"), Kind.Length, "mm"), Triple(u("cm|centimet(?:re|er)s?|செ\\.? ?மீ|சென்டிமீட்டர்"), Kind.Length, "cm"), Triple(u("km|kilomet(?:re|er)s?|கி\\.? ?மீ|கிலோமீட்டர்"), Kind.Length, "km"), Triple(u("m|met(?:re|er)s?|மீ\\.?|மீட்டர்"), Kind.Length, "m"), Triple(u("feet|ft"), Kind.Length, "ft"), Triple(u("inch(?:es)?"), Kind.Length, "in"),
        )
    }
}
