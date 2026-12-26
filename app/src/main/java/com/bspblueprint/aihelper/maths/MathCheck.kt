package com.bspblueprint.aihelper.maths

import kotlin.math.abs
import kotlin.math.pow

/** Works out again what a model has calculated: every written sum, and the answer in a second way. */
object MathCheck {
    /** A sum in a line that isn't right. [wrong] stands in the line at [at]; it should be [right]. */
    class Slip(val sum: String, val wrong: String, val right: String, val at: IntRange)

    private val clause = Regex("[;→⇒]|, (?=[^0-9]|[0-9.]+\\s*[-+×÷*/=(])|\\. |\\bso\\b|\\band\\b|\\bor\\b|:(?=\\s)|(?<=\\s)(?:மற்றும்|எனவே|என்பதால்|ஆகும்)(?=[\\s.,]|$)", RegexOption.IGNORE_CASE)
    private val word = Regex("[\\p{L}\\p{M}]{2,}[²³]?|°|[₹$€]|\\\\|(?<=[0-9)])(?:\\s[mh](?![\\p{L}(^])|\\s?m[²³])|(?<=[0-9)])\\s?(?:cm|km|mm)(?:\\^?[23²³])?")

    /** A side as signs only: "₹90 for 6 pens" is "90 6", which then isn't a calculation. */
    private fun clean(s: String): String = (if ('%' in s && Regex("[0-9](?!\\s*%|[0-9.,])").containsMatchIn(s)) s else s.replace(Regex("%(?!\\s*(?:of|×))"), "")).replace(Regex("(?<=[0-9])\\s*(?:%|percent)\\s*(?:of|×)\\s*(?=[0-9₹(])"), "/100 × ").replace(Regex("(?<=[0-9])\\s+of\\s+(?=[0-9₹(])"), " × ").replace("**", "").replace(Regex("(?<=[0-9])\\s+x\\s+(?=[0-9(₹])"), " × ").replace(Regex("sqrt\\s*(?=\\()"), "√").replace(Regex("\\([^()0-9]*[\\p{L}\\p{M}]{2}[^()0-9]*\\)"), " ").replace(word, " ").replace(Regex("\\s+"), " ").trim()

    /** Units of one kind each: two of a kind in one sum mean that it changes from one to the other. */
    private val units = listOf("mm|cm|km|m|met(?:er|re)s?|kilomet(?:er|re)s?|centimet(?:er|re)s?|மீ|செ\\.? ?மீ|கி\\.? ?மீ", "mg|kg|g|grams?|kilograms?|quintals?|tonnes?|கிராம்|கி\\.? ?கி", "seconds?|secs?|s|minutes?|mins?|hours?|hrs?|h|days?|weeks?|months?|years?|நிமிட\\S*|மணி\\S*|நாட்?\\S*|மாத\\S*|ஆண்டு\\S*|வருட\\S*|வினாடி\\S*", "ml|l|lit(?:er|re)s?|kl|cm³|m³|cm\\^3|m\\^3", "paise|rupees?|rs", "cm²|m²|km²|hectares?|acres?")
        .map { Regex("(?<=[0-9)] ?)(?:$it)(?![\\p{L}\\p{M}²³^])", RegexOption.IGNORE_CASE) }

    private class Side(val text: String, val range: IntRange, val value: Double?, val exact: Exact?, val works: Boolean, val decimals: Int?)

    /** "tan(30)" has no value here, and "Distance 1" is a name. */
    private val unclear = Regex("\\b(?:sin|cos|tan|cot|sec|log|ln)\\b|^[^0-9=]*[\\p{L}\\p{M}]{2,} [0-9]+\\s*$", RegexOption.IGNORE_CASE)

    private fun side(line: String, range: IntRange): Side {
        val raw = if (range.isEmpty()) "" else line.substring(range).let { if (unclear.containsMatchIn(it) || '÷' in it && '/' in it) "" else it }; val t = clean(raw).trimEnd('.', ',', ' ')
        val percent = t.endsWith("%"); val e = Ex.read(t.removeSuffix("%").trim())?.takeIf { it.letters().isEmpty() }
        val number = Regex("-?[0-9][0-9,]*(?:\\.([0-9]+))?").matchEntire(t.removeSuffix("%").trim())
        return Side(raw, range, e?.about(), e?.value(), e != null && e !is Ex.Num, if (number != null) number.groupValues[1].length else null).also { if (percent && e == null) return it }
    }

    /** The first sum in [line] with a wrong result, or null when all that can be read is right. */
    fun slip(line: String): Slip? {
        if ('=' !in line && '≈' !in line) return null
        var from = 0
        val cuts = clause.findAll(line).map { it.range }.toList() + listOf(line.length..line.length)
        for (c in cuts) {
            val part = from until c.first; from = c.last + 1
            if (part.isEmpty()) continue
            val marks = Regex("[=≈]").findAll(line.substring(part)).map { it.range.first + part.first }.toList()
            if (marks.isEmpty()) continue
            val edges = listOf(part.first - 1) + marks + (part.last + 1)
            val sides = edges.zipWithNext().map { (a, b) -> if (a + 1 <= b - 1) side(line, a + 1..b - 1) else side("", IntRange.EMPTY) }
            for (i in 1 until sides.size) {
                val r = sides[i]; if (r.value == null) continue
                // the nearest side before it that is only numbers; one with a letter in it doesn't count
                val l = sides.subList(0, i).lastOrNull { it.value != null } ?: continue
                // "6 m = 600 cm" and "2 km + 500 m = 2500 m" change the unit
                if (units.any { u -> (u.findAll(l.text) + u.findAll(r.text)).map { it.value.trim().lowercase().removeSuffix("s") }.toSet().size > 1 }) continue
                // "4 parts = 32 boys" says what a number stands for
                if (!l.works && !r.works && (l.text + r.text).any { it.isLetter() }) continue
                if (!l.works && !r.works) { if (sides[i - 1] !== l || same(l.value!!, r, line[marks[i - 1]] == '≈')) continue else if (l.decimals == null || r.decimals == null) continue }
                if (same(l.value!!, r, line[marks[i - 1]] == '≈') || same(l.value * 100, r, true) && ('%' in r.text || '%' in l.text) || same(l.value / 100, r, true) && ('%' in r.text || '%' in l.text)) continue
                // only a plain number is put right; two sums that differ are a slip without a cure
                val right = l.exact?.let { if (r.decimals == null && '/' in r.text) it.show() else if (it.isWhole || !it.isShort && r.decimals != null && r.decimals == 0 && !it.ends) it.show() else if (it.isShort) it.show(decimal = true) else if (r.decimals ?: 0 > 0) it.show(decimal = true, rounded = true) else it.show() } ?: "%.2f".format(java.util.Locale.ENGLISH, l.value)
                val at = Regex("-?[0-9][0-9,]*(?:\\.[0-9]+)?(?:/[0-9]+)?").find(line, r.range.first)?.range?.takeIf { !r.works && it.last <= r.range.last }
                return Slip(l.text.trim() + " " + line[marks[i - 1]] + " " + r.text.trim(), r.text.trim(), right, at ?: IntRange.EMPTY)
            }
        }
        return null
    }

    /** Whether [r] is [l], as exactly as it was written: 33.33 is a third of 100, 33 only with "about". */
    private fun same(l: Double, r: Side, about: Boolean): Boolean {
        val v = r.value ?: return false
        val slack = r.decimals?.let { if (it > 0) 0.51 * 10.0.pow(-it) else if (about) 0.51 else 0.0 } ?: if (about) abs(l) * 0.005 else 0.0
        return abs(l - v) <= maxOf(slack, abs(l) * 1e-9) || r.decimals != null && r.decimals > 0 && abs(l - v) < 10.0.pow(-r.decimals)
    }

    /** [line] with the right result in place of the wrong one. */
    fun put(line: String, s: Slip): String = if (s.at.isEmpty()) line else line.replaceRange(s.at, s.right)

    // ---------- the answer, a second way ----------

    private val answerLine = Regex("(?im)^[*#\\s]*(?:final )?(?:answer|விடை|பதில்)[*\\s]*:[*\\s]*(.+)$")
    /** What stands after "Answer:". */
    fun answer(text: String): String? = answerLine.findAll(text).lastOrNull()?.groupValues?.get(1)?.replace("**", "")?.trim()?.takeIf { it.isNotEmpty() }

    /** The numbers in an answer, "2 1/2" and "5/2" and "2.5" alike. */
    fun numbers(text: String): List<Double> = buildList {
        val t = MathText.plain(text).replace(Regex("(?<=[0-9]),(?=[0-9]{2,3}(?![0-9]))"), "").replace(Regex("(?<=[\\p{L}\\p{M}])[²³]|\\^[0-9]"), "")
        for (m in Regex("(?<![0-9])(?<![0-9]\\.)(-?\\s?[0-9]+(?:\\.[0-9]+)?)(?:\\s+([0-9]+)/([0-9]+)|/([0-9]+))?(√[0-9]+)?").findAll(t)) {
            val (a, n, d, b, root) = m.destructured; val v = a.replace(" ", "").toDouble()
            add(when { n.isNotEmpty() -> v + (if (v < 0) -1 else 1) * n.toDouble() / d.toDouble(); b.isNotEmpty() -> v / b.toDouble(); root.isNotEmpty() -> v * Math.sqrt(root.drop(1).toDouble()); else -> v })
        }
    }.filter { it.isFinite() }

    /** A problem that the model has only put into signs: an equation, when something is unknown, and what is asked. All the working out is done here. */
    class Setup(val answers: List<Double>, /** True when the model wrote only a number: then it is its own second try, and nothing was worked out here. */ val onlySaid: Boolean = false, /** With letters in it, when that is what is asked. */ val expression: Ex? = null) {
        val shown get() = expression?.show() ?: answers.joinToString(", ") { java.math.BigDecimal(it).setScale(2, java.math.RoundingMode.HALF_UP).stripTrailingZeros().toPlainString() }
    }

    fun setup(written: String): Setup? {
        val lines = angles(written.replace("**", "").replace("$", "")).replace(Regex("(?<![\\p{L}])(?:pi|π)(?![\\p{L}])|(?<=[0-9])π"), "(3.1416)").replace(Regex("\\^ ?\\(([0-9]) ?\\* ?([0-9])\\)")) { "^${it.groupValues[1].toInt() * it.groupValues[2].toInt()}" }.lines().map { it.trim() }.filter { it.isNotEmpty() }
        fun ex(s: String) = expression(s.replace(Regex("(?<![A-Za-z])X(?![A-Za-z])"), "x"))
        fun equation(l: String): Pair<Ex, Ex>? = if (l.count { it == '=' } != 1 || Regex("^[a-z] = .*[\\p{L}]{3}", RegexOption.IGNORE_CASE).containsMatchIn(l)) null else l.split('=').map { ex(it) }.let { (a, b) -> if (a == null || b == null) null else a to b }
        val last = lines.lastOrNull { it.startsWith("answer:", true) }?.substringAfter(':')?.trim() ?: lines.lastOrNull()?.takeIf { '=' !in it && ':' !in it } ?: return null
        val equations = lines.filter { !it.startsWith("answer", true) }.mapNotNull { equation(it) }.toMutableList()
        // "answer: 3x + 4 = 19": the equation itself, and its letter is what is asked
        val itself = equation(last)?.takeIf { (a, b) -> (a.letters() + b.letters()).size == 1 && a !is Ex.Var && equations.isEmpty() }
        if (itself != null) equations += itself
        val asked = if (itself != null) "${(itself.first.letters() + itself.second.letters()).single()}" else last
        val parts = asked.split(Regex(",\\s+|;| and ")).map { it.substringAfterLast('=').trim() }.filter { it.isNotEmpty() }.map { ex(it) ?: return null }
        if (parts.isEmpty()) return null
        val names = parts.flatMap { it.letters() }.toSet()
        if (names.isEmpty()) return Setup(parts.map { it.about() ?: return null }, onlySaid = parts.all { it is Ex.Num })
        // an expression as the answer, as when brackets are opened
        if (equations.isEmpty()) return parts.singleOrNull()?.takeIf { it !is Ex.Var }?.let { Setup(emptyList(), onlySaid = "answer:" in written.lowercase(), expression = it) }
        val letters = (equations.flatMap { (a, b) -> a.letters() + b.letters() } + names).toSet()
        if (letters.size == 2 && equations.size >= 2) { val at = two(equations[0], equations[1], letters.toList()) ?: return null; return Setup(parts.map { it.about(at) ?: return null }.distinct()) }
        val x = names.singleOrNull() ?: return null
        val (a, b) = equations.last()
        if ((a.letters() + b.letters()) != setOf(x)) return null
        val roots = roots(a, b, x) ?: return null
        // what is asked for in a word problem isn't negative; where both can be meant, both count
        val good = roots.map { r -> parts.map { it.about(mapOf(x to r)) ?: return null } }.let { l -> l.filter { it.all { v -> v > 0 } }.ifEmpty { l } }
        return Setup(good.flatten().distinct())
    }

    /** tan(30) as its number. */
    private fun angles(s: String) = s.replace(Regex("(sin|cos|tan) ?\\(? ?([0-9]{1,2})°? ?\\)?", RegexOption.IGNORE_CASE)) { m ->
        val a = Math.toRadians(m.groupValues[2].toDouble()); "(" + "%.8f".format(java.util.Locale.ENGLISH, when (m.groupValues[1].lowercase()) { "sin" -> Math.sin(a); "cos" -> Math.cos(a); else -> Math.tan(a) }) + ")"
    }

    /** x and y from two linear equations. */
    private fun two(one: Pair<Ex, Ex>, other: Pair<Ex, Ex>, l: List<Char>): Map<Char, Double>? {
        val (p, q) = listOf(one, other).map { (a, b) -> (Poly.of(a) ?: return null) - (Poly.of(b) ?: return null) }
        if (p.degree != 1 || q.degree != 1) return null
        fun c(k: Poly, n: String) = k[n].toDouble()
        val (x, y) = l.map { "$it" }; val d = c(p, x) * c(q, y) - c(q, x) * c(p, y); if (abs(d) < 1e-12) return null
        return mapOf(l[0] to (c(q, "") * c(p, y) - c(p, "") * c(q, y)) / d, l[1] to (c(p, "") * c(q, x) - c(q, "") * c(p, x)) / d)
    }

    private fun roots(a: Ex, b: Ex, x: Char): List<Double>? {
        val p = Poly.of(a)?.let { l -> Poly.of(b)?.let { l - it } }
        if (p != null) {
            val u = p["$x$x"].toDouble(); val v = p["$x"].toDouble(); val w = p[""].toDouble()
            if (p.degree == 1) return listOf(-w / v)
            if (p.degree != 2) return null
            val d = v * v - 4 * u * w; if (d < 0) return null
            return listOf((-v + Math.sqrt(d)) / (2 * u), (-v - Math.sqrt(d)) / (2 * u)).distinct()
        }
        // 320/x = 16 and the like: look for a change of sign
        fun f(t: Double): Double? { val l = a.about(mapOf(x to t)); val r = b.about(mapOf(x to t)); return if (l == null || r == null) null else l - r }
        val at = generateSequence(1e-3) { it * 1.05 }.takeWhile { it < 1e8 }.toList(); val out = mutableListOf<Double>()
        for ((s, t) in at.zipWithNext()) { val fs = f(s) ?: continue; val ft = f(t) ?: continue; if (fs == 0.0) out += s else if (fs * ft < 0) { var lo = s; var hi = t; repeat(80) { val m = (lo + hi) / 2; val fm = f(m) ?: return@repeat; if (fs * fm <= 0) hi = m else lo = m }; if (abs(f(hi) ?: 1.0) < 1e-6 * maxOf(1.0, abs(b.about(mapOf(x to hi)) ?: 1.0))) out += hi } }
        return out.takeIf { it.isNotEmpty() }
    }

    /** Whether two expressions are the same for whatever their letters stand for. */
    private fun sameAs(a: Ex, b: Ex): Boolean {
        val l = (a.letters() + b.letters()).toList(); if (l.isEmpty()) return false
        return listOf(1.7, 3.1, -2.3).all { t -> val at = l.withIndex().associate { (i, c) -> c to t + i * 1.13 }; val u = a.about(at); val v = b.about(at); u != null && v != null && abs(u - v) <= 1e-7 * maxOf(1.0, abs(u)) }
    }

    /** Units and words are left out, but not the letters of "24xy". */
    private fun expression(s: String): Ex? { val p = MathText.plain(s).trim().trimEnd('.'); return if (Regex("(?<![A-Za-z])[abpqxyz]{2}(?![A-Za-z])").containsMatchIn(p)) Ex.read(p) else Ex.read(clean(p)) }

    /** Whether two answers have the same numbers in them, in whatever order and words. */
    fun sameAnswer(a: String, b: String): Boolean {
        val x = numbers(a).distinct().sorted(); val y = numbers(b).distinct().sorted()
        return x.isNotEmpty() && x.size == y.size && x.zip(y).all { (p, q) -> abs(p - q) <= abs(p) * 0.006 + 1e-9 }
    }

    /** Whether the [answer] of an explanation holds what the second way gave. Null when the two can't be compared. */
    fun agree(answer: String, second: Setup): Boolean? {
        second.expression?.let { e -> val said = MathText.plain(answer).split('=').mapNotNull { expression(it) }.filter { it.letters().isNotEmpty() }; return if (said.isEmpty()) null else said.any { sameAs(it, e) } }
        val n = numbers(answer)
        return second.answers.isNotEmpty() && second.answers.all { v -> n.any { abs(it - v) <= maxOf(abs(v) * 0.006, 1e-9) || abs(it / 100 - v) < 1e-9 && '%' in answer } }
    }
}
