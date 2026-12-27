package com.bspblueprint.aihelper.daily

import com.bspblueprint.aihelper.phone.ClockTalk.POLITE

/** "When is my": the microphone closed too early, or the user stopped to think. A model answers that with something, so the app says what it heard and waits for the rest. A plain rule, free of Android. */
object Unfinished {
    private fun r(p: String) = Regex(p, RegexOption.IGNORE_CASE)
    private val open = r("^$POLITE(?:when|where|what|who|whose|which|why|how|is|are|was|were|do|does|did|can|could|will|would|should|has|have|tell me|show me|read|remind me|add|call|open)(?:['’]?s|['’]re)?\\b(?: [\\p{L}'’]+){0,6}? (?:my|our|your|their|the|an)$")
    private val tamil = r("^(?:[\\p{L}\\p{M}]+ ){0,3}(?:என்னோட|என்னுடைய|என்|எங்களோட|நம்ம|இந்த|அந்த)$")
    private const val HEARD = "I heard only \u201c"; private const val REST = "\u2026\u201d. What comes after that?"
    private const val HEARD_TAMIL = "\u201c"; private const val REST_TAMIL = "\u2026\u201d என்று மட்டும் கேட்டது. அதற்குப் பிறகு என்ன?"

    /** What is said to such a beginning, or null when [question] is whole. */
    fun of(question: String): String? {
        val q = question.trim().trimEnd('?', '.', '!', ' ', ',', '\u2026')
        if (q.length > 70 || '\n' in q) return null
        // "What does it say on the" with quotes or signs in it is about a text
        return if (open.matches(q)) "$HEARD$q $REST" else if (tamil.matches(q)) "$HEARD_TAMIL$q $REST_TAMIL" else null
    }

    private val whole = r("^$POLITE(?:when|where|what|who|whose|which|why|how|is|are|do|does|did|can|could|will|would|tell|show|set|open|call|add|remind|remember|no|nothing|never ?mind|stop|cancel|thanks|thank you|yes|okay|ok|sorry)\\b|^(?:வேண்டாம்|ஒன்றும் இல்லை|விடு)")

    /** The whole question, when [answer] is the missing end and [last] is what [of] said. */
    fun joined(answer: String, last: String?): String? {
        val a = answer.trim(); if (last == null || a.isEmpty() || a.split(' ').size > 8 || whole.containsMatchIn(a)) return null
        val begun = if (last.startsWith(HEARD) && last.endsWith(REST)) last.removePrefix(HEARD).removeSuffix(REST) else if (last.startsWith(HEARD_TAMIL) && last.endsWith(REST_TAMIL)) last.removePrefix(HEARD_TAMIL).removeSuffix(REST_TAMIL) else return null
        // "my exam" after "when is my"
        val end = begun.trim().substringAfterLast(' ')
        val rest = if (a.startsWith("$end ", true)) a.substring(end.length + 1) else a.replaceFirstChar { if (a.length > 1 && a[1].isUpperCase()) it else it.lowercaseChar() }
        return "${begun.trim()} $rest".let { if (it.last() in ".!?") it else "$it?" }
    }
}
