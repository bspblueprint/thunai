package com.bspblueprint.aihelper.maths

/** An explanation taken apart for the screen: what each line is, and where its fractions are. */
object MathParts {
    enum class Kind { Gap, Fact, Step, Sum, Answer, Note, Plain }
    sealed interface Part { val text: String }
    data class Words(override val text: String, val bold: Boolean = false) : Part
    /** Shown one above the other. [text] is what is copied. */
    data class Fraction(val top: String, val bottom: String, override val text: String) : Part
    data class Line(val kind: Kind, val parts: List<Part>)

    // 30, 1,200, 2.5, 3x, 2x², x, √3, or something in brackets
    private const val TERM = "(?:\\d+(?:,\\d+)*(?:\\.\\d+)?[a-zπ]?[a-z]?[²³]?|√\\d+|[a-zπ][²³]?|\\d*[a-zπ]?\\([^()/=]{1,22}\\)[²³]?)"
    private val FRACTION = Regex("(?<![\\p{L}\\p{M}\\d/.,)²³√])($TERM) ?/ ?($TERM)(?![\\p{L}\\p{M}\\d/(²³]|[.,]\\d)")
    private val NOTE = Regex("^(?:Check(?:ed|ing)|Not checked|Probably right|Careful|Corrected|A second way|சரிபார்|திருத்தம்|வேறு வழியில்|இரண்டு முறை செய்தபோதும்|கவனம்|இந்த விடையை என்னால்)")

    fun lines(text: String): List<Line> {
        val out = mutableListOf<Line>(); var step = ""
        for (raw in text.trim().lines()) {
            val l = raw.trim(); val bare = l.removePrefix("**")
            val kind = when {
                l.isEmpty() -> Kind.Gap
                bare.startsWith("Answer:") || bare.startsWith("விடை:") -> Kind.Answer
                NOTE.containsMatchIn(l) -> Kind.Note
                Regex("^\\d+\\. ").containsMatchIn(l) -> Kind.Step
                step.isNotEmpty() && l.any { it.isDigit() || it in "=≈" } -> Kind.Sum
                l.startsWith("**") -> Kind.Fact
                else -> Kind.Plain
            }
            step = if (kind == Kind.Step) l else ""
            if (kind != Kind.Gap || out.lastOrNull()?.kind != Kind.Gap) out += Line(kind, if (kind == Kind.Gap) emptyList() else parts(l))
        }
        return out
    }

    fun parts(line: String): List<Part> {
        val out = mutableListOf<Part>()
        line.split("**").forEachIndexed { i, s ->
            val bold = i % 2 == 1; var at = 0
            for (m in FRACTION.findAll(s)) {
                val (a, b) = m.destructured
                if (a == "m" && b == "s" || a.length + b.length > 26) continue
                if (m.range.first > at) out += Words(s.substring(at, m.range.first), bold)
                out += Fraction(bare(a), bare(b), m.value); at = m.range.last + 1
            }
            if (at < s.length) out += Words(s.substring(at), bold)
        }
        return out
    }
    /** The line between them does what the brackets did. */
    private fun bare(s: String) = if (s.startsWith("(") && s.endsWith(")")) s.substring(1, s.length - 1) else s
}
