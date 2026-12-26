package com.bspblueprint.aihelper.maths

import java.math.BigDecimal
import java.math.BigInteger
import java.math.MathContext

/** A whole number or a fraction, without any rounding: a third stays a third. */
class Exact private constructor(val top: BigInteger, val bottom: BigInteger) : Comparable<Exact> {
    val isWhole get() = bottom == BigInteger.ONE
    val isZero get() = top.signum() == 0
    val sign get() = top.signum()
    /** True when it can be written as a decimal that ends, like 5/8. */
    val ends: Boolean get() { var b = bottom; for (p in listOf(2L, 5L)) while (b.mod(big(p)).signum() == 0) b /= big(p); return b == BigInteger.ONE }

    operator fun plus(o: Exact) = of(top * o.bottom + o.top * bottom, bottom * o.bottom)
    operator fun minus(o: Exact) = this + -o
    operator fun unaryMinus() = Exact(top.negate(), bottom)
    operator fun times(o: Exact) = of(top * o.top, bottom * o.bottom)
    /** Null when [o] is zero. */
    fun by(o: Exact): Exact? = if (o.isZero) null else of(top * o.bottom, bottom * o.top)
    /** For a divisor that isn't zero. */
    operator fun div(o: Exact) = by(o)!!
    fun abs() = if (sign < 0) -this else this
    /** Null for what is too big to be a school sum, or zero below. */
    fun pow(n: Int): Exact? = if (n !in -60..60 || n < 0 && isZero || top.bitLength() + bottom.bitLength() > 400) null else if (n < 0) of(bottom, top).pow(-n) else Exact(top.pow(n), bottom.pow(n))
    /** The second or third root, when it is a whole number or a fraction. */
    fun root(n: Int): Exact? {
        if (sign < 0) return if (n == 3) (-this).root(3)?.unaryMinus() else null
        return Exact(root(top, n) ?: return null, root(bottom, n) ?: return null)
    }

    override fun compareTo(other: Exact) = (top * other.bottom).compareTo(other.top * bottom)
    override fun equals(other: Any?) = other is Exact && top == other.top && bottom == other.bottom
    override fun hashCode() = top.hashCode() * 31 + bottom.hashCode()
    fun toDouble() = BigDecimal(top).divide(BigDecimal(bottom), MathContext.DECIMAL64).toDouble()
    fun toInt() = top.toInt()

    /** "13/12", or 2.5 with [decimal] when that ends, or "33.33" with [decimal] and [rounded]. Rupees are counted in lakhs. */
    fun show(decimal: Boolean = false, rounded: Boolean = false, indian: Boolean = false): String {
        if (isWhole) return group(top.toString(), indian)
        if (decimal && (ends || rounded)) return group(BigDecimal(top).divide(BigDecimal(bottom), if (rounded) 2 else 12, java.math.RoundingMode.HALF_UP).stripTrailingZeros().toPlainString(), indian)
        return "${group(top.toString(), indian)}/${group(bottom.toString(), indian)}"
    }
    /** True when two decimals are all there is of it. */
    val isShort get() = (this * of(100)).isWhole
    override fun toString() = show()

    companion object {
        private fun big(n: Long) = BigInteger.valueOf(n)
        val ZERO = Exact(BigInteger.ZERO, BigInteger.ONE)
        val ONE = Exact(BigInteger.ONE, BigInteger.ONE)
        fun of(n: Long, d: Long = 1) = of(big(n), big(d))
        fun of(n: Int) = of(n.toLong())
        fun of(n: BigInteger, d: BigInteger): Exact {
            val g = n.gcd(d).max(BigInteger.ONE) * big(d.signum().toLong())
            return Exact(n / g, d / g)
        }
        /** "1,250", "0.35" or "3/4". */
        fun read(s: String): Exact? {
            val t = s.replace(",", "").trim()
            if (t.length > 30) return null
            if ('/' in t) { val (a, b) = t.split('/', limit = 2).map { read(it) }; return b?.let { a?.by(it) } }
            val v = t.toBigDecimalOrNull() ?: return null
            return if (v.scale() <= 0) of(v.toBigInteger(), BigInteger.ONE) else of(v.unscaledValue(), BigInteger.TEN.pow(v.scale()))
        }
        private fun root(v: BigInteger, n: Int): BigInteger? {
            var lo = BigInteger.ZERO; var hi = BigInteger.ONE.shiftLeft(v.bitLength() / n + 1)
            while (lo < hi) { val m = (lo + hi).shiftRight(1); if (m.pow(n) < v) lo = m + BigInteger.ONE else hi = m }
            return lo.takeIf { it.pow(n) == v }
        }
        fun lcm(l: List<BigInteger>): BigInteger = l.fold(BigInteger.ONE) { a, b -> a / a.gcd(b) * b }
        fun gcd(l: List<BigInteger>): BigInteger = l.fold(BigInteger.ZERO) { a, b -> a.gcd(b) }

        private fun group(s: String, indian: Boolean): String {
            val minus = s.startsWith("-"); val whole = s.removePrefix("-").substringBefore('.'); val rest = s.substringAfter('.', "")
            val grouped = if (whole.length <= 3) whole else (if (indian) whole.dropLast(3).reversed().chunked(2) else whole.dropLast(3).reversed().chunked(3)).joinToString(",").reversed() + "," + whole.takeLast(3)
            return (if (minus) "-" else "") + grouped + if (rest.isEmpty()) "" else ".$rest"
        }
    }
}
