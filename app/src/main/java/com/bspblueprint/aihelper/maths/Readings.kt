package com.bspblueprint.aihelper.maths

/**
 * A fraction that is said can mean two things: "x plus 2 by 4" is x + 2/4, or (x + 2)/4. Written signs have a rule for that, spoken words don't, and a guess gives a wrong answer
 * that looks right. So both are written out, and the user says which one is meant. A plain rule, free of Android.
 */
object Readings {
    /** [first] takes the words one by one, and [second] puts what was said before "by" under one bar. */
    data class Two(val first: String, val second: String, val tamil: Boolean) {
        val text get() = (if (tamil) TAMIL else ENGLISH) + "\n1. $first\n2. $second\n" + if (tamil) "எது சரி, 1 அல்லது 2?" else "Which one do you mean, 1 or 2?"
        /** The same for the ear, where a bracket makes no sound. */
        val aloud get() = if (tamil) "$TAMIL ஒன்று: ${say(first)}. இரண்டு: ${say(second)}. எது சரி, ஒன்றா இரண்டா?" else "$ENGLISH One: ${say(first)}. Two: ${say(second)}. Which one do you mean, one or two?"
    }

    private const val ENGLISH = "That can be read in two ways."
    private const val TAMIL = "இதை இரண்டு விதமாகப் படிக்கலாம்."
    private fun r(p: String) = Regex(p, RegexOption.IGNORE_CASE)

    // the bar of a spoken fraction, and one that is said to be under all of it
    private const val BAR = '¦'; private const val WHOLE = '¶'
    private const val BY = "(?:divided by|by|over|upon)"
    private val whole = r(",?\\s+(?:the |as a )?(?:whole|all|everything)(?: thing| of (?:it|that))?,? $BY\\s+")
    private val bar = r("(?<!multiplied|multiply|increased|increase|decreased|decrease|reduced|reduce|raised|followed|preceded)\\s*,?\\s+(divided by|by|over|upon)\\s+(?=[\\p{L}0-9(])")

    /** The part of the question that is in signs, what stands before it and after it, and whether a bar was called "divided by". */
    private class Found(val before: String, val signs: String, val after: String, val divided: Boolean)

    private val token = Regex("(?:[-+×÷=^()./√∛²³$BAR${WHOLE}0-9]|(?<![a-zA-Z])[a-zA-Z](?![a-zA-Z]))+|[0-9]+[a-z]{2}")
    /** "By" in these is no bar. */
    private val steps = r("\\b(?:step|one|line|side|day) by (?:step|one|line|side|day)\\b")
    private val wholeOf = r("\\b(?:the )?whole (?:thing )?of (.{3,40}?),? (?=$BY\\s)")

    private fun find(question: String): Found? {
        val q = wholeOf.replace(steps.replace(question, "stepwise"), "($1) ")
        if (q.length !in 5..200 || '\n' in q || !bar.containsMatchIn(q) && !whole.containsMatchIn(q)) return null
        var divided = false
        val marked = bar.replace(whole.replace(q, " $WHOLE "), { m -> if (' ' in m.groupValues[1]) divided = true; (if (m.value.trimStart().startsWith(",")) " " else "") + " $BAR " })
        // the pauses that were heard as commas are kept apart from the signs
        val words = MathText.signs(marked.replace(Regex("(?<=[0-9a-zA-Z)]),(?=\\s|$)"), " , ").trimEnd(' ', '.', '?', '!')).split(Regex("\\s+")).filter { it.isNotEmpty() }
        fun isSign(w: String) = w == "," || token.matches(w)
        val at = words.indexOfFirst { BAR in it || WHOLE in it }; if (at < 0) return null
        var from = at; while (from > 0 && isSign(words[from - 1])) from--
        // "find a ..." and "I ..." are words, unless a sign follows
        while (from < at && (words[from] == "," || words[from].lowercase() in setOf("a", "i", "s") && words[from + 1].first() !in "+-×÷/=^$BAR$WHOLE")) from++
        var to = at + 1; while (to < words.size && isSign(words[to])) to++
        // signs that stand apart belong to another problem; "x" in "find x if ..." doesn't
        if ((words.take(from) + words.drop(to)).any { w -> w.any { it.isDigit() || it in "=+$BAR$WHOLE" } }) return null
        val signs = words.subList(from, to).joinToString(" ").trim(' ', ',')
        return Found(words.take(from).joinToString(" ").replace(" ,", ","), signs, words.drop(to).joinToString(" ").replace(" ,", ","), divided)
    }

    /** One part of a side, between its plus and minus signs. [pause]: a comma was heard before it. */
    private class Term(val minus: Boolean, val of: String, val pause: Boolean) { val plain get() = BAR !in of && WHOLE !in of }

    private fun terms(side: String): List<Term>? {
        val out = mutableListOf<Term>(); val now = StringBuilder(); var depth = 0; var minus = false; var pause = false; var next = false
        fun end(): Boolean { val s = now.toString().replace(Regex("\\s+"), " ").trim(); now.clear(); if (s.isEmpty()) return false; out += Term(minus, s, pause); pause = next; next = false; return true }
        for (c in side) when {
            c == '(' -> { depth++; now.append(c) }
            c == ')' -> { depth--; if (depth < 0) return null; now.append(c) }
            c == ',' -> next = true
            depth == 0 && (c == '+' || c == '-') -> if (now.isBlank()) { if (out.isNotEmpty() || minus) return null; minus = c == '-' } else { end(); minus = c == '-' }
            else -> now.append(c)
        }
        if (depth != 0 || !end()) return null
        return out
    }

    private fun join(l: List<Term>, inner: Boolean = false): String = l.mapIndexed { i, t -> (if (i == 0) (if (t.minus && !inner) "-" else "") else if (t.minus) " - " else " + ") + tidy(t.of) }.joinToString("")
    private fun tidy(s: String) = s.replace(Regex("\\s*[$BAR/]\\s*"), "/").replace(Regex("\\(\\s+"), "(").replace(Regex("\\s+\\)"), ")").replace(Regex("(?<=[0-9])\\s+(?=[a-z(])"), "")

    private val number = Regex("([0-9]+) ?$BAR ?([0-9]+) ?([a-z])")

    /** A side as it was said, and with the terms before a bar, or after it, taken together. */
    private fun side(s: String): Pair<String, String>? {
        val l = terms(s)?.toMutableList() ?: return null
        // "x plus 2, the whole by 4" leaves nothing open
        while (true) {
            val i = l.indexOfFirst { WHOLE in it.of }; if (i < 0) break
            val (a, b) = l[i].of.split(WHOLE, limit = 2); if (WHOLE in b || BAR in b) return null
            var j = i; while (j > 0 && l[j - 1].plain) j--
            val run = l.subList(j, i) + Term(l[i].minus, a.trim(), false)
            val one = Term(run[0].minus && j > 0, "(" + join(run, inner = j > 0) + ")/" + b.trim(), l[j].pause)
            repeat(i - j + 1) { l.removeAt(j) }; l.add(j, one)
        }
        val said = join(l); val out = mutableListOf<Term>(); var changed = false; var i = 0
        // "3 by 4 x" is three quarters of x, or 3 over 4x
        l.forEachIndexed { n, t -> number.matchEntire(t.of)?.let { m -> val (a, b, x) = m.destructured; if (n == 0 || !l[n - 1].plain) return join(l.mapIndexed { k, o -> if (k == n) Term(t.minus, "($a/$b)$x", t.pause) else o }) to join(l.mapIndexed { k, o -> if (k == n) Term(t.minus, "$a/($b$x)", t.pause) else o }) } }
        while (i < l.size) {
            val t = l[i]
            if (t.plain || t.of.count { it == BAR } != 1) { out += t; i++; continue }
            val (a, b) = t.of.split(BAR).map { it.trim() }
            // what was said right before the bar, back to a pause or another fraction
            var j = out.size; var pause = t.pause; while (j > 0 && !pause && out[j - 1].plain && '/' !in out[j - 1].of) { j--; pause = out[j].pause }
            val run = out.subList(j, out.size).toList(); val over = run.isNotEmpty()
            // "6 by x plus 1": the bar can also be over all that comes after it
            var k = i; if (b.any(Char::isLetter)) while (k + 1 < l.size && l[k + 1].plain && !l[k + 1].pause) k++
            val under = l.subList(i + 1, k + 1)
            if (!over && under.isEmpty()) { out += t; i++; continue }
            changed = true
            repeat(run.size) { out.removeAt(out.lastIndex) }
            // at the beginning of a side, a minus is a part of the first term
            val outside = over && j > 0
            val top = if (over) "(" + join(run + Term(t.minus, a, false), inner = outside) + ")" else a
            val low = if (under.isEmpty()) b else "(" + join(listOf(Term(false, b, false)) + under) + ")"
            out += Term(if (outside) run[0].minus else !over && t.minus, "$top/$low", if (over) run[0].pause else t.pause); i = k + 1
        }
        return said to if (changed) join(out) else said
    }

    private fun both(f: Found): Pair<String, String>? {
        val sides = f.signs.split('=').map { side(it) ?: return null }; if (sides.size > 2) return null
        val a = sides.joinToString(" = ") { it.first }; val b = sides.joinToString(" = ") { it.second }
        if (a == b) return a to b
        val x = sides.map { Ex.read(it.first) ?: return null }; val y = sides.map { Ex.read(it.second) ?: return null }
        // "10 plus 20 divided by 5" has the order that school teaches, and two readings with one value need no question
        val numbers = (x + y).all { it.letters().isEmpty() }
        return if (numbers && (f.divided || x.map { it.value() } == y.map { it.value() })) a to a else a to b
    }

    /** The two ways to read [question], or null when there is only one. */
    fun of(question: String): Two? {
        val f = find(question.trim()) ?: return null
        if (!Tutor.onlyMaths(f.before + " " + f.after)) return null
        val (a, b) = both(f) ?: return null
        return if (a == b) null else Two(a, b, Tutor.isTamil(question))
    }

    /** [question] with its spoken fractions and pauses as signs, when it can be read in one way only: "x by 3, plus 2, equals 5" and "x plus 2, the whole by 4". */
    fun signs(question: String): String? {
        val f = find(question.trim())?.takeIf { Tutor.onlyMaths(it.before + " " + it.after) } ?: return null
        val (a, b) = both(f) ?: return null
        return if (a == b) listOf(f.before, a, f.after).filter { it.isNotBlank() }.joinToString(" ") else null
    }

    private val one = r("^(?:(?:i mean|i meant|it is|it's|its|the|number|option|reading|yes|no)[ ,]+)*(?:1|one|first|1st)(?: (?:one|reading|way|option|please|is (?:right|correct)))*$|^(?:without (?:the )?brackets?|no brackets?)$|^(?:ஒன்று|ஒண்ணு|முதல்|முதலாவது|முதல் ஒன்று)(?:தான்| சரி)?$")
    private val two = r("^(?:(?:i mean|i meant|it is|it's|its|the|number|option|reading|yes|no)[ ,]+)*(?:2|two|to|too|second|2nd|last)(?: (?:one|reading|way|option|please|is (?:right|correct)))*$|^(?:the one )?(?:with (?:the )?brackets?|in brackets?)(?: (?:one|please))*$|^(?:இரண்டு|ரெண்டு|இரண்டாவது|ரெண்டாவது)(?:தான்| சரி)?$")

    /** The problem that [answer] picks, when [last], the last thing in the chat, is the question which one is meant. */
    fun chosen(answer: String, last: String?): String? {
        if (last == null || !last.startsWith(ENGLISH) && !last.startsWith(TAMIL)) return null
        val a = answer.trim().trimEnd('.', '!', '?', ' ', ',')
        val n = if (one.matches(a)) 1 else if (two.matches(a)) 2 else return null
        val it = Regex("(?m)^$n\\. (.+)$").find(last)?.groupValues?.get(1) ?: return null
        val ta = last.startsWith(TAMIL)
        return if ('=' in it) (if (ta) "தீர்க்க: $it" else "Solve $it") else if (it.any(Char::isLetter)) (if (ta) "சுருக்குக: $it" else "Simplify $it") else if (ta) "$it எவ்வளவு?" else "What is $it?"
    }

    /** "(x + 2)/4" as "the whole of x plus 2, over 4". */
    private fun say(s: String): String = s.replace(Regex("(?<=[0-9a-z)²³])/\\(([^()]*)\\)"), " over all of $1").replace(Regex("\\(([^()]*)\\)/"), "all of $1, over ").replace("/", " over ").replace(" + ", ", plus ").replace(" - ", ", minus ").replace(" = ", ", equals ").let { t ->
        // inside "all of ..." no pause is made
        Regex("all of [^,]*(?:, (?:plus|minus) [^,]*?)*(?=, over|, equals|$)").replace(t) { it.value.replace(", ", " ") }
    }.replace(Regex("(?<=[0-9])(?=[a-z])"), " ")
}
