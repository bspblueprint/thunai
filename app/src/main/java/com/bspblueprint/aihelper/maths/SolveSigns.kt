package com.bspblueprint.aihelper.maths

import java.math.BigInteger

/** Problems that are written in signs: equations, calculations with fractions, expanding and factorising. Every step comes from the numbers themselves, never from a model. */
internal class SolveSigns(private val say: Say) {
    private fun n(v: Exact) = v.show(decimal = v.isShort && decimals)
    /** Whether the problem was written with decimals; then the answer is too. */
    private var decimals = false
    private fun Ex.hasDecimal(): Boolean = when (this) { is Ex.Num -> decimal; is Ex.Var -> false; is Ex.Two -> a.hasDecimal() || b.hasDecimal(); is Ex.Minus -> a.hasDecimal(); is Ex.Pow -> a.hasDecimal(); is Ex.Root -> a.hasDecimal() }
    private fun Ex.hasMixed(): Boolean = when (this) { is Ex.Num -> mixed; is Ex.Var -> false; is Ex.Two -> a.hasMixed() || b.hasMixed(); is Ex.Minus -> a.hasMixed(); is Ex.Pow -> a.hasMixed(); is Ex.Root -> a.hasMixed() }
    private fun Ex.unmixed(): Ex = when (this) { is Ex.Num -> copy(mixed = false); is Ex.Var -> this; is Ex.Two -> copy(a = a.unmixed(), b = b.unmixed()); is Ex.Minus -> Ex.Minus(a.unmixed()); is Ex.Pow -> Ex.Pow(a.unmixed(), n); is Ex.Root -> Ex.Root(n, a.unmixed()) }

    // ---------- equations with one letter ----------

    /** One term of a side: [k] times [p]. [box]: it still stands in brackets. */
    private class Part(val k: Exact, val p: Poly, val box: Boolean)

    private fun parts(e: Ex, k: Exact = Exact.ONE): List<Part>? {
        val p = Poly.of(e) ?: return null
        p.number?.let { return listOf(Part(k * it, Poly.of(1), false)) }
        return when (e) {
            is Ex.Minus -> if (e.a is Ex.Two && e.a.op in "+-") listOf(Part(-k, Poly.of(e.a) ?: return null, true)) else parts(e.a, -k)
            is Ex.Two -> when (e.op) {
                '+' -> (parts(e.a, k) ?: return null) + (parts(e.b, k) ?: return null)
                '-' -> (parts(e.a, k) ?: return null) + if (e.b is Ex.Two && e.b.op in "+-") listOf(Part(-k, Poly.of(e.b) ?: return null, true)) else parts(e.b, -k) ?: return null
                else -> {
                    val a = e.a.value(); val b = e.b.value()
                    val (number, rest) = if (b != null) (if (e.op == '×') b else Exact.ONE.by(b) ?: return null) to e.a else if (a != null && e.op == '×') a to e.b else return null
                    if (rest is Ex.Two && rest.op in "+-") listOf(Part(k * number, Poly.of(rest) ?: return null, true)) else parts(rest, k * number)
                }
            }
            is Ex.Var -> listOf(Part(k, p, false))
            else -> null
        }
    }

    private fun show(l: List<Part>): String = if (l.isEmpty()) "0" else l.mapIndexed { i, t ->
        val minus = t.k.sign < 0; val k = t.k.abs()
        val body = when {
            t.box -> (if (k.top == BigInteger.ONE) "" else k.top.toString()) + "(${t.p})" + if (k.isWhole) "" else "/${k.bottom}"
            t.p.number != null -> (k * t.p.number!!).show()
            else -> Poly.term(t.p.terms.keys.first(), k * t.p.terms.values.first())
        }
        if (i == 0) (if (minus) "-" else "") + body else (if (minus) " - " else " + ") + body
    }.joinToString("")

    private fun poly(l: List<Part>) = l.fold(Poly.of(0)) { a, t -> a + t.p * t.k }
    private fun open(l: List<Part>): List<Part> = l.flatMap { t -> if (!t.box) listOf(t) else t.p.terms.map { (k, v) -> if (k.isEmpty()) Part(t.k * v, Poly.of(1), false) else Part(t.k * v, Poly(mapOf(k to Exact.ONE)), false) } }
    private fun Part.isNumber() = !box && p.number != null
    private fun messy(l: List<Part>) = l.count { it.isNumber() } > 1 || l.count { !it.isNumber() } > 1

    fun equation(left: Ex, right: Ex): Solution? {
        val x = (left.letters() + right.letters()).singleOrNull() ?: return null
        decimals = left.hasDecimal() || right.hasDecimal()
        val steps = mutableListOf<Step>()
        var l: List<Part>; var r: List<Part>
        fun squares(p: Poly) = p.degree == 2 && p.terms.keys.all { it.isEmpty() || it.toSet() == setOf(x) }
        val lp = parts(left); val rp = parts(right)
        if (lp == null || rp == null) { val a = Poly.of(left); val b = Poly.of(right); if (a != null && b != null) return (a - b).takeIf(::squares)?.let { quadratic(left, right, it, x, steps) } }
        if (lp != null && rp != null) { l = lp; r = rp } else {
            // (x + 1)/(2x + 3) = 3/8
            fun fraction(e: Ex): Pair<Poly, Poly>? = e.value()?.let { v -> Poly.of(Exact.of(v.top, BigInteger.ONE)) to Poly.of(Exact.of(v.bottom, BigInteger.ONE)) } ?: (e as? Ex.Two)?.takeIf { it.op in "/÷" }?.let { (Poly.of(it.a) ?: return null) to (Poly.of(it.b) ?: return null) }
            val (a, b) = fraction(left) ?: return null; val (c, d) = fraction(right) ?: return null
            fun times(p: Poly, q: Poly): List<Part>? = p.number?.let { listOf(Part(it, q, q.terms.size > 1)) } ?: q.number?.let { listOf(Part(it, p, p.terms.size > 1)) }
            l = times(d, a) ?: return null; r = times(b, c) ?: return null
            steps += Step(say("Cross-multiply: when two fractions are equal, the top of each times the bottom of the other gives the same", "குறுக்குப் பெருக்கல் செய்க: இரண்டு பின்னங்கள் சமம் என்றால், ஒன்றின் தொகுதி × மற்றதன் பகுதி சமமாக இருக்கும்"), "${show(l)} = ${show(r)}")
        }
        val whole = poly(l) - poly(r)
        if (squares(whole)) return quadratic(left, right, whole, x, steps)
        val a = whole["$x"]; if (whole.degree != 1 || a.isZero) return null
        val answer = -whole[""] / a
        fun line() { steps[steps.lastIndex] = steps.last().copy(sum = "${show(l)} = ${show(r)}") }
        fun step(why: String) { steps += Step(why, ""); line() }
        // brackets with fractions in them are opened first
        fun opened() { if (l.none { it.box } && r.none { it.box }) return; l = open(l); r = open(r); step(say("Open the brackets: multiply every term inside by what stands outside", "அடைப்புக்குறியை நீக்குக: உள்ளே உள்ள ஒவ்வொரு உறுப்பையும் வெளியே உள்ள எண்ணால் பெருக்குக")) }
        if ((l + r).any { t -> t.box && t.p.terms.values.any { !it.isWhole } }) opened()
        val lcm = Exact.lcm((l + r).map { (if (it.p.number != null) it.k * it.p.number!! else it.k).bottom })
        if (lcm != BigInteger.ONE) {
            val by = Exact.of(lcm, BigInteger.ONE)
            l = l.map { Part(it.k * by, it.p, it.box) }; r = r.map { Part(it.k * by, it.p, it.box) }
            val below = (left.bottoms() + right.bottoms()).distinct()
            step(if (decimals) say("Multiply both sides by $lcm, so that the decimals go away", "தசமங்கள் நீங்க, இருபுறமும் $lcm ஆல் பெருக்குக") else if (below.size > 1) say("Multiply both sides by $lcm, the LCM of ${list(below)}, so that the fractions go away", "பின்னங்கள் நீங்க, இருபுறமும் $lcm ஆல் பெருக்குக (${list(below)} இவற்றின் மீ.சி.ம. $lcm)")
                else say("Multiply both sides by $lcm, so that the fraction goes away", "பின்னம் நீங்க, இருபுறமும் $lcm ஆல் பெருக்குக"))
        }
        opened()
        if (messy(l) || messy(r)) {
            fun join(p: Poly) = p.terms.map { (k, v) -> if (k.isEmpty()) Part(v, Poly.of(1), false) else Part(v, Poly(mapOf(k to Exact.ONE)), false) }
            l = join(poly(l)); r = join(poly(r)); step(say("Add the like terms on each side, to have fewer of them", "ஒவ்வொரு புறத்திலும் ஒத்த உறுப்புகளைச் சேர்க்க"))
        }
        // from here on each side is ax + b
        var la = poly(l)["$x"]; var lb = poly(l)[""]; var ra = poly(r)["$x"]; var rb = poly(r)[""]
        fun side(a: Exact, b: Exact) = Poly(mapOf("$x" to a, "" to b)).show()
        fun now(why: String) { steps += Step(why, "${side(la, lb)} = ${side(ra, rb)}") }
        if (!la.isZero && !ra.isZero) {
            val take = if (la > ra) ra else la
            la -= take; ra -= take
            val t = Poly.term("$x", take.abs())
            now(if (take.sign > 0) say("Take $t away from both sides, so that $x stands on one side only", "$x ஒரு புறம் மட்டும் இருக்க, இருபுறமும் ${t}-ஐக் கழிக்க") else say("Add $t to both sides, so that $x stands on one side only", "$x ஒரு புறம் மட்டும் இருக்க, இருபுறமும் ${t}-ஐக் கூட்டுக"))
        }
        val side = if (la.isZero) rb to ra else lb to la
        if (!side.first.isZero) {
            val b = side.first; val left1 = Poly.term("$x", side.second)
            lb -= b; rb -= b
            now(if (b.sign > 0) say("Take ${n(b)} away from both sides, so that only $left1 is left on its side", "$left1 மட்டும் தனியாக இருக்க, இருபுறமும் ${n(b)}-ஐக் கழிக்க") else say("Add ${n(-b)} to both sides, so that only $left1 is left on its side", "$left1 மட்டும் தனியாக இருக்க, இருபுறமும் ${n(-b)}-ஐக் கூட்டுக"))
        }
        val k = if (la.isZero) ra else la; val other = if (la.isZero) lb else rb
        if (k != Exact.ONE) steps += Step(say("Divide both sides by $k, the number in front of $x, to get $x alone", "$x-இன் மதிப்பைப் பெற, இருபுறமும் $k ஆல் வகுக்க"), "$x = ${other.show()} ÷ ${if (k.sign < 0) "($k)" else "$k"} = ${n(answer)}")
        val at = mapOf(x to answer); val lv = left.value(at) ?: return null; if (lv != right.value(at)) return null
        return Solution(say, "${left.show()} = ${right.show()}", say("the value of $x", "$x-இன் மதிப்பு"), steps, "$x = ${n(answer)}" + mixed(answer),
            say("with $x = ${n(answer)}, the left side is ${n(lv)} and the right side is ${n(lv)}.", "$x = ${n(answer)} எனப் போட்டால், இடப்பக்கம் ${n(lv)}, வலப்பக்கம் ${n(lv)}."))
    }

    private fun Ex.bottoms(): List<String> = when (this) {
        is Ex.Num -> if (v.isWhole) emptyList() else listOf("${v.bottom}")
        is Ex.Two -> a.bottoms() + (if (op in "/÷") listOfNotNull(b.value()?.takeIf { it.isWhole && it != Exact.ONE }?.toString()) else b.bottoms())
        is Ex.Minus -> a.bottoms(); is Ex.Pow -> a.bottoms(); else -> emptyList()
    }

    private fun quadratic(left: Ex, right: Ex, whole: Poly, x: Char, before: List<Step>): Solution? {
        val steps = before.toMutableList()
        val m = Exact.of(Exact.lcm(whole.terms.values.map { it.bottom }), BigInteger.ONE)
        var p = whole * m; if (p["$x$x"].sign < 0) p = p * Exact.of(-1)
        val (a, b, c) = listOf(p["$x$x"], p["$x"], p[""])
        if (!p["$x"].isZero && (Poly.of(left) != p || right.value()?.isZero != true)) steps += Step(say("Bring everything to one side, so that the other side is 0", "மறுபக்கம் 0 ஆக, எல்லாவற்றையும் ஒரே பக்கம் கொண்டு வருக"), "$p = 0")
        val d = b * b - Exact.of(4) * a * c
        val given = "${left.show()} = ${right.show()}"
        if (d.sign < 0) return Solution(say, given, say("the values of $x", "$x-இன் மதிப்புகள்"), steps + Step(say("Work out b² - 4ac. It tells how many answers there are", "b² - 4ac கண்டுபிடிக்க. எத்தனை விடைகள் என்பதை இது சொல்லும்"), "${sq(b)} - 4 × ${br(a)} × ${br(c)} = $d") +
            Step(say("It is less than 0, and no real number has a square less than 0.", "இது 0-ஐ விடச் சிறியது. எந்த மெய்யெண்ணின் வர்க்கமும் 0-ஐ விடச் சிறியதாக இருக்காது."), ""), say("there is no real value of $x", "$x-க்கு மெய்யெண் விடை இல்லை"), "")
        val root = d.root(2)
        val answers: List<Exact>
        if (b.isZero) {
            if (root == null) return surd(steps, given, x, a, b, d)
            val s = -c / a
            steps += Step(say("Get ${x}² alone on one side", "${x}²-ஐத் தனியாக்குக"), "${x}² = ${n(s)}")
            val v = s.root(2)!!
            steps += Step(say("Take the square root. A number and its negative have the same square, so there are two answers", "வர்க்கமூலம் எடுக்க. ஓர் எண்ணுக்கும் அதன் எதிர் எண்ணுக்கும் ஒரே வர்க்கம், எனவே இரண்டு விடைகள்"), "$x = ${n(v)} ${say("or", "அல்லது")} $x = ${n(-v)}")
            answers = listOf(v, -v).distinct()
        } else {
            if (root == null) return surd(steps, given, x, a, b, d)
            val two = split(a.top, b.top, c.top)
            answers = listOf((-b + root) / (Exact.of(2) * a), (-b - root) / (Exact.of(2) * a)).distinct()
            if (c.isZero) steps += Step(say("Take out $x, because it is in both terms", "இரண்டு உறுப்புகளிலும் $x உள்ளதால் அதை வெளியே எடுக்க"), "$x(${Poly(mapOf("$x" to a, "" to b))}) = 0")
            else {
                val (u, v) = two ?: return null
                steps += Step(say("Look for two numbers whose product is ${if (a == Exact.ONE) "$c" else "$a × ${br(c)} = ${a * c}"} and whose sum is $b", "பெருக்கற்பலன் ${if (a == Exact.ONE) "$c" else "$a × ${br(c)} = ${a * c}"}, கூடுதல் $b வரும் இரண்டு எண்களைத் தேடுக"), "${br(u)} × ${br(v)} = ${u * v}, ${br(u)} + ${br(v)} = ${u + v}")
                val (f, g) = answers.let { l -> val y = l[0]; val z = l.getOrElse(1) { l[0] }; factor(x, y) to factor(x, z) }
                val lead = a / (f["$x"] * g["$x"])
                steps += Step(say("With these two numbers, write it as a product", "இந்த இரண்டு எண்களைக் கொண்டு பெருக்கலாக எழுதுக"), (if (lead == Exact.ONE) "" else "$lead") + (if (f == g) "($f)²" else "($f)($g)") + " = 0")
            }
            steps += Step(say("A product is 0 only when one of its parts is 0", "ஒரு பெருக்கற்பலன் 0 என்றால், அதன் ஒரு காரணி 0 ஆக இருக்க வேண்டும்"), answers.joinToString(say(" or ", " அல்லது ")) { "$x = ${n(it)}" })
        }
        if (answers.any { left.value(mapOf(x to it)).let { v -> v == null || v != right.value(mapOf(x to it)) } }) return null
        return Solution(say, given, say("the values of $x", "$x-இன் மதிப்புகள்"), steps, answers.joinToString(say(" or ", " அல்லது ")) { "$x = ${n(it)}" },
            say("both sides are equal when ", "இவற்றைப் போட்டால் இருபுறமும் சமம்: ") + answers.joinToString(say(" and when ", ", ")) { "$x = ${n(it)}" } + ".")
    }

    /** The equation's roots with a √ that has no end. */
    private fun surd(steps: MutableList<Step>, given: String, x: Char, a: Exact, b: Exact, d: Exact): Solution? {
        if (!d.isWhole) return null
        steps += Step(say("It has no whole-number factors, so use the formula $x = (-b ± √(b² - 4ac)) / 2a. First work out b² - 4ac", "முழு எண் காரணிகள் இல்லை, எனவே $x = (-b ± √(b² - 4ac)) / 2a என்ற சூத்திரத்தைப் பயன்படுத்துக. முதலில் b² - 4ac"), "b² - 4ac = $d")
        steps += Step(say("Put the numbers into the formula", "சூத்திரத்தில் எண்களைப் போடுக"), "$x = (${-b} ± √$d) / ${Exact.of(2) * a}")
        val r = Math.sqrt(d.toDouble()); val two = 2 * a.toDouble()
        val v = listOf((-b.toDouble() + r) / two, (-b.toDouble() - r) / two).map { "%.2f".format(java.util.Locale.ENGLISH, it) }
        return Solution(say, given, say("the values of $x", "$x-இன் மதிப்புகள்"), steps, "$x = (${-b} ± √$d) / ${Exact.of(2) * a}" + say(", about ", ", ஏறக்குறைய ") + v.joinToString(say(" or ", " அல்லது ")), "")
    }
    private fun factor(x: Char, root: Exact) = Poly(mapOf("$x" to Exact.of(root.bottom, BigInteger.ONE), "" to Exact.of(root.top.negate(), BigInteger.ONE)))
    private fun br(v: Exact) = if (v.sign < 0) "($v)" else "$v"
    private fun sq(v: Exact) = br(v) + "²"
    /** Two whole numbers with the product ac and the sum b. */
    private fun split(a: BigInteger, b: BigInteger, c: BigInteger): Pair<Exact, Exact>? {
        val r = Exact.of(b * b - BigInteger.valueOf(4) * a * c, BigInteger.ONE).root(2) ?: return null
        val u = (Exact.of(b, BigInteger.ONE) + r) / Exact.of(2); return (u to Exact.of(b, BigInteger.ONE) - u).takeIf { u.isWhole }
    }

    /** Two equations with two letters: one letter is taken out by making its numbers the same. */
    fun pair(first: Pair<Ex, Ex>, second: Pair<Ex, Ex>): Solution? {
        val names = (first.first.letters() + first.second.letters() + second.first.letters() + second.second.letters()).sorted()
        if (names.size != 2) return null
        val (x, y) = names
        fun norm(e: Pair<Ex, Ex>): List<Exact>? { val p = (Poly.of(e.first) ?: return null) - (Poly.of(e.second) ?: return null); return if (p.degree != 1) null else listOf(p["$x"], p["$y"], -p[""]) }
        val a = norm(first) ?: return null; val b = norm(second) ?: return null
        if ((a + b).any { !it.isWhole }) return null
        val det = a[0] * b[1] - a[1] * b[0]; if (det.isZero) return null
        val xv = (a[2] * b[1] - a[1] * b[2]) / det; val yv = (a[0] * b[2] - a[2] * b[0]) / det
        fun line(e: List<Exact>) = "${Poly(mapOf("$x" to e[0], "$y" to e[1]))} = ${e[2]}"
        val steps = mutableListOf<Step>()
        if (a.take(2).any { it.isZero } || b.take(2).any { it.isZero }) return null
        // the letter that needs the smaller multiplication goes
        fun need(i: Int) = Exact.lcm(listOf(a[i].top.abs(), b[i].top.abs()))
        val i = if (need(1) <= need(0)) 1 else 0; val gone = names[i]; val stays = names[1 - i]
        val l = Exact.of(need(i), BigInteger.ONE); val ma = l / a[i].abs(); val mb = l / b[i].abs()
        val a2 = a.map { it * ma }; val b2 = b.map { it * mb }
        if (ma != Exact.ONE || mb != Exact.ONE) steps += Step(say("Multiply the equations so that $gone has the same number, $l, in both", "இரண்டிலும் $gone-இன் கெழு $l ஆகச் சமன்பாடுகளைப் பெருக்குக"), "${line(a2)}${if (ma != Exact.ONE) " (× $ma)" else ""}\n${line(b2)}${if (mb != Exact.ONE) " (× $mb)" else ""}")
        val add = a2[i].sign != b2[i].sign
        // the bigger one first, so that what is left is positive
        val swap = !add && a2[1 - i] < b2[1 - i]
        val r = a2.zip(b2) { p, q -> if (add) p + q else if (swap) q - p else p - q }
        steps += Step(if (add) say("Add the two equations. The $gone terms have opposite signs, so they go away", "இரண்டு சமன்பாடுகளையும் கூட்டுக. $gone உறுப்புகளுக்கு எதிர்க்குறி உள்ளதால் அவை நீங்கும்") else say("Take ${if (swap) "the first equation from the second" else "the second equation from the first"}. The $gone terms are the same, so they go away", "${if (swap) "இரண்டாவதிலிருந்து முதல் சமன்பாட்டைக்" else "முதலாவதிலிருந்து இரண்டாவது சமன்பாட்டைக்"} கழிக்க. $gone உறுப்புகள் சமம் என்பதால் அவை நீங்கும்"), "${Poly.term("$stays", r[1 - i])} = ${r[2]}")
        val sv = if (i == 1) xv else yv; val gv = if (i == 1) yv else xv
        if (r[1 - i] != Exact.ONE) steps += Step(say("Divide by ${r[1 - i]} to get $stays", "$stays-ஐப் பெற ${r[1 - i]} ஆல் வகுக்க"), "$stays = ${r[2]} ÷ ${br(r[1 - i])} = $sv")
        steps += Step(say("Put $stays = $sv into the first equation to find $gone", "$gone-ஐக் கண்டுபிடிக்க, முதல் சமன்பாட்டில் $stays = $sv எனப் போடுக"), "${Poly(mapOf("$gone" to a[i], "" to a[1 - i] * sv))} = ${a[2]}\n$gone = $gv")
        val at = mapOf(x to xv, y to yv)
        if (first.first.value(at) != first.second.value(at) || second.first.value(at) != second.second.value(at)) return null
        return Solution(say, "${first.first.show()} = ${first.second.show()} ${say("and", "மற்றும்")} ${second.first.show()} = ${second.second.show()}", say("$x and $y", "$x, $y"), steps, "$x = $xv, $y = $yv", say("both equations are true with these numbers.", "இந்த எண்களுக்கு இரண்டு சமன்பாடுகளும் சரி."))
    }

    // ---------- calculations with numbers ----------

    private fun mixed(v: Exact) = if (v.isWhole || decimals && v.isShort || v.abs() < Exact.ONE) "" else { val w = v.abs().top / v.bottom; " (${if (v.sign < 0) "-" else ""}$w ${v.abs() - Exact.of(w, BigInteger.ONE)})" }
    private fun list(l: List<String>) = if (l.size < 2) l.joinToString() else l.dropLast(1).joinToString(", ") + say(" and ", ", ") + l.last()

    /** Works out one thing after another, in the right order: brackets, powers, × and ÷, then + and -. */
    fun calculation(e: Ex, indian: Boolean = false): Solution? {
        val v = e.value() ?: return null
        if (e is Ex.Num) return null
        decimals = e.hasDecimal()
        val steps = mutableListOf<Step>()
        var now = e.unmixed()
        if (e.hasMixed()) steps += Step(say("Write the mixed numbers as fractions: whole number × bottom + top", "கலப்பு எண்களைப் பின்னங்களாக மாற்றுக: முழு எண் × பகுதி + தொகுதி"), now.show(indian))
        while (now !is Ex.Num) {
            if (steps.size > 7) return null
            val (next, why) = reduce(now) ?: return null
            steps += Step(why, next.show(indian)); now = next
        }
        if (now.v != v) return null
        steps.firstOrNull()?.let { steps[0] = it.copy(sum = "${e.show(indian)}\n= ${it.sum}") }
        for (i in 1 until steps.size) steps[i] = steps[i].copy(sum = "= ${steps[i].sum}")
        val shown = v.show(decimals, indian = indian)
        return Solution(say, e.show(indian), say("its value", "அதன் மதிப்பு"), steps, shown + mixed(v), say("the app worked it out a second way, all at once, and got the same.", "செயலி இதை வேறு வழியில் மீண்டும் கணக்கிட்டது. அதே விடை வந்தது."))
    }

    private fun num(v: Exact, vararg of: Ex) = Ex.Num(v, of.any { it is Ex.Num && it.decimal } && v.ends)

    /** The next thing to do in [e], and why. */
    private fun reduce(e: Ex): Pair<Ex, String>? = when (e) {
        is Ex.Num, is Ex.Var -> null
        is Ex.Minus -> if (e.a is Ex.Num) num(-e.a.v, e.a) to say("Take the minus sign to the number", "கழித்தல் குறியை எண்ணுடன் சேர்க்க") else reduce(e.a)?.let { (a, w) -> Ex.Minus(a) to w }
        is Ex.Pow -> if (e.a is Ex.Num) e.value()?.let { num(it, e.a) to (if (e.n < 0) say("A negative power means 1 divided by that power", "எதிர்ம அடுக்கு என்றால் 1-ஐ அந்த அடுக்கால் வகுப்பது") else if (e.n == 0) say("Any number to the power 0 is 1", "எந்த எண்ணின் அடுக்கும் 0 எனில் மதிப்பு 1") else say("Work out the power: multiply the number by itself, ${e.n} of them", "அடுக்கைக் கணக்கிடுக: அதே எண்ணை ${e.n} முறை எழுதிப் பெருக்குக")) } else reduce(e.a)?.let { (a, w) -> Ex.Pow(a, e.n) to w }
        is Ex.Root -> if (e.a is Ex.Num) e.value()?.let { num(it, e.a) to say("Take the root: ${it.show()}${Ex.raised(e.n)} is ${e.a.v.show()}", "மூலம் எடுக்க: ${it.show()}${Ex.raised(e.n)} = ${e.a.v.show()}") } else reduce(e.a)?.let { (a, w) -> Ex.Root(e.n, a) to w }
        is Ex.Two -> two(e)
    }

    /** All that is added up at this level, with its sign. */
    private fun terms(e: Ex, plus: Boolean = true): List<Pair<Boolean, Ex>> = if (e is Ex.Two && e.op in "+-") terms(e.a, plus) + ((plus == (e.op == '+')) to e.b) else listOf(plus to e)
    private fun join(l: List<Pair<Boolean, Ex>>) = l.drop(1).fold(l[0].second) { a, (plus, b) -> Ex.Two(if (plus) '+' else '-', a, b) }

    private fun two(e: Ex.Two): Pair<Ex, String>? {
        if (e.op in "+-") {
            val l = terms(e)
            val i = l.indexOfFirst { it.second !is Ex.Num }
            if (i >= 0) {
                val inner = l[i].second
                val (t, w) = reduce(inner) ?: return null
                val first = if (t is Ex.Num && inner is Ex.Two && inner.op in "×÷/" && !w.startsWith("=")) say("Do × and ÷ before + and -. ", "+, - க்கு முன் ×, ÷ செய்ய வேண்டும். ") + w else w
                return join(l.mapIndexed { j, p -> if (j == i) p.first to t else p }) to first
            }
            val nums = l.map { it.second as Ex.Num }
            val total = l.fold(Exact.ZERO) { a, (plus, t) -> val v = (t as Ex.Num).v; if (plus) a + v else a - v }
            if (nums.all { it.v.isWhole || it.decimal }) return num(total, *nums.toTypedArray()) to if (nums.size == 2 && !l[1].first && nums[1].v.sign < 0) say("Taking away a negative number is the same as adding it", "எதிர்ம எண்ணைக் கழிப்பது, அதைக் கூட்டுவதற்குச் சமம்") else say("Add and subtract from left to right", "இடமிருந்து வலமாகக் கூட்டிக் கழிக்க")
            val lcm = Exact.lcm(nums.map { it.v.bottom }); val b = Exact.of(lcm, BigInteger.ONE)
            val bottoms = nums.map { it.v.bottom }.filter { it != BigInteger.ONE }.distinct()
            val tops = l.mapIndexed { j, (plus, t) -> val v = (t as Ex.Num).v * b; (if (j == 0) (if (plus) "" else "-") else if (plus) " + " else " - ") + br(v) }.joinToString("")
            return num(total) to (if (bottoms.size > 1 || nums.any { it.v.isWhole }) say("Fractions can be added only with the same bottom number. The LCM of ${list(bottoms.map { "$it" })} is $lcm, so write them all over $lcm: ($tops)/$lcm. Then add the top numbers", "பகுதிகள் சமமாக இருந்தால்தான் பின்னங்களைக் கூட்ட முடியும். ${list(bottoms.map { "$it" })} இவற்றின் மீ.சி.ம. $lcm, எனவே எல்லாவற்றையும் $lcm-இன் கீழ் எழுதுக: ($tops)/$lcm. பிறகு தொகுதிகளைக் கூட்டுக")
                else say("The bottom numbers are the same, so work with the top numbers only: ($tops)/$lcm", "பகுதிகள் சமம், எனவே தொகுதிகளை மட்டும் கணக்கிடுக: ($tops)/$lcm"))
        }
        // brackets first, from the left
        for (left in listOf(true, false)) {
            val side = if (left) e.a else e.b
            if (side is Ex.Num) continue
            val (t, w) = reduce(side) ?: return null
            return (if (left) e.copy(a = t, close = false) else e.copy(b = t, close = false)) to if (side is Ex.Two && side.op in "+-") say("Work out the bracket first. ", "முதலில் அடைப்புக்குறிக்குள் உள்ளதைக் கணக்கிடுக. ") + w else w
        }
        val a = e.a as Ex.Num; val b = e.b as Ex.Num
        val v = e.value() ?: return null
        val simple = (a.v.isWhole || a.decimal) && (b.v.isWhole || b.decimal)
        if (e.op == '×') return num(v, a, b) to if (simple) say("Multiply ${a.show()} by ${b.show()}", "${a.show()}-ஐ ${b.show()} ஆல் பெருக்குக") else say("Multiply fractions: top × top, bottom × bottom, then cancel what divides both", "பின்னங்களைப் பெருக்க: தொகுதி × தொகுதி, பகுதி × பகுதி, பிறகு பொதுக் காரணிகளை நீக்குக")
        if (!simple && !b.v.isWhole) return Ex.Two('×', a, Ex.Num(Exact.ONE / b.v)) to say("Dividing by a fraction is the same as multiplying by it turned upside down", "ஒரு பின்னத்தால் வகுப்பது, அதன் தலைகீழியால் பெருக்குவதற்குச் சமம்")
        return num(v, a, b) to (if (v.isWhole || a.decimal || b.decimal) say("Divide ${a.show()} by ${b.show()}", "${a.show()}-ஐ ${b.show()} ஆல் வகுக்க") else say("Write the division as a fraction and cancel what divides both", "வகுத்தலைப் பின்னமாக எழுதி, பொதுக் காரணிகளை நீக்குக"))
    }

    // ---------- expressions with letters ----------

    /** Two brackets, or one to a power, that a rule from school opens at once. */
    fun expand(e: Ex): Solution? {
        val p = Poly.of(e) ?: return null
        val steps = mutableListOf<Step>()
        fun ends(x: Ex): Pair<Poly, Poly>? { val q = Poly.of(x) ?: return null; if (q.terms.size != 2) return null; val t = q.terms.entries.map { Poly(mapOf(it.key to it.value)) }; return t[0] to t[1] }
        // the order as written: (3 + x) has 3 first
        fun written(x: Ex): Pair<Poly, Poly>? { val t = (x as? Ex.Two)?.takeIf { it.op in "+-" } ?: return ends(x); val a = Poly.of(t.a) ?: return null; val b = (Poly.of(t.b) ?: return null) * Exact.of(if (t.op == '+') 1 else -1); return if (a.terms.size == 1 && b.terms.size == 1) a to b else null }
        fun b(q: Poly) = q.show().let { if (it.length > 1 && it.toIntOrNull()?.let { n -> n >= 0 } != true) "($it)" else it }
        fun minus(q: Poly) = q * Exact.of(-1)
        val square = (e as? Ex.Pow)?.takeIf { it.n in 2..3 }
        if (square != null) {
            val (a, c) = written(square.a) ?: return null
            val neg = c.terms.values.first().sign < 0; val d = if (neg) minus(c) else c
            if (square.n == 2) {
                steps += Step(say("Use the identity (a ${if (neg) "-" else "+"} b)² = a² ${if (neg) "-" else "+"} 2ab + b², because this has the same form. Here a = $a and b = $d", "(a ${if (neg) "-" else "+"} b)² = a² ${if (neg) "-" else "+"} 2ab + b² என்ற முற்றொருமையைப் பயன்படுத்துக. இங்கே a = $a, b = $d"), "${b(a)}² ${if (neg) "-" else "+"} 2 × ${b(a)} × ${b(d)} + ${b(d)}²")
            } else steps += Step(say("Use the identity (a ${if (neg) "-" else "+"} b)³ = a³ ${if (neg) "-" else "+"} 3a²b + 3ab² ${if (neg) "-" else "+"} b³. Here a = $a and b = $d", "(a ${if (neg) "-" else "+"} b)³ = a³ ${if (neg) "-" else "+"} 3a²b + 3ab² ${if (neg) "-" else "+"} b³ என்ற முற்றொருமையைப் பயன்படுத்துக. இங்கே a = $a, b = $d"), "${b(a)}³ ${if (neg) "-" else "+"} 3 × ${b(a)}² × ${b(d)} + 3 × ${b(a)} × ${b(d)}² ${if (neg) "-" else "+"} ${b(d)}³")
            steps += Step(say("Work out each term", "ஒவ்வோர் உறுப்பையும் கணக்கிடுக"), p.show())
        } else {
            val two = (e as? Ex.Two)?.takeIf { it.op == '×' } ?: return null
            val f = Poly.of(two.a) ?: return null; val g = Poly.of(two.b) ?: return null
            if (f.terms.size > 3 || g.terms.size > 4 || f.terms.size == 1 && g.terms.size == 1) return null
            val l = written(two.a); val m = written(two.b)
            if (l != null && m != null && l.first == m.first && l.second == minus(m.second)) {
                val d = if (l.second.terms.values.first().sign < 0) m.second else l.second
                steps += Step(say("Use the identity (a + b)(a - b) = a² - b², because only the sign in the middle is different. Here a = ${l.first} and b = $d", "(a + b)(a - b) = a² - b² என்ற முற்றொருமையைப் பயன்படுத்துக. இங்கே a = ${l.first}, b = $d"), "${b(l.first)}² - ${b(d)}²")
                steps += Step(say("Work out the squares", "வர்க்கங்களைக் கணக்கிடுக"), p.show())
            } else {
                val products = f.terms.flatMap { (k, v) -> g.terms.map { (j, w) -> Poly(mapOf(k to v)) * Poly(mapOf(j to w)) } }
                val long = products.joinToString("") { t -> t.show().let { if (it.startsWith("-")) " - ${it.drop(1)}" else " + $it" } }.removePrefix(" + ").let { if (it.startsWith(" - ")) "-" + it.drop(3) else it }
                steps += Step(if (f.terms.size == 1 || g.terms.size == 1) say("Multiply every term in the bracket by ${if (f.terms.size == 1) f else g}, because the bracket is taken that many times", "அடைப்புக்குறிக்குள் உள்ள ஒவ்வோர் உறுப்பையும் ${if (f.terms.size == 1) f else g} ஆல் பெருக்குக") else say("Multiply every term of the first bracket by every term of the second", "முதல் அடைப்புக்குறியின் ஒவ்வோர் உறுப்பையும் இரண்டாவதன் ஒவ்வோர் உறுப்பாலும் பெருக்குக"), long)
                if (long != p.show()) steps += Step(say("Add the like terms, the ones with the same letters", "ஒத்த உறுப்புகளைச் சேர்க்க"), p.show())
            }
        }
        return Solution(say, e.show(), say("the same without brackets", "அடைப்புக்குறி இல்லாத வடிவம்"), steps, p.show(), tried(e, p))
    }

    /** Puts numbers into both forms. They were already compared term by term; this is what a student can do too. */
    private fun tried(e: Ex, p: Poly): String {
        val names = e.letters().sorted(); val at = names.mapIndexed { i, c -> c to Exact.of(i + 2) }.toMap()
        val v = e.value(at) ?: return ""
        val w = p.terms.entries.fold(Exact.ZERO) { a, (k, n) -> a + k.fold(n) { b, c -> b * at.getValue(c) } }
        return if (v != w) "" else at.entries.joinToString(", ") { "${it.key} = ${it.value}" }.let { say("with $it, both forms give $v.", "$it எனப் போட்டால், இரண்டு வடிவங்களும் $v தருகின்றன.") }
    }

    /** Adds and takes away: like terms together. */
    fun simplify(e: Ex, first: Step? = null, given: String = e.show(), find: String? = null): Solution? {
        val p = Poly.of(e) ?: return null
        val all = terms(e).flatMap { (plus, t) -> (Poly.of(t) ?: return null).terms.map { (k, v) -> k to if (plus) v else -v } }
        if (all.size > 32) return null
        val steps = listOfNotNull(first).toMutableList()
        val opened = all.joinToString("") { (k, v) -> (if (v.sign < 0) " - " else " + ") + Poly.term(k, v.abs()) }.removePrefix(" + ").let { if (it.startsWith(" - ")) "-" + it.drop(3) else it }
        if (opened != e.show()) steps += Step(say("Open the brackets. A minus before a bracket changes every sign inside it", "அடைப்புக்குறிகளை நீக்குக. அடைப்புக்கு முன் கழித்தல் குறி இருந்தால், உள்ளே உள்ள எல்லாக் குறிகளும் மாறும்"), opened)
        val sorted = p.terms.keys.toList() + all.map { it.first }.distinct().filter { it !in p.terms.keys }
        val together = sorted.joinToString(" + ") { k -> val l = all.filter { it.first == k }.map { it.second }; if (l.size == 1) Poly.term(k, l[0]) else "(" + l.drop(1).fold(l[0].show()) { a, v -> a + (if (v.sign < 0) " - " else " + ") + v.abs() } + ")" + Poly.letters(k) }.replace("+ -", "- ")
        if (sorted.any { k -> all.count { it.first == k } > 1 }) steps += Step(say("Put the like terms together: only terms with the same letters and powers can be added", "ஒத்த உறுப்புகளை ஒன்றாக எழுதுக: ஒரே எழுத்தும் அடுக்கும் உள்ளவற்றை மட்டுமே கூட்ட முடியும்"), together)
        steps += Step(say("Add the numbers in front of the letters", "எழுத்துகளுக்கு முன் உள்ள எண்களைக் கூட்டுக"), p.show())
        return Solution(say, given, find ?: say("the simplest form", "எளிய வடிவம்"), steps, p.show(), tried(e, p))
    }

    /** Three expressions and more, put together. */
    fun sum(l: List<Ex>): Solution? = simplify(l.reduce { a, b -> Ex.Two('+', a, b) }, Step(say("To add expressions, write them all in one line", "கோவைகளைக் கூட்ட, எல்லாவற்றையும் ஒரே வரியில் எழுதுக"), l.joinToString(" + ") { x -> x.show().let { if (x is Ex.Two && x.op in "+-" || it.startsWith("-")) "($it)" else it } }), list(l.map { it.show() }), say("their sum", "இவற்றின் கூடுதல்"))

    /** Several expressions multiplied, one after the other. */
    fun product(l: List<Ex>): Solution? {
        val p = l.map { Poly.of(it) ?: return null }; if (p.any { it.terms.isEmpty() }) return null
        val all = p.reduce { a, b -> a * b }; if (all.degree > 9 || all.terms.size > 12) return null
        fun b(q: Poly) = q.show().let { if (q.terms.size > 1 || it.startsWith("-")) "($it)" else it }
        val steps = mutableListOf<Step>()
        if (p.all { it.terms.size == 1 }) {
            val n = p.map { it.terms.values.first() }; val k = p.map { it.terms.keys.first() }.filter { it.isNotEmpty() }
            steps += Step(say("Multiply the numbers in front of the letters", "எழுத்துகளுக்கு முன் உள்ள எண்களைப் பெருக்குக"), n.joinToString(" × ") { v -> v.show().let { if (v.sign < 0) "($it)" else it } } + " = " + n.reduce { a, v -> a * v }.show())
            steps += Step(say("Multiply the letters. The same letter several times is a power", "எழுத்துகளைப் பெருக்குக. ஒரே எழுத்து பல முறை வந்தால் அது அடுக்கு"), k.joinToString(" × ") { Poly.letters(it) } + " = " + Poly.letters(k.joinToString("").toList().sorted().joinToString("")))
            steps += Step(say("Put both together", "இரண்டையும் சேர்த்து எழுதுக"), all.show())
        } else {
            var now = p[0]
            for (i in 1 until p.size) { val next = now * p[i]; steps += Step(if (i == 1) say("Multiply the first two: every term of one by every term of the other", "முதல் இரண்டையும் பெருக்குக: ஒன்றின் ஒவ்வோர் உறுப்பையும் மற்றதன் ஒவ்வோர் உறுப்பாலும்") else say("Multiply that by the next one", "அதை அடுத்ததால் பெருக்குக"), "${b(now)} × ${b(p[i])} = ${next.show()}"); now = next }
        }
        val e = l.reduce { a, x -> Ex.Two('×', a, x) }
        return Solution(say, list(l.map { it.show() }), say("their product", "இவற்றின் பெருக்கற்பலன்"), steps, all.show(), tried(e, all))
    }

    /** "Subtract A from B" is B - A. */
    fun between(a: Ex, b: Ex, subtract: Boolean): Solution? {
        val e = if (subtract) Ex.Two('-', b, a) else Ex.Two('+', a, b)
        val first = if (subtract) Step(say("\u201cSubtract A from B\u201d means B - A, so the second expression comes first", "\u201cB-லிருந்து A-ஐக் கழிக்க\u201d என்றால் B - A. எனவே இரண்டாவது கோவை முதலில் வரும்"), "(${b.show()}) - (${a.show()})") else null
        return simplify(e, first, "${a.show()} ${say("and", "மற்றும்")} ${b.show()}", if (subtract) say("the second minus the first", "இரண்டாவது - முதலாவது") else say("their sum", "இவற்றின் கூடுதல்"))
    }

    fun factorise(e: Ex): Solution? {
        val p = Poly.of(e) ?: return null
        if (p.terms.size !in 2..4 || p.terms.values.any { !it.isWhole }) return null
        val steps = mutableListOf<Step>()
        val g = Exact.of(Exact.gcd(p.terms.values.map { it.top }), BigInteger.ONE)
        var common = p.terms.keys.first(); for (k in p.terms.keys) common = common.toSet().joinToString("") { c -> "$c".repeat(minOf(common.count { it == c }, k.count { it == c })) }
        val out = Poly(mapOf(common to g))
        fun without(k: String): String { var r = k; common.forEach { c -> r = r.replaceFirst("$c", "") }; return r }
        var rest = Poly(p.terms.entries.associate { (k, v) -> without(k) to v / g })
        var lead = if (out == Poly.of(1)) "" else out.show()
        if (rest.terms.values.first().sign < 0) { rest = rest * Exact.of(-1); lead = if (lead.isEmpty()) "-" else "-$lead" }
        if (lead.isNotEmpty()) steps += Step(say("Every term can be divided by ${lead.ifEmpty { "-1" }.let { if (it == "-") "-1" else it }}, so take it out", "எல்லா உறுப்புகளும் ${if (lead == "-") "-1" else lead} ஆல் வகுபடும், எனவே அதை வெளியே எடுக்க"), "$lead(${rest})")
        var result = "$lead(${rest})"; var found = lead.isNotEmpty() && rest.terms.size > 1
        val t = rest.terms.entries.toList()
        fun half(k: String, v: Exact): Poly? { val r = v.root(2) ?: return null; if (k.toSet().any { c -> k.count { it == c } % 2 == 1 }) return null; return Poly(mapOf(k.toSet().joinToString("") { c -> "$c".repeat(k.count { it == c } / 2) } to r)) }
        val squares = t.map { half(it.key, it.value.abs()) }
        fun b(q: Poly) = if (q.show().length > 1) "($q)" else q.show()
        if (t.size == 2 && t[0].value.sign > 0 && t[1].value.sign < 0 && squares.all { it != null }) {
            val a = squares[0]!!; val c = squares[1]!!
            steps += Step(say("Both terms are squares with a minus between them, so use a² - b² = (a + b)(a - b). Here a = $a and b = $c", "இரண்டும் வர்க்கங்கள், நடுவில் கழித்தல் குறி. எனவே a² - b² = (a + b)(a - b). இங்கே a = $a, b = $c"), "$lead${if (lead.isEmpty()) "" else "["}${b(a)}² - ${b(c)}²${if (lead.isEmpty()) "" else "]"}")
            result = "$lead(${a + c})(${a - c})"; steps += Step(say("Write the two brackets", "இரண்டு அடைப்புக்குறிகளாக எழுதுக"), result); found = true
        } else if (t.size == 3) {
            // x² + 7x + 12, also 4x² + 12xy + 9y²
            val first = half(t[0].key, Exact.ONE); val last = half(t[2].key, Exact.ONE)
            if (first != null && last != null && (first * last).terms.keys.single() == t[1].key) {
                val (a, m, c) = t.map { it.value }
                val fl = first.terms.keys.single(); val ll = last.terms.keys.single()
                fun two(u: Exact, v: Exact) = Poly(mapOf(fl to u, ll to v))
                if (squares[0] != null && squares[2] != null && t[2].value.sign > 0 && m.abs() == Exact.of(2) * squares[0]!!.terms.values.single() * squares[2]!!.terms.values.single()) {
                    val s = if (m.sign < 0) "-" else "+"; val q = squares[0]!!; val w = squares[2]!!
                    steps += Step(say("The first and last terms are squares, and the middle one is 2 × $q × $w. So use a² $s 2ab + b² = (a $s b)², with a = $q and b = $w", "முதல், கடைசி உறுப்புகள் வர்க்கங்கள்; நடு உறுப்பு 2 × $q × $w. எனவே a² $s 2ab + b² = (a $s b)². இங்கே a = $q, b = $w"), "$lead(${if (m.sign < 0) q - w else q + w})²")
                    result = steps.last().sum; found = true
                } else split(a.top, m.top, c.top)?.let { (u, v) ->
                    val (r, s) = if (u.abs() >= v.abs() || a != Exact.ONE) u to v else v to u
                    steps += Step(say("Look for two numbers whose product is ${if (a == Exact.ONE) "$c" else "$a × ${br(c)} = ${a * c}"} and whose sum is $m", "பெருக்கற்பலன் ${if (a == Exact.ONE) "$c" else "$a × ${br(c)} = ${a * c}"}, கூடுதல் $m வரும் இரண்டு எண்களைத் தேடுக"), "${br(r)} × ${br(s)} = ${r * s}, ${br(r)} + ${br(s)} = ${r + s}")
                    val mid = t[1].key
                    fun plus(l: List<Pair<String, Exact>>) = l.joinToString("") { (k, w) -> (if (w.sign < 0) " - " else " + ") + Poly.term(k, w.abs()) }.removePrefix(" + ")
                    steps += Step(say("Split the middle term with these two numbers", "இந்த எண்களைக் கொண்டு நடு உறுப்பைப் பிரிக்க"), plus(listOf(t[0].key to a, mid to r, mid to s, t[2].key to c)))
                    val h = Exact.of(Exact.gcd(listOf(a.top, r.top)), BigInteger.ONE); val common2 = two(a / h, r / h); val other = s / (a / h)
                    if (common2 * two(h, other) != rest) return null
                    steps += Step(say("Take out what is common in each pair", "ஒவ்வொரு சோடியிலும் பொதுவானதை வெளியே எடுக்க"), "${Poly(mapOf(fl to h))}($common2) ${if (other.sign < 0) "-" else "+"} ${Poly.term(ll, other.abs())}($common2)")
                    result = lead + "($common2)(${two(h, other)})"; steps += Step(say("The bracket ($common2) is in both parts, so take it out", "($common2) இரண்டிலும் உள்ளது, எனவே அதை வெளியே எடுக்க"), result); found = true
                }
            }
        }
        if (!found) return null
        // the result must give the same expression again
        val again = Ex.read(result)?.let { Poly.of(it) }
        if (again != p) return null
        return Solution(say, e.show(), say("its factors", "அதன் காரணிகள்"), steps, result, say("multiplying the brackets out gives ${p.show()} again.", "அடைப்புக்குறிகளைப் பெருக்கினால் மீண்டும் ${p.show()} வருகிறது."))
    }

    /** The value of an expression when its letters are known. */
    fun valueAt(e: Ex, at: Map<Char, Exact>): Solution? {
        if (e.letters() != at.keys) return null
        val v = e.value(at) ?: return null
        fun put(x: Ex): Ex = when (x) { is Ex.Var -> Ex.Num(at.getValue(x.name)); is Ex.Num -> x; is Ex.Two -> x.copy(a = put(x.a), b = put(x.b), close = x.close && x.b is Ex.Two); is Ex.Minus -> Ex.Minus(put(x.a)); is Ex.Pow -> Ex.Pow(put(x.a), x.n); is Ex.Root -> Ex.Root(x.n, put(x.a)) }
        val with = put(e); val names = at.entries.joinToString(", ") { "${it.key} = ${it.value}" }
        val rest = if (with is Ex.Num) emptyList() else calculation(with)?.steps ?: return null
        val steps = listOf(Step(say("Put $names in place of the letter${if (at.size > 1) "s" else ""}", "எழுத்துக்குப் பதிலாக $names எனப் போடுக"), with.show())) + rest.mapIndexed { i, s -> if (i == 0) s.copy(sum = "= " + s.sum.substringAfter("\n= ")) else s }
        return Solution(say, "${e.show()}, $names", say("its value", "அதன் மதிப்பு"), steps, n(v) + mixed(v), say("the app worked it out a second way, all at once, and got the same.", "செயலி இதை வேறு வழியில் மீண்டும் கணக்கிட்டது. அதே விடை வந்தது."))
    }

    // ---------- squares, cubes and their roots ----------

    private fun primes(n: Long): List<Long> { val l = mutableListOf<Long>(); var v = n; var p = 2L; while (p * p <= v) { while (v % p == 0L) { l += p; v /= p }; p++ }; if (v > 1) l += v; return l }
    private fun product(l: List<Long>) = if (l.isEmpty()) "1" else l.joinToString(" × ")

    fun root(v: Exact, k: Int): Solution? {
        val r = v.root(k)
        if (!v.isWhole || v.sign <= 0 || v.top.bitLength() > 40) return null
        val word = if (k == 2) say("square root", "வர்க்கமூலம்") else say("cube root", "கனமூலம்")
        val sign = if (k == 2) "√" else "∛"; val l = primes(v.top.toLong()); val of = "$sign$v"
        val steps = mutableListOf(Step(say("Split $v into prime factors, by dividing by 2, 3, 5 and so on as often as it goes", "$v-ஐ 2, 3, 5 ... ஆல் வகுத்துப் பகாக் காரணிகளாகப் பிரிக்க"), "$v = ${product(l)}"))
        if (r == null) {
            // √72 = 6√2
            val count = l.groupingBy { it }.eachCount(); val out = count.flatMap { (p, n) -> List(n / k) { p } }; val left = count.flatMap { (p, n) -> List(n % k) { p } }
            val about = "%.3f".format(java.util.Locale.ENGLISH, if (k == 2) Math.sqrt(v.toDouble()) else Math.cbrt(v.toDouble()))
            val o = out.fold(1L, Long::times); val i = left.fold(1L, Long::times)
            steps += if (o > 1) Step(say("Each ${if (k == 2) "pair" else "group of three"} of equal factors gives one factor outside the root; the rest stays inside", "சம காரணிகளின் ஒவ்வொரு ${if (k == 2) "சோடியிலிருந்தும்" else "மூன்றிலிருந்தும்"} ஒன்று வெளியே வரும்; மற்றவை உள்ளேயே இருக்கும்"), "$of = $o$sign$i") else Step(say("No factor comes ${if (k == 2) "twice" else "three times"}, so $v isn't a perfect ${if (k == 2) "square" else "cube"} and its root has no end", "எந்தக் காரணியும் ${if (k == 2) "இரண்டு" else "மூன்று"} முறை வரவில்லை, எனவே $v ஒரு முழு ${if (k == 2) "வர்க்கம்" else "கனம்"} அல்ல"), "")
            return Solution(say, "$v", say("its $word", "அதன் $word"), steps, "$of = ${if (o > 1) "$o$sign$i, " else ""}${say("about", "ஏறக்குறைய")} $about", "")
        }
        val one = l.filterIndexed { i, _ -> i % k == 0 }
        steps += Step(if (k == 2) say("Put equal factors in pairs, because a square root needs each factor twice, and take one from each pair", "சம காரணிகளைச் சோடிகளாகப் பிரித்து, ஒவ்வொரு சோடியிலிருந்தும் ஒன்றை எடுக்க") else say("Put equal factors in groups of three, because a cube needs each factor three times, and take one from each group", "சம காரணிகளை மூன்று மூன்றாகப் பிரித்து, ஒவ்வொன்றிலிருந்தும் ஒன்றை எடுக்க"), "$of = ${product(one)} = $r".let { if (one.size == 1) "$of = $r" else it })
        return Solution(say, "$v", say("its $word", "அதன் $word"), steps, "$of = $r", "${List(k) { "$r" }.joinToString(" × ")} = $v.")
    }

    /** The smallest number that makes [v] a perfect square or cube. */
    fun toPerfect(v: Exact, k: Int, divide: Boolean): Solution? {
        if (!v.isWhole || v.sign <= 0 || v.top.bitLength() > 40) return null
        val l = primes(v.top.toLong()); val count = l.groupingBy { it }.eachCount().toSortedMap()
        val need = count.filterValues { it % k != 0 }.flatMap { (p, n) -> List(if (divide) n % k else k - n % k) { p } }
        val m = need.fold(1L, Long::times); val whole = Exact.of(m); val made = if (divide) v / whole else v * whole
        val r = made.root(k) ?: return null
        val name = if (k == 2) say("perfect square", "முழு வர்க்கம்") else say("perfect cube", "முழு கனம்")
        val steps = listOf(
            Step(say("Split $v into prime factors", "$v-ஐப் பகாக் காரணிகளாகப் பிரிக்க"), "$v = ${product(l)} = ${count.entries.joinToString(" × ") { (p, n) -> "$p" + if (n > 1) Ex.raised(n) else "" }}"),
            Step(say("In a $name every prime factor comes in groups of ${if (k == 2) "two" else "three"}. Look which factors don't", "$name என்றால் ஒவ்வொரு பகாக் காரணியும் ${if (k == 2) "இரண்டு இரண்டாக" else "மூன்று மூன்றாக"} வர வேண்டும். எது அப்படி வரவில்லை என்று பார்க்க"), if (need.isEmpty()) say("all of them do", "எல்லாம் வருகின்றன") else count.filterValues { it % k != 0 }.entries.joinToString(", ") { (p, n) -> say("$p comes $n time${if (n > 1) "s" else ""}", "$p: $n முறை") }),
            Step(if (divide) say("Divide by the factors that are too many", "கூடுதலாக உள்ள காரணிகளால் வகுக்க") else say("Multiply by the factors that are missing", "குறைவாக உள்ள காரணிகளால் பெருக்குக"), "${product(need)}${if (need.size > 1) " = $m" else ""}"),
        )
        return Solution(say, "$v", if (divide) say("the smallest number to divide it by, to get a $name", "$name கிடைக்க வகுக்க வேண்டிய மிகச் சிறிய எண்") else say("the smallest number to multiply it by, to get a $name", "$name கிடைக்கப் பெருக்க வேண்டிய மிகச் சிறிய எண்"), steps, "$m", "$v ${if (divide) "÷" else "×"} $m = $made = $r${Ex.raised(k)}.")
    }

    /** 103 × 97 and 47² with an identity. */
    fun byIdentity(a: Exact, b: Exact): Solution? {
        if (!a.isWhole || !b.isWhole || a.sign <= 0 || b.sign <= 0 || a.top.bitLength() > 24) return null
        val x = a.top.toLong(); val y = b.top.toLong()
        val unit = generateSequence(10L) { it * 10 }.takeWhile { it <= maxOf(x, y) * 2 }.last().let { u -> if (u > maxOf(x, y)) u / 10 else u }
        fun near(v: Long) = (v + unit / 2) / unit * unit
        val m = if (x == y) near(x).let { if (it == x || it == 0L) (x + 5) / 10 * 10 else it }.let { if (kotlin.math.abs(x - it) > 9 && x > 20) (x + 5) / 10 * 10 else it } else (x + y) / 2
        val d = x - m
        val v = a * b; val given = if (x == y) "$x²" else "$x × $y"
        fun done(steps: List<Step>) = Solution(say, given, say("its value", "அதன் மதிப்பு"), steps, "$v", say("multiplying $x by $y directly gives the same, $v.", "$x-ஐ $y ஆல் நேரடியாகப் பெருக்கினாலும் $v வருகிறது."))
        if (x == y) {
            if (d == 0L || m == 0L) return null
            val s = if (d < 0) "-" else "+"; val e = kotlin.math.abs(d)
            return done(listOf(
                Step(say("Write $x with a round number near it, because that is easy to square", "$x-ஐ எளிய எண்ணைக் கொண்டு எழுதுக"), "$x² = ($m $s $e)²"),
                Step(say("Use the identity (a $s b)² = a² $s 2ab + b²", "(a $s b)² = a² $s 2ab + b² என்ற முற்றொருமையைப் பயன்படுத்துக"), "$m² $s 2 × $m × $e + $e²"),
                Step(say("Work out each term and add", "ஒவ்வோர் உறுப்பையும் கணக்கிட்டுக் கூட்டுக"), "${m * m} $s ${2 * m * e} + ${e * e} = $v")))
        }
        if ((x + y) % 2 != 0L || d == 0L || m % 10 != 0L) {
            // 103 × 104 = (100 + 3)(100 + 4)
            val u = near(x); if (u != near(y) || u == 0L || u == x || u == y) return null
            val p = x - u; val q = y - u
            fun t(k: Long) = if (k < 0) "- ${-k}" else "+ $k"
            return done(listOf(
                Step(say("Write both numbers with the round number $u", "இரண்டு எண்களையும் $u-ஐக் கொண்டு எழுதுக"), "($u ${t(p)})($u ${t(q)})"),
                Step(say("Use the identity (x + a)(x + b) = x² + (a + b)x + ab", "(x + a)(x + b) = x² + (a + b)x + ab என்ற முற்றொருமையைப் பயன்படுத்துக"), "$u² + (${br(Exact.of(p))} + ${br(Exact.of(q))}) × $u + ${br(Exact.of(p))} × ${br(Exact.of(q))}"),
                Step(say("Work out each term and add", "ஒவ்வோர் உறுப்பையும் கணக்கிட்டுக் கூட்டுக"), "${u * u} ${t((p + q) * u)} ${t(p * q)} = $v")))
        }
        val e = kotlin.math.abs(d)
        return done(listOf(
            Step(say("Both numbers are $e away from $m, one above and one below", "இரண்டு எண்களும் $m-லிருந்து $e தூரத்தில் உள்ளன: ஒன்று மேலே, ஒன்று கீழே"), if (d > 0) "($m + $e)($m - $e)" else "($m - $e)($m + $e)"),
            Step(say("Use the identity (a + b)(a - b) = a² - b²", "(a + b)(a - b) = a² - b² என்ற முற்றொருமையைப் பயன்படுத்துக"), "$m² - $e²"),
            Step(say("Work out the squares and subtract", "வர்க்கங்களைக் கணக்கிட்டுக் கழிக்க"), "${m * m} - ${e * e} = $v")))
    }

    /** The HCF and LCM of some numbers. */
    fun hcfLcm(l: List<Exact>, hcf: Boolean, lcm: Boolean): Solution? {
        if (l.size !in 2..4 || l.any { !it.isWhole || it.sign <= 0 || it.top.bitLength() > 40 }) return null
        val f = l.map { primes(it.top.toLong()).groupingBy { p -> p }.eachCount().toSortedMap() }
        val all = f.flatMap { it.keys }.distinct().sorted()
        fun show(m: Map<Long, Int>) = m.entries.filter { it.value > 0 }.joinToString(" × ") { (p, n) -> "$p" + if (n > 1) Ex.raised(n) else "" }.ifEmpty { "1" }
        val low = all.associateWith { p -> f.minOf { it[p] ?: 0 } }; val high = all.associateWith { p -> f.maxOf { it[p] ?: 0 } }
        val h = Exact.gcd(l.map { it.top }); val m = Exact.lcm(l.map { it.top })
        val steps = mutableListOf(Step(say("Split each number into prime factors", "ஒவ்வோர் எண்ணையும் பகாக் காரணிகளாகப் பிரிக்க"), l.indices.joinToString("\n") { "${l[it]} = ${show(f[it])}" }))
        if (hcf) steps += Step(say("For the HCF take only the primes that are in all of them, each with its smallest power", "மீ.பொ.கா.: எல்லாவற்றிலும் உள்ள பகா எண்களை, மிகச் சிறிய அடுக்குடன் எடுக்க"), "${show(low)}${if (show(low) == "$h") "" else " = $h"}")
        if (lcm) steps += Step(say("For the LCM take every prime, each with its biggest power", "மீ.சி.ம.: எல்லாப் பகா எண்களையும், மிகப் பெரிய அடுக்குடன் எடுக்க"), "${show(high)}${if (show(high) == "$m") "" else " = $m"}")
        val names = listOfNotNull(if (hcf) say("HCF", "மீ.பொ.கா.") to h else null, if (lcm) say("LCM", "மீ.சி.ம.") to m else null)
        return Solution(say, list(l.map { "$it" }), names.joinToString(say(" and ", ", ")) { it.first }, steps, names.joinToString(", ") { "${it.first} = ${it.second}" },
            if (hcf && !lcm) say("$h divides all of them.", "$h எல்லாவற்றையும் மீதியின்றி வகுக்கும்.") else say("${names.last().second} can be divided by all of them.", "${names.last().second} எல்லா எண்களாலும் வகுபடும்."))
    }
}
