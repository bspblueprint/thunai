package com.bspblueprint.aihelper.phone

import com.bspblueprint.aihelper.phone.ClockTalk.POLITE
import com.bspblueprint.aihelper.phone.Times.E

/** Brings what people also say into the words that [ClockTalk] and [TaskTalk] know: "tomorrow 7 AM remind me to call Ravi", "set a remainder", "don't let me forget to". A plain rule, free of Android. */
internal object Rewording {
    private fun r(p: String) = Regex(p, RegexOption.IGNORE_CASE)
    private const val ASK = "(?:remind me|set (?:an? |the |my )?(?:alarm|reminder|timer|task)|wake me(?: up)?|add (?:an? |the )?(?:reminder|task)|create (?:an? |the )?(?:reminder|task))"
    /** Speech to text writes "remainder", and so do people. The one of a division stays. */
    private val remainder = r("$E?(?<![\\p{L}\\p{N}])remainder(s?)(?=$E)(?! (?:of|is|when|after|by|theorem)$E)")
    private val division = r("divi(?:de|ded|sion)|modul[oe]|quotient|%")
    private val forget = r("^$POLITE(?:do not|don'?t) (?:let me forget|forget to remind me|forget reminding me)(?: again)?$E")
    private val sure = r("^${POLITE}make sure (?:that )?(?:you |to )*remind me$E")
    private val withoutMe = r("^(${POLITE}remind) (?!me$E|us$E|பண்|yourself|them|him|her|everyone|people|the |[\\p{L}]+ to )(?=\\p{L})")
    private val noun = r("^(?:an? |one )?reminder (?=(?:to|for|about|at|on|tomorrow|today|tonight|that)$E)")
    private val later = r("^(.{2,45}?)[ ,]+(?:please |kindly |can you |just )*($ASK)$E(.*)$")
    private val event = r("^$POLITE(.{0,30}?)i (?:have|got|have got|am having) (?:an? |my |the )?(.{2,60}?)[,.;]? (?:so |and |please |can you |kindly )*remind me(?: (?:about|of|for) (?:it|that|this))?$")

    fun of(q: String, now: PhoneNow): String {
        var s = q
        if (!division.containsMatchIn(s)) s = remainder.replace(s, "reminder$1")
        s = sure.replace(forget.replace(s, "remind me"), "remind me")
        s = withoutMe.replace(s, "$1 me ")
        s = noun.replace(s, "set a reminder ")
        event.find(s)?.let { m -> val (lead, what) = m.destructured; if (lead.isBlank() || onlyTime(lead, now)) return "remind me about $what $lead".trim() }
        // the time said first goes to the end
        later.find(s)?.let { m -> val (time, ask, rest) = m.destructured; if (onlyTime(time, now)) return "$ask$rest $time" }
        return s
    }
    private fun onlyTime(s: String, now: PhoneNow) = Times.find(s, now.clock24).let { h -> (h.clock != null || h.day != null || h.seconds != null || h.part != null) && !h.unclear && h.rest.isBlank() }
}
