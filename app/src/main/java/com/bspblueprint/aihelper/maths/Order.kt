package com.bspblueprint.aihelper.maths

import java.math.BigDecimal
import java.math.BigInteger

/** Puts numbers in order, says which is larger, and whether one is prime: the model guesses at these, and wrote "2/3, 3/5, 7/10" as the ascending order. A plain rule, free of Android. */
object Order {
    private fun r(p: String) = Regex(p, RegexOption.IGNORE_CASE)
    private const val NUMBER = "[-−]?\\d+(?:\\.\\d+)?(?:/\\d+)?%?"
    private val number = Regex("(?<![\\p{L}\\d./])$NUMBER(?![\\p{L}\\d/])")
    private val words = ("arrange sort order put write list give place find which what is are the of in from to and or a an following these this numbers number fractions fraction decimals decimal integers integer values value ascending descending increasing decreasing smallest largest " +
        "greatest biggest lowest highest greater bigger larger smaller less least more than one compare between please can you could tell me among out lowest first last with").split(' ').toSet()
    private val up = r("\\b(?:ascending|increasing|smallest to (?:largest|greatest|biggest)|(?:lowest|least) to (?:highest|greatest))\\b")
    private val down = r("\\b(?:descending|decreasing|(?:largest|greatest|biggest) to smallest|highest to lowest)\\b")
    private val larger = r("\\b(?:greater|bigger|larger|greatest|biggest|largest|highest|more)\\b"); private val lesser = r("\\b(?:smaller|smallest|least|less|lowest)\\b")

    private class Num(val shown: String, val top: BigInteger, val under: BigInteger) : Comparable<Num> {
        override fun compareTo(other: Num) = (top * other.under).compareTo(other.top * under)
        val decimal get() = Sums.show(top.toDouble() / under.toDouble())
    }
    private fun read(s: String): Num? {
        val percent = s.endsWith("%"); val (a, b) = s.trimEnd('%').replace('−', '-').split('/').let { it[0] to it.getOrNull(1) }
        val x = BigDecimal(a); val under = BigInteger.TEN.pow(maxOf(x.scale(), 0)) * (b?.toBigInteger() ?: BigInteger.ONE) * (if (percent) BigInteger.valueOf(100) else BigInteger.ONE)
        return if (under.signum() == 0) null else Num(s, x.movePointRight(maxOf(x.scale(), 0)).toBigInteger(), under)
    }

    private val prime = r("^(?:(?:please|tell me|check|find out|can you tell me|do you know)[ ,]+)*(?:if |whether )?(?:is )?(\\d{1,9})(?: is)?(?: an?)? (prime|composite)(?: number)?(?: or (?:not|composite|prime))?$")
    private val factors = r("^(?:(?:please|find|write|give|what is|what are|the|express|do|show)[ ,]+)*prime factori[sz]ation (?:of |for )?(\\d{1,9})$|^(?:(?:please|find|write|give|what is|what are|the|list)[ ,]+)*prime factors (?:of |for )(\\d{1,9})$|^express (\\d{1,9}) as (?:a |the )?product of (?:its )?prime(?: factor)?s?$")

    private val power = r("^(?:(?:please|find|calculate|what is|what's|whats|tell me|the)[ ,]+)*(?:the )?(square|cube) of (\\d{1,6}(?:\\.\\d{1,4})?)$|^(?:(?:please|find|calculate|what is|what's|whats|tell me)[ ,]+)*(\\d{1,6}(?:\\.\\d{1,4})?) ?(squared|cubed)$")

    fun answer(question: String): String? {
        val q = question.trim().trimEnd('?', '.', '!', ':', ' ').replace(Regex("(?<=\\d),(?=\\d{3}(?!\\d))"), "").replace(Regex("\\s+"), " ")
        if (q.length > 160) return null
        power.find(q)?.let { m ->
            val n = BigDecimal(m.groupValues[2] + m.groupValues[3]); val cube = (m.groupValues[1] + m.groupValues[4]).startsWith("cube", true)
            return "$n${if (cube) "³" else "²"} = ${(if (cube) n * n * n else n * n).stripTrailingZeros().toPlainString()}"
        }
        prime.find(q)?.let { m -> val n = m.groupValues[1].toLong(); if (n < 2) return "$n is neither prime nor composite."
            val f = split(n); return if (f.size == 1) "Yes, $n is a prime number: only 1 and $n divide it.".let { if (m.groupValues[2].equals("composite", true)) "No, $n is a prime number: only 1 and $n divide it." else it } else (if (m.groupValues[2].equals("composite", true)) "Yes, $n is a composite number: " else "No, $n is not a prime number: ") + "${f[0]} × ${n / f[0]} = $n." }
        factors.find(q)?.let { m -> val n = m.groupValues.drop(1).first { it.isNotEmpty() }.toLong(); if (n < 2) return null
            val f = split(n); return if (f.size == 1) "$n is a prime number itself, so it has no other factors than 1 and $n." else "$n = ${f.joinToString(" × ")}" + f.groupingBy { it }.eachCount().let { c -> if (c.any { it.value > 1 }) " = " + c.entries.joinToString(" × ") { (p, k) -> if (k > 1) "$p${Ex.raised(k)}" else "$p" } else "" } + "." }
        val all = number.findAll(q).map { it.value }.toList()
        if (all.size !in 2..15 || !number.replace(q, " ").lowercase().split(Regex("[^\\p{L}\\p{M}]+")).all { it.isEmpty() || it in words }) return null
        // what is left between the numbers must be commas and small words, and no sign of a sum
        if (Regex("[+×÷=*^<>()]").containsMatchIn(number.replace(q, " "))) return null
        val l = all.map { read(it) ?: return null }
        fun why(x: List<Num>) = if (x.any { '/' in it.shown || '%' in it.shown }) " As decimals: ${x.joinToString(", ") { it.decimal }}." else ""
        if (up.containsMatchIn(q) || down.containsMatchIn(q)) { val s = if (down.containsMatchIn(q)) l.sortedDescending() else l.sorted(); return s.joinToString(", ") { it.shown } + "." + why(s) }
        val high = larger.containsMatchIn(q); val low = lesser.containsMatchIn(q); val compares = r("\\bcompare\\b").containsMatchIn(q)
        if (!compares && high == low) return null
        if (l.size == 2 && l[0].compareTo(l[1]) == 0) return "${l[0].shown} and ${l[1].shown} are equal." + why(l)
        val best = if (low && !high) l.min() else l.max()
        val word = if (low && !high) (if (l.size == 2) "smaller" else "the smallest") else if (l.size == 2) "larger" else "the largest"
        return "${best.shown} is $word." + why(l)
    }

    private fun split(n: Long): List<Long> { var left = n; val f = mutableListOf<Long>(); var p = 2L; while (p * p <= left) { while (left % p == 0L) { f += p; left /= p }; p++ }; if (left > 1) f += left; return f }
}
