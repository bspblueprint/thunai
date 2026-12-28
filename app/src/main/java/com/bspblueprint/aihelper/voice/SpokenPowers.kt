package com.bspblueprint.aihelper.voice

/** Says the small raised numbers, which the voices skip: "x²" is "x square", "(a+b)³" is "a plus b, the whole cube". */
object SpokenPowers {
    private const val UP = "⁰¹²³⁴⁵⁶⁷⁸⁹"
    private const val RAISED = "(?:⁻?[$UP]+|ⁿ)"
    private val raised = Regex(RAISED)
    /** "x^2" as models and people type it; "2^10." can end a sentence. "HEAD^2" is git's, and stays. */
    private val caret = Regex("(?<=[0-9A-Za-z)])(?<![A-Za-z_]{2})\\^\\(?(-?[0-9]{1,2})\\)?(?![0-9]|\\.[0-9])")
    private val bracket = Regex("\\)($RAISED)")
    /** I²C and I²S are names of buses, and are said like I2C. */
    private val buses = Regex("(?<![\\p{L}\\p{N}])I([²³])([CS])(?![\\p{L}\\p{N}])")

    private val lengths = mapOf("mm" to ("millimetre" to "மில்லிமீட்டர்"), "cm" to ("centimetre" to "சென்டிமீட்டர்"), "km" to ("kilometre" to "கிலோமீட்டர்"), "m" to ("metre" to "மீட்டர்"))
    private val acceleration = Regex("(?<![\\p{L}])m/s²(?![\\p{L}\\p{N}])")
    private val perArea = Regex("(\\s*/\\s*|(?<![\\p{L}])per )(mm|cm|km|m)([²³])(?![\\p{L}\\p{N}])")
    /** "cm²" is always a unit. "m²" is one after a number with a space, or after "in"; "4m²" can be algebra. */
    private val area = Regex("(?<![\\p{L}])(mm|cm|km)([²³])(?![\\p{L}\\p{N}])|(?<=[0-9] |(?<![\\p{L}])in )(m)([²³])(?![\\p{L}\\p{N}])|(?<=[0-9])(m)([²³])(?![\\p{L}\\p{N}])")
    /** "m" as a letter of its own elsewhere in the line, as in "4m² - 4m": then "4m²" is algebra. */
    private val letterM = Regex("(?<![\\p{L}])m(?![\\p{L}²³])")

    /** [line] with its raised numbers as words. A line without any stays as it is. */
    fun words(line: String, tamil: Boolean): String {
        var s = buses.replace(line) { "I" + (if (it.groupValues[1] == "²") "2" else "3") + it.groupValues[2] }
        s = caret.replace(s) { m -> m.groupValues[1].toInt().let { n -> (if (n < 0) "⁻" else "") + kotlin.math.abs(n).toString().map { UP[it - '0'] }.joinToString("") } }
        if (!raised.containsMatchIn(s)) return s
        fun w(en: String, ta: String) = if (tamil) ta else en
        s = acceleration.replace(s) { w("metres per second squared", "மீட்டர், ஒரு நொடி வர்க்கத்துக்கு") }
        s = perArea.replace(s) { m -> lengths.getValue(m.groupValues[2]).let { (en, ta) -> if (m.groupValues[3] == "²") w(" per square $en", ", ஒரு சதுர $ta") else w(" per cubic $en", ", ஒரு கன $ta") } }
        val whole = s
        s = area.replace(s) { m ->
            val unit = m.groupValues[1] + m.groupValues[3] + m.groupValues[5]
            val square = m.groupValues[2] + m.groupValues[4] + m.groupValues[6] == "²"
            if (m.groupValues[5] == "m" && letterM.containsMatchIn(whole)) m.value
            else lengths.getValue(unit).let { (en, ta) -> (if (whole.getOrNull(m.range.first - 1)?.isDigit() == true) " " else "") + if (square) w("square ${en}s", "சதுர $ta") else w("cubic ${en}s", "கன $ta") }
        }
        if (!raised.containsMatchIn(s)) return s
        s = signs(s, tamil)
        s = brackets(s, tamil)
        return put(s, raised) { power(it, tamil) }
    }

    /** The signs of a formula. Only for lines with a raised number: elsewhere a dash or a star is something else. */
    private fun signs(line: String, ta: Boolean): String {
        fun w(en: String, tamil: String) = " " + (if (ta) tamil else en) + " "
        val before = "(?<=[\\p{L}\\p{M}\\p{N})${UP}ⁿ])"
        val after = "(?=[\\p{L}\\p{N}(√])"
        val minus = w("minus", "கழித்தல்")
        return line.replace(Regex("π(?=[A-Za-z])"), "π ")
            .replace(Regex("$before\\s*\\+\\s*$after"), w("plus", "கூட்டல்"))
            .replace(Regex("$before\\s*=\\s*(?=[-−\\p{L}\\p{N}(√])"), w("equals", "சமம்"))
            .replace(Regex("$before(?:\\s*×\\s*|\\*| \\* )$after"), w("times", "பெருக்கல்"))
            .replace(Regex("((?<![\\p{L}])[0-9]*[a-z]{1,2}|[0-9)${UP}ⁿ])\\s+[-−]\\s+(?=[0-9(]|[a-z]{1,2}(?![a-z]))")) { it.groupValues[1] + minus }
            .replace(Regex("(?<=[)${UP}ⁿ])[-−]$after|(?<=[\\p{L}\\p{N}])[-−](?=[0-9]*[A-Za-z0-9][${UP}])"), minus)
            .replace(Regex("(?<![\\p{L}\\p{N})${UP}])[-−](?=[0-9]*[a-z]?[${UP}])"), if (ta) "கழித்தல் " else "minus ")
            // 2ab is read letter by letter
            .replace(Regex("(?<![\\p{L}\\p{N}])([0-9]+)([a-z])([a-z])(?![\\p{L}])")) { m -> if (m.groupValues[2] + m.groupValues[3] in ENDINGS) m.value else "${m.groupValues[1]} ${m.groupValues[2]} ${m.groupValues[3]}" }
    }
    private val ENDINGS = setOf("st", "nd", "rd", "th", "am", "pm", "kg", "cm", "mm", "km", "ms", "ns", "us", "mg", "ml", "hz")

    /** "(a+b)²" is "a plus b, the whole square", and "(x)²" is "x square". */
    private fun brackets(line: String, ta: Boolean): String {
        var s = line
        while (true) {
            val m = bracket.find(s) ?: return s
            val close = m.range.first
            var depth = 0; var open = close
            while (open >= 0) { if (s[open] == ')') depth++ else if (s[open] == '(' && --depth == 0) break; open-- }
            val name = power(m.groupValues[1], ta)
            // a bracket that never opened, as in the list "a)²"
            if (open < 0 || name == null) return s
            val inside = s.substring(open + 1, close).trim()
                .replace(Regex("(?<=[0-9A-Za-z${UP}])\\s*[-−]\\s*(?=[0-9A-Za-z])"), if (ta) " கழித்தல் " else " minus ")
                .replace(Regex("^[-−]"), if (ta) "கழித்தல் " else "minus ")
                .replace(Regex("(?<=[0-9A-Za-z)])\\s*/\\s*(?=[0-9A-Za-z(])"), if (ta) " / " else " by ")
                .replace("(", "").replace(")", "")
            val one = inside.matches(Regex("\\p{L}|[0-9.,]+"))
            // 2(a+b)² is two times the square
            val times = !one && Regex("(?:[0-9]|(?<![\\p{L}])[a-z])$").containsMatchIn(s.substring(0, open))
            val head = s.substring(0, open)
            val said = (if (times) (if (ta) " பெருக்கல் " else " times ") else if (head.isNotEmpty() && head.last().isLetterOrDigit()) " " else "") +
                inside + if (one) " $name" else if (ta) ", இதன் $name" else ", the whole $name"
            val tail = s.substring(m.range.last + 1)
            s = head + said + (if (tail.firstOrNull()?.isLetterOrDigit() == true) " " else "") + tail
        }
    }

    /** The words of a raised number, or null for a lone ¹, which marks a footnote. */
    private fun power(p: String, ta: Boolean): String? = when (p) {
        "¹" -> null
        "²" -> if (ta) "வர்க்கம்" else "square"
        "³" -> if (ta) "கனம்" else "cube"
        "ⁿ" -> if (ta) "அடுக்கு n" else "to the power n"
        else -> (if (ta) "அடுக்கு " else "to the power ") + (if (p.startsWith("⁻")) (if (ta) "கழித்தல் " else "minus ") else "") + p.filter { it in UP }.map { UP.indexOf(it) }.joinToString("")
    }

    /** Each match as words, with a space on either side only where one is needed. */
    private fun put(s: String, what: Regex, say: (String) -> String?) = what.replace(s) { m ->
        val said = say(m.value) ?: return@replace m.value
        (if (s.getOrNull(m.range.first - 1)?.isWhitespace() == false) " " else "") + said + (if (s.getOrNull(m.range.last + 1)?.isLetterOrDigit() == true) " " else "")
    }
}
