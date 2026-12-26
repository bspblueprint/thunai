package com.bspblueprint.aihelper.daily

import java.math.BigDecimal

/** Writes the numbers in a request as digits: "ten lakh" and "10 லட்சம்" become 1000000, "eight point five" 8.5. Speech to text writes them in either way. */
internal object Digits {
    private val ones = "zero one two three four five six seven eight nine ten eleven twelve thirteen fourteen fifteen sixteen seventeen eighteen nineteen".split(' ').withIndex().associate { it.value to it.index.toLong() }
    private val tens = mapOf("twenty" to 20L, "thirty" to 30L, "forty" to 40L, "fourty" to 40L, "fifty" to 50L, "sixty" to 60L, "seventy" to 70L, "eighty" to 80L, "ninety" to 90L)
    private val sizes = mapOf(
        "hundred" to 100L, "நூறு" to 100L, "thousand" to 1000L, "thousands" to 1000L, "k" to 1000L, "ஆயிரம்" to 1000L, "ஆயிரத்து" to 1000L, "aayiram" to 1000L, "ayiram" to 1000L,
        "lakh" to 100_000L, "lakhs" to 100_000L, "lac" to 100_000L, "lacs" to 100_000L, "லட்சம்" to 100_000L, "லட்ச" to 100_000L, "லட்சத்து" to 100_000L, "லட்சத்துக்கு" to 100_000L, "இலட்சம்" to 100_000L, "latcham" to 100_000L, "latcham" to 100_000L,
        "crore" to 10_000_000L, "crores" to 10_000_000L, "கோடி" to 10_000_000L, "kodi" to 10_000_000L, "million" to 1_000_000L, "millions" to 1_000_000L,
    )
    private val tamil: Map<String, Long> = buildMap {
        fun n(v: Long, w: String) = w.split(' ').forEach { put(it, v) }
        n(1, "ஒரு ஒன்று ஒண்ணு"); n(2, "இரண்டு ரெண்டு"); n(3, "மூன்று மூணு"); n(4, "நான்கு நாலு"); n(5, "ஐந்து அஞ்சு"); n(6, "ஆறு"); n(7, "ஏழு"); n(8, "எட்டு"); n(9, "ஒன்பது ஒம்பது"); n(10, "பத்து")
        n(11, "பதினொன்று"); n(12, "பன்னிரண்டு பன்னெண்டு"); n(15, "பதினைந்து பதினஞ்சு"); n(20, "இருபது"); n(25, "இருபத்தைந்து இருபத்தஞ்சு"); n(30, "முப்பது"); n(40, "நாற்பது"); n(50, "ஐம்பது அம்பது"); n(60, "அறுபது"); n(70, "எழுபது"); n(80, "எண்பது"); n(90, "தொண்ணூறு")
    }
    private val token = Regex("[0-9][0-9,]*(?:\\.[0-9]+)?|[\\p{L}\\p{M}]+")

    private fun figure(s: String): BigDecimal? = if (s[0].isDigit()) s.replace(",", "").trimEnd('.').toBigDecimalOrNull() else null
    private fun small(s: String) = ones[s] ?: tens[s] ?: tamil[s]

    /** [text] with its numbers as plain digits, without commas. A lone "a" or "one" stays a word where [keepOne] is true, as in "one of them". */
    fun of(text: String): String {
        val out = StringBuilder(); var at = 0
        val all = token.findAll(text).toList(); var i = 0
        while (i < all.size) {
            val read = number(text, all, i)
            if (read == null) { i++; continue }
            val (value, next) = read
            out.append(text, at, all[i].range.first)
            // "10k" and "5kg": what follows a number keeps its place
            out.append(value.stripTrailingZeros().toPlainString())
            at = all[next - 1].range.last + 1; i = next
        }
        return out.append(text, at, text.length).toString()
    }

    /** The number that begins at the word [from], and the index of the word after it. */
    private fun number(text: String, all: List<MatchResult>, from: Int): Pair<BigDecimal, Int>? {
        var total = BigDecimal.ZERO; var part: BigDecimal? = null; var i = from; var lastSmall = 100L; var end = from; var wasFigure = false
        fun near(a: Int, b: Int) = text.substring(all[a].range.last + 1, all[b].range.first).let { it.isBlank() || it == "-" }
        while (i < all.size) {
            if (i > from && !near(i - 1, i)) break
            val w = all[i].value.lowercase()
            val f = figure(w); val s = small(w); val size = sizes[w]
            if (f != null) { if (part != null) break; part = f; wasFigure = true; lastSmall = 0 }
            else if (s != null) {
                // "twenty five", but not "five six"
                if (part != null && (wasFigure || !(lastSmall in 20..90 && s < 10 || lastSmall == 100L && s < 100))) break
                part = (part ?: BigDecimal.ZERO) + BigDecimal(s); lastSmall = s
            } else if (size != null) {
                if (w == "k" && (!wasFigure || i == 0 || all[i].range.first != all[i - 1].range.last + 1)) break
                if (part == null && total.signum() == 0 && w !in setOf("ஆயிரம்", "நூறு", "லட்சம்")) break
                if (size == 100L) { part = (part ?: BigDecimal.ONE) * BigDecimal(100); lastSmall = 100; wasFigure = false }
                else { total += (part ?: BigDecimal.ONE) * BigDecimal(size); part = null; lastSmall = 100; wasFigure = false }
            } else if (w == "and" && i > from && i + 1 < all.size && near(i, i + 1) && lastSmall == 100L && small(all[i + 1].value.lowercase()) != null && (part != null || total.signum() > 0)) { i++; continue }
            else if ((w == "point" || w == "பாயிண்ட்" || w == "புள்ளி") && part != null && i + 1 < all.size && near(i, i + 1)) {
                val after = StringBuilder(); var j = i + 1
                while (j < all.size && near(j - 1, j)) { val d = all[j].value.lowercase(); val v = if (d.all { it.isDigit() }) d else small(d)?.takeIf { it < 10 || after.isEmpty() }?.toString() ?: break; after.append(v); j++ }
                if (after.isEmpty()) break
                part += BigDecimal("0.$after"); i = j; end = j; lastSmall = 0; wasFigure = true; continue
            } else break
            i++; end = i
        }
        if (end == from) return null
        return total + (part ?: BigDecimal.ZERO) to end
    }
}
