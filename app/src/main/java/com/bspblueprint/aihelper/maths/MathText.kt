package com.bspblueprint.aihelper.maths

/** Other ways to write and say maths, brought to one: LaTeX as models like to write it, and words as people say them. */
object MathText {
    private fun r(p: String) = Regex(p, RegexOption.IGNORE_CASE)

    // ---------- LaTeX ----------

    private val signs = listOf("\\times" to "×", "\\cdot" to "×", "\\div" to "÷", "\\pm" to "±", "\\pi" to "π", "\\theta" to "θ", "\\alpha" to "α", "\\beta" to "β", "\\degree" to "°", "\\circ" to "°", "\\leq" to "≤", "\\le" to "≤", "\\geq" to "≥", "\\ge" to "≥", "\\neq" to "≠", "\\approx" to "≈",
        "\\implies" to "→", "\\Rightarrow" to "→", "\\rightarrow" to "→", "\\to" to "→", "\\therefore" to "∴", "\\angle" to "∠", "\\triangle" to "△", "\\infty" to "∞", "\\quad" to " ", "\\left" to "", "\\right" to "", "\\%" to "%", "\\$" to "$", "\\," to " ", "\\;" to " ", "\\!" to "", "\\ " to " ", "\\&" to "&", "\\_" to "_")
    private val latex = Regex("\\\\(?:d?frac|sqrt|times|cdot|div|text|pi|left|right|circ|approx|implies|therefore|angle|begin|\\(|\\[)|\\$[^$\\n]*[\\^_\\\\][^$\\n]*\\$")

    /** What is code, and no LaTeX: a block or a piece in backticks without a LaTeX command in it, and a variable of a shell, "${kernel_addr_r}". */
    private val code = Regex("```(?:(?!```|\\\\(?:d?frac|sqrt|times|cdot|div|text))[\\s\\S])*```|`[^`\\n\\\\]+`|\\$\\{[A-Za-z_][A-Za-z0-9_]+\\}")

    /** [s] with its LaTeX as plain signs: \frac{3}{4} is 3/4, x^2 is x². Text without any stays as it is, and so does code. */
    fun plain(text: String): String {
        if ('`' !in text && "${'$'}{" !in text) return converted(text)
        val held = mutableListOf<String>()
        val rest = code.replace(text) { held += it.value; "\u0001${held.size - 1}\u0002" }
        return Regex("\u0001(\\d+)\u0002").replace(converted(rest)) { held[it.groupValues[1].toInt()] }
    }

    private fun converted(text: String): String {
        // "$2a - 3b$" is maths, and "$5 and $6" is money
        val s = if ('$' !in text) text else text.replace(Regex("\\$(?=[^$\\n]*[A-Za-z])(?![^$\\n]*[A-Za-z]{3})([0-9A-Za-z+\\-*/=×÷().,²³ ]{1,60})\\$"), "$1")
        if (!latex.containsMatchIn(s)) return s
        var t = s.replace("$$", "").replace(Regex("\\\\[\\[\\]()]"), "").replace(Regex("\\\\(?:text|mathrm|mathbf|textbf|boxed|operatorname)\\{([^{}]*)\\}"), "$1").replace(Regex("\\\\(?:begin|end)\\{[^}]*\\}"), "").replace("\\\\", "\n").replace(Regex("\\^\\{?\\\\circ\\}?"), "°")
        // the innermost first
        repeat(6) {
            t = t.replace(Regex("\\\\[dt]?frac\\s*\\{([^{}]*)\\}\\s*\\{([^{}]*)\\}")) { m -> whole(m.groupValues[1]) + "/" + whole(m.groupValues[2]) }
                .replace(Regex("\\\\sqrt\\[3\\]\\{([^{}]*)\\}")) { "∛" + whole(it.groupValues[1]) }.replace(Regex("\\\\sqrt\\{([^{}]*)\\}")) { "√" + whole(it.groupValues[1]) }
                .replace(Regex("\\^\\{(-?[0-9]+)\\}")) { Ex.raised(it.groupValues[1].toIntOrNull() ?: return@replace it.value) }
                .replace(Regex("[\\^_]\\{([^{}]*)\\}")) { (if (it.value[0] == '^') "^" else "") + whole(it.groupValues[1]) }
        }
        for ((a, b) in signs) t = t.replace(Regex(Regex.escape(a) + if (a.last().isLetter()) "(?![A-Za-z])" else ""), Regex.escapeReplacement(b))
        t = t.replace(Regex("(?<![A-Za-z0-9\\\\])\\$([^$\\n]+)\\$"), "$1").replace("{", "").replace("}", "")
        return powers(t).replace(Regex("(?<=\\S)[ \\t]{2,}"), " ")
    }
    private fun whole(s: String) = s.trim().let { if (Regex("[+\\-×÷ /](?!$)").containsMatchIn(it.drop(1)) && !(it.startsWith("(") && it.endsWith(")"))) "($it)" else it }

    /** x^2 as x², outside code. */
    fun powers(s: String) = if ('^' !in s) s else s.replace(Regex("(?<=[A-Za-z0-9)])\\^\\(?(-?[0-9]{1,2})\\)?(?![0-9.])")) { Ex.raised(it.groupValues[1].toInt()) }

    // ---------- said aloud ----------

    private val ones = "zero one two three four five six seven eight nine ten eleven twelve thirteen fourteen fifteen sixteen seventeen eighteen nineteen".split(' ')
    private val tens = "twenty thirty forty fifty sixty seventy eighty ninety".split(' ')
    private val many = mapOf("hundred" to 100L, "thousand" to 1000L, "lakh" to 100_000L, "lakhs" to 100_000L, "crore" to 10_000_000L, "crores" to 10_000_000L)
    private val numberWords = r("\\b(?:(?:${(ones + tens + many.keys).joinToString("|")})(?:[ -]and(?= (?:${(ones + tens).joinToString("|")})\\b))?[ -]?)+\\b")

    /** "twenty five" as 25. */
    private fun number(words: List<String>): Long? {
        var sum = 0L; var now = 0L; var last = Long.MAX_VALUE
        for (w in words) {
            val m = many[w]
            if (m != null) { if (m == 100L) now = maxOf(now, 1) * 100 else { sum += maxOf(now, 1) * m; now = 0 }; last = Long.MAX_VALUE; continue }
            val v = ones.indexOf(w).takeIf { it >= 0 }?.toLong() ?: ((tens.indexOf(w) + 2) * 10L)
            // "three four" are two numbers
            if (last != Long.MAX_VALUE && !(last >= 20 && v < 10)) return null
            now += v; last = v
        }
        return sum + now
    }

    private val sayings = listOf(
        "\\bdivide ([0-9]+/[0-9]+) by ([0-9]+(?:/[0-9]+)?)\\b" to "($1) ÷ ($2)", "\\bdivide ([0-9.]+) by ([0-9.]+)\\b" to "$1 ÷ $2", "\\bmultiply ([0-9.]+) (?:by|with|and) ([0-9.]+)\\b" to "$1 × $2", "\\b(?:raised )?to the ([0-9]+)(?:st|nd|rd|th) power\\b" to "^$1", "\\braised to (?:the power (?:of )?)?(-?[0-9]+)\\b" to "^$1",
        "\\bto the power (?:of )?(-?[0-9]+)\\b" to "^$1", "\\bwhole squared?\\b" to "^2", "\\bsquared\\b" to "^2", "\\bcubed\\b" to "^3", "(?<=\\b[a-z])\\s+(?:square|sq)\\b(?!\\s*root)" to "^2", "(?<=\\b[a-z])\\s+cube\\b(?!\\s*root)" to "^3",
        "\\b(?:least|lowest|smallest) common multiple\\b" to "LCM", "\\b(?:highest|greatest|largest) common (?:factor|divisor)\\b" to "HCF", "\\bplus\\b" to "+", "\\bminus\\b" to "-", "\\b(?:multiplied by|times|into)\\b" to "×", "\\bdivided by\\b" to "÷", "(?<=[0-9a-z)])\\s+(?:by|over|upon)\\s+(?=[0-9]+\\b|[a-z]\\b)" to "/", "\\b(?:is )?equals?(?: to)?\\b" to "=", "\\bper ?cent\\b" to "%", "\\bopen brackets?\\b" to "(", "\\bclose brackets?\\b" to ")",
    ).map { r(it.first) to it.second }
    private val heard = r("\\b(?:plus|minus|squared|cubed|equals?|(?:multiplied|divided) by|times|into|by|over|upon|square|cube|power|raised|common (?:multiple|factor|divisor))\\b")

    /** Numbers in words as digits, for finding them. Single ones stay words where they can be a word like another: "one of them". */
    fun digits(q: String) = q.replace(numberWords) { m ->
        val w = m.value.trim().split(Regex("[ -]+")).filter { it != "and" }.map { it.lowercase() }
        val v = number(w)
        val end = m.value.takeLastWhile { it == ' ' || it == '-' }
        if (v == null) w.joinToString(" ") { x -> (number(listOf(x)) ?: x).toString() } + end
        else if (w == listOf("one") && Regex("^(?:of|is|has|side|number|by one|after|such|more|and)\\b", RegexOption.IGNORE_CASE).containsMatchIn(q.substring(m.range.last + 1).trim())) m.value
        else "$v$end"
    }

    /** "two x plus five equals fifteen" as "2x + 5 = 15". What was written in signs stays as it is. */
    fun signs(q: String): String {
        var t = plain(q)
        if (heard.containsMatchIn(t)) {
            t = digits(t)
            for ((a, b) in sayings) t = t.replace(a, b)
            t = t.replace(Regex("(?<![A-Za-z0-9.])([0-9]+)\\s+(?=[a-z](?![A-Za-z])(?!\\s*[0-9]))")) { it.groupValues[1] }.replace(Regex("\\s+(?=\\^)"), "")
        }
        // "(2^5 / 2^8) x 2^-5": between two numbers it is the sign, and not a letter
        t = t.replace(Regex("(?<=[0-9)²³⁴⁵⁶⁷⁸⁹⁰¹])\\s+[xX*]\\s+(?=[(0-9]|-[0-9])"), " × ")
        return t.replace(r("\\bsquare root of\\s+(?=[0-9(])"), "√").replace(r("\\bcube root of\\s+(?=[0-9(])"), "∛")
    }
}
