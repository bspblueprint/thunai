package com.bspblueprint.aihelper.notes

/**
 * The sentences of a piece of a file that have to do with the question. A small model answers better from a few lines than from a full page, and reads them sooner.
 * What isn't sentences (a table, code, a log) stays whole, because a row says nothing without its heading. When in doubt, nothing is left out. Free of Android.
 */
object Excerpt {
    private fun r(p: String) = Regex(p, RegexOption.IGNORE_CASE)

    /** Stands where something was left out. */
    const val GAP = " … "
    /** Shorter texts aren't worth it, and nor is a cut that saves less than a quarter. */
    private const val SHORT = 250
    private const val WORTH = 0.75

    /** The whole text is wanted, not one fact in it. */
    private val wide = r("\\b(?:summar\\w*|overview|outline|explain|describe|everything|all|list|steps?|procedure|compare|difference|translate|key points|main points)\\b")
    /** The answer is a number or a date, and its sentence may use other words: "how fast" and "400 kHz". */
    private val number = r("\\b(?:how (?:fast|slow|long|much|many|high|low|big|large|small|wide|deep|hot|cold|often|far|old)|when|what (?:time|date|year|size)|speed|rate|value|range|limits?|max(?:imum)?|min(?:imum)?|voltage|current|frequency|temperature|address|price|cost|amount)\\b")
    /** Left out, these could turn an answer into its opposite. */
    private val careful = r("\\b(?:do not|don't|must not|mustn't|must never|never|unless|except|only (?:if|when|for|with|on)|warning|caution|danger)\\b")
    /** Such a sentence needs the one before it. */
    private val leaning = r("^[\"“'(]?(?:it|its|they|their|them|this|these|that|those|he|she|then|so|but|otherwise|also|both|each)\\b")

    /** [text], or the sentences in it that go with [question], in their order. */
    fun of(text: String, question: String): String {
        if (text.length < SHORT || wide.containsMatchIn(question) || isLaidOut(text)) return text
        val roots = Chunks.terms(question).map(::root)
        val all = sentences(text)
        val found = all.map { one -> val w = words(one).toList(); roots.filter { root -> w.any { it.startsWith(root) } }.toSet() }
        val common = roots.associateWith { root -> found.count { root in it } }
        // a word that is in every sentence says little, one that is in a single sentence says where to look
        fun score(i: Int) = found[i].sumOf { 1.0 / common.getValue(it) }
        val best = all.indices.maxOf(::score)
        if (best == 0.0) return text
        val hit = all.indices.filterTo(sortedSetOf()) { score(it) >= best / 2 }
        // of a question about two things, both are answered
        for (root in roots) if (hit.none { root in found[it] }) all.indices.filter { root in found[it] }.let { l -> val top = l.maxOfOrNull(::score); hit += l.filter { score(it) == top } }
        val wanted = sortedSetOf<Int>()
        for (i in hit) {
            wanted += i
            // what follows often says more about it, and "It" or "This value" is explained before
            if (i < all.lastIndex) wanted += i + 1
            var j = i; while (j > 0 && leaning.containsMatchIn(all[j])) { j--; wanted += j }
        }
        val numbers = number.containsMatchIn(question)
        for (i in all.indices) if (careful.containsMatchIn(all[i]) || numbers && all[i].any(Char::isDigit)) wanted += i
        val out = StringBuilder(); var last = -1
        for (i in wanted) { if (i != last + 1) out.append(GAP) else if (out.isNotEmpty()) out.append(' '); out.append(all[i]); last = i }
        if (last != all.lastIndex) out.append(GAP)
        return out.trim().toString().takeIf { it.length <= text.length * WORTH } ?: text
    }

    private fun words(s: String) = Regex("[a-z0-9]+").findAll(s.lowercase()).map { it.value }

    /** "interrupts" is to find "interrupt". A name with a digit, such as "i2c1", is only itself. */
    private fun root(term: String) = if (term.length > 5 && term.none(Char::isDigit)) term.take(maxOf(5, term.length - 2)) else term

    // ---- sentences ----

    private val short = r("(?:\\b(?:e\\.g|i\\.e|etc|vs|fig|figs|no|nos|sec|ref|eq|approx|max|min|typ|dr|mr|mrs|ms|st|rs|dept|vol|ch|pp?)|\\b\\p{L})\\.$")

    /** Lines of a PDF end anywhere, so a sentence goes on over them; an empty line or a dash at the start of a line ends it. */
    internal fun sentences(text: String): List<String> = text.split(Regex("\n\\s*\n|\n(?=\\s*(?:[-*•]|\\d+[.)]) )")).flatMap { block ->
        val one = block.replace(Regex("\\s+"), " ").trim()
        val out = mutableListOf<String>(); var from = 0
        for (m in Regex("(?<=[.!?])[\"”')]? (?=[\"“'(]?[\\p{Lu}\\p{Lo}])").findAll(one)) {
            if (short.containsMatchIn(one.substring(from, m.range.first))) continue
            out += one.substring(from, m.range.last).trimEnd(); from = m.range.last + 1
        }
        out += one.substring(from)
        out.filter { it.isNotBlank() }
    }

    // ---- tables, code and logs ----

    private val code = Regex("[;{}]\\s*$|^\\s*(?:#\\s*(?:include|define|if|endif)|//|/\\*|\\$ |>|@|&\\w)|->|\\w\\(.*\\)|^\\s*[\\w.,#-]+\\s*=|^\\[\\s*\\d+\\.\\d+\\]|^\\d{1,2}:\\d{2}|\\|.*\\||\\t|\\S {2,}\\S")
    private val pair = Regex("^\\s*[\\w /().-]{1,40}: *\\S.{0,60}$")
    private val figure = Regex("(?<![\\w.])[-+±]?(?:0x[0-9a-fA-F]+|\\d[\\d.,:]*)(?:[%°\\w]{0,4})(?!\\w)")

    /** Two such lines, one after the other, are enough. */
    internal fun isLaidOut(text: String): Boolean {
        if ("```" in text) return true
        val lines = text.lines().filter { it.isNotBlank() }
        val width = lines.maxOfOrNull { it.length } ?: return false
        fun ends(l: String) = (l.trimEnd().lastOrNull() ?: ' ') in ".!?:,"
        var set = 0; var brief = 0
        for ((i, l) in lines.withIndex()) {
            val row = !ends(l) && figure.findAll(l).count() >= 2
            set = if (code.containsMatchIn(l) || pair.matches(l) || row) set + 1 else 0
            // the end of a paragraph is short too, but it ends a sentence
            brief = if (!ends(l) && l.length < 45 && (l.length < width * 0.6 || width < 60) && i != lines.lastIndex) brief + 1 else 0
            if (set >= 2 || brief >= 3) return true
        }
        return false
    }
}
