package com.bspblueprint.aihelper.voice

/** Says what is written in signs: "x² = 3/4" is "x squared equals 3 by 4". Only for explanations of maths; elsewhere a slash or a dash is something else. */
object SpokenMaths {
    private val units = listOf("cm²" to ("square centimetres" to "சதுர சென்டிமீட்டர்"), "m²" to ("square metres" to "சதுர மீட்டர்"), "km²" to ("square kilometres" to "சதுர கிலோமீட்டர்"), "mm²" to ("square millimetres" to "சதுர மில்லிமீட்டர்"),
        "cm³" to ("cubic centimetres" to "கன சென்டிமீட்டர்"), "m³" to ("cubic metres" to "கன மீட்டர்"), "km/h" to ("kilometres per hour" to "கிலோமீட்டர், ஒரு மணிக்கு"), "m/s" to ("metres per second" to "மீட்டர், ஒரு நொடிக்கு"),
        "cm" to ("centimetres" to "சென்டிமீட்டர்"), "mm" to ("millimetres" to "மில்லிமீட்டர்"), "km" to ("kilometres" to "கிலோமீட்டர்"), "m" to ("metres" to "மீட்டர்"))
    private const val UP = "⁰¹²³⁴⁵⁶⁷⁸⁹"

    /** [text] with its signs as words, line by line. A calculation in a Tamil explanation gets Tamil words, so that one voice reads all of it. */
    fun words(text: String, tamil: Boolean = Tongue.of(text) == Tongue.Tamil): String { return text.lines().joinToString("\n") { line(it, tamil) } }

    private fun line(l: String, ta: Boolean): String {
        fun w(en: String, tamil: String) = " " + (if (ta) tamil else en) + " "
        var s = l.replace("**", "")
        // the number of a step stays a number
        val number = Regex("^\\s*\\d+[.)]\\s+").find(s)?.value.orEmpty(); s = s.drop(number.length)
        for ((sign, say) in units) s = s.replace(Regex("(?<=[0-9])\\s*${Regex.escape(sign)}(?![\\p{L}²³/])")) { " " + if (ta) say.second else say.first }
        s = s.replace(Regex("(?<=[0-9])\\s*°")) { w("degrees", "டிகிரி").trimEnd() }
            // 4 1/2 is four and a half
            .replace(Regex("(?<![0-9./])([0-9]+) ([0-9]+)/([0-9]+)(?![0-9/])")) { "${it.groupValues[1]}${w("and", "முழு")}${it.groupValues[2]}/${it.groupValues[3]}" }
            .replace(Regex("(?<=[0-9A-Za-z)²³])\\s*/\\s*(?=[-0-9a-z(√])(?![a-z]{2})"), " by ")
            .replace(Regex("(?<=[0-9a-z)])(?=[√∛])"), w("times", "பெருக்கல்")).replace("∛", w("the cube root of", "கனமூலம்")).replace("√", w("the square root of", "வர்க்கமூலம்"))
            .replace("²", w("squared", "வர்க்கம்").trimEnd()).replace("³", w("cubed", "கனம்").trimEnd()).replace("ⁿ", w("to the power n", "அடுக்கு n").trimEnd())
            .replace(Regex("⁻?[$UP]+")) { m -> w("to the power", "அடுக்கு") + (if (m.value.startsWith("⁻")) "-" else "") + m.value.filter { it in UP }.map { UP.indexOf(it) }.joinToString("") }
            .replace(Regex("\\)\\s*\\((?=[^()]*\\d|[^()]*\\b[a-z]\\b)"), "),${w("times", "பெருக்கல்")}(")
            .replace(Regex("(?<=[0-9a-z])\\((?=[^()]*[-+])"), w("times", "பெருக்கல்") + "(")
            .replace(Regex("\\s*×\\s*"), w("times", "பெருக்கல்")).replace(Regex("\\s*÷\\s*"), w("divided by", "வகுத்தல்"))
            .replace(Regex("\\s*=\\s*"), w("equals", "சமம்")).replace(Regex("\\s*≈\\s*"), w("is about", "ஏறக்குறைய")).replace(Regex("\\s*±\\s*"), w("plus or minus", "கூட்டல் அல்லது கழித்தல்"))
            .replace(Regex("\\s+\\+\\s+"), w("plus", "கூட்டல்")).replace(Regex("(?<=[0-9A-Za-z)%²³ ])\\s+-\\s+(?=[-0-9A-Za-z(₹√])"), w("minus", "கழித்தல்"))
            .replace(Regex("(?<![0-9A-Za-z\\p{L}\\p{M}])-(?=[0-9a-z(])"), if (ta) "கழித்தல் " else "minus ").replace("π", if (ta) "பை" else "pi")
            // 3x and 2ab are read letter by letter
            .replace(Regex("(?<=[0-9])(?=[A-Za-z](?![A-Za-z]))"), " ").replace(Regex("(?<![A-Za-z])([a-z])([a-z])(?![A-Za-z])")) { m -> if (m.value in WORDS) m.value else "${m.groupValues[1]} ${m.groupValues[2]}" }
        // the brackets of a calculation are a short pause
        s = s.replace(Regex("\\s*[()]\\s*(?=[.,]|$)"), "").replace(Regex("\\s*[()]\\s*"), ", ").replace(Regex("(?:, )+(?=,)"), "").replace(Regex("^, "), "")
        return number + s.replace(Regex("[ \\t]{2,}"), " ").trim()
    }
    private val WORDS = setOf("is", "of", "to", "by", "if", "in", "at", "it", "an", "as", "or", "on", "be", "we", "do", "no", "so", "my", "me", "us", "up", "go", "he", "km", "cm", "mm", "kg", "am", "pm", "rs", "th", "nd", "rd", "st")
}
