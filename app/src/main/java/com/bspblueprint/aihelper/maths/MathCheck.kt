package com.bspblueprint.aihelper.maths

import kotlin.math.abs
import kotlin.math.pow

/** Works out again what a model has calculated: every written sum, and the answer in a second way. */
object MathCheck {
    /** A sum in a line that isn't right. [wrong] stands in the line at [at]; it should be [right]. */
    class Slip(val sum: String, val wrong: String, val right: String, val at: IntRange)

    private val clause = Regex("[;→⇒]|, (?=[^0-9]|[0-9.]+\\s*[-+×÷*/=(])|\\. |\\bso\\b|\\band\\b|\\bor\\b|:(?=\\s)|\\bமற்றும்\\b|\\bஎனவே\\b", RegexOption.IGNORE_CASE)
    private val word = Regex("[\\p{L}\\p{M}]{2,}[²³]?|°|[₹$€]|\\\\|(?<=[0-9)])(?:\\s[mh](?![\\p{L}(^])|\\s?m[²³])|(?<=[0-9)])\\s?(?:cm|km|mm)(?:\\^?[23²³])?")

    /** A side as signs only: "₹90 for 6 pens" is "90 6", which then isn't a calculation. */
    private fun clean(s: String): String = (if ('%' in s && Regex("[0-9](?!\\s*%|[0-9.,])").containsMatchIn(s)) s else s.replace(Regex("%(?!\\s*(?:of|×))"), "")).replace(Regex("(?<=[0-9])\\s*(?:%|percent)\\s*(?:of|×)\\s*(?=[0-9₹(])"), "/100 × ").replace(Regex("(?<=[0-9])\\s+of\\s+(?=[0-9₹(])"), " × ").replace("**", "").replace(Regex("(?<=[0-9])\\s+x\\s+(?=[0-9(₹])"), " × ").replace(Regex("sqrt\\s*(?=\\()"), "√").replace(Regex("\\([^()0-9]*[\\p{L}\\p{M}]{2}[^()0-9]*\\)"), " ").replace(word, " ").replace(Regex("\\s+"), " ").trim()

    private class Side(val text: String, val range: IntRange, val value: Double?, val exact: Exact?, val works: Boolean, val decimals: Int?)

    private fun side(line: String, range: IntRange): Side {
        val raw = line.substring(range); val t = clean(raw).trimEnd('.', ',', ' ')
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
                if (!l.works && !r.works) { if (sides[i - 1] !== l || same(l.value!!, r, line[marks[i - 1]] == '≈')) continue else if (l.decimals == null || r.decimals == null) continue }
                if (same(l.value!!, r, line[marks[i - 1]] == '≈') || same(l.value * 100, r, true) && ('%' in r.text || '%' in l.text) || same(l.value / 100, r, true) && ('%' in r.text || '%' in l.text)) continue
                // only a plain number is put right; two sums that differ are a slip without a cure
                val right = l.exact?.let { if (it.isWhole || !it.isShort && r.decimals != null && r.decimals == 0 && !it.ends) it.show() else if (it.isShort) it.show(decimal = true) else if (r.decimals ?: 0 > 0) it.show(decimal = true, rounded = true) else it.show() } ?: "%.2f".format(java.util.Locale.ENGLISH, l.value)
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
        for (m in Regex("(?<![0-9.])(-?\\s?[0-9]+(?:\\.[0-9]+)?)(?:\\s+([0-9]+)/([0-9]+)|/([0-9]+))?(√[0-9]+)?").findAll(t)) {
            val (a, n, d, b, root) = m.destructured; val v = a.replace(" ", "").toDouble()
            add(when { n.isNotEmpty() -> v + (if (v < 0) -1 else 1) * n.toDouble() / d.toDouble(); b.isNotEmpty() -> v / b.toDouble(); root.isNotEmpty() -> v * Math.sqrt(root.drop(1).toDouble()); else -> v })
        }
    }.filter { it.isFinite() }

    /** A problem that the model has only put into signs: an equation, when something is unknown, and what is asked. All the working out is done here. */
    class Setup(val answers: List<Double>) {
        val shown get() = answers.joinToString(", ") { java.math.BigDecimal(it).setScale(2, java.math.RoundingMode.HALF_UP).stripTrailingZeros().toPlainString() }
    }

    fun setup(written: String): Setup? {
        val lines = written.replace("**", "").lines().map { it.trim() }.filter { it.isNotEmpty() }
        fun ex(s: String) = Ex.read(clean(MathText.plain(s)).replace(Regex("(?<![A-Za-z])X(?![A-Za-z])"), "x"))
        val asked = lines.lastOrNull { it.startsWith("answer:", true) }?.substringAfter(':')?.trim() ?: return null
        val equation = lines.filter { it.count { c -> c == '=' } == 1 && !it.startsWith("answer", true) && !Regex("^[a-z] = .*[\\p{L}]{3}", RegexOption.IGNORE_CASE).containsMatchIn(it) }
        val parts = asked.split(Regex(",\\s+|;| and ")).map { it.substringAfterLast('=').trim() }.filter { it.isNotEmpty() }.map { ex(it) ?: return null }
        if (parts.isEmpty()) return null
        val names = parts.flatMap { it.letters() }.toSet()
        if (names.isEmpty()) return Setup(parts.map { it.about() ?: return null })
        val x = names.singleOrNull() ?: return null
        val (a, b) = equation.lastOrNull()?.split('=')?.map { ex(it) ?: return null } ?: return null
        if ((a.letters() + b.letters()) != setOf(x)) return null
        val roots = roots(a, b, x) ?: return null
        // what is asked for in a word problem isn't negative; where both can be meant, both count
        val good = roots.map { r -> parts.map { it.about(mapOf(x to r)) ?: return null } }.let { l -> l.filter { it.all { v -> v > 0 } }.ifEmpty { l } }
        return Setup(good.flatten().distinct())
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

    /** Whether the [answer] of an explanation holds what the second way gave. */
    fun agree(answer: String, second: Setup): Boolean {
        val n = numbers(answer)
        return second.answers.isNotEmpty() && second.answers.all { v -> n.any { abs(it - v) <= maxOf(abs(v) * 0.006, 1e-9) || abs(it / 100 - v) < 1e-9 && '%' in answer } }
    }
}
