package com.bspblueprint.aihelper.maths

/**
 * Explains a maths problem step by step. Common kinds are solved here, in code, at once and without a model. For the others [Tutor.isProblem] says that the
 * model should explain them in steps, and [MathCheck] looks over what it wrote.
 */
object Tutor {
    private fun r(p: String) = Regex(p, RegexOption.IGNORE_CASE)
    fun isTamil(q: String) = q.any { it in '\u0B80'..'\u0BFF' }

    /** The whole explanation, or null when this isn't a kind that the code knows. */
    fun solve(question: String): Solution? {
        val q = question.trim()
        if (q.length !in 3..420) return null
        val say = Say(isTamil(q))
        // a wrong step here would be a mistake of the app: then the model answers
        return runCatching { signs(Readings.signs(q) ?: q, say) ?: SolveWords(q, say).solve() }.getOrNull()
    }

    /** Whether the words around a problem in signs only ask for its answer. */
    internal fun onlyMaths(words: String) = Regex("[\\p{L}\\p{M}]+").findAll(words.lowercase()).all { it.value.length == 1 || it.value == "stepwise" || it.value in common }

    // ---------- problems in signs ----------

    /** The words that may stand around a problem in signs. With any other word it is about something else. */
    private val common = ("much whats please can could you tell me show explain how to do i we find what is the are value values of a an and for solve this that these equation equations expression expressions following with steps step by using use in detail it answer sum problem maths math mathematics question " +
        "calculate work out evaluate get let given if when where then s whats simplify simplest form its their now help understand want know give each both also result does have has number numbers explanation reason reasons why clearly simply simple way method check my " +
        "தீர்க்க தீர் தீர்க்கவும் தீர்வு காண்க கண்டுபிடி கண்டுபிடிக்க கண்டுபிடிக்கவும் மதிப்பு மதிப்பைக் மதிப்பை என்ன எவ்வளவு எனில் என்றால் சுருக்குக சுருக்கு சுருக்கவும் விளக்கு விளக்குக விளக்குங்கள் படிப்படியாக படி சமன்பாடு சமன்பாட்டை சமன்பாட்டைத் இன் ன் ஐ இல் மற்றும் ஆல் சொல்லு சொல்லுங்கள் இதை இந்த கணக்கு கணக்கிடுக ஆகியவற்றின் ஆகியவற்றைக் ஆகியவற்றை இவற்றைக் இவற்றை எப்படி").split(' ').toSet()
    private val known = "is of to by if and the for in at it an as or on be we do no so my me us up go km cm mm kg pm am rs how what find solve sum ans val".split(' ').toSet()
    private val token = Regex("[-+×÷*/=^().,%√∛²³⁴⁵⁶⁷⁸⁹⁰¹½¼¾\\[\\]{}0-9A-Za-z−–·]+")

    private val together = r("\\b(?:add|sum|total|multiply|product|solve)\\b|கூட்ட|கூடுதல்|பெருக்க|தீர்")
    private class Signs(val parts: List<String>, val words: List<String>)

    /** Splits a question into what is written in signs and the words around it. */
    private fun split(text: String): Signs {
        val parts = mutableListOf<String>(); val words = mutableListOf<String>(); val now = mutableListOf<String>()
        fun end() {
            // an article or "I" at the edge isn't a letter of the problem
            while (now.isNotEmpty() && now.last().lowercase() in setOf("a", "i", "s") && now.getOrNull(now.size - 2)?.last()?.let { it in "+-×÷/=^(" } != true) words += now.removeAt(now.lastIndex)
            while (now.isNotEmpty() && now.first().lowercase() in setOf("a", "i", "s") && now.getOrNull(1)?.first()?.let { it in "+-×÷/=^" } != true) words += now.removeAt(0)
            val p = now.joinToString(" ").trim(',', '.', ' ').trimEnd('-', ' ')
            if (p.any { it.isLetterOrDigit() }) parts += p
            now.clear()
        }
        val all = text.split(Regex("\\s+"))
        for ((at, raw) in all.withIndex()) {
            // "ab + bc": the sign behind it shows that "ab" is no word
            val signed = Regex("[-+−–×÷=].*").matches(all.getOrNull(at + 1).orEmpty())
            var w = raw.trimEnd('?', '!', ';', ':', '"', '”').trimStart('"', '“')
            val stop = w.length < raw.length || w.endsWith(",") || w.endsWith(".")
            w = w.trimEnd(',', '.')
            if (w.isEmpty()) { end(); continue }
            val letters = Regex("[A-Za-z]+").findAll(w).map { it.value }.toList()
            val signs = token.matches(w) && letters.all { l -> l.length == 1 || l.length <= 3 && l.lowercase() !in known && (l.length < w.length || l.length == 2 && (now.isNotEmpty() || signed)) }
            if (signs) { now += w; if (stop) end() } else { end(); words += Regex("[\\p{L}\\p{M}\\p{N}]+").findAll(w.lowercase()).map { it.value } }
        }
        end()
        return Signs(parts, words)
    }

    private fun signs(q: String, say: Say): Solution? {
        // a new line between two expressions parts them like a comma, unless one of them goes on in it
        val parted = q.replace(Regex("(?<=[0-9A-Za-z)²³⁴])[ \\t]*\\n\\s*(?=${if (together.containsMatchIn(q)) "-?" else ""}[0-9A-Za-z(])"), ",\n")
        val text = MathText.signs(parted).replace(Regex("(?<=[0-9A-Za-z)²³])(?=(?:இன்|ஐ|ன்|க்கு|உம்)(?![\\p{L}\\p{M}]))"), " ")
        val s = split(text); val solver = SolveSigns(say)
        val words = s.words.toMutableSet()
        fun take(vararg w: String): Boolean { val hit = words.filter { x -> w.any { x == it || it.endsWith("*") && x.startsWith(it.dropLast(1)) } }; words -= hit.toSet(); return hit.isNotEmpty() }
        val low = q.lowercase()
        // a date or a phone number is no sum
        if (s.parts.isEmpty() || Regex("[0-9]+-[0-9]+-[0-9]+").containsMatchIn(q)) return null

        // x + y = 10 and x - y = 4; 3x + 8 = 29
        val equations = s.parts.filter { p -> p.count { it == '=' } == 1 && !p.contains(Regex("[<>≤≥]")) }
        if (equations.isNotEmpty() && s.parts.none { p -> p.count { it == '=' } > 1 }) {
            fun sides(p: String) = p.split('=').let { (a, b) -> Ex.read(a)?.let { x -> Ex.read(b)?.let { y -> x to y } } }
            val rest = s.parts.filter { it !in equations && !Regex("[A-Za-z](?:\\s*,?\\s*[A-Za-z])?").matches(it) }
            take("unknown", "root", "roots", "quadratic", "linear", "variable", "simultaneous", "pair", "elimination", "eliminate", "factorisation", "factorization", "மூலங்கள்", "மாறி")
            if (!common.containsAll(words)) return null
            val e = equations.map { sides(it) ?: return null }
            if (rest.isEmpty() && e.size == 1) return solver.equation(e[0].first, e[0].second)
            if (rest.isEmpty() && e.size == 2 && e.none { it.first is Ex.Var && it.second.value() != null }) return solver.pair(e[0], e[1])
            // 3x² - 2x + 1 when x = 4
            val at = e.associate { (a, b) -> ((a as? Ex.Var)?.name ?: return null) to (b.value() ?: return null) }
            return if (rest.size == 1) solver.valueAt(Ex.read(rest[0]) ?: return null, at) else null
        }
        if (equations.isNotEmpty()) return null

        val read = s.parts.map { Ex.read(it) }
        // several numbers with commas between them are one part for each
        if (take("hcf", "gcd", "lcm", "மீ", "சி", "பொ", "ம", "கா", "மீசிம", "மீபொகா", "மீபொவ", "வ", "மீப்பெரு", "மீச்சிறு", "பொது", "வகுத்தி", "காரணி", "மடங்கு")) {
            val low = text.lowercase(); val hcf = r("\\b(?:hcf|gcd)\\b|மீ\\.? ?பொ\\.? ?(?:கா|வ)|மீப்பெரு").containsMatchIn(low); val lcm = r("\\blcm\\b|மீ\\.? ?சி\\.? ?ம|மீச்சிறு").containsMatchIn(low)
            take("prime", "factorisation", "factorization", "factors", "highest", "lowest")
            val n = s.parts.flatMap { it.split(',', ' ') }.filter { it.isNotBlank() }.map { Exact.read(it) ?: return null }
            return if (common.containsAll(words)) solver.hcfLcm(n, hcf, lcm) else null
        }
        val number = (read.singleOrNull() as? Ex.Num)?.v
        val perfect = r("perfect (square|cube)|முழு ?(வர்க்க|கன)").find(low)
        if (perfect != null && number != null && r("smallest|least|மிகச் ?சிறிய").containsMatchIn(low)) {
            val divide = r("divid|வகு").containsMatchIn(low); val multiply = r("multipl|பெருக்க").containsMatchIn(low)
            if (divide == multiply || r("add|subtract|digit|கூட்ட|கழி").containsMatchIn(low)) return null
            return solver.toPerfect(number, if (perfect.value.contains("cube") || perfect.value.contains("கன")) 3 else 2, divide)
        }
        val e = read.map { it ?: return null }
        // the root of one number
        (e.singleOrNull() as? Ex.Root)?.let { root -> val v = root.a.value(); take("prime", "factorisation", "factorization", "factor", "factors", "method", "square", "cube", "root", "பகாக்", "காரணிப்படுத்தல்", "முறையில்"); if (v != null && common.containsAll(words)) return solver.root(v, root.n) else return null }
        if (number != null && take("வர்க்கமூலம்", "வர்க்கமூலத்தைக்", "வர்க்கமூலத்தை", "கனமூலம்", "கனமூலத்தைக்", "கனமூலத்தை")) return if (common.containsAll(words)) solver.root(number, if ("கனமூல" in low) 3 else 2) else null
        if (e.any { it.letters().size > 3 }) return null
        val plain = e.all { it.letters().isEmpty() }
        val one = e.singleOrNull()
        if (one != null && plain && take("identity", "identities", "முற்றொருமையைப்", "முற்றொருமை", "பயன்படுத்தி")) {
            take("suitable", "algebraic", "multiplying", "without", "directly", "square", "product", "appropriate")
            if (!common.containsAll(words)) return null
            return when (one) { is Ex.Pow -> if (one.n == 2) one.a.value()?.let { solver.byIdentity(it, it) } else null; is Ex.Two -> if (one.op == '×') solver.byIdentity(one.a.value() ?: return null, one.b.value() ?: return null) else null; else -> null }
        }
        // "Use an identity to find (x + 3)²"
        if (one != null && !plain && (one is Ex.Pow || one is Ex.Two && one.op == '×') && take("identity", "identities", "முற்றொருமையைப்", "முற்றொருமை", "பயன்படுத்தி")) { take("suitable", "algebraic", "square", "product", "appropriate", "expand", "standard"); return if (common.containsAll(words)) solver.expand(one) else null }
        if (one != null && !plain && take("factor*", "காரணிப்படுத்துக", "காரணிப்படுத்து", "காரணிகளைக்", "காரணிகள்", "காரணிப்படுத்தவும்")) { take("completely", "fully", "splitting", "middle", "term"); return if (common.containsAll(words)) solver.factorise(one) else null }
        if (one != null && !plain && take("expand", "expansion", "multiply", "product", "open", "bracket", "brackets", "விரிவாக்குக", "விரிவாக்கு", "விரிவுபடுத்துக", "பெருக்குக")) { take("identity", "identities", "suitable"); return if (common.containsAll(words)) solver.expand(one) else null }
        if (e.size >= 2) {
            val subtract = take("subtract", "கழிக்க", "கழிக்கவும்", "கழி"); val add = take("add", "sum", "கூட்டுக", "கூட்டு", "கூட்டினால்", "கூட்டவும்"); val times = take("multiply", "product", "பெருக்குக", "பெருக்கு", "பெருக்கவும்", "பெருக்கற்பலன்")
            take("together", "up", "all", "polynomial", "polynomials", "algebraic", "term", "terms", "monomials", "binomials", "trinomials", "two", "three", "four", "five", "below", "simplif*", "பின்வரும்", "கீழ்க்கண்ட", "கீழ்க்காணும்", "கீழே", "உள்ள", "கோவை*", "இயற்கணித*", "உறுப்பு*", "மூன்று", "இரண்டு", "நான்கு", "எல்லா", "கூடுதல்", "கூடுதலைக்", "சுருக்*")
            take("from", "லிருந்து", "இலிருந்து", "ஐயும்", "உம்")
            if (listOf(subtract, add, times).count { it } != 1 || !common.containsAll(words)) return null
            // like terms of three expressions and more, or one after the other multiplied
            if (e.size > 2) return if (subtract || e.size > 8) null else if (plain) solver.calculation(e.reduce { a, b -> Ex.Two(if (times) '×' else '+', a, b) }) else if (times) solver.product(e) else solver.sum(e)
            if (times && !plain && e.any { it is Ex.Num || Poly.of(it)?.terms?.size == 1 } && e.all { Poly.of(it)?.terms?.size == 1 }) return solver.product(e)
            if (times) return if (plain) solver.calculation(Ex.Two('×', e[0], e[1])) else solver.expand(Ex.Two('×', e[0], e[1], close = true))
            // in Tamil, too, what is taken away is named second: "A-லிருந்து B-ஐக் கழிக்க"
            val (a, b) = if (subtract && say.tamil) e[1] to e[0] else e[0] to e[1]
            return if (plain) solver.calculation(if (subtract) Ex.Two('-', b, a) else Ex.Two('+', a, b)) else solver.between(a, b, subtract)
        }
        if (one == null || !common.containsAll(words)) return null
        // "1500 minus 20%" means 20% of the 1500; and a lone percentage is no sum
        if (plain && ('%' in s.parts.single() && !Regex("%\\s*(?:of|×|\\*)").containsMatchIn(text) || one is Ex.Num)) return null
        if (plain) return solver.calculation(one)
        // letters without a request: only when it says what to do
        if (s.words.none { it.startsWith("simplif") || it.startsWith("சுருக்") || it == "solve" || it == "evaluate" }) return null
        return if (one is Ex.Two && one.op == '×' || one is Ex.Pow) solver.expand(one) else solver.simplify(one)
    }

    // ---------- is it a maths problem at all ----------

    private val explain = r("\\b(?:explain|step by step|steps?|why|how (?:do|to|can)|teach)\\b|படிப்படியாக|விளக்கு|விளக்கம்")
    /** True when the short answer of [Sums] isn't enough: the question wants to be shown the way, or has fractions in it. */
    fun wantsSteps(q: String) = explain.containsMatchIn(q) || Regex("(?<![0-9/])[0-9]+/[0-9]+(?![0-9/])").containsMatchIn(MathText.signs(q))

    private val school = r("\\b(?:solve|simplify|factori[sz]e|expand|evaluate|prove that|find (?:the|its|their|his|her) (?:value|area|perimeter|volume|mean|median|mode|range|probability|angle|sum|product|number|ratio|percentage|interest|principal|rate|cost price|selling price|length|breadth|width|height|radius|diameter|side|hcf|lcm|roots?|distance|speed|time|amount|measure|compound|simple|total|curved|surface|average|nth|\\d+(?:st|nd|rd|th))|" +
        "equation|angles|complementary|supplementary|hypotenuse|triangle|rectangle|circle|cylinder|cuboid|trapezium|rhombus|parallelogram|quadrilateral|polygon|perimeter|circumference|radius|diameter|square root|cube root|perfect square|perfect cube|simple interest|compound interest|per annum|profit|loss|cost price|selling price|marked price|discount|ratio|proportion|probability|arithmetic progression|\\bAP\\b|sin|cos|tan|consecutive|digits?|numerator|denominator|" +
        "km/h|kmph|identity|polynomial|hcf|lcm|integers?|rational)\\b|வட்டி|பரப்பளவு|சுற்றளவு|கன ?அளவு|சதவீத|முக்கோண|செவ்வக|வட்டத்தின்|வர்க்கமூல|கனமூல|விகித|லாப|நட்ட|சராசரி|சமன்பாடு|தீர்க்க|காரணிப்படுத்து|சுருக்குக|நிகழ்தகவு|கோணங்கள்")
    private val asks = r("\\b(?:how (?:many|much|long|far|old|fast)|what (?:is|are|was|were|will|do|does|did|percent(?:age)?|fraction|number|least|smallest|greatest)|at what|find|calculate|in how many|by how much)\\b|எத்தனை|எவ்வளவு|என்ன|காண்க|கண்டுபிடி")
    /** Numbers in these are no school maths. */
    private val other = r("\\b(?:kernel|linux|u-boot|i2c|spi|uart|gpio|dma|irq|register|driver|board|boards|cpu|ram|rom|gb|mb|kb|mhz|ghz|volts?|baud|bits?|bytes?|ip|port|android|app|phone|code|function|script|command|version|python|java|gcc|make|git|" +
        "share|shares|stock|stocks|nifty|sensex|mutual fund|sip|invest\\w*|portfolio|gold|silver|emi|loan|gst rate|tax slab|weather|temperature|today|yesterday|population of (?:india|china)|who|when did|year did|calories?|protein|medicine|dose|dosage|tablets?|recipe|flight|train to|bus to|distance (?:from|between) [A-Z])\\b")
    private val chance = r("\\b(?:probability|chance)\\b.*\\b(?:die|dice|coins?|cards?|balls?|marbles?)\\b|\\b(?:die|dice|coins?|cards?|balls?|marbles?)\\b.*\\b(?:probability|chance)\\b|நிகழ்தகவு")
    private val story = r("\\b(?:costs?|total|sum|full|capacity|average|mean|median|each|left|years? old|ages?|km|litres?|liters?|kg|metres?|meters?|cm|marks|share[ds]?|twice|half|times|digits?|pens?|pencils?|books?|apples?|mangoes|oranges|students|boys|girls|workers?|days|hours|minutes|rupees|per cent|percent(?:age)?|increase[sd]?|decrease[sd]?|scored?)\\b|[0-9] ?%|[0-9]/[0-9]+ of [0-9]|seconds?|₹|வயது|மொத்த|விலை|மாணவர்")
    private val numbers = Regex("(?<![\\p{L}0-9])(?<![0-9]\\.)[0-9]+(?:[.,/][0-9]+)*")

    /** Dates and the words of the share market. */
    private val noMaths = r("\\b(?:how many|how much|what)\\b.*\\b(?:days?|weeks?|months?|years?|date|time)\\b.*\\b(?:since|until|till|from today|from now|(?:from|between) \\d+(?:st|nd|rd|th)? ?(?:jan|feb|mar|apr|may|jun|jul|aug|sep|oct|nov|dec))|[0-9]+/[0-9]+/[0-9]{4}|\\bP/E\\b|\\bmarket (?:value|cap)\\b|\\bdividend yield\\b")

    /** "Add 2x + 3y, 4x - y and 5y": work for the maths steps, also when the code can't read all of it. */
    private val expressions = r("\\b(?:add|subtract|multiply|divide|sum|product|difference|take away|simplify)\\b.*[0-9]*(?<![a-z])[a-z]{1,3}[²³]?\\s*[-+−–]\\s*[0-9]*[a-z0-9]{1,3}[²³]?(?![a-z])|\\b(?:add|subtract|multiply|divide|simplify)\\b.*\\b(?:algebraic |following )?(?:expressions?|polynomials?|monomials?|binomials?)\\b|(?:கூட்டு|கழி|பெருக்கு|வகு).*[0-9][a-z]{1,3}|[0-9][a-z]{1,3}.*(?:கூட்டு|கூடுதல்|கழி|பெருக்கு|வகு)")
    /** Whether the model should explain [question] as a maths problem, in steps. */
    fun isProblem(question: String): Boolean {
        val q = question.trim()
        if (q.length !in 5..700 || "```" in q || q.count { it == '\n' } > 8) return false
        val t = MathText.digits(MathText.signs(q))
        if (noMaths.containsMatchIn(t)) return false
        val n = numbers.findAll(t).count(); val word = school.containsMatchIn(t); val hard = other.containsMatchIn(t)
        val equation = Regex("(?<![=<>!])=(?!=)").containsMatchIn(t) && Regex("(?<![A-Za-z])[a-z](?![A-Za-z])|[0-9][a-z](?![a-z])").containsMatchIn(t) && !Regex("[;{}_\"]").containsMatchIn(t)
        if (equation && !hard || !hard && expressions.containsMatchIn(t.replace('\n', ' '))) return true
        if (hard) return word && Regex("\\b(?:solve|simplify|factori[sz]e|triangle|rectangle|simple interest|compound interest|cost price)\\b", RegexOption.IGNORE_CASE).containsMatchIn(t) && n >= 2
        if (word && (n >= 1 && asks.containsMatchIn(t) || n >= 2)) return true
        if (Regex("^(?:please |can you )?(?:solve|simplify|factori[sz]e|expand|prove)\\b", RegexOption.IGNORE_CASE).containsMatchIn(t) && Regex("[0-9]|(?<![a-z])[x-z](?![a-z])").containsMatchIn(t)) return true
        if (chance.containsMatchIn(t)) return true
        if (n >= 1 && asks.containsMatchIn(t) && Regex("\\b(?:two|2|three|3|positive|whole|natural|even|odd|a) numbers?\\b|எண்கள்|எண்களின்|எண்ணின்|எண்ணை|எண் என்ன|remainder", RegexOption.IGNORE_CASE).containsMatchIn(t)) return true
        if (n >= 2 && asks.containsMatchIn(t) && story.containsMatchIn(t)) return true
        // a story with numbers and "how many"
        return n >= 2 && Regex("\\b(?:how (?:many|much|long|far|old)|in how many|by how much)\\b|எத்தனை|எவ்வளவு", RegexOption.IGNORE_CASE).containsMatchIn(t)
    }

    /** Whether [q] asks to solve what is in a photo. */
    fun inPhoto(q: String) = r("\\b(?:solve|maths?|mathematics|sums?|problem|equation|calculate|step by step|homework|find the (?:value|area|answer))\\b|கணக்கு|தீர்|விடை").containsMatchIn(q)
    /** Whether [q] speaks of the problem before it. */
    fun goesOn(q: String) = r("\\b(?:same|instead|this|that|it|its|now|what if|and if|then|these|those)\\b|அதே|இப்போது|அப்போது").containsMatchIn(q)

    /** "And if 20 trees die?": the problem before it, with another number. */
    fun changes(q: String) = q.length < 160 && q.any { it.isDigit() } && r("^(?:and |now |so |then |but |ok,? )*(?:what )?(?:if|when|for|with)\\b|\\binstead\\b|\\bsame (?:problem|sum|question)\\b|என்றால்|ஆக இருந்தால்").containsMatchIn(q.trim()) && !other.containsMatchIn(q)

    // ---------- a question about one step ----------

    private val stepWords = listOf("one|first|1st|1|முதல்|ஒன்றாவது" to 1, "two|second|2nd|2|இரண்டாவது|இரண்டாம்|ரெண்டாவது" to 2, "three|third|3rd|3|மூன்றாவது|மூன்றாம்" to 3, "four|fourth|4th|4|நான்காவது|நான்காம்" to 4, "five|fifth|5th|5|ஐந்தாவது|ஐந்தாம்" to 5, "six|sixth|6th|6|ஆறாவது" to 6, "seven|seventh|7th|7|ஏழாவது" to 7)
    /** The number in "why step 2?", "explain the second step", "படி 2 ஏன்". */
    fun askedStep(q: String): Int? {
        if (q.length > 90) return null
        for ((w, n) in stepWords) if (r("\\bstep\\s*(?:number |no\\.? ?)?(?:$w)\\b|\\b(?:$w)\\s+steps?\\b(?! by)|படி\\s*(?:$w)(?![0-9])|(?:$w)\\s*படி").containsMatchIn(q)) return n
        return null
    }
    /** Step [n] of an explanation that was given before, with its calculation. */
    fun stepOf(answer: String, n: Int): String? = Regex("(?m)^\\s*$n[.)]\\s+(.+(?:\\n(?!\\s*(?:\\d+[.)]\\s|\\*\\*|Answer|விடை|\\n)).+)*)").find(answer)?.groupValues?.get(1)?.trim()
}
