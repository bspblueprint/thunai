package com.bspblueprint.aihelper.maths

/** A written calculation or expression, as it stands: nothing is worked out yet. */
sealed interface Ex {
    /** [decimal]: it was written like 0.5, and is shown so. [mixed]: like 2 1/2. */
    data class Num(val v: Exact, val decimal: Boolean = false, val mixed: Boolean = false) : Ex
    data class Var(val name: Char) : Ex
    /** [op] is one of + - × ÷ and /, the bar of a fraction. [close]: a product without a sign, like 3x or 2(x + 1). */
    data class Two(val op: Char, val a: Ex, val b: Ex, val close: Boolean = false) : Ex
    data class Minus(val a: Ex) : Ex
    data class Pow(val a: Ex, val n: Int) : Ex
    data class Root(val n: Int, val a: Ex) : Ex

    /** Its value, with the letters of [at] put in. Null when it has none: a letter is missing, a zero below, a root that isn't a fraction. */
    fun value(at: Map<Char, Exact> = emptyMap()): Exact? = when (this) {
        is Num -> v
        is Var -> at[name]
        is Two -> { val x = a.value(at); val y = b.value(at); if (x == null || y == null) null else when (op) { '+' -> x + y; '-' -> x - y; '×' -> x * y; else -> x.by(y) } }
        is Minus -> a.value(at)?.unaryMinus()
        is Pow -> a.value(at)?.pow(n)
        is Root -> a.value(at)?.root(n)
    }

    /** The same in ordinary decimals, for roots that have no end. */
    fun about(at: Map<Char, Double> = emptyMap()): Double? = when (this) {
        is Num -> v.toDouble()
        is Var -> at[name]
        is Two -> { val x = a.about(at); val y = b.about(at); if (x == null || y == null) null else when (op) { '+' -> x + y; '-' -> x - y; '×' -> x * y; else -> x / y } }
        is Minus -> a.about(at)?.let { -it }
        is Pow -> a.about(at)?.let { Math.pow(it, n.toDouble()) }
        is Root -> a.about(at)?.let { if (n == 3) Math.cbrt(it) else Math.sqrt(it) }
    }?.takeIf { it.isFinite() }

    fun letters(): Set<Char> = when (this) { is Num -> emptySet(); is Var -> setOf(name); is Two -> a.letters() + b.letters(); is Minus -> a.letters(); is Pow -> a.letters(); is Root -> a.letters() }

    /** How it is written for people: 3x², (x + 1)/2, -3/4 × 5. */
    fun show(indian: Boolean = false): String = when (this) {
        is Num -> if (mixed && !v.isWhole) "${v.top / v.bottom} ${v - Exact.of(v.top / v.bottom, java.math.BigInteger.ONE)}" else v.show(decimal, indian = indian)
        is Var -> "$name"
        is Minus -> "-" + a.inBrackets(a is Two && !(a.close || a.op == '/') || a is Minus || a is Num && a.v.sign < 0, indian)
        is Pow -> a.inBrackets(a !is Var && !(a is Num && a.v.isWhole && a.v.sign >= 0), indian) + raised(n)
        is Root -> (if (n == 3) "∛" else "√") + a.inBrackets(a !is Var && !(a is Num && a.v.isWhole), indian)
        is Two -> when (op) {
            '+', '-' -> a.show(indian) + " $op " + b.inBrackets(b is Minus || b is Num && b.v.sign < 0 || op == '-' && b is Two && b.op in "+-" || b is Two && b.show().startsWith("-"), indian)
            '×' -> if (close) a.inBrackets(a is Two && a.op != '×' || a is Num && a.v.sign < 0 && false, indian) + b.inBrackets(b is Two && !(b.op == '×' && b.close) || b is Num || b is Minus, indian)
                else a.inBrackets(a is Two && a.op in "+-", indian) + " × " + b.inBrackets(b is Two && b.op in "+-÷" || b is Minus || b is Num && b.v.sign < 0, indian)
            '/' -> a.inBrackets(!a.isPlain(), indian) + "/" + b.inBrackets(!b.isPlain() || b is Two, indian)
            else -> a.inBrackets(a is Two && a.op in "+-", indian) + " ÷ " + b.inBrackets(b is Two || b is Minus || b is Num && b.v.sign < 0, indian)
        }
    }
    /** Can stand above or below the bar of a fraction without brackets. */
    private fun isPlain(): Boolean = when (this) { is Num -> v.isWhole || decimal; is Var, is Pow, is Root -> true; is Two -> close; is Minus -> a.isPlain() }
    private fun inBrackets(yes: Boolean, indian: Boolean) = if (yes) "(${show(indian)})" else show(indian)

    companion object {
        private const val UP = "⁰¹²³⁴⁵⁶⁷⁸⁹"
        fun raised(n: Int) = (if (n < 0) "⁻" else "") + kotlin.math.abs(n).toString().map { UP[it - '0'] }.joinToString("")

        /** Reads what stands in [text] from its first to its last sign, or gives null. Letters are single: xy is x times y. */
        fun read(text: String): Ex? = Reader(tidy(text)).all()

        /** Other ways to write the same signs. */
        fun tidy(text: String) = text.replace(Regex("[−–—]"), "-").replace(Regex("[·∙⋅*✕✖]"), "×").replace(Regex("\\bx\\b(?=\\s*[0-9])(?<=[0-9]\\sx)"), "×")
            .replace("²", "^2").replace("³", "^3").replace("⁴", "^4").replace("½", " 1/2").replace("¼", " 1/4").replace("¾", " 3/4").replace("[", "(").replace("]", ")").replace("{", "(").replace("}", ")")
            .replace(Regex("(?<=[0-9]),(?=[0-9]{2,3}(?![0-9]))"), "").trim()
    }

    private class Reader(val s: String) {
        // each is looked for at the start of what is left. "\\G" does the same on a server, but Android 11 takes it for the start of the whole text, and 5/6 ÷ 2/3 became 5/6 ÷ 2 ÷ 3
        private val mixed = Regex("^\\s+(\\d+)/(\\d+)(?![\\d.])"); private val under = Regex("^/(\\d+)(?![\\d.])")
        var at = 0
        private fun skip() { while (at < s.length && s[at].isWhitespace()) at++ }
        private fun next(): Char? { skip(); return s.getOrNull(at) }
        fun all(): Ex? = if (s.isBlank() || s.length > 200) null else runCatching { sum().takeIf { next() == null } }.getOrNull()
        private fun fail(): Nothing = throw IllegalArgumentException()

        private fun sum(): Ex {
            var a = if (next() == '-') { at++; Minus(product()).tidied() } else { if (next() == '+') at++; product() }
            while (true) { val c = next(); if (c != '+' && c != '-') return a; at++; a = Two(c, a, if (next() == '-') { at++; Minus(product()).tidied() } else product()) }
        }
        private fun product(): Ex {
            var a = close()
            while (true) {
                val c = next() ?: return a
                if (c !in "×÷/%") return a
                at++
                if (c == '%') { a = Two('/', a, Num(Exact.of(100))); if (s.startsWith("of ", at + 1)) { at += 4; a = Two('×', a, close()) }; continue }
                val b = if (next() == '-') { at++; Minus(close()).tidied() } else close()
                a = Two(c, a, b)
            }
        }
        /** Things that stand next to each other: 3x, 2(x + 1), xy². */
        private fun close(): Ex {
            var a = raised()
            while (true) { val c = next(); if (c == null || !(c == '(' || c == '√' || c in 'a'..'z' || c in 'A'..'Z')) return a; a = Two('×', a, raised(), close = true) }
        }
        private fun raised(): Ex {
            val a = one()
            if (next() != '^') return a
            at++
            val brackets = next() == '('; if (brackets) at++
            val minus = next() == '-'; if (minus) at++
            val from = at; while (at < s.length && s[at].isDigit()) at++
            val n = s.substring(from, at).toIntOrNull()?.takeIf { it <= 60 } ?: fail()
            if (brackets) { if (next() != ')') fail(); at++ }
            return Pow(a, if (minus) -n else n)
        }
        private fun one(): Ex {
            val c = next() ?: fail()
            if (c == '(') { at++; val a = sum(); if (next() != ')') fail(); at++; return a }
            if (c == '√' || c == '∛') { at++; return Root(if (c == '√') 2 else 3, raised()) }
            if (c.isDigit() || c == '.') {
                val whole = digits()
                // 2 1/2 is two and a half
                mixed.find(s.substring(at))?.let { m ->
                    if ('.' !in whole) { at += m.value.length; return Num(Exact.read(whole)!! + (Exact.read(m.groupValues[1] + "/" + m.groupValues[2]) ?: fail()), mixed = true) }
                }
                // 3/4 written close together is one number
                under.find(s.substring(at))?.let { m ->
                    if ('.' !in whole) { at += m.value.length; return Num(Exact.read(whole + m.value) ?: fail()) }
                }
                return Num(Exact.read(whole) ?: fail(), '.' in whole)
            }
            if (c in 'a'..'z' || c in 'A'..'Z') { at++; if (s.getOrNull(at)?.let { it in "'’" } == true) fail(); return Var(c) }
            fail()
        }
        private fun digits(): String { val from = at; while (at < s.length && (s[at].isDigit() || s[at] == '.' && s.getOrNull(at + 1)?.isDigit() == true)) at++; return s.substring(from, at) }
        private fun Minus.tidied(): Ex = if (a is Num) Num(-a.v, a.decimal) else this
    }
}

/** A sum of terms like 6xy, put in order: what an expression is, however it was written. */
class Poly(terms: Map<String, Exact>) {
    /** The letters of a term, sorted, one for each power: x²y is "xxy". */
    val terms: Map<String, Exact> = terms.filterValues { !it.isZero }.toList().sortedWith(compareByDescending<Pair<String, Exact>> { it.first.length }.thenBy { it.first }).toMap()

    operator fun plus(o: Poly) = Poly((terms.keys + o.terms.keys).associateWith { (terms[it] ?: Exact.ZERO) + (o.terms[it] ?: Exact.ZERO) })
    operator fun minus(o: Poly) = this + o * of(-1)
    operator fun times(o: Poly): Poly {
        val out = mutableMapOf<String, Exact>()
        for ((k, v) in terms) for ((l, w) in o.terms) { val m = (k + l).toList().sorted().joinToString(""); out[m] = (out[m] ?: Exact.ZERO) + v * w }
        return Poly(out)
    }
    operator fun times(n: Exact) = Poly(terms.mapValues { it.value * n })
    fun pow(n: Int): Poly = (1..n).fold(of(1)) { a, _ -> a * this }
    /** What stands before [letters], "" for the number alone. */
    operator fun get(letters: String) = terms[letters] ?: Exact.ZERO
    val degree get() = terms.keys.maxOfOrNull { it.length } ?: 0
    val number: Exact? get() = if (terms.isEmpty()) Exact.ZERO else if (terms.keys == setOf("")) terms[""] else null
    override fun equals(other: Any?) = other is Poly && terms == other.terms
    override fun hashCode() = terms.hashCode()
    override fun toString() = show()

    fun show(): String = if (terms.isEmpty()) "0" else terms.entries.joinToString("") { (k, v) -> (if (v.sign < 0) " - " else " + ") + term(k, v.abs()) }.let { if (it.startsWith(" + ")) it.drop(3) else "-" + it.drop(3) }
    /** With brackets when it has more than one term. */
    fun boxed() = if (terms.size > 1) "(${show()})" else show()

    companion object {
        fun of(n: Int) = Poly(mapOf("" to Exact.of(n)))
        fun of(n: Exact) = Poly(mapOf("" to n))
        fun letters(k: String) = k.toSet().joinToString("") { c -> "$c" + k.count { it == c }.let { if (it > 1) Ex.raised(it) else "" } }
/** 3x², x/2 or -5y/4. */
        fun term(k: String, v: Exact): String {
            if (k.isEmpty()) return v.show()
            val top = v.top.abs().toString().let { if (it == "1") "" else it }
            return (if (v.sign < 0) "-" else "") + top + letters(k) + if (v.isWhole) "" else "/${v.bottom}"
        }

        /** Null for what isn't one, like 1/x or √x. */
        fun of(e: Ex): Poly? = when (e) {
            is Ex.Num -> of(e.v)
            is Ex.Var -> Poly(mapOf("${e.name}" to Exact.ONE))
            is Ex.Minus -> of(e.a)?.times(Exact.of(-1))
            is Ex.Pow -> if (e.n in 0..6) of(e.a)?.pow(e.n) else null
            is Ex.Root -> e.value()?.let { of(it) }
            is Ex.Two -> { val a = of(e.a); val b = of(e.b); if (a == null || b == null) null else when (e.op) { '+' -> a + b; '-' -> a - b; '×' -> a * b; else -> b.number?.let { Exact.ONE.by(it) }?.let { a * it } } }
        }
    }
}
